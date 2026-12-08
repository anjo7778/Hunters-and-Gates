package com.huntersandgates.integration.hunterlife.mixin;

import com.huntersandgates.integration.hunterlife.HunterLifePins;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Optional transformations cannot bind a changed archive carrying the same public version. */
public final class HunterLifeMixinPlugin implements IMixinConfigPlugin {
    private boolean supported;
    @Override public void onLoad(String mixinPackage) {
        var mods = FMLLoader.getLoadingModList();
        supported = mods != null && HunterLifePins.IDS.stream().allMatch(id -> mods.getMods().stream()
                .filter(mod -> mod.getModId().equals(id)).findFirst()
                .map(mod -> HunterLifePins.reviewed(id, mod.getVersion().toString(), mod.getOwningFile().getFile().getFilePath()))
                .orElse(false));
    }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return supported; }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
