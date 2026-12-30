package com.misterblusky9.suityourself.shots;

import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.block.MannequinBlock;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.client.BuildMirrors;
import com.misterblusky9.suityourself.compat.simulated.HandheldDiagrams;
import com.misterblusky9.suityourself.compat.simulated.live.client.Canvases;
import com.misterblusky9.suityourself.item.ModItems;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.entities.diagram.DiagramConfig;
import dev.simulated_team.simulated.content.entities.diagram.screen.DiagramScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

import java.lang.reflect.Field;

final class MirrorShots extends Script {
    private static final BlockPos DUMMY = new BlockPos(12, -60, 0);
    private static final BlockPos STAND = new BlockPos(16, -60, 0);

    private ItemStack harness;
    private ItemStack hat;
    private long drawsBefore;
    private double zBefore;

    private static ItemStack silver() {
        return new ItemStack(HandheldDiagrams.ITEM.get());
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    private static Direction nearest(Quaterniondc turn, double x, double y, double z) {
        Vector3d local = turn.transformInverse(new Vector3d(x, y, z));
        return Direction.getNearest(local.x, local.y, local.z);
    }

    private void buildSuit(ServerLevel level, ServerPlayer player) {
        BuildHostBlockEntity host = (BuildHostBlockEntity) level.getBlockEntity(DUMMY);
        for (BuildHostBlockEntity.Site site : host.sites()) {
            if (site.bone() != Bone.CHEST_BACK_CENTRE_2 && site.bone() != Bone.RIGHT_SHOULDER) continue;
            ServerSubLevel build = BuildSites.live(site.hat());
            Quaterniondc turn = build.logicalPose().orientation();
            BlockPos origin = BuildSites.dummyOrigin(build, site.bone(), site.offset());
            if (site.bone() == Bone.RIGHT_SHOULDER) {
                for (int i = 1; i < 6; i++) level.setBlock(origin.relative(nearest(turn, 0, 1, 0), i), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
                continue;
            }
            Direction out = nearest(turn, 0, 0, -1);
            Direction side = nearest(turn, 1, 0, 0);
            Direction up = nearest(turn, 0, 1, 0);
            for (int i = -14; i <= 14; i++) for (int h = 0; h < 4; h++)
                level.setBlock(origin.relative(out).relative(side, i).relative(up, h), Math.abs(i) > 11 ? block("aeronautics:levitite").defaultBlockState() : Blocks.WHITE_WOOL.defaultBlockState(), 3);
        }
        ServerSubLevel top = BuildSites.live(((HatStandBlockEntity) level.getBlockEntity(STAND)).getHat());
        BlockPos crown = BuildSites.dummyOrigin(top, Bone.HEAD, new int[3]);
        for (int i = 0; i < 12; i++) if (level.getBlockState(crown.above(i)).isAir()) {
            for (int j = 0; j < 5; j++) level.setBlock(crown.above(i + j), Blocks.RED_WOOL.defaultBlockState(), 3);
            break;
        }
    }

    private void idle(String what, boolean drawing) {
        then(() -> this.drawsBefore = Canvases.draws());
        pause(20);
        then(() -> {
            long drawn = Canvases.draws() - this.drawsBefore;
            check(what, drawing ? drawn >= 5 : drawn == 0, drawn + " redraws in a second");
        });
    }

    private void click() {
        until("something to click", 40, () -> MC.hitResult != null);
        then(() -> KeyMapping.click(MC.options.keyUse.getKey()));
    }

    private static DiagramConfig screenConfig() {
        try {
            Field field = DiagramScreen.class.getDeclaredField("config");
            field.setAccessible(true);
            Field dirty = DiagramScreen.class.getDeclaredField("configDirty");
            dirty.setAccessible(true);
            dirty.set(MC.screen, true);
            return (DiagramConfig) field.get(MC.screen);
        } catch (ReflectiveOperationException problem) {
            throw new IllegalStateException(problem);
        }
    }

    @Override
    void script() {
        then(Script::world);
        until("world opens", 1200, () -> MC.player != null && MC.level != null && MC.screen == null);
        server((level, player) -> {
            level.setDayTime(5000L);
            BlockState lower = ModBlocks.MANNEQUIN.get().defaultBlockState().setValue(MannequinBlock.FACING, Direction.SOUTH);
            level.setBlockAndUpdate(DUMMY, lower);
            level.setBlockAndUpdate(DUMMY.above(), lower.setValue(MannequinBlock.HALF, DoubleBlockHalf.UPPER));
            ItemStack chest = new ItemStack(ModItems.FLIGHT_HARNESS.get());
            check("harness takes Hard Points", Pieces.mount(chest, Bone.CHEST_BACK_CENTRE_2, new ItemStack(ModItems.HARD_POINT.get()))
                    & Pieces.mount(chest, Bone.RIGHT_SHOULDER, new ItemStack(ModItems.HARD_POINT.get())), chest);
            ((BuildHostBlockEntity) level.getBlockEntity(DUMMY)).items().insertItem(1, chest, false);
            level.setBlockAndUpdate(STAND, ModBlocks.HAT_STAND.get().defaultBlockState());
            ((HatStandBlockEntity) level.getBlockEntity(STAND)).items().insertItem(0, new ItemStack(Items.LEATHER_HELMET), false);
        });
        server(this::buildSuit);
        pause(10);
        server((level, player) -> {
            this.harness = ((BuildHostBlockEntity) level.getBlockEntity(DUMMY)).items().extractItem(1, 1, false);
            this.hat = ((HatStandBlockEntity) level.getBlockEntity(STAND)).items().extractItem(0, 1, false);
        });
        pause(5);
        server((level, player) -> {
            player.setItemSlot(EquipmentSlot.CHEST, this.harness);
            player.setItemSlot(EquipmentSlot.HEAD, this.hat);
        });
        until("suit and hat reach the client", 100, () -> BuildMirrors.wornParts(MC.player).size() >= 3);
        pause(30);
        server((level, player) -> {
            stand(player, 5.5D, -58.38D, 0.5D, 180.0F, 15.0F);
            player.setItemInHand(InteractionHand.MAIN_HAND, silver());
        });
        pause(25);
        idle("held diagram redraws with no screen open", true);
        shot("1_held_two_hands");
        click();
        until("held diagram opens the GUI", 40, () -> MC.screen instanceof DiagramScreen);
        then(() -> screenConfig().setDisplayCenterOfMass(true));
        then(() -> screenConfig().enabledForceGroups().add(ResourceLocation.parse("sable:gravity")));
        pause(10);
        shot("2_held_gui");
        then(() -> MC.screen.onClose());
        pause(10);
        shot("3_held_with_gravity_and_com");
        server((level, player) -> check("held diagram keeps its settings", player.getMainHandItem().has(HandheldDiagrams.SETTINGS.get()), player.getMainHandItem().get(HandheldDiagrams.SETTINGS.get())));
        server((level, player) -> {
            ItemStack held = player.getMainHandItem().copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            player.setItemInHand(InteractionHand.OFF_HAND, held.copy());
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        pause(15);
        then(() -> {
            this.zBefore = MC.player.getZ();
            MC.options.keyUp.setDown(true);
        });
        idle("off-hand diagram keeps redrawing while walking", true);
        shot("4_off_hand_walking");
        then(() -> {
            MC.options.keyUp.setDown(false);
            check("walking works with the diagram up", Math.abs(MC.player.getZ() - this.zBefore) > 2.0D && MC.screen == null, MC.player.getZ() - this.zBefore);
        });

        end();
    }
}
