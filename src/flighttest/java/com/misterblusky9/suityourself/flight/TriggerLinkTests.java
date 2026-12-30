package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.block.BlueprintingTableBlockEntity;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.Triggers;
import com.misterblusky9.suityourself.compat.create.KeybindLinkBlock;
import com.misterblusky9.suityourself.compat.create.KeybindLinkBlockEntity;
import com.misterblusky9.suityourself.compat.create.KeybindLinks;
import com.misterblusky9.suityourself.item.ModItems;
import com.misterblusky9.suityourself.menu.BlueprintingTableMenu;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlockEntity;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class TriggerLinkTests {
    @GameTest(template = "empty", timeoutTicks = 200, batch = "trigger_link")
    public static void triggerPowersLinksInTheWorldAndOnTheGun(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos near = helper.absolutePos(new BlockPos(3, 1, 1));
        BlockPos other = helper.absolutePos(new BlockPos(3, 1, 3));
        level.setBlock(pos, ModBlocks.BLUEPRINTING_TABLE.get().defaultBlockState(), 3);
        BlueprintingTableBlockEntity table = (BlueprintingTableBlockEntity) level.getBlockEntity(pos);
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "shooter"));
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
        player.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        player.getAbilities().mayBuild = true;
        BlueprintingTableMenu menu = new BlueprintingTableMenu(1, player.getInventory(), table);
        BlockPos[] onGun = new BlockPos[1];
        boolean[] ticking = new boolean[1];
        helper.onEachTick(() -> { if (ticking[0]) CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(player)); });
        helper.startSequence().thenExecute(() -> table.place(player, 0, new ItemStack(ModItems.GUN_HANDLE.get()))).thenIdle(3).thenExecute(() -> {
            menu.setCarried(new ItemStack(Items.DIAMOND, 9));
            menu.clicked(37, 0, ClickType.PICKUP, player);
            helper.assertTrue(menu.getCarried().getCount() == 9 && menu.getSlot(37).getItem().is(Items.DIAMOND), "the slot copies the item");
            helper.assertTrue(table.link().get(0).getCount() == 1, "the table stores one");
            menu.setCarried(new ItemStack(Items.EMERALD));
            menu.clicked(39, 0, ClickType.PICKUP, player);
            menu.setCarried(ItemStack.EMPTY);
            helper.assertTrue(menu.linkRows() == 1 && !menu.hasUse() && table.link().get(2).isEmpty(), "a gun only has the left click row");
            BuildHostBlockEntity.Site site = table.sites().stream().filter(s -> s.bone() == Bone.GUN_NECK).findFirst().orElseThrow();
            BlockPos neck = BuildSites.dummyOrigin(BuildSites.live(site.hat()), Bone.GUN_NECK, new int[3]);
            level.setBlock(neck.above(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            onGun[0] = neck.above(2);
            for (BlockPos link : new BlockPos[] {onGun[0], near, other}) receiver(level, link);
        }).thenIdle(3).thenExecute(() -> {
            tune(level, onGun[0], Items.DIAMOND);
            tune(level, near, Items.DIAMOND);
            tune(level, other, Items.EMERALD);
            menu.clicked(0, 0, ClickType.PICKUP, player);
            ItemStack gun = menu.getCarried();
            menu.setCarried(ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, gun);
            ticking[0] = true;
        }).thenIdle(8).thenExecute(() -> {
            var worn = CarriedBuilds.worn(player);
            helper.assertTrue(worn.size() == 1, "one build in hand");
            onGun[0] = BuildSites.dummyOrigin(worn.getFirst(), Bone.GUN_NECK, new int[3]).above(2);
            helper.assertTrue(level.getBlockState(onGun[0]).is(AllBlocks.REDSTONE_LINK.get()), "the link is on the gun");
            helper.assertTrue(!lit(level, near) && !lit(level, onGun[0]), "nothing fires before the pull");
            Triggers.pull(player, true);
        }).thenIdle(6).thenExecute(() -> {
            helper.assertTrue(lit(level, near), "a link in the world hears the trigger");
            helper.assertTrue(lit(level, onGun[0]), "a link on the gun hears the trigger");
            helper.assertFalse(lit(level, other), "another frequency stays quiet");
            Triggers.pull(player, false);
        }).thenIdle(6).thenExecute(() -> {
            helper.assertTrue(!lit(level, near) && !lit(level, onGun[0]), "both stop on release");
            Triggers.pull(player, true);
        }).thenIdle(4).thenExecute(() -> {
            helper.assertTrue(lit(level, near), "it fires again");
            ItemStack gun = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, gun);
        }).thenIdle(8).thenExecute(() -> {
            helper.assertFalse(lit(level, near), "putting the gun away stops the signal");
            Triggers.pull(player, true);
        }).thenIdle(6).thenExecute(() -> {
            helper.assertTrue(lit(level, near), "an offhand gun fires");
            player.getInventory().selected = (player.getInventory().selected + 1) % 9;
        }).thenIdle(4).thenExecute(() -> {
            helper.assertTrue(lit(level, near), "changing the main hand slot leaves an offhand gun firing");
            Triggers.pull(player, false);
        }).thenIdle(6).thenExecute(() -> helper.assertFalse(lit(level, near), "letting go stops the offhand gun")).thenSucceed();
    }

    private static boolean in(String set, ServerPlayer player) {
        try {
            Field field = KeybindLinks.class.getDeclaredField(set);
            field.setAccessible(true);
            Object value = field.get(null);
            return value instanceof Map<?, ?> map ? map.containsKey(player) : ((Set<?>) value).contains(player);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void control(ServerPlayer player, boolean on) {
        try {
            Method method = KeybindLinks.class.getDeclaredMethod("active", ServerPlayer.class, boolean.class);
            method.setAccessible(true);
            method.invoke(null, player, on);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "held_keybind_link")
    public static void keybindLinksOnAGunStaySilent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(pos, ModBlocks.BLUEPRINTING_TABLE.get().defaultBlockState(), 3);
        BlueprintingTableBlockEntity table = (BlueprintingTableBlockEntity) level.getBlockEntity(pos);
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "gunner"));
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
        player.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        boolean[] ticking = new boolean[1];
        helper.onEachTick(() -> { if (ticking[0]) CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(player)); });
        helper.startSequence().thenExecute(() -> table.place(player, 0, new ItemStack(ModItems.GUN_HANDLE.get()))).thenIdle(3).thenExecute(() -> {
            BuildHostBlockEntity.Site site = table.sites().stream().filter(s -> s.bone() == Bone.GUN_NECK).findFirst().orElseThrow();
            BlockPos link = BuildSites.dummyOrigin(BuildSites.live(site.hat()), Bone.GUN_NECK, new int[3]).above();
            level.setBlock(link, KeybindLinks.BLOCK.get().defaultBlockState().setValue(KeybindLinkBlock.FACING, Direction.UP), 3);
            ((KeybindLinkBlockEntity) level.getBlockEntity(link)).bind("NONE", "key.keyboard.g", false);
        }).thenIdle(3).thenExecute(() -> {
            table.labelSlot(0);
            ItemStack gun = table.items().extractItem(0, 1, false);
            table.collected(player, gun);
            player.setItemInHand(InteractionHand.MAIN_HAND, gun);
            ticking[0] = true;
        }).thenIdle(6).thenExecute(() -> {
            helper.assertTrue(CarriedBuilds.worn(player).size() == 1, "the gun is live");
            helper.assertTrue(in("SENT", player), "a link on a held gun listens");
            control(player, true);
            helper.assertTrue(in("ACTIVE", player), "it can be controlled");
        }).thenIdle(3).thenExecute(() -> {
            helper.assertFalse(in("ANNOUNCED", player), "nothing is announced for a held gun");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }).thenIdle(6).thenExecute(() -> {
            helper.assertFalse(in("SENT", player) || in("ACTIVE", player), "putting the gun away turns its links off");
        }).thenSucceed();
    }

    private static void receiver(ServerLevel level, BlockPos pos) {
        level.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(pos, AllBlocks.REDSTONE_LINK.getDefaultState().setValue(RedstoneLinkBlock.FACING, Direction.UP)
                .setValue(RedstoneLinkBlock.RECEIVER, true), 3);
        level.getBlockEntity(pos).loadWithComponents(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
    }

    private static void tune(ServerLevel level, BlockPos pos, net.minecraft.world.item.Item item) {
        LinkBehaviour link = BlockEntityBehaviour.get(level, pos, LinkBehaviour.TYPE);
        if (link == null) throw new net.minecraft.gametest.framework.GameTestAssertException("no link at " + pos + ", found " + level.getBlockState(pos) + " " + level.getBlockEntity(pos) + " on " + level.getBlockState(pos.below()));
        link.setFrequency(true, new ItemStack(item));
    }

    private static boolean lit(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof RedstoneLinkBlockEntity && level.getBlockState(pos).getValue(RedstoneLinkBlock.POWERED);
    }

    private TriggerLinkTests() {}
}
