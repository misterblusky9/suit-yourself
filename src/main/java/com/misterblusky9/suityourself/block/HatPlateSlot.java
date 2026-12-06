package com.misterblusky9.suityourself.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class HatPlateSlot {
    public static final HatPlateSlot INSTANCE = new HatPlateSlot(0.0, 0.3F);

    private final double side;
    private final float scale;

    private HatPlateSlot(double side, float scale) {
        this.side = side;
        this.scale = scale;
    }

    public Vec3 localOffset(BlockState state) {
        Vector3d local = new Vector3d(side, 1.05 / 16.0, -3.5 / 16.0);
        new Quaterniond().rotateY(Math.toRadians(180.0 - facing(state).toYRot())).transform(local);
        return new Vec3(0.5 + local.x, local.y, 0.5 + local.z);
    }

    public void transform(BlockState state, PoseStack pose) {
        Vec3 position = localOffset(state);
        pose.translate(position.x, position.y, position.z);
        Direction facing = facing(state);
        float angle = facing.getAxis() == Direction.Axis.X ? -facing.toYRot() : facing.toYRot();
        pose.mulPose(Axis.YP.rotationDegrees(angle + 180.0F));
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.scale(scale, scale, scale);
    }

    private static Direction facing(BlockState state) {
        return state.hasProperty(HatStandBlock.FACING) ? state.getValue(HatStandBlock.FACING) : Direction.NORTH;
    }
}
