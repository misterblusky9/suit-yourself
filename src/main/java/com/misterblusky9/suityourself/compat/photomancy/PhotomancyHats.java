package com.misterblusky9.suityourself.compat.photomancy;

import com.misterblusky9.suityourself.block.ModBlocks;
import dev.ryanhcode.sable.sublevel.SubLevel;

public final class PhotomancyHats {
    public static boolean isHat(SubLevel subLevel) {
        return subLevel.getLevel().getBlockState(subLevel.getPlot().getCenterBlock()).is(ModBlocks.HAT_DUMMY.get());
    }

    private PhotomancyHats() {}
}
