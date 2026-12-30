package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.api.client.SuitClientExtension;
import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.block.HatStandBlock;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.HeldBuilds;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.compat.WornHats;
import com.misterblusky9.suityourself.item.HardPointItem;
import com.misterblusky9.suityourself.item.ModDataComponents;
import com.misterblusky9.suityourself.item.ModItems;
import com.misterblusky9.pym.api.client.Portrait;
import dev.ryanhcode.sable.companion.math.Pose3d;
import java.util.UUID;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.entity.player.Player;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.minecraft.world.level.block.AbstractSkullBlock;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

public final class HatRendering {
    private static final float PLOT_BLOCK = 1.0F / 16.0F;
    private static final double HARD_POINT_HALF = 0.5;
    private static final double HARD_POINT_REACH = 0.75;
    private static final float HARD_POINT_FIT = (float) (HARD_POINT_HALF / 0.3);
    private static final float HEADWEAR_SIZE = 8.2F;
    private static final double HEADWEAR_REACH = 4.0;
    private static final float CAMERA_PULL = 0.9995F;
    public static boolean buildsHidden;
    private static final float GUI_PULL = 0.1F;
    private static final float SKULL_CAP_CAMERA_PULL = 0.99975F;
    private static final float SKULL_CAP_GUI_PULL = 0.05F;
    private static final float SKULL_CAP_SIZE = 8.0F;
    private static final float SKULL_CAP_SKIN_FLAT = 8.02F / 9.0F;
    public static final float SKIN_FLAT = 8.1F / 9.0F;
    public static final ResourceLocation KEYGEN_GLINT =
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "textures/misc/keygen_glint_item.png");

    public static ItemStack headwear(LivingEntity entity) {
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (WornHats.isCustomHat(head)) return head;
        ItemStack cosmetic = WornHats.find(entity);
        return cosmetic == null ? head : cosmetic;
    }

    public static @Nullable ClientSubLevel worn(LivingEntity entity) {
        ItemStack head = headwear(entity);
        return HatStandBlock.isHeadwear(head) ? BuildMirrors.get(head) : null;
    }

    public static boolean wearsBuild(Player player) {
        if (!WornHats.isCustomHat(headwear(player))) return false;
        ClientSubLevel mirror = worn(player);
        return mirror != null && mirror.getPlot().getBoundingBox() != null;
    }

    public static Vector3d head(ClientSubLevel mirror) {
        BlockPos centre = mirror.getPlot().getCenterBlock();
        return new Vector3d(centre.getX(), centre.getY(), centre.getZ());
    }

    private static Vector3d centre(ClientSubLevel mirror, double @Nullable [] bounds) {
        Vector3d head = head(mirror);
        return bounds == null ? head : head.setComponent(1, (bounds[1] + bounds[4]) / 2.0);
    }

    private static Vector3d framedWithHeadwear(double @Nullable [] bounds, Vector3d head) {
        if (bounds == null) return new Vector3d(head);
        double bottom = Math.min(bounds[1], head.y - HEADWEAR_REACH);
        double top = Math.max(bounds[4], head.y + HEADWEAR_REACH);
        return new Vector3d(head.x, (bottom + top) / 2.0, head.z);
    }

    public static int layerMode(LivingEntity entity) {
        ItemStack head = headwear(entity);
        if (!HatStandBlock.isHeadwear(head)) return 0;
        return skinLayer(head, head.getOrDefault(ModDataComponents.SKIN_LAYER.get(), 0));
    }

    public static int skinLayer(ItemStack headwear, int layer) {
        return headwear.is(ModItems.SKULL_CAP.get()) ? 2 : layer;
    }

    public static int headwearMode(LivingEntity entity) {
        ItemStack head = headwear(entity);
        if (head.is(ModItems.SKULL_CAP.get())) return HatStandBlockEntity.headwearLayer(head);
        return worn(entity) == null ? 0 : HatStandBlockEntity.headwearLayer(head);
    }

    public static float skinFlat(LivingEntity entity) {
        return headwear(entity).is(ModItems.SKULL_CAP.get()) ? SKULL_CAP_SKIN_FLAT : SKIN_FLAT;
    }

    public static void pullSkullCap(PoseStack pose, ItemStack headwear) {
        if (!headwear.is(ModItems.SKULL_CAP.get())) return;
        if (RenderSystem.getProjectionMatrix().m33() == 0.0F) pose.last().pose().scaleLocal(SKULL_CAP_CAMERA_PULL);
        else pose.last().pose().translateLocal(0.0F, 0.0F, SKULL_CAP_GUI_PULL);
    }

    public static float headwearFlat(ItemStack stack) {
        if (stack.is(ModItems.SKULL_CAP.get())) return SKULL_CAP_SIZE / 10.0F;
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof AbstractSkullBlock
                ? HEADWEAR_SIZE / 9.5F : HEADWEAR_SIZE / 10.0F;
    }

    public static void flatten(PoseStack pose, ModelPart head, float scale) {
        PoseStack local = new PoseStack();
        head.translateAndRotate(local);
        Vector3f centre = local.last().pose().transformPosition(0.0F, -0.25F, 0.0F, new Vector3f());
        pose.translate(centre.x, centre.y, centre.z);
        pose.scale(scale, scale, scale);
        pose.translate(-centre.x, -centre.y, -centre.z);
    }

    public static void pullToCamera(PoseStack pose) {
        if (RenderSystem.getProjectionMatrix().m33() == 0.0F) pose.last().pose().scaleLocal(CAMERA_PULL);
        else pose.last().pose().translateLocal(0.0F, 0.0F, GUI_PULL);
    }

    public static void drawHat(@Nullable UUID token, ClientSubLevel mirror, Vector3d head, HatStandBlockEntity.NameEgg egg,
                               boolean foil, PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                               float partialTick) {
        Portrait.begin(egg == HatStandBlockEntity.NameEgg.RAINBOW ? KEYGEN_GLINT
                : foil ? ItemRenderer.ENCHANTED_GLINT_ITEM : null);
        try {
            drawParts(token, mirror, head, egg, pose, buffers, light, overlay, partialTick);
        } finally {
            Portrait.end(buffers);
        }
    }

    private static void drawParts(@Nullable UUID token, ClientSubLevel mirror, Vector3d head, HatStandBlockEntity.NameEgg egg,
                                  PoseStack pose, MultiBufferSource buffers, int light, int overlay, float partialTick) {
        if (egg == HatStandBlockEntity.NameEgg.MELONS) {
            SuitClientExtension.each(extension -> extension.egg(egg, mirror));
            if (token != null) for (BuildMirrors.Rider rider : BuildMirrors.riders(token))
                SuitClientExtension.each(extension -> extension.egg(egg, rider.mirror()));
        }
        boolean rootDrawn = Portrait.draw(mirror, head, pose, buffers, light, overlay,
                entity -> token != null && SuitClientExtension.hidesAny(token, entity));
        if (rootDrawn && token != null)
            SuitClientExtension.each(extension -> extension.draw(token, mirror, head, pose, buffers, light));
        if (rootDrawn && HatWool.changes(egg))
            HatWool.draw(egg, mirror, head, pose, buffers, light, overlay, partialTick);
        if (token == null) return;
        for (BuildMirrors.Rider rider : BuildMirrors.riders(token)) {
            Pose3d relative = rider.at();
            pose.pushPose();
            pose.translate(relative.position().x() - head.x, relative.position().y() - head.y,
                    relative.position().z() - head.z);
            pose.mulPose(new Quaternionf(relative.orientation()));
            pose.scale((float) relative.scale().x(), (float) relative.scale().y(), (float) relative.scale().z());
            boolean childDrawn = Portrait.draw(rider.mirror(), relative.rotationPoint(), pose, buffers, light, overlay,
                    entity -> SuitClientExtension.hidesAny(token, entity));
            if (childDrawn)
                SuitClientExtension.each(extension -> extension.draw(token, rider.mirror(), relative.rotationPoint(),
                        pose, buffers, light));
            if (childDrawn && HatWool.changes(egg))
                HatWool.draw(egg, rider.mirror(), relative.rotationPoint(), pose, buffers, light, overlay, partialTick);
            pose.popPose();
        }
    }

    public static boolean renderItem(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose,
                                     MultiBufferSource buffers, int light, int overlay) {
        Handle handle = Handle.of(stack);
        if (handle != null)
            return HandleRendering.renderItem(stack, handle, context, leftHand, pose, buffers, light, overlay);
        if (HeldBuilds.is(stack))
            return HeldBuildRendering.renderItem(stack, context, leftHand, pose, buffers, light, overlay);
        if (ArmorItemRendering.renderItem(stack, context, leftHand, pose, buffers, light, overlay)) return true;
        if (stack.getItem() instanceof HardPointItem)
            return stack.getOrDefault(ModDataComponents.CUSTOM_SPRITE.get(), true)
                    && renderHardPoint(stack, context, leftHand, pose, buffers, light, overlay);
        if (!HatStandBlock.isHeadwear(stack)) return false;
        if (context != ItemDisplayContext.HEAD && !stack.getOrDefault(ModDataComponents.CUSTOM_SPRITE.get(), true))
            return false;
        ClientSubLevel mirror = BuildMirrors.get(stack);
        if (mirror == null) mirror = BuildMirrors.interim(stack);
        if (mirror == null) return BuildMirrors.pending(stack);
        int layer = HatStandBlockEntity.headwearLayer(stack);
        boolean headwear = layer != HatStandBlockEntity.LAYER_REMOVED;
        Vector3d head = BuildSites.head(mirror, BuildSites.offsetVector(stack), stack);
        double[] bounds = IconBox.of(BuildHostBlockEntity.token(stack), mirror);
        Vector3d frame = headwear ? framedWithHeadwear(bounds, BuildSites.head(mirror, BuildSites.offsetVector(stack)))
                : centre(mirror, bounds);
        pose.pushPose();
        HatSlotFit.apply(pose, context, leftHand, bounds, head, frame,
                HatStandBlockEntity.NameEgg.of(stack) == HatStandBlockEntity.NameEgg.UPSIDE_DOWN,
                headwear ? (float) (1.0 / BuildSites.scale(stack)) : 0.0F);
        ClientHooks.handleCameraTransforms(pose,
                Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(Items.PLAYER_HEAD),
                context, leftHand);
        pose.translate(0.0F, -0.25F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.scale(PLOT_BLOCK, PLOT_BLOCK, PLOT_BLOCK);
        HatStandBlockEntity.NameEgg egg = HatStandBlockEntity.NameEgg.of(stack);
        if (egg == HatStandBlockEntity.NameEgg.UPSIDE_DOWN) {
            pose.translate(head.x - frame.x, head.y - frame.y, head.z - frame.z);
            pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
            pose.translate(frame.x - head.x, frame.y - head.y, frame.z - head.z);
        }
        if (headwear) {
            pose.pushPose();
            float standScale = (float) (1.0 / BuildSites.scale(stack));
            pose.translate(head.x - frame.x, head.y - frame.y, head.z - frame.z);
            pose.scale(standScale, standScale, standScale);
            HatStandRenderer.renderHeadwearAtHeadCentre(BuildHostBlockEntity.plain(stack), layer == 1, pose,
                    buffers, light);
            pose.popPose();
        }
        pose.pushPose();
        pullToCamera(pose);
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        if (context == ItemDisplayContext.GUI && egg == HatStandBlockEntity.NameEgg.SPIN)
            HatEggs.spin(pose, HatStandBlockEntity.spinMode(stack), bounds, frame, partialTick);
        drawHat(BuildHostBlockEntity.token(stack), mirror, frame, egg, stack.hasFoil(), pose, buffers, light, overlay,
                partialTick);
        pose.popPose();
        pose.popPose();
        return true;
    }

    public static boolean renderOnDepot(ItemStack stack, int angle, PoseStack pose, MultiBufferSource buffers,
                                        int light, int overlay) {
        if (ArmorItemRendering.renderOnDepot(stack, angle, pose, buffers, light)) return true;
        if (stack.getItem() instanceof HardPointItem)
            return stack.getOrDefault(ModDataComponents.CUSTOM_SPRITE.get(), true)
                    && hardPointOnDepot(stack, angle, pose, buffers, light, overlay);
        if (!HatStandBlock.isHeadwear(stack)) return false;
        if (!stack.getOrDefault(ModDataComponents.CUSTOM_SPRITE.get(), true)) return false;
        ClientSubLevel mirror = BuildMirrors.get(stack);
        if (mirror == null) mirror = BuildMirrors.interim(stack);
        if (mirror == null) return BuildMirrors.pending(stack);
        Vector3d head = BuildSites.head(mirror, BuildSites.offsetVector(stack), stack);
        double[] bounds = IconBox.of(BuildHostBlockEntity.token(stack), mirror);
        double bottom = bounds == null ? head.y : bounds[1];
        double top = bounds == null ? head.y : bounds[4];
        float scale = (float) BuildSites.scale(stack);
        HatStandBlockEntity.NameEgg egg = HatStandBlockEntity.NameEgg.of(stack);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.scale(scale, scale, scale);
        pose.translate(0.0, (top - bottom) / 2.0, 0.0);
        if (egg == HatStandBlockEntity.NameEgg.UPSIDE_DOWN) pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
        pose.translate(0.0, head.y - (top + bottom) / 2.0, 0.0);
        pullToCamera(pose);
        drawHat(BuildHostBlockEntity.token(stack), mirror, head, egg, stack.hasFoil(), pose, buffers, light, overlay,
                Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        pose.popPose();
        return true;
    }

    private static @Nullable ClientSubLevel hardPointMirror(ItemStack stack) {
        ClientSubLevel mirror = BuildMirrors.get(stack);
        if (mirror == null) mirror = BuildMirrors.interim(stack);
        return mirror == null || mirror.getPlot().getBoundingBox() == null ? null : mirror;
    }

    private static Vector3d hardPointAnchor(ClientSubLevel mirror, ItemStack stack) {
        return BuildSites.rotationPoint(mirror, Bone.HARD_POINT, BuildSites.offsetVector(stack), stack);
    }

    private static double[] hardPointBounds(ItemStack stack, double[] bounds, Vector3d anchor) {
        boolean upright = Pieces.upright(stack, Bone.HARD_POINT);
        return new double[] {
                Math.min(bounds[0], anchor.x - HARD_POINT_HALF), Math.min(bounds[1], anchor.y - (upright ? HARD_POINT_REACH : HARD_POINT_HALF)),
                Math.min(bounds[2], anchor.z - HARD_POINT_HALF), Math.max(bounds[3], anchor.x + HARD_POINT_HALF),
                Math.max(bounds[4], anchor.y + HARD_POINT_HALF),
                Math.max(bounds[5], anchor.z + (upright ? HARD_POINT_HALF : HARD_POINT_REACH))};
    }

    private static boolean renderHardPoint(ItemStack stack, ItemDisplayContext context, boolean leftHand,
                                           PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ClientSubLevel mirror = hardPointMirror(stack);
        if (mirror == null) return BuildMirrors.pending(stack) && BuildMirrors.get(stack) == null;
        Vector3d anchor = hardPointAnchor(mirror, stack);
        double[] bounds = IconBox.of(BuildHostBlockEntity.token(stack), mirror);
        double[] box = hardPointBounds(stack, bounds, anchor);
        Vector3d frame = new Vector3d((box[0] + box[3]) / 2.0, (box[1] + box[4]) / 2.0, (box[2] + box[5]) / 2.0);
        pose.pushPose();
        HatSlotFit.apply(pose, context, leftHand, bounds, anchor, frame, false, HARD_POINT_FIT);
        ClientHooks.handleCameraTransforms(pose,
                Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(Items.PLAYER_HEAD),
                context, leftHand);
        pose.translate(0.0F, -0.25F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.scale(PLOT_BLOCK, PLOT_BLOCK, PLOT_BLOCK);
        drawHardPoint(stack, mirror, anchor, frame, pose, buffers, light, overlay);
        pose.popPose();
        return true;
    }

    private static boolean hardPointOnDepot(ItemStack stack, int angle, PoseStack pose, MultiBufferSource buffers,
                                            int light, int overlay) {
        ClientSubLevel mirror = hardPointMirror(stack);
        if (mirror == null) return BuildMirrors.pending(stack) && BuildMirrors.get(stack) == null;
        Vector3d anchor = hardPointAnchor(mirror, stack);
        double[] box = hardPointBounds(stack, IconBox.of(BuildHostBlockEntity.token(stack), mirror), anchor);
        float scale = (float) HardPointItem.SCALE;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.scale(scale, scale, scale);
        pose.translate(0.0, anchor.y - box[1], 0.0);
        drawHardPoint(stack, mirror, anchor, anchor, pose, buffers, light, overlay);
        pose.popPose();
        return true;
    }

    private static void drawHardPoint(ItemStack stack, ClientSubLevel mirror, Vector3d anchor, Vector3d frame,
                                      PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(anchor.x - frame.x, anchor.y - frame.y, anchor.z - frame.z);
        pose.mulPose(new Quaternionf(Pieces.turn(stack, Bone.HARD_POINT).conjugate()));
        HardPointModel.draw(HardPointModel.shafted(stack, Bone.HARD_POINT), pose, buffers, light, overlay);
        pose.popPose();
        pose.pushPose();
        pullToCamera(pose);
        drawHat(BuildHostBlockEntity.token(stack), mirror, frame, HatStandBlockEntity.NameEgg.NONE, stack.hasFoil(),
                pose, buffers, light, overlay, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        pose.popPose();
    }

    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof LivingEntityRenderer<?, ?> renderer) addLayer(renderer);
        }
        for (EntityType<?> type : event.getEntityTypes()) {
            if (event.getRenderer(type) instanceof LivingEntityRenderer<?, ?> renderer) addLayer(renderer);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addLayer(LivingEntityRenderer renderer) {
        if (renderer.getModel() instanceof HeadedModel) renderer.addLayer(new HatLayer(renderer));
        if (renderer.getModel() instanceof net.minecraft.client.model.HumanoidModel) renderer.addLayer(new SuitLayer(renderer));
    }

    private HatRendering() {}
}
