package dev.glowify.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.glowify.client.GhostItems;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
public abstract class GhostHotbarMixin {
    @WrapOperation(method = "renderItemHotbar", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack glowify$slot(Inventory inventory, int slot, Operation<ItemStack> original) {
        return GhostItems.display(inventory, slot, original.call(inventory, slot));
    }
}
