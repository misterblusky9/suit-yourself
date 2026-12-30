package com.misterblusky9.suityourself.compat.simulated;

import com.misterblusky9.suityourself.block.MannequinBlockEntity;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.WearerRig;
import com.misterblusky9.suityourself.client.BuildMirrors;
import com.misterblusky9.suityourself.client.FreeCursor;
import com.misterblusky9.suityourself.client.HatRendering;
import com.misterblusky9.suityourself.client.SuitHostRenderers;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.api.physics.force.ForceGroup;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup.PointForce;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.entities.diagram.DiagramEntity;
import dev.simulated_team.simulated.network.packets.contraption_diagram.DiagramDataPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import net.minecraft.client.gui.screens.Screen;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class HardPointDiagramView {
    private static final Bone.Part[] FIGURE_PARTS = {Bone.Part.HEAD, Bone.Part.BODY, Bone.Part.RIGHT_ARM,
            Bone.Part.LEFT_ARM, Bone.Part.RIGHT_LEG, Bone.Part.LEFT_LEG};
    private static final AABB[] FIGURE = {box(-4, -8, -4, 4, 0, 4), box(-4, 0, -2, 4, 12, 2),
            box(-3, -2, -2, 1, 10, 2), box(-1, -2, -2, 3, 10, 2), box(-2, 0, -2, 2, 12, 2), box(-2, 0, -2, 2, 12, 2)};

    private static AABB box(double x0, double y0, double z0, double x1, double y1, double z1) {
        return new AABB(x0 / 16.0, y0 / 16.0, z0 / 16.0, x1 / 16.0, y1 / 16.0, z1 / 16.0);
    }

    public static float partialTick() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
    }

    private static @Nullable Screen framedFor;
    private static Vector3d @Nullable [] framed;
    public static @Nullable WornChain mirrored;

    public static boolean viewsRig(SubLevel viewed) {
        return HandheldDiagramClient.isBody(viewed) || BuildMirrors.hardPointRig(viewed) != null;
    }

    public static @Nullable Pose3d frame(SubLevel viewed, float partialTicks) {
        Pose3d torso = posedTorso(viewed, partialTicks);
        if (torso == null) {
            WearerRig.State state = figure(viewed, partialTicks);
            if (state == null) return null;
            torso = HardPointDiagrams.torso(state);
        }
        if (HandheldDiagramClient.isBody(viewed)) {
            viewed.logicalPose().set(torso);
            viewed.updateLastPose();
        }
        return torso;
    }

    private static @Nullable Pose3d posedTorso(SubLevel viewed, float partialTicks) {
        if (HandheldDiagramClient.isBody(viewed)) return null;
        BuildMirrors.Rig rig = BuildMirrors.hardPointRig(viewed);
        if (rig == null || rig.wearer() == null) return null;
        WearerRig.State before = WearerRig.posedBefore(rig.wearer());
        if (before == null) return null;
        Pose3d from = HardPointDiagrams.torso(before);
        Pose3d to = HardPointDiagrams.torso(WearerRig.posed(rig.wearer()));
        from.position().lerp(to.position(), partialTicks);
        from.orientation().slerp(to.orientation(), partialTicks);
        from.rotationPoint().lerp(to.rotationPoint(), partialTicks);
        from.scale().lerp(to.scale(), partialTicks);
        return from;
    }

    private static WearerRig.@Nullable State figure(SubLevel viewed, float partialTicks) {
        if (!HandheldDiagramClient.isBody(viewed)) return figure(BuildMirrors.hardPointRig(viewed), partialTicks);
        Player player = HandheldDiagramClient.bodyOf(viewed);
        return player == null ? null : WearerRig.State.of(player, partialTicks);
    }

    private static WearerRig.@Nullable State figure(BuildMirrors.@Nullable Rig rig, float partialTicks) {
        if (rig == null) return null;
        if (rig.wearer() != null) return WearerRig.State.of(rig.wearer(), partialTicks);
        ClientLevel level = Minecraft.getInstance().level;
        if (rig.host() == null || level == null
                || !(level.getBlockEntity(rig.host()) instanceof MannequinBlockEntity mannequin)) return null;
        return mannequin.figure(partialTicks);
    }

    public static Vector3d @Nullable [] extents(SubLevel viewed, float partialTicks) {
        if (!(viewed instanceof ClientSubLevel)) return null;
        WearerRig.State figure = figure(viewed, partialTicks);
        if (figure == null) return null;
        BuildMirrors.Rig rig = BuildMirrors.hardPointRig(viewed);
        Pose3dc frame = frame(viewed, partialTicks);
        if (frame == null) return null;
        Vector3d min = new Vector3d(Double.POSITIVE_INFINITY);
        Vector3d max = new Vector3d(Double.NEGATIVE_INFINITY);
        for (ClientSubLevel part : mirrored != null ? mirrored : rig == null ? List.<ClientSubLevel>of() : rig.parts()) {
            BoundingBox3ic box = part.getPlot().getBoundingBox();
            if (box == null || box == BoundingBox3i.EMPTY) continue;
            Pose3dc pose = part.renderPose(partialTicks);
            for (int corner = 0; corner < 8; corner++) {
                Vector3d point = new Vector3d((corner & 1) == 0 ? box.minX() : box.maxX() + 1,
                        (corner & 2) == 0 ? box.minY() : box.maxY() + 1, (corner & 4) == 0 ? box.minZ() : box.maxZ() + 1);
                extend(frame.transformPositionInverse(pose.transformPosition(point)), min, max);
            }
        }
        for (int part = 0; part < FIGURE_PARTS.length; part++) {
            Matrix4d bone = WearerRig.bone(figure, FIGURE_PARTS[part], null);
            AABB box = FIGURE[part];
            for (int corner = 0; corner < 8; corner++) {
                Vector3d point = bone.transformPosition(new Vector3d((corner & 1) == 0 ? box.minX : box.maxX,
                        (corner & 2) == 0 ? box.minY : box.maxY, (corner & 4) == 0 ? box.minZ : box.maxZ));
                extend(frame.transformPositionInverse(point), min, max);
            }
        }
        return min.isFinite() && max.isFinite() ? new Vector3d[] {min, max} : null;
    }

    public static @Nullable BoundingBox3ic bounds(SubLevel viewed, float partialTicks) {
        Vector3d[] extents = extents(viewed, partialTicks);
        if (extents == null) return null;
        Vector3d min = extents[0];
        Vector3d max = extents[1];
        Screen screen = Minecraft.getInstance().screen;
        if (screen != framedFor || framed == null) {
            framedFor = screen;
            framed = new Vector3d[] {new Vector3d(min), new Vector3d(max)};
        } else {
            framed[0].min(min);
            framed[1].max(max);
        }
        min.set(framed[0]);
        max.set(framed[1]);
        return new BoundingBox3i((int) Math.floor(min.x), (int) Math.floor(min.y), (int) Math.floor(min.z),
                (int) Math.ceil(max.x) - 1, (int) Math.ceil(max.y) - 1, (int) Math.ceil(max.z) - 1);
    }

    public static @Nullable Vector3d centre(SubLevel viewed, @Nullable DiagramDataPacket data) {
        if (data == null || !viewsRig(viewed)) return null;
        for (Map.Entry<ForceGroup, List<PointForce>> entry : data.forces().entrySet())
            if (HardPointDiagrams.isGravity(entry.getKey()) && !entry.getValue().isEmpty())
                return new Vector3d(entry.getValue().getFirst().point());
        return null;
    }

    public static void drawStandIn(ClientLevel level, Collection<ClientSubLevel> parts, Matrix4f modelView,
                                   Vector3d camera, float partialTicks, MultiBufferSource.BufferSource buffers) {
        if (parts instanceof WornChain worn) {
            drawWearer(worn.wearer, modelView, camera, partialTicks, buffers);
            return;
        }
        if (parts.isEmpty()) return;
        BuildMirrors.Rig rig = BuildMirrors.hardPointRig(parts.iterator().next());
        if (rig == null) return;
        if (rig.wearer() != null) {
            drawWearer(rig.wearer(), modelView, camera, partialTicks, buffers);
            return;
        }
        BlockPos host = rig.host();
        if (host == null) return;
        if (!(level.getBlockEntity(host) instanceof MannequinBlockEntity mannequin)) return;
        if (!(Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(mannequin)
                instanceof SuitHostRenderers.Mannequin renderer)) return;
        PoseStack pose = new PoseStack();
        pose.mulPose(new Matrix4f(modelView));
        pose.translate(host.getX() - camera.x, host.getY() - camera.y, host.getZ() - camera.z);
        renderer.drawBody(mannequin, partialTicks, pose, buffers, LevelRenderer.getLightColor(level, host),
                OverlayTexture.NO_OVERLAY);
    }

    private static void drawWearer(Player wearer, Matrix4f modelView, Vector3d camera, float partialTicks,
                                   MultiBufferSource.BufferSource buffers) {
        Minecraft minecraft = Minecraft.getInstance();
        EntityRenderDispatcher entities = minecraft.getEntityRenderDispatcher();
        PoseStack pose = new PoseStack();
        pose.mulPose(new Matrix4f(modelView));
        Vec3 at = wearer.getPosition(partialTicks);
        entities.setRenderShadow(false);
        HatRendering.buildsHidden = true;
        try {
            entities.render(wearer, at.x - camera.x, at.y - camera.y, at.z - camera.z,
                    Mth.lerp(partialTicks, wearer.yRotO, wearer.getYRot()), partialTicks, pose, buffers,
                    entities.getPackedLightCoords(wearer, partialTicks));
        } finally {
            HatRendering.buildsHidden = false;
            entities.setRenderShadow(minecraft.options.entityShadows().get());
        }
    }

    public static void registerClient() {
        FreeCursor.usableEntities(entity -> entity instanceof DiagramEntity);
    }

    private static void extend(Vector3d point, Vector3d min, Vector3d max) {
        if (!point.isFinite()) return;
        min.min(point);
        max.max(point);
    }

    private HardPointDiagramView() {}
}
