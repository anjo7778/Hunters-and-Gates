package com.huntersandgates.families.probability.gametest;

import com.huntersandgates.families.probability.FateLedger;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ProbabilityLedgerGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("probability").orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow(); var previous=portfolio.families().get("probability");
        var next=portfolio.progress("probability",previous.preserveLegacy(PowerMastery.TRANSCENDENT,previous.legacyAbilities()));
        if(!next.equals(portfolio)) helper.assertTrue(PowerProgression.updatePlayer(fixture.player,portfolio.revision(),next),"Explicit independent fixture mastery is prepared");
        PowerProfiles.ensureAwakening(fixture.player); fixture.state().MP=HunterMana.maximum(fixture.player);
        net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000); return fixture;
    }
    private static FateLedger declare(GameTestHelper helper,FamilyTestFixture fixture) {
        double mana=HunterMana.current(fixture.player);
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("probability_causal_ledger").name());
        var fields=helper.getLevel().getEntitiesOfClass(FateLedger.class,fixture.player.getBoundingBox().inflate(24),field -> field.ownedBy(fixture.player));
        helper.assertTrue(fields.size()==1 && HunterMana.current(fixture.player)<mana
                && AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","probability_causal_ledger"),"The native registry pays once for one real declaration window");
        return fields.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void missingDeclarationCannotRollPayOrCreateAnAllocation(GameTestHelper helper) {
        try(var fixture=prepare(helper)) {
            var target=FamilyTestFixture.enemy(helper); double mana=HunterMana.current(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("probability_resolve_outcome").name());
            helper.assertTrue(HunterMana.current(fixture.player)==mana && !AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","probability_resolve_outcome")
                    && PowerCombat.activeConstructs(fixture.player)==0 && target.getHealth()==target.getMaxHealth(),"A missing condition cannot manufacture native damage, payment, cooldown or a lucky window");
            target.discard();
        } helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void oneRealPaidDrawConsumesItsDeclarationAndCannotBeRerolledAfterSuccessOrFailure(GameTestHelper helper) {
        var fixture=prepare(helper); var target=FamilyTestFixture.enemy(helper); ((Mob)target).setNoAi(true);
        var field=declare(helper,fixture); var allocation=field.getUUID(); float health=target.getHealth();
        helper.runAfterDelay(30,()-> { try(fixture) {
            helper.assertTrue(field.pending(target.getUUID()) && field.attempts()==0,"No probability draw occurs while a manual declaration merely waits");
            double mana=HunterMana.current(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("probability_resolve_outcome").name());
            helper.assertTrue(field.attempts()==1 && field.getUUID().equals(allocation) && HunterMana.current(fixture.player)<mana
                    && AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","probability_resolve_outcome"),"The actual native dependent cast pays separately and draws exactly once");
            helper.assertTrue(field.resolutions().getFirst().target().equals(target.getUUID()) && !field.pending(target.getUUID())
                    && (field.confirmedHits()==0 || target.getHealth()<health),"A real target is consumed, and only an actual native health delta can count as a confirmed success");
            mana=HunterMana.current(fixture.player);
            // Explicit negative fixture setup defeats the cooldown so the consumed condition must independently deny replay.
            AbilityCooldowns.clear(fixture.player,"huntersgates","probability_resolve_outcome");
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("probability_resolve_outcome").name());
            helper.assertTrue(field.attempts()==1 && HunterMana.current(fixture.player)==mana
                    && !AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","probability_resolve_outcome"),"Neither a failed roll nor a winning roll can be retried on the same declaration");
            helper.assertTrue(!field.save(new CompoundTag()),"A transient chance window cannot persist a bank of successes into a save");
            PowerCombat.clear(fixture.player); helper.assertTrue(field.isRemoved(),"Common source cleanup closes the entire ledger");
            target.discard(); helper.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void canceledPaidPreparationCannotAuthorizeANewResolutionOrRefundItsCost(GameTestHelper helper) {
        var fixture=prepare(helper); var target=FamilyTestFixture.enemy(helper); var field=declare(helper,fixture);
        double paid=HunterMana.current(fixture.player); PowerCombat.clear(fixture.player);
        helper.runAfterDelay(25,()-> { try(fixture) {
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("probability_resolve_outcome").name());
            helper.assertTrue(field.isRemoved() && field.attempts()==0 && HunterMana.current(fixture.player)==paid
                    && !AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","probability_resolve_outcome"),"Source cancellation removes every pending condition, keeps its original cost and denies a fresh action");
            target.discard(); helper.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=125)
    public static void threeRealOpponentsShareOneSuccessAndCannotMultiplyOneDeclaredWindow(GameTestHelper helper) {
        var fixture=prepare(helper); var targets=new java.util.ArrayList<net.minecraft.world.entity.LivingEntity>();
        for(int x:new int[]{8,6,10}) {
            var target=helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK,new net.minecraft.core.BlockPos(x,2,14));
            target.setNoAi(true); target.setNoGravity(true);
            target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); target.setHealth(1000); targets.add(target);
        }
        double mana=HunterMana.current(fixture.player);
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("probability_field_of_possibilities").name());
        var fields=helper.getLevel().getEntitiesOfClass(FateLedger.class,fixture.player.getBoundingBox().inflate(24),field -> field.ownedBy(fixture.player));
        helper.assertTrue(fields.size()==1 && fields.getFirst().declaredTargets().size()==3 && HunterMana.current(fixture.player)<mana,
                "The real paid signature declares three distinct native opponents on one allocation");
        var field=fields.getFirst();
        helper.runAfterDelay(85,()-> { try(fixture) {
            long damaged=targets.stream().filter(target -> target.getHealth()<1000).count();
            helper.assertTrue(field.attempts()>=1 && field.attempts()<=3 && field.settled()
                    && field.resolutions().stream().map(value -> value.target()).distinct().count()==field.attempts()
                    && field.resolutions().stream().filter(value -> value.success()).count()<=1,
                    "Three actual combat declarations preserve one finite success allocation and one roll per opponent");
            helper.assertTrue(damaged==field.confirmedHits() && damaged<=1
                    && field.declaredTargets().stream().noneMatch(field::pending),
                    "Native health deltas confirm at most one winner, and every alternative is consumed or forfeited");
            PowerCombat.clear(fixture.player); targets.forEach(net.minecraft.world.entity.Entity::discard); helper.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=55)
    public static void unluckyOpeningCueRequiresTheActualOwnedNativeEffectAndKeepsSharedCleanup(GameTestHelper helper) {
        var fixture=prepare(helper); var target=FamilyTestFixture.enemy(helper);
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("probability_unlucky_opening").name());
        helper.runAfterDelay(3,()-> { try(fixture) {
            var effects=helper.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerEffectEntity.class,
                    fixture.player.getBoundingBox().inflate(20),effect -> effect.ownedBy(fixture.player)
                            && effect.sourceAbility().equals("probability_unlucky_opening"));
            helper.assertTrue(target.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS) && effects.size()==1,
                    "A real native weakness admission creates one actual source-attributed production cue");
            PowerCombat.clear(fixture.player);
            helper.assertTrue(!target.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)
                    && effects.getFirst().isRemoved(),"Shared source cleanup owns both the debuff and its presentation");
            target.discard(); helper.succeed();
        }});
    }
    private static final class WeaknessVetoHusk extends net.minecraft.world.entity.monster.Husk {
        WeaknessVetoHusk(net.minecraft.server.level.ServerLevel level) { super(net.minecraft.world.entity.EntityType.HUSK,level); }
        @Override public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
            return !effect.getEffect().equals(net.minecraft.world.effect.MobEffects.WEAKNESS) && super.canBeAffected(effect);
        }
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=55)
    public static void nativeDebuffVetoCannotCreateAPaidOrFakeSuccessfulCue(GameTestHelper helper) {
        var fixture=prepare(helper); var target=new WeaknessVetoHusk(helper.getLevel());
        target.setNoAi(true); target.setNoGravity(true); target.setPos(fixture.player.position().add(0,0,6)); helper.getLevel().addFreshEntity(target);
        double mana=HunterMana.current(fixture.player);
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("probability_unlucky_opening").name());
        helper.runAfterDelay(3,()-> { try(fixture) {
            helper.assertTrue(!target.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS) && HunterMana.current(fixture.player)==mana
                    && !AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","probability_unlucky_opening")
                    && helper.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerEffectEntity.class,fixture.player.getBoundingBox().inflate(20),
                        effect -> effect.ownedBy(fixture.player) && effect.sourceAbility().equals("probability_unlucky_opening")).isEmpty(),
                    "A native-vetoed status produces no payment, cooldown, status mutation or fabricated success visual");
            target.discard(); helper.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=55)
    public static void aNativeFailedSpendAfterActualStatusAdmissionCannotDisplayAPaidSuccess(GameTestHelper helper) {
        var fixture=prepare(helper);var target=FamilyTestFixture.enemy(helper);boolean[] drained={false};
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.MobEffectEvent.Added> drain=event->{
            if(event.getEntity()==target&&event.getEffectSource()==fixture.player
                    &&event.getEffectInstance().getEffect().equals(net.minecraft.world.effect.MobEffects.WEAKNESS)) {
                drained[0]=true;fixture.state().MP=0;
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Added.class,drain);
        try {HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("probability_unlucky_opening").name());}
        finally {net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(drain);}
        helper.runAfterDelay(3,()-> {try(fixture) {
            helper.assertTrue(drained[0]&&HunterMana.current(fixture.player)==0
                    &&AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","probability_unlucky_opening"),
                    "An actual native status callback drains the fixture resource before the original failed spend; native cooldown behavior is preserved");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerEffectEntity.class,
                    fixture.player.getBoundingBox().inflate(20),effect->effect.ownedBy(fixture.player)
                            &&effect.sourceAbility().equals("probability_unlucky_opening")).isEmpty(),
                    "A failed native payment cannot publish the committed-status presentation cue; this does not claim to repair the shared unpaid gameplay admission gap");
            PowerCombat.clear(fixture.player);target.discard();helper.succeed();
        }});
    }
}
