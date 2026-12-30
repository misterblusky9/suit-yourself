package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.HatDummyBlock;
import com.misterblusky9.suityourself.api.SuitSound;
import com.misterblusky9.suityourself.api.SuitYourselfApi;
import com.misterblusky9.suityourself.block.HatStandBlock;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.block.MannequinBlock;
import com.misterblusky9.suityourself.block.MannequinBlockEntity;
import com.misterblusky9.suityourself.block.PoseTool;
import com.misterblusky9.suityourself.network.HatStandWrenchPayload;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class HatStandWrenchInput {
    private static final int HOLD_TICKS = 3;
    private static final float CLICK_PITCH = 1.3F;
    private static final float CLICK_VOLUME = 0.25F;
    private static @Nullable BlockPos pending;
    private static @Nullable BlockPos stand;
    private static @Nullable Vec2 aimed;
    private static boolean turning;
    private static boolean swallowing;
    private static int part = MannequinBlockEntity.NONE;
    private static int heldTicks;

    public static boolean isTurning() {
        return turning;
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()) return;
        if (swallowing) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || minecraft.screen != null
                || !PoseTool.is(player.getItemInHand(event.getHand()))
                || !player.mayBuild()
                || !(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return;

        BlockPos pos = hit.getBlockPos();
        int action = action(player, level, pos, hit, player.getItemInHand(event.getHand()));
        if (action == -1) return;
        swallowing = true;
        event.setCanceled(true);
        if (action == HatStandWrenchPayload.START) {
            pending = pos;
            stand = standOf(level, pos);
            aimed = null;
            heldTicks = 0;
            event.setSwingHand(false);
        } else {
            PacketDistributor.sendToServer(new HatStandWrenchPayload(pos, action, MannequinBlockEntity.NONE));
        }
    }

    private static int action(LocalPlayer player, ClientLevel level, BlockPos pos, BlockHitResult hit, ItemStack tool) {
        BlockState state = level.getBlockState(pos);
        part = MannequinBlockEntity.NONE;
        if (state.getBlock() instanceof MannequinBlock block) {
            if (player.isShiftKeyDown()
                    || !(level.getBlockEntity(block.hostPos(state, pos)) instanceof MannequinBlockEntity mannequin))
                return -1;
            part = mannequin.partAt(hit.getLocation());
            return part == MannequinBlockEntity.NONE ? -1 : HatStandWrenchPayload.START;
        }
        if (state.getBlock() instanceof HatStandBlock block) {
            if (!(level.getBlockEntity(block.standPos(state, pos)) instanceof HatStandBlockEntity stand)) return -1;
            if (player.isShiftKeyDown())
                return stand.getActivator().isEmpty() || !PoseTool.isWrench(tool) ? -1 : HatStandWrenchPayload.TOGGLE;
            return !stand.isActive() && block.holdsHead(state) && stand.onHead(hit.getLocation())
                    ? HatStandWrenchPayload.START : -1;
        }
        if (player.isShiftKeyDown() || !HatDummyBlock.isDummy(state)
                && SuitYourselfApi.any(extension -> extension.wrenchable(state))) return -1;
        SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel == null || !HatDummyBlock.isDummy(level.getBlockState(subLevel.getPlot().getCenterBlock())))
            return -1;
        BlockPos host = BuildMirrors.host(subLevel);
        if (host != null && level.getBlockEntity(host) instanceof MannequinBlockEntity mannequin) {
            var site = mannequin.site(BuildMirrors.hostSite(subLevel));
            part = site == null ? MannequinBlockEntity.NONE : MannequinBlockEntity.partOf(site.bone());
            if (part == MannequinBlockEntity.NONE) return -1;
        }
        return HatStandWrenchPayload.START;
    }

    private static @Nullable BlockPos standOf(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof MannequinBlock block) return block.hostPos(state, pos);
        if (state.getBlock() instanceof HatStandBlock block) return block.standPos(state, pos);
        SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        return subLevel == null ? null : BuildMirrors.host(subLevel);
    }

    private static void guide(LocalPlayer player, ClientLevel level) {
        if (stand == null) return;
        Vec2 look;
        Vec2 current;
        if (level.getBlockEntity(stand) instanceof MannequinBlockEntity mannequin) {
            look = mannequin.aimed(player, part);
            current = part == MannequinBlockEntity.NONE ? null : mannequin.current(part);
        } else if (level.getBlockEntity(stand) instanceof HatStandBlockEntity entity) {
            look = entity.aimedLook(player);
            current = entity.look();
        } else {
            return;
        }
        if (look == null) return;
        if (aimed == null) aimed = current;
        if (look.x != aimed.x || look.y != aimed.y)
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                    SuitSound.TURN.get(), CLICK_PITCH, CLICK_VOLUME));
        aimed = look;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            pending = null;
            stand = null;
            turning = false;
            swallowing = false;
            return;
        }
        boolean held = minecraft.options.keyUse.isDown() && PoseTool.held(player);
        if (!minecraft.options.keyUse.isDown()) swallowing = false;
        if (!held) {
            pending = null;
            if (turning) PacketDistributor.sendToServer(new HatStandWrenchPayload(BlockPos.ZERO, HatStandWrenchPayload.STOP,
                    MannequinBlockEntity.NONE));
            turning = false;
            stand = null;
            return;
        }
        if (pending != null && ++heldTicks >= HOLD_TICKS) {
            PacketDistributor.sendToServer(new HatStandWrenchPayload(pending, HatStandWrenchPayload.START, part));
            pending = null;
            turning = true;
        }
        if (turning) guide(player, minecraft.level);
    }

    private HatStandWrenchInput() {}
}
