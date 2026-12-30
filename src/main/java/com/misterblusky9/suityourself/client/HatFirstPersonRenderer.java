package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.pym.api.Pym;
import com.misterblusky9.pym.api.client.RenderFrame;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import com.mojang.math.Axis;
import dev.ryanhcode.sable.companion.math.Pose3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Matrix4dc;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class HatFirstPersonRenderer {
    private static long renderedFrame = -1L;
    private static List<Drawn> drawn = List.of();

    public static void render(RenderHandEvent event) {
        long frame = RenderFrame.frame();
        if (renderedFrame == frame) return;

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null
                || !minecraft.options.getCameraType().isFirstPerson()
                || minecraft.gameRenderer.getMainCamera().getEntity() != player
                || !HatStandBlockEntity.firstPersonRendered(HatRendering.headwear(player))) return;

        ClientSubLevel mirror = HatRendering.worn(player);
        if (mirror == null) return;

        double playerScale = Pym.entities().scaleOf(player);
        if (!Double.isFinite(playerScale) || playerScale <= 0.0D) return;

        renderedFrame = frame;
        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();

        pose.pushPose();
        try {
            Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.last().pose());
            pose.mulPose(view.invert(new Matrix4f()));
            pose.translate(0.0D, 0.0D * playerScale, 0.0D);
            ItemStack headwear = HatRendering.headwear(player);
            HatStandBlockEntity.NameEgg egg = HatStandBlockEntity.NameEgg.of(headwear);
            float scale = (float) (BuildSites.scale(headwear) * playerScale) * HatEggs.headScale(egg);
            if (egg == HatStandBlockEntity.NameEgg.UPSIDE_DOWN) pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
            pose.scale(scale, scale, scale);
            Vector3d head = BuildSites.head(mirror, BuildSites.offsetVector(headwear), headwear);
            if (egg == HatStandBlockEntity.NameEgg.SPIN)
                HatEggs.spin(pose, HatStandBlockEntity.spinMode(headwear), IconBox.of(BuildHostBlockEntity.token(headwear), mirror), head, event.getPartialTick());
            UUID token = BuildHostBlockEntity.token(headwear);
            remember(token, mirror, head, pose);
            HatRendering.drawHat(token, mirror, head, egg, headwear.hasFoil(), pose, buffers,
                    event.getPackedLight(), OverlayTexture.NO_OVERLAY, event.getPartialTick());
        } finally {
            pose.popPose();
        }
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch();
    }

    public record Drawn(ClientSubLevel mirror, Vector3dc origin, Matrix4dc clip) {}

    public static List<Drawn> drawn() {
        return renderedFrame >= RenderFrame.frame() - 2 ? drawn : List.of();
    }

    private static void remember(@Nullable UUID token, ClientSubLevel mirror, Vector3d head, PoseStack pose) {
        drawn = parts(token, mirror, head, pose);
    }

    public static List<Drawn> parts(@Nullable UUID token, ClientSubLevel mirror, Vector3d head, PoseStack pose) {
        Matrix4d clip = new Matrix4d(new Matrix4f(RenderSystem.getProjectionMatrix())
                .mul(RenderSystem.getModelViewMatrix()).mul(pose.last().pose()));
        List<Drawn> parts = new ArrayList<>();
        parts.add(new Drawn(mirror, new Vector3d(head), clip));
        if (token != null) for (BuildMirrors.Rider rider : BuildMirrors.riders(token)) {
            Pose3d relative = rider.at();
            Matrix4d part = new Matrix4d(clip)
                    .translate(relative.position().x() - head.x, relative.position().y() - head.y,
                            relative.position().z() - head.z)
                    .rotate(new Quaterniond(relative.orientation()))
                    .scale(relative.scale().x(), relative.scale().y(), relative.scale().z());
            parts.add(new Drawn(rider.mirror(), new Vector3d(relative.rotationPoint()), part));
        }
        return parts;
    }

    private HatFirstPersonRenderer() {}
}
