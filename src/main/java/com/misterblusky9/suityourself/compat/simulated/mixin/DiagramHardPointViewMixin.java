package com.misterblusky9.suityourself.compat.simulated.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagramView;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.simulated_team.simulated.content.entities.diagram.screen.DiagramScreen;
import dev.simulated_team.simulated.network.packets.contraption_diagram.DiagramDataPacket;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = DiagramScreen.class, remap = false)
public abstract class DiagramHardPointViewMixin {
    @Shadow @Final public ClientSubLevel subLevel;
    @Shadow private DiagramDataPacket serverData;

    @ModifyArg(
            method = "renderWindow",
            at = @At(value = "INVOKE",
                    target = "Ldev/simulated_team/simulated/content/entities/diagram/screen/DiagramScreen;renderContents(Ldev/ryanhcode/sable/sublevel/SubLevel;F)V"),
            index = 1,
            remap = false
    )
    private float suityourself$rigPartialTick(float partialTicks) {
        return HardPointDiagramView.viewsRig(subLevel) ? HardPointDiagramView.partialTick() : partialTicks;
    }

    @WrapOperation(
            method = "renderContents",
            at = @At(value = "INVOKE",
                    target = "Ldev/ryanhcode/sable/sublevel/ClientSubLevel;renderPose(F)Ldev/ryanhcode/sable/companion/math/Pose3dc;"),
            remap = false
    )
    private Pose3dc suityourself$torsoCamera(ClientSubLevel view, float partialTicks, Operation<Pose3dc> original) {
        Pose3dc torso = HardPointDiagramView.frame(view, partialTicks);
        return torso != null ? torso : original.call(view, partialTicks);
    }

    @WrapOperation(
            method = "draw",
            at = @At(value = "INVOKE",
                    target = "Ldev/ryanhcode/sable/sublevel/ClientSubLevel;renderPose(F)Ldev/ryanhcode/sable/companion/math/Pose3dc;"),
            remap = false
    )
    private static Pose3dc suityourself$torsoView(ClientSubLevel view, float partialTicks, Operation<Pose3dc> original) {
        Pose3dc torso = HardPointDiagramView.frame(view, partialTicks);
        return torso != null ? torso : original.call(view, partialTicks);
    }

    @WrapOperation(
            method = "renderContents",
            at = @At(value = "INVOKE",
                    target = "Ldev/ryanhcode/sable/sublevel/plot/LevelPlot;getBoundingBox()Ldev/ryanhcode/sable/companion/math/BoundingBox3ic;"),
            remap = false
    )
    private BoundingBox3ic suityourself$rigBounds(LevelPlot plot, Operation<BoundingBox3ic> original,
                                                @Local(argsOnly = true) SubLevel viewed,
                                                @Local(argsOnly = true) float partialTicks) {
        BoundingBox3ic rig = HardPointDiagramView.bounds(viewed, partialTicks);
        return rig != null ? rig : original.call(plot);
    }

    @ModifyArg(
            method = "renderCenterOfMass",
            at = @At(value = "INVOKE",
                    target = "Ldev/simulated_team/simulated/content/entities/diagram/screen/DiagramScreen;getScreenCoords(Lorg/joml/Vector3d;Lorg/joml/Quaternionfc;Lorg/joml/Vector3dc;Lorg/joml/Matrix4fc;II)Lorg/joml/Vector2d;"),
            index = 0,
            remap = false
    )
    private Vector3d suityourself$rigCentre(Vector3d point) {
        Vector3d centre = HardPointDiagramView.centre(subLevel, serverData);
        return centre != null ? centre : point;
    }
}
