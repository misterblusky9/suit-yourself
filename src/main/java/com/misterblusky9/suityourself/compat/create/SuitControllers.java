package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.item.ModCreativeTabs;
import com.misterblusky9.suityourself.network.ModNetwork;
import com.simibubi.create.AllBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class SuitControllers {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SuitYourself.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SuitYourself.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SuitYourself.MOD_ID);
    private static final List<DeferredBlock<? extends SuitControllerBlock>> PARTS = new ArrayList<>();
    private static final List<DeferredItem<BlockItem>> PART_ITEMS = new ArrayList<>();

    public static final DeferredBlock<SuitControllerBlock> BLANK = part("suit_controller_blank", SuitControllerBlock::new);
    public static final DeferredBlock<SuitControllerBlock> CONTROLLER = part("suit_controller", SuitControllerBlock::new);
    public static final DeferredBlock<PoseDriverBlock> POSE_DRIVER = part("pose_driver", PoseDriverBlock::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PoseDriverBlockEntity>> POSE_DRIVER_ENTITY =
            BLOCK_ENTITIES.register("pose_driver", () -> BlockEntityType.Builder.of(
                    PoseDriverBlockEntity::new, POSE_DRIVER.get()).build(null));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(SuitControllers::addToTab);
        ModNetwork.extra(registrar -> registrar.playToServer(PoseDriverPayload.TYPE, PoseDriverPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) payload.handle(player);
                })));
    }

    public static List<Block> parts() {
        return PARTS.stream().<Block>map(DeferredBlock::get).toList();
    }

    private static <B extends SuitControllerBlock> DeferredBlock<B> part(String name,
                                                                        Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> block = BLOCKS.register(name,
                () -> factory.apply(BlockBehaviour.Properties.ofFullCopy(AllBlocks.COPPER_CASING.get())));
        PARTS.add(block);
        PART_ITEMS.add(ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
        return block;
    }

    private static void addToTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != ModCreativeTabs.MAIN.getKey()) return;
        for (DeferredItem<BlockItem> item : PART_ITEMS) event.accept(item.get());
    }

    private SuitControllers() {}
}
