package com.misterblusky9.suityourself.compat.simulated.live.client;

import com.misterblusky9.suityourself.compat.simulated.HandheldDiagramClient;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagramView;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagrams;
import com.misterblusky9.suityourself.compat.simulated.mixin.DiagramScreenAccessor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.simulated_team.simulated.content.entities.diagram.DiagramConfig;
import dev.simulated_team.simulated.content.entities.diagram.screen.DiagramScreen;
import dev.simulated_team.simulated.index.SimGUITextures;
import dev.simulated_team.simulated.network.packets.contraption_diagram.DiagramDataPacket;
import foundry.veil.api.client.render.framebuffer.AdvancedFbo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2d;
import org.joml.Vector3d;

final class Overlay {
    private static final int NO_MOUSE = -10000;
    private static final int SILVER = 0xFFDCE2EA;

    private Overlay() {
    }

    static void draw(AdvancedFbo picture, int pixels, Shot shot, Quaternionf orientation, Matrix4f projection, Vector3d camera, float radius) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientSubLevel subLevel = shot.subLevel();
        DiagramConfig view = shot.view();
        DiagramDataPacket data = data(subLevel, view);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.getModelViewStack().pushMatrix().identity();
        RenderSystem.applyModelViewMatrix();
        picture.bind(true);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            GuiGraphics graphics = new GuiGraphics(minecraft, minecraft.renderBuffers().bufferSource());
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0.0F, pixels, pixels, 0.0F, -1000.0F, 1000.0F), VertexSorting.ORTHOGRAPHIC_Z);
            name(graphics, minecraft.font, subLevel.getName(), pixels);
            graphics.flush();
            if (data != null) arrows(graphics, data, subLevel, view, orientation, projection, camera, radius, pixels);
            graphics.flush();
            if (view.displayCenterOfMass()) centerOfMass(graphics, data, subLevel, orientation, projection, camera, pixels);
            graphics.flush();
        } finally {
            RenderSystem.disableBlend();
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            AdvancedFbo.unbind();
        }
    }

    private static @Nullable DiagramDataPacket data(ClientSubLevel subLevel, DiagramConfig view) {
        if (view.enabledForceGroups().isEmpty() && !(view.displayCenterOfMass() && HardPointDiagramView.viewsRig(subLevel))) return null;
        Player body = HandheldDiagramClient.bodyOf(subLevel);
        return body != null ? HardPointDiagrams.body(body) : ClientForces.of(subLevel.getUniqueId());
    }

    private static void arrows(GuiGraphics graphics, DiagramDataPacket data, ClientSubLevel subLevel, DiagramConfig view, Quaternionf orientation, Matrix4f projection, Vector3d camera, float radius, int pixels) {
        if (view.enabledForceGroups().isEmpty()) return;
        DiagramScreen screen = new DiagramScreen(null, subLevel);
        DiagramConfig.NoteConfigs noNote = new DiagramConfig.NoteConfigs(new BoundingBox3d(), 0.0D, 0.0D, false);
        ((DiagramScreenAccessor) screen).suityourself$setConfig(new DiagramConfig(view.enabledForceGroups(), view.displayCenterOfMass(), view.mergeForces(), view.yaw(), view.pitch(), noNote));
        ((DiagramScreenAccessor) screen).suityourself$setViewportRadius(radius);
        screen.updateData(data);
        screen.renderArrows(graphics, NO_MOUSE, NO_MOUSE, 0, 0, orientation, camera, projection, pixels, pixels);
    }

    private static void centerOfMass(GuiGraphics graphics, @Nullable DiagramDataPacket data, ClientSubLevel subLevel, Quaternionf orientation, Matrix4f projection, Vector3d camera, int pixels) {
        Vector3d centre = HardPointDiagramView.centre(subLevel, data);
        if (centre == null && HardPointDiagramView.viewsRig(subLevel)) return;
        if (centre == null) centre = new Vector3d(subLevel.logicalPose().rotationPoint());
        Vector2d at = DiagramScreen.getScreenCoords(centre, orientation, camera, projection, pixels, pixels);
        SimGUITextures icon = SimGUITextures.DIAGRAM_ICON_COM;
        graphics.blit(icon.location, (int) at.x - 8, (int) at.y - 8, 5, icon.startX, icon.startY, icon.width, icon.height, icon.texWidth, icon.texHeight);
    }

    private static void name(GuiGraphics graphics, Font font, @Nullable String name, int pixels) {
        if (name == null || name.isEmpty()) return;
        String shown = font.plainSubstrByWidth(name, pixels - 14);
        int width = font.width(shown);
        graphics.fill(pixels - width - 7, pixels - font.lineHeight - 5, pixels - 3, pixels - 3, SILVER);
        graphics.drawString(font, shown, pixels - width - 5, pixels - font.lineHeight - 3, DiagramScreen.TEXT_COLOR.getRGB(), false);
    }
}
