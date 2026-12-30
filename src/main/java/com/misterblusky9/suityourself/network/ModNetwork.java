package com.misterblusky9.suityourself.network;

import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.client.BuildMirrors;
import com.misterblusky9.suityourself.client.HardPointPushClient;
import com.misterblusky9.suityourself.client.PhysicsHarnessClient;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.function.Consumer;

public final class ModNetwork {
    private static final java.util.List<Consumer<PayloadRegistrar>> EXTRA = new java.util.ArrayList<>();

    public static void extra(Consumer<PayloadRegistrar> registration) {
        EXTRA.add(registration);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("3");
        registrar.playToServer(HatStandWrenchPayload.TYPE, HatStandWrenchPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) payload.handle(player);
                }));
        registrar.playToServer(HardPointPayload.TYPE, HardPointPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) payload.handle(player);
                }));
        registrar.playToServer(HatStandTogglesPayload.TYPE, HatStandTogglesPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) payload.handle(player);
                }));
        registrar.playToServer(BuildMirrorRequestPayload.TYPE, BuildMirrorRequestPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) payload.handle(player);
                }));
        registrar.playToClient(BuildMirrorPayload.TYPE, BuildMirrorPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> BuildMirrors.accept(payload)));
        registrar.playToClient(BuildRiderPosesPayload.TYPE, BuildRiderPosesPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> BuildMirrors.acceptPoses(payload)));
        registrar.playToClient(HardPointPushPayload.TYPE, HardPointPushPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> HardPointPushClient.accept(payload)));
        registrar.playToClient(LimbPosePayload.TYPE, LimbPosePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> com.misterblusky9.suityourself.client.PlayerLimbPoseClient.accept(payload)));
        registrar.playBidirectional(BodyPosePayload.TYPE, BodyPosePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.flow().isServerbound()) {
                        if (context.player() instanceof ServerPlayer player) BodyPoses.accept(player, payload.orientation());
                    } else {
                        PhysicsHarnessClient.acceptPose(payload);
                    }
                }));
        registrar.playBidirectional(SuitControlPayload.TYPE, SuitControlPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.flow().isServerbound()) {
                        if (!(context.player() instanceof ServerPlayer player)) return;
                        switch (payload.action()) {
                            case SuitControlPayload.INPUT_OFF -> com.misterblusky9.suityourself.build.SuitFlightState.input(player, false);
                            case SuitControlPayload.INPUT_ON -> com.misterblusky9.suityourself.build.SuitFlightState.input(player, true);
                            case SuitControlPayload.TOGGLE_FLIGHT -> com.misterblusky9.suityourself.build.SuitFlightState.toggle(player);
                            case SuitControlPayload.REQUEST_FLIGHT -> com.misterblusky9.suityourself.build.SuitFlightState.requestFlight(player);
                            default -> { }
                        }
                    } else PhysicsHarnessClient.acceptControl(payload);
                }));
        registrar.playBidirectional(TriggerPayload.TYPE, TriggerPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.flow().isServerbound()) {
                        if (context.player() instanceof ServerPlayer player) com.misterblusky9.suityourself.build.Triggers.pull(player, payload.down());
                    } else com.misterblusky9.suityourself.client.TriggerClient.accept(payload);
                }));
        for (Consumer<PayloadRegistrar> registration : EXTRA) registration.accept(registrar);
    }

    private ModNetwork() {}
}
