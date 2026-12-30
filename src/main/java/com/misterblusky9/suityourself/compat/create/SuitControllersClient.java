package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.SuitYourself;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.decoration.encasing.EncasedCTBehaviour;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class SuitControllersClient {
    private static final String TEXTURES = "block/suit_controller_multiblock/";
    public static final CTSpriteShiftEntry SHIFT = CTSpriteShifter.getCT(AllCTTypes.OMNIDIRECTIONAL,
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, TEXTURES + "suit_controller_base"),
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, TEXTURES + "suit_controller_base_connected"));

    public static void register(IEventBus modBus) {
        modBus.addListener(SuitControllersClient::connect);
        modBus.addListener(SuitControllersClient::wrap);
    }

    private static void connect(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (Block block : SuitControllers.parts()) CreateClient.CASING_CONNECTIVITY.makeCasing(block, SHIFT);
        });
    }

    private static void wrap(ModelEvent.ModifyBakingResult event) {
        EncasedCTBehaviour behaviour = new EncasedCTBehaviour(SHIFT);
        for (Block block : SuitControllers.parts()) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                ModelResourceLocation location = BlockModelShaper.stateToModelLocation(state);
                BakedModel original = event.getModels().get(location);
                if (original != null) event.getModels().put(location, new CTModel(original, behaviour));
            }
        }
    }

    private SuitControllersClient() {}
}
