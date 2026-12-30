package com.misterblusky9.suityourself.compat.pocket;

import com.misterblusky9.pocket.block.FacadeAlignment;
import com.misterblusky9.pocket.build.BuildSites;
import com.misterblusky9.pocket.compat.Hats;
import com.misterblusky9.pocket.item.ModItems;
import com.misterblusky9.pocket.item.PocketCaseItem;
import com.misterblusky9.pocket.pocket.PocketRenderSnapshot;
import com.misterblusky9.pocket.pocket.PocketedEntities;
import com.misterblusky9.pocket.pocket.PocketedSubLevelSavedData;
import com.misterblusky9.pym.api.Detached;
import com.misterblusky9.pym.api.PlotContents;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.HatStorage;
import com.misterblusky9.suityourself.build.HeldBuilds;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

import org.joml.Vector3d;
import org.joml.Vector3dc;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class PocketHeldBuilds {
    private static final double CAPTURE_DEPTH = 4096.0;

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("suityourself")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("unhold").executes(context -> unhold(context.getSource()))));
    }

    private static int unhold(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;
        String problem = unhold(player);
        if (problem != null) {
            source.sendFailure(Component.translatable(problem));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("suityourself.command.unhold.done"), false);
        return 1;
    }

    private static ItemStack emptyBox(ServerPlayer player) {
        if (player.getOffhandItem().is(ModItems.EMPTY_BOX.get())) return player.getOffhandItem();
        for (ItemStack stack : player.getInventory().items) if (stack.is(ModItems.EMPTY_BOX.get())) return stack;
        return ItemStack.EMPTY;
    }

    public static @Nullable String unhold(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        ItemStack held = player.getMainHandItem();
        if (!HeldBuilds.is(held)) return "suityourself.command.hold.not_held";
        ItemStack box = emptyBox(player);
        if (box.isEmpty()) return "suityourself.command.unhold.no_box";
        UUID token = BuildHostBlockEntity.token(held);
        if (token == null) return "suityourself.command.hold.not_held";
        if (!com.misterblusky9.suityourself.build.BuildSites.current(level, token, held))
            return "suityourself.command.hold.failed";
        ServerSubLevel root = com.misterblusky9.suityourself.build.BuildSites.open(level, token);
        if (root == null) return "suityourself.command.hold.failed";
        List<ServerSubLevel> riders = new ArrayList<>(Detached.children(root));
        for (ServerSubLevel rider : riders)
            rider.logicalPose().set(Detached.compose(root.logicalPose(), Detached.relative(rider)));
        balance(root);
        for (ServerSubLevel rider : riders) balance(rider);
        Component label = held.get(DataComponents.CUSTOM_NAME);
        if (label == null && root.getName() == null) label = held.get(DataComponents.ITEM_NAME);
        String name = label == null ? root.getName() : label.getString();
        UUID fresh = UUID.randomUUID();
        CompoundTag payload = Detached.payload(root);
        if (name != null) payload.putString("display_name", name);
        PocketCaseItem.markDetachedPayload(payload);
        PlotContents contents = PocketCaseItem.prepareCapturedPayload(root, payload, fresh, player);
        List<CompoundTag> riderPayloads = contents == null ? null
                : PocketCaseItem.captureWelded(root, riders, payload, fresh, player);
        if (riderPayloads == null) {
            Hats.forgetWelds(root);
            for (ServerSubLevel rider : riders) Detached.close(rider);
            Detached.close(root);
            return "suityourself.command.hold.failed";
        }
        double mass = root.getSelfMassTracker().getMass();
        for (ServerSubLevel rider : riders) mass += rider.getSelfMassTracker().getMass();
        ItemStack filled = PocketCaseItem.createFilled(new ItemStack(ModItems.POCKETED_SUBLEVEL.get()), fresh, level,
                name, PocketRenderSnapshot.capture(root, player), contents.blocks(), contents.blockEntities(), mass);
        PocketCaseItem.setWeldedContents(filled, payload);
        PocketCaseItem.setPackedBy(filled, player.getGameProfile().getName());
        PocketCaseItem.setPocketedScale(filled, PocketCaseItem.POCKETABLE_SCALE);
        PocketCaseItem.setFacadeOffset(filled, FacadeAlignment.of(root));
        PocketCaseItem.setContainer(filled, box);
        captureEntities(level, root, payload);
        for (int i = 0; i < riders.size(); i++) captureEntities(level, riders.get(i), riderPayloads.get(i));
        PocketedSubLevelSavedData storage = PocketedSubLevelSavedData.getOrLoad(level);
        storage.put(fresh, payload);
        storage.remember(fresh, filled, level.registryAccess());
        HatStorage.getOrLoad(level).remove(token);
        Hats.forgetWelds(root);
        for (ServerSubLevel rider : riders) {
            Detached.detach(rider);
            Detached.discard(rider);
        }
        Detached.discard(root);
        box.shrink(1);
        player.setItemInHand(InteractionHand.MAIN_HAND, filled);
        player.containerMenu.broadcastChanges();
        storage.commitCapture(level, fresh, player);
        return null;
    }

    private static void balance(ServerSubLevel part) {
        Vector3dc centre = part.getSelfMassTracker().getCenterOfMass();
        if (centre == null) return;
        Vector3d at = part.logicalPose().transformPosition(new Vector3d(centre));
        part.logicalPose().position().set(at);
        part.logicalPose().rotationPoint().set(centre);
        part.updateLastPose();
    }

    private static void captureEntities(ServerLevel level, ServerSubLevel part, CompoundTag payload) {
        part.logicalPose().position().y = level.getMinBuildHeight() - CAPTURE_DEPTH;
        PocketedEntities.capture(level, part, payload);
    }

    private PocketHeldBuilds() {}
}
