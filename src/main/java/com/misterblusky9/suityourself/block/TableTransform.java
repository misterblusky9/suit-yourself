package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.PieceKind;
import com.misterblusky9.suityourself.build.WearerRig;
import com.misterblusky9.suityourself.item.HardPointItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.List;
import java.util.Locale;

public enum TableTransform {
    UP, SIDE, HELD, SPRITE;

    private static final List<TableTransform> ALL = List.of(values());
    private static final List<TableTransform> HARD_POINT = List.of(UP, SIDE);

    public static List<TableTransform> of(ItemStack stack) {
        return stack.getItem() instanceof HardPointItem ? HARD_POINT : ALL;
    }

    public static TableTransform byIndex(int index) {
        return index >= 0 && index < ALL.size() ? ALL.get(index) : UP;
    }

    public TableTransform shownFor(ItemStack stack) {
        return of(stack).contains(this) ? this : UP;
    }

    public TableTransform next(ItemStack stack) {
        List<TableTransform> modes = of(stack);
        return modes.get((modes.indexOf(shownFor(stack)) + 1) % modes.size());
    }

    public Component label() {
        return Component.translatable("suityourself.blueprinting_table.transform." + name().toLowerCase(Locale.ROOT));
    }

    public Quaterniond orientation(ItemStack stack, double facing) {
        Quaterniond away = new Quaterniond().rotateY(Math.toRadians(-facing));
        Handle handle = Handle.of(stack);
        if (handle == null) return this == UP ? away.mul(Bone.Facing.UP.turn()) : away.rotateY(Math.PI);
        return switch (this) {
            case UP -> away;
            case SIDE -> handle.kind() == PieceKind.TOOL ? away.rotateZ(-Math.PI / 2.0) : away.rotateY(-Math.PI / 2.0);
            case HELD -> handle.aimed() ? away : new Quaterniond(WearerRig.held(
                    WearerRig.State.holding(new Vector3d(), facing + 180.0), handle, Bone.HAND, null, new Vector3d()).orientation());
            case SPRITE -> away.mul(handle.icon());
        };
    }
}
