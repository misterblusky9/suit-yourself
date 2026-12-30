package com.misterblusky9.suityourself.compat.jade;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.BuildHostBlock;
import com.misterblusky9.suityourself.client.BuildAim;
import com.misterblusky9.suityourself.client.PartHit;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.JadeIds;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.api.ui.IDisplayHelper;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.impl.WailaClientRegistration;

import java.util.List;

@WailaPlugin(SuitYourself.MOD_ID)
public class JadeHats implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(PartName.INSTANCE, BuildHostBlock.class);
        registration.registerBlockIcon(PartName.INSTANCE, BuildHostBlock.class);
        registration.registerBlockComponent(PartGear.INSTANCE, BuildHostBlock.class);
    }

    public static @Nullable HitResult aimed(@Nullable HitResult found) {
        HitResult hovered = BuildAim.hovered();
        if (hovered != null) return hovered;
        HitResult crosshair = Minecraft.getInstance().hitResult;
        if (found instanceof EntityHitResult || !BuildAim.onBuild(crosshair)) return BuildAim.resolve(found);
        HitResult aimed = BuildAim.resolve(crosshair);
        return aimed instanceof BlockHitResult block && WailaClientRegistration.instance()
                .shouldHide(Minecraft.getInstance().level.getBlockState(block.getBlockPos())) ? null : aimed;
    }

    private static ResourceLocation uid(String path) {
        return ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, path);
    }

    enum PartName implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = uid("dummy_host");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.getHitResult() instanceof PartHit hit)
                tooltip.replace(JadeIds.CORE_OBJECT_NAME, IThemeHelper.get().title(hit.name()));
        }

        @Override
        public @Nullable IElement getIcon(BlockAccessor accessor, IPluginConfig config, IElement currentIcon) {
            ItemStack handle = accessor.getHitResult() instanceof PartHit hit ? hit.handle() : ItemStack.EMPTY;
            return handle.isEmpty() ? currentIcon : IElementHelper.get().item(handle);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public int getDefaultPriority() {
            return -10000;
        }
    }

    enum PartGear implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = uid("part_gear");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getHitResult() instanceof PartHit hit) || !tooltip.remove(JadeIds.UNIVERSAL_ITEM_STORAGE)) return;
            IElementHelper helper = IElementHelper.get();
            for (ItemStack stack : hit.gear())
                tooltip.add(List.of(helper.smallItem(stack).clearCachedMessage(),
                        helper.text(Component.literal(stack.getCount() + "× ").append(IDisplayHelper.get().stripColor(stack.getHoverName()))).message(null)));
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public int getDefaultPriority() {
            return 2000;
        }
    }
}
