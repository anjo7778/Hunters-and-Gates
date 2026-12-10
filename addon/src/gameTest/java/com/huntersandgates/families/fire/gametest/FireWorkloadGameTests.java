package com.huntersandgates.families.fire.gametest;

import com.huntersandgates.families.fire.PowerFieldEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.integration.NativeHunterAccess;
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

/** Actual ordinary Mage domains on the native scheduler. Former Firestorm/
 * Primordial warning cells, warmth and upkeep are retired and are explicitly
 * refused. No old controller performance or gameplay acceptance is claimed.
 * Original crowded workload and observation windows/deadlines remain. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class FireWorkloadGameTests {
    private static FamilyTestFixture prepare(GameTestHelper h){
        var fixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);
        try{
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(fixture.player,net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE),"Actual ordinary Mage fixture");
            fixture.state().Level=1;fixture.state().prevLevel=1;fixture.state().Intelligence=100;
            fixture.player.setData(PowerProfiles.FAMILY,"1:fire");fixture.player.setData(PowerProfiles.PROGRESSION,archive());
            PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);
            net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);return fixture;
        }catch(RuntimeException|Error failure){try{fixture.close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}throw failure;}
    }
    private static net.minecraft.nbt.CompoundTag archive(){return PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("fire").progress("fire",FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.TRANSCENDENT,Set.of())));}
    private static void preserved(GameTestHelper h,FamilyTestFixture f){h.assertTrue(
            archive().equals(f.player.getData(PowerProfiles.PROGRESSION))&&f.player.getData(PowerProfiles.FAMILY).equals("1:fire")
                    &&PowerProgression.get(f.player).isEmpty(),"Scheduled actual class combat preserves the complete Transcendent old record without a live family owner");}
    private static void denyRetired(GameTestHelper h,FamilyTestFixture f,String id){
        var retired=PowerAbilities.byId(id);NativeHunterAccess.learn(f.player,retired.name());
        var before=f.state().serializeNBT(f.player.registryAccess()).copy();int active=PowerRuntime.activeCount(f.player);
        HunterAbilityRegistry.cast(f.player,retired.name());
        h.assertTrue(f.state().serializeNBT(f.player.registryAccess()).equals(before)&&PowerRuntime.activeCount(f.player)==active
                        &&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id)
                        &&h.getLevel().getEntitiesOfClass(PowerFieldEntity.class,f.player.getBoundingBox().inflate(32),field->field.ownedBy(f.player)).isEmpty(),
                "Copied Transcendent research cannot create a retired field, cell accounting, payment or upkeep: "+id);
        NativeHunterAccess.forget(f.player,retired.name());preserved(h,f);
    }
    private static void cast(GameTestHelper h,FamilyTestFixture f,String id){
        double before=HunterMana.current(f.player);HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());
        h.assertTrue(HunterMana.current(f.player)==before-HunterMana.cost(f.player,PowerAbilities.byId(id).cost())
                        &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),"The real ordinary Mage pays exactly once for "+id);
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=220,batch="class_job_fireworkloadgametests_b6340901e478")
    public static void crowdedNativeMageDomainKeepsItsActualEightTargetPulseBoundAndNaturallyExpires(GameTestHelper h){
        var fixture=prepare(h);var targets=new ArrayList<LivingEntity>();
        for(int i=0;i<24;i++){var target=FamilyTestFixture.enemy(h);target.setPos(fixture.player.position().add((i%6-2.5)*.75,0,3.75+(i/6)*.75));targets.add(target);}
        var pulses=new HashMap<Long,Integer>();Consumer<LivingDamageEvent.Post> observe=event->{
            if(targets.contains(event.getEntity())&&event.getSource().getEntity()==fixture.player&&event.getNewDamage()>0)pulses.merge(h.getLevel().getGameTime(),1,Integer::sum);
        };
        denyRetired(h,fixture,"fire_controlled_firestorm");cast(h,fixture,"fire_2");double paid=HunterMana.current(fixture.player);
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,observe);
        h.runAfterDelay(27,()->{try{
            h.assertTrue(PowerRuntime.activeCount(fixture.player)==1&&PowerCombat.activeConstructs(fixture.player)==0,"Twenty-four real hostiles use one native class domain and no retired multi-cell controller");
        }catch(RuntimeException|Error failure){NeoForge.EVENT_BUS.unregister(observe);targets.forEach(LivingEntity::discard);fixture.close();throw failure;}});
        h.runAfterDelay(35,()->{try{
            h.assertTrue(!pulses.isEmpty()&&pulses.values().stream().allMatch(count->count>0&&count<=8)
                            &&targets.stream().anyMatch(target->target.getHealth()<target.getMaxHealth()),"Actual scheduled useful Mage pulses never exceed their authored eight-target bound");
            h.assertTrue(HunterMana.current(fixture.player)==paid,"Crowded native domain scans cannot multiply payments or invent retired upkeep");preserved(h,fixture);
        }catch(RuntimeException|Error failure){NeoForge.EVENT_BUS.unregister(observe);targets.forEach(LivingEntity::discard);fixture.close();throw failure;}});
        h.runAfterDelay(180,()->{try(fixture){
            h.assertTrue(PowerRuntime.activeCount(fixture.player)==0&&PowerCombat.activeConstructs(fixture.player)==0,"The actual class domain naturally expires through the real native scheduler");
            h.assertTrue(h.getBlockState(new net.minecraft.core.BlockPos(8,2,13)).isAir(),"Native Mage spellwork places no terrain fire");preserved(h,fixture);h.succeed();
        }finally{NeoForge.EVENT_BUS.unregister(observe);targets.forEach(LivingEntity::discard);}});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=110,batch="class_job_fireworkloadgametests_756f1eb1e67a")
    public static void overlappingNativeMageDomainsKeepRecoveryAndControlOwnershipOnRealTicks(GameTestHelper h){
        var fixture=prepare(h);var target=FamilyTestFixture.enemy(h);target.setPos(fixture.player.position().add(0,0,3.5));
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);
        denyRetired(h,fixture,"fire_crown_of_embers");denyRetired(h,fixture,"fire_controlled_firestorm");
        cast(h,fixture,"fire_2");cast(h,fixture,"ice_2");double paid=HunterMana.current(fixture.player);
        var times=new ArrayList<Long>();boolean[] rooted={false};
        Consumer<LivingDamageEvent.Post> observe=event->{if(event.getEntity()==target&&event.getSource().getEntity()==fixture.player&&event.getNewDamage()>0)times.add(h.getLevel().getGameTime());};
        NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,observe);
        h.onEachTick(()->{if(!target.isRemoved())rooted[0]|=PowerOperations.controlled(target,"root");});
        h.runAfterDelay(78,()->{try(fixture){
            h.assertTrue(PowerRuntime.activeCount(fixture.player)==2&&PowerCombat.activeConstructs(fixture.player)==0,"The two actual Mage spells retain two bounded native domains and no retired column allocations");
            h.assertTrue(times.size()>=3&&target.getHealth()<500&&rooted[0],"Real fire damage and separately owned Frozen Ground control both reach the hostile");
            for(int i=1;i<times.size();i++)h.assertTrue(times.get(i)-times.get(i-1)>=10,"Overlapping native spells cannot bypass the native ten-tick victim recovery window: "+times);
            h.assertTrue(HunterMana.current(fixture.player)==paid,"Overlapping actual class domains introduce no retired sustain charge");preserved(h,fixture);
            PowerCombat.clear(fixture.player);h.assertTrue(PowerRuntime.activeCount(fixture.player)==0&&!PowerOperations.controlled(target,"root"),"Native owner cleanup ends both actual spell sources and their control leases");h.succeed();
        }finally{NeoForge.EVENT_BUS.unregister(observe);target.discard();}});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=145,batch="class_job_fireworkloadgametests_4174d0e2e857")
    public static void nativeMageDomainsNeverReviveRetiredPrimordialUpkeepAcrossRealOccupiedWindows(GameTestHelper h){
        var fixture=prepare(h);var target=FamilyTestFixture.enemy(h);target.setPos(fixture.player.position().add(0,0,12));
        denyRetired(h,fixture,"fire_primordial_flame");cast(h,fixture,"fire_2");double paid=HunterMana.current(fixture.player);
        h.runAfterDelay(45,()->{try{
            h.assertTrue(target.getHealth()==target.getMaxHealth()&&HunterMana.current(fixture.player)==paid,"Out-of-range native pulses cause neither fabricated damage nor retired sustain payment");
            target.setPos(fixture.player.position().add(0,0,3.5));
        }catch(RuntimeException|Error failure){target.discard();fixture.close();throw failure;}});
        h.runAfterDelay(85,()->{try{
            h.assertTrue(target.getHealth()<target.getMaxHealth()&&HunterMana.current(fixture.player)==paid,"An actual occupied native Mage pulse damages the hostile without charging a retired Primordial upkeep owner");
            preserved(h,fixture);target.setPos(fixture.player.position().add(0,0,12));
        }catch(RuntimeException|Error failure){target.discard();fixture.close();throw failure;}});
        h.runAfterDelay(125,()->{try(fixture){
            h.assertTrue(PowerRuntime.activeCount(fixture.player)==0&&HunterMana.current(fixture.player)==paid,"Original occupied/empty observation windows finish with natural class-domain expiry and no extra payment or refund");
            preserved(h,fixture);h.succeed();
        }finally{target.discard();}});
    }
}
