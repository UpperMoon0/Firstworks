package com.nstut.firstworks;

/** Feedback emitted only after an action is accepted. Loader adapters supply available sounds. */
enum StationCue {
    LOOM_LOAD(Sound.WOOL_PLACE, .65F, 1.15F),
    STROKE(Sound.UI_LOOM_SELECT_PATTERN, .8F, 1),
    WITHDRAW(Sound.ITEM_PICKUP, .5F, 1),
    MOLD_LOAD(Sound.GRAVEL_PLACE, .7F, 1),
    MOLD_TAKE(Sound.ITEM_PICKUP, .6F, 1.1F),
    PRESS(Sound.MUD_HIT, .8F, .85F, 7, .22, .18, .04, .12, .025),
    MORTAR_LOAD(Sound.STONE_PLACE, .55F, 1.15F),
    MORTAR_TAKE(Sound.ITEM_PICKUP, .55F, 1.15F),
    GRIND(Sound.GRINDSTONE_USE, .35F, .78F, 1, .25, .08, .02, .08, .006),
    CRUSH(Sound.STONE_HIT, .35F, 1.05F, 4, .25, .08, .02, .08, .006),
    CRANK(Sound.GRINDSTONE_USE, .38F, .72F, 3, .55, .14, .03, .14, .015),
    QUERN_DONE(Sound.PLAYER_LEVELUP, .25F, 1.55F),
    BATCH_ONE(Sound.BRUSH_GENERIC, .45F, .98F),
    BATCH_TWO(Sound.BRUSH_GENERIC, .45F, 1.06F),
    BATCH_THREE(Sound.BRUSH_GENERIC, .45F, 1.14F),
    SHAPE(Sound.BRUSH_GENERIC, .45F, 1.15F),
    IGNITE(Sound.FLINTANDSTEEL_USE, 1, 1),
    CAST(Sound.FIRECHARGE_USE, .55F, .85F),
    SMASH(Sound.ANVIL_HIT, .45F, 1.35F),
    DRAW(Sound.ANVIL_HIT, .45F, 1.5F),
    BEND(Sound.ANVIL_HIT, .45F, .85F),
    FLATTEN(Sound.ANVIL_HIT, .45F, 1.15F),
    BELLOWS(Sound.WIND_CHARGE_BURST, .61F, .75F),
    COMPLETE(Sound.PLAYER_LEVELUP, .22F, 1.65F);

    enum Sound {
        WOOL_PLACE, UI_LOOM_SELECT_PATTERN, ITEM_PICKUP, GRAVEL_PLACE, MUD_HIT, STONE_PLACE,
        GRINDSTONE_USE, STONE_HIT, PLAYER_LEVELUP, BRUSH_GENERIC, FLINTANDSTEEL_USE, FIRECHARGE_USE,
        ANVIL_HIT, WIND_CHARGE_BURST
    }

    final Sound sound;
    final float volume, pitch;
    final int fragments;
    final double height, dx, dy, dz, speed;

    StationCue(Sound sound, float volume, float pitch) {
        this(sound, volume, pitch, 0, 0, 0, 0, 0, 0);
    }

    StationCue(Sound sound, float volume, float pitch, int fragments, double height,
               double dx, double dy, double dz, double speed) {
        this.sound = sound;
        this.volume = volume;
        this.pitch = pitch;
        this.fragments = fragments;
        this.height = height;
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
        this.speed = speed;
    }

    enum Particle { CLOUD, FLAME, CRIT, ITEM, SMOKE, LAVA }

    interface Burst {
        void send(Particle type, double x, double y, double z, int count,
                  double spreadX, double spreadY, double spreadZ, double speed);
    }

    void particles(Burst target, int facingX, int facingZ) {
        if (fragments > 0) target.send(Particle.ITEM, .5, height, .5, fragments, dx, dy, dz, speed);
        else if (sound == Sound.ANVIL_HIT && this != SMASH) target.send(Particle.CRIT, .5, .72, .5, 3, .12, .02, .12, .02);
        else if (this == BELLOWS) {
            target.send(Particle.CLOUD, .5 + facingX * .48, .34, .5 + facingZ * .48, 5, .045, .025, .045, .018);
            target.send(Particle.FLAME, .5 + facingX, .42, .5 + facingZ, 3, .10, .07, .10, .01);
        }
    }

    interface Ambient {
        void add(Particle type, double height, double vx, double vy, double vz);
    }

    static void ambient(StationView view, java.util.function.IntUnaryOperator roll,
                        java.util.function.DoubleSupplier random, Ambient target) {
        if (view.smoking() && roll.applyAsInt(3) == 0) target.add(Particle.SMOKE, 1.02, 0, .035, 0);
        if (view.flameChance() > 0 && roll.applyAsInt(view.flameChance()) == 0)
            target.add(Particle.FLAME, .70, (random.getAsDouble() - .5) * .01, .012, (random.getAsDouble() - .5) * .01);
        if (view.sparkChance() > 0 && roll.applyAsInt(view.sparkChance()) == 0)
            target.add(Particle.LAVA, .73, 0, 0, 0);
    }

    static StationCue strike(String action) {
        return "draw".equals(action) ? DRAW : "bend".equals(action) ? BEND : FLATTEN;
    }
}
