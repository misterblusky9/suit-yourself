package com.misterblusky9.suityourself.compat.pocket;

import com.misterblusky9.suityourself.client.MannequinAim;
import com.misterblusky9.pocket.compat.HatsClient;
import com.misterblusky9.suityourself.api.client.SuitClientExtension;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.client.BuildMirrors;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class PocketHatsClient implements SuitClientExtension {
    public static void register() {
        SuitClientExtension.register(new PocketHatsClient());
        HatsClient.sameHat(BuildMirrors::sameBuild);
        HatsClient.aimThrough(MannequinAim::through);
    }

    static boolean isHat(SubLevel subLevel) {
        return BuildMirrors.isKnownHatPart(subLevel);
    }

    static boolean onStand(SubLevel subLevel) {
        return BuildMirrors.isStandingHatPart(subLevel);
    }

    static @Nullable SubLevel mirror(@Nullable UUID token) {
        return BuildMirrors.peek(token);
    }

    @Override
    public void mirrored(UUID token, CompoundTag mirror) {
        HatsClient.mirrored(token, mirror);
    }

    @Override
    public void egg(HatStandBlockEntity.NameEgg egg, ClientSubLevel part) {
        if (egg == HatStandBlockEntity.NameEgg.MELONS) HatsClient.showFacadeSkin(part);
    }

    @Override
    public @Nullable Component maker(ItemStack hat) {
        return HatsClient.sealedBy(hat);
    }

    private PocketHatsClient() {}
}
