package dev.awakened.server.gear;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.awakened.server.Awakened;
import dev.awakened.server.core.Cfg;
import dev.awakened.server.core.Msg;
import dev.awakened.server.mixin.art.CustomDataAccess;
import dev.awakened.server.mixin.vanilla.ConnectionAccess;
import dev.awakened.server.mixin.vanilla.ListenerAccess;
import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import net.fabricmc.fabric.api.networking.v1.FabricServerConfigurationPacketListenerImpl;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.network.config.ServerResourcePackConfigurationTask;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Eigene Modelle und Ruestungsbilder aus dem Ressourcenpaket. Auf dem Server
 * bleiben alle Teile, wie sie sind; erst beim Verschicken an Clients, die das
 * Paket geladen haben, bekommen sie ihr eigenes Aussehen. Wer das Paket
 * ablehnt, sieht weiter die Vanilla-Modelle.
 */
public final class Art {
    private Art() {}

    private static final UUID PACK = UUID.nameUUIDFromBytes("awakened:pack".getBytes(StandardCharsets.UTF_8));
    private static final AttributeKey<Boolean> KEY = AttributeKey.valueOf("awakened_pack");
    private static final ThreadLocal<Boolean> NOW = ThreadLocal.withInitial(() -> Boolean.FALSE);

    /** look: Modell; asset: null = kein Ruestungsteil, leer = sitzt als Gegenstand auf dem Kopf. */
    record Look(Identifier model, Optional<ResourceKey<EquipmentAsset>> asset, boolean worn) {}

    static Look look(String id) { return LOOKS.get(id); }

    private static final Map<String, Look> LOOKS = new HashMap<>();
    private static String sha1 = "", file = "";

    static void init() {
        try (var in = Art.class.getResourceAsStream("/awakened_art.json")) {
            if (in != null) {
                JsonObject o = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), JsonObject.class);
                sha1 = o.get("sha1").getAsString();
                file = o.get("file").getAsString();
                for (var e : o.getAsJsonObject("items").entrySet()) {
                    String a = e.getValue().isJsonNull() ? null : e.getValue().getAsString();
                    LOOKS.put(e.getKey(), new Look(Identifier.fromNamespaceAndPath(Awakened.ID, "gear/" + e.getKey()),
                            a == null || a.isEmpty() ? Optional.empty() : Optional.of(ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(Awakened.ID, a))), a != null));
                }
            }
        } catch (Exception e) { Awakened.LOG.error("[Paket] Verzeichnis", e); }
        ServerConfigurationConnectionEvents.CONFIGURE.register((h, s) -> {
            String url = url();
            if (url.isEmpty()) return;
            ((FabricServerConfigurationPacketListenerImpl) h).addTask(new ServerResourcePackConfigurationTask(new MinecraftServer.ServerResourcePackInfo(PACK, url, sha1, false,
                    Msg.t("Awakened: eigene Waffen und Rüstungen / custom weapons and armor", ChatFormatting.AQUA))));
        });
        Awakened.LOG.info("[System] Paket: {} Modelle{}", LOOKS.size(), url().isEmpty() ? ", aus" : "");
    }

    /** Adresse des Pakets oder leer. */
    public static String url() {
        String b = Cfg.I.pack.base;
        return !Cfg.I.pack.enabled || b == null || b.isBlank() || LOOKS.isEmpty() || sha1.isEmpty() ? "" : b.trim() + (b.trim().endsWith("/") ? "" : "/") + file;
    }

    public static int size() { return LOOKS.size(); }
    public static boolean has(String id) { return LOOKS.containsKey(id); }

    // ---------------------------------------------------------------- Wer hat das Paket?

    public static boolean active() { return NOW.get(); }
    public static void active(boolean on) { NOW.set(on); }
    public static boolean loaded(Channel c) { return Boolean.TRUE.equals(c.attr(KEY).get()); }
    public static void loaded(Channel c, boolean on) { c.attr(KEY).set(on); }

    public static void response(ServerCommonPacketListenerImpl l, ServerboundResourcePackPacket p) {
        if (!p.id().equals(PACK) || !p.action().isTerminal()) return;
        Channel c = ((ConnectionAccess) ((ListenerAccess) l).fs$connection()).fs$channel();
        if (c == null) return;
        boolean on = p.action() == ServerboundResourcePackPacket.Action.SUCCESSFULLY_LOADED;
        if (loaded(c) == on) return;
        loaded(c, on);
        if (l instanceof ServerGamePacketListenerImpl g) refresh(g.player);
    }

    /** Alles Sichtbare noch einmal schicken. */
    public static void refresh(ServerPlayer p) {
        p.inventoryMenu.sendAllDataToRemote();
        if (p.containerMenu != p.inventoryMenu) p.containerMenu.sendAllDataToRemote();
        for (ServerPlayer o : p.level().players()) {
            if (o == p || o.distanceToSqr(p) > 160 * 160) continue;
            List<com.mojang.datafixers.util.Pair<EquipmentSlot, ItemStack>> l = new ArrayList<>();
            for (EquipmentSlot s : EquipmentSlot.VALUES) if (!o.getItemBySlot(s).isEmpty()) l.add(com.mojang.datafixers.util.Pair.of(s, o.getItemBySlot(s).copy()));
            if (!l.isEmpty()) p.connection.send(new ClientboundSetEquipmentPacket(o.getId(), l));
        }
    }

    // ---------------------------------------------------------------- Umkleiden

    private static String id(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        if (d == null) return null;
        var t = ((CustomDataAccess) (Object) d).fs$tag();
        if (!t.contains(GearData.KEY)) return null;
        String id = t.getCompoundOrEmpty(GearData.KEY).getStringOr("id", "");
        return id.isEmpty() ? null : id;
    }

    /** So sieht der Stapel fuer einen Client mit Paket aus; sonst derselbe Stapel. */
    public static ItemStack dress(ItemStack s) {
        if (s.isEmpty()) return s;
        return Transmog.dress(gear(s), true);
    }

    private static ItemStack gear(ItemStack s) {
        String id = id(s);
        Look k = id == null ? null : LOOKS.get(id);
        if (k == null) return s;
        ItemStack c = s.copy();
        c.set(DataComponents.ITEM_MODEL, k.model);
        c.remove(DataComponents.TRIM);
        c.remove(DataComponents.DYED_COLOR);
        GearItem g = GearData.read(s);
        if (g != null) c.set(DataComponents.TOOLTIP_STYLE, Identifier.fromNamespaceAndPath(Awakened.ID, g.rarity().name().toLowerCase(java.util.Locale.ROOT)));
        Equippable e = c.get(DataComponents.EQUIPPABLE);
        if (k.worn && e != null) {
            c.set(DataComponents.EQUIPPABLE, new Equippable(e.slot(), e.equipSound(), k.asset, e.cameraOverlay(), e.allowedEntities(), e.dispensable(), e.swappable(), e.damageOnHurt(), e.equipOnInteract(), e.canBeSheared(), e.shearingSound()));
        }
        return c;
    }

    /** Im Kreativmodus schickt der Client das verkleidete Teil zurueck: wieder so ablegen, wie es hier gehoert. */
    public static ItemStack undress(ItemStack s) {
        if (s.isEmpty()) return s;
        Transmog.undress(s);
        Identifier m = s.get(DataComponents.ITEM_MODEL);
        String id = id(s);
        GearDef def = id == null ? null : GearDb.item(id);
        if (def == null || m == null || !m.getNamespace().equals(Awakened.ID)) return s;
        GearData.restore(s, def);
        return s;
    }

    public static StreamCodec<RegistryFriendlyByteBuf, ItemStack> codec(StreamCodec<RegistryFriendlyByteBuf, ItemStack> in, boolean untrusted) {
        return StreamCodec.of((b, s) -> in.encode(b, active() ? safe(s) : plain(s)), b -> {
            ItemStack s = in.decode(b);
            return untrusted ? undress(s) : s;
        });
    }

    /** Ohne Paket: nur Vanilla-Aussehen und Unsichtbar. */
    private static ItemStack plain(ItemStack s) {
        try { return s.isEmpty() ? s : Transmog.dress(s, false); } catch (RuntimeException e) { return s; }
    }

    private static ItemStack safe(ItemStack s) {
        try { return dress(s); } catch (RuntimeException e) {
            Awakened.LOG.error("[Paket] " + s, e);
            return s;
        }
    }
}
