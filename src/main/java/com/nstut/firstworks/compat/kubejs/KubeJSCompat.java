package com.nstut.firstworks.compat.kubejs;

import com.nstut.firstworks.content.barrel.BarrelRecipe;
import com.nstut.firstworks.content.barrel.BarrelBlockEntity;
import com.nstut.firstworks.content.loom.LoomBlockEntity;
import com.nstut.firstworks.content.loom.LoomRecipe;
import com.nstut.firstworks.content.SpinningRecipe;
import com.nstut.firstworks.content.brick_mold.BrickMoldBlockEntity;
import com.nstut.firstworks.content.brick_mold.BrickMoldingRecipe;
import com.nstut.firstworks.content.mortar.MortarBlockEntity;
import com.nstut.firstworks.content.MortarGrindingRecipe;
import com.nstut.firstworks.content.quern.QuernBlockEntity;
import com.nstut.firstworks.content.quern.QuernGrindingRecipe;
import com.nstut.firstworks.content.workshop.WorkshopBlockEntity;
import com.nstut.firstworks.content.workshop.WorkshopRecipe;
import dev.latvian.mods.kubejs.script.ScriptType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.fluids.FluidStack;

public final class KubeJSCompat {
    public static boolean fireStarting(ServerLevel level, BarrelBlockEntity barrel, ResourceLocation recipeId,
            BarrelRecipe recipe, ItemStack input, FluidStack inputFluid, ItemStack result, FluidStack outputFluid) {
        return FirstworksKubeEvents.BARREL_PROCESS_STARTING.post(ScriptType.SERVER,
                new BarrelProcessKubeEvent(level, barrel, recipeId, recipe, input, inputFluid, result, outputFluid))
                .interruptFalse();
    }

    public static void fireCompleted(ServerLevel level, BarrelBlockEntity barrel, ResourceLocation recipeId,
            BarrelRecipe recipe, ItemStack input, FluidStack inputFluid, ItemStack result, FluidStack outputFluid) {
        FirstworksKubeEvents.BARREL_PROCESS_COMPLETED.post(ScriptType.SERVER,
                new BarrelProcessKubeEvent(level, barrel, recipeId, recipe, input, inputFluid, result, outputFluid));
    }

    public static boolean fireLoomStarting(ServerLevel level, LoomBlockEntity loom, ResourceLocation recipeId,
            LoomRecipe recipe, ItemStack input, ItemStack result) {
        return FirstworksKubeEvents.LOOM_WEAVING_STARTING.post(ScriptType.SERVER,
                new LoomWeavingKubeEvent(level, loom, recipeId, recipe, input, result)).interruptFalse();
    }

    public static void fireLoomCompleted(ServerLevel level, LoomBlockEntity loom, ResourceLocation recipeId,
            LoomRecipe recipe, ItemStack input, ItemStack result) {
        FirstworksKubeEvents.LOOM_WEAVING_COMPLETED.post(ScriptType.SERVER,
                new LoomWeavingKubeEvent(level, loom, recipeId, recipe, input, result));
    }

    public static boolean fireSpindleStarting(ServerLevel level, Player player, ResourceLocation recipeId,
            SpinningRecipe recipe, ItemStack input, ItemStack result) {
        return FirstworksKubeEvents.SPINDLE_SPINNING_STARTING.post(ScriptType.SERVER,
                new SpindleSpinningKubeEvent(level, player, recipeId, recipe, input, result)).interruptFalse();
    }

    public static void fireSpindleCompleted(ServerLevel level, Player player, ResourceLocation recipeId,
            SpinningRecipe recipe, ItemStack input, ItemStack result) {
        FirstworksKubeEvents.SPINDLE_SPINNING_COMPLETED.post(ScriptType.SERVER,
                new SpindleSpinningKubeEvent(level, player, recipeId, recipe, input, result));
    }

    public static boolean fireBrickMoldingStarting(ServerLevel level, BrickMoldBlockEntity mold, ResourceLocation recipeId,
            BrickMoldingRecipe recipe, ItemStack input, ItemStack result) {
        return FirstworksKubeEvents.BRICK_MOLDING_STARTING.post(ScriptType.SERVER,
                new BrickMoldingKubeEvent(level, mold, recipeId, recipe, input, result)).interruptFalse();
    }

    public static void fireBrickMoldingCompleted(ServerLevel level, BrickMoldBlockEntity mold, ResourceLocation recipeId,
            BrickMoldingRecipe recipe, ItemStack input, ItemStack result) {
        FirstworksKubeEvents.BRICK_MOLDING_COMPLETED.post(ScriptType.SERVER,
                new BrickMoldingKubeEvent(level, mold, recipeId, recipe, input, result));
    }

    public static boolean fireMortarGrindingStarting(ServerLevel level, MortarBlockEntity mortar, ResourceLocation recipeId,
            MortarGrindingRecipe recipe, ItemStack input, ItemStack result) {
        return FirstworksKubeEvents.MORTAR_GRINDING_STARTING.post(ScriptType.SERVER,
                new MortarGrindingKubeEvent(level, mortar, recipeId, recipe, input, result)).interruptFalse();
    }

    public static void fireMortarGrindingCompleted(ServerLevel level, MortarBlockEntity mortar, ResourceLocation recipeId,
            MortarGrindingRecipe recipe, ItemStack input, ItemStack result) {
        FirstworksKubeEvents.MORTAR_GRINDING_COMPLETED.post(ScriptType.SERVER,
                new MortarGrindingKubeEvent(level, mortar, recipeId, recipe, input, result));
    }

    public static boolean fireHandheldMortarStarting(ServerLevel level, Player player, ResourceLocation recipeId,
            MortarGrindingRecipe recipe, ItemStack input, ItemStack result) {
        return FirstworksKubeEvents.MORTAR_GRINDING_STARTING.post(ScriptType.SERVER,
                new MortarGrindingKubeEvent(level, player, recipeId, recipe, input, result)).interruptFalse();
    }

    public static void fireHandheldMortarCompleted(ServerLevel level, Player player, ResourceLocation recipeId,
            MortarGrindingRecipe recipe, ItemStack input, ItemStack result) {
        FirstworksKubeEvents.MORTAR_GRINDING_COMPLETED.post(ScriptType.SERVER,
                new MortarGrindingKubeEvent(level, player, recipeId, recipe, input, result));
    }

    public static boolean fireQuernGrindingStarting(ServerLevel level, QuernBlockEntity quern,
            ResourceLocation recipeId, QuernGrindingRecipe recipe, ItemStack input, ItemStack result) {
        return FirstworksKubeEvents.QUERN_GRINDING_STARTING.post(ScriptType.SERVER,
                new QuernGrindingKubeEvent(level, quern, recipeId, recipe, input, result)).interruptFalse();
    }

    public static void fireQuernGrindingCompleted(ServerLevel level, QuernBlockEntity quern,
            ResourceLocation recipeId, QuernGrindingRecipe recipe, ItemStack input, ItemStack result) {
        FirstworksKubeEvents.QUERN_GRINDING_COMPLETED.post(ScriptType.SERVER,
                new QuernGrindingKubeEvent(level, quern, recipeId, recipe, input, result));
    }

    public static boolean fireWorkshopProcessingStarting(ServerLevel level, WorkshopBlockEntity workshop,
            ResourceLocation recipeId, WorkshopRecipe recipe, ItemStack input, ItemStack catalyst, ItemStack result) {
        return FirstworksKubeEvents.WORKSHOP_PROCESSING_STARTING.post(ScriptType.SERVER,
                new WorkshopProcessingKubeEvent(level, workshop, recipe.station(), recipeId, recipe,
                        input, catalyst, result)).interruptFalse();
    }

    public static void fireWorkshopProcessingCompleted(ServerLevel level, WorkshopBlockEntity workshop,
            ResourceLocation recipeId, WorkshopRecipe recipe, ItemStack input, ItemStack catalyst, ItemStack result) {
        FirstworksKubeEvents.WORKSHOP_PROCESSING_COMPLETED.post(ScriptType.SERVER,
                new WorkshopProcessingKubeEvent(level, workshop, recipe.station(), recipeId, recipe,
                        input, catalyst, result));
    }

    private KubeJSCompat() {}
}
