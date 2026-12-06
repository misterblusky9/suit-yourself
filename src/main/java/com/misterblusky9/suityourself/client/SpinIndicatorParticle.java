package com.misterblusky9.suityourself.client;

import net.minecraft.util.Mth;
import com.misterblusky9.suityourself.particle.ModParticles;
import com.misterblusky9.suityourself.particle.SpinIndicatorParticleData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

public final class SpinIndicatorParticle extends SimpleAnimatedParticle {
    private final Vec3 origin;
    private final Vec3 offset;
    private final Direction.Axis axis;
    private final float radius2;
    private final float speed;
    private float radius;

    private SpinIndicatorParticle(ClientLevel level, double x, double y, double z, SpinIndicatorParticleData data,
                                  SpriteSet sprites) {
        super(level, x, y, z, sprites, 0.0F);
        xd = 0.0;
        yd = 0.0;
        zd = 0.0;
        origin = new Vec3(x, y, z);
        quadSize *= 0.75F;
        lifetime = data.lifeSpan() + random.nextInt(32);
        setFadeColor(data.color());
        setColor(mix(data.color(), 0xFFFFFF));
        setSpriteFromAge(sprites);
        radius = data.radius1();
        radius2 = data.radius2();
        speed = data.speed();
        axis = data.axis();
        offset = axis.isHorizontal() ? new Vec3(0.0, 1.0, 0.0) : new Vec3(1.0, 0.0, 0.0);
        move(0.0, 0.0, 0.0);
        xo = this.x;
        yo = this.y;
        zo = this.z;
    }

    @Override
    public void tick() {
        super.tick();
        radius += (radius2 - radius) * 0.1F;
    }

    @Override
    public void move(double x, double y, double z) {
        float time = level.getGameTime();
        float angle = (time * speed) % 360.0F - speed / 2.0F * age * ((float) age / lifetime);
        if (speed < 0.0F && axis.isVertical()) angle += 180.0F;
        Vec3 position = rotate(offset.scale(radius), angle, axis).add(origin);
        this.x = position.x;
        this.y = position.y;
        this.z = position.z;
    }

    private static int mix(int first, int second) {
        int r = ((first >> 16 & 0xFF) + (second >> 16 & 0xFF)) / 2;
        int g = ((first >> 8 & 0xFF) + (second >> 8 & 0xFF)) / 2;
        int b = ((first & 0xFF) + (second & 0xFF)) / 2;
        return r << 16 | g << 8 | b;
    }

    private static Vec3 rotate(Vec3 vec, double degrees, Direction.Axis axis) {
        if (degrees == 0.0) return vec;
        float angle = (float) (degrees / 180.0 * Math.PI);
        double sin = Mth.sin(angle);
        double cos = Mth.cos(angle);
        return switch (axis) {
            case X -> new Vec3(vec.x, vec.y * cos - vec.z * sin, vec.z * cos + vec.y * sin);
            case Y -> new Vec3(vec.x * cos + vec.z * sin, vec.y, vec.z * cos - vec.x * sin);
            case Z -> new Vec3(vec.x * cos - vec.y * sin, vec.y * cos + vec.x * sin, vec.z);
        };
    }

    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.SPIN_INDICATOR.get(), Provider::new);
    }

    private record Provider(SpriteSet sprites) implements ParticleProvider<SpinIndicatorParticleData> {
        @Override
        public Particle createParticle(SpinIndicatorParticleData data, ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz) {
            return new SpinIndicatorParticle(level, x, y, z, data, sprites);
        }
    }
}
