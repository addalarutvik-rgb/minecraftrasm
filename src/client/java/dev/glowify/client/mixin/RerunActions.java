package dev.glowify.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface RerunActions {
    @Invoker("startAttack") boolean glowify$attack();
    @Invoker("continueAttack") void glowify$mine(boolean held);
    @Invoker("startUseItem") void glowify$use();
}
