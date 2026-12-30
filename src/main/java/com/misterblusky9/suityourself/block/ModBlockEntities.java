package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.ShaftedHardPointBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SuitYourself.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HatStandBlockEntity>> HAT_STAND =
            BLOCK_ENTITIES.register("hat_stand", () -> BlockEntityType.Builder.of(HatStandBlockEntity::new,
                    ModBlocks.HAT_STAND.get(), ModBlocks.TALL_HAT_STAND.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MannequinBlockEntity>> MANNEQUIN =
            BLOCK_ENTITIES.register("mannequin", () -> BlockEntityType.Builder.of(MannequinBlockEntity::new,
                    ModBlocks.MANNEQUIN.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlueprintingTableBlockEntity>> BLUEPRINTING_TABLE =
            BLOCK_ENTITIES.register("blueprinting_table", () -> BlockEntityType.Builder.of(BlueprintingTableBlockEntity::new,
                    ModBlocks.BLUEPRINTING_TABLE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PieTinBlockEntity>> PIE_TIN =
            BLOCK_ENTITIES.register("pie_tin", () -> BlockEntityType.Builder.of(PieTinBlockEntity::new,
                    ModBlocks.PIE_TIN.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShaftedHardPointBlockEntity>> SHAFTED_HARD_POINT =
            BLOCK_ENTITIES.register("shafted_hard_point", () -> BlockEntityType.Builder.of(ShaftedHardPointBlockEntity::new,
                    ModBlocks.SHAFTED_HARD_POINT.get()).build(null));

    private ModBlockEntities() {}
}
