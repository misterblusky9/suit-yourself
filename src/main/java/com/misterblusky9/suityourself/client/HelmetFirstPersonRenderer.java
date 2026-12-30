package com.misterblusky9.suityourself.client;

import com.misterblusky9.pym.api.Pym;
import com.misterblusky9.pym.api.client.RenderFrame;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.Pieces;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;

public final class HelmetFirstPersonRenderer {
    private static final float EYE_ABOVE_NECK = 0.12F;
    private static long renderedFrame = -1L;
    private static List<HatFirstPersonRenderer.Drawn> drawn = List.of();

    public static boolean wearsHelmetBuild(Player player) {
        for (BuildMirrors.Piece piece : BuildMirrors.pieces(player))
            if (onHelmet(piece.bone()) && BuildMirrors.shown(piece.stack(), piece.bone()) != null) return true;
        return false;
    }

    public static List<HatFirstPersonRenderer.Drawn> drawn() {
        return renderedFrame >= RenderFrame.frame() - 2 ? drawn : List.of();
    }

    public static void render(RenderHandEvent event) {
        long frame = RenderFrame.frame();
        if (renderedFrame == frame) return;

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null
                || !minecraft.options.getCameraType().isFirstPerson()
                || minecraft.gameRenderer.getMainCamera().getEntity() != player) return;

        float partialTick = event.getPartialTick();
        float scale = (float) Pym.entities().renderScale(player, partialTick);
        if (!Float.isFinite(scale) || scale <= 0.0F) return;

        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        List<HatFirstPersonRenderer.Drawn> parts = new ArrayList<>();
        boolean drew = false;
        for (BuildMirrors.Piece piece : BuildMirrors.pieces(player)) {
            Bone bone = piece.bone();
            if (!onHelmet(bone)) continue;
            ItemStack stack = piece.stack();
            ClientSubLevel mirror = BuildMirrors.shown(stack, bone);
            if (mirror == null) continue;
            drew = true;
            pose.pushPose();
            try {
                Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.last().pose());
                pose.mulPose(view.invert(new Matrix4f()));
                pose.scale(-scale, -scale, scale);
                pose.translate(0.0F, EYE_ABOVE_NECK, 0.0F);
                Vector3d point = SuitLayer.placeOnBone(pose, bone, stack, mirror);
                parts.addAll(HatFirstPersonRenderer.parts(Pieces.token(stack, bone), mirror, point, pose));
                if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch();
                HatRendering.drawHat(Pieces.token(stack, bone), mirror, point, HatStandBlockEntity.NameEgg.NONE,
                        stack.hasFoil(), pose, buffers, event.getPackedLight(), OverlayTexture.NO_OVERLAY, partialTick);
            } finally {
                pose.popPose();
            }
        }
        if (!drew) return;
        renderedFrame = frame;
        drawn = parts;
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch();
    }

    private static boolean onHelmet(Bone bone) {
        return bone.spot() && bone.part() == Bone.Part.HEAD;
    }

    private HelmetFirstPersonRenderer() {}
}
