package dev.glowify.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.*;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;

public final class NoColor {
    private static final Set<DyeColor> active = EnumSet.noneOf(DyeColor.class);
    private static double takeoff = Double.NaN;

    private static String selection() {
        return active.isEmpty() ? "off" : String.join(", ", active.stream().map(DyeColor::getName).toList());
    }

    private static final Map<String, DyeColor> colors = new LinkedHashMap<>();

    static void register() {
        for (DyeColor color : DyeColor.values()) colors.put(color.getName(), color);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { active.clear(); takeoff = Double.NaN; });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
            literal("nocolor").executes(ctx -> {
                ctx.getSource().sendFeedback(Component.literal("/nocolor <colors...|off> — currently "
                    + selection()));
                return 1;
            }).then(argument("color", StringArgumentType.greedyString()).suggests((ctx, builder) -> {
                String input = builder.getRemaining();
                int split = Math.max(input.lastIndexOf(' '), input.lastIndexOf(',')) + 1;
                var next = builder.createOffset(builder.getStart() + split);
                for (String color : colors.keySet()) if (color.startsWith(next.getRemainingLowerCase())) next.suggest(color);
                if (split == 0 && "off".startsWith(next.getRemainingLowerCase())) next.suggest("off");
                return next.buildFuture();
            }).executes(ctx -> {
                String input = StringArgumentType.getString(ctx, "color").trim().toLowerCase(Locale.ROOT)
                    .replace("grey", "gray").replaceAll("light\\s+(blue|gray)\\b", "light_$1");
                var requested = EnumSet.noneOf(DyeColor.class);
                if (!input.equals("off")) {
                    for (String name : input.split("[,\\s]+", -1)) {
                        DyeColor dye = colors.get(name);
                        if (dye == null) {
                            ctx.getSource().sendError(Component.literal("Unknown color '" + name + "'. Try /nocolor blue red"));
                            return 0;
                        }
                        requested.add(dye);
                    }
                }
                active.clear();
                active.addAll(requested);
                ctx.getSource().sendFeedback(Component.literal(active.isEmpty() ? "Color guard off"
                    : "Avoiding " + selection() + " and cobwebs."));
                return 1;
            }))));
    }

    static DyeColor colorOf(String path, MapColor map) {
        // Dye names take precedence over the map palette, including transparent glass.
        if (path.startsWith("light_blue_")) return DyeColor.LIGHT_BLUE;
        if (path.startsWith("light_gray_")) return DyeColor.LIGHT_GRAY;
        int split = path.indexOf('_');
        if (split > 0) {
            DyeColor named = colors.get(path.substring(0, split));
            if (named != null) return named;
        }
        for (DyeColor dye : colors.values()) if (dye.getMapColor() == map) return dye;
        if (map == MapColor.GRASS || map == MapColor.PLANT || map == MapColor.EMERALD) return DyeColor.GREEN;
        if (map == MapColor.FIRE || map == MapColor.NETHER) return DyeColor.RED;
        if (map == MapColor.WATER || map == MapColor.LAPIS) return DyeColor.BLUE;
        if (map == MapColor.DIAMOND || map == MapColor.ICE) return DyeColor.LIGHT_BLUE;
        if (map == MapColor.GOLD || map == MapColor.SAND) return DyeColor.YELLOW;
        if (map == MapColor.QUARTZ || map == MapColor.SNOW) return DyeColor.WHITE;
        if (map == MapColor.STONE || map == MapColor.DEEPSLATE) return DyeColor.GRAY;
        if (map == MapColor.METAL || map == MapColor.CLAY) return DyeColor.LIGHT_GRAY;
        if (map == MapColor.DIRT || map == MapColor.WOOD || map == MapColor.PODZOL) return DyeColor.BROWN;
        return null;
    }

    public static Vec3 limit(Entity entity, Vec3 move) {
        if (!(entity instanceof LocalPlayer player) || player != Minecraft.getInstance().player
                || player.isSpectator() || player.isPassenger()) return move;
        if (player.onGround() || Double.isNaN(takeoff)) takeoff = player.getY();
        if (active.isEmpty() || move.lengthSqr() == 0) return move;
        var level = player.level();
        AABB box = player.getBoundingBox();
        var hazards = new ArrayList<AABB>();
        AABB sweep = box.expandTowards(move).inflate(ColorCollision.GAP);
        for (BlockPos pos : BlockPos.betweenClosed(sweep.expandTowards(0, -0.5, 0))) {
            var state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (state.is(Blocks.COBWEB)) {
                hazards.add(new AABB(pos));
                continue;
            }
            String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            if (!active.contains(colorOf(path, state.getMapColor(level, pos)))) continue;
            var shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty()) shape = state.getShape(level, pos);
            if (shape.isEmpty()) hazards.add(ColorCollision.guard(box, move, new AABB(pos), takeoff));
            else for (AABB part : shape.toAabbs()) hazards.add(ColorCollision.guard(box, move, part.move(pos), takeoff));
        }
        return ColorCollision.clip(box, move, hazards);
    }
}
