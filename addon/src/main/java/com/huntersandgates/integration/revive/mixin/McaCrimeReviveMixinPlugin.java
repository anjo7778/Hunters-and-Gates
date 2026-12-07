package com.huntersandgates.integration.revive.mixin;

import com.huntersandgates.integration.revive.McaCrimeRevivePins;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Check exact bytes before require=1 can transform a target; no game classes load here. */
public final class McaCrimeReviveMixinPlugin implements IMixinConfigPlugin {
    private boolean supported;
    @Override public void onLoad(String mixinPackage) {
        var mods = FMLLoader.getLoadingModList();
        supported = mods != null && McaCrimeRevivePins.IDS.stream().allMatch(id ->
                mods.getMods().stream().filter(mod -> mod.getModId().equals(id)).findFirst()
                        .map(mod -> McaCrimeRevivePins.reviewed(id, mod.getVersion().toString(),
                                mod.getOwningFile().getFile().getFilePath())).orElse(false));
    }
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        return supported && target.equals("dev.otectus.mcacrime.compat.revive.PlayerReviveAdapter")
                && mixin.equals("com.huntersandgates.integration.revive.mixin.McaCrimePlayerReviveMixin");
    }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
