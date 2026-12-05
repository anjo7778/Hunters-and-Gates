package com.huntersandgates.progression.epic.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** An absent or changed provider does not load the optional native runtime. */
public final class EpicPhysicalMixinPlugin implements IMixinConfigPlugin {
    private boolean supported;
    @Override public void onLoad(String name) {
        var mods = FMLLoader.getLoadingModList();
        supported = mods != null && mods.getMods().stream().anyMatch(mod -> mod.getModId().equals("epicfight")
                && mod.getVersion().toString().equals("21.17.3.1"));
    }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return supported; }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
