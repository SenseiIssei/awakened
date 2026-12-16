package dev.awakened.server.system.skills;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/** Trugbild eines Spielers (Spiegelbild): zieht Gegner an und zerplatzt. */
final class Spiegel extends Mannequin {
    private Spiegel(ServerLevel l) { super(l); }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
    /** Nie regulaer sterben: die getragenen Kopien duerfen nicht fallen. */
    @Override public void die(net.minecraft.world.damagesource.DamageSource src) { discard(); }

    static Spiegel spawn(Cast c, Vec3 at, int life) {
        ServerPlayer p = c.p;
        Spiegel m = new Spiegel(c.l);
        // Beschriftung ausblenden; dafuer gibt es keinen oeffentlichen Setzer.
        CompoundTag t = new CompoundTag();
        t.putBoolean("hide_description", true);
        m.readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, c.l.registryAccess(), t));
        m.snapTo(at.x, at.y, at.z, p.getYRot(), 0f);
        m.setYHeadRot(p.getYRot());
        m.setYBodyRot(p.getYRot());
        m.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(p.getGameProfile()));
        for (EquipmentSlot s : EquipmentSlot.values()) {
            if (s.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || s == EquipmentSlot.MAINHAND || s == EquipmentSlot.OFFHAND) {
                m.setItemSlot(s, p.getItemBySlot(s).copy());
            }
        }
        m.setCustomName(p.getDisplayName());
        m.setCustomNameVisible(true);
        m.setHealth(m.getMaxHealth());
        m.addTag(Deko.TAG);
        m.addTag(Deko.OWN);
        m.addTag("fs_owner:" + p.getUUID());
        Deko.watch(m, p, life); // vor addFreshEntity: ENTITY_LOAD laeuft darin
        if (!c.l.addFreshEntity(m)) {
            Deko.remove(m);
            return null;
        }
        return m;
    }
}
