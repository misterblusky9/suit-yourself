package com.misterblusky9.suityourself.compat.create.mixin;

import com.misterblusky9.suityourself.compat.create.HatSchematicsClient;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.client.SchematicHandler;
import com.simibubi.create.content.schematics.client.tools.ToolType;
import com.simibubi.create.content.schematics.SchematicInstances;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SchematicHandler.class, remap = false)
public abstract class SchematicHandlerHatMixin {
    @Shadow private boolean active;
    @Shadow private ItemStack activeSchematicItem;
    @Shadow private ToolType currentTool;

    @Inject(method = "printInstantly", at = @At("HEAD"), cancellable = true)
    private void suityourself$printOnHat(CallbackInfo ci) {
        if (!HatSchematicsClient.printOnHat()) return;
        this.activeSchematicItem.set(AllDataComponents.SCHEMATIC_DEPLOYED, false);
        SchematicInstances.clearHash(this.activeSchematicItem);
        this.active = false;
        ((SchematicHandler) (Object) this).markDirty();
        ci.cancel();
    }

    @Inject(method = "onMouseInput", at = @At("HEAD"), cancellable = true)
    private void suityourself$deployOnHat(int button, boolean pressed, CallbackInfoReturnable<Boolean> cir) {
        if (this.active && pressed && button == 1 && this.currentTool == ToolType.DEPLOY && HatSchematicsClient.deployOnHat())
            cir.setReturnValue(true);
    }
}
