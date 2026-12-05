package com.huntersandgates.test.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** The existing genuine-NPC property selects this diagnostic; no runtime override. */
public final class NativeCoreObservationPlugin implements IMixinConfigPlugin {
    public void onLoad(String name){}
    public boolean shouldApplyMixin(String target,String mixin){
        return Boolean.getBoolean("huntersgates.npcAegisAcquisition")
            &&(!mixin.endsWith(".NativeSocietyCoreTargetObservationGameTests")
                ||Boolean.getBoolean("huntersgates.npcCoreTargetAssignments"))
            &&(!(mixin.endsWith(".NativeSocietyCoreDamageObservationGameTests")
                    ||mixin.endsWith(".NativeSocietyCoreCombatObservationGameTests")
                    ||mixin.endsWith(".NativeCorePickupVerdictObservationMixin"))
                ||Boolean.getBoolean("huntersgates.npcCoreDamageObservation"));
    }
    public String getRefMapperConfig(){return null;}
    public void acceptTargets(Set<String> mine,Set<String> others){}
    public List<String> getMixins(){return null;}
    public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
    public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){}
}
