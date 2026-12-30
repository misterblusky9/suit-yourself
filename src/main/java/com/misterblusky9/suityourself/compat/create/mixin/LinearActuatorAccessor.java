package com.misterblusky9.suityourself.compat.create.mixin;

import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = LinearActuatorBlockEntity.class, remap = false)
public interface LinearActuatorAccessor {
    @Invoker("assemble")
    void suityourself$assemble() throws AssemblyException;
}
