package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.block.HatStandBlock;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import com.misterblusky9.suityourself.build.PlayerPostures;
import com.misterblusky9.suityourself.build.SuitDynamics;
import com.misterblusky9.suityourself.build.HardPointPush;
import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.pym.api.Pym;
import net.minecraft.world.entity.Pose;
import com.mojang.brigadier.arguments.BoolArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class SuitYourselfCommands {
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("suityourself")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("dynamics").executes(c -> dynamics(c.getSource())))
                .then(Commands.literal("posture")
                        .then(Commands.literal("capture").executes(c -> posture(c.getSource(), "capture")))
                        .then(Commands.literal("standing").executes(c -> posture(c.getSource(), "standing")))
                        .then(Commands.literal("crouching").executes(c -> posture(c.getSource(), "crouching")))
                        .then(Commands.literal("swimming").executes(c -> posture(c.getSource(), "swimming")))
                        .then(Commands.literal("release").executes(c -> posture(c.getSource(), "release")))
                        .then(Commands.literal("auto").executes(c -> posture(c.getSource(), "auto")))
                        .then(Commands.literal("inspect").executes(c -> posture(c.getSource(), "inspect"))))
                .then(Commands.literal("usecustomsprite")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(context -> useCustomSprite(context.getSource(),
                                        BoolArgumentType.getBool(context, "enabled"))))));
    }

    private static int dynamics(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;
        double body = HardPointPush.playerMass(Pym.entities().scaleOf(player));
        double build = 0;
        for (var root : HardPointPush.hardPoints(player)) if (Hosted.isRoot(root)) build += Hosted.mass(root);
        double share = body / (body + build);
        double lock = PlayerLimbPoses.get(player).authority(PlayerLimbPoses.TORSO);
        var budget = SuitDynamics.gyroBudget(share, PlayerLimbPoses.get(player));
        var torso = PlayerLimbPoses.get(player).part(PlayerLimbPoses.TORSO);
        String message = String.format(java.util.Locale.ROOT,
                "active=%s | body=%.6f | builds=%.6f | load=%.2fx body | torso claim=%.0f%% | frame=%s | natural gyro=%.0f%% | driven gyro=%.0f%% | body pose=%s | contact=%s | grounded=%s | upright=%s | walking=%s | flight intent=%s | vanilla glide=%s | aero=%s",
                SuitDynamics.active(player), body, build, build / body, lock * 100,
                torso == null ? "NONE" : torso.frame(), budget.natural() * 100, budget.driven() * 100,
                BodyPoses.get(player), player.onGround(),
                com.misterblusky9.suityourself.build.SuitFlightState.grounded(player),
                com.misterblusky9.suityourself.build.SuitFlightState.upright(player),
                com.misterblusky9.suityourself.build.SuitFlightState.walking(player),
                com.misterblusky9.suityourself.build.SuitFlightState.flight(player), player.isFallFlying(), SuitDynamics.aeroActive(player));
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static int posture(CommandSourceStack source, String mode) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;
        switch (mode) {
            case "capture" -> {
                var hold = PlayerPostures.capture(player);
                if (hold == null) { source.sendFailure(Component.literal("No supported locomotor posture to capture")); return 0; }
                PlayerPostures.manual(player, hold);
            }
            case "standing" -> PlayerPostures.manual(player, new PlayerPostures.Hold(Pose.STANDING, 0));
            case "crouching" -> PlayerPostures.manual(player, new PlayerPostures.Hold(Pose.CROUCHING, 0));
            case "swimming" -> PlayerPostures.manual(player, new PlayerPostures.Hold(Pose.SWIMMING, -90));
            case "release" -> PlayerPostures.manual(player, null);
            case "auto" -> PlayerPostures.auto(player);
            case "inspect" -> {
                source.sendSuccess(() -> Component.literal("requested=" + PlayerPostures.requested(player)
                        + " actual=" + player.getPose() + " hold=" + PlayerLimbPoses.get(player).posture()
                        + " swimming=" + player.isSwimming() + " water=" + player.isInWater()
                        + " sprinting=" + player.isSprinting() + " shift=" + player.isShiftKeyDown()), false);
                return 1;
            }
            default -> { return 0; }
        }
        source.sendSuccess(() -> Component.literal("Posture: " + mode + " (applies next tick)"), false);
        return 1;
    }

    private static int useCustomSprite(CommandSourceStack source, boolean on) {
        ServerPlayer player = source.getPlayer();
        ItemStack held = player == null ? ItemStack.EMPTY : player.getMainHandItem();
        if (!BuildHostBlockEntity.hasHat(held) && Pieces.mounts(held).isEmpty()) {
            source.sendFailure(Component.translatable("suityourself.command.usecustomsprite.wrong_item"));
            return 0;
        }
        if (on) held.remove(ModDataComponents.CUSTOM_SPRITE.get());
        else held.set(ModDataComponents.CUSTOM_SPRITE.get(), false);
        source.sendSuccess(() -> Component.translatable(
                on ? "suityourself.command.usecustomsprite.on" : "suityourself.command.usecustomsprite.off"), false);
        return 1;
    }

    private SuitYourselfCommands() {}
}
