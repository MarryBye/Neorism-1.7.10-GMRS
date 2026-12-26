package com.marrybye.neorism.client.audio;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

import com.marrybye.neorism.common.core.ModSounds;

/** One sound for as long as a player drinks. */
public final class FeedingSound extends MovingSound {

    private static final Map<Integer, FeedingSound> PLAYING = new HashMap<Integer, FeedingSound>();

    private final Entity entity;

    private FeedingSound(Entity entity) {
        super(new ResourceLocation(ModSounds.VAMPIRE_FEEDING));
        this.entity = entity;
        this.repeat = true;
        this.volume = 0.5F;
        this.update();
    }

    public static void set(Entity entity, int entityId, boolean feeding) {
        FeedingSound old = PLAYING.get(entityId);
        // The packet comes twice to the player who drinks.
        if (feeding && old != null && !old.donePlaying && old.entity == entity) return;
        PLAYING.remove(entityId);
        if (old != null) old.donePlaying = true;
        if (!feeding || entity == null) return;
        FeedingSound sound = new FeedingSound(entity);
        PLAYING.put(entityId, sound);
        Minecraft.getMinecraft()
            .getSoundHandler()
            .playSound(sound);
    }

    @Override
    public void update() {
        if (entity.isDead) donePlaying = true;
        xPosF = (float) entity.posX;
        yPosF = (float) entity.posY;
        zPosF = (float) entity.posZ;
    }
}
