package com.misterblusky9.suityourself.compat.simulated.live.client;

import com.misterblusky9.suityourself.client.BuildMirrors;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagramView;
import com.misterblusky9.suityourself.compat.simulated.WornChain;
import com.misterblusky9.suityourself.compat.simulated.live.LiveDiagrams;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.simulated_team.simulated.content.entities.diagram.screen.DiagramScreen;
import foundry.veil.api.client.render.framebuffer.AdvancedFbo;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;

final class Canvas {
    static final int PIXELS_PER_BLOCK = 96;
    private static final int LINE = 0x2E3032;
    private static final int LINE_SHADOW = 0x696965;
    private static int next;

    final ResourceLocation texture = LiveDiagrams.id("live/" + next++);
    private final int pixels;
    private AdvancedFbo scene;
    private AdvancedFbo outline;
    private AdvancedFbo picture;
    private @Nullable ClientSubLevel framed;
    private final Vector3d middle = new Vector3d();
    private double radius;
    boolean drawn;
    long seenFrame;
    long drawnAt;

    Canvas(int blocks) {
        this.pixels = blocks * PIXELS_PER_BLOCK;
    }

    private void allocate() {
        if (this.scene != null) return;
        this.scene = AdvancedFbo.withSize(this.pixels, this.pixels).addColorTextureBuffer().setDepthTextureBuffer().build(true);
        this.outline = AdvancedFbo.withSize(this.pixels, this.pixels).addColorTextureBuffer().build(true);
        this.picture = AdvancedFbo.withSize(this.pixels, this.pixels).addColorTextureBuffer().build(true);
        Minecraft.getInstance().getTextureManager().register(this.texture, new CanvasTexture(this.picture));
    }

    void draw(Shot shot, float partialTick) {
        allocate();
        ClientSubLevel subLevel = shot.subLevel();
        WornChain worn = new WornChain(shot.player(), BuildMirrors.wornParts(shot.player()));
        HardPointDiagramView.mirrored = worn;
        try {
            Pose3dc pose = HardPointDiagramView.frame(subLevel, partialTick);
            if (pose == null) pose = subLevel.renderPose(partialTick);
            frame(subLevel, partialTick);
            float reach = (float) this.radius;
            Matrix4f projection = new Matrix4f().ortho(-reach, reach, -reach, reach, 0.1F, reach * 2.0F);
            Quaternionf orientation = new Quaternionf().rotateY((float) Math.toRadians(shot.view().yaw())).rotateX((float) Math.toRadians(shot.view().pitch()));
            Vector3d localCamera = orientation.transform(new Vector3d(0.0D, 0.0D, reach)).add(this.middle);
            Vector3d camera = pose.transformPosition(new Vector3d(localCamera));
            DiagramScreen.draw(subLevel, partialTick, orientation, projection, camera, this.pixels, this.pixels,
                    this.scene, this.outline, this.picture, 0.25F, 1.0F, LINE, LINE_SHADOW);
            Overlay.draw(this.picture, this.pixels, shot, orientation, projection, localCamera, reach);
        } finally {
            HardPointDiagramView.mirrored = null;
        }
        this.drawn = true;
    }

    private void frame(ClientSubLevel subLevel, float partialTick) {
        Vector3d[] worn = HardPointDiagramView.extents(subLevel, partialTick);
        Vector3d centre;
        double reach;
        if (worn != null) {
            centre = new Vector3d(worn[0]).add(worn[1]).mul(0.5D);
            Vector3d size = new Vector3d(worn[1]).sub(worn[0]);
            reach = size.get(size.maxComponent()) * 0.55D;
        } else {
            BoundingBox3ic bounds = subLevel.getPlot().getBoundingBox();
            centre = new Vector3d(bounds.minX() + bounds.maxX() + 1, bounds.minY() + bounds.maxY() + 1, bounds.minZ() + bounds.maxZ() + 1).mul(0.5D);
            int longest = Math.max(Math.max(bounds.maxX() - bounds.minX(), bounds.maxY() - bounds.minY()), bounds.maxZ() - bounds.minZ()) + 1;
            reach = Math.max(longest * 0.55D, 2.0D);
        }
        if (worn == null || this.framed != subLevel) {
            this.middle.set(centre);
            this.radius = reach;
        } else {
            this.middle.lerp(centre, 0.2D);
            this.radius = reach > this.radius ? reach : reach < this.radius * 0.9D ? this.radius + (reach - this.radius) * 0.2D : this.radius;
        }
        this.framed = subLevel;
    }

    void free() {
        if (this.scene == null) return;
        Minecraft.getInstance().getTextureManager().release(this.texture);
        this.scene.free();
        this.outline.free();
        this.picture.free();
    }
}
