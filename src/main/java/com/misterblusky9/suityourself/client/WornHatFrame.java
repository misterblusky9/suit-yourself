package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.HeldBuilds;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.build.WearerRig;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class WornHatFrame {
    private WornHatFrame() {}

    public static @Nullable Vector3d headPixels(ClientSubLevel hat, Player wearer, Vector3d world, float partialTick) {
        Pose3d head = at(hat, wearer, partialTick);
        if (head == null) return null;
        double model = head.scale().x() / BuildSites.scale(HatRendering.headwear(wearer));
        Vector3d local = new Vector3d(world).sub(head.position());
        head.orientation().conjugate(new Quaterniond()).transform(local);
        return local.mul(16.0 / model);
    }

    public static @Nullable Pose3d at(ClientSubLevel hat, Player wearer, float partialTick) {
        return at(hat, wearer, new BuildMirrors.Piece(HatRendering.headwear(wearer), Bone.HEAD, null), partialTick);
    }

    public static @Nullable Pose3d at(ClientSubLevel build, Player wearer, BuildMirrors.Piece piece, float partialTick) {
        WearerRig.State state = WearerRig.State.of(wearer, partialTick);
        if (state.unusual()) return null;
        ItemStack stack = piece.stack();
        int[] offset = Pieces.offset(stack, piece.bone());
        return HeldBuilds.frame(state, stack, piece.bone(), piece.arm(),
                BuildSites.rotationPoint(build, piece.bone(), new Vector3d(offset[0], offset[1], offset[2]), stack));
    }
}
