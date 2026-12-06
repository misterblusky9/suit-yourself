package com.misterblusky9.suityourself.build;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record HatFit(boolean inside, List<BlockPos> overlaps) {
    private static final Set<String> EMPTY_BLOCKS = Set.of("minecraft:air", "minecraft:cave_air",
            "minecraft:void_air", "minecraft:structure_void");

    public static HatFit of(Level level, SubLevel hat, Vec3i size, Iterable<BlockPos> solids, BlockPos anchor,
                            Rotation rotation, Mirror mirror) {
        BlockPos far = onHat(new BlockPos(size.getX() - 1, size.getY() - 1, size.getZ() - 1), anchor, rotation, mirror);
        if (Sable.HELPER.getContaining(level, anchor) != hat || Sable.HELPER.getContaining(level, far) != hat
                || level.isOutsideBuildHeight(anchor) || level.isOutsideBuildHeight(far)) return new HatFit(false, List.of());
        List<BlockPos> overlaps = new ArrayList<>();
        for (BlockPos local : solids)
            if (!level.getBlockState(onHat(local, anchor, rotation, mirror)).isAir()) overlaps.add(local);
        return new HatFit(true, overlaps);
    }

    public static List<BlockPos> templateSolids(StructureTemplate template) {
        CompoundTag saved = template.save(new CompoundTag());
        ListTag palette = saved.contains("palettes", Tag.TAG_LIST)
                ? saved.getList("palettes", Tag.TAG_LIST).getList(0)
                : saved.getList("palette", Tag.TAG_COMPOUND);
        ListTag blocks = saved.getList("blocks", Tag.TAG_COMPOUND);
        List<BlockPos> solids = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            int state = block.getInt("state");
            if (state < 0 || state >= palette.size() || EMPTY_BLOCKS.contains(palette.getCompound(state).getString("Name"))) continue;
            ListTag pos = block.getList("pos", Tag.TAG_INT);
            solids.add(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)));
        }
        return solids;
    }

    public static StructureTemplate withoutOverlaps(Level level, StructureTemplate template, Collection<BlockPos> overlaps) {
        if (overlaps.isEmpty()) return template;
        Set<BlockPos> skipped = new HashSet<>(overlaps);
        CompoundTag saved = template.save(new CompoundTag());
        ListTag blocks = saved.getList("blocks", Tag.TAG_COMPOUND);
        blocks.removeIf(block -> {
            ListTag pos = ((CompoundTag) block).getList("pos", Tag.TAG_INT);
            return skipped.contains(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)));
        });
        StructureTemplate kept = new StructureTemplate();
        kept.load(level.holderLookup(Registries.BLOCK), saved);
        return kept;
    }

    public static void fail(Player player, String key) {
        if (player != null) player.displayClientMessage(Component.translatable(key), true);
    }

    private static BlockPos onHat(BlockPos local, BlockPos anchor, Rotation rotation, Mirror mirror) {
        return StructureTemplate.transform(local, mirror, rotation, BlockPos.ZERO).offset(anchor);
    }
}
