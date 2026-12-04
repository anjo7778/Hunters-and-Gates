package com.huntersandgates.test.client.mixin;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
public final class BoardingComponentMixinPlugin implements IMixinConfigPlugin {
    private boolean enabled;
    public void onLoad(String pkg){var mods=FMLLoader.getLoadingModList();enabled=Boolean.getBoolean("huntersgates.nativeBoardingComponent")&&mods!=null
            &&mods.getMods().stream().anyMatch(m->m.getModId().equals("mtr"))&&mods.getMods().stream().anyMatch(m->m.getModId().equals("hunter_society"));}
    public boolean shouldApplyMixin(String target,String mixin){return enabled;}
    public String getRefMapperConfig(){return null;}
    public void acceptTargets(Set<String> mine,Set<String> others){}
    public List<String> getMixins(){return null;}
    public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
    public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){}
}
