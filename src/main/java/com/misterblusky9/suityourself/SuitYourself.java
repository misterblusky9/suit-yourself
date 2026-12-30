package com.misterblusky9.suityourself;

import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.suityourself.advancement.HatAdvancements;
import com.misterblusky9.suityourself.block.DummyHead;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.block.HatStandInteractions;
import com.misterblusky9.suityourself.block.ModBlockEntities;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import com.misterblusky9.suityourself.build.Triggers;
import com.misterblusky9.suityourself.build.BuildEmissions;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.HatLocks;
import com.misterblusky9.suityourself.compat.Compat;
import com.misterblusky9.suityourself.item.FlightHarnessItem;
import com.misterblusky9.suityourself.item.PhysicsHarnessItem;
import com.misterblusky9.suityourself.item.HandleRecipe;
import com.misterblusky9.suityourself.item.HatStandRecipe;
import com.misterblusky9.suityourself.item.ModCreativeTabs;
import com.misterblusky9.suityourself.item.ModDataComponents;
import com.misterblusky9.suityourself.item.ModItems;
import com.misterblusky9.suityourself.item.SuitYourselfCommands;
import com.misterblusky9.suityourself.menu.ModMenus;
import com.misterblusky9.suityourself.network.ModNetwork;
import com.misterblusky9.suityourself.particle.ModParticles;
import com.misterblusky9.pym.api.Pym;
import com.misterblusky9.pym.api.spi.ResizePolicy;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(SuitYourself.MOD_ID)
public final class SuitYourself {
    public static final String MOD_ID = "suityourself";

    public SuitYourself(IEventBus modBus, ModContainer container) {
        SuitYourselfConfig.register(container);
        Hosted.wearables(CarriedBuilds::worn, CarriedBuilds::replaced, CarriedBuilds::openRiders);
        Hosted.tangible(root -> BuildSites.isAttached(root) || CarriedBuilds.isWorn(root));
        Hosted.editable(BuildSites::isAttached);
        Hosted.wornBy(CarriedBuilds::wornBy);
        Pym.extensions().register((ResizePolicy) (subLevel, from, to) ->
                BuildSites.isAttached(subLevel) ? "suityourself.message.attached_cannot_resize" : null);
        com.misterblusky9.suityourself.build.BuildRecovery.register();

        ModBlocks.BLOCKS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModItems.ARMOR_MATERIALS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModDataComponents.COMPONENTS.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModParticles.PARTICLE_TYPES.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        HandleRecipe.init();
        HatStandRecipe.SERIALIZERS.register(modBus);
        modBus.addListener(HatStandBlockEntity::registerCapabilities);
        modBus.addListener(com.misterblusky9.suityourself.block.MannequinBlockEntity::registerCapabilities);
        modBus.addListener(DummyHead::addToSkullEntity);
        modBus.addListener(ModNetwork::register);
        modBus.addListener(FlightHarnessItem::registerCauldronWashing);
        modBus.addListener(PhysicsHarnessItem::registerCauldronWashing);

        NeoForge.EVENT_BUS.addListener(HatStandInteractions::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(HatStandInteractions::onLeftClickBlock);
        NeoForge.EVENT_BUS.addListener(HatStandInteractions::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(HatStandInteractions::onStackedOnOther);
        NeoForge.EVENT_BUS.addListener(HatStandInteractions::onAnvilUpdate);
        NeoForge.EVENT_BUS.addListener(HatStandInteractions::onAnvilTake);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, BuildEmissions::onJoin);
        NeoForge.EVENT_BUS.addListener(BuildSites::onLevelSave);
        NeoForge.EVENT_BUS.addListener(BuildSites::onServerTick);
        NeoForge.EVENT_BUS.addListener(BuildSites::onServerStarted);
        NeoForge.EVENT_BUS.addListener(BuildSites::onServerStopping);
        NeoForge.EVENT_BUS.addListener(CarriedBuilds::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(BodyPoses::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(CarriedBuilds::onEquipmentChange);
        NeoForge.EVENT_BUS.addListener(CarriedBuilds::onMount);
        NeoForge.EVENT_BUS.addListener(CarriedBuilds::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(CarriedBuilds::onLeftClickBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CarriedBuilds::onWearerUse);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CarriedBuilds::onWearerInteract);
        NeoForge.EVENT_BUS.addListener(CarriedBuilds::onJump);
        NeoForge.EVENT_BUS.addListener(CarriedBuilds::onServerTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlayerLimbPoses::onServerTick);
        NeoForge.EVENT_BUS.addListener(PlayerLimbPoses::onTracking);
        NeoForge.EVENT_BUS.addListener(PlayerLimbPoses::onStopping);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Triggers::onServerTick);
        NeoForge.EVENT_BUS.addListener(Triggers::onStartTracking);
        NeoForge.EVENT_BUS.addListener(Triggers::onServerStopping);
        NeoForge.EVENT_BUS.addListener(CarriedBuilds::onLevelSave);
        NeoForge.EVENT_BUS.addListener(CarriedBuilds::onServerStopping);
        NeoForge.EVENT_BUS.addListener(HatLocks::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(HatLocks::onLeftClickBlock);
        NeoForge.EVENT_BUS.addListener(HatLocks::onBreak);
        NeoForge.EVENT_BUS.addListener(HatLocks::onPlace);
        NeoForge.EVENT_BUS.addListener(HatLocks::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(HatLocks::onEntityInteractSpecific);
        NeoForge.EVENT_BUS.addListener(HatLocks::onAttackEntity);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, HatAdvancements::onPlace);
        NeoForge.EVENT_BUS.addListener(HatAdvancements::onStruck);
        NeoForge.EVENT_BUS.addListener(SuitYourselfCommands::register);

        Compat.register(modBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
