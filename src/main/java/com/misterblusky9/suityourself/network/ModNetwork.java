package com.misterblusky9.suityourself.network;

import com.misterblusky9.suityourself.client.BuildMirrors;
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
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(HatStandWrenchPayload.TYPE, HatStandWrenchPayload.STREAM_CODEC,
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
        for (Consumer<PayloadRegistrar> registration : EXTRA) registration.accept(registrar);
    }

    private ModNetwork() {}
}
