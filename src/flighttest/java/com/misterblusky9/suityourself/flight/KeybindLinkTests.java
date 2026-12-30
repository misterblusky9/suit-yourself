package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.compat.create.KeybindLinkBlock;
import com.misterblusky9.suityourself.compat.create.KeybindLinkBlockEntity;
import com.misterblusky9.suityourself.compat.create.KeybindLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.List;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class KeybindLinkTests {
    private static final Bone SPOT = Bone.CHEST_BACK_CENTRE_2;
    private static final Direction OUT = Direction.SOUTH;
    private static final Suit HARNESS = Suit.of("keybind_link", Suit.mount(SPOT, Suit.Part.BLOCK, 1));
    private static final String G = "NONE|key.keyboard.g";
    private static final String H = "NONE|key.keyboard.h";

    @GameTest(template = "empty", timeoutTicks = 200, batch = "keybind_link")
    public static void keybindLinkFollowsItsWearersKey(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BuildHostBlockEntity host = FlightRig.mannequin(helper, HARNESS);
        BlockPos[] at = new BlockPos[3];
        ServerPlayer[] wearer = new ServerPlayer[1];
        int[] tapped = new int[1];
        boolean[] world = new boolean[1];
        helper.onEachTick(() -> {
            if (wearer[0] != null) NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(wearer[0]));
            if (at[0] != null && powered(level, at[0])) tapped[0]++;
            if (at[2] != null && powered(level, at[2])) world[0] = true;
        });
        helper.startSequence().thenExecuteAfter(3, () -> {
            BuildHostBlockEntity.Site site = host.sites().stream().filter(s -> s.bone() == SPOT).findFirst().orElseThrow();
            at[0] = BuildSites.dummyOrigin(BuildSites.live(site.hat()), SPOT, site.offset()).relative(OUT);
            at[1] = at[0].relative(Direction.EAST);
            at[2] = helper.absolutePos(new BlockPos(1, 1, 1));
            level.setBlock(at[0], KeybindLinks.BLOCK.get().defaultBlockState().setValue(KeybindLinkBlock.FACING, OUT), 3);
            level.setBlock(at[1], Blocks.REDSTONE_LAMP.defaultBlockState(), 3);
            level.setBlock(at[2], KeybindLinks.BLOCK.get().defaultBlockState().setValue(KeybindLinkBlock.FACING, Direction.UP), 3);
            link(level, at[0]).bind("NONE", "key.keyboard.g", false);
            link(level, at[2]).bind("NONE", "key.keyboard.g", false);
        }).thenExecuteAfter(3, () -> {
            helper.assertTrue(!powered(level, at[0]), "the link fired on a mannequin");
            wearer[0] = FlightRig.wearer(helper, host.items().extractItem(1, 1, false), "keybind_link");
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(CarriedBuilds.wearer(level, at[0]) == wearer[0], "the link's build is not worn by the wearer");
            receive(wearer[0], List.of(G));
        }).thenExecuteAfter(3, () -> {
            helper.assertTrue(!powered(level, at[0]), "the link fired before its wearer took control");
            activate(wearer[0], true);
            receive(wearer[0], List.of(G));
        }).thenExecuteAfter(3, () -> {
            helper.assertTrue(powered(level, at[0]), "the worn link ignored its key");
            helper.assertTrue(announced(wearer[0]), "a worn build still announces control");
            helper.assertTrue(level.getBlockState(at[1]).getValue(RedstoneLampBlock.LIT), "the worn link lit nothing");
            receive(wearer[0], List.of());
        }).thenExecuteAfter(3, () -> {
            helper.assertTrue(!powered(level, at[0]), "the link stayed on after release");
            receive(wearer[0], List.of(H));
        }).thenExecuteAfter(3, () -> {
            helper.assertTrue(!powered(level, at[0]), "an unbound key powered the link");
            tapped[0] = 0;
            receive(wearer[0], List.of(G));
            receive(wearer[0], List.of());
        }).thenExecuteAfter(8, () -> {
            helper.assertTrue(tapped[0] >= 4, "a quick tap only powered the link for " + tapped[0] + " ticks");
            helper.assertTrue(!powered(level, at[0]), "the tap stuck on");
            receive(wearer[0], List.of(G));
        }).thenExecuteAfter(40, () -> {
            helper.assertTrue(!powered(level, at[0]), "a held key outlived its keepalive");
            helper.assertTrue(!world[0], "a link in the world read a player");
            receive(wearer[0], List.of(G));
        }).thenExecuteAfter(2, () -> {
            helper.assertTrue(powered(level, at[0]), "a fresh hold was ignored");
            activate(wearer[0], false);
        }).thenExecuteAfter(2, () -> {
            helper.assertTrue(!powered(level, at[0]), "the link kept output after control stopped");
            helper.assertFalse(announced(wearer[0]), "a worn build announces that control stopped");
            receive(wearer[0], List.of(G));
        }).thenExecuteAfter(2, () -> {
            helper.assertTrue(!powered(level, at[0]), "a stopped link still read keys");
        }).thenSucceed();
    }

    private static KeybindLinkBlockEntity link(ServerLevel level, BlockPos pos) {
        return (KeybindLinkBlockEntity) level.getBlockEntity(pos);
    }

    private static boolean powered(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!state.is(KeybindLinks.BLOCK.get()))
            throw new net.minecraft.gametest.framework.GameTestAssertException("expected a Keybind Link at " + pos + " but found " + state
                    + " behind it " + level.getBlockState(pos.relative(Direction.NORTH)) + " / " + level.getBlockState(pos.below()));
        return state.getValue(KeybindLinkBlock.POWERED);
    }

    private static boolean announced(ServerPlayer player) {
        try {
            var field = KeybindLinks.class.getDeclaredField("ANNOUNCED");
            field.setAccessible(true);
            return ((java.util.Set<?>) field.get(null)).contains(player);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void activate(ServerPlayer player, boolean on) {
        try {
            Method method = KeybindLinks.class.getDeclaredMethod("active", ServerPlayer.class, boolean.class);
            method.setAccessible(true);
            method.invoke(null, player, on);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void receive(ServerPlayer player, List<String> held) {
        try {
            Method method = KeybindLinks.class.getDeclaredMethod("held", ServerPlayer.class, List.class);
            method.setAccessible(true);
            method.invoke(null, player, held);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
