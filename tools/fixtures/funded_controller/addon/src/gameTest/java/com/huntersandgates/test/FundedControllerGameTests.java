package com.huntersandgates.test;

import com.huntersandgates.families.water.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Install only with the disposable canonical provider. Never fabricates a native receipt or payment. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class FundedControllerGameTests {
    static final String NORMAL="water_funded_fixture",RESERVE="water_funded_reserve_fixture";
    static TestHunters prepare(GameTestHelper h){var f=FormationGameTests.prepare(h,PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(f.player,PowerFamily.fromId("water").orElseThrow());PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);return f;}
    static void cast(TestHunters f,String id){HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void dormantJoinAndRootExecutionCannotMutateBeforeOneNativePayment(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);float hp=target.getHealth();double mana=HunterMana.current(f.player);FundedFixtureController[] field={null};boolean[] denied={false},reentered={false};
            Consumer<EntityJoinLevelEvent> inspect=e->{if(e.getEntity()instanceof FundedFixtureController c&&c.ownedBy(f.player)){
                field[0]=c;c.tick();denied[0]=c.pendingFunding()&&c.pendingDenied()&&!c.renderAdmitted()&&!c.shouldRenderAtSqrDistance(1)
                        &&PowerCombat.activeConstructs(f.player)==1&&target.getHealth()==hp&&HunterMana.current(f.player)==mana;
                if(!reentered[0]){reentered[0]=true;cast(f,NORMAL);}
            }};
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,inspect);try{cast(f,NORMAL);}finally{NeoForge.EVENT_BUS.unregister(inspect);}
            h.assertTrue(denied[0]&&field[0]!=null&&field[0].fundedActive()&&field[0].leaseValid()&&field[0].renderAdmitted()&&field[0].shouldRenderAtSqrDistance(1),"A counted dormant source blocks render/helpers/raw leases/tick and nested admission; actual payment admits its exact presentation");
            h.assertTrue(HunterMana.current(f.player)==mana-HunterMana.cost(f.player,AbilityCost.MEDIUM)&&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",NORMAL),"Exactly one real native initial payment/cooldown committed");
            h.assertTrue(!field[0].root.valid()&&!field[0].root.lease().valid(f.player),"The retained root execution never becomes an active controller lease");
            field[0].tick();h.assertTrue(field[0].hits==1&&target.getHealth()<hp,"The active scoped source performs a real native hit");
            field[0].discard();float after=target.getHealth();h.assertTrue(!field[0].renderAdmitted()&&!field[0].shouldRenderAtSqrDistance(1)
                    &&!field[0].source.hit(target,1)&&target.getHealth()==after&&PowerCombat.activeConstructs(f.player)==0,"Exact source closure revokes presentation and its held execution");target.discard();
        }
        try(var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            PowerProfiles.assignForTest(f.player,PowerFamily.fromId("earth").orElseThrow());
            var portfolio=PowerProgression.get(f.player).orElseThrow();var old=portfolio.families().get("earth");
            var next=portfolio.progress("earth",old.preserveLegacy(PowerMastery.MASTER,old.legacyAbilities()));
            if(!next.equals(portfolio))h.assertTrue(PowerProgression.updatePlayer(f.player,portfolio.revision(),next),"Seed ordinary Earth fixture mastery only");
            PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);var target=FormationGameTests.enemy(h);
            cast(f,"earth_fault_line");
            var fields=h.getLevel().getEntitiesOfClass(com.huntersandgates.families.earth.FaultField.class,f.player.getBoundingBox().inflate(20),c->c.ownedBy(f.player));
            h.assertTrue(fields.size()==1&&fields.getFirst().renderAdmitted()&&fields.getFirst().shouldRenderAtSqrDistance(1),"An actual ordinary native controller retains its admitted visibility");
            fields.getFirst().discard();h.assertTrue(!fields.getFirst().renderAdmitted(),"Ordinary retirement clears presentation too");target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void nativeFailedSpendAfterJoinLeavesNoSourceOrOptedInCooldown(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);float hp=target.getHealth();var receipts=new ArrayList<NativeCastCommits.Receipt>();boolean[] drained={false};FundedFixtureController[] field={null};
            Consumer<EntityJoinLevelEvent> drain=e->{if(e.getEntity()instanceof FundedFixtureController c&&c.ownedBy(f.player)){
                field[0]=c;drained[0]=HunterMana.spend(f.player,(int)HunterMana.current(f.player));
            }};
            try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
                NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,drain);try{cast(f,NORMAL);}finally{NeoForge.EVENT_BUS.unregister(drain);}
                h.assertTrue(drained[0]&&HunterMana.current(f.player)==0&&PowerCombat.activeConstructs(f.player)==0&&target.getHealth()==hp
                        &&field[0]!=null&&!field[0].renderAdmitted()&&!field[0].shouldRenderAtSqrDistance(1)
                        &&receipts.isEmpty()&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",NORMAL),"Actual failed native funding retires only pending work with no free render/effect or opted-in cooldown");
            }target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void canceledJoinAndJoinSourceRevocationRetireWithoutPayment(GameTestHelper h){
        for(int kind:new int[]{0,1,2,3})try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);double mana=HunterMana.current(f.player);boolean[] seen={false};
            Consumer<EntityJoinLevelEvent> veto=e->{if(e.getEntity()instanceof FundedFixtureController c&&c.ownedBy(f.player)){
                seen[0]=true;
                if(kind==0)e.setCanceled(true);else if(kind==1)c.discard();else if(kind==2)PowerCombat.clear(f.player);
                else throw new IllegalStateException("Intentional pending admission failure fixture");
            }};
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,veto);try{cast(f,NORMAL);}finally{NeoForge.EVENT_BUS.unregister(veto);}
            h.assertTrue(seen[0]&&HunterMana.current(f.player)==mana&&PowerCombat.activeConstructs(f.player)==0&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",NORMAL),"Canceled/source-revoked/exceptional pending admission retains existing detach/cleanup and skips native payment/cooldown");target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void realPaymentCanVetoAnAuthoredReserveWithoutRefundOrCooldown(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);int cost=HunterMana.cost(f.player,AbilityCost.NOMINAL);h.assertTrue(cost>0,"Fixture uses a real positive native cost");
            double before=HunterMana.maximum(f.player)*.2+cost*.5;f.state().MP=before;
            cast(f,RESERVE);
            h.assertTrue(HunterMana.current(f.player)==before-cost&&PowerCombat.activeConstructs(f.player)==0
                    &&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",RESERVE)&&target.getHealth()==target.getMaxHealth(),"Fresh post-payment reserve veto keeps the real debit, retires pending and skips only the new cooldown");target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void mixedFundedPathsAreDeniedBeforeEarlierLegacyDamage(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);var canonical=PowerCatalog.get().abilities().get(NORMAL);float hp=target.getHealth();
            var attack=new PowerCatalog.Step(PowerCatalog.Operator.AREA_ATTACK,Map.of("damage",new com.google.gson.JsonPrimitive(5),"radius",new com.google.gson.JsonPrimitive(8)));
            var mixed=new PowerCatalog.Ability(canonical.id(),canonical.family(),canonical.name(),canonical.summary(),canonical.detail(),canonical.color(),canonical.cost(),canonical.cooldown(),canonical.tier(),List.of(attack,canonical.steps().getFirst()),canonical.requiredMastery());
            h.assertTrue(!PowerEngine.execute(f.player,mixed)&&target.getHealth()==hp&&PowerCombat.activeConstructs(f.player)==0,"Funded preflight rejects mixed/forged definitions before any preceding legacy operator executes");target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void nativeUnaffordableRefusalCannotCreateADormantSource(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);f.state().MP=0;cast(f,NORMAL);
            h.assertTrue(HunterMana.current(f.player)==0&&PowerCombat.activeConstructs(f.player)==0
                    &&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",NORMAL),"The original native affordability refusal opens no pending source or cooldown");target.discard();
        }h.succeed();
    }
}
