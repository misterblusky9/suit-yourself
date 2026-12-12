package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.SuitYourself;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class MannequinItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation FIGURE =
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "textures/block/hatters_stand_head.png");
    public static final MannequinItemRenderer INSTANCE = new MannequinItemRenderer();
    private final HumanoidModel<LivingEntity> figure;

    private MannequinItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        figure = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER));
        figure.hat.visible = false;
        figure.young = false;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(stack, null, null, 0);
        if (model instanceof HatStandItemRenderer.Model wrapped)
            Minecraft.getInstance().getItemRenderer().renderModelLists(wrapped.original(), stack, light, overlay, pose,
                    buffers.getBuffer(ItemBlockRenderTypes.getRenderType(stack, true)));
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.translate(0.0, -1.501, 0.0);
        figure.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(FIGURE)), light, overlay);
        pose.popPose();
    }
}
