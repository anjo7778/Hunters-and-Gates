package com.huntersandgates.integration.mca.mixin;

import com.huntersandgates.integration.mca.McaPopulationPin;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Version filter before transformation; the bridge independently checks loaded archive bytes. */
public final class McaPopulationMixinPlugin implements IMixinConfigPlugin {
    private boolean supported;
    public void onLoad(String name) {
        var mods = FMLLoader.getLoadingModList();
        supported = mods != null && mods.getMods().stream().anyMatch(mod ->
                McaPopulationPin.MOD_ID.equals(mod.getModId())
                        && McaPopulationPin.VERSION.equals(mod.getVersion().toString()));
    }
    public boolean shouldApplyMixin(String target, String mixin) {
        return supported && "net.conczin.mca.server.SpawnQueue".equals(target)
                && "com.huntersandgates.integration.mca.mixin.McaPopulationMixin".equals(mixin);
    }
    public String getRefMapperConfig() { return null; }
    public void acceptTargets(Set<String> mine, Set<String> others) {}
    public List<String> getMixins() { return null; }
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
