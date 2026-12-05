package com.huntersandgates.test.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Only the isolated Arsenal lifecycle diagnostic opts into these game-test hooks. */
public final class ArsenalPlayerLifecycleObservationPlugin implements IMixinConfigPlugin {
    public void onLoad(String name){}
    public boolean shouldApplyMixin(String target,String mixin){
        return Boolean.getBoolean("huntersgates.arsenalPlayerLifecycleObservation");
    }
    public String getRefMapperConfig(){return null;}
    public void acceptTargets(Set<String> mine,Set<String> others){}
    public List<String> getMixins(){return null;}
    public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
    public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){}
}
