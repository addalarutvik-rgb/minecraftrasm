package dev.glowify.client;

import dev.glowify.client.MacroStore.Frame;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class Rerun {
    private enum Mode { OFF, READY, RECORD, PLAY, LAND }
    static final MacroStore macros = new MacroStore(FabricLoader.getInstance().getConfigDir().resolve("glowify/reruns"));
    private static boolean menuPending;
    static final Path HUD_FILE = FabricLoader.getInstance().getConfigDir().resolve("glowify/ghost-hud.properties");
    static GhostHud hud = GhostHud.load(HUD_FILE);
    private static String coordinates = "", angles = "";
    private static float lastYaw, lastPitch;
    private static final RerunTape<Frame> frames = new RerunTape<>();
    private static Mode mode = Mode.OFF;
    private static LocalPlayer body;
    private static ClientLevel world;
    private static PracticePlayer ghost;
    private static Vec3 origin;
    private static ItemStack token;
    private static int slot;
    private static boolean latch, attack, use, dispatching;
    private static Frame current;
    private static final PracticeBlocks practice = new PracticeBlocks();
    private static MacroStore.Place placement;
    private static int placementSlot, skipped;
    private static BlockPos startBlock;

    static void register() {
        FabricLoader.getInstance().getModContainer("glowify").ifPresent(mod -> {
            try {
                macros.backupForVersion(mod.getMetadata().getVersion().getFriendlyString());
            } catch (IOException ex) {
                System.getLogger("Glowify").log(System.Logger.Level.WARNING, "Could not back up saved reruns", ex);
            }
        });
        ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(literal("rerun")
            .executes(c -> arm(Minecraft.getInstance(), Items.SLIME_BALL))
            .then(literal("macro").executes(c -> arm(Minecraft.getInstance(), Items.MAGMA_CREAM)))
            .then(literal("menu").executes(c -> {
                if (recording() || playing()) {
                    c.getSource().sendError(Component.literal("Finish the run or use /rerun cancel first."));
                    return 0;
                }
                menuPending = true;
                return 1;
            }))
            .then(literal("cancel").executes(c -> {
                Minecraft mc = Minecraft.getInstance();
                boolean keep = recording();
                reset(mc, keep);
                message(mc, keep ? "Recording cancelled. Right-click to retry." : "Rerun cleared.");
                return 1;
            }))));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("glowify", "practice_xyz"), (graphics, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!recording() || ghost == null || ghost.isRemoved() || mc.getCameraEntity() != ghost
                    || mc.options.hideGui || mc.screen != null) return;
            float yaw = ghost.getYRot(), pitch = ghost.getXRot();
            if (angles.isEmpty() || yaw != lastYaw || pitch != lastPitch) {
                angles = GhostHud.angles(yaw, pitch);
                lastYaw = yaw;
                lastPitch = pitch;
            }
            GhostHudScreen.drawHud(graphics, mc.font, hud, coordinates, angles);
        });
        ClientTickEvents.START_CLIENT_TICK.register(Rerun::start);
        ClientTickEvents.END_CLIENT_TICK.register(Rerun::end);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> reset(mc, false));
    }

    private static void message(Minecraft mc, String text) {
        mc.gui.setOverlayMessage(Component.literal(text), false);
    }

    private static int arm(Minecraft mc, net.minecraft.world.item.Item item) {
        if (mc.player == null || mc.level == null) return 0;
        if (mode == Mode.READY) {
            refreshSlot(mc);
            if (slot < 0) { message(mc, "Free a hotbar slot for the rerun control."); return 0; }
            token = new ItemStack(item);
            message(mc, "Right-click " + token.getHoverName().getString() + " in slot " + (slot + 1));
            return 1;
        }
        if (mode != Mode.OFF) {
            message(mc, "Rerun active. Finish or cancel it first.");
            return 1;
        }
        Inventory inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) {
            int index = (inv.getSelectedSlot() + i) % 9;
            if (!GhostItems.display(inv, index, inv.getItem(index)).isEmpty()) continue;
            body = mc.player;
            world = mc.level;
            token = new ItemStack(item);
            slot = index;
            mode = Mode.READY;
            message(mc, "Right-click " + token.getHoverName().getString() + " in slot " + (slot + 1) + " to record.");
            return 1;
        }
        message(mc, "Free a hotbar slot for /rerun.");
        return 0;
    }

    static boolean reserved(int index) { return token != null && slot == index; }

    static ItemStack display(Inventory inv, int index, ItemStack real) {
        if (recording() && index >= 0 && index < 9 && !reserved(index)
                && (inv == body.getInventory() || inv == ghost.getInventory()))
            return practice.stack(body, index);
        return reserved(index) && real.isEmpty() && (inv == body.getInventory()
            || ghost != null && inv == ghost.getInventory()) ? token : real;
    }

    public static boolean heldUse() { return current != null && current.hold(); }

    public static boolean recording() { return mode == Mode.RECORD; }
    public static boolean playing() { return mode == Mode.PLAY || mode == Mode.LAND; }

    public static boolean turn(Entity target, double dx, double dy) {
        if (target != body) return false;
        if (recording()) ghost.turn(dx, dy);
        return recording() || playing();
    }

    public static boolean interceptAttack(boolean initial) {
        if (dispatching) return false;
        if (recording() && initial) attack = true;
        return recording() || playing();
    }

    public static boolean interceptUse(Minecraft mc) {
        if (dispatching) return false;
        if (latch) return true;
        if (playing()) return true;
        if (body == null || body != mc.player) return false;
        if (body.getInventory().getSelectedSlot() != slot) {
            if (recording()) {
                int selected = body.getInventory().getSelectedSlot();
                if (practice.isBlock(body, selected)) {
                    if (placement == null) {
                        placementSlot = selected;
                        placement = practice.preview(world, body, ghost, selected, startBlock);
                    }
                } else use = true;
            }
            return recording();
        }
        latch = true;
        if (recording()) {
            if (token.is(Items.MAGMA_CREAM)) {
                if (frames.size() == 0) return true;
                try {
                    String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("'Run 'yyyy-MM-dd HH:mm:ss"));
                    macros.save(name, frames.snapshot());
                    reset(mc, false);
                    message(mc, "Saved " + name + " — /rerun menu");
                } catch (IOException ex) {
                    System.getLogger("Glowify").log(System.Logger.Level.ERROR, "Cannot save recording", ex);
                    message(mc, "Save failed. Recording continues. Right-click to retry.");
                }
                return true;
            }
            removePracticePlayer(mc);
            mode = Mode.PLAY;
            message(mc, "Replaying " + frames.size() + " ticks");
        } else if (body.onGround() && !body.isPassenger() && !body.isUsingItem()
                   && body.getDeltaMovement().horizontalDistanceSqr() < .001) {
            origin = body.position();
            startBlock = body.blockPosition();
            body.xxa = body.zza = 0;
            body.setJumping(false);
            ghost = new PracticePlayer(world, body);
            mirror();
            world.addEntity(ghost);
            mode = Mode.RECORD;
            mc.setCameraEntity(ghost);
            updateCoordinates();
            message(mc, "Runtime: 0");
        } else message(mc, "Stand still on a block to start recording.");
        return true;
    }

    private static void mirror() {
        for (int i = 0; i < 9; i++)
            ghost.getInventory().setItem(i, practice.stack(body, i).copy());
        ghost.getInventory().setSelectedSlot(body.getInventory().getSelectedSlot());
    }

    public static Input input(Input physical) {
        if (recording() || playing()) return current == null ? Input.EMPTY : current.keys();
        return physical;
    }

    private static void updateCoordinates() {
        coordinates = GhostHud.xyz(ghost.getX(), ghost.getY(), ghost.getZ());
    }

    static boolean playSaved(Minecraft mc, MacroStore.Entry entry) throws IOException {
        if (mc.player == null || mc.level == null || !mc.player.isAlive() || mc.player.isPassenger()
                || mc.player.isUsingItem() || playing() || recording()) return false;
        var saved = macros.read(entry.id());
        reset(mc, false);
        body = mc.player;
        world = mc.level;
        slot = -1;
        startBlock = body.blockPosition();
        saved.forEach(frames::add);
        mode = Mode.PLAY;
        message(mc, "Playing " + entry.name());
        return true;
    }

    // The real inventory may change while a practice control is on the hotbar.
    // Keep the run even if the player temporarily fills every slot.
    private static void refreshSlot(Minecraft mc) {
        Inventory inv = body.getInventory();
        if (slot >= 0 && inv.getItem(slot).isEmpty()) return;
        int old = slot;
        slot = -1;
        for (int i = 0; i < 9; i++) {
            int candidate = (inv.getSelectedSlot() + i) % 9;
            if (GhostItems.display(inv, candidate, inv.getItem(candidate)).isEmpty()) {
                slot = candidate;
                break;
            }
        }
        if (slot >= 0) message(mc, "Rerun control moved to slot " + (slot + 1));
        else if (old >= 0)
            message(mc, "Free a hotbar slot for the rerun control.");
    }

    private static void start(Minecraft mc) {
        if (menuPending && mc.screen == null) {
            menuPending = false;
            if (mc.player != null && !recording() && !playing()) mc.setScreen(new RerunMenu());
        }
        if (!mc.options.keyUse.isDown()) latch = false;
        if (mode == Mode.OFF) return;
        if (mc.player != body || world != mc.level || !body.isAlive() || body.isPassenger()) {
            reset(mc, false);
            return;
        }
        if (token != null && !playing()) refreshSlot(mc);
        if (recording() && (ghost.isRemoved() || !ghost.isAlive() || mc.getCameraEntity() != ghost || body.position().distanceToSqr(origin) > .04)) {
            reset(mc, true);
            message(mc, "Recording cancelled. Practice player or starting position changed.");
            return;
        }
        if (mode != Mode.PLAY || mc.isPaused() || mc.screen != null) return;
        current = frames.next();
        if (current == null) {
            mode = Mode.LAND;
            return;
        }
        body.setYRot(current.yaw());
        body.setXRot(current.pitch());
        body.setSprinting(current.sprint());
        body.getInventory().setSelectedSlot(current.slot());
        mc.gameRenderer.pick(1.0F);
        dispatching = true;
        try {
            var actions = (dev.glowify.client.mixin.RerunActions) mc;
            if (current.attack()) actions.glowify$attack();
            actions.glowify$mine(current.mine());
            if (current.place() != null) {
                if (!PracticeBlocks.replay(mc, body, startBlock, current.slot(), current.place())) skipped++;
            } else if (current.use()) actions.glowify$use();
        } finally { dispatching = false; }
    }

    // Capture exactly one frame per practice entity tick, before vanilla travel.
    static boolean recordTick(PracticePlayer player) {
        if (!recording() || ghost != player) return false;
        Minecraft mc = Minecraft.getInstance();
        if (frames.size() >= MacroStore.MAX_TICKS) {
            reset(mc, true);
            message(mc, "Recording cancelled at the one-hour limit.");
            return false;
        }
        var k = mc.options;
        boolean keys = mc.screen == null;
        Input in = new Input(keys && k.keyUp.isDown(), keys && k.keyDown.isDown(),
            keys && k.keyLeft.isDown(), keys && k.keyRight.isDown(), keys && k.keyJump.isDown(),
            keys && k.keyShift.isDown(), keys && k.keySprint.isDown());
        boolean sprint = in.forward() && !in.shift() && (in.sprint() || ghost.isSprinting());
        int selected = placement == null ? body.getInventory().getSelectedSlot() : placementSlot;
        frames.add(new Frame(in, ghost.getYRot(), ghost.getXRot(), sprint,
            selected, attack, keys && k.keyAttack.isDown(), placement == null && use,
            keys && !latch && k.keyUse.isDown(), placement));
        placement = null;
        attack = use = false;
        mirror();
        ghost.drive(in, sprint);
        if (frames.updateTimer()) message(mc, slot < 0 ? "Free a hotbar slot for the rerun control." : "Runtime: " + frames.size());
        return true;
    }

    private static void end(Minecraft mc) {
        if (mc.isPaused()) return;
        if (recording()) updateCoordinates();
        if (playing()) {
            current = null;
            var result = frames.finishTick(body.onGround());
            if (result != RerunTape.Result.RUNNING) {
                boolean landed = result == RerunTape.Result.LANDED;
                String summary = landed ? "Rerun complete." : "Landing timed out.";
                if (skipped > 0) summary += " Skipped placements: " + skipped;
                reset(mc, !landed && token != null);
                message(mc, summary);
            }
        }
    }

    private static void removePracticePlayer(Minecraft mc) {
        if (ghost == null) return;
        practice.clear(world);
        placement = null;
        if (mc.getCameraEntity() == ghost) mc.setCameraEntity(mc.player);
        if (!ghost.isRemoved()) ghost.discard();
        ghost = null;
    }

    private static void reset(Minecraft mc, boolean keep) {
        if (playing() && body == mc.player && mc.gameMode != null && world == mc.level) {
            mc.gameMode.stopDestroyBlock();
            if (body.isUsingItem()) mc.gameMode.releaseUsingItem(body);
        }
        removePracticePlayer(mc);
        current = null;
        menuPending = false;
        frames.clear();
        skipped = 0;
        use = attack = false;
        mode = keep ? Mode.READY : Mode.OFF;
        if (!keep) { body = null; world = null; token = null; }
    }
}
