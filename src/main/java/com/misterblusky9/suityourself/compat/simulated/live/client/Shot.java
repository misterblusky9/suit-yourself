package com.misterblusky9.suityourself.compat.simulated.live.client;

import com.misterblusky9.suityourself.compat.simulated.HandheldDiagramClient;
import com.misterblusky9.suityourself.compat.simulated.HandheldDiagrams;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.simulated_team.simulated.content.entities.diagram.DiagramConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

record Shot(ClientSubLevel subLevel, DiagramConfig view, Player player) {
    static @Nullable Shot of(InteractionHand hand) {
        Player player = Minecraft.getInstance().player;
        ClientSubLevel suit = player == null ? null : HandheldDiagramClient.suit(player);
        return suit == null ? null : new Shot(suit, HandheldDiagrams.read(
                player.getItemInHand(hand).get(HandheldDiagrams.SETTINGS.get()), player.level()), player);
    }
}
