package com.misterblusky9.suityourself.compat.ragdolls;

import dev.leo.sableplayerragdoll.block.entity.RagdollPartBlockEntity;
import dev.leo.sableplayerragdoll.neoforge.client.RagdollPartBlockEntityRenderer;
import net.neoforged.fml.ModList;

public final class RagdollHats {
    private static final boolean INSTALLED = ModList.get().isLoaded("sable_player_ragdoll");

    public static boolean drawingOtherPart() {
        return INSTALLED && Api.drawingOtherPart();
    }

    private static final class Api {
        static boolean drawingOtherPart() {
            RagdollPartBlockEntity.BodyPart part = RagdollPartBlockEntityRenderer.activeBodyPart();
            return part != null && part != RagdollPartBlockEntity.BodyPart.HEAD;
        }
    }

    private RagdollHats() {}
}
