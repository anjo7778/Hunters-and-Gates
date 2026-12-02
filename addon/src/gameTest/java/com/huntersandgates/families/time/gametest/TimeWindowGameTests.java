package com.huntersandgates.families.time.gametest;

import com.huntersandgates.families.time.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class TimeWindowGameTests {
    private static FamilyTestFixture prepare(GameTestHelper h) {
        var f=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(f.player,PowerFamily.fromId("time").orElseThrow());
        var portfolio=PowerProgression.get(f.player).orElseThrow(); var old=portfolio.families().get("time");
        var next=portfolio.progress("time",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()));
        if(!next.equals(portfolio)) h.assertTrue(PowerProgression.updatePlayer(f.player,portfolio.revision(),next),"Independent fixture mastery is explicit");
        PowerProfiles.ensureAwakening(f.player); f.state().MP=HunterMana.maximum(f.player);
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000); return f;
    }
    private static ChronalWindow cast(GameTestHelper h,FamilyTestFixture f,String id) {
        double mana=HunterMana.current(f.player); HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());
        var fields=h.getLevel().getEntitiesOfClass(ChronalWindow.class,f.player.getBoundingBox().inflate(32),field -> field.ownedBy(f.player));
        h.assertTrue(fields.size()==1 && HunterMana.current(f.player)<mana && AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),"One real native cast pays for one finite temporal window");
        return fields.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=110)
    public static void delayedStrikeWaitsForRealTicksAndDamagesTheOriginalTargetExactlyOnce(GameTestHelper h) {
        var f=prepare(h); var target=FamilyTestFixture.enemy(h); ((Mob)target).setNoAi(true);
        var field=cast(h,f,"time_delayed_strike"); float original=target.getHealth();
        h.runAfterDelay(15,()->h.assertTrue(target.getHealth()==original && field.resolved()==0,"The future interaction does not resolve before its actual local deadline"));
        h.runAfterDelay(45,()-> {
            h.assertTrue(target.getHealth()<original && field.hits()==1 && field.resolved()==1,"The paid canonical source produces one real delayed native hit");
            float settled=target.getHealth();
            h.runAfterDelay(25,()-> { try(f) {
                h.assertTrue(target.getHealth()==settled && field.hits()==1,"Repeated server ticks cannot replay the settled interaction");
                PowerCombat.clear(f.player); target.discard(); h.succeed();
            }});
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90)
    public static void cancellationBeforeTheDeadlinePreventsDamageAndKeepsTheOriginalNativeCost(GameTestHelper h) {
        var f=prepare(h); var target=FamilyTestFixture.enemy(h); var field=cast(h,f,"time_delayed_strike");
        double paid=HunterMana.current(f.player); float health=target.getHealth();
        h.runAfterDelay(15,()->PowerCombat.clear(f.player));
        h.runAfterDelay(50,()-> { try(f) {
            h.assertTrue(field.isRemoved() && field.resolved()==0 && target.getHealth()==health && HunterMana.current(f.player)==paid,
                    "Canceling the actual canonical source closes pending moments without replay, damage or a fabricated refund");
            target.discard(); h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=85)
    public static void aCommittedShortStasisUsesTheNativeAiOwnerWhileTheWorldContinuesTicking(GameTestHelper h) {
        var f=prepare(h); var target=FamilyTestFixture.enemy(h); ((Mob)target).setNoAi(false);
        long start=h.getLevel().getGameTime(); var field=cast(h,f,"time_localized_chronosphere");
        h.runAfterDelay(25,()->h.assertTrue(((Mob)target).isNoAi() && field.controls()==1,
                "An actual scheduled native stasis temporarily owns AI, rather than a proxy clock claiming a freeze"));
        h.runAfterDelay(45,()-> { try(f) {
            h.assertTrue(!((Mob)target).isNoAi() && h.getLevel().getGameTime()>=start+45 && !target.noPhysics,
                    "The shared status expires and restores original AI while normal world time and collision continue");
            PowerCombat.clear(f.player); target.discard(); h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void paidReorderingRetainsTheOriginalWindowAndCannotReopenASpentOrdering(GameTestHelper h) {
        var f=prepare(h); var target=FamilyTestFixture.enemy(h); double initial=HunterMana.current(f.player);
        HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("time_reorder_moment").name());
        h.assertTrue(HunterMana.current(f.player)==initial && !AbilityCooldowns.isOnCooldown(f.player,"huntersgates","time_reorder_moment"),"Missing preparation admits no native reorder payment");
        var field=cast(h,f,"time_temporal_sovereignty"); var id=field.getUUID();
        h.runAfterDelay(30,()-> { try(f) {
            var before=field.scheduled(); double mana=HunterMana.current(f.player);
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("time_reorder_moment").name());
            h.assertTrue(field.getUUID().equals(id) && field.reordered() && HunterMana.current(f.player)<mana && !field.scheduled().equals(before),
                    "One paid native action changes the actual pending order on the original allocation");
            h.assertTrue(field.scheduled().stream().map(TemporalSchedule.Slot::dueTick).toList().equals(before.stream().map(TemporalSchedule.Slot::dueTick).toList()),"Every original local deadline remains settled");
            mana=HunterMana.current(f.player); AbilityCooldowns.clear(f.player,"huntersgates","time_reorder_moment");
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("time_reorder_moment").name());
            h.assertTrue(HunterMana.current(f.player)==mana && !AbilityCooldowns.isOnCooldown(f.player,"huntersgates","time_reorder_moment"),"A consumed reorder cannot replay even after test setup clears its native cooldown");
            PowerCombat.clear(f.player); target.discard(); h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=235)
    public static void breakingTheClockClosesItsOwnStasisLeaseAndEveryPendingMoment(GameTestHelper h) {
        var f=prepare(h); var target=FamilyTestFixture.enemy(h); ((Mob)target).setNoAi(false);
        var field=cast(h,f,"time_temporal_sovereignty"); float health=target.getHealth(); double paid=HunterMana.current(f.player);
        h.runAfterDelay(25,()-> {
            h.assertTrue(field.controls()==1&&((Mob)target).isNoAi(),"The live clock admitted actual native stasis before source revocation"); field.discard();
        });
        h.runAfterDelay(28,()->h.assertTrue(field.isRemoved()&&!field.leaseValid()&&!((Mob)target).isNoAi()
                &&!com.huntersandgates.platform.PowerOperations.controlled(target,"stasis")&&HunterMana.current(f.player)==paid,
                "Closing only this controller invalidates its narrowed native lease, restores owned AI and keeps its original cost"));
        h.runAfterDelay(195,()-> { try(f) {
            h.assertTrue(field.resolved()==1&&field.hits()==0&&target.getHealth()==health,"No pending moment or delayed strike can execute after the clock source closes");
            PowerCombat.clear(f.player); target.discard(); h.succeed();
        }});
    }
}
