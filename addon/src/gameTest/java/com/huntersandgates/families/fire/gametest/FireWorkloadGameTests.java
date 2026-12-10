package com.huntersandgates.families.fire.gametest;

import com.huntersandgates.families.fire.PowerFieldEntity;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real scheduler acceptance for the preserved Fire fields; no manual controller ticks. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class FireWorkloadGameTests {
    private static FamilyTestFixture prepare(GameTestHelper h){
        var fixture=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("fire").orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow();var old=portfolio.families().get("fire");
        h.assertTrue(PowerProgression.updatePlayer(fixture.player,portfolio.revision(),
                portfolio.progress("fire",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()))),
                "Seed only the separate signature workload fixture, not earned progression");
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);
        net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);return fixture;
    }
    private static PowerFieldEntity cast(GameTestHelper h,FamilyTestFixture fixture,String id){
        double mana=HunterMana.current(fixture.player);HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
        var fields=h.getLevel().getEntitiesOfClass(PowerFieldEntity.class,fixture.player.getBoundingBox().inflate(32),
                field->field.ownedBy(fixture.player)&&field.sourceAbility().equals(id));
        h.assertTrue(fields.size()==1&&HunterMana.current(fixture.player)==mana-HunterMana.cost(fixture.player,PowerAbilities.byId(id).cost())
                &&AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),"One native payment and cooldown admit the entire field: "+id);
        return fields.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=220,batch="class_job_fireworkloadgametests_b6340901e478")
    public static void aCrowdedFirestormKeepsOneControllerAndBoundedPulsesThroughNaturalExpiry(GameTestHelper h){
        var fixture=prepare(h);var targets=new ArrayList<LivingEntity>();
        for(int i=0;i<24;i++){
            // Keep ordinary entity collision enabled. The workload uses twenty-four
            // separate bodies, rather than overlapping them into a repulsion burst.
            var target=FamilyTestFixture.enemy(h);target.setPos(fixture.player.position().add((i%6-2.5)*.75,0,3.75+(i/6)*.75));targets.add(target);
        }
        var field=cast(h,fixture,"fire_controlled_firestorm");double paidMana=HunterMana.current(fixture.player);
        h.assertTrue(field.cells().size()==9&&PowerCombat.activeConstructs(fixture.player)==1,"Nine storm cells share one ticking entity among twenty-four real hostiles");
        h.runAfterDelay(27,()->h.assertTrue(targets.stream().allMatch(t->t.getHealth()==t.getMaxHealth()),"The crowd cannot shorten the thirty-tick warning"));
        h.runAfterDelay(35,()->{
            h.assertTrue(targets.stream().filter(t->t.getHealth()<t.getMaxHealth()).count()==16,
                    "The first actual pulse damages sixteen eligible bodies, rather than multiplying a target scan per cell; affected="
                            +targets.stream().filter(t->t.getHealth()<t.getMaxHealth()).count()+"; pulses="+field.pulses()+"; cells="+field.cells().size()
                            +"; bodies="+targets.stream().map(t->t.getHealth()+"/"+t.getMaxHealth()+"@"+t.position().subtract(fixture.player.position())).toList());
            h.assertTrue(field.pulses()==1&&PowerCombat.activeConstructs(fixture.player)==1&&HunterMana.current(fixture.player)==paidMana,
                    "One useful pulse and one controller do not create per-cell upkeep or extra native payments");
        });
        h.runAfterDelay(180,()->{try(fixture){
            h.assertTrue(field.isRemoved()&&PowerCombat.activeConstructs(fixture.player)==0,"The scheduler naturally expires every storm cell and its owner accounting");
            h.assertTrue(field.pulses()>0&&field.pulses()<=8,"The entire live storm cannot exceed eight useful pulses; native knockback may remove occupants earlier");
            h.assertTrue(h.getBlockState(new net.minecraft.core.BlockPos(8,2,13)).isAir(),"A crowded storm still places no terrain fire");
            targets.forEach(LivingEntity::discard);PowerCombat.clear(fixture.player);h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=110,batch="class_job_fireworkloadgametests_756f1eb1e67a")
    public static void overlappingSignaturesShareActualVictimExposureAcrossRealServerTicks(GameTestHelper h){
        var fixture=prepare(h);var target=FamilyTestFixture.enemy(h);target.setPos(fixture.player.position().add(0,0,3.5));
        var crown=cast(h,fixture,"fire_crown_of_embers");var storm=cast(h,fixture,"fire_controlled_firestorm");
        var times=new ArrayList<Long>();Consumer<LivingDamageEvent.Post> observe=event->{
            if(event.getEntity()==target&&event.getSource().getEntity()==fixture.player&&event.getNewDamage()>0)times.add(h.getLevel().getGameTime());
        };
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,observe);
        h.runAfterDelay(78,()->{try(fixture){
            NeoForge.EVENT_BUS.unregister(observe);
            h.assertTrue(crown.cells().size()+storm.cells().size()==17&&PowerCombat.activeConstructs(fixture.player)==2,
                    "Seventeen overlapping columns remain two authored controllers");
            h.assertTrue(crown.pulses()>0&&storm.pulses()>0&&times.size()>=3,"Both signatures actually pulse while native damage settles on their common victim");
            for(int i=1;i<times.size();i++)h.assertTrue(times.get(i)-times.get(i-1)>=10,
                    "Different Fire sources cannot bypass the shared ten-tick victim exposure window: "+times);
            PowerCombat.clear(fixture.player);h.assertTrue(crown.isRemoved()&&storm.isRemoved()&&PowerCombat.activeConstructs(fixture.player)==0,
                    "One owner cleanup retires both signatures and their cell accounting");
            target.discard();h.succeed();
        }finally{NeoForge.EVENT_BUS.unregister(observe);}});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=145,batch="class_job_fireworkloadgametests_4174d0e2e857")
    public static void primordialUpkeepChargesOnlyUsefulRealPulsesWithoutRefills(GameTestHelper h){
        var fixture=prepare(h);var target=FamilyTestFixture.enemy(h);target.setPos(fixture.player.position().add(0,0,12));
        var field=cast(h,fixture,"fire_primordial_flame");double paidMana=HunterMana.current(fixture.player);
        int upkeep=HunterMana.cost(fixture.player,net.solocraft.api.AbilityCost.NOMINAL);int[] useful={0};
        h.runAfterDelay(45,()->{
            h.assertTrue(field.pulses()==0&&HunterMana.current(fixture.player)==paidMana,"Two empty real scheduled pulses spend no sustain mana");
            target.setPos(fixture.player.position().add(0,0,3.5));
        });
        h.runAfterDelay(85,()->{
            useful[0]=field.pulses();
            h.assertTrue(useful[0]>0&&useful[0]<=2&&target.getHealth()<target.getMaxHealth()&&HunterMana.current(fixture.player)==paidMana-useful[0]*upkeep,
                    "Each useful scheduled pulse spends one native upkeep cost; actual knockback can remove its occupant before the next pulse; pulses="+field.pulses()
                            +"; mana="+HunterMana.current(fixture.player)+"; paid="+paidMana+"; upkeep="+upkeep+"; HP="+target.getHealth()
                            +"; age="+field.cells().getFirst().age()+"; target="+target.position().subtract(fixture.player.position()));
            target.setPos(fixture.player.position().add(0,0,12));
        });
        h.runAfterDelay(125,()->{try(fixture){
            h.assertTrue(field.pulses()==useful[0]&&HunterMana.current(fixture.player)==paidMana-useful[0]*upkeep,
                    "Removing the actual occupant stops further upkeep without replacing or refunding native mana");
            PowerCombat.clear(fixture.player);target.discard();h.succeed();
        }});
    }
}
