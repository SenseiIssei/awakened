package dev.awakened.server.pets;

import com.mojang.math.Transformation;
import dev.awakened.server.core.Msg;
import dev.awakened.server.core.Tasks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Sichtbarer Koerper eines Wesens: eine leere Wurzel-Anzeige, auf der alle
 * Quader als Mitfahrer sitzen. Nur die Wurzel bewegt sich (Client gleitet
 * ueber posRotInterpolation), Teile drehen sich ueber ihre eigene Rotation
 * und bewegen sich ueber interpolierte Transformationen. Nichts davon wird
 * in der Welt gespeichert (shouldBeSaved = false).
 */
final class PetBody {
    static final String TAG = "fs_pet";
    /** Alle derzeit gueltigen Anzeige-Entities. Vor addFreshEntity eintragen. */
    private static final Set<UUID> LIVE = new HashSet<>();

    private static final int FAST = 4, SLOW = 8;

    private static final class Cube extends Display.BlockDisplay {
        Cube(Level l) { super(EntityTypes.BLOCK_DISPLAY, l); }
        @Override public boolean shouldBeSaved() { return false; }
    }

    private static final class Label extends Display.TextDisplay {
        Label(Level l) { super(EntityTypes.TEXT_DISPLAY, l); }
        @Override public boolean shouldBeSaved() { return false; }
    }

    private static final class Carry extends Display.ItemDisplay {
        Carry(Level l) { super(EntityTypes.ITEM_DISPLAY, l); }
        @Override public boolean shouldBeSaved() { return false; }
    }

    private record Piece(Model.Part part, Cube cube) {}

    final ServerLevel level;
    final Species sp;
    final int stage;
    final boolean shiny;
    final float k;
    final Cube root;
    private final Model model;
    private final List<Piece> still = new ArrayList<>(), fast = new ArrayList<>(), slow = new ArrayList<>();
    private final List<Entity> all = new ArrayList<>();
    private final Label label;
    private final Carry carry;
    private String labelKey = "";
    private float shownYaw;
    private boolean legsMoved;
    private boolean gone;

    /** Erzeugt den Koerper und setzt ihn in die Welt. */
    PetBody(ServerLevel level, UUID owner, PetData.Pet pet, boolean nameTag, Vec3 at, float yaw) {
        this.level = level;
        this.sp = pet.sp();
        this.stage = pet.stage;
        this.shiny = pet.shiny;
        this.model = sp.model();
        this.k = (float) (scale(stage) * sp.size / 16.0);
        this.shownYaw = yaw;

        root = new Cube(level);
        prepare(root, owner, at, 0);
        root.setPosRotInterpolationDuration(2);
        root.setShadowRadius(0.22f + 6f * k);
        root.setShadowStrength(0.5f);

        for (Model.Part p : model.forStage(stage)) {
            Cube c = new Cube(level);
            prepare(c, owner, at, yaw);
            c.setBlockState(sp.state(p.pal(), shiny));
            c.setPosRotInterpolationDuration(3);
            if (p.glow()) c.setBrightnessOverride(Brightness.FULL_BRIGHT);
            boolean f = switch (p.anim()) { case WING_L, WING_R, LEG_A, LEG_B, SPIN -> true; default -> false; };
            boolean n = p.anim() == Model.Anim.NONE;
            c.setTransformationInterpolationDuration(f ? FAST : SLOW);
            c.setTransformation(pose(p, 0, false));
            c.startRiding(root, true, false);
            (n ? still : f ? fast : slow).add(new Piece(p, c));
        }
        if (nameTag) {
            label = new Label(level);
            prepare(label, owner, at, 0);
            label.setBillboardConstraints(Display.BillboardConstraints.CENTER);
            label.setBackgroundColor(0x30000000);
            label.setViewRange(0.35f);
            label.setTransformation(new Transformation(new Vector3f(0, model.height * k + 0.22f, 0), new Quaternionf(), new Vector3f(0.55f, 0.55f, 0.55f), new Quaternionf()));
            label.startRiding(root, true, false);
        } else label = null;
        carry = new Carry(level);
        prepare(carry, owner, at, yaw);
        carry.setPosRotInterpolationDuration(3);
        carry.setItemTransform(ItemDisplayContext.GROUND);
        carry.setTransformation(new Transformation(new Vector3f(0, 2.5f * k, 8.5f * k), new Quaternionf(), new Vector3f(0.6f, 0.6f, 0.6f), new Quaternionf()));
        carry.startRiding(root, true, false);
        updateLabel(pet);

        // Kennungen zuerst: ENTITY_LOAD laeuft schon waehrend addFreshEntity.
        for (Entity e : all) LIVE.add(e.getUUID());
        level.addFreshEntityWithPassengers(root);
    }

    static double scale(int stage) { return switch (stage) { case 1 -> 0.6; case 2 -> 0.78; default -> 0.98; }; }

    private void prepare(Display d, UUID owner, Vec3 at, float yaw) {
        d.setPos(at.x, at.y, at.z);
        d.setYRot(yaw);
        d.setViewRange(0.6f);
        d.addTag(TAG);
        d.addTag("fs_owner:" + owner);
        all.add(d);
    }

    /** true, wenn die Entity zu einem lebenden Wesen gehoert. */
    static boolean isLive(Entity e) { return LIVE.contains(e.getUUID()); }

    /** Verwaiste Teile (Absturz, alter Bestand) beim Laden entfernen. */
    static void onLoad(Entity e) {
        if (e instanceof Display && e.entityTags().contains(TAG) && !isLive(e)) {
            Tasks.later(1, () -> { if (!isLive(e) && !e.isRemoved()) e.discard(); });
        }
    }

    /** Noch vollstaendig in der Welt? */
    boolean intact() {
        if (gone || root.isRemoved()) return false;
        for (Entity e : all) if (e.isRemoved() || (e != root && e.getVehicle() != root)) return false;
        return true;
    }

    boolean rootAlive() { return !gone && !root.isRemoved(); }

    Vec3 pos() { return root.position(); }

    /** Mitte des Koerpers (fuer Partikel und Geschosse). */
    Vec3 center() { return root.position().add(0, model.height * k * 0.5, 0); }

    float height() { return model.height * k; }

    void moveTo(double x, double y, double z) {
        root.setPos(x, y, z);
    }

    void face(float yaw) {
        if (Math.abs(Mth.wrapDegrees(yaw - shownYaw)) < 3f) return;
        shownYaw = Mth.wrapDegrees(yaw);
        for (Piece p : still) p.cube.setYRot(shownYaw);
        for (Piece p : fast) p.cube.setYRot(shownYaw);
        for (Piece p : slow) p.cube.setYRot(shownYaw);
        carry.setYRot(shownYaw);
    }

    private Transformation pose(Model.Part p, double t, boolean moving) {
        Model.Pose o = model.pose(p, t, moving, sp.flyer, k);
        return new Transformation(o.translation(), o.rotation(), o.scale(), new Quaternionf());
    }

    /** age = eigener Takt des Wesens. */
    void animate(int age, boolean moving) {
        if (age % FAST == 0) {
            boolean legs = moving || sp.flyer || legsMoved;
            legsMoved = moving;
            for (Piece p : fast) {
                boolean leg = p.part.anim() == Model.Anim.LEG_A || p.part.anim() == Model.Anim.LEG_B;
                if (leg && !legs) continue;
                if (leg && sp.flyer && !moving && age % SLOW != 0) continue;
                // Ziel der Bewegung ist der Stand am Ende des Schritts.
                push(p, age + FAST, moving);
            }
        }
        if (age % SLOW == 0) for (Piece p : slow) push(p, age + SLOW, moving);
    }

    private void push(Piece p, double t, boolean moving) {
        p.cube.setTransformationInterpolationDelay(0); // wird immer gesendet und startet den Uebergang neu
        p.cube.setTransformation(pose(p.part, t, moving));
    }

    void updateLabel(PetData.Pet pet) {
        if (label == null) return;
        String key = pet.displayName() + "|" + pet.level + "|" + pet.stage;
        if (key.equals(labelKey)) return;
        labelKey = key;
        MutableComponent c = Component.empty();
        if (pet.shiny) c.append(Msg.t("✦ ", ChatFormatting.YELLOW));
        c.append(Msg.t(pet.displayName(), sp.rarity.color)).append(Msg.t(" Lv. " + pet.level, ChatFormatting.GRAY));
        label.setText(c);
    }

    boolean hasLabel() { return label != null; }

    void carry(ItemStack s) { carry.setItemStack(s.isEmpty() ? ItemStack.EMPTY : s.copyWithCount(1)); }

    void remove() {
        gone = true;
        for (Entity e : all) LIVE.remove(e.getUUID());
        for (Entity e : all) {
            if (e.isRemoved()) continue;
            e.discard();
        }
    }

    static void clearLive() { LIVE.clear(); }
    static int liveCount() { return LIVE.size(); }
}
