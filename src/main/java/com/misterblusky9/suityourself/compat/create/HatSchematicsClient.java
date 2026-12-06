package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.block.HatStandBlock;
import com.misterblusky9.suityourself.build.BuildHostBlock;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.client.BuildMirrors;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.schematics.client.SchematicHandler;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class HatSchematicsClient {
    private static final double AIM_STEP = 0.125D;
    private static final double AIM_PAST = 0.75D;
    private static @Nullable BlockPos schematicStand;

    public static boolean deploy(BuildHostBlockEntity stand) {
        SchematicHandler handler = CreateClient.SCHEMATIC_HANDLER;
        ItemStack item = handler.getActiveSchematicItem();
        ClientSubLevel hat = BuildMirrors.get(stand.getHat());
        if (!handler.isActive() || item == null || handler.getBounds() == null || hat == null) return false;
        int size = ((BuildHostBlock) stand.getBlockState().getBlock()).scaffoldSize();
        Vec3 centre = handler.getBounds().getCenter();
        BlockPos target = BuildSites.scaffoldOrigin(hat, size, stand.getOffset())
                .offset(size / 2 - (int) centre.x, size - 1, size / 2 - (int) centre.z);
        item.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
        item.set(AllDataComponents.SCHEMATIC_ANCHOR, target);
        handler.getTransformation().startAt(target);
        handler.getTransformation().moveTo(target);
        handler.markDirty();
        handler.deploy();
        schematicStand = stand.getBlockPos();
        return true;
    }

    public static boolean deployOnHat() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || player.isShiftKeyDown()
                || !HatSchematicPlacement.holds(player.getMainHandItem())) return false;
        BuildHostBlockEntity stand = aimed(minecraft, player);
        return stand != null && stand.getHat() != null && deploy(stand);
    }

    public static boolean printOnHat() {
        Minecraft minecraft = Minecraft.getInstance();
        SchematicHandler handler = CreateClient.SCHEMATIC_HANDLER;
        if (schematicStand == null || minecraft.level == null
                || !(minecraft.level.getBlockEntity(schematicStand) instanceof BuildHostBlockEntity stand)) return false;
        ClientSubLevel hat = BuildMirrors.get(stand.getHat());
        BlockPos at = handler.getTransformation().getAnchor();
        if (hat == null || Sable.HELPER.getContainingClient(at) != hat) return false;
        StructurePlaceSettings settings = handler.getTransformation().toSettings();
        PacketDistributor.sendToServer(new HatSchematicPayload(schematicStand, at,
                settings.getRotation().ordinal(), settings.getMirror().ordinal()));
        return true;
    }

    public static @Nullable BuildHostBlockEntity aimed(Minecraft minecraft, LocalPlayer player) {
        Level level = minecraft.level;
        Vec3 eye = player.getEyePosition();
        double reach = player.blockInteractionRange();
        if (minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BuildHostBlockEntity direct = standAt(level, hit.getBlockPos());
            if (direct != null) return direct;
            SubLevel subLevel = Sable.HELPER.getContaining(level, hit.getBlockPos());
            BlockPos host = subLevel == null ? null : BuildMirrors.standHost(subLevel);
            if (host != null && level.getBlockEntity(host) instanceof BuildHostBlockEntity stand) return stand;
            reach = Math.min(reach, eye.distanceTo(hit.getLocation()) + AIM_PAST);
        }
        Vec3 look = player.getLookAngle();
        for (double along = 0.0D; along <= reach; along += AIM_STEP) {
            BlockPos at = BlockPos.containing(eye.add(look.scale(along)));
            BuildHostBlockEntity stand = standAt(level, at);
            if (stand == null) stand = standAt(level, at.below());
            if (stand != null) return stand;
        }
        return null;
    }

    private static @Nullable BuildHostBlockEntity standAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof HatStandBlock block
                && level.getBlockEntity(block.standPos(state, pos)) instanceof BuildHostBlockEntity stand ? stand : null;
    }

    private HatSchematicsClient() {}
}
