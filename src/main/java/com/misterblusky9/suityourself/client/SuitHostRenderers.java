package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.block.MannequinBlock;
import com.misterblusky9.suityourself.block.MannequinBlockEntity;
import com.misterblusky9.suityourself.block.ModBlockEntities;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.build.WearerRig;
import com.misterblusky9.suityourself.item.HardPointItem;
import com.misterblusky9.pym.api.client.Portrait;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class SuitHostRenderers {
    private static final ResourceLocation FIGURE =
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "textures/block/hatters_stand_head.png");

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.MANNEQUIN.get(), Mannequin::new);
    }

    public static void drawSites(BuildHostBlockEntity host, float partialTick, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        for (BuildHostBlockEntity.Site site : host.sites()) {
            UUID token = site.hat();
            ItemStack stack = site.stack();
            if (token == null || stack.isEmpty()) continue;
            ClientSubLevel mirror = Portrait.drawing() ? BuildMirrors.get(token) : BuildMirrors.standing(token);
            if (mirror == null) continue;
            Vec3 anchor = site.centre(partialTick);
            Vector3d point = BuildSites.rotationPoint(mirror, site.bone(),
                    BuildMirrors.easedOffset(token, site.offset(), partialTick), stack);
            float scale = (float) BuildSites.gridScale(stack, site.bone());
            pose.pushPose();
            pose.translate(anchor.x, anchor.y, anchor.z);
            pose.mulPose(new Quaternionf(site.orientation(partialTick)));
            pose.scale(scale, scale, scale);
            HatRendering.pullToCamera(pose);
            HatRendering.drawHat(token, mirror, point, HatStandBlockEntity.NameEgg.NONE, stack.hasFoil(), pose, buffers,
                    light, overlay, partialTick);
            pose.popPose();
        }
    }

    public static final class Mannequin implements BlockEntityRenderer<MannequinBlockEntity> {
        private final HumanoidModel<LivingEntity> figure;

        public Mannequin(BlockEntityRendererProvider.Context context) {
            figure = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER));
            figure.hat.visible = false;
            figure.young = false;
        }

        private void drawHardPoints(MannequinBlockEntity mannequin, float partialTick, PoseStack pose,
                                    MultiBufferSource buffers, int light, int overlay) {
            for (BuildHostBlockEntity.Site site : mannequin.sites()) {
                if (!site.bone().spot() || !Pieces.mounted(site.stack(), site.bone())) continue;
                Vec3 centre = mannequin.siteCentre(site, partialTick);
                pose.pushPose();
                pose.translate(centre.x, centre.y, centre.z);
                pose.mulPose(new Quaternionf(mannequin.siteOrientation(site, partialTick)));
                float scale = (float) HardPointItem.SCALE;
                pose.scale(scale, scale, scale);
                HardPointModel.draw(pose, buffers, light, overlay);
                pose.popPose();
            }
        }

        private static void turn(ModelPart part, float swing, float raise, boolean right) {
            Vector3d turn = WearerRig.limbRotation(swing, raise, right);
            part.setRotation((float) turn.x, (float) turn.y, (float) turn.z);
        }

        private void drawArmor(MannequinBlockEntity mannequin, PoseStack pose, MultiBufferSource buffers, int light,
                               float partialTick) {
            List<ItemStack> worn = new ArrayList<>(4);
            for (int slot = 0; slot < 4; slot++) worn.add(mannequin.stackIn(slot));
            ArmorDrawing.draw(worn, figure, pose, buffers, light, partialTick);
        }

        @Override
        public void render(MannequinBlockEntity mannequin, float partialTick, PoseStack pose, MultiBufferSource buffers,
                           int light, int overlay) {
            float yaw = mannequin.getBlockState().getValue(MannequinBlock.FACING).toYRot();
            float[] posed = mannequin.pose(partialTick);
            figure.head.yRot = (float) Math.toRadians(posed[0]);
            figure.head.xRot = (float) Math.toRadians(posed[1]);
            figure.hat.copyFrom(figure.head);
            turn(figure.rightArm, posed[2], posed[3], true);
            turn(figure.leftArm, posed[4], posed[5], false);
            turn(figure.rightLeg, posed[6], posed[7], true);
            turn(figure.leftLeg, posed[8], posed[9], false);
            pose.pushPose();
            pose.translate(0.5, 0.0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            pose.scale(-1.0F, -1.0F, 1.0F);
            pose.translate(0.0, -1.501, 0.0);
            figure.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(FIGURE)), light, overlay);
            drawArmor(mannequin, pose, buffers, light, partialTick);
            pose.popPose();
            drawHardPoints(mannequin, partialTick, pose, buffers, light, overlay);
            drawSites(mannequin, partialTick, pose, buffers, light, overlay);
        }

        @Override
        public AABB getRenderBoundingBox(MannequinBlockEntity mannequin) {
            return new AABB(mannequin.getBlockPos()).inflate(4.0);
        }
    }

    private SuitHostRenderers() {}
}
