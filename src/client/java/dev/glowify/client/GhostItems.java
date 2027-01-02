package dev.glowify.client;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;

public final class GhostItems {
    record Placement(BlockState before, BlockState placed) {}
    private static final Map<BlockPos, Placement> blocks = new HashMap<>();
    private static final Map<Integer, ItemStack> slots = new HashMap<>();
    private static final List<ThrowableItemProjectile> shots = new ArrayList<>();
    private static LocalPlayer owner;
    private static ClientLevel level;
    private static boolean waitForRelease;
    private static int nextId = -1000000;

    static void register() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
        ClientTickEvents.START_CLIENT_TICK.register(GhostItems::tick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
            literal("gi").executes(ctx -> {
                ctx.getSource().sendFeedback(Component.literal("/gi <item> [count] or /gi clear"));
                return 1;
            }).then(literal("clear").executes(ctx -> { clear(); return 1; }))
            .then(argument("item", IdentifierArgument.id())
                .suggests((ctx, builder) -> {
                    String prefix = builder.getRemaining();
                    for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
                        if (id.equals(Identifier.withDefaultNamespace("air"))) continue;
                        String name = id.getNamespace().equals("minecraft") && !prefix.contains(":")
                            ? id.getPath() : id.toString();
                        if (name.startsWith(prefix)) builder.suggest(name);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> give(ctx.getSource(), ctx.getArgument("item", Identifier.class), 1))
                .then(argument("count", IntegerArgumentType.integer(1, 64)).executes(ctx ->
                    give(ctx.getSource(), ctx.getArgument("item", Identifier.class), IntegerArgumentType.getInteger(ctx, "count")))))));
    }

    private static int give(FabricClientCommandSource source, Identifier id, int count) {
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == null || item == Items.AIR) {
            source.sendError(Component.literal("Unknown item: " + id));
            return 0;
        }
        Minecraft mc = Minecraft.getInstance();
        tick(mc);
        if (mc.player == null || mc.level == null || !mc.player.isAlive()) return 0;
        Inventory inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) {
            int slot = (inv.getSelectedSlot() + i) % 9;
            if (!inv.getItem(slot).isEmpty() || Rerun.reserved(slot) || slots.containsKey(slot)) continue;
            owner = mc.player;
            level = mc.level;
            ItemStack stack = item.getDefaultInstance();
            stack.setCount(count);
            slots.put(slot, stack);
            source.sendFeedback(Component.literal("Ghost " + id.getPath() + " ×" + count + " in hotbar slot " + (slot + 1)));
            return 1;
        }
        source.sendError(Component.literal("Free a hotbar slot or use /gi clear."));
        return 0;
    }

    // Only the two renderers see these stacks. Inventory and container packets always use real items.
    public static ItemStack display(Inventory inventory, int slot, ItemStack real) {
        if (owner != null && inventory == owner.getInventory() && real.isEmpty())
            real = slots.getOrDefault(slot, real);
        return Rerun.display(inventory, slot, real);
    }

    static ItemStack virtual(LocalPlayer player, int slot) {
        if (player != owner || !player.getInventory().getItem(slot).isEmpty()) return ItemStack.EMPTY;
        return slots.getOrDefault(slot, ItemStack.EMPTY);
    }

    private static void tick(Minecraft mc) {
        if (owner == null) return;
        if (mc.level != level || mc.player != owner || !owner.isAlive()) { clear(); return; }
        if (!mc.options.keyUse.isDown()) waitForRelease = false;
        slots.keySet().removeIf(slot -> !owner.getInventory().getItem(slot).isEmpty());
        shots.removeIf(shot -> {
            if (shot.isRemoved()) return true;
            if (shot.tickCount < 200 && level.hasChunkAt(shot.blockPosition())) return false;
            shot.discard();
            return true;
        });
        blocks.entrySet().removeIf(e -> !level.hasChunkAt(e.getKey())
            || level.getBlockState(e.getKey()) != e.getValue().placed());
    }

    static void restore(ClientLevel level, Map<BlockPos, Placement> changes) {
        if (level != null) changes.forEach((pos, p) -> {
            if (level.hasChunkAt(pos) && level.getBlockState(pos) == p.placed())
                level.setBlock(pos, p.before(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        changes.clear();
    }

    private static void clear() {
        restore(level, blocks);
        shots.forEach(shot -> { if (!shot.isRemoved()) shot.discard(); });
        shots.clear();
        slots.clear();
        owner = null;
        level = null;
        waitForRelease = false;
    }

    public static boolean use(Minecraft mc) {
        if (owner == null || mc.player != owner || mc.level != level) return false;
        if (waitForRelease) return true;
        Inventory inventory = owner.getInventory();
        int slot = inventory.getSelectedSlot();
        ItemStack stack = slots.get(slot);
        if (stack == null || !inventory.getItem(slot).isEmpty()) return false;
        if (stack.getItem() instanceof BlockItem) {
            if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !place(level, owner, stack, hit, blocks)) return true;
        } else if (stack.is(Items.EGG) || stack.is(Items.BLUE_EGG) || stack.is(Items.BROWN_EGG)
                || stack.is(Items.SNOWBALL)) {
            launch(stack);
        } else {
            owner.displayClientMessage(Component.literal("Ghost preview only for this item"), true);
            return true;
        }
        stack.shrink(1);
        if (stack.isEmpty()) {
            slots.remove(slot);
            waitForRelease = true;
        }
        return true;
    }

    static boolean replay(LocalPlayer player, int slot, BlockHitResult hit) {
        ItemStack stack = virtual(player, slot);
        if (stack.isEmpty() || !place(level, player, stack, hit, blocks)) return false;
        stack.shrink(1);
        if (stack.isEmpty()) slots.remove(slot);
        player.swing(InteractionHand.MAIN_HAND, true);
        return true;
    }

    static boolean place(ClientLevel level, Player owner, ItemStack stack, BlockHitResult hit,
                         Map<BlockPos, Placement> blocks) {
        if (!(stack.getItem() instanceof BlockItem item)) return false;
        var context = new BlockPlaceContext(owner, InteractionHand.MAIN_HAND, stack, hit);
        BlockPos pos = context.getClickedPos().immutable();
        if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos)) return false;
        BlockState before = level.getBlockState(pos);
        if (!before.isAir()) return false;
        BlockState state = item.getBlock().getStateForPlacement(context);
        if (state == null || state.isAir() || !level.isUnobstructed(state, pos,
                net.minecraft.world.phys.shapes.CollisionContext.of(owner))) return false;
        if (!level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return false;
        blocks.put(pos, new Placement(before, state));
        var sound = state.getSoundType();
        owner.playSound(sound.getPlaceSound(), sound.getVolume(), sound.getPitch());
        return true;
    }

    private static void launch(ItemStack stack) {
        boolean snow = stack.is(Items.SNOWBALL);
        ThrowableItemProjectile shot = snow ? new Snowball(level, owner, stack.copyWithCount(1)) {
            @Override protected void onHit(HitResult hit) { handleEntityEvent((byte) 3); discard(); }
        } : new ThrownEgg(level, owner, stack.copyWithCount(1)) {
            @Override protected void onHit(HitResult hit) { handleEntityEvent((byte) 3); discard(); }
        };
        while (level.getEntity(nextId) != null) nextId--;
        shot.setId(nextId--);
        shot.shootFromRotation(owner, owner.getXRot(), owner.getYRot(), 0, 1.5f, 1);
        level.addEntity(shot);
        shots.add(shot);
        owner.playSound(snow ? SoundEvents.SNOWBALL_THROW : SoundEvents.EGG_THROW, 0.5f, 1);
    }
}
