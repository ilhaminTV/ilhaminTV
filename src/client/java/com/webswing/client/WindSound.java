package com.webswing.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** Viento que sube de volumen y tono con la velocidad. */
public class WindSound extends AbstractTickableSoundInstance {
    private final LocalPlayer player;
    private int quietTicks;

    public WindSound(LocalPlayer player) {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, player.getRandom());
        this.player = player;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01f;
        follow();
    }

    private void follow() {
        this.x = player.getX();
        this.y = player.getY();
        this.z = player.getZ();
    }

    @Override
    public void tick() {
        double speed = CinematicCamera.INSTANCE.speed;
        quietTicks = speed < 0.4 ? quietTicks + 1 : 0;
        if (player.isRemoved() || quietTicks > 40) {
            stop();
            return;
        }
        follow();
        float target = Mth.clamp((float) (speed - 0.4) * 0.5f, 0.01f, 0.9f);
        this.volume += (target - this.volume) * 0.2f;
        this.pitch = 0.85f + Mth.clamp((float) speed * 0.18f, 0f, 0.5f);
    }
}
