package com.misterblusky9.suityourself.build;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;

import java.util.List;

public final class JetBurns {
    private record Cube(Bone.Part part, double x, double y, double z, double w, double h, double d, EquipmentSlot slot) {}

    private static final List<Cube> CUBES = List.of(
            new Cube(Bone.Part.HEAD, -4, -8, -4, 8, 8, 8, EquipmentSlot.HEAD),
            new Cube(Bone.Part.BODY, -4, 0, -2, 8, 12, 4, EquipmentSlot.CHEST),
            new Cube(Bone.Part.RIGHT_ARM, -3, -2, -2, 4, 12, 4, EquipmentSlot.CHEST),
            new Cube(Bone.Part.LEFT_ARM, -1, -2, -2, 4, 12, 4, EquipmentSlot.CHEST),
            new Cube(Bone.Part.RIGHT_LEG, -2, 0, -2, 4, 6, 4, EquipmentSlot.LEGS),
            new Cube(Bone.Part.RIGHT_LEG, -2, 6, -2, 4, 6, 4, EquipmentSlot.FEET),
            new Cube(Bone.Part.LEFT_LEG, -2, 0, -2, 4, 6, 4, EquipmentSlot.LEGS),
            new Cube(Bone.Part.LEFT_LEG, -2, 6, -2, 4, 6, 4, EquipmentSlot.FEET));

    public static boolean burns(Player player, Vec3 centre, Vec3 direction, Vec3 dimensions) {
        Vector3d along = new Vector3d(direction.x, direction.y, direction.z);
        if (along.lengthSquared() < 1.0E-12) return true;
        along.normalize();
        Vector3d across = Math.abs(along.y) < 0.9 ? new Vector3d(along).cross(0, 1, 0) : new Vector3d(along).cross(1, 0, 0);
        across.normalize();
        Vector3d over = new Vector3d(along).cross(across).normalize();
        Vector3d[] axes = {across, over, along};
        double[] half = {dimensions.x / 2.0, dimensions.y / 2.0, dimensions.z / 2.0};
        WearerRig.State state = WearerRig.State.of(player, 1.0F);
        for (Cube cube : CUBES) {
            if (netherite(player.getItemBySlot(cube.slot()))) continue;
            Matrix4d local = WearerRig.bone(state, cube.part(), null).invert();
            if (overlaps(local, cube, centre, axes, half)) return true;
        }
        return false;
    }

    private static boolean netherite(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem armor && armor.getMaterial().value() == ArmorMaterials.NETHERITE.value();
    }

    private static boolean overlaps(Matrix4d local, Cube cube, Vec3 centre, Vector3d[] worldAxes, double[] worldHalf) {
        Vector3d c = local.transformPosition(new Vector3d(centre.x, centre.y, centre.z)).mul(16.0);
        double[] a = {cube.w() / 2.0, cube.h() / 2.0, cube.d() / 2.0};
        double[] t = {c.x - (cube.x() + a[0]), c.y - (cube.y() + a[1]), c.z - (cube.z() + a[2])};
        double[][] r = new double[3][3];
        double[][] abs = new double[3][3];
        double[] b = new double[3];
        for (int j = 0; j < 3; j++) {
            Vector3d axis = local.transformDirection(new Vector3d(worldAxes[j]));
            double stretch = axis.length();
            axis.div(stretch);
            b[j] = worldHalf[j] * stretch * 16.0;
            r[0][j] = axis.x;
            r[1][j] = axis.y;
            r[2][j] = axis.z;
            for (int i = 0; i < 3; i++) abs[i][j] = Math.abs(r[i][j]) + 1.0E-9;
        }
        for (int i = 0; i < 3; i++)
            if (Math.abs(t[i]) > a[i] + b[0] * abs[i][0] + b[1] * abs[i][1] + b[2] * abs[i][2]) return false;
        for (int j = 0; j < 3; j++) {
            double projected = t[0] * r[0][j] + t[1] * r[1][j] + t[2] * r[2][j];
            if (Math.abs(projected) > a[0] * abs[0][j] + a[1] * abs[1][j] + a[2] * abs[2][j] + b[j]) return false;
        }
        for (int i = 0; i < 3; i++) {
            int i1 = (i + 1) % 3;
            int i2 = (i + 2) % 3;
            for (int j = 0; j < 3; j++) {
                int j1 = (j + 1) % 3;
                int j2 = (j + 2) % 3;
                double ra = a[i1] * abs[i2][j] + a[i2] * abs[i1][j];
                double rb = b[j1] * abs[i][j2] + b[j2] * abs[i][j1];
                if (Math.abs(t[i2] * r[i1][j] - t[i1] * r[i2][j]) > ra + rb) return false;
            }
        }
        return true;
    }

    private JetBurns() {}
}
