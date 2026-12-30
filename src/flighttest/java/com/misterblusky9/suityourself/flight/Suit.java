package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.item.ModItems;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import dev.propulsionteam.propulsionsimulated.content.thruster.thruster.ThrusterBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

import java.util.List;

public record Suit(String name, List<Mount> mounts) {
    public static final int RPM = 256;

    public enum Part { FAN, PROPELLER, THRUSTER, FUEL_THRUSTER, SAIL, SYMMETRIC_SAIL, BLOCK }

    public static final int FUEL = 1000;

    public record Mount(Bone spot, Part part, int count) {}

    public static Suit of(String name, Mount... mounts) {
        return new Suit(name, List.of(mounts));
    }

    public static Mount mount(Bone spot, Part part, int count) {
        return new Mount(spot, part, count);
    }

    public boolean powered() {
        for (Mount mount : mounts)
            if (mount.part == Part.FAN || mount.part == Part.PROPELLER || mount.part == Part.THRUSTER) return true;
        return false;
    }

    public ItemStack harness() {
        ItemStack harness = new ItemStack(ModItems.FLIGHT_HARNESS.get());
        for (Mount mount : mounts)
            if (!Pieces.mount(harness, mount.spot, new ItemStack(ModItems.HARD_POINT.get())))
                throw new GameTestAssertException("harness refused a Hard Point at " + mount.spot);
        return harness;
    }

    public void build(ServerLevel level, BuildHostBlockEntity host) {
        for (Mount mount : mounts) {
            BuildHostBlockEntity.Site site = null;
            for (BuildHostBlockEntity.Site candidate : host.sites())
                if (candidate.bone() == mount.spot) site = candidate;
            if (site == null || site.hat() == null) throw new GameTestAssertException(mount.spot + " has no build site");
            ServerSubLevel build = BuildSites.live(site.hat());
            if (build == null) throw new GameTestAssertException(mount.spot + " build is not live");
            Quaterniondc turn = build.logicalPose().orientation();
            Direction up = nearest(turn, new Vector3d(0, 1, 0));
            Direction out = nearest(turn, new Vector3d(0, 0, -1));
            Direction right = nearest(turn, new Vector3d(-1, 0, 0));
            BlockPos base = BuildSites.dummyOrigin(build, mount.spot, site.offset()).relative(out);
            switch (mount.part) {
                case FAN -> rotors(level, base, block("create:encased_fan"), mount.count, up, out, right);
                case PROPELLER -> rotors(level, base, block("aeronautics:andesite_propeller"), mount.count, up, out, right);
                case THRUSTER -> thrusters(level, base, mount.count, up, out, right);
                case FUEL_THRUSTER -> fuelled(level, base, up, out);
                case SAIL -> sheet(level, base, facing(block("create:white_sail"), out), mount.count, up, right);
                case SYMMETRIC_SAIL -> sheet(level, base,
                        block("simulated:white_symmetric_sail").setValue(BlockStateProperties.AXIS, out.getAxis()),
                        mount.count, up, right);
                case BLOCK -> level.setBlock(base, Blocks.STONE.defaultBlockState(), 3);
            }
        }
    }

    private static void rotors(ServerLevel level, BlockPos base, BlockState rotor, int count, Direction up, Direction out,
                               Direction right) {
        BlockState motor = facing(block("create:creative_motor"), up.getOpposite());
        for (int i = 0; i < count; i++) {
            BlockPos at = base.relative(out, i / 16).relative(right, lateral(i % 16));
            level.setBlock(at, facing(rotor, up.getOpposite()), 3);
            level.setBlock(at.relative(up), motor, 3);
            ScrollValueBehaviour speed = BlockEntityBehaviour.get(level, at.relative(up), ScrollValueBehaviour.TYPE);
            if (speed == null) throw new GameTestAssertException("creative motor has no speed setting");
            speed.setValue(RPM);
        }
    }

    private static void thrusters(ServerLevel level, BlockPos base, int count, Direction up, Direction out, Direction right) {
        BlockState thruster = facing(block("createpropulsion:creative_thruster"), up);
        for (int i = 0; i < count; i++) {
            BlockPos at = base.relative(right, lateral(i));
            level.setBlock(at, thruster, 3);
            level.setBlock(at.relative(out), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        }
    }

    static ThrusterBlockEntity fuelled(ServerLevel level, BlockPos base, Direction up, Direction out) {
        level.setBlock(base, facing(block("createpropulsion:thruster"), up), 3);
        if (!(level.getBlockEntity(base) instanceof ThrusterBlockEntity thruster) || thruster.tank == null)
            throw new GameTestAssertException("thruster has no fuel tank");
        refuel(thruster);
        level.setBlock(base.relative(out), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        return thruster;
    }

    static int refuel(ThrusterBlockEntity thruster) {
        Fluid turpentine = BuiltInRegistries.FLUID.get(ResourceLocation.parse("createpropulsion:turpentine"));
        if (turpentine == Fluids.EMPTY) throw new GameTestAssertException("turpentine is not loaded");
        thruster.tank.getPrimaryHandler().setFluid(new FluidStack(turpentine, FUEL));
        return FUEL;
    }

    public static @Nullable ThrusterBlockEntity fuelledThruster(ServerLevel level, ServerSubLevel build, Bone spot,
                                                                 int[] offset) {
        BlockPos origin = BuildSites.dummyOrigin(build, spot, offset);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, -2, -2), origin.offset(2, 2, 2)))
            if (level.getBlockEntity(pos) instanceof ThrusterBlockEntity thruster && thruster.tank != null) return thruster;
        return null;
    }

    private static void sheet(ServerLevel level, BlockPos base, BlockState sail, int count, Direction up, Direction right) {
        int width = (int) Math.ceil(Math.sqrt(count));
        for (int i = 0; i < count; i++)
            level.setBlock(base.relative(right, lateral(i % width)).relative(up, lateral(i / width)), sail, 3);
    }

    private static int lateral(int index) {
        return (index + 1) / 2 * (index % 2 == 0 ? -1 : 1);
    }

    private static Direction nearest(Quaterniondc turn, Vector3d world) {
        Direction best = Direction.UP;
        double bestDot = -2;
        for (Direction direction : Direction.values()) {
            Vector3d mapped = turn.transform(new Vector3d(direction.getStepX(), direction.getStepY(), direction.getStepZ()));
            double dot = mapped.dot(world) / mapped.length();
            if (dot > bestDot) {
                bestDot = dot;
                best = direction;
            }
        }
        if (bestDot < 0.9) throw new GameTestAssertException("Hard Point build is not axis aligned (" + bestDot + ")");
        return best;
    }

    private static BlockState block(String id) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        if (block == Blocks.AIR) throw new GameTestAssertException(id + " is not loaded");
        return block.defaultBlockState();
    }

    private static BlockState facing(BlockState state, Direction direction) {
        return state.hasProperty(BlockStateProperties.FACING) ? state.setValue(BlockStateProperties.FACING, direction) : state;
    }
}
