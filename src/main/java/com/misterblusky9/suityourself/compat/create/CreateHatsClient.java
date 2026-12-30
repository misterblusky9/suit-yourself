package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.api.client.SuitClientExtension;
import com.misterblusky9.suityourself.item.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.equipment.armor.CardboardArmorStealthOverlay;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Vector3dc;

import java.util.UUID;
import java.util.function.Consumer;

public final class CreateHatsClient implements SuitClientExtension {
    public static void register(IEventBus modBus) {
        SuitClientExtension.register(new CreateHatsClient());
        modBus.addListener((RegisterClientExtensionsEvent event) ->
                event.registerItem(new CardboardArmorStealthOverlay(), ModItems.SKULL_CAP.get()));
    }

    @Override
    public void mirrored(UUID token, CompoundTag mirror) {
        HatNativeContraptionRender.accept(token, mirror.getCompound("native_contraptions"));
    }

    @Override
    public void forget(UUID token) {
        HatNativeContraptionRender.forget(token);
    }

    @Override
    public void clear() {
        HatNativeContraptionRender.clear();
    }

    @Override
    public boolean hides(UUID token, Entity entity) {
        return HatNativeContraptionRender.drawnByPreview(token, entity);
    }

    @Override
    public void draw(UUID token, ClientSubLevel part, Vector3dc origin, PoseStack pose, MultiBufferSource buffers, int light) {
        HatNativeContraptionRender.draw(token, part, origin, pose, buffers, light);
    }

    @Override
    public void extents(UUID token, ClientSubLevel part, Consumer<AABB> extents) {
        HatNativeContraptionRender.extents(token, part, extents);
    }

    @Override
    public CursorHit pick(ClientSubLevel part, Vec3 from, Vec3 to) {
        return HatNativeContraptionRender.pick(part, from, to);
    }

    private CreateHatsClient() {}
}
