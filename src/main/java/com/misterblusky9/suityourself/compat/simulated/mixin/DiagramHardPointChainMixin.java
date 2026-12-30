package com.misterblusky9.suityourself.compat.simulated.mixin;

import com.misterblusky9.suityourself.client.BuildMirrors;
import com.misterblusky9.suityourself.compat.simulated.HandheldDiagramClient;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagramView;
import com.misterblusky9.suityourself.compat.simulated.WornChain;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.simulated_team.simulated.util.SimpleSubLevelGroupRenderer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.List;

@Mixin(value = SimpleSubLevelGroupRenderer.class, remap = false)
public abstract class DiagramHardPointChainMixin {
    @Inject(method = "getRenderedChain", at = @At("HEAD"), cancellable = true, remap = false)
    private static void suityourself$rigChain(ClientSubLevel subLevel, CallbackInfoReturnable<Collection<ClientSubLevel>> cir) {
        if (HardPointDiagramView.mirrored != null) {
            cir.setReturnValue(HardPointDiagramView.mirrored);
            return;
        }
        Player body = HandheldDiagramClient.bodyOf(subLevel);
        if (body != null) {
            cir.setReturnValue(new WornChain(body, List.of()));
            return;
        }
        BuildMirrors.Rig rig = BuildMirrors.hardPointRig(subLevel);
        if (rig != null && !rig.parts().isEmpty()) cir.setReturnValue(rig.parts());
    }
}
