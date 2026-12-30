package com.misterblusky9.suityourself.build;

import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.Locale;

public enum Bone implements StringRepresentable {
    HEAD(Part.HEAD, 0.0, -4.0, 0.0, Facing.FRONT, 6, 6, 6),
    HELMET_FRONT_CENTRE_TOP(Part.HEAD, 0.0, -8.0, -4.75, Facing.FRONT),
    HELMET_FRONT_RIGHT_TOP(Part.HEAD, -4.0, -8.0, -4.75, Facing.FRONT),
    HELMET_FRONT_LEFT_TOP(Part.HEAD, 4.0, -8.0, -4.75, Facing.FRONT),
    HELMET_FRONT_CENTRE(Part.HEAD, 0.0, -5.0, -4.75, Facing.FRONT),
    HELMET_FRONT_RIGHT(Part.HEAD, -2.5, -3.5, -4.75, Facing.FRONT),
    HELMET_FRONT_LEFT(Part.HEAD, 2.5, -3.5, -4.75, Facing.FRONT),
    HELMET_FRONT_CENTRE_LOW(Part.HEAD, 0.0, -1.0, -4.75, Facing.FRONT),
    HELMET_BACK_CENTRE_TOP(Part.HEAD, 0.0, -8.0, 4.75, Facing.BACK),
    HELMET_BACK_CENTRE(Part.HEAD, 0.0, -4.0, 4.75, Facing.BACK),
    HELMET_BACK_RIGHT_UPPER(Part.HEAD, -3.5, -6.0, 4.75, Facing.BACK),
    HELMET_BACK_LEFT_UPPER(Part.HEAD, 3.5, -6.0, 4.75, Facing.BACK),
    HELMET_BACK_RIGHT_OUTER(Part.HEAD, -4.0, -5.0, 4.75, Facing.BACK),
    HELMET_BACK_LEFT_OUTER(Part.HEAD, 4.0, -5.0, 4.75, Facing.BACK),
    HELMET_BACK_RIGHT_LOW(Part.HEAD, -2.5, -1.5, 4.75, Facing.BACK),
    HELMET_BACK_LEFT_LOW(Part.HEAD, 2.5, -1.5, 4.75, Facing.BACK),
    HELMET_TOP_CENTRE(Part.HEAD, 0.0, -8.75, 0.0, Facing.UP),
    HELMET_TOP_FRONT(Part.HEAD, 0.0, -8.75, -4.0, Facing.UP),
    HELMET_TOP_RIGHT(Part.HEAD, -2.5, -8.75, -2.5, Facing.UP),
    HELMET_TOP_LEFT(Part.HEAD, 2.5, -8.75, -2.5, Facing.UP),
    HELMET_RIGHT_SIDE(Part.HEAD, -4.75, -4.0, 0.0, Facing.RIGHT),
    HELMET_LEFT_SIDE(Part.HEAD, 4.75, -4.0, 0.0, Facing.LEFT),
    CHEST_FRONT_CENTRE_UPPER(Part.BODY, 0.0, 3.0, -2.75, Facing.FRONT),
    CHEST_FRONT_CENTRE_LOWER(Part.BODY, 0.0, 6.0, -2.75, Facing.FRONT),
    CHEST_FRONT_RIGHT_UPPER(Part.BODY, -3.5, 1.0, -2.75, Facing.FRONT),
    CHEST_FRONT_RIGHT_MIDDLE(Part.BODY, -3.5, 4.25, -2.75, Facing.FRONT),
    CHEST_FRONT_RIGHT_LOWER(Part.BODY, -3.5, 7.5, -2.75, Facing.FRONT),
    CHEST_FRONT_LEFT_UPPER(Part.BODY, 3.5, 1.0, -2.75, Facing.FRONT),
    CHEST_FRONT_LEFT_MIDDLE(Part.BODY, 3.5, 4.25, -2.75, Facing.FRONT),
    CHEST_FRONT_LEFT_LOWER(Part.BODY, 3.5, 7.5, -2.75, Facing.FRONT),
    CHEST_BACK_CENTRE_1(Part.BODY, 0.0, 2.0, 2.75, Facing.BACK),
    CHEST_BACK_CENTRE_2(Part.BODY, 0.0, 4.0, 2.75, Facing.BACK),
    CHEST_BACK_CENTRE_3(Part.BODY, 0.0, 6.0, 2.75, Facing.BACK),
    CHEST_BACK_CENTRE_4(Part.BODY, 0.0, 8.0, 2.75, Facing.BACK),
    CHEST_BACK_RIGHT_UPPER(Part.BODY, -3.5, 1.0, 2.75, Facing.BACK),
    CHEST_BACK_RIGHT_LOWER(Part.BODY, -3.5, 7.5, 2.75, Facing.BACK),
    CHEST_BACK_LEFT_UPPER(Part.BODY, 3.5, 1.0, 2.75, Facing.BACK),
    CHEST_BACK_LEFT_LOWER(Part.BODY, 3.5, 7.5, 2.75, Facing.BACK),
    RIGHT_SHOULDER(Part.RIGHT_ARM, -1.0, -2.75, 0.0, Facing.UP),
    RIGHT_SHOULDER_FRONT(Part.RIGHT_ARM, -1.0, 1.0, -2.75, Facing.FRONT),
    RIGHT_SHOULDER_BACK(Part.RIGHT_ARM, -1.0, 1.0, 2.75, Facing.BACK),
    RIGHT_SHOULDER_OUTER(Part.RIGHT_ARM, -3.75, 1.0, 0.0, Facing.RIGHT),
    RIGHT_HAND_END(Part.RIGHT_ARM, -1.0, 9.75, 0.0, Facing.DOWN),
    LEFT_SHOULDER(Part.LEFT_ARM, 1.0, -2.75, 0.0, Facing.UP),
    LEFT_SHOULDER_FRONT(Part.LEFT_ARM, 1.0, 1.0, -2.75, Facing.FRONT),
    LEFT_SHOULDER_BACK(Part.LEFT_ARM, 1.0, 1.0, 2.75, Facing.BACK),
    LEFT_SHOULDER_OUTER(Part.LEFT_ARM, 3.75, 1.0, 0.0, Facing.LEFT),
    LEFT_HAND_END(Part.LEFT_ARM, 1.0, 9.75, 0.0, Facing.DOWN),
    RIGHT_THIGH_FRONT(Part.RIGHT_LEG, 0.0, 3.0, -2.15, Facing.FRONT),
    RIGHT_THIGH_BACK(Part.RIGHT_LEG, 0.0, 3.0, 2.15, Facing.BACK),
    RIGHT_THIGH_OUTER(Part.RIGHT_LEG, -2.15, 3.0, 0.0, Facing.RIGHT),
    RIGHT_LEG_FRONT(Part.RIGHT_LEG, 0.0, 6.0, -2.15, Facing.FRONT),
    RIGHT_LEG_OUTER(Part.RIGHT_LEG, -2.15, 6.0, 0.0, Facing.RIGHT),
    LEFT_THIGH_FRONT(Part.LEFT_LEG, 0.0, 3.0, -2.15, Facing.FRONT),
    LEFT_THIGH_BACK(Part.LEFT_LEG, 0.0, 3.0, 2.15, Facing.BACK),
    LEFT_THIGH_OUTER(Part.LEFT_LEG, 2.15, 3.0, 0.0, Facing.LEFT),
    LEFT_LEG_FRONT(Part.LEFT_LEG, 0.0, 6.0, -2.15, Facing.FRONT),
    LEFT_LEG_OUTER(Part.LEFT_LEG, 2.15, 6.0, 0.0, Facing.LEFT),
    WAIST_BACK(Part.BODY, 0.0, 10.0, 2.75, Facing.BACK),
    RIGHT_SOLE(Part.RIGHT_LEG, 0.0, 12.65, 0.0, Facing.DOWN),
    LEFT_SOLE(Part.LEFT_LEG, 0.0, 12.65, 0.0, Facing.DOWN),
    HAND(Part.HAND, 0.0, -1.0, 0.0, Facing.FRONT),
    TOOL_HARD_POINT(Part.HAND, 0.0, -1.0, 0.0, Facing.UP),
    GUN_NECK(Part.HAND, 0.0, -1.0, 0.0, Facing.FRONT, 2, 1, 5),
    GUN_HARD_POINT(Part.HAND, 0.0, -1.0, 0.0, Facing.UP),
    SHIELD_GRIP(Part.HAND, 0.0, -1.0, 0.0, Facing.FRONT, 2, 6, 6),
    SHIELD_HARD_POINT(Part.HAND, 0.0, -1.0, 0.0, Facing.FRONT),
    PIE_TIN(Part.HAND, 0.0, -1.0, 0.0, Facing.FRONT, 12, 1, 12),
    HARD_POINT(Part.BODY, 0.0, 0.0, 0.0, Facing.FRONT);

    public enum Part { HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG, HAND }

    public enum Facing {
        FRONT(0.0, 0.0), BACK(0.0, Math.PI), RIGHT(0.0, -Math.PI / 2.0), LEFT(0.0, Math.PI / 2.0),
        UP(Math.PI / 2.0, 0.0), DOWN(-Math.PI / 2.0, 0.0);

        private final double pitch;
        private final double yaw;

        Facing(double pitch, double yaw) {
            this.pitch = pitch;
            this.yaw = yaw;
        }

        public Quaterniond turn() {
            return new Quaterniond().rotateY(yaw).rotateX(pitch);
        }
    }

    private final Part part;
    private final double centreX;
    private final double centreY;
    private final double centreZ;
    private final Facing facing;
    private final int width;
    private final int height;
    private final int depth;

    Bone(Part part, double centreX, double centreY, double centreZ, Facing facing) {
        this(part, centreX, centreY, centreZ, facing, 1, 1, 1);
    }

    Bone(Part part, double centreX, double centreY, double centreZ, Facing facing, int width, int height, int depth) {
        this.part = part;
        this.centreX = centreX;
        this.centreY = centreY;
        this.centreZ = centreZ;
        this.facing = facing;
        this.width = width;
        this.height = height;
        this.depth = depth;
    }

    public Part part() {
        return part;
    }

    public PieceKind kind() {
        for (PieceKind kind : PieceKind.values()) if (kind.bones().contains(this)) return kind;
        throw new IllegalStateException("Bone " + this + " has no piece kind");
    }

    public boolean primary() {
        return this == HEAD || this == HAND || this == GUN_NECK || this == SHIELD_GRIP || this == PIE_TIN
                || this == HARD_POINT;
    }

    public boolean spot() {
        return !primary();
    }

    public boolean hardPoint() {
        return spot() || this == HARD_POINT;
    }

    public boolean bodySpot() {
        return spot() && part != Part.HAND;
    }

    public Vector3d centrePixels() {
        return new Vector3d(centreX, centreY, centreZ);
    }

    public Facing facing() {
        return facing;
    }

    public int[] dummy() {
        return new int[] {width, height, depth};
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static @Nullable Bone byName(String name) {
        for (Bone bone : values()) if (bone.getSerializedName().equals(name)) return bone;
        return null;
    }
}
