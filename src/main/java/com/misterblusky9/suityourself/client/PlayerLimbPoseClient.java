package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import com.misterblusky9.suityourself.network.LimbPosePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

public final class PlayerLimbPoseClient {
    public static void accept(LimbPosePayload payload) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(payload.entity()) instanceof Player player)
            PlayerLimbPoses.receive(player, payload.snapshot());
    }
    public static void apply(LivingEntity entity, ModelPart model, int part, boolean right) {
        var drive = PlayerLimbPoses.get(entity).part(part);
        if (drive == null) return;
        var turn = drive.blend(model.xRot, model.yRot, model.zRot, right);
        model.setRotation((float) turn.x, (float) turn.y, (float) turn.z);
    }
    public static void onInput(MovementInputUpdateEvent event) {
        var pose = PlayerLimbPoses.get(event.getEntity());
        if (!pose.legs()) return;
        event.getInput().shiftKeyDown = false;
        event.getEntity().setSprinting(false);
        var input = event.getInput();
        float speed = (float) pose.speed();
        if (speed <= 0) {
            input.leftImpulse = 0;
            input.forwardImpulse = 0;
            input.jumping = false;
        } else if (speed < 1) {
            float scale = speed / Math.max(1, Mth.sqrt(input.forwardImpulse * input.forwardImpulse + input.leftImpulse * input.leftImpulse));
            input.forwardImpulse *= scale;
            input.leftImpulse *= scale;
        }
    }
    private PlayerLimbPoseClient() {}
}
