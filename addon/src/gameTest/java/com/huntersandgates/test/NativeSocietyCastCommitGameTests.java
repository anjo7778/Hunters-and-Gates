package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.power.*;
import com.huntersandgates.society.*;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;

/** Optional real native-profile/resource proof; excluded in the absent-Society source set. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyCastCommitGameTests {
    @GameTest(template="empty",timeoutTicks=60)
    public static void managedReceiptFollowsFatigueCadenceCountersAndNativeStorage(GameTestHelper h){
        try(var f=NativeSocietyCombatGameTests.fixture(h,PowerFamily.fromId("fire").orElseThrow())){
            var actor=f.hunter();var ability=PowerCatalog.get().abilities().get("fire_1");var receipts=new ArrayList<NativeCastCommits.Receipt>();boolean[] committed={false};
            long count=f.profile().combatSkillsUsed;
            var deferred=new ArrayList<NativeCastCommits.Receipt>();boolean[] staged={false};
            Consumer<EntityJoinLevelEvent> stage=event->{if(!staged[0]&&event.getEntity()instanceof PowerConstructEntity p&&p.ownedBy(actor))
                staged[0]=NativeCastCommits.afterCommit(actor,PowerEngine.lease(actor,ability.id(),ability.steps().getFirst()),deferred::add);};
            try(var watch=NativeCastCommits.observe(actor,60,r->{receipts.add(r);committed[0]=f.profile().combatSkillsUsed==count+1
                    &&f.profile().combatFatigue>0&&actor.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY)>h.getLevel().getGameTime()
                    &&!NativePowerStorage.state(actor).orElseThrow().ready(ability.id(),actor.getServer().overworld().getGameTime());}).orElseThrow()){
                NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,stage);
                try{h.assertTrue(NativeSocietyPowerBridge.tryCast(actor,ability),"Real managed entry performs the canonical paid action");}
                finally{NeoForge.EVENT_BUS.unregister(stage);}
                h.assertTrue(receipts.size()==1&&committed[0],"No observer runs before the actual native resources and state are committed");var r=receipts.getFirst();
                h.assertTrue(r.ability()==ability&&r.paymentKind()==NativeCastCommits.PaymentKind.MANAGED_FATIGUE&&r.paidAmount()==f.profile().combatFatigue
                        &&r.holder().equals(PowerHolder.nativeHunter(f.profile().hunterId)),"Receipt retains the stable native holder and real fatigue payment, not player mana");
                h.assertTrue(staged[0]&&deferred.size()==1&&deferred.getFirst()==r,"Same-invocation managed work runs once after the same real native commit");
                h.assertTrue(!NativeSocietyPowerBridge.tryCast(actor,ability)&&receipts.size()==1,"Native pacing refusal cannot duplicate a committed observation");
            }PowerCombat.clear(actor);
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=60)
    public static void replacedOwnerCompletionBranchCannotPublishOrRecreateTheOriginalOwner(GameTestHelper h){
        try(var f=NativeSocietyCombatGameTests.fixture(h,PowerFamily.fromId("fire").orElseThrow())){
            var actor=f.hunter();var ability=PowerCatalog.get().abilities().get("fire_1");var receipts=new ArrayList<NativeCastCommits.Receipt>();boolean[] replaced={false};
            var replacement=new SocietyHunterProfile(f.profile().hunterId,null,"HG replacement fixture","E","Fighter");
            Consumer<EntityJoinLevelEvent> replace=event->{if(!replaced[0]&&event.getEntity()instanceof PowerConstructEntity p&&p.ownedBy(actor)){
                replaced[0]=true;f.data().allHunterProfiles().remove(f.profile());f.data().putHunterProfile(replacement);
            }};
            try(var watch=NativeCastCommits.observe(actor,60,receipts::add).orElseThrow()){
                NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,replace);
                try{NativeSocietyPowerBridge.tryCast(actor,ability);}finally{NeoForge.EVENT_BUS.unregister(replace);}
                h.assertTrue(replaced[0]&&receipts.isEmpty()&&f.profile().combatSkillsUsed==0&&replacement.combatSkillsUsed==0,
                        "A real world-operation callback replaces the holder before resource commit: no receipt or original-owner resurrection");
                h.assertTrue(f.data().getHunterProfile(f.profile().hunterId)==replacement,"The observation owner never rewrites native identity/storage");
            }PowerCombat.clear(actor);
        }h.succeed();
    }
}
