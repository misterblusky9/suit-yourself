package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.mixin.client.ArmorLayerModelsAccessor;
import com.misterblusky9.suityourself.mixin.client.LivingRendererLayersAccessor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class ArmorDrawing {
    private static final float ARM_INSET = 0.995F;
    private static final String OWN_LAYERS = "com.misterblusky9.suityourself.";
    private static @Nullable ArmorStand stand;

    public static ModelPart part(HumanoidModel<?> model, Bone.Part part) {
        return switch (part) {
            case HEAD -> model.head;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
            default -> model.body;
        };
    }

    public static boolean canDraw(ItemStack stack) {
        EquipmentSlot slot = slotOf(stack);
        if (slot == null || stand() == null || renderer() == null) return false;
        if (stack.getItem() instanceof ArmorItem || slot == EquipmentSlot.HEAD) return true;
        return slot == EquipmentSlot.CHEST && wings(stack);
    }

    public static boolean wings(ItemStack stack) {
        ArmorStand dummy = stand();
        if (dummy == null) return false;
        for (RenderLayer<?, ?> layer : layers())
            if (layer instanceof ElytraLayer<?, ?> elytra && shows(elytra, stack, dummy)) return true;
        return false;
    }

    public static void draw(Iterable<ItemStack> stacks, HumanoidModel<LivingEntity> figure, PoseStack pose,
                            MultiBufferSource buffers, int light, float partialTick) {
        ArmorStand dummy = stand();
        LivingEntityRenderer<?, ?> renderer = renderer();
        if (dummy == null || renderer == null) return;
        List<EquipmentSlot> worn = new ArrayList<>();
        for (ItemStack stack : stacks) {
            EquipmentSlot slot = slotOf(stack);
            if (slot == null || worn.contains(slot)) continue;
            dummy.setItemSlot(slot, stack);
            worn.add(slot);
        }
        if (worn.isEmpty()) return;
        HumanoidModel<?> model = (HumanoidModel<?>) renderer.getModel();
        ModelPart[] parts = parts(model);
        PartPose[] saved = new PartPose[parts.length];
        for (int i = 0; i < parts.length; i++) saved[i] = parts[i].storePose();
        List<ModelPart> inset = new ArrayList<>();
        try {
            copy(figure, model);
            for (RenderLayer<?, ?> layer : layers()) {
                if (layer.getClass().getName().startsWith(OWN_LAYERS)) continue;
                if (layer instanceof HumanoidArmorLayer<?, ?, ?> armor) {
                    HumanoidModel<?> outer = ((ArmorLayerModelsAccessor) armor).suityourself$outerModel();
                    inset(outer.rightArm, inset);
                    inset(outer.leftArm, inset);
                }
                render(layer, pose, buffers, light, dummy, partialTick);
            }
        } finally {
            for (int i = 0; i < parts.length; i++) parts[i].loadPose(saved[i]);
            for (ModelPart arm : inset) {
                arm.xScale = 1.0F;
                arm.yScale = 1.0F;
                arm.zScale = 1.0F;
            }
            for (EquipmentSlot slot : worn) dummy.setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    private static @Nullable EquipmentSlot slotOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        EquipmentSlot slot = stack.getEquipmentSlot();
        if (slot == null) {
            Equipable equipable = Equipable.get(stack);
            slot = equipable == null ? null : equipable.getEquipmentSlot();
        }
        return slot != null && slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR ? slot : null;
    }

    private static @Nullable ArmorStand stand() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            stand = null;
            return null;
        }
        if (stand == null || stand.level() != level) stand = new ArmorStand(EntityType.ARMOR_STAND, level);
        return stand;
    }

    private static @Nullable LivingEntityRenderer<?, ?> renderer() {
        ArmorStand dummy = stand;
        if (dummy == null) return null;
        return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dummy)
                instanceof LivingEntityRenderer<?, ?> living && living.getModel() instanceof HumanoidModel<?>
                ? living : null;
    }

    private static List<RenderLayer<?, ?>> layers() {
        LivingEntityRenderer<?, ?> renderer = renderer();
        return renderer == null ? List.of() : ((LivingRendererLayersAccessor) renderer).suityourself$layers();
    }

    private static ModelPart[] parts(HumanoidModel<?> model) {
        return new ModelPart[] {model.head, model.hat, model.body, model.rightArm, model.leftArm, model.rightLeg,
                model.leftLeg};
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void copy(HumanoidModel<LivingEntity> figure, HumanoidModel<?> model) {
        ((HumanoidModel) figure).copyPropertiesTo((HumanoidModel) model);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean shows(ElytraLayer layer, ItemStack stack, ArmorStand dummy) {
        return layer.shouldRender(stack, dummy);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void render(RenderLayer layer, PoseStack pose, MultiBufferSource buffers, int light,
                               ArmorStand dummy, float partialTick) {
        layer.render(pose, buffers, light, dummy, 0.0F, 0.0F, partialTick, 0.0F, 0.0F, 0.0F);
    }

    private static void inset(ModelPart arm, List<ModelPart> inset) {
        arm.xScale = ARM_INSET;
        arm.yScale = ARM_INSET;
        arm.zScale = ARM_INSET;
        inset.add(arm);
    }

    private ArmorDrawing() {}
}
