package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.item.ModCreativeTabs;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Predicate;

public final class SelfSensors {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SuitYourself.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SuitYourself.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SuitYourself.MOD_ID);
    private static final DeferredRegister<DisplaySource> SOURCES =
            DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, SuitYourself.MOD_ID);

    public static final DeferredBlock<SelfSensorBlock> BLOCK = BLOCKS.register("self_sensor",
            () -> new SelfSensorBlock(BlockBehaviour.Properties
                    .ofFullCopy(Blocks.GOLD_BLOCK).mapColor(MapColor.TERRACOTTA_BROWN).noOcclusion()));

    public static final DeferredItem<BlockItem> ITEM = ITEMS.register("self_sensor",
            () -> new BlockItem(BLOCK.get(), new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SelfSensorBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register("self_sensor", () -> BlockEntityType.Builder.<SelfSensorBlockEntity>of(
                    (pos, state) -> new SelfSensorBlockEntity(SelfSensors.BLOCK_ENTITY.get(), pos, state),
                    BLOCK.get()).build(null));

    private static final List<DeferredHolder<DisplaySource, PlayerState>> STATES = List.of(
            state("jumping", PlayerState::jumping),
            state("swimming", ServerPlayer::isSwimming),
            state("in_flight", PlayerState::inFlight),
            state("sprinting", ServerPlayer::isSprinting),
            state("sneaking", ServerPlayer::isShiftKeyDown),
            state("gliding", ServerPlayer::isFallFlying),
            state("on_ground", ServerPlayer::onGround),
            state("grounded", com.misterblusky9.suityourself.build.SuitFlightState::grounded),
            state("airborne", com.misterblusky9.suityourself.build.SuitFlightState::airborne),
            state("upright", com.misterblusky9.suityourself.build.SuitFlightState::upright),
            state("walking", PlayerState::walking),
            state("falling", PlayerState::falling),
            state("in_water", ServerPlayer::isInWater),
            state("crawling", ServerPlayer::isVisuallyCrawling),
            SOURCES.register("health", () -> new PlayerState(PlayerState::health)),
            state("worn", player -> true));

    private static final List<String> RETIRED = List.of("player_interface", "suit_controller_redstone",
            "suit_controller_walking", "suit_controller_sprinting", "suit_controller_swimming", "suit_controller_flight",
            "suit_controller_sneaking", "suit_controller_crawling", "suit_controller_jumping", "suit_controller_falling",
            "suit_controller_health");

    public static void register(IEventBus modBus) {
        for (String retired : RETIRED) {
            BLOCKS.addAlias(SuitYourself.id(retired), SuitYourself.id("self_sensor"));
            ITEMS.addAlias(SuitYourself.id(retired), SuitYourself.id("self_sensor"));
        }
        BLOCK_ENTITIES.addAlias(SuitYourself.id("player_interface"), SuitYourself.id("self_sensor"));
        BLOCK_ENTITIES.addAlias(SuitYourself.id("suit_controller_module"), SuitYourself.id("self_sensor"));
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        SOURCES.register(modBus);
        modBus.addListener(SelfSensors::addToTab);
        NeoForge.EVENT_BUS.addListener(PlayerState::onJump);
        NeoForge.EVENT_BUS.addListener(PlayerState::onPlayerTick);
    }

    public static List<DisplaySource> sources() {
        return STATES.stream().<DisplaySource>map(DeferredHolder::get).toList();
    }

    private static DeferredHolder<DisplaySource, PlayerState> state(String name, Predicate<ServerPlayer> test) {
        return SOURCES.register(name, () -> new PlayerState(player -> test.test(player) ? 15 : 0));
    }

    private static void addToTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModCreativeTabs.MAIN.getKey()) event.accept(ITEM.get());
    }

    private SelfSensors() {}
}
