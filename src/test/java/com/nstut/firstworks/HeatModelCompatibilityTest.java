package com.nstut.firstworks;

import com.nstut.firstworks.client.ClientEvents;
import com.nstut.firstworks.client.HeatGlowModel;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

class HeatModelCompatibilityTest {
    @Test
    void rendererCanStillRetrieveItsConcreteModelAfterBaking() {
        var customId = new ModelResourceLocation(ResourceLocation.parse("example:custom"), "inventory");
        var billetId = new ModelResourceLocation(ResourceLocation.parse("firstworks:cast_copper_billet"), "inventory");
        var models = new HashMap<ModelResourceLocation, BakedModel>();
        var custom = new SimpleBakedModel(List.of(), Map.of(), false, false, false, null, null, null) {};
        models.put(customId, custom);
        models.put(billetId, new SimpleBakedModel(List.of(), Map.of(), false, false, false, null, null, null));

        ClientEvents.heatModels(new ModelEvent.ModifyBakingResult(models, ignored -> null, null));

        assertSame(custom, models.get(customId));
        assertInstanceOf(HeatGlowModel.class, models.get(billetId));
    }
}
