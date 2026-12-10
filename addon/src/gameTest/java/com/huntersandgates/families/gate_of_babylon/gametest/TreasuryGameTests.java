package com.huntersandgates.families.gate_of_babylon.gametest;

import com.google.gson.JsonPrimitive;
import com.huntersandgates.families.gate_of_babylon.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.FamilyModules;
import com.huntersandgates.platform.extensions.FamilyConstructs;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class TreasuryGameTests {
    private static final String PREFIX="gate_of_babylon_";
    private static FamilyTestFixture prepare(GameTestHelper helper){
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("gate_of_babylon").orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow();var prior=portfolio.families().get("gate_of_babylon");
        var next=portfolio.progress("gate_of_babylon",prior.preserveLegacy(PowerMastery.TRANSCENDENT,prior.legacyAbilities()));
        if(!next.equals(portfolio)&&!PowerProgression.updatePlayer(fixture.player,portfolio.revision(),next))throw new AssertionError("Cannot prepare treasury earned-stage fixture");
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);
        net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);return fixture;
    }
    private static TreasuryController cast(GameTestHelper helper,FamilyTestFixture fixture,String suffix){
        String id=PREFIX+suffix;HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
        var found=helper.getLevel().getEntitiesOfClass(TreasuryController.class,fixture.player.getBoundingBox().inflate(32),c->c.ownedBy(fixture.player)&&c.sourceAbility().equals(id));
        helper.assertTrue(found.size()==1,"One native treasury cast admits one controller: "+id);return found.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_treasurygametests_ae524f726fee")
    public static void sixtyFourPortalsUseOneControllerAndProtectAllies(GameTestHelper helper){
        try(var fixture=prepare(helper);var ally=FamilyTestFixture.awakened(helper)){
            var target=FamilyTestFixture.enemy(helper);fixture.state().party="treasury_protection";ally.state().party="treasury_protection";
            helper.getLevel().addNewPlayer(ally.player);ally.player.setPos(target.position().add(0,0,-1));float friendlyHealth=ally.player.getHealth();
            double before=HunterMana.current(fixture.player);var treasury=cast(helper,fixture,"treasury_rain");
            helper.assertTrue(treasury.nodeCount()==64&&PowerCombat.activeConstructs(fixture.player)==1,"Sixty-four separately posed channels are one shared entity");
            helper.assertTrue(HunterMana.current(fixture.player)==before-HunterMana.cost(fixture.player,AbilityCost.APEX),"The native registry charges once for the whole formation");
            for(int i=0;i<85&&!treasury.isRemoved();i++)treasury.tick();
            helper.assertTrue(treasury.hits()==1&&target.getHealth()<target.getMaxHealth()&&ally.player.getHealth()==friendlyHealth,"Overlapping weapons share one victim exposure and cannot damage native allies");
            helper.assertTrue(!treasury.save(new net.minecraft.nbt.CompoundTag()),"Projected channels are never persistent world loot or entities");
            PowerCombat.clear(fixture.player);helper.assertTrue(treasury.isRemoved()&&PowerCombat.activeConstructs(fixture.player)==0,"Existing session cleanup removes every portal and weapon");target.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_683d01208125")
    public static void wallsClipWeaponsAndCannotLeaveBindingLeases(GameTestHelper helper){
        try(var fixture=prepare(helper)){
            var target=FamilyTestFixture.enemy(helper);var treasury=cast(helper,fixture,"weapon_gate_net");float health=target.getHealth();
            var wall=BlockPos.containing(fixture.player.position().add(0,0,2));
            for(int x=-6;x<=6;x++)for(int y=0;y<9;y++)helper.getLevel().setBlockAndUpdate(wall.offset(x,y,0),Blocks.STONE.defaultBlockState());
            for(int i=0;i<70&&!treasury.isRemoved();i++)treasury.tick();
            helper.assertTrue(treasury.hits()==0&&target.getHealth()==health,"Solid cover blocks projected collision and native pinning");
            PowerCombat.clear(fixture.player);
            for(int x=-6;x<=6;x++)for(int y=0;y<9;y++)helper.getLevel().setBlockAndUpdate(wall.offset(x,y,0),Blocks.AIR.defaultBlockState());target.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_29fa0522a43c")
    public static void aSpentShutterCannotBeRestoredByCatalogueCommands(GameTestHelper helper){
        try(var fixture=prepare(helper)){
            var target=FamilyTestFixture.enemy(helper);var treasury=cast(helper,fixture,"golden_shutter");for(int i=0;i<18;i++)treasury.tick();
            var arrow=new Arrow(EntityType.ARROW,helper.getLevel());arrow.setOwner(target);arrow.setNoGravity(true);arrow.setPos(fixture.player.getEyePosition().add(0,0,3));arrow.setDeltaMovement(0,0,-.6);helper.getLevel().addFreshEntity(arrow);
            for(int i=0;i<3;i++)treasury.tick();
            helper.assertTrue(treasury.interceptions()==1&&arrow.isRemoved(),"An actual hostile projectile consumes exactly one ready shutter");
            for(int i=0;i<6;i++)treasury.retask();
            helper.assertTrue(treasury.nodes().stream().filter(n->n.role()==TreasuryAllocation.Role.RETIRED).count()==1,"Commands reassign existing channels and never restore a retired aperture");
            PowerCombat.clear(fixture.player);target.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_a2b738d8e527")
    public static void dominionPaysOnlyUsefulNativeUpkeepAndHonorsReserves(GameTestHelper helper){
        try(var fixture=prepare(helper)){
            var target=FamilyTestFixture.enemy(helper);target.setPos(fixture.player.position().add(0,0,15));var treasury=cast(helper,fixture,"royal_treasury_dominion");
            fixture.state().MP=HunterMana.maximum(fixture.player)*.1;double low=HunterMana.current(fixture.player);for(int i=0;i<24;i++)treasury.tick();
            helper.assertTrue(treasury.volleys()==0&&HunterMana.current(fixture.player)==low,"A low native reserve leaves the treasury dormant without a free launch");
            fixture.state().MP=HunterMana.maximum(fixture.player);for(int i=0;i<30;i++)treasury.tick();
            helper.assertTrue(treasury.volleys()==1&&HunterMana.current(fixture.player)==HunterMana.maximum(fixture.player)-HunterMana.cost(fixture.player,AbilityCost.NOMINAL),"One useful volley pays native upkeep once rather than once per visible weapon");
            PowerCombat.clear(fixture.player);target.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_11d16798c409")
    public static void blockedOffensiveAperturesCannotDebitDominionUpkeep(GameTestHelper helper){
        try(var fixture=prepare(helper)){
            var target=FamilyTestFixture.enemy(helper);target.setPos(fixture.player.position().add(15,0,0));
            var treasury=cast(helper,fixture,"royal_treasury_dominion");for(int i=0;i<19;i++)treasury.tick();
            var original=new HashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
            try{
                int blocked=0;
                for(var node:treasury.nodes())if(node.role()==TreasuryAllocation.Role.READY){
                    var pos=BlockPos.containing(node.aperture());original.putIfAbsent(pos,helper.getLevel().getBlockState(pos));
                    helper.getLevel().setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());blocked++;
                }
                helper.assertTrue(blocked>0&&treasury.nodes().stream().anyMatch(n->n.role()==TreasuryAllocation.Role.SHUTTER
                        &&helper.getLevel().noCollision(new net.minecraft.world.phys.AABB(n.aperture().subtract(.16,.16,.16),n.aperture().add(.16,.16,.16))))
                        &&PowerCombat.hasLoadedLineOfSight(fixture.player,target),"The opening still has a clear guard lane and native hostile LOS, but all ready offensive apertures are obstructed");
                double before=HunterMana.current(fixture.player);treasury.tick();
                helper.assertTrue(treasury.volleys()==0&&HunterMana.current(fixture.player)==before,"An opening with no genuinely launchable offensive channel cannot debit native mana upkeep");
            }finally{original.forEach((pos,state)->helper.getLevel().setBlockAndUpdate(pos,state));PowerCombat.clear(fixture.player);target.discard();}
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_4177bfd24cae")
    public static void nativeHitCancellationCannotResumeDiscardedTreasury(GameTestHelper helper){cancelDuringNativeHit(helper,false);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_fcb92b79701e")
    public static void nativeHitOwnerCleanupCannotResumeTreasury(GameTestHelper helper){cancelDuringNativeHit(helper,true);}
    private static List<TreasuryAllocation.Role> allocationRoles(TreasuryController treasury){
        try{var field=TreasuryController.class.getDeclaredField("allocation");field.setAccessible(true);
            return ((TreasuryAllocation)field.get(treasury)).channels().stream().map(TreasuryAllocation.Channel::role).toList();
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private static void cancelDuringNativeHit(GameTestHelper helper,boolean clearOwner){
        try(var fixture=prepare(helper)){
            var target=FamilyTestFixture.enemy(helper);var other=FamilyTestFixture.enemy(helper);other.setPos(target.position().add(3,0,0));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,200,0));
            other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,200,0));
            double before=HunterMana.current(fixture.player);var treasury=cast(helper,fixture,"weapon_gate_net");
            var actorLease=PowerEngine.lease(fixture.player,PREFIX+"weapon_gate_net",PowerCatalog.get().abilities().get(PREFIX+"weapon_gate_net").steps().getFirst());
            helper.assertTrue(actorLease!=null&&actorLease.valid(fixture.player),"The independent actor/session lease is genuinely valid before cancellation");
            double paid=HunterMana.current(fixture.player);float health=target.getHealth(),otherHealth=other.getHealth();
            var atCancellation=new ArrayList<TreasuryAllocation.Role>();int[] damageEvents={0};
            Consumer<LivingDamageEvent.Post> cancel=event->{
                if(event.getSource().getEntity()!=fixture.player||event.getEntity()!=target&&event.getEntity()!=other)return;
                damageEvents[0]++;
                if(clearOwner)FamilyConstructs.clear(fixture.player);else treasury.discard();
                atCancellation.addAll(allocationRoles(treasury));
            };
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,cancel);
            try{
                for(int i=0;i<70&&!treasury.isRemoved();i++)treasury.tick();
                helper.assertTrue(damageEvents[0]==1&&((target.getHealth()<health&&other.getHealth()==otherHealth)||(target.getHealth()==health&&other.getHealth()<otherHealth)),
                        "The initial real hit completes, and cancellation prevents every later hostile hit; events="+damageEvents[0]+" health="+target.getHealth()+"/"+other.getHealth()+" hits="+treasury.hits());
                helper.assertTrue(treasury.isRemoved()&&actorLease.valid(fixture.player)&&PowerCombat.activeConstructs(fixture.player)==0,"Source cancellation removes the treasury while the unrelated actor/session lease stays valid");
                helper.assertTrue(target.getAttributeValue(Attributes.MOVEMENT_SPEED)>0&&other.getAttributeValue(Attributes.MOVEMENT_SPEED)>0
                        &&target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&other.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"A canceled net creates no late root and preserves unrelated movement effects");
                helper.assertTrue(allocationRoles(treasury).equals(atCancellation)&&!treasury.retask(),"Resumed native code cannot pin, retire, retask or otherwise mutate the canceled allocation");
                treasury.tick();
                helper.assertTrue(damageEvents[0]==1&&allocationRoles(treasury).equals(atCancellation),"Even a later stale tick cannot resume the removed controller");
                helper.assertTrue(paid==before-HunterMana.cost(fixture.player,AbilityCost.HIGH)&&HunterMana.current(fixture.player)==paid,"The admitted native cast cost is retained without fabricated refunds or later upkeep");
            }finally{NeoForge.EVENT_BUS.unregister(cancel);PowerCombat.clear(fixture.player);target.discard();other.discard();}
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_treasurygametests_8d7b77ea7c4c")
    public static void wrongModesAndUnlearnedStagesFailBeforeWorldAdmission(GameTestHelper helper){
        var ability=PowerCatalog.get().abilities().get(PREFIX+"treasury_rain");var parameters=new HashMap<>(ability.steps().getFirst().parameters());parameters.put("mode",new JsonPrimitive("unbounded_army"));
        boolean denied=false;try{FamilyModules.validate("gate_of_babylon",new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,parameters));}catch(IllegalArgumentException expected){denied=true;}
        helper.assertTrue(denied,"An unsupported family mode fails before world operations");
        try(var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER)){
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("gate_of_babylon").orElseThrow());PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);
            double before=HunterMana.current(fixture.player);HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(ability.id()).name());
            helper.assertTrue(PowerCombat.activeConstructs(fixture.player)==0&&HunterMana.current(fixture.player)==before,"Mastery and native learning checks cannot be bypassed by invoking a known signature name");
        }helper.succeed();
    }
}
