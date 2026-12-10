package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.policy.PowerMastery;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansNativeDependencyGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansnativedependencygametests_1f367cb09689")
    public static void exactOriginalWeaponRegistryAndNativeJobReadOnlyContract(GameTestHelper h){
        for(var form:OsteoforgeNativeForms.Form.values()){
            var item=OsteoforgeNativeForms.resolve(form).orElse(null);
            h.assertTrue(item!=null&&BuiltInRegistries.ITEM.getKey(item).equals(form.itemId()),"Missing exact installed native weapon: "+form.itemId());
        }
        h.assertTrue(OsteoforgeNativeForms.completeNativeFallback(),"All three original native forms exist");
        var definition=JudgmentNativeAccess.definition();
        h.assertTrue(definition.legacyJobId()==Vessel.NO_LEGACY_JOB_ID
                &&VesselRegistry.storedIdentity(definition).equals(JudgmentNativeAccess.SOUL_WARDEN.toString()),
                "Contributed vessel supports stable namespaced identity");
        try(var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var before=VesselRegistry.of(f.player);double job=f.state().JOB;
            h.assertTrue(JudgmentNativeAccess.view(f.player).isPresent(),"Actual native job state is readable");
            h.assertTrue(VesselRegistry.of(f.player).equals(before)&&f.state().JOB==job,"Reading proposed job does not assign or overwrite native jobs");
        }
        h.succeed();
    }
}
