package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.block.HatStandBlock;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.Pieces;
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
                .then(Commands.literal("usecustomsprite")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(context -> useCustomSprite(context.getSource(),
                                        BoolArgumentType.getBool(context, "enabled"))))));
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
