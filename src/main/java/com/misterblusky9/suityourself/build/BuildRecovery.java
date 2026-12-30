package com.misterblusky9.suityourself.build;

import com.misterblusky9.pym.api.LostAndFound;
import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.compat.WornHats;
import com.misterblusky9.suityourself.item.ModDataComponents;
import com.misterblusky9.suityourself.item.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public final class BuildRecovery implements LostAndFound.Source {
    private record Found(UUID token, ServerLevel level, ItemStack carrier, long modified) {}

    public static void register() {
        LostAndFound.register(new BuildRecovery());
        LostAndFound.carriedIn(WornHats::forEach);
    }

    @Override
    public String mod() {
        return SuitYourself.MOD_ID;
    }

    @Override
    public void tokens(ItemStack stack, Consumer<UUID> out) {
        for (Bone bone : Pieces.built(stack)) {
            UUID token = Pieces.token(stack, bone);
            if (token != null) out.accept(token);
        }
    }

    @Override
    public @Nullable String creator(ItemStack stack) {
        return Pieces.maker(stack);
    }

    @Override
    public List<LostAndFound.Entry> lost(MinecraftServer server, Set<UUID> held) {
        Map<UUID, Found> lost = new HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            HatStorage storage = HatStorage.getOrLoad(level);
            for (UUID token : storage.tokens()) {
                if (held.contains(token) || !away(token)) continue;
                CompoundTag saved = storage.peek(token);
                if (saved == null || !BuildSites.hasStoredBuild(saved)) continue;
                lost.put(token, new Found(token, level, storage.carrier(token, level.registryAccess()),
                        storage.modified(token)));
            }
        }
        List<Found> newest = new ArrayList<>(lost.values());
        newest.sort(Comparator.comparingLong(Found::modified).reversed());
        Set<UUID> placed = new HashSet<>();
        List<LostAndFound.Entry> found = new ArrayList<>();
        for (Found next : newest) {
            if (!placed.add(next.token())) continue;
            if (!Pieces.carries(next.carrier(), next.token())) {
                found.add(placeholder(next));
                continue;
            }
            ItemStack item = next.carrier().copy();
            List<UUID> tokens = new ArrayList<>();
            long modified = 0L;
            for (Bone bone : Pieces.built(item)) {
                UUID token = Pieces.token(item, bone);
                Found part = lost.get(token);
                if (part == null || !token.equals(next.token()) && !placed.add(token)) {
                    clear(item, bone);
                    continue;
                }
                tokens.add(token);
                modified = Math.max(modified, part.modified());
                Pieces.stampEpoch(item, bone, HatStorage.getOrLoad(part.level()).epoch(token));
            }
            found.add(new LostAndFound.Entry(this, tokens, next.level(), item, false, modified));
        }
        return found;
    }

    @Override
    public boolean stillLost(LostAndFound.Entry entry) {
        for (UUID token : entry.tokens())
            if (BuildSites.storedIn(entry.level(), token) == null || !away(token)) return false;
        return true;
    }

    @Override
    public ItemStack take(LostAndFound.Entry entry) {
        ItemStack item = entry.item().copy();
        for (Bone bone : Pieces.built(item)) {
            UUID token = Pieces.token(item, bone);
            if (entry.tokens().contains(token)) Pieces.stampEpoch(item, bone, BuildSites.claim(entry.level(), token));
        }
        return item;
    }

    @Override
    public @Nullable LostAndFound.Entry store(ServerLevel level, ItemStack stack) {
        List<UUID> tokens = new ArrayList<>();
        List<ServerLevel> levels = new ArrayList<>();
        for (Bone bone : Pieces.built(stack)) {
            UUID token = Pieces.token(stack, bone);
            if (BuildSites.live(token) != null || !BuildSites.current(level, token, stack, bone)) return null;
            ServerLevel stored = BuildSites.storedIn(level, token);
            if (stored == null) return null;
            tokens.add(token);
            levels.add(stored);
        }
        if (tokens.isEmpty()) return null;
        long modified = 0L;
        for (int i = 0; i < tokens.size(); i++) {
            HatStorage storage = HatStorage.getOrLoad(levels.get(i));
            storage.remember(tokens.get(i), stack, level.registryAccess());
            modified = Math.max(modified, storage.modified(tokens.get(i)));
        }
        return new LostAndFound.Entry(this, tokens, levels.getFirst(), stack.copy(), false, modified);
    }

    private static boolean away(UUID token) {
        return BuildSites.live(token) == null && !CarriedBuilds.holds(token);
    }

    private LostAndFound.Entry placeholder(Found found) {
        ItemStack item;
        if (found.carrier().isEmpty()) {
            item = new ItemStack(Items.LEATHER_HELMET);
            item.set(ModDataComponents.HEADWEAR_LAYER.get(), HatStandBlockEntity.LAYER_REMOVED);
        } else {
            item = new ItemStack(ModItems.HARD_POINT.get());
        }
        BuildHostBlockEntity.restore(item, found.token(), HatStorage.getOrLoad(found.level()).epoch(found.token()));
        return new LostAndFound.Entry(this, List.of(found.token()), found.level(), item, true,
                found.modified());
    }

    private static void clear(ItemStack item, Bone bone) {
        CompoundTag data = item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        Pieces.write(data, bone, null, 0, null, new int[3]);
        if (data.isEmpty()) item.remove(DataComponents.CUSTOM_DATA);
        else item.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }
}
