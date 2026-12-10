package com.huntersandgates.families.ten_shadows.gametest;

import com.huntersandgates.test.FamilyTestFixture;

import com.huntersandgates.entity.PowerSummonEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class CreatureSummonGameTests {
    /** Genuine earlier Evolution job for wolves, ordinary Healer for party support;
     * old Ten Shadows data grants neither source. Fixture qualification is not
     * a job acquisition or natural resource-balance playthrough. */
    private static FamilyTestFixture prepare(GameTestHelper h,boolean wolves){
        var fixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);
        try{
            if(wolves)fixture.qualifyNativeJob(h,com.huntersandgates.monarch.MonarchTechniques.EVOLUTION_MANIFESTATION);
            else {h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(fixture.player,net.solocraft.api.hunter.HunterClassRegistry.SUPPORT_MAGE),"Actual native Healer fixture");fixture.state().Level=1;fixture.state().prevLevel=1;}
            fixture.player.setData(PowerProfiles.FAMILY,"1:ten_shadows");fixture.player.setData(PowerProfiles.PROGRESSION,archive());
            PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);assertArchive(h,fixture);return fixture;
        }catch(RuntimeException|Error failure){try{fixture.close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}throw failure;}
    }
    private static net.minecraft.nbt.CompoundTag archive(){return PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("ten_shadows"));}
    private static void assertArchive(GameTestHelper h,FamilyTestFixture fixture){h.assertTrue(
            archive().equals(fixture.player.getData(PowerProfiles.PROGRESSION))&&fixture.player.getData(PowerProfiles.FAMILY).equals("1:ten_shadows")
                    &&PowerProgression.get(fixture.player).map(record->!record.owns("ten_shadows")).orElse(true),"Native class/job actions cannot revive or rewrite old Ten Shadows research");}
    private static void denyRetired(GameTestHelper h,FamilyTestFixture fixture,String id){
        var retired=PowerAbilities.byId(id);com.huntersandgates.integration.NativeHunterAccess.learn(fixture.player,retired.name());
        var before=fixture.state().serializeNBT(fixture.player.registryAccess()).copy();HunterAbilityRegistry.cast(fixture.player,retired.name());
        h.assertTrue(fixture.state().serializeNBT(fixture.player.registryAccess()).equals(before)
                        &&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&PowerRuntime.activeCount(fixture.player)==0
                        &&h.getLevel().getEntitiesOfClass(PowerSummonEntity.class,fixture.player.getBoundingBox().inflate(16),pet->pet.ownedBy(fixture.player)).isEmpty(),
                "A copied retired summon cannot create a body, payment or runtime source");
        com.huntersandgates.integration.NativeHunterAccess.forget(fixture.player,retired.name());assertArchive(h,fixture);
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_creaturesummongametests_25610884dbb3")
    public static void earnedEvolutionWolvesDealAttributedDamageAndLeaveNoPersistentPetsOrDrops(GameTestHelper h){
        var fixture=prepare(h,true);var actor=fixture.player;var target=FamilyTestFixture.enemy(h);double mana=HunterMana.current(actor);
        denyRetired(h,fixture,"ten_shadows_1");HunterAbilityRegistry.cast(actor,PowerAbilities.byId("beast_summoning_1").name());
        var pack=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Wolf.class,actor.getBoundingBox().inflate(16),pet->actor.getUUID().equals(pet.getOwnerUUID())&&pet.getPersistentData().getBoolean("huntersgates_temporary_summon"));
        h.assertTrue(pack.size()==3&&pack.stream().allMatch(pet->pet.isTame()&&pet.getPersistentData().getString("huntersgates_summoner").equals(actor.getUUID().toString()))
                        &&HunterMana.current(actor)==mana-HunterMana.cost(actor,PowerAbilities.byId("beast_summoning_1").cost())
                        &&AbilityCooldowns.isOnCooldown(actor,"huntersgates","beast_summoning_1"),
                "The earned Evolution class source creates exactly its three actual temporary wolves for one native payment");
        h.runAfterDelay(35,()->{try(fixture){
            h.assertTrue(target.getHealth()<target.getMaxHealth()&&target.getLastHurtByMob()==actor,
                    "The bounded controller moves its actual creatures and attributes useful combat damage to their existing Hunter");
            h.assertTrue(pack.stream().allMatch(p->actor.getUUID().equals(p.getOwnerUUID())&&!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(actor,p)),"Summons remain protected from their own Hunter");
            var defeated=pack.getFirst();defeated.hurt(defeated.damageSources().genericKill(),10000);
            h.assertTrue(defeated.isRemoved()&&h.getLevel().getEntitiesOfClass(ItemEntity.class,defeated.getBoundingBox().inflate(2)).isEmpty(),"Defeated actual leased wolves disappear before reward/drop payouts");
            assertArchive(h,fixture);PowerCombat.clear(actor);h.assertTrue(pack.stream().allMatch(p->p.isRemoved()),"Ending the lease removes every summoned body and its runtime controller");target.discard();h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_creaturesummongametests_854102f64bed")
    public static void nativeHealerRestoresTheWoundedPartyWithoutRevivingRetiredDeer(GameTestHelper h){
        var fixture=prepare(h,false);var ally=FamilyTestFixture.awakened(h);var actor=fixture.player;fixture.state().party="deer_support";ally.state().party="deer_support";
        ally.player.setPos(actor.position().add(2,0,0));ally.player.setNoGravity(true);h.getLevel().addNewPlayer(ally.player);for(int i=0;i<61;i++)ally.player.tick();
        actor.setHealth(14);ally.player.setHealth(2);float before=ally.player.getHealth();
        denyRetired(h,fixture,"ten_shadows_round_deer");double mana=HunterMana.current(actor);
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("healing_2").name());
        h.assertTrue(HunterMana.current(actor)==mana-HunterMana.cost(actor,PowerAbilities.byId("healing_2").cost())
                        &&AbilityCooldowns.isOnCooldown(actor,"huntersgates","healing_2"),"The actual ordinary Healer pays once for native Sanctuary");
        h.runAfterDelay(25,()->{try(fixture;ally){
            h.assertTrue(ally.player.getHealth()>before&&PowerRuntime.activeCount(actor)==1,"The actual class support aura recovers the wounded eligible teammate");
            h.assertTrue(h.getLevel().getEntitiesOfClass(PowerSummonEntity.class,actor.getBoundingBox().inflate(16),pet->pet.ownedBy(actor)).isEmpty(),"Actual class support creates no retired stag body or permanent pet");
            assertArchive(h,fixture);
            PowerCombat.clear(actor);h.succeed();
        }});
    }
}
