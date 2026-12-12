package com.misterblusky9.suityourself.client;

import com.misterblusky9.pym.api.client.LostAndFoundView;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.item.ModDataComponents;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class LostAndFoundHats {
    private static final Map<ClientSubLevel, Boolean> SHOWS = new WeakHashMap<>();

    public static void register() {
        LostAndFoundView.invisibleWhen(LostAndFoundHats::invisible);
    }

    private static boolean invisible(ItemStack stack) {
        UUID token = BuildHostBlockEntity.token(stack);
        if (token == null || !stack.getOrDefault(ModDataComponents.CUSTOM_SPRITE.get(), true)
                || HatStandBlockEntity.headwearLayer(stack) != HatStandBlockEntity.LAYER_REMOVED) return false;
        ClientSubLevel mirror = BuildMirrors.get(stack);
        if (mirror == null) return true;
        if (shows(mirror)) return false;
        for (BuildMirrors.Rider rider : BuildMirrors.riders(token))
            if (shows(rider.mirror())) return false;
        return true;
    }

    private static boolean shows(ClientSubLevel mirror) {
        return SHOWS.computeIfAbsent(mirror, LostAndFoundHats::scan);
    }

    private static boolean scan(ClientSubLevel mirror) {
        for (PlotChunkHolder holder : mirror.getPlot().getLoadedChunks()) {
            for (LevelChunkSection section : holder.getChunk().getSections()) {
                if (section.hasOnlyAir()) continue;
                for (int y = 0; y < 16; y++)
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            BlockState state = section.getBlockState(x, y, z);
                            if (!state.isAir() && !state.is(ModBlocks.HAT_DUMMY.get())) return true;
                        }
            }
        }
        return false;
    }

    private LostAndFoundHats() {}
}
