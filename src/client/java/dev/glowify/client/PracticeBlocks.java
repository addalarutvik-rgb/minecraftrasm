package dev.glowify.client;

import dev.glowify.client.MacroStore.Place;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class PracticeBlocks {
    private final Map<BlockPos, GhostItems.Placement> changes = new HashMap<>();
    private final ItemStack[] source = new ItemStack[9];
    private final int[] used = new int[9];

    // Practice spends copies. A real inventory change replaces the affected preview.
    ItemStack stack(LocalPlayer body, int slot) {
        ItemStack real = body.getInventory().getItem(slot);
        ItemStack original = real.isEmpty() ? GhostItems.virtual(body, slot) : real;
        if (source[slot] != original) {
            source[slot] = original;
            used[slot] = 0;
        }
        if (used[slot] == 0) return original;
        return original.copyWithCount(Math.max(0, original.getCount() - used[slot]));
    }

    boolean isBlock(LocalPlayer body, int slot) {
        stack(body, slot);
        return source[slot].getItem() instanceof BlockItem;
    }

    Place preview(ClientLevel world, LocalPlayer body, PracticePlayer ghost, int slot, BlockPos start) {
        ItemStack held = stack(body, slot);
        if (held.isEmpty()) return null;
        var target = ghost.pick(ghost.blockInteractionRange(), 1, false);
        if (!(target instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !GhostItems.place(world, ghost, held, hit, changes)) return null;
        boolean virtual = body.getInventory().getItem(slot).isEmpty();
        if (virtual || !body.isCreative()) used[slot]++;
        ghost.swing(InteractionHand.MAIN_HAND);
        BlockPos offset = hit.getBlockPos().subtract(start);
        Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos()));
        return new Place(id(held), virtual, offset.getX(), offset.getY(), offset.getZ(),
            hit.getDirection().name(), local.x, local.y, local.z);
    }

    void clear(ClientLevel world) {
        GhostItems.restore(world, changes);
        java.util.Arrays.fill(source, null);
        java.util.Arrays.fill(used, 0);
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    static boolean replay(Minecraft mc, LocalPlayer body, BlockPos start, int slot, Place place) {
        ItemStack held = place.virtual() ? GhostItems.virtual(body, slot) : body.getInventory().getItem(slot);
        if (!(held.getItem() instanceof BlockItem) || !id(held).equals(place.item())) return false;
        BlockPos anchor = start.offset(place.dx(), place.dy(), place.dz());
        Vec3 point = Vec3.atLowerCornerOf(anchor).add(place.x(), place.y(), place.z());
        Direction face = Direction.valueOf(place.face());
        Vec3 eye = body.getEyePosition();
        if (eye.distanceTo(point) > body.blockInteractionRange() || !mc.level.hasChunkAt(anchor)) return false;
        // Only replay an exposed face at the recorded relative location. Never fall back to
        // using some other item if the selected stack or surrounding terrain has changed.
        Vec3 inside = point.subtract(new Vec3(face.getStepX(), face.getStepY(), face.getStepZ()).scale(.001));
        var visible = mc.level.clip(new ClipContext(eye, inside, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, body));
        if (visible.getType() != HitResult.Type.BLOCK || !visible.getBlockPos().equals(anchor)
                || visible.getDirection() != face) return false;
        var hit = new BlockHitResult(point, face, anchor, false);
        if (place.virtual()) return GhostItems.replay(body, slot, hit);
        var context = new BlockPlaceContext(body, InteractionHand.MAIN_HAND, held, hit);
        if (!mc.level.getBlockState(context.getClickedPos()).isAir() || mc.gameMode == null) return false;
        if (!mc.gameMode.useItemOn(body, InteractionHand.MAIN_HAND, hit).consumesAction()) return false;
        body.swing(InteractionHand.MAIN_HAND);
        return true;
    }
}
