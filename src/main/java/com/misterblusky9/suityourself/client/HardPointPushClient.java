package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.network.HardPointPushPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

public final class HardPointPushClient {
    public static void accept(HardPointPushPayload payload) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !payload.finite()) return;
        Vec3 motion = player.getDeltaMovement();
        if (!Double.isFinite(motion.x) || !Double.isFinite(motion.y) || !Double.isFinite(motion.z)) return;
        double[] fractions = new double[payload.thrusts().size()];
        boolean gliding = player.isFallFlying();
        Vector3d pushed = payload.apply(new Vector3d(motion.x, motion.y, motion.z), gliding, fractions);
        player.setDeltaMovement(pushed.x, pushed.y, pushed.z);
        PhysicsHarnessClient.spin(player, payload, pushed, fractions, gliding);
    }

    private HardPointPushClient() {}
}
