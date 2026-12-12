package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.HatDummyBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SuitYourself.MOD_ID);

    public static final DeferredHolder<Block, HatStandBlock> HAT_STAND =
            BLOCKS.register("hat_stand", () -> new HatStandBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).noOcclusion()));

    public static final DeferredHolder<Block, TallHatStandBlock> TALL_HAT_STAND =
            BLOCKS.register("tall_hat_stand", () -> new TallHatStandBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).noOcclusion()));

    public static final DeferredHolder<Block, MannequinBlock> MANNEQUIN =
            BLOCKS.register("mannequin", () -> new MannequinBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).noOcclusion()));

    public static final DeferredHolder<Block, HatDummyBlock> HAT_DUMMY =
            BLOCKS.register("hat_dummy", () -> new HatDummyBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).strength(-1.0F, 3600000.0F)
                            .noOcclusion().pushReaction(PushReaction.BLOCK)));

    public static final DeferredHolder<Block, SkullBlock> DUMMY_HEAD =
            BLOCKS.register("dummy_head", () -> new SkullBlock(DummyHead.TYPE,
                    BlockBehaviour.Properties.of().strength(1.0F).pushReaction(PushReaction.DESTROY)));

    public static final DeferredHolder<Block, WallSkullBlock> DUMMY_WALL_HEAD =
            BLOCKS.register("dummy_wall_head", () -> new WallSkullBlock(DummyHead.TYPE,
                    BlockBehaviour.Properties.of().strength(1.0F).lootFrom(DUMMY_HEAD).pushReaction(PushReaction.DESTROY)));

    private ModBlocks() {}
}
