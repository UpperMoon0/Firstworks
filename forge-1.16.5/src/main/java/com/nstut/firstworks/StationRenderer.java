package com.nstut.firstworks;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class StationRenderer<T extends VisibleStation> extends TileEntityRenderer<T> {
    private StationRenderer(TileEntityRendererDispatcher renderer) { super(renderer); }

    @SubscribeEvent public static void models(net.minecraftforge.client.event.ModelRegistryEvent event) {
        for (String model : StationView.PARTS)
            net.minecraftforge.client.model.ModelLoader.addSpecialModel(new net.minecraft.util.ResourceLocation("firstworks", "block/" + model));
    }

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            net.minecraft.client.renderer.RenderTypeLookup.setRenderLayer(ResinScar.collector.get(),
                    net.minecraft.client.renderer.RenderType.cutout());
            ClientRegistry.bindTileEntityRenderer(ManualStation.TYPE.get(), StationRenderer::new);
            ClientRegistry.bindTileEntityRenderer(WeavingLoom.TYPE.get(), StationRenderer::new);
            ClientRegistry.bindTileEntityRenderer(WorkshopBarrel.TYPE.get(), StationRenderer::new);
            ClientRegistry.bindTileEntityRenderer(CastingEntity.TYPE.get(), CastingRenderer::new);
            ClientRegistry.bindTileEntityRenderer(HeatStation.TYPE.get(), StationRenderer::new);
        });
    }

    static boolean hasStage(String name) {
        return Minecraft.getInstance().getModelManager().getModel(new net.minecraft.util.ResourceLocation(name))
                != Minecraft.getInstance().getModelManager().getMissingModel();
    }

    @Override public void render(T station, float partial, MatrixStack matrices,
                                 IRenderTypeBuffer buffers, int light, int overlay) {
        for (StationView.Part part : HeldWorkClient.parts(station, partial)) {
            matrices.pushPose();
            matrices.translate(part.x, part.y, part.z);
            matrices.mulPose(Vector3f.YP.rotationDegrees(part.rotation));
            matrices.mulPose(Vector3f.ZP.rotationDegrees(part.tilt));
            matrices.translate(part.offsetX, 0F, 0F);
            matrices.scale(part.scaleX, part.scaleY, part.scaleZ);
            matrices.translate(-.5F, -.5F, -.5F);
            Minecraft client = Minecraft.getInstance();
            net.minecraft.util.ResourceLocation key =
                    part.model.contains(":") ? new net.minecraft.util.ResourceLocation(part.model)
                            : new net.minecraft.util.ResourceLocation("firstworks", "block/" + part.model);
            net.minecraft.client.renderer.model.IBakedModel model = client.getModelManager().getModel(key);
            boolean surface = part.model.startsWith("barrel_");
            int tint = -1;
            if (surface) {
                net.minecraft.fluid.Fluid fluid = BarrelFluids.resolve(((BarrelView) station.display).fluid);
                if (fluid != null) {
                    BarrelView surfaceView = (BarrelView) station.display;
                    net.minecraftforge.fluids.FluidStack stack = new net.minecraftforge.fluids.FluidStack(
                            fluid, surfaceView.surfaceAmount, (net.minecraft.nbt.CompoundNBT) surfaceView.surfaceData);
                    model = new FabricModel(model, client.getTextureAtlas(net.minecraft.inventory.container.PlayerContainer.BLOCK_ATLAS)
                            .apply(fluid.getAttributes().getStillTexture(stack)));
                    tint = fluid.getAttributes().getColor(stack);
                }
            }
            if (LoomView.usesWood(part, station.secondary.isEmpty())) {
                model = new FabricModel(model, client.getBlockRenderer().getBlockModel(station.getBlockState()).getParticleIcon());
                if (part.highlighted) tint = LoomView.GOLD;
            } else if (station.display instanceof LoomView && !station.secondary.isEmpty()) {
                model = new FabricModel(model, client.getItemRenderer()
                        .getModel(station.secondary, client.level, null).getParticleIcon(), part);
                tint = part.highlighted ? LoomView.GOLD : client.getItemColors().getColor(station.secondary, 0);
            }
            client.getBlockRenderer().getModelRenderer().renderModel(matrices.last(),
                    buffers.getBuffer(surface ? net.minecraft.client.renderer.Atlases.translucentCullBlockSheet()
                            : net.minecraft.client.renderer.Atlases.cutoutBlockSheet()), station.getBlockState(),
                    model, ((tint >> 16) & 255) / 255F, ((tint >> 8) & 255) / 255F, (tint & 255) / 255F,
                    part.emissive ? 15728880 : light, overlay);
            matrices.popPose();
        }
        if (!(station.display instanceof LoomView))
            renderItem(station, matrices, buffers, light, overlay, station.secondary, station.display.secondaryPose());
        if (!(station.display instanceof ForgeStage) || !hasStage(((ForgeStage) station.display).model))
            renderItem(station, matrices, buffers, light, overlay, station.visible, station.pose(partial));
    }

    private static void renderItem(VisibleStation station, MatrixStack matrices, IRenderTypeBuffer buffers, int light, int overlay,
                                   net.minecraft.item.ItemStack stack, StationView.Pose pose) {
        if (stack.isEmpty()) return;
        float facing = station.facing();
        matrices.pushPose();
        matrices.translate(pose.x, pose.y, .5F);
        matrices.mulPose(Vector3f.YP.rotationDegrees(facing));
        matrices.translate(0F, 0F, pose.z - .5F);
        matrices.mulPose(Vector3f.YP.rotationDegrees(pose.rotation));
        if (pose.flat) matrices.mulPose(Vector3f.XP.rotationDegrees(90F));
        matrices.scale(pose.width, pose.height, pose.depth);
        light = Math.max(light & 0xffff, station.display.glow << 4) | (light & 0xffff0000);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemCameraTransforms.TransformType.FIXED,
                light, overlay, matrices, buffers);
        matrices.popPose();
    }
}
