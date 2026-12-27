package dev.glowify.client.mixin;

import dev.glowify.client.GhostItems;
import dev.glowify.client.Rerun;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class GhostUseMixin {
    @Shadow private int rightClickDelay;

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void glowify$useGhost(CallbackInfo ci) {
        if (Rerun.interceptUse((Minecraft) (Object) this) || GhostItems.use((Minecraft) (Object) this)) {
            rightClickDelay = 4;
            ci.cancel();
        }
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void glowify$practiceAttack(CallbackInfoReturnable<Boolean> ci) {
        if (Rerun.interceptAttack(true)) ci.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void glowify$practiceMine(boolean held, CallbackInfo ci) {
        if (Rerun.interceptAttack(false)) ci.cancel();
    }
}
