package com.misterblusky9.suityourself.compat.simulated.live.client;

import com.misterblusky9.suityourself.compat.simulated.live.ShipForces;
import dev.simulated_team.simulated.content.entities.diagram.screen.DiagramScreen;
import dev.simulated_team.simulated.network.packets.contraption_diagram.DiagramDataPacket;
import dev.simulated_team.simulated.network.packets.contraption_diagram.RequestDiagramDataPacket;
import foundry.veil.api.network.VeilPacketManager;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientForces {
    private static final Map<UUID, DiagramDataPacket> LATEST = new HashMap<>();
    private static final Map<UUID, Long> REQUESTED = new HashMap<>();

    private ClientForces() {
    }

    public static void receive(ShipForces forces) {
        LATEST.put(forces.subLevel(), forces.data());
        if (Minecraft.getInstance().screen instanceof DiagramScreen screen && screen.subLevel.getUniqueId().equals(forces.subLevel())) forces.data().handle(null);
    }

    @Nullable
    public static DiagramDataPacket of(UUID subLevel) {
        long now = Util.getMillis();
        if (now - REQUESTED.getOrDefault(subLevel, 0L) >= DiagramScreen.UPDATE_REQUEST_INTERVAL * 50L) {
            REQUESTED.put(subLevel, now);
            VeilPacketManager.server().sendPacket(new RequestDiagramDataPacket(subLevel));
        }
        return LATEST.get(subLevel);
    }

    static void clear() {
        LATEST.clear();
        REQUESTED.clear();
    }
}
