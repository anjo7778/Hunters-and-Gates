package com.huntersandgates.transport.service.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Optional exact-version access; an absent or changed engine never resolves native classes. */
public final class MtrMixinPlugin implements IMixinConfigPlugin {
    private boolean supported;
    public void onLoad(String name) {
        var mods = FMLLoader.getLoadingModList();
        supported = mods != null && mods.getMods().stream().anyMatch(m -> m.getModId().equals("mtr")
                && m.getVersion().toString().equals("4.1.0-beta.2"));
    }
    public boolean shouldApplyMixin(String target, String mixin) { return supported; }
    public String getRefMapperConfig() { return null; }
    public void acceptTargets(Set<String> mine, Set<String> others) {}
    public List<String> getMixins() { return null; }
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
