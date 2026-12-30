package com.misterblusky9.suityourself.compat.createbigcannons;

import com.misterblusky9.pym.api.MixinHooks;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModInfo;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class BigCannonMixinPlugin implements IMixinConfigPlugin {
    private String version;

    @Override
    public void onLoad(String mixinPackage) {
        LoadingModList mods = LoadingModList.get();
        if (mods == null || mods.getModFileById("createbigcannons") == null) return;
        version = mods.getMods().stream().filter(mod -> mod.getModId().equals("createbigcannons"))
                .map(ModInfo::getVersion).map(Object::toString).findFirst().orElse("?");
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return version != null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        MixinHooks.warnMissing("Create Big Cannons", version, targetClass, mixinInfo);
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void postApply(String targetClassName, ClassNode targetClass,
                                    String mixinClassName, IMixinInfo mixinInfo) {}
}
