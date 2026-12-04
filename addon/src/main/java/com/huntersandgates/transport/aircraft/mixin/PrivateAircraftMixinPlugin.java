package com.huntersandgates.transport.aircraft.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Exact optional native ABI; absent engines never resolve aircraft classes. */
public final class PrivateAircraftMixinPlugin implements IMixinConfigPlugin {
    private boolean supported;
    public void onLoad(String name) {
        var mods = FMLLoader.getLoadingModList();
        supported = mods != null && mods.getMods().stream().anyMatch(m -> m.getModId().equals("simpleplanes") && m.getVersion().toString().equals("5.3.9"))
                && mods.getMods().stream().anyMatch(m -> m.getModId().equals("hunter_society"));
    }
    public boolean shouldApplyMixin(String target, String mixin) { return supported; }
    public String getRefMapperConfig() { return null; }
    public void acceptTargets(Set<String> mine, Set<String> others) {}
    public List<String> getMixins() { return null; }
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
