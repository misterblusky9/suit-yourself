package com.misterblusky9.suityourself.api.client;

import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3dc;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public interface SuitClientExtension {
    List<SuitClientExtension> ALL = new CopyOnWriteArrayList<>();

    static void register(SuitClientExtension extension) {
        ALL.add(extension);
    }

    static void each(Consumer<SuitClientExtension> action) {
        for (SuitClientExtension extension : ALL) action.accept(extension);
    }

    static boolean hidesAny(UUID token, Entity entity) {
        for (SuitClientExtension extension : ALL) if (extension.hides(token, entity)) return true;
        return false;
    }

    abstract class CursorHit extends HitResult {
        protected CursorHit(Vec3 location) {
            super(location);
        }

        public abstract void use(LocalPlayer player);

        @Override
        public Type getType() {
            return Type.ENTITY;
        }
    }

    default @Nullable CursorHit pick(ClientSubLevel part, Vec3 from, Vec3 to) {
        return null;
    }

    default void mirrored(UUID token, CompoundTag mirror) {}

    default void forget(UUID token) {}

    default void clear() {}

    default boolean hides(UUID token, Entity entity) {
        return false;
    }

    default void draw(UUID token, ClientSubLevel part, Vector3dc origin, PoseStack pose, MultiBufferSource buffers, int light) {}

    default void extents(UUID token, ClientSubLevel part, Consumer<AABB> extents) {}

    default void egg(HatStandBlockEntity.NameEgg egg, ClientSubLevel part) {}

    default @Nullable Component maker(ItemStack hat) {
        return null;
    }
}
