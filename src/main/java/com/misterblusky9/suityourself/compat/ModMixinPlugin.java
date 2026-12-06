package com.misterblusky9.suityourself.compat;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public abstract class ModMixinPlugin implements IMixinConfigPlugin {
    private final String[] mods;
    private boolean present;

    protected ModMixinPlugin(String... mods) {
        this.mods = mods;
    }

    @Override
    public void onLoad(String mixinPackage) {
        LoadingModList loading = LoadingModList.get();
        present = loading != null;
        for (String mod : mods) present &= loading != null && loading.getModFileById(mod) != null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return present;
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
