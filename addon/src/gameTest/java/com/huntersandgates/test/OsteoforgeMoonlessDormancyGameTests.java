package com.huntersandgates.test;

import com.huntersandgates.families.sans.OsteoforgeMoonlessDormancy;
import com.huntersandgates.families.sans.OsteoforgeNativeForms;
import com.huntersandgates.families.sans.OsteoforgeNativeSnapshot;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OsteoforgeMoonlessDormancyGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_osteoforgemoonlessdormancygametests_18c762929829")
    public static void nativeMoonlessClockMatchesProposedDormancyProjection(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var p=f.player;
            try{
                var patch=EpicFightCapabilities.getServerPlayerPatch(p);
                h.assertTrue(patch!=null,"Native player patch required");
                patch.toEpicFightMode(false);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OsteoforgeNativeForms.resolve(OsteoforgeNativeForms.Form.ECLIPSE).orElseThrow()));
                p.doTick();
                var initial=OsteoforgeNativeSnapshot.inspect(p,OsteoforgeNativeForms.Form.ECLIPSE);
                h.assertTrue(initial.readout().isPresent(),"Native Moonless snapshot: "+initial.reason());
                var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
                var passive=patch.getSkill(SkillSlots.WEAPON_PASSIVE);
                var timer=key(h,innate,OsteoforgeMoonlessDormancy.TIMER);
                var stack=key(h,innate,OsteoforgeMoonlessDormancy.STACK);
                var verso=key(h,passive,OsteoforgeMoonlessDormancy.VERSO);
                Object timerType=innate.getDataManager().getRawDataValue(timer);
                Object stackType=innate.getDataManager().getRawDataValue(stack);
                Object versoType=passive.getDataManager().getRawDataValue(verso);
                h.assertTrue(timerType instanceof Number&&stackType instanceof Number
                        &&(versoType instanceof Boolean||versoType instanceof Number),
                        "Unsupported actual native timer/stack/stance types: "+timerType+", "+stackType+", "+versoType);
                for(int[] seed:new int[][]{{0,0},{0,2},{1,2},{5,0},{5,2},{5,12}}){
                    // Seed only the fixture's actual native key values; this does not
                    // prove earning a native charge or performing a real stance input.
                    innate.getDataManager().setDataRawtype(timer,com.huntersandgates.families.sans.OsteoforgeNativeScalar.like(timerType,seed[0]));
                    innate.getDataManager().setDataRawtype(stack,com.huntersandgates.families.sans.OsteoforgeNativeScalar.like(stackType,seed[1]));
                    passive.getDataManager().setDataRawtype(verso,com.huntersandgates.families.sans.OsteoforgeNativeScalar.flagLike(versoType,true));
                    var saved=OsteoforgeNativeSnapshot.capture(p,OsteoforgeNativeForms.Form.ECLIPSE);
                    h.assertTrue(saved.isPresent(),"Nondefault native state must remain readable");
                    var source=saved.orElseThrow().snapshot();
                    var zero=OsteoforgeMoonlessDormancy.project(p,source,source.tick());
                    h.assertTrue(zero.isPresent()&&zero.get().timer()==seed[0]&&zero.get().stack()==seed[1]&&zero.get().verso(),
                            "Zero elapsed must preserve the real registered values");
                    var backwards=OsteoforgeMoonlessDormancy.project(p,source,source.tick()-1);
                    h.assertTrue(backwards.isEmpty(),"Backward source clocks must not project");
                    for(int elapsed=1;elapsed<=8;elapsed++){
                        // Run the original native update, not a synthetic substitute
                        // for its timer. Compare each actual observed transition.
                        innate.update();
                        var projected=OsteoforgeMoonlessDormancy.project(p,source,source.tick()+elapsed);
                        h.assertTrue(projected.isPresent(),"Projected native key schema must remain available");
                        Object nativeTimer=innate.getDataManager().getRawDataValue(timer);
                        Object nativeStack=innate.getDataManager().getRawDataValue(stack);
                        h.assertTrue(com.huntersandgates.families.sans.OsteoforgeNativeScalar.integer(nativeTimer)==projected.get().timer()
                                        &&com.huntersandgates.families.sans.OsteoforgeNativeScalar.integer(nativeStack)==projected.get().stack(),
                                "Native Moonless seed "+java.util.Arrays.toString(seed)+" differs at elapsed "+elapsed
                                +": native timer="+nativeTimer+", stack="+nativeStack
                                +"; predicted timer="+projected.get().timer()+", stack="+projected.get().stack());
                    }
                    h.assertTrue(OsteoforgeMoonlessDormancy.project(p,source,source.tick()+8).orElseThrow().stack()==0,
                            "Expired dormant timer must not retain lunar stacks");
                }
            }finally{PowerCombat.clear(p);}
        }
        h.succeed();
    }
    private static Holder<SkillDataKey<?>> key(GameTestHelper h,SkillContainer container,String id){
        var found=container.getDataManager().keySet().stream()
                .filter(k->k.unwrapKey().map(v->v.location().toString().equals(id)).orElse(false)).findFirst();
        h.assertTrue(found.isPresent(),"Missing actual registered native key "+id+"; observed="+container.getDataManager().keySet());
        return found.orElseThrow();
    }
}
