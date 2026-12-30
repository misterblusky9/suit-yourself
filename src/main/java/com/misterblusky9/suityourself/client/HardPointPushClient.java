package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.network.HardPointPushPayload;
import com.misterblusky9.suityourself.build.SuitDynamics;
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
        boolean aero = SuitDynamics.aeroActive(player);
        Vector3d pushed = payload.applyForces(new Vector3d(motion.x, motion.y, motion.z), aero, fractions);
        player.setDeltaMovement(pushed.x, pushed.y, pushed.z);
        PhysicsHarnessClient.spin(player, payload, pushed, fractions, aero);
    }

    private HardPointPushClient() {}
}
