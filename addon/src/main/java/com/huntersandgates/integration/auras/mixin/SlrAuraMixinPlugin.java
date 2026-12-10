package com.huntersandgates.integration.auras.mixin;

import com.huntersandgates.integration.auras.SlrAuraPins;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Changed or absent optional archives never activate the exact native palette injection. */
public final class SlrAuraMixinPlugin implements IMixinConfigPlugin {
    private boolean supported;

    @Override public void onLoad(String mixinPackage) {
        var mods = FMLLoader.getLoadingModList();
        supported = mods != null && SlrAuraPins.IDS.stream().allMatch(id -> mods.getMods().stream()
                .filter(mod -> mod.getModId().equals(id)).findFirst()
                .map(mod -> SlrAuraPins.reviewed(id, mod.getVersion().toString(),
                        mod.getOwningFile().getFile().getFilePath())).orElse(false));
        SlrAuraPins.observeArchives(supported);
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) {
        return supported && SlrAuraPins.TARGET.equals(target) && SlrAuraPins.MIXIN.equals(mixin);
    }

    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        if (supported) SlrAuraPins.transformed(target, mixin);
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
