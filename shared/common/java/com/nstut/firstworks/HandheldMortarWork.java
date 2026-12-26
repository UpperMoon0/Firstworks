package com.nstut.firstworks;

import java.util.WeakHashMap;

/** Server-owned staged handwork shared by the portable Minecraft adapters. */
abstract class HandheldMortarWork<L, P, S> {
    static final int USE_TICKS = 72000;
    private final WeakHashMap<P, Batch<L,S>> sessions = new WeakHashMap<>();

    abstract L level(P player);
    abstract S main(P player);
    abstract S off(P player);
    abstract boolean eligible(P player);
    abstract boolean same(S a, S b);
    abstract S snapshot(S stack, int count);
    abstract int count(S stack);
    abstract ManualRecipe recipe(L level, S input);
    abstract boolean event(P player, ManualRecipe recipe, S input, boolean before);
    abstract void transfer(P player, S input, ManualRecipe recipe);
    abstract long time(L level);
    abstract void cue(P player, boolean crush, boolean finished);
    abstract void hint(P player, String key, Object... args);

    static final class Batch<L,S> {
        final L level;
        final S tool, input, snapshot;
        final ManualRecipe recipe;
        final int[] stages;
        int stage, progress, tapTicks;
        long lastWork = Long.MIN_VALUE;
        boolean started, cancelled;
        Batch(L level, S tool, S input, S snapshot, ManualRecipe recipe) {
            this.level=level; this.tool=tool; this.input=input; this.snapshot=snapshot; this.recipe=recipe;
            if (recipe.mortarStages != null) stages=recipe.mortarStages.clone();
            else if (recipe.crushes > 0 && recipe.work > 0) stages=new int[]{recipe.crushes, -recipe.work};
            else stages=new int[]{recipe.crushes > 0 ? recipe.crushes : -recipe.work};
        }
        boolean crush() { return stages[stage] > 0; }
    }

    private Batch<L,S> active(P player) {
        Batch<L,S> batch = sessions.get(player);
        if (batch != null && (!eligible(player) || level(player) != batch.level || main(player) != batch.tool
                || off(player) != batch.input || count(batch.input) != count(batch.snapshot)
                || !same(batch.input,batch.snapshot) || recipe(batch.level,batch.input) != batch.recipe)) {
            sessions.remove(player);
            return null;
        }
        return batch;
    }

    void validate(P player) { active(player); }

    Object resultName(ManualRecipe recipe) { return recipe.result; }
    Object inputName(S input) { return input; }

    void observe(P player, S stack) {
        Batch<L,S> batch = active(player);
        S input = off(player);
        if (main(player) == stack && Handwork.previewChanged(player, stack, input, count(input), time(level(player)))
                && batch == null && count(input) > 0) preview(player, input, recipe(level(player), input));
    }

    private void preview(P player, S input, ManualRecipe match) {
        if (count(input) == 0) hint(player, "hint.firstworks.handheld_mortar.empty");
        else if (match != null) hint(player, "hint.firstworks.handheld_mortar.preview",
                match.required, inputName(input), match.yieldCount, resultName(match));
        else {
            ManualRecipe larger = recipe(level(player), snapshot(input, 64));
            if (larger == null) hint(player, "hint.firstworks.handheld_mortar.invalid");
            else hint(player, "hint.firstworks.handheld_mortar.short", larger.required);
        }
    }

    boolean begin(P player) {
        if (!eligible(player)) return false;
        Batch<L,S> batch=active(player);
        if (batch == null) {
            S input=off(player);
            ManualRecipe recipe=recipe(level(player),input);
            if (recipe == null) { preview(player, input, null); return false; }
            batch=new Batch<>(level(player),main(player),input,snapshot(input,count(input)),recipe);
            sessions.put(player,batch);
        }
        if (batch.cancelled) { hint(player,"hint.firstworks.cancelled"); return false; }
        PortSettings settings = PortSettings.active;
        batch.tapTicks = Handwork.tapTicks(player, settings.mortarTapTicks, settings.mortarTapMin, settings.mortarTapMax);
        progress(player,batch);
        return true;
    }

    // Return true to terminate the active use gesture when invalid, cancelled or complete/stage changes.
    boolean tick(P player, S stack, int remaining) {
        Batch<L,S> batch=active(player);
        if (batch == null || batch.tool != stack) return true;
        // Count the current tick. Minecraft decrements remaining time after this callback.
        if (USE_TICKS - remaining + 1 <= batch.tapTicks) return false;
        if (batch.crush()) {
            if (time(batch.level) % 8 == 0) hint(player,"hint.firstworks.handheld_mortar.tap");
            return false;
        }
        return work(player,batch,false);
    }

    void release(P player, S stack, int remaining) {
        Batch<L,S> batch=active(player);
        int elapsed=USE_TICKS - remaining;
        if (batch != null && batch.tool == stack && elapsed >= 0 && elapsed <= batch.tapTicks && batch.crush())
            work(player,batch,true);
    }

    private void progress(P player, Batch<L,S> batch) {
        hint(player, batch.crush() ? "hint.firstworks.handheld_mortar.tap" : "hint.firstworks.handheld_mortar.hold",
                batch.stage+1, batch.stages.length, batch.progress, Math.abs(batch.stages[batch.stage]),
                Handwork.bar(batch.progress, Math.abs(batch.stages[batch.stage])), batch.recipe.yieldCount,
                resultName(batch.recipe));
    }

    private boolean work(P player, Batch<L,S> batch, boolean crush) {
        if (batch.cancelled || batch.crush() != crush) return false;
        long now=time(batch.level);
        if (now == batch.lastWork || (crush && batch.lastWork != Long.MIN_VALUE && now-batch.lastWork < 4)) return false;
        if (!batch.started) {
            if (event(player,batch.recipe,snapshot(batch.input,batch.recipe.required),true)) {
                batch.cancelled=true;
                hint(player,"hint.firstworks.cancelled");
                return true;
            }
            if (active(player) != batch) return true;
            batch.started=true;
        }
        batch.lastWork=now;
        if (crush || now%8==0) cue(player,crush,false);
        if (++batch.progress < Math.abs(batch.stages[batch.stage])) {
            if (crush || batch.progress%5==0) progress(player,batch);
            return false;
        }
        batch.progress=0;
        if (++batch.stage < batch.stages.length) { progress(player,batch); return true; }
        sessions.remove(player);
        S consumed=snapshot(batch.input,batch.recipe.required);
        transfer(player,batch.input,batch.recipe);
        event(player,batch.recipe,consumed,false);
        cue(player,crush,true);
        return true;
    }
}
