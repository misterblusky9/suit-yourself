package com.misterblusky9.suityourself.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.ContraptionHandlerClient;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.content.contraptions.render.ContraptionEntityRenderer;
import com.misterblusky9.pym.api.client.Mirrors;
import com.misterblusky9.suityourself.api.client.SuitClientExtension;
import com.misterblusky9.suityourself.client.BuildMirrors;
import com.misterblusky9.suityourself.compat.aeronautics.AeroPropellers;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public final class HatNativeContraptionRender {
    private static final double REACH = 128.0D;
    private static final Map<UUID, Map<UUID, Preview>> ALL = new HashMap<>();

    private static final class Preview {
        UUID part;
        AbstractContraptionEntity model;
        @Nullable AbstractContraptionEntity live;
        long soughtTick = Long.MIN_VALUE;
        double x, y, z;
        float lastAngle, angle;
        long receivedTick;

        Preview(UUID part, AbstractContraptionEntity model) {
            this.part = part;
            this.model = model;
        }
    }

    public static void accept(UUID token, CompoundTag states) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Map<UUID, Preview> previews = ALL.computeIfAbsent(token, ignored -> new HashMap<>());
        Set<UUID> current = new HashSet<>();
        for (Tag tag : states.getList("entries", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) tag;
            if (!entry.hasUUID("uuid") || !entry.hasUUID("part")) continue;
            UUID id = entry.getUUID("uuid");
            UUID part = entry.getUUID("part");
            current.add(id);
            Preview preview = previews.get(id);
            if (preview == null && entry.contains("entity", Tag.TAG_COMPOUND)) {
                try {
                    Entity entity = EntityType.loadEntityRecursive(entry.getCompound("entity"), level, loaded -> loaded);
                    if (!(entity instanceof AbstractContraptionEntity contraption) || contraption.getContraption() == null)
                        continue;
                    preview = new Preview(part, contraption);
                    preview.angle = entry.getFloat("angle");
                    preview.lastAngle = preview.angle;
                    previews.put(id, preview);
                } catch (RuntimeException exception) {
                    LogUtils.getLogger().warn("Cannot open hat native contraption {}", id, exception);
                    continue;
                }
            }
            if (preview == null) continue;
            preview.part = part;
            preview.x = entry.getDouble("x");
            preview.y = entry.getDouble("y");
            preview.z = entry.getDouble("z");
            preview.model.setPos(preview.x, preview.y, preview.z);
            AeroPropellers.read(preview.model, entry);
            if (entry.getBoolean("controlled")) {
                preview.lastAngle = preview.angle;
                preview.angle = entry.getFloat("angle");
                preview.receivedTick = level.getGameTime();
            }
        }
        previews.keySet().retainAll(current);
        if (previews.isEmpty()) ALL.remove(token);
    }

    public static void draw(UUID token, ClientSubLevel part, Vector3dc origin,
                            PoseStack pose, MultiBufferSource buffers, int light) {
        Map<UUID, Preview> previews = ALL.get(token);
        if (previews == null || previews.isEmpty()) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || part.isRemoved()) return;
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        for (Map.Entry<UUID, Preview> entry : previews.entrySet()) {
            Preview preview = entry.getValue();
            if (!part.getUniqueId().equals(preview.part)) continue;
            AbstractContraptionEntity model = preview.model;
            Contraption contraption = model.getContraption();
            if (contraption == null || !model.isReadyForRender()) continue;
            pose.pushPose();
            pose.translate(preview.x - origin.x(), preview.y - origin.y(), preview.z - origin.z());
            try {
                if (model instanceof ControlledContraptionEntity controlled) {
                    float step = preview.receivedTick == level.getGameTime() ? partial : 1.0F;
                    controlled.setAngle(Mth.rotLerp(step, preview.lastAngle, preview.angle));
                }
                model.applyLocalTransforms(pose, 1.0F);
                var renderWorld = contraption.getOrCreateClientContraptionLazy().getRenderLevel();
                for (RenderType layer : RenderType.chunkBufferLayers()) {
                    SuperByteBuffer mesh = ContraptionEntityRenderer.getBuffer(contraption, renderWorld, layer);
                    if (!mesh.isEmpty()) mesh.light(light).renderInto(pose, buffers.getBuffer(layer));
                }
                AbstractContraptionEntity live = live(preview, part, entry.getKey(), level.getGameTime());
                Contraption moving = live == null ? contraption : live.getContraption();
                boolean ticking = live != null && !live.isRemoved();
                HatContraptionParts.draw(moving, pose, buffers, light, ticking ? partial : 0.0F);
            } catch (RuntimeException exception) {
                LogUtils.getLogger().debug("Hat native contraption {} render failed", entry.getKey(), exception);
            } finally {
                pose.popPose();
            }
        }
    }

    private static @Nullable AbstractContraptionEntity live(Preview preview, ClientSubLevel part, UUID id, long tick) {
        if (preview.live != null && !preview.live.isRemoved() || preview.soughtTick == tick) return preview.live;
        preview.soughtTick = tick;
        for (Entity entity : Mirrors.entities(part))
            if (entity.getUUID().equals(id) && entity instanceof AbstractContraptionEntity found
                    && found.getContraption() != null) preview.live = found;
        return preview.live;
    }

    public static @Nullable SuitClientExtension.CursorHit pick(ClientSubLevel part, Vec3 from, Vec3 to) {
        Vec3 span = to.subtract(from);
        Vec3 end = span.length() > REACH ? from.add(span.normalize().scale(REACH)) : to;
        ContraptionHit best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (Map<UUID, Preview> previews : ALL.values()) {
            for (Map.Entry<UUID, Preview> entry : previews.entrySet()) {
                Preview preview = entry.getValue();
                if (!part.getUniqueId().equals(preview.part) || preview.model.getContraption() == null) continue;
                BlockHitResult hit = ContraptionHandlerClient.rayTraceContraption(from, end, preview.model);
                if (hit == null) continue;
                Vec3 at = preview.model.toGlobalVector(hit.getLocation(), 1.0F);
                double distance = at.distanceToSqr(from);
                if (distance >= bestDistance) continue;
                bestDistance = distance;
                best = new ContraptionHit(at, entry.getKey(), part, hit);
            }
        }
        return best;
    }

    private static final class ContraptionHit extends SuitClientExtension.CursorHit {
        private final UUID contraption;
        private final ClientSubLevel part;
        private final BlockHitResult hit;

        private ContraptionHit(Vec3 at, UUID contraption, ClientSubLevel part, BlockHitResult hit) {
            super(at);
            this.contraption = contraption;
            this.part = part;
            this.hit = hit;
        }

        @Override
        public void use(LocalPlayer player) {
            for (Entity entity : Mirrors.entities(part)) {
                if (!entity.getUUID().equals(contraption) || !(entity instanceof AbstractContraptionEntity real)) continue;
                if (WearerContraptionUsePayload.use(player, real, hit.getBlockPos(), hit.getDirection())
                        && !BuildMirrors.onTin(part))
                    player.swing(InteractionHand.MAIN_HAND);
                break;
            }
            PacketDistributor.sendToServer(new WearerContraptionUsePayload(contraption, hit.getBlockPos(), hit.getDirection()));
        }
    }

    public static void extents(UUID token, ClientSubLevel part, Consumer<AABB> extents) {
        for (Preview preview : ALL.getOrDefault(token, Map.of()).values()) {
            Contraption contraption = preview.model.getContraption();
            if (!part.getUniqueId().equals(preview.part) || contraption == null || contraption.bounds == null
                    || contraption.anchor == null) continue;
            BlockPos anchor = contraption.anchor;
            if (!part.getPlot().contains(new Vector3d(anchor.getX() + 0.5D, anchor.getY() + 0.5D, anchor.getZ() + 0.5D)))
                anchor = BlockPos.containing(preview.x, preview.y, preview.z);
            extents.accept(contraption.bounds.move(anchor));
        }
    }

    public static boolean drawnByPreview(UUID token, Entity entity) {
        Map<UUID, Preview> previews = ALL.get(token);
        return previews != null && entity instanceof AbstractContraptionEntity && previews.containsKey(entity.getUUID());
    }

    public static void forget(UUID token) {
        ALL.remove(token);
    }

    public static void clear() {
        ALL.clear();
    }

    private HatNativeContraptionRender() {}
}
