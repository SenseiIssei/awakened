package dev.awakened.client.mixin;

import dev.awakened.client.buddy.BuddyForm;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
abstract class BuddyStateMixin implements BuddyForm {
    @Unique private int fk$buddy = -1;

    @Override
    public int fk$buddy() { return fk$buddy; }

    @Override
    public void fk$buddy(int style) { fk$buddy = style; }

    @Unique private int fk$id;

    @Override
    public int fk$id() { return fk$id; }

    @Override
    public void fk$id(int id) { fk$id = id; }
}
