package com.misterblusky9.suityourself.compat.simulated.mixin;

import com.misterblusky9.suityourself.compat.simulated.HandheldDiagramClient;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagrams;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.simulated_team.simulated.content.entities.diagram.DiagramConfig;
import dev.simulated_team.simulated.content.entities.diagram.DiagramEntity;
import dev.simulated_team.simulated.content.entities.diagram.screen.DiagramScreen;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DiagramScreen.class, remap = false)
public abstract class DiagramHandheldSettingsMixin {
    @Shadow @Final private DiagramEntity diagram;
    @Shadow @Final public ClientSubLevel subLevel;
    @Shadow protected DiagramConfig config;
    @Shadow private boolean configDirty;
    @Shadow private int ticksWithoutUpdate;

    @Inject(method = {"tick", "onClose"}, at = @At("HEAD"), remap = false)
    private void suityourself$saveHandheld(CallbackInfo ci) {
        if (configDirty && HandheldDiagramClient.save(diagram, config)) configDirty = false;
    }

    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private void suityourself$bodyData(CallbackInfo ci) {
        Player player = HandheldDiagramClient.bodyOf(subLevel);
        if (player == null) return;
        ticksWithoutUpdate = 0;
        ((DiagramScreen) (Object) this).updateData(HardPointDiagrams.body(player));
    }

}
