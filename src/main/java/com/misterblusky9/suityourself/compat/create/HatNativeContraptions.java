package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.compat.create.HatNativeContraptionsPayload;
import com.misterblusky9.pym.api.Detached;
import com.misterblusky9.pym.api.Hosted;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.misterblusky9.suityourself.compat.aeronautics.AeroPropellers;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class HatNativeContraptions {
    private static final String ENTRIES = "entries";
    private static final int WINDOW = 40;
    private static final int PATIENCE = 40;
    private static final Map<UUID, Set<UUID>> KNOWN = new HashMap<>();
    private static final Map<UUID, Integer> RESUME = new HashMap<>();
    private static final Map<UUID, Long> LAST_TICK = new HashMap<>();
    private static final Map<UUID, Scan> SCANS = new HashMap<>();
    private static int joins;

    private record Found(ServerSubLevel part, AbstractContraptionEntity entity) {}

    private record Scan(int joins, Set<UUID> parts, List<Found> found) {}

    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof AbstractContraptionEntity) joins++;
    }

    public static void started(UUID token) {
        RESUME.put(token, WINDOW + PATIENCE);
        KNOWN.remove(token);
        LAST_TICK.remove(token);
        SCANS.remove(token);
    }

    public static void forget(UUID token) {
        RESUME.remove(token);
        KNOWN.remove(token);
        LAST_TICK.remove(token);
        SCANS.remove(token);
    }

    private static List<ServerSubLevel> parts(ServerSubLevel root) {
        List<ServerSubLevel> parts = new ArrayList<>();
        parts.add(root);
        if (Hosted.isRoot(root)) parts.addAll(Hosted.members(root));
        else parts.addAll(Detached.children(root));
        return parts;
    }

    private static List<Found> find(ServerSubLevel root) {
        return ready(scan(root.getLevel(), parts(root)));
    }

    private static List<Found> find(UUID token, ServerSubLevel root) {
        List<ServerSubLevel> parts = parts(root);
        Set<UUID> ids = new HashSet<>();
        for (ServerSubLevel part : parts) ids.add(part.getUniqueId());
        Scan scan = SCANS.get(token);
        if (scan == null || scan.joins() != joins || !scan.parts().equals(ids)) {
            scan = new Scan(joins, ids, scan(root.getLevel(), parts));
            SCANS.put(token, scan);
        }
        return ready(scan.found());
    }

    private static List<Found> ready(List<Found> scanned) {
        List<Found> ready = new ArrayList<>(scanned.size());
        for (Found found : scanned) {
            AbstractContraptionEntity entity = found.entity();
            if (entity.isAlive() && entity.isReadyForRender() && entity.getContraption() != null) ready.add(found);
        }
        return ready;
    }

    private static List<Found> scan(ServerLevel level, List<ServerSubLevel> parts) {
        List<Found> found = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        for (ServerSubLevel part : parts) {
            AABB area = null;
            for (PlotChunkHolder holder : part.getPlot().getLoadedChunks()) {
                ChunkPos at = holder.getChunk().getPos();
                AABB column = new AABB(at.getMinBlockX(), level.getMinBuildHeight(), at.getMinBlockZ(),
                        at.getMaxBlockX() + 1, level.getMaxBuildHeight(), at.getMaxBlockZ() + 1);
                area = area == null ? column : area.minmax(column);
            }
            if (area == null) continue;
            for (AbstractContraptionEntity entity : level.getEntities(
                    EntityTypeTest.forClass(AbstractContraptionEntity.class), area,
                    candidate -> candidate.isAlive() && Sable.HELPER.getContaining(candidate) == part)) {
                if (seen.add(entity.getUUID())) found.add(new Found(part, entity));
            }
        }
        return found;
    }

    private static CompoundTag entry(Found found, boolean full) {
        AbstractContraptionEntity entity = found.entity();
        CompoundTag entry = new CompoundTag();
        entry.putUUID("uuid", entity.getUUID());
        entry.putUUID("part", found.part().getUniqueId());
        entry.putDouble("x", entity.getX());
        entry.putDouble("y", entity.getY());
        entry.putDouble("z", entity.getZ());
        if (entity instanceof ControlledContraptionEntity controlled) {
            entry.putBoolean("controlled", true);
            entry.putFloat("angle", controlled.getAngle(1.0F));
        }
        AeroPropellers.write(entity, entry);
        if (full) {
            CompoundTag data = entity.saveWithoutId(new CompoundTag());
            data.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
            entry.put("entity", data);
        }
        return entry;
    }

    public static CompoundTag snapshot(ServerSubLevel root) {
        CompoundTag tag = new CompoundTag();
        ListTag entries = new ListTag();
        for (Found found : find(root)) entries.add(entry(found, true));
        tag.put(ENTRIES, entries);
        return tag;
    }

    public static boolean publish(UUID token, ServerSubLevel root) {
        if (!Hosted.isRoot(root)) return false;
        long tick = root.getLevel().getGameTime();
        if (LAST_TICK.getOrDefault(token, Long.MIN_VALUE) == tick) return false;
        LAST_TICK.put(token, tick);
        int resume = RESUME.getOrDefault(token, 0);
        if (resume > WINDOW && HatContraptions.loaded(parts(root))) resume = WINDOW;
        if (resume > WINDOW) {
            RESUME.put(token, resume - 1);
        } else if (resume > 0) {
            if ((resume % 5) == 0) HatContraptions.resume(root, parts(root), resume == WINDOW);
            if (resume == 1) {
                RESUME.remove(token);
                HatContraptions.settled(root, parts(root));
            } else {
                RESUME.put(token, resume - 1);
            }
        }

        Set<UUID> sent = KNOWN.get(token);
        Set<UUID> before = sent == null ? Set.of() : sent;
        Set<UUID> after = new HashSet<>();
        ListTag entries = new ListTag();
        for (Found found : find(token, root)) {
            UUID id = found.entity().getUUID();
            after.add(id);
            entries.add(entry(found, !before.contains(id)));
        }
        boolean changed = !after.equals(before);
        KNOWN.put(token, after);
        if (root.getTrackingPlayers().isEmpty() || (sent != null && sent.isEmpty() && after.isEmpty())) return changed;
        CompoundTag tag = new CompoundTag();
        tag.put(ENTRIES, entries);
        HatNativeContraptionsPayload payload = new HatNativeContraptionsPayload(token, tag);
        for (UUID id : root.getTrackingPlayers()) {
            if (root.getLevel().getPlayerByUUID(id) instanceof ServerPlayer viewer)
                PacketDistributor.sendToPlayer(viewer, payload);
        }
        return changed;
    }

    private HatNativeContraptions() {}
}
