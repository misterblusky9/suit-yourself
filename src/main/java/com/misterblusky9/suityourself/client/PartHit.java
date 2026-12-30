package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class PartHit extends BlockHitResult {
    private final BuildHostBlockEntity host;
    private final Bone.Part part;

    PartHit(Vec3 location, Direction side, BlockPos pos, BuildHostBlockEntity host, Bone.Part part) {
        super(location, side, pos, false);
        this.host = host;
        this.part = part;
    }

    public ItemStack handle() {
        return part == Bone.Part.HAND ? host.stackIn(0) : ItemStack.EMPTY;
    }

    public Component name() {
        ItemStack handle = handle();
        return !handle.isEmpty() ? handle.getHoverName()
                : Component.translatable("suityourself.part." + part.name().toLowerCase(java.util.Locale.ROOT),
                ModBlocks.MANNEQUIN.get().getName());
    }

    public List<ItemStack> gear() {
        List<ItemStack> gear = new ArrayList<>();
        if (part == Bone.Part.HAND) return gear;
        Set<Integer> slots = new HashSet<>();
        for (BuildHostBlockEntity.Site site : host.sites())
            if (site.bone().part() == part && site.bone() != Bone.WAIST_BACK && !site.stack().isEmpty()
                    && slots.add(site.slot())) gear.add(site.stack());
        return gear;
    }
}
