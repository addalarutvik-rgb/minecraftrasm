package dev.glowify.client;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class Rerun {
    private enum Mode { OFF, READY, RECORD, PLAY, LAND }
    private record Frame(Input keys, float yaw, float pitch, boolean sprint, int slot,
                         boolean attack, boolean mine, boolean use, boolean hold) {}
    private static final RerunTape<Frame> frames = new RerunTape<>();
    private static Mode mode = Mode.OFF;
    private static LocalPlayer body;
    private static ClientLevel world;
    private static RemotePlayer ghost;
    private static Vec3 origin;
    private static ItemStack token;
    private static int slot;
    private static boolean latch, attack, use, dispatching;
    private static Frame current;

    static void register() {
        ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(literal("rerun")
            .executes(c -> arm(Minecraft.getInstance()))
            .then(literal("cancel").executes(c -> {
                Minecraft mc = Minecraft.getInstance();
                boolean keep = recording();
                reset(mc, keep);
                message(mc, keep ? "Recording cancelled. Slimeball ready." : "Rerun cleared.");
                return 1;
            }))));
        ClientTickEvents.START_CLIENT_TICK.register(Rerun::start);
        ClientTickEvents.END_CLIENT_TICK.register(Rerun::end);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> reset(mc, false));
    }

    private static void message(Minecraft mc, String text) {
        mc.gui.setOverlayMessage(Component.literal(text), false);
    }

    private static int arm(Minecraft mc) {
        if (mc.player == null || mc.level == null) return 0;
        if (mode != Mode.OFF) {
            message(mc, "Rerun already active. Slimeball in slot " + (slot + 1));
            return 1;
        }
        Inventory inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) {
            int index = (inv.getSelectedSlot() + i) % 9;
            if (!GhostItems.display(inv, index, inv.getItem(index)).isEmpty()) continue;
            body = mc.player;
            world = mc.level;
            token = new ItemStack(Items.SLIME_BALL);
            slot = index;
            mode = Mode.READY;
            message(mc, "Right-click the slimeball in slot " + (slot + 1) + " to record.");
            return 1;
        }
        message(mc, "Free a hotbar slot for /rerun.");
        return 0;
    }

    static boolean reserved(int index) { return mode != Mode.OFF && slot == index; }

    static ItemStack display(Inventory inv, int index, ItemStack real) {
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
            if (recording()) use = true;
            return recording();
        }
        latch = true;
        if (recording()) {
            mc.setCameraEntity(body);
            ghost = null;
            mode = Mode.PLAY;
            message(mc, "Replaying " + frames.size() + " ticks");
        } else if (body.onGround() && !body.isPassenger() && !body.isUsingItem()
                   && body.getDeltaMovement().horizontalDistanceSqr() < .001) {
            origin = body.position();
            ghost = new RemotePlayer(world, body.getGameProfile());
            ghost.setPos(origin.x, origin.y, origin.z);
            ghost.setYRot(body.getYRot());
            ghost.setXRot(body.getXRot());
            ghost.setOldPosAndRot();
            ghost.setOnGround(true);
            mirror();
            mode = Mode.RECORD;
            mc.setCameraEntity(ghost);
            message(mc, "Runtime: 0");
        } else message(mc, "Stand still on a block to start recording.");
        return true;
    }

    private static void mirror() {
        for (int i = 0; i < 9; i++)
            ghost.getInventory().setItem(i, body.getInventory().getItem(i).copy());
        ghost.getInventory().setSelectedSlot(body.getInventory().getSelectedSlot());
    }

    public static Input input(Input physical) {
        if (recording() || playing()) return current == null ? Input.EMPTY : current.keys();
        return physical;
    }

    private static void start(Minecraft mc) {
        if (!mc.options.keyUse.isDown()) latch = false;
        if (mode == Mode.OFF) return;
        if (mc.player != body || world != mc.level || !body.isAlive() || body.isPassenger()
                || !body.getInventory().getItem(slot).isEmpty()) {
            reset(mc, false);
            return;
        }
        if (recording() && (mc.getCameraEntity() != ghost || body.position().distanceToSqr(origin) > .04)) {
            reset(mc, true);
            message(mc, "Recording cancelled because the starting position changed.");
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
            if (current.use()) actions.glowify$use();
        } finally { dispatching = false; }
    }

    private static void end(Minecraft mc) {
        if (mc.isPaused() || mode == Mode.OFF) return;
        if (recording()) {
            if (frames.size() >= 72000) {
                reset(mc, true);
                message(mc, "Recording cancelled at the one-hour limit.");
                return;
            }
            var k = mc.options;
            boolean keys = mc.screen == null;
            Input in = new Input(keys && k.keyUp.isDown(), keys && k.keyDown.isDown(),
                keys && k.keyLeft.isDown(), keys && k.keyRight.isDown(), keys && k.keyJump.isDown(),
                keys && k.keyShift.isDown(), keys && k.keySprint.isDown());
            boolean sprint = in.forward() && !in.shift() && (in.sprint() || ghost.isSprinting());
            frames.add(new Frame(in, ghost.getYRot(), ghost.getXRot(), sprint,
                body.getInventory().getSelectedSlot(), attack, keys && k.keyAttack.isDown(), use,
                keys && !latch && k.keyUse.isDown()));
            attack = use = false;
            mirror();
            simulate(in, sprint);
            if (frames.updateTimer()) message(mc, "Runtime: " + frames.size());
        } else if (playing()) {
            current = null;
            var result = frames.finishTick(body.onGround());
            if (result != RerunTape.Result.RUNNING) {
                boolean landed = result == RerunTape.Result.LANDED;
                reset(mc, !landed);
                message(mc, landed ? "Rerun complete." : "Landing timed out. Slimeball ready.");
            }
        }
    }

    // The camera player is never added to the world and has no client connection.
    private static void simulate(Input input, boolean sprint) {
        ghost.setOldPosAndRot();
        ghost.setSprinting(sprint);
        ghost.setShiftKeyDown(input.shift());
        boolean ground = ghost.onGround();
        Vec3 velocity = ghost.getDeltaMovement();
        double yaw = Math.toRadians(ghost.getYRot());
        if (ground && input.jump()) {
            double boost = sprint ? .2 : 0;
            velocity = new Vec3(velocity.x - Math.sin(yaw) * boost, .42, velocity.z + Math.cos(yaw) * boost);
        }
        ghost.setDeltaMovement(velocity);
        Vec3 axis = new Vec3((input.left()?1:0) - (input.right()?1:0), 0,
            (input.forward()?1:0) - (input.backward()?1:0)).normalize();
        float speed = (ground ? .1f : .02f) * (sprint ? 1.3f : 1f) * (input.shift() ? .3f : 1f);
        ghost.moveRelative(speed, axis.scale(.98));
        ghost.move(MoverType.SELF, ghost.getDeltaMovement());
        Vec3 v = ghost.getDeltaMovement();
        double drag = ground ? .546 : .91;
        ghost.setDeltaMovement(v.x * drag, (v.y - .08) * .98, v.z * drag);
    }

    private static void reset(Minecraft mc, boolean keep) {
        if (playing() && body == mc.player && mc.gameMode != null && world == mc.level) {
            mc.gameMode.stopDestroyBlock();
            if (body.isUsingItem()) mc.gameMode.releaseUsingItem(body);
        }
        if (ghost != null && mc.getCameraEntity() == ghost) mc.setCameraEntity(mc.player);
        ghost = null;
        current = null;
        frames.clear();
        use = attack = false;
        mode = keep ? Mode.READY : Mode.OFF;
        if (!keep) { body = null; world = null; token = null; }
    }
}
