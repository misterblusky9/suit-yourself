package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.SuitYourself;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import com.misterblusky9.suityourself.item.ModDataComponents;
import com.misterblusky9.suityourself.item.ModItems;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.block.TallHatStandBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;

public final class HatStandItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final float HEAD_CENTRE = 9.0F / 16.0F;
    public static final HatStandItemRenderer INSTANCE = new HatStandItemRenderer();

    private HatStandItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static void wrap(ModelEvent.ModifyBakingResult event) {
        for (String stand : new String[] {"hat_stand", "tall_hat_stand"}) {
            ModelResourceLocation id = ModelResourceLocation.inventory(SuitYourself.id(stand));
            BakedModel original = event.getModels().get(id);
            if (original != null) event.getModels().put(id, new Model(original));
        }
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(stack, null, null, 0);
        if (model instanceof Model wrapped)
            Minecraft.getInstance().getItemRenderer().renderModelLists(wrapped.original(), stack, light, overlay, pose,
                    buffers.getBuffer(ItemBlockRenderTypes.getRenderType(stack, true)));
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        ResolvableProfile profile = stack.get(DataComponents.PROFILE);
        HatStandBlockEntity.NameEgg egg = HatStandBlockEntity.NameEgg.of(profile);
        if (profile != null && !profile.properties().containsKey("textures")
                && egg != HatStandBlockEntity.NameEgg.HEROBRINE && egg != HatStandBlockEntity.NameEgg.RAINBOW
                && egg != HatStandBlockEntity.NameEgg.MELONS) profile = null;
        pose.pushPose();
        pose.translate(-0.5F, -0.5F, -0.5F);
        float rise = stack.is(ModItems.TALL_HAT_STAND.get()) ? TallHatStandBlock.RISE : 0.0F;
        if (egg == HatStandBlockEntity.NameEgg.UPSIDE_DOWN) {
            pose.translate(0.5F, HEAD_CENTRE + rise, 0.5F);
            pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
            pose.translate(-0.5F, -HEAD_CENTRE - rise, -0.5F);
        }
        HatStandRenderer.renderHead(profile, stack.getOrDefault(ModDataComponents.SKIN_LAYER.get(), 0),
                0.0F, pose, buffers, light, rise);
        pose.popPose();
        pose.popPose();
    }

    private static final class Model extends BakedModelWrapper<BakedModel> {
        private Model(BakedModel original) {
            super(original);
        }

        private BakedModel original() {
            return originalModel;
        }

        @Override
        public boolean isCustomRenderer() {
            return true;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            super.applyTransform(context, pose, leftHand);
            return this;
        }
    }
}
