package dev.glowify.client.mixin;

import dev.glowify.client.GhostItems;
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
        if (GhostItems.use((Minecraft) (Object) this)) {
            rightClickDelay = 4;
            ci.cancel();
        }
    }
}
