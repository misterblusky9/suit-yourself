package com.misterblusky9.suityourself.shots;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

abstract class Script {
    protected static final Logger LOG = LogUtils.getLogger();
    protected static final Minecraft MC = Minecraft.getInstance();
    private static final String WORLD = "shots" + System.currentTimeMillis();

    private record Step(String name, int limit, BooleanSupplier done) {}

    private final Deque<Step> steps = new ArrayDeque<>();
    private int waited;
    protected volatile boolean serverDone;
    protected void tick() {
        if (this.steps.isEmpty() || MC.getOverlay() != null) return;
        Step step = this.steps.peek();
        try {
            if (step.done().getAsBoolean()) {
                this.steps.poll();
                this.waited = 0;
            } else if (++this.waited > step.limit()) {
                LOG.error("SHOTS FAIL timed out: {}", step.name());
                this.steps.poll();
                this.waited = 0;
            }
        } catch (Throwable problem) {
            LOG.error("SHOTS FAIL crashed: " + step.name(), problem);
            this.steps.clear();
            MC.stop();
        }
    }

    protected void until(String name, int limit, BooleanSupplier done) {
        this.steps.add(new Step(name, limit, done));
    }

    protected void then(Runnable run) {
        until("step", 1, () -> {
            run.run();
            return true;
        });
    }

    protected void pause(int ticks) {
        int[] left = {ticks};
        until("pause", ticks + 1, () -> left[0]-- <= 0);
    }

    protected void server(BiConsumer<ServerLevel, ServerPlayer> run) {
        then(() -> {
            this.serverDone = false;
            MC.getSingleplayerServer().execute(() -> {
                ServerPlayer player = MC.getSingleplayerServer().getPlayerList().getPlayers().getFirst();
                try {
                    run.accept(player.serverLevel(), player);
                } catch (Throwable problem) {
                    LOG.error("SHOTS FAIL server step", problem);
                }
                this.serverDone = true;
            });
        });
        until("server step", 200, () -> this.serverDone);
    }

    protected void shot(String name) {
        then(() -> Screenshot.grab(MC.gameDirectory, name + ".png", MC.getMainRenderTarget(), text -> {}));
        pause(1);
    }

    protected static int dark(int left, int top, int right, int bottom) {
        try (NativeImage picture = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
            int count = 0;
            for (int x = left; x < right; x++) for (int y = top; y < bottom; y++) {
                int color = picture.getPixelRGBA(x * picture.getWidth() / 854, y * picture.getHeight() / 480);
                if ((color & 255) + (color >> 8 & 255) + (color >> 16 & 255) < 270) count++;
            }
            return count;
        }
    }

    protected static void check(String what, boolean good, Object detail) {
        if (good) LOG.info("SHOTS PASS {} [{}]", what, detail);
        else LOG.error("SHOTS FAIL {} [{}]", what, detail);
    }

    protected static void stand(ServerPlayer player, double x, double y, double z, float yaw, float pitch) {
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(player.serverLevel(), x, y - player.getEyeHeight(), z, yaw, pitch);
    }

    protected static void world() {
        MC.options.pauseOnLostFocus = false;
        MC.options.renderDistance().set(6);
        MC.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        MC.createWorldOpenFlows().createFreshLevel(WORLD, new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                new WorldOptions(1L, false, false), registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), new TitleScreen());
    }

    protected void end() {
        then(() -> {
            LOG.info("SHOTS END");
            MC.stop();
        });
    }

    abstract void script();

    void run() {
        script();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> tick());
    }
}
