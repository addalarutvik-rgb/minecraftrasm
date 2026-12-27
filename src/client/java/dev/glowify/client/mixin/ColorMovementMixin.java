package dev.glowify.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.glowify.client.NoColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
public abstract class ColorMovementMixin {
    @ModifyExpressionValue(method = "move", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 glowify$avoidColor(Vec3 movement) {
        return NoColor.limit((Entity) (Object) this, movement);
    }
}
