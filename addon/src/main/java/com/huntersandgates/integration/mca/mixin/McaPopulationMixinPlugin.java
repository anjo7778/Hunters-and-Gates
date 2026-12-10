package com.huntersandgates.integration.mca.mixin;

import com.huntersandgates.integration.mca.McaPopulationPins;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Unknown bytes stay inactive before required injection matching can run. */
public final class McaPopulationMixinPlugin implements IMixinConfigPlugin {
    private boolean supported;

    @Override public void onLoad(String mixinPackage) {
        var mods = FMLLoader.getLoadingModList();
        supported = mods != null && mods.getMods().stream().anyMatch(mod ->
                mod.getModId().equals("hunter_society")
                        && McaPopulationPins.SOCIETY_VERSION.equals(mod.getVersion().toString()))
                && mods.getMods().stream().filter(mod -> mod.getModId().equals("mca")).findFirst()
                .map(mod -> McaPopulationPins.reviewed(mod.getVersion().toString(),
                        mod.getOwningFile().getFile().getFilePath())).orElse(false);
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) {
        return supported && McaPopulationPins.TARGET.equals(target) && McaPopulationPins.MIXIN.equals(mixin);
    }

    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        if (supported) McaPopulationPins.transformed(target, mixin);
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
