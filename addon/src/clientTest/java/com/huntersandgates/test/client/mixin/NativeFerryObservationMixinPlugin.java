package com.huntersandgates.test.client.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** No optional MTR class is linked from the absence-profile plugin. */
public final class NativeFerryObservationMixinPlugin implements IMixinConfigPlugin {
    private boolean enabled;
    @Override public void onLoad(String name) {
        var mods=FMLLoader.getLoadingModList();
        enabled=Boolean.getBoolean("huntersgates.modernSmoke")&&Boolean.getBoolean("huntersgates.modernFerrySmoke")&&mods!=null
                &&mods.getMods().stream().anyMatch(m->m.getModId().equals("mtr"))
                &&mods.getMods().stream().anyMatch(m->m.getModId().equals("hunter_society"));
    }
    @Override public boolean shouldApplyMixin(String target,String mixin){return enabled;}
    @Override public String getRefMapperConfig(){return null;}
    @Override public void acceptTargets(Set<String> mine,Set<String> others){}
    @Override public List<String> getMixins(){return null;}
    @Override public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
    @Override public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){}
}
