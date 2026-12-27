package com.nstut.firstworks;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.SoundType;

/** The same event instances back block properties and the loader registry. */
public final class SoundBank {
    private SoundBank() {}

    static void init() {
        // Trigger static registration before the loader freezes its registry.
    }

    public static final SoundEvent POUND = FirstworksSounds.event("pound");
    public static final SoundEvent GRIND = FirstworksSounds.event("grind");
    public static final SoundEvent QUERN = FirstworksSounds.event("quern");
    public static final SoundEvent SPIN = FirstworksSounds.event("spin");
    public static final SoundEvent TWINE = FirstworksSounds.event("twine");
    public static final SoundEvent SHUTTLE = FirstworksSounds.event("shuttle");
    public static final SoundEvent CLOTH = FirstworksSounds.event("cloth");
    public static final SoundEvent SHEAR = FirstworksSounds.event("shear");
    public static final SoundEvent BELLOWS = FirstworksSounds.event("bellows");
    public static final SoundEvent HAMMER = FirstworksSounds.event("hammer");
    public static final SoundEvent QUENCH = FirstworksSounds.event("quench");
    public static final SoundEvent SHATTER = FirstworksSounds.event("shatter");
    public static final SoundEvent CAST = FirstworksSounds.event("cast");
    public static final SoundEvent IGNITE = FirstworksSounds.event("ignite");
    public static final SoundEvent FIRE = FirstworksSounds.event("fire");
    public static final SoundEvent CLAY = FirstworksSounds.event("clay");
    public static final SoundEvent LOAD_CLAY = FirstworksSounds.event("load_clay");
    public static final SoundEvent WHEEL = FirstworksSounds.event("wheel");
    public static final SoundEvent CHARCOAL = FirstworksSounds.event("charcoal");
    public static final SoundEvent BARK = FirstworksSounds.event("bark");
    public static final SoundEvent TAP_MOUNT = FirstworksSounds.event("tap_mount");
    public static final SoundEvent RESIN_DRIP = FirstworksSounds.event("resin_drip");
    public static final SoundEvent RESIN = FirstworksSounds.event("resin");
    public static final SoundEvent OPEN = FirstworksSounds.event("open");
    public static final SoundEvent CLOSE = FirstworksSounds.event("close");
    public static final SoundEvent POUR = FirstworksSounds.event("pour");
    public static final SoundEvent FILL = FirstworksSounds.event("fill");
    public static final SoundEvent BOTTLE = FirstworksSounds.event("bottle");
    public static final SoundEvent INSERT = FirstworksSounds.event("insert");
    public static final SoundEvent COLLECT = FirstworksSounds.event("collect");
    public static final SoundEvent FINISH = FirstworksSounds.event("finish");
    public static final SoundEvent STONE = FirstworksSounds.event("stone");
    public static final SoundEvent WOOD = FirstworksSounds.event("wood");
    public static final SoundEvent SPLINTER = FirstworksSounds.event("splinter");
    public static final SoundEvent ROCK = FirstworksSounds.event("rock");
    public static final SoundEvent BREAK_ROCK = FirstworksSounds.event("break_rock");
    public static final SoundEvent STEP_WOOD = FirstworksSounds.event("step_wood");
    public static final SoundEvent STEP_ROCK = FirstworksSounds.event("step_rock");
    public static final SoundEvent STEP_COAL = FirstworksSounds.event("step_coal");
    public static final SoundEvent SMOTHER = FirstworksSounds.event("smother");

    public static final SoundType TIMBER = new SoundType(.85F, 1F, SPLINTER, STEP_WOOD, WOOD, WOOD, STEP_WOOD);
    public static final SoundType MASONRY = new SoundType(.85F, 1F, BREAK_ROCK, STEP_ROCK, ROCK, POUND, STEP_ROCK);
    public static final SoundType COAL = new SoundType(.75F, 1F, CHARCOAL, STEP_COAL, CHARCOAL, STEP_COAL, STEP_COAL);
    public static final SoundType STICKY = new SoundType(.6F, 1F, RESIN, RESIN, RESIN, RESIN, RESIN);
}
