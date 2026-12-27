package dev.glowify.client.mixin;

import dev.glowify.client.Rerun;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class RerunTurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void glowify$look(double dx, double dy, CallbackInfo ci) {
        if (Rerun.turn((Entity)(Object)this, dx, dy)) ci.cancel();
    }
}
