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
        for (String model : StationView.PARTS)
            event.register(new net.minecraft.resources.ResourceLocation("firstworks", "block/" + model));
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ManualStation.TYPE.get(), context -> new StationRenderer());
        event.registerBlockEntityRenderer(WeavingLoom.TYPE.get(), context -> new StationRenderer());
        event.registerBlockEntityRenderer(WorkshopBarrel.TYPE.get(), context -> new StationRenderer());
        event.registerBlockEntityRenderer(HeatStation.TYPE.get(), context -> new StationRenderer());
    }

    @Override public void render(VisibleStation station, float partial, PoseStack matrices,
                                 MultiBufferSource buffers, int light, int overlay) {
        for (StationView.Part part : HeldWorkClient.parts(station, partial)) {
            matrices.pushPose();
            matrices.translate(part.x, part.y, part.z);
            matrices.mulPose(Axis.YP.rotationDegrees(part.rotation));
            matrices.mulPose(Axis.ZP.rotationDegrees(part.tilt));
            matrices.translate(part.offsetX, 0F, 0F);
            matrices.scale(part.scaleX, part.scaleY, 1F);
            matrices.translate(-.5F, -.5F, -.5F);
            Minecraft client = Minecraft.getInstance();
            net.minecraft.resources.ResourceLocation key =
                    new net.minecraft.resources.ResourceLocation("firstworks", "block/" + part.model);
            client.getBlockRenderer().getModelRenderer().renderModel(matrices.last(),
                    buffers.getBuffer(net.minecraft.client.renderer.Sheets.solidBlockSheet()), station.getBlockState(),
                    client.getModelManager().getModel(key), 1, 1, 1, part.emissive ? 15728880 : light, overlay);
            matrices.popPose();
        }
        renderItem(station, matrices, buffers, light, overlay, station.secondary, station.display.secondaryPose());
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
