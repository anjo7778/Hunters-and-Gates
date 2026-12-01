package com.huntersandgates.test;
import com.huntersandgates.families.water.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
import com.huntersandgates.society.*;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyFundedAdmissionGameTests {
    @GameTest(template="empty",timeoutTicks=80)
    public static void nativeFullFatigueDebitPrecedesActivationAndCadenceCommit(GameTestHelper h){
        try(var f=NativeSocietyCombatGameTests.fixture(h,PowerFamily.fromId("water").orElseThrow())){
            var ability=PowerCatalog.get().abilities().get(FundedControllerGameTests.NORMAL);FundedFixtureController[] field={null};boolean[] denied={false};long used=f.profile().combatSkillsUsed;
            Consumer<EntityJoinLevelEvent> inspect=e->{if(e.getEntity()instanceof FundedFixtureController c&&c.ownedBy(f.hunter())){field[0]=c;c.tick();denied[0]=c.pendingDenied()&&!c.renderAdmitted()&&!c.shouldRenderAtSqrDistance(1)&&f.profile().combatFatigue==0;}};
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,inspect);try{h.assertTrue(NativeSocietyPowerBridge.tryCast(f.hunter(),ability),"Real native funded operation commits");}finally{NeoForge.EVENT_BUS.unregister(inspect);}
            h.assertTrue(denied[0]&&field[0].fundedActive()&&field[0].renderAdmitted()&&field[0].shouldRenderAtSqrDistance(1)&&f.profile().combatFatigue>0&&f.profile().combatSkillsUsed==used+1
                    &&!NativePowerStorage.state(f.hunter()).orElseThrow().ready(ability.id(),f.hunter().getServer().overworld().getGameTime()),"One real complete fatigue/cadence/counter commit funds and presents the exact controller");PowerCombat.clear(f.hunter());
            h.assertTrue(!field[0].renderAdmitted(),"Retirement revokes native funded presentation before cleanup");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=80)
    public static void changedNativeFatigueCannotBecomeAPartialCappedFundedActivation(GameTestHelper h){
        try(var f=NativeSocietyCombatGameTests.fixture(h,PowerFamily.fromId("water").orElseThrow())){
            var ability=PowerCatalog.get().abilities().get(FundedControllerGameTests.NORMAL);long used=f.profile().combatSkillsUsed;var before=NativePowerStorage.state(f.hunter()).orElseThrow();
            Consumer<EntityJoinLevelEvent> race=e->{if(e.getEntity()instanceof FundedFixtureController c&&c.ownedBy(f.hunter())){
                f.hunter().getPersistentData().putInt(HunterCombatAIManager.TAG_FATIGUE,99);f.profile().combatFatigue=99;
            }};
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,race);try{NativeSocietyPowerBridge.tryCast(f.hunter(),ability);}finally{NeoForge.EVENT_BUS.unregister(race);}
            h.assertTrue(f.profile().combatFatigue==99&&f.profile().combatSkillsUsed==used&&NativePowerStorage.state(f.hunter()).orElseThrow().equals(before)
                    &&PowerCombat.activeConstructs(f.hunter())==0,"Fresh full-cost check denies capped partial activation, with no added debit or fabricated cadence/counters");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=80)
    public static void lateNativeReserveVetoRetainsActualDebitWithoutInventingCadence(GameTestHelper h){
        try(var f=NativeSocietyCombatGameTests.fixture(h,PowerFamily.fromId("water").orElseThrow())){
            var ability=PowerCatalog.get().abilities().get(FundedControllerGameTests.RESERVE);f.hunter().getPersistentData().putInt(HunterCombatAIManager.TAG_FATIGUE,80);f.profile().combatFatigue=80;
            long used=f.profile().combatSkillsUsed;var before=NativePowerStorage.state(f.hunter()).orElseThrow();
            NativeSocietyPowerBridge.tryCast(f.hunter(),ability);
            h.assertTrue(f.profile().combatFatigue>80&&f.profile().combatSkillsUsed==used&&NativePowerStorage.state(f.hunter()).orElseThrow().equals(before)
                    &&PowerCombat.activeConstructs(f.hunter())==0,"Post-debit native reserve veto preserves real fatigue, retires pending and does not commit a fake cooldown");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=80)
    public static void replacementNativeProfileCannotActivateTheOriginalPendingToken(GameTestHelper h){
        try(var f=NativeSocietyCombatGameTests.fixture(h,PowerFamily.fromId("water").orElseThrow())){
            var ability=PowerCatalog.get().abilities().get(FundedControllerGameTests.NORMAL);boolean[] replaced={false};
            var replacement=new com.nexshey.huntersociety.data.SocietyHunterProfile(f.profile().hunterId,null,"HG funded replacement fixture","E","Fighter");
            Consumer<EntityJoinLevelEvent> race=e->{if(!replaced[0]&&e.getEntity()instanceof FundedFixtureController c&&c.ownedBy(f.hunter())){
                replaced[0]=true;f.data().allHunterProfiles().remove(f.profile());f.data().putHunterProfile(replacement);
            }};
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,race);try{NativeSocietyPowerBridge.tryCast(f.hunter(),ability);}finally{NeoForge.EVENT_BUS.unregister(race);}
            h.assertTrue(replaced[0]&&f.profile().combatSkillsUsed==0&&replacement.combatSkillsUsed==0&&replacement.combatFatigue==0
                    &&PowerCombat.activeConstructs(f.hunter())==0,"A replaced registered native holder aborts the old token without charging, activating or recreating that holder");
        }h.succeed();
    }
}
