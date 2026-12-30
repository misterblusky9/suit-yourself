package com.misterblusky9.suityourself.shots;

import com.misterblusky9.suityourself.block.BlueprintingTableBlockEntity;
import com.misterblusky9.suityourself.block.BrassScopeBlock;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.block.ScopeBlock;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Sight;
import com.misterblusky9.suityourself.item.ModItems;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

final class ScopeShots extends Script {
    private static final BlockPos TABLE = new BlockPos(8, -60, -8);
    private static final int TARGET_Z = -30;

    private static void gun(ServerLevel level, ServerPlayer player, int slot, BlockState scope, int length) {
        BlueprintingTableBlockEntity table = (BlueprintingTableBlockEntity) level.getBlockEntity(TABLE);
        table.place(player, 0, new ItemStack(ModItems.GUN_HANDLE.get()));
        BuildHostBlockEntity.Site site = table.sites().stream().filter(at -> at.bone() == Bone.GUN_NECK).findFirst().orElseThrow();
        ServerSubLevel build = BuildSites.live(site.hat());
        BlockPos at = BuildSites.dummyOrigin(build, Bone.GUN_NECK, new int[3]);
        for (int z = -8; z < 5; z++) for (int x = 0; x < 2; x++)
            level.setBlock(at.offset(x, 1, z), (z < -2 ? Blocks.IRON_BLOCK : Blocks.SPRUCE_PLANKS).defaultBlockState(), 3);
        for (int i = 0; scope != null && i < length; i++) level.setBlock(at.offset(0, 2, -i), scope, 3);
        if (scope != null) for (int i = 0; i < length; i++) {
            BlockPos pos = at.offset(0, 2, -i);
            level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), 3);
        }
        table.labelSlot(0);
        ItemStack stack = table.items().extractItem(0, 1, false);
        table.collected(player, stack);
        player.getInventory().setItem(slot, stack);
    }

    private void hold(boolean down) {
        then(() -> {
            KeyMapping.set(MC.options.keyUse.getKey(), down);
            if (down) KeyMapping.click(MC.options.keyUse.getKey());
        });
    }

    private void aim(String name, int slot, double zoom) {
        then(() -> MC.player.getInventory().selected = slot);
        pause(30);
        shot(name + "_hip");
        then(() -> check(name + " finds its sight", zoom == 0.0 || Sight.of(MC.player.getMainHandItem()) != null
                && Sight.of(MC.player.getMainHandItem()).zoom() == zoom, Sight.of(MC.player.getMainHandItem())));
        hold(true);
        pause(3);
        shot(name + "_rising");
        pause(10);
        then(() -> check(name + " aims while held", MC.player.isUsingItem(), MC.player.getUseItem()));
        shot(name + "_aimed");
        then(() -> MC.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        pause(3);
        shot(name + "_front");
        then(() -> MC.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        pause(3);
        shot(name + "_back");
        then(() -> MC.options.setCameraType(CameraType.FIRST_PERSON));
        hold(false);
        pause(12);
        then(() -> check(name + " lowers when let go", !MC.player.isUsingItem(), MC.player.getUseItem()));
        shot(name + "_lowered");
    }

    @Override
    void script() {
        until("title", 1200, () -> MC.screen instanceof net.minecraft.client.gui.screens.TitleScreen);
        then(Script::world);
        until("world", 2400, () -> MC.player != null && MC.level != null && MC.screen == null);
        pause(40);
        server((level, player) -> {
            level.setDayTime(6000L);
            level.setBlockAndUpdate(TABLE, ModBlocks.BLUEPRINTING_TABLE.get().defaultBlockState());
            for (int x = -4; x <= 4; x++) for (int y = 0; y <= 8; y++) level.setBlockAndUpdate(new BlockPos(x, -60 + y, TARGET_Z),
                    (Math.max(Math.abs(x), Math.abs(y - 4)) % 2 == 0 ? Blocks.WHITE_WOOL : Blocks.RED_WOOL).defaultBlockState());
            BlockState north = ModBlocks.ANDESITE_SCOPE.get().defaultBlockState();
            BlockState brass = ModBlocks.BRASS_SCOPE.get().defaultBlockState();
            int x = -5;
            for (Direction facing : List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) {
                level.setBlockAndUpdate(new BlockPos(x, -60, -12), north.setValue(ScopeBlock.FACING, facing));
                level.setBlockAndUpdate(new BlockPos(x, -58, -12), brass.setValue(ScopeBlock.FACING, facing));
                x += 2;
            }
            for (int i = 0; i < 3; i++) level.setBlockAndUpdate(new BlockPos(4 + i, -59, -12), brass.setValue(ScopeBlock.FACING, Direction.EAST));
            LOG.info("SHOTS run {}", level.getBlockState(new BlockPos(5, -59, -12)).getValue(BrassScopeBlock.PART));
        });
        pause(10);
        server((level, player) -> gun(level, player, 0, ModBlocks.ANDESITE_SCOPE.get().defaultBlockState(), 1));
        pause(5);
        server((level, player) -> gun(level, player, 1, ModBlocks.BRASS_SCOPE.get().defaultBlockState(), 1));
        pause(5);
        server((level, player) -> gun(level, player, 2, ModBlocks.BRASS_SCOPE.get().defaultBlockState(), 3));
        pause(5);
        server((level, player) -> {
            player.getInventory().setItem(4, new ItemStack(ModItems.ANDESITE_SCOPE.get()));
            player.getInventory().setItem(5, new ItemStack(ModItems.BRASS_SCOPE.get()));
            stand(player, -0.5, -57.5, -8.0, 180.0F, 12.0F);
        });
        then(() -> MC.player.getInventory().selected = 8);
        pause(40);
        shot("blocks");
        then(() -> MC.player.getInventory().selected = 4);
        pause(12);
        shot("item_andesite");
        then(() -> MC.player.getInventory().selected = 5);
        pause(12);
        shot("item_brass");
        then(() -> MC.setScreen(new InventoryScreen(MC.player)));
        pause(5);
        shot("inventory");
        then(() -> MC.setScreen(null));
        server((level, player) -> stand(player, 0.5, -55.5, -14.0, 180.0F, 0.0F));
        aim("andesite", 0, 1.0);
        aim("brass", 1, 2.0);
        aim("tube", 2, 4.0);
        end();
    }
}
