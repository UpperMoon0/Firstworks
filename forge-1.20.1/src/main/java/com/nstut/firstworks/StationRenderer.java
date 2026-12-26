package com.nstut.firstworks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class StationRenderer implements BlockEntityRenderer<VisibleStation> {
    @SubscribeEvent public static void models(net.minecraftforge.client.event.ModelEvent.RegisterAdditional event) {
        for (net.minecraft.resources.ResourceLocation file : Minecraft.getInstance().getResourceManager()
                .listResources("models/forge_workpieces", id -> id.getPath().endsWith(".json")).keySet()) {
            String path = file.getPath();
            event.register(new net.minecraft.resources.ResourceLocation(file.getNamespace(),
                    path.substring("models/".length(), path.length() - ".json".length())));
        }
        for (String model : StationView.PARTS)
            event.register(new net.minecraft.resources.ResourceLocation("firstworks", "block/" + model));
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ManualStation.TYPE.get(), context -> new StationRenderer());
        event.registerBlockEntityRenderer(WeavingLoom.TYPE.get(), context -> new StationRenderer());
        event.registerBlockEntityRenderer(WorkshopBarrel.TYPE.get(), context -> new StationRenderer());
        event.registerBlockEntityRenderer(CastingEntity.TYPE.get(), context -> new CastingRenderer());
        event.registerBlockEntityRenderer(HeatStation.TYPE.get(), context -> new StationRenderer());
    }

    static boolean hasStage(String name) {
        return Minecraft.getInstance().getModelManager().getModel(new net.minecraft.resources.ResourceLocation(name))
                != Minecraft.getInstance().getModelManager().getMissingModel();
    }

    @Override public void render(VisibleStation station, float partial, PoseStack matrices,
                                 MultiBufferSource buffers, int light, int overlay) {
        for (StationView.Part part : HeldWorkClient.parts(station, partial)) {
            matrices.pushPose();
            matrices.translate(part.x, part.y, part.z);
            matrices.mulPose(Axis.YP.rotationDegrees(part.rotation));
            matrices.mulPose(Axis.ZP.rotationDegrees(part.tilt));
            matrices.translate(part.offsetX, 0F, 0F);
            matrices.scale(part.scaleX, part.scaleY, part.scaleZ);
            matrices.translate(-.5F, -.5F, -.5F);
            Minecraft client = Minecraft.getInstance();
            net.minecraft.resources.ResourceLocation key =
                    part.model.contains(":") ? new net.minecraft.resources.ResourceLocation(part.model)
                            : new net.minecraft.resources.ResourceLocation("firstworks", "block/" + part.model);
            net.minecraft.client.resources.model.BakedModel model = client.getModelManager().getModel(key);
            boolean surface = part.model.startsWith("barrel_");
            int tint = -1;
            if (surface) {
                net.minecraft.world.level.material.Fluid fluid = BarrelFluids.resolve(((BarrelView) station.display).fluid);
                if (fluid != null) {
                    BarrelView surfaceView = (BarrelView) station.display;
                    net.minecraftforge.fluids.FluidStack stack = new net.minecraftforge.fluids.FluidStack(
                            fluid, surfaceView.surfaceAmount, (net.minecraft.nbt.CompoundTag) surfaceView.surfaceData);
                    model = new FabricModel(model, client.getTextureAtlas(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS)
                            .apply(net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions.of(fluid).getStillTexture(stack)));
                    tint = net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions.of(fluid).getTintColor(stack);
                }
            }
            if (LoomView.usesWood(part, station.secondary.isEmpty())) {
                model = new FabricModel(model, client.getBlockRenderer().getBlockModel(station.getBlockState()).getParticleIcon());
                if (part.highlighted) tint = LoomView.GOLD;
            } else if (station.display instanceof LoomView && !station.secondary.isEmpty()) {
                model = new FabricModel(model, client.getItemRenderer()
                        .getModel(station.secondary, client.level, null, 0).getParticleIcon(), part);
                tint = part.highlighted ? LoomView.GOLD : client.getItemColors().getColor(station.secondary, 0);
            }
            client.getBlockRenderer().getModelRenderer().renderModel(matrices.last(),
                    buffers.getBuffer(surface ? net.minecraft.client.renderer.Sheets.translucentCullBlockSheet()
                            : net.minecraft.client.renderer.Sheets.cutoutBlockSheet()), station.getBlockState(),
                    model, ((tint >> 16) & 255) / 255F, ((tint >> 8) & 255) / 255F, (tint & 255) / 255F,
                    part.emissive ? 15728880 : light, overlay);
            matrices.popPose();
        }
        if (!(station.display instanceof LoomView))
            renderItem(station, matrices, buffers, light, overlay, station.secondary, station.display.secondaryPose());
        if (!(station.display instanceof ForgeStage) || !hasStage(((ForgeStage) station.display).model))
            renderItem(station, matrices, buffers, light, overlay, station.visible, station.pose(partial));
    }

    private static void renderItem(VisibleStation station, PoseStack matrices, MultiBufferSource buffers, int light, int overlay,
                                   net.minecraft.world.item.ItemStack stack, StationView.Pose pose) {
        if (stack.isEmpty()) return;
        float facing = station.facing();
        matrices.pushPose();
        matrices.translate(pose.x, pose.y, .5F);
        matrices.mulPose(Axis.YP.rotationDegrees(facing));
        matrices.translate(0F, 0F, pose.z - .5F);
        matrices.mulPose(Axis.YP.rotationDegrees(pose.rotation));
        if (pose.flat) matrices.mulPose(Axis.XP.rotationDegrees(90F));
        matrices.scale(pose.width, pose.height, pose.depth);
        light = Math.max(light & 0xffff, station.display.glow << 4) | (light & 0xffff0000);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED,
                light, overlay, matrices, buffers, station.getLevel(), 0);
        matrices.popPose();
    }
}
