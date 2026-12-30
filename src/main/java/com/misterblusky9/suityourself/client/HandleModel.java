package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.item.ModDataComponents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class HandleModel {
    private static final float PIXELS = 16.0F;
    private static final int VERTEX = 8;
    private static final int U = 4;
    private static final int V = 5;
    private static final Map<Handle, ModelResourceLocation> MODELS = new EnumMap<>(Handle.class);
    private static final Map<Handle, ModelResourceLocation> RAISED = new EnumMap<>(Handle.class);
    private static final Map<Handle, ModelResourceLocation> TRIGGERS = new EnumMap<>(Handle.class);
    private static final Map<Handle, ModelResourceLocation> TRIGGERS_DOWN = new EnumMap<>(Handle.class);
    private static final Map<Handle, Map<Materials, List<BakedQuad>>> SURFACED = new EnumMap<>(Handle.class);

    private record Materials(@Nullable ResourceLocation wood, @Nullable ResourceLocation wool) {}

    static {
        for (Handle handle : Handle.values()) {
            MODELS.put(handle, location(handle, ""));
            if (handle.shields()) {
                RAISED.put(handle, location(handle, "_raised"));
            }
            if (!handle.triggers()) continue;
            TRIGGERS.put(handle, location(handle, "_trigger"));
            TRIGGERS_DOWN.put(handle, location(handle, "_trigger_down"));
        }
    }

    private static ModelResourceLocation location(Handle handle, String part) {
        return ModelResourceLocation.standalone(SuitYourself.id("handle/" + handle.getSerializedName() + part));
    }

    public static void register(ModelEvent.RegisterAdditional event) {
        MODELS.values().forEach(event::register);
        RAISED.values().forEach(event::register);
        TRIGGERS.values().forEach(event::register);
        TRIGGERS_DOWN.values().forEach(event::register);
    }

    public static void onBaked(ModelEvent.BakingCompleted event) {
        SURFACED.clear();
    }

    public static BakedModel model(Handle handle) {
        return Minecraft.getInstance().getModelManager().getModel(MODELS.get(handle));
    }

    public static BakedModel raised(Handle handle) {
        return Minecraft.getInstance().getModelManager().getModel(RAISED.get(handle));
    }

    public static void draw(ItemStack stack, Handle handle, boolean pressed, PoseStack pose, MultiBufferSource buffers,
                            int light, int overlay) {
        VertexConsumer buffer = buffers.getBuffer(Sheets.cutoutBlockSheet());
        pose.pushPose();
        pose.scale(PIXELS, PIXELS, PIXELS);
        pose.translate(-handle.origin().x() / PIXELS, -handle.origin().y() / PIXELS, -handle.origin().z() / PIXELS);
        Materials materials = handle.shields() ? new Materials(null, null) : new Materials(stack.get(ModDataComponents.WOOD.get()), stack.get(ModDataComponents.WOOL.get()));
        for (BakedQuad quad : SURFACED.computeIfAbsent(handle, key -> new HashMap<>())
                .computeIfAbsent(materials, key -> surfaced(model(handle), key)))
            buffer.putBulkData(pose.last(), quad, 1.0F, 1.0F, 1.0F, 1.0F, light, overlay);
        if (TRIGGERS.containsKey(handle)) draw(Minecraft.getInstance().getModelManager().getModel(
                (pressed ? TRIGGERS_DOWN : TRIGGERS).get(handle)), pose, buffer, light, overlay);
        pose.popPose();
    }

    private static void draw(BakedModel model, PoseStack pose, VertexConsumer buffer, int light, int overlay) {
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffer, null, model,
                1.0F, 1.0F, 1.0F, light, overlay, ModelData.EMPTY, RenderType.cutout());
    }

    private static TextureAtlasSprite surface(@Nullable ResourceLocation block, TextureAtlasSprite otherwise) {
        return Optional.ofNullable(block).flatMap(BuiltInRegistries.BLOCK::getOptional).map(found -> Minecraft.getInstance().getBlockRenderer()
                .getBlockModel(found.defaultBlockState()).getParticleIcon(ModelData.EMPTY)).orElse(otherwise);
    }

    private static List<BakedQuad> surfaced(BakedModel model, Materials materials) {
        TextureAtlasSprite plain = model.getParticleIcon(ModelData.EMPTY);
        TextureAtlasSprite wood = surface(materials.wood(), plain);
        TextureAtlasSprite wool = surface(materials.wool(), wood);
        RandomSource random = RandomSource.create(42L);
        List<BakedQuad> quads = new ArrayList<>(model.getQuads(null, null, random, ModelData.EMPTY, null));
        for (Direction side : Direction.values()) quads.addAll(model.getQuads(null, side, random, ModelData.EMPTY, null));
        if (materials.wood() == null && materials.wool() == null) return quads;
        quads.replaceAll(quad -> {
            TextureAtlasSprite from = quad.getSprite();
            TextureAtlasSprite to = from == plain ? wood : wool;
            return from == to ? quad : retextured(quad, from, to);
        });
        return quads;
    }

    private static BakedQuad retextured(BakedQuad quad, TextureAtlasSprite from, TextureAtlasSprite to) {
        int[] vertices = quad.getVertices().clone();
        for (int at = 0; at < vertices.length; at += VERTEX) {
            float u = Mth.inverseLerp(Float.intBitsToFloat(vertices[at + U]), from.getU0(), from.getU1());
            float v = Mth.inverseLerp(Float.intBitsToFloat(vertices[at + V]), from.getV0(), from.getV1());
            vertices[at + U] = Float.floatToRawIntBits(to.getU(u));
            vertices[at + V] = Float.floatToRawIntBits(to.getV(v));
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), to, quad.isShade());
    }

    private HandleModel() {}
}
