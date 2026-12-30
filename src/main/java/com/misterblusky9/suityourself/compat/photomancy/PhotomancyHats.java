package com.misterblusky9.suityourself.compat.photomancy;

import com.misterblusky9.suityourself.build.HatDummyBlock;
import dev.ryanhcode.sable.sublevel.SubLevel;

public final class PhotomancyHats {
    public static boolean isHat(SubLevel subLevel) {
        return HatDummyBlock.isDummy(subLevel.getLevel().getBlockState(subLevel.getPlot().getCenterBlock()));
    }

    private PhotomancyHats() {}
}
