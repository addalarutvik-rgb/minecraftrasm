package dev.glowify.client;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec2;

/** A client-world player with independent identity, inventory and vanilla movement. */
final class PracticePlayer extends AbstractClientPlayer {
    private final LocalPlayer original;

    PracticePlayer(ClientLevel level, LocalPlayer original) {
        super(level, new GameProfile(UUID.randomUUID(), "Rerun"));
        this.original = original;
        int id = -2000000;
        while (level.getEntity(id) != null) id--;
        setId(id);
        GameType.SURVIVAL.updatePlayerAbilities(getAbilities());
        setPos(original.getX(), original.getY(), original.getZ());
        setYRot(original.getYRot());
        setXRot(original.getXRot());
        setYHeadRot(getYRot());
        setYBodyRot(getYRot());
        setOldPosAndRot();
        setOnGround(true);
    }

    // Match the first-person camera. Head animation only updates at 20 Hz.
    @Override public float getViewYRot(float partialTick) { return getYRot(); }
    @Override public float getViewXRot(float partialTick) { return getXRot(); }

    @Override public GameType gameMode() { return GameType.SURVIVAL; }
    @Override public PlayerSkin getSkin() { return original.getSkin(); }
    @Override public boolean isEffectiveAi() { return true; }
    @Override public boolean canSimulateMovement() { return true; }
    @Override protected boolean isLocalClientAuthoritative() { return true; }

    // Spawning at the same coordinates must not push the original player away.
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}

    @Override public void tick() {
        if (!Rerun.recordTick(this)) return;
        setYHeadRot(getYRot());
        super.tick();
    }

    void drive(Input input, boolean sprint) {
        setSprinting(sprint);
        setShiftKeyDown(input.shift());
        setJumping(input.jump());
        Vec2 axis = new Vec2((input.left()?1:0) - (input.right()?1:0),
            (input.forward()?1:0) - (input.backward()?1:0)).normalized();
        float scale = input.shift() ? .3f : 1f;
        xxa = axis.x * scale;
        zza = axis.y * scale;
    }
}
