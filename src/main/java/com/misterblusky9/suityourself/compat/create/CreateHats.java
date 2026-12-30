package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.advancement.HatAdvancements;
import com.misterblusky9.suityourself.api.SuitExtension;
import com.misterblusky9.suityourself.api.SuitSound;
import com.misterblusky9.suityourself.api.SuitYourselfApi;
import com.misterblusky9.suityourself.build.HeadwearFit;
import com.misterblusky9.suityourself.network.ModNetwork;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class CreateHats implements SuitExtension {
    private static final HeadwearFit CARDBOARD_HELMET = new HeadwearFit(11.0, 0.0);
    private static final HeadwearFit GOGGLES = new HeadwearFit(8.2, -0.40625);

    public static void register() {
        SuitYourselfApi.register(new CreateHats());
        SuitYourselfApi.fit(stack -> AllItems.CARDBOARD_HELMET.isIn(stack) ? CARDBOARD_HELMET
                : stack.getItem() instanceof GogglesItem ? GOGGLES : null);
        SuitSound.TURN.use(AllSoundEvents.SCROLL_VALUE::getMainEvent);
        SuitSound.ROTATE.use(AllSoundEvents.WRENCH_ROTATE::getMainEvent);
        HatAdvancements.brews(blockEntity -> blockEntity instanceof FluidTankBlockEntity tank && tank.isController()
                && tank.getWidth() >= FluidTankBlockEntity.getMaxSize()
                && tank.getHeight() >= FluidTankBlockEntity.getMaxHeight()
                ? tank.getTankInventory().getFluid() : FluidStack.EMPTY);
        NeoForge.EVENT_BUS.addListener(HatNativeContraptions::onJoin);
        ModNetwork.extra(registrar -> {
            registrar.playToServer(HatSchematicPayload.TYPE, HatSchematicPayload.STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer player) payload.handle(player);
                    }));
            registrar.playToServer(WearerContraptionUsePayload.TYPE, WearerContraptionUsePayload.STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer player) payload.handle(player);
                    }));
            registrar.playToClient(HatNativeContraptionsPayload.TYPE, HatNativeContraptionsPayload.STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(() ->
                            HatNativeContraptionRender.accept(payload.token(), payload.states())));
        });
    }

    @Override
    public void restore(@Nullable ServerSubLevel hat, CompoundTag saved) {
        if (hat != null) HatContraptions.opened(hat);
    }

    @Override
    public void converted(ServerSubLevel build) {
        HatContraptions.forgetRecord(build);
    }

    @Override
    public void hosted(UUID token) {
        HatNativeContraptions.started(token);
    }

    @Override
    public boolean publish(UUID token, ServerSubLevel hat) {
        return HatNativeContraptions.publish(token, hat);
    }

    @Override
    public void snapshot(CompoundTag mirror, ServerSubLevel hat) {
        mirror.put("native_contraptions", HatNativeContraptions.snapshot(hat));
    }

    @Override
    public void forget(UUID token) {
        HatNativeContraptions.forget(token);
    }

    @Override
    public void disassemble(ServerSubLevel build) {
        HatContraptions.disassemble(build);
    }

    @Override
    public boolean isSeat(BlockState state) {
        return state.getBlock() instanceof SeatBlock;
    }

    @Override
    public boolean wrenchable(BlockState state) {
        return state.getBlock() instanceof IWrenchable;
    }

    private CreateHats() {}
}
