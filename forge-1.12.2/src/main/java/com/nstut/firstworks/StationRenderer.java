package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraftforge.fml.client.registry.ClientRegistry;

public final class StationRenderer extends TileEntitySpecialRenderer<VisibleStation> {
    static boolean hasStage(String name) {
        net.minecraft.client.renderer.block.model.ModelManager manager =
                Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes().getModelManager();
        return manager.getModel(new net.minecraft.client.renderer.block.model.ModelResourceLocation(name, "inventory"))
                != manager.getMissingModel();
    }

    static void register(net.minecraft.item.Item modelOwner) {
        LegacyProcesses.active.stages(name -> net.minecraft.client.renderer.block.model.ModelBakery.registerItemVariants(
                modelOwner, new net.minecraft.util.ResourceLocation(name)));
        for (String model : StationView.PARTS)
            net.minecraft.client.renderer.block.model.ModelBakery.registerItemVariants(modelOwner,
                    new net.minecraft.util.ResourceLocation("firstworks", model));
        StationRenderer renderer = new StationRenderer();
        ClientRegistry.bindTileEntitySpecialRenderer(ManualStationEntity.class, renderer);
        ClientRegistry.bindTileEntitySpecialRenderer(WeavingLoomEntity.class, renderer);
        ClientRegistry.bindTileEntitySpecialRenderer(WorkshopBarrelEntity.class, renderer);
        ClientRegistry.bindTileEntitySpecialRenderer(CastingEntity.class, new CastingRenderer());
        ClientRegistry.bindTileEntitySpecialRenderer(HeatStationEntity.class, renderer);
    }

    @Override public void render(VisibleStation station, double x, double y, double z, float partial,
                                 int destroyStage, float alpha) {
        for (StationView.Part part : HeldWorkClient.parts(station, partial)) {
            Minecraft client = Minecraft.getMinecraft();
            net.minecraft.client.renderer.block.model.ModelManager manager =
                    client.getBlockRendererDispatcher().getBlockModelShapes().getModelManager();
            net.minecraft.client.renderer.block.model.ModelResourceLocation key =
                    new net.minecraft.client.renderer.block.model.ModelResourceLocation(part.model.contains(":") ? part.model : "firstworks:" + part.model, "inventory");
            float sky = OpenGlHelper.lastBrightnessY;
            float block = OpenGlHelper.lastBrightnessX;
            GlStateManager.pushMatrix();
            try {
                GlStateManager.translate(x + part.x, y + part.y, z + part.z);
                GlStateManager.rotate(part.rotation, 0, 1, 0);
                GlStateManager.rotate(part.tilt, 0, 0, 1);
                GlStateManager.translate(part.offsetX, 0F, 0F);
                GlStateManager.scale(part.scaleX, part.scaleY, part.scaleZ);
                if (part.emissive) OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
                client.getTextureManager().bindTexture(net.minecraft.client.renderer.texture.TextureMap.LOCATION_BLOCKS_TEXTURE);
                if (LoomView.usesWood(part, station.secondary.isEmpty())) {
                    net.minecraft.client.renderer.texture.TextureAtlasSprite wood = client.getBlockRendererDispatcher()
                            .getModelForState(client.world.getBlockState(station.getPos())).getParticleTexture();
                    client.getRenderItem().renderItem(new net.minecraft.item.ItemStack(net.minecraft.init.Items.STICK),
                            new FabricModel(manager.getModel(key), wood, part.highlighted ? LoomView.GOLD : -1));
                } else if (station.display instanceof LoomView && !station.secondary.isEmpty()) {
                    net.minecraft.client.renderer.texture.TextureAtlasSprite sprite = client.getRenderItem()
                            .getItemModelWithOverrides(station.secondary, client.world, null).getParticleTexture();
                    client.getRenderItem().renderItem(station.secondary, new FabricModel(manager.getModel(key), sprite,
                            part.highlighted ? LoomView.GOLD : null, part));
                } else if (part.model.startsWith("barrel_")) {
                    net.minecraftforge.fluids.Fluid fluid = BarrelFluids.resolve(((BarrelView) station.display).fluid);
                    if (fluid != null) {
                        BarrelView surfaceView = (BarrelView) station.display;
                        net.minecraftforge.fluids.FluidStack stack = new net.minecraftforge.fluids.FluidStack(
                                fluid, surfaceView.surfaceAmount, (net.minecraft.nbt.NBTTagCompound) surfaceView.surfaceData);
                        client.getRenderItem().renderItem(new net.minecraft.item.ItemStack(net.minecraft.init.Items.STICK),
                                new FabricModel(manager.getModel(key), client.getTextureMapBlocks()
                                        .getAtlasSprite(fluid.getStill(stack).toString()), fluid.getColor(stack)));
                    }
                } else client.getRenderItem().renderItem(new net.minecraft.item.ItemStack(net.minecraft.init.Items.STICK), manager.getModel(key));
            } finally {
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, block, sky);
                GlStateManager.popMatrix();
            }
        }
        if (!(station.display instanceof LoomView))
            renderItem(station, x, y, z, station.secondary, station.display.secondaryPose());
        if (!(station.display instanceof ForgeStage) || !hasStage(((ForgeStage) station.display).model))
            renderItem(station, x, y, z, station.visible, station.pose(partial));
    }

    private static void renderItem(VisibleStation station, double x, double y, double z,
                                   net.minecraft.item.ItemStack stack, StationView.Pose pose) {
        if (stack.isEmpty()) return;
        float facing = station.facing();
        float oldX = OpenGlHelper.lastBrightnessX;
        float oldY = OpenGlHelper.lastBrightnessY;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x + pose.x, y + pose.y, z + .5);
            GlStateManager.rotate(facing, 0, 1, 0);
            GlStateManager.translate(0, 0, pose.z - .5);
            GlStateManager.rotate(pose.rotation, 0, 1, 0);
            if (pose.flat) GlStateManager.rotate(90F, 1, 0, 0);
            GlStateManager.scale(pose.width, pose.height, pose.depth);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
                    Math.max(oldX, station.display.glow * 16F), oldY);
            Minecraft.getMinecraft().getRenderItem().renderItem(stack, ItemCameraTransforms.TransformType.FIXED);
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, oldX, oldY);
            GlStateManager.popMatrix();
        }
    }
}
