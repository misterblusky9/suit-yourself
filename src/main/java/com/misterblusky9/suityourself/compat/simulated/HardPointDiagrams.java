package com.misterblusky9.suityourself.compat.simulated;

import com.misterblusky9.pym.api.Detached;
import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.pym.api.Pym;
import com.misterblusky9.suityourself.block.MannequinBlockEntity;
import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.HardPointPush;
import com.misterblusky9.suityourself.build.WearerRig;
import com.misterblusky9.suityourself.item.HardPointItem;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.force.ForceGroup;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup.PointForce;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.entities.diagram.DiagramEntity;
import dev.simulated_team.simulated.network.packets.contraption_diagram.DiagramDataPacket;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class HardPointDiagrams {
    public static final double DISPLAY = 1.0D / (HardPointItem.SCALE * HardPointItem.SCALE * HardPointItem.SCALE);
    private static final String GRAVITY_KEY = "force_group.sable.gravity";
    private static final Set<ServerSubLevel> RECORDING = Collections.newSetFromMap(new IdentityHashMap<>());

    public record Rig(List<ServerSubLevel> parts, Vector3d body, double bodyMass, Pose3dc frame) {}

    public static Pose3d torso(WearerRig.State figure) {
        return WearerRig.frame(figure, Bone.HARD_POINT, null, new Vector3d(), HardPointItem.SCALE);
    }

    public static @Nullable Rig rig(@Nullable SubLevel subLevel) {
        ServerSubLevel root = root(subLevel);
        if (root == null) return null;
        List<ServerSubLevel> builds = new ArrayList<>();
        Vector3d body;
        double bodyMass;
        Pose3d frame;
        ServerPlayer wearer = HardPointPush.wearerOf(root);
        if (wearer != null) {
            builds.addAll(HardPointPush.hardPoints(wearer));
            WearerRig.State posed = WearerRig.posed(wearer);
            body = BodyPoses.centre(wearer).add(posed.feet().x() - wearer.getX(), posed.feet().y() - wearer.getY(),
                    posed.feet().z() - wearer.getZ());
            bodyMass = HardPointPush.playerMass(Pym.entities().scaleOf(wearer));
            frame = torso(posed);
        } else {
            BuildHostBlockEntity.Site site = BuildSites.siteOf(root);
            if (site == null || !site.bone().bodySpot()) return null;
            BuildHostBlockEntity host = site.host();
            for (BuildHostBlockEntity.Site other : host.sites()) {
                ServerSubLevel build = other.bone().bodySpot() && other.hat() != null ? BuildSites.live(other.hat()) : null;
                if (build != null && !build.isRemoved()) builds.add(build);
            }
            BlockPos pos = host.getBlockPos();
            body = new Vector3d(pos.getX() + 0.5D, pos.getY() + BodyPoses.PIVOT, pos.getZ() + 0.5D);
            bodyMass = HardPointPush.playerMass(1.0D);
            if (host instanceof MannequinBlockEntity mannequin) {
                frame = torso(mannequin.figure(1.0F));
            } else {
                frame = new Pose3d();
                frame.set(root.logicalPose());
            }
        }
        if (!builds.contains(root)) return null;
        List<ServerSubLevel> parts = new ArrayList<>();
        Set<ServerSubLevel> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ServerSubLevel build : builds) {
            List<ServerSubLevel> group = new ArrayList<>();
            group.add(build);
            group.addAll(Detached.children(build));
            group.addAll(Hosted.members(build));
            for (ServerSubLevel part : group) if (!part.isRemoved() && seen.add(part)) parts.add(part);
        }
        return new Rig(parts, body, bodyMass, frame);
    }

    private static @Nullable ServerSubLevel root(@Nullable SubLevel subLevel) {
        if (!(subLevel instanceof ServerSubLevel at)) return null;
        Set<ServerSubLevel> seen = new HashSet<>();
        while (at != null && seen.add(at)) {
            if (BuildSites.isAttached(at) || CarriedBuilds.isWorn(at) || HardPointPush.wearerOf(at) != null) return at;
            ServerSubLevel root = Hosted.rootOf(at);
            at = root != null && root != at ? root : Detached.parent(at);
        }
        return null;
    }

    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getTarget() instanceof DiagramEntity diagram)) return;
        ServerSubLevel root = root(Sable.HELPER.getContaining(diagram));
        if (root != null && CarriedBuilds.isWorn(root)) event.setCanceled(true);
    }

    public static void record(SubLevel subLevel) {
        Rig rig = rig(subLevel);
        if (rig == null) return;
        for (ServerSubLevel part : rig.parts()) {
            part.enableIndividualQueuedForcesTracking(true);
            RECORDING.add(part);
        }
    }

    public static void stopRecording(Level level) {
        RECORDING.removeIf(part -> {
            if (part.getLevel() != level) return false;
            if (!part.isRemoved()) part.enableIndividualQueuedForcesTracking(false);
            return true;
        });
    }

    public static DiagramDataPacket combine(ServerSubLevel viewed, Rig rig, Function<ServerSubLevel, DiagramDataPacket> single) {
        ForceGroup gravity = null;
        Pose3dc view = rig.frame();
        Quaterniond fromWorld = new Quaterniond(view.orientation()).conjugate();
        Map<ForceGroup, List<PointForce>> forces = new Object2ObjectOpenHashMap<>();
        double mass = rig.bodyMass();
        Vector3d centre = new Vector3d(rig.body()).mul(mass);
        for (ServerSubLevel part : rig.parts()) {
            if (part.isRemoved() || part.getMassTracker().isInvalid()) continue;
            DiagramDataPacket data = single.apply(part);
            Pose3dc pose = part.logicalPose();
            Quaterniond turn = new Quaterniond(fromWorld).mul(pose.orientation());
            double partMass = data.mass();
            if (partMass > 0.0D && Double.isFinite(partMass)) {
                mass += partMass;
                centre.add(pose.transformPosition(new Vector3d(part.getMassTracker().getCenterOfMass())).mul(partMass));
            }
            for (Map.Entry<ForceGroup, List<PointForce>> entry : data.forces().entrySet()) {
                if (isGravity(entry.getKey())) {
                    gravity = entry.getKey();
                    continue;
                }
                List<PointForce> moved = forces.computeIfAbsent(entry.getKey(), key -> new ObjectArrayList<>());
                for (PointForce force : entry.getValue()) {
                    Vector3d point = view.transformPositionInverse(pose.transformPosition(new Vector3d(force.point())));
                    Vector3d vector = turn.transform(new Vector3d(force.force())).mul(DISPLAY);
                    if (point.isFinite() && vector.isFinite()) moved.add(new PointForce(point, vector));
                }
            }
        }
        forces.values().removeIf(List::isEmpty);
        Vector3d local = view.transformPositionInverse(centre.div(mass));
        Vector3d weight = fromWorld.transform(new Vector3d(DimensionPhysicsData.getGravity(viewed.getLevel()))).mul(mass * DISPLAY);
        if (gravity != null) forces.put(gravity, List.of(new PointForce(local, weight)));
        return new DiagramDataPacket(forces, mass * DISPLAY);
    }

    public static DiagramDataPacket body(Player player) {
        double mass = HardPointPush.playerMass(Pym.entities().scaleOf(player)) * DISPLAY;
        Pose3d frame = torso(WearerRig.State.of(player, 1.0F));
        Vector3d centre = frame.transformPositionInverse(BodyPoses.centre(player));
        Vector3d weight = new Quaterniond(frame.orientation()).conjugate()
                .transform(new Vector3d(DimensionPhysicsData.getGravity(player.level()))).mul(mass);
        Map<ForceGroup, List<PointForce>> forces = new Object2ObjectOpenHashMap<>();
        for (ForceGroup group : ForceGroups.REGISTRY)
            if (isGravity(group)) forces.put(group, List.of(new PointForce(centre, weight)));
        return new DiagramDataPacket(forces, mass);
    }

    public static boolean isGravity(ForceGroup group) {
        return group.name().getContents() instanceof TranslatableContents name && GRAVITY_KEY.equals(name.getKey());
    }

    private HardPointDiagrams() {}
}
