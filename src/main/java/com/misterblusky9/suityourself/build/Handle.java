package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.item.HandleItem;
import com.misterblusky9.suityourself.item.HardPointItem;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.Locale;

public enum Handle implements StringRepresentable {
    TOOL(Hold.TOOL, new Vector3d(8.0, 4.25, 8.0), 7.0, -4.0, 7.0, 9.0, 4.75, 9.0),
    GUN(Hold.GUN, new Vector3d(8.0, 3.62327, 19.75355), 1.0, new Vector3d(8.0, 3.75, 20.75),
            7.0, -0.039, 17.25355, 9.0, 4.12327, 23.057),
    SHIELD(Hold.SHIELD, new Vector3d(8.0, 8.0, 8.0), 1.0, new Vector3d(8.0, 8.0, 5.25), 7.0, 5.0, 4.75, 9.0, 11.0, 11.0),
    PIE_TIN(Hold.PIE_TIN, new Vector3d(8.0, 0.5, 8.0), 1.0, 0.0, 1.0, 15.0, 1.0, 15.0);

    private record Grip(Vector3dc right, Vector3dc left, Vector3dc turn) {
        private static Grip mirrored(Vector3dc right, double lean) {
            return new Grip(right, new Vector3d(-right.x(), right.y(), right.z()), new Vector3d(lean, 0.0, 0.0));
        }
    }

    private record Hold(PieceKind kind, boolean aimed, double scale, Vector3dc palm, Grip rest, Grip raised,
                        Vector3dc icon) {
        private Hold(PieceKind kind, boolean aimed, double scale, Vector3dc palm, Grip rest, Vector3dc icon) {
            this(kind, aimed, scale, palm, rest, rest, icon);
        }

        private static final Hold TOOL = new Hold(PieceKind.TOOL, false, HardPointItem.SCALE * 0.85,
                new Vector3d(8.0, 0.25, 8.0), Grip.mirrored(new Vector3d(0.0, -1.73742, 1.64391), -10.0), new Vector3d(0.0, -45.0, -45.0));
        private static final Hold GUN = new Hold(PieceKind.GUN, true, HardPointItem.SCALE * 0.8,
                new Vector3d(8.0, 1.921, 21.097), Grip.mirrored(new Vector3d(0.0, -0.045, 1.641), 0.0),
                new Vector3d(39.0, -55.0, 1.0));
        private static final Hold SHIELD = new Hold(PieceKind.SHIELD, false, HardPointItem.SCALE, new Vector3d(8.0, 8.0, 8.0),
                new Grip(new Vector3d(0.0, -2.0, 4.0), new Vector3d(0.0, -2.0, 4.0), new Vector3d(0.0, -90.0, 0.0)),
                new Grip(new Vector3d(-0.46572, -3.45611, 1.1424), new Vector3d(-0.03336, -2.67473, 0.86102), new Vector3d(45.0, -25.0, 0.0)),
                new Vector3d(15.0, 155.0, 5.0));
        private static final Hold PIE_TIN = new Hold(PieceKind.PIE_TIN, false, HardPointItem.SCALE * 0.87,
                new Vector3d(8.0, 8.0, 8.0), new Grip(new Vector3d(0.0, 5.25, 0.0), new Vector3d(0.0, 5.25, 0.0),
                        new Vector3d(75.0, 71.0, 0.0)),
                new Vector3d(30.0, 225.0, 0.0));
    }

    private final Hold hold;
    private final Vector3dc origin;
    private final double neck;
    private final Vector3dc hardPoint;
    private final Vector3dc palm;
    private final double[] extent;

    Handle(Hold hold, Vector3dc hardPoint, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this(hold, hardPoint, 1.0, hardPoint, minX, minY, minZ, maxX, maxY, maxZ);
    }

    Handle(Hold hold, Vector3dc origin, double neck, Vector3dc hardPoint, double minX, double minY, double minZ,
           double maxX, double maxY, double maxZ) {
        this.hold = hold;
        this.origin = origin;
        this.neck = neck;
        this.hardPoint = new Vector3d(hardPoint).sub(origin);
        this.palm = new Vector3d(hold.palm()).sub(origin);
        this.extent = new double[] {minX - origin.x(), minY - origin.y(), minZ - origin.z(),
                maxX - origin.x(), maxY - origin.y(), maxZ - origin.z()};
    }

    public static @Nullable Handle of(ItemStack stack) {
        return stack.getItem() instanceof HandleItem item ? item.handle() : null;
    }

    public static Bone bone(ItemStack stack) {
        Handle handle = of(stack);
        if (handle == null) return Bone.HAND;
        Bone hardPoint = handle.kind().hardPoint();
        return hardPoint != null && Pieces.mounted(stack, hardPoint) ? hardPoint : handle.kind().primary();
    }

    public PieceKind kind() {
        return hold.kind();
    }

    public boolean aimed() {
        return hold.aimed();
    }

    public double scale() {
        return hold.scale();
    }

    public double size(Bone bone) {
        return bone.spot() ? 1.0 : neck;
    }

    public Vector3dc origin() {
        return origin;
    }

    public Vector3dc palm() {
        return palm;
    }

    public boolean shields() {
        return kind() == PieceKind.SHIELD;
    }

    public boolean triggers() {
        return kind() == PieceKind.TOOL || kind() == PieceKind.GUN;
    }

    public Vector3d hand(HumanoidArm arm, boolean raised) {
        Grip grip = raised ? hold.raised() : hold.rest();
        return new Vector3d(arm == HumanoidArm.LEFT ? grip.left() : grip.right());
    }

    public Vector3d mount(Bone bone) {
        return bone.spot() ? new Vector3d(hardPoint) : new Vector3d();
    }

    public Quaterniond turn(HumanoidArm arm, boolean raised) {
        Vector3dc turn = (raised ? hold.raised() : hold.rest()).turn();
        double side = arm == HumanoidArm.LEFT ? -1.0 : 1.0;
        return new Quaterniond().rotateX(Math.toRadians(turn.x())).rotateY(Math.toRadians(turn.y() * side))
                .rotateZ(Math.toRadians(turn.z() * side));
    }

    public Quaterniond icon() {
        Vector3dc icon = hold.icon();
        return new Quaterniond().rotationXYZ(Math.toRadians(icon.x()), Math.toRadians(icon.y()), Math.toRadians(icon.z()));
    }

    public double[] extent() {
        return extent.clone();
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
