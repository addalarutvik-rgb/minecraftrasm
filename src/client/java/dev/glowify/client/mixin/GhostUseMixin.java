package dev.glowify.client.mixin;

import dev.glowify.client.GhostItems;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.KeyMapping;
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

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void glowify$protectInventory(CallbackInfo ci) {
        if (!Rerun.recording() && !Rerun.playing()) return;
        var options = Minecraft.getInstance().options;
        while (options.keyDrop.consumeClick()) {}
        while (options.keySwapOffhand.consumeClick()) {}
        while (options.keyPickItem.consumeClick()) {}
        if (Rerun.playing()) {
            while (options.keyInventory.consumeClick()) {}
        }
    }

    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/KeyMapping;isDown()Z"))
    private boolean glowify$holdUse(KeyMapping key, Operation<Boolean> original) {
        if (Rerun.playing() && key == Minecraft.getInstance().options.keyUse) return Rerun.heldUse();
        return original.call(key);
    }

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
