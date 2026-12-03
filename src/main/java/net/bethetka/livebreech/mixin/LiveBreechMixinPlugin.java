package net.bethetka.livebreech.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public class LiveBreechMixinPlugin implements IMixinConfigPlugin {
    private boolean hasCbcNeoWarfare;

    @Override
    public void onLoad(String mixinPackage) {
        this.hasCbcNeoWarfare = isClassPresent("riftyboi.cbcmodernwarfare.CBCModernWarfare");
    }

    private static boolean isClassPresent(String className) {
        String resource = className.replace('.', '/') + ".class";
        return LiveBreechMixinPlugin.class.getClassLoader().getResource(resource) != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.contains(".mixin.compat.")) {
            return this.hasCbcNeoWarfare;
        }
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
