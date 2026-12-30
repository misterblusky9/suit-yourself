package com.misterblusky9.suityourself.compat.simulated;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.client.BuildMirrors;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.entities.diagram.DiagramConfig;
import dev.simulated_team.simulated.content.entities.diagram.DiagramEntity;
import dev.simulated_team.simulated.content.entities.diagram.screen.DiagramScreen;
import dev.simulated_team.simulated.index.SimEntityTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class HandheldDiagramClient {
    private static final Map<Player, ClientSubLevel> BODIES = new HashMap<>();
    private static @Nullable DiagramEntity open;
    private static InteractionHand hand = InteractionHand.MAIN_HAND;

    public static boolean open(Player player, InteractionHand used) {
        ClientSubLevel viewed = viewed(player);
        if (viewed == null) viewed = body(player);
        if (viewed == null) return false;
        DiagramEntity sheet = DiagramEntity.create(SimEntityTypes.CONTRAPTION_DIAGRAM.get(), player.level());
        sheet.setId(-1);
        open = sheet;
        hand = used;
        DiagramScreen.open(sheet, HandheldDiagrams.read(player.getItemInHand(used).get(HandheldDiagrams.SETTINGS.get()), player.level()), viewed);
        if (isBody(viewed) && Minecraft.getInstance().screen instanceof DiagramScreen screen)
            screen.updateData(HardPointDiagrams.body(player));
        return true;
    }

    public static @Nullable ClientSubLevel suit(Player player) {
        ClientSubLevel viewed = viewed(player);
        return viewed != null && BuildMirrors.hardPointRig(viewed) != null ? viewed : body(player);
    }

    private static @Nullable ClientSubLevel body(Player player) {
        if (!(player.level() instanceof ClientLevel level)) return null;
        ClientSubLevel known = BODIES.get(player);
        if (known != null) return known;
        ClientSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return null;
        ClientSubLevel anchor = new ClientSubLevel(level, container.getOrigin().x, container.getOrigin().y, new Pose3d());
        anchor.setUniqueId(UUID.randomUUID());
        anchor.setName(player.getName().getString());
        BODIES.put(player, anchor);
        return anchor;
    }

    public static @Nullable Player bodyOf(@Nullable SubLevel subLevel) {
        if (subLevel == null) return null;
        for (Map.Entry<Player, ClientSubLevel> body : BODIES.entrySet()) if (body.getValue() == subLevel) return body.getKey();
        return null;
    }

    public static boolean isBody(@Nullable SubLevel subLevel) {
        return bodyOf(subLevel) != null;
    }

    public static void clear() {
        BODIES.clear();
        open = null;
    }

    public static boolean save(DiagramEntity diagram, DiagramConfig config) {
        if (diagram != open) return false;
        PacketDistributor.sendToServer(new HandheldDiagramPayload(hand, HandheldDiagrams.write(config)));
        return true;
    }

    private static @Nullable ClientSubLevel viewed(Player player) {
        ClientSubLevel spot = null;
        ClientSubLevel hat = null;
        for (BuildMirrors.Piece piece : BuildMirrors.pieces(player)) {
            ClientSubLevel mirror = BuildMirrors.get(piece.stack(), piece.bone());
            if (mirror == null) continue;
            if (piece.bone().bodySpot()) {
                if (piece.bone().part() == Bone.Part.BODY) return mirror;
                if (spot == null) spot = mirror;
            } else if (piece.bone() == Bone.HEAD && hat == null) {
                hat = mirror;
            }
        }
        return spot != null ? spot : hat;
    }

    private HandheldDiagramClient() {}
}
