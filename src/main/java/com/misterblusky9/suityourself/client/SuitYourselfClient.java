package com.misterblusky9.suityourself.client;

import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.pym.api.client.Mirrors;
import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.compat.Compat;
import com.misterblusky9.suityourself.compat.WornHats;
import com.misterblusky9.suityourself.compat.accessories.AccessoriesRenderers;
import com.misterblusky9.suityourself.compat.create.CreateHatsClient;
import com.misterblusky9.suityourself.compat.create.KeybindLinkClient;
import com.misterblusky9.suityourself.compat.create.SelfSensorsClient;
import com.misterblusky9.suityourself.compat.create.SuitControllersClient;
import com.misterblusky9.suityourself.compat.pocket.PocketHatsClient;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagramView;
import com.misterblusky9.suityourself.compat.simulated.live.client.LiveDiagramsClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = SuitYourself.MOD_ID, dist = Dist.CLIENT)
public final class SuitYourselfClient {
    public SuitYourselfClient(IEventBus modBus) {
        modBus.addListener(SpinIndicatorParticle::register);
        modBus.addListener(HatStandRenderer::register);
        modBus.addListener(SuitHostRenderers::register);
        modBus.addListener(HatStandRenderer::registerDummyHead);
        modBus.addListener(HatRendering::addLayers);
        modBus.addListener(HatStandItemRenderer::wrap);
        modBus.addListener(FreeCursor::register);
        modBus.addListener(PhysicsHarnessClient::register);
        modBus.addListener(HardPointModel::register);
        modBus.addListener(HandleModel::register);
        modBus.addListener(HandleModel::onBaked);
        modBus.addListener(BlueprintingTableScreen::register);
        modBus.addListener(FlightHarnessTint::register);
        if (WornHats.ACCESSORIES) modBus.addListener(AccessoriesRenderers::register);
        CreateHatsClient.register(modBus);
        SelfSensorsClient.register(modBus);
        KeybindLinkClient.register(modBus);
        SuitControllersClient.register(modBus);
        if (Compat.POCKET) PocketHatsClient.register();
        HardPointDiagramView.registerClient();
        LiveDiagramsClient.register(modBus);

        Hosted.wornBy(BuildMirrors::wornBy);
        Mirrors.pickable(BuildMirrors::seatable);
        LostAndFoundHats.register();
        NeoForge.EVENT_BUS.addListener(HatFirstPersonRenderer::render);
        NeoForge.EVENT_BUS.addListener(HelmetFirstPersonRenderer::render);
        NeoForge.EVENT_BUS.addListener(HatFacePick::render);
        NeoForge.EVENT_BUS.addListener(HatFacePick::suppressVanilla);
        NeoForge.EVENT_BUS.addListener(HatStandOutline::render);
        NeoForge.EVENT_BUS.addListener(HatStandNameTooltip::onTooltip);
        NeoForge.EVENT_BUS.addListener(BuildMirrors::wearerTick);
        NeoForge.EVENT_BUS.addListener(PlayerLimbPoseClient::onInput);
        NeoForge.EVENT_BUS.addListener(BuildMirrors::tick);
        NeoForge.EVENT_BUS.addListener(BuildMirrors::clear);
        NeoForge.EVENT_BUS.addListener(HatStandWrenchInput::onInteraction);
        NeoForge.EVENT_BUS.addListener(HatStandWrenchInput::onClientTick);
        NeoForge.EVENT_BUS.addListener(HardPointInput::onInteraction);
        NeoForge.EVENT_BUS.addListener(HardPointInput::onClientTick);
        NeoForge.EVENT_BUS.addListener(HardPointInput::render);
        NeoForge.EVENT_BUS.addListener(TriggerClient::onInteraction);
        NeoForge.EVENT_BUS.addListener(TriggerClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(ScopeView::onHand);
        NeoForge.EVENT_BUS.addListener(ScopeView::onTurn);
        NeoForge.EVENT_BUS.addListener(DummyHeadHaunting::onClientTick);
        NeoForge.EVENT_BUS.addListener(FreeCursor::onClientTick);
        NeoForge.EVENT_BUS.addListener(FreeCursor::onMouseButton);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PhysicsHarnessClient::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(PhysicsHarnessClient::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(PhysicsHarnessClient::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(HarnessCamera::onCameraDistance);
        NeoForge.EVENT_BUS.addListener(HarnessCamera::onScroll);
    }
}
