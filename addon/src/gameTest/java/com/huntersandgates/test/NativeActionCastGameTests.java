package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.ParCoolTraversalBridge;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import java.nio.ByteBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.registry.entries.EpicFightSkills;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Test the actual native SLR transaction, not just the addon effect executor. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeActionCastGameTests {
    private NativeActionCastGameTests(){}
    private static final String ID="bone_barrage";
    private static String name(){return PowerAbilities.byId(ID).name();}
    private static TestHunters player(GameTestHelper helper){
        var fixture=TestHunters.awakened(helper);
        try{
            var p=fixture.player;
            BlockPos origin=helper.absolutePos(BlockPos.ZERO);
            p.setPos(origin.getX()+3.5,origin.getY()+2,origin.getZ()+1.5);
            p.setYRot(0);p.setXRot(0);p.setNoGravity(true);
            helper.getLevel().addNewPlayer(p);p.setOnGround(true);
            fixture.qualifyJob(helper,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
            PowerProfiles.ensureAwakening(p);
            helper.assertTrue(!p.hasData(PowerProfiles.FAMILY)
                            &&com.huntersandgates.classes.HunterAdvancements.definition(p).filter(job->job.id().equals("judgment")).isPresent(),
                    "Traversal/action fixture owns its guarded native job and claim without independent family selection");
            fixture.state().Intelligence=100;
            fixture.state().Mana=HunterMana.maximum(p);fixture.state().MP=fixture.state().Mana;
            helper.assertTrue(HunterMana.current(p)>0&&!HunterMana.isFree(p),"Fixture must pay native mana");
            return fixture;
        }catch(RuntimeException|Error ex){fixture.close();throw ex;}
    }
    private static int bones(ServerPlayer p){
        return p.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,p.getBoundingBox().inflate(10),
            e->e.ownedBy(p)&&e.kind()==PowerConstructEntity.BONE).size();
    }
    private static void rejectedThenNoSpend(GameTestHelper helper,ServerPlayer p){
        double mana=HunterMana.current(p);
        helper.assertTrue(NativeActionCastGate.reason(p)!=null,"Expected native action ownership");
        helper.assertTrue(!AbilityCooldowns.isOnCooldown(p,"huntersgates",ID),"Fresh cast cannot be cooling down");
        helper.assertTrue(HunterAbilityRegistry.cast(p,name()),"Recognized refused cast must stay handled");
        helper.assertTrue(HunterMana.current(p)==mana&&bones(p)==0&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",ID),
            "Native action overlap must leave mana, cooldown and world effects untouched");
    }
    private static void allowedPaidCast(GameTestHelper helper,ServerPlayer p){
        double mana=HunterMana.current(p);
        helper.assertTrue(NativeActionCastGate.reason(p)==null,"Expected recovered native action state");
        helper.assertTrue(HunterAbilityRegistry.cast(p,name()),"Native registry must handle the recovered cast");
        helper.assertTrue(HunterMana.current(p)<mana&&bones(p)==3&&AbilityCooldowns.isOnCooldown(p,"huntersgates",ID),
            "Recovered cast must execute normally with native mana/cooldown ownership");
    }
    @GameTest(template="empty",timeoutTicks=80,batch="class_job_nativeactioncastgametests_1b4f3deea247")
    public static void guardOverlapDoesNotBurnNativePowerCooldown(GameTestHelper helper){
        try(var fixture=player(helper)){
            var p=fixture.player;
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            helper.assertTrue(patch!=null,"Native combat patch required");
            patch.toMode(PlayerPatch.PlayerMode.EPICFIGHT,false);
            patch.setStamina(patch.getMaxStamina());
            var guard=patch.getSkill(SkillSlots.GUARD);
            guard.setSkill(EpicFightSkills.GUARD.get(),true);
            helper.assertTrue(guard.requestHold(patch,new CompoundTag()),"Native guard must enter hold");
            try{rejectedThenNoSpend(helper,p);}
            finally{guard.requestCancel(patch,new CompoundTag());}
            allowedPaidCast(helper,p);
            PowerCombat.clear(p);
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=80,batch="class_job_nativeactioncastgametests_e3ea8747d335")
    public static void crawlOverlapDoesNotBurnNativePowerCooldown(GameTestHelper helper){
        try(var fixture=player(helper)){
            if(!ModList.get().isLoaded("parcool")){
                helper.assertTrue(!ParCoolTraversalBridge.isActionLocked(fixture.player),"Optional absence must not lock casting");
                allowedPaidCast(helper,fixture.player);
            }else Loaded.checkCrawl(helper,fixture.player);
            PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativeactioncastgametests_5a0ddb034622")
    public static void newSansManualMovementKeepsNativeTraversalOwnership(GameTestHelper helper){
        try(var fixture=FormationGameTests.prepare(helper,com.huntersandgates.policy.PowerMastery.MASTER)){
            var p=fixture.player;fixture.state().Level=100;fixture.state().prevLevel=100;PowerProfiles.ensureAwakening(p);
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            helper.assertTrue(patch!=null,"Native combat patch required");
            patch.toMode(PlayerPatch.PlayerMode.EPICFIGHT,false);patch.setStamina(patch.getMaxStamina());
            helper.assertTrue(com.huntersandgates.families.sans.SansReactionPreferences.set(p,"reversal",true),
                    "The qualified owner explicitly enables the manual reaction");
            helper.assertTrue(com.huntersandgates.families.sans.SansCombatStates.safeExit(p),
                    "The real actor has an otherwise available native movement boundary");
            if(ModList.get().isLoaded("parcool"))Loaded.checkNewMovement(helper,p);
            helper.assertTrue(com.huntersandgates.families.sans.SansNativeEvade.requestReflex(p),
                    "The same manual native action becomes available after traversal recovery");
            PowerCombat.clear(p);
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativeactioncastgametests_77aff368dade")
    public static void alreadyPaidLegacyDodgePreservesLaterNativeCrawlWithoutDeferredMovement(GameTestHelper h){lateDefense(h,"sans_instinctive_dodge");}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativeactioncastgametests_f60f25355539")
    public static void alreadyPaidEmergencyShortcutPreservesLaterNativeCrawlWithoutDeferredMovement(GameTestHelper h){lateDefense(h,"sans_emergency_shortcut");}
    private static void lateDefense(GameTestHelper h,String id){
        if(!ModList.get().isLoaded("parcool")){h.succeed();return;}
        var fixture=FormationGameTests.prepare(h,com.huntersandgates.policy.PowerMastery.MASTER);
        var p=fixture.player;var attacker=h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK,new BlockPos(8,2,11));
        attacker.setNoGravity(true);fixture.state().Level=100;fixture.state().prevLevel=100;PowerProfiles.ensureAwakening(p);
        net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
        try{
            double before=HunterMana.current(p);
            h.assertTrue(HunterAbilityRegistry.cast(p,PowerAbilities.byId(id).name())&&HunterMana.current(p)<before
                    &&AbilityCooldowns.isOnCooldown(p,"huntersgates",id),"The original native defense must be paid before traversal starts");
            p.setHealth(p.getMaxHealth()*.20f);p.invulnerableTime=0;
            var position=p.position();float health=p.getHealth();double paidMana=HunterMana.current(p);
            Loaded.lateDefense(h,p,attacker);
            h.assertTrue(p.position().equals(position)&&p.getHealth()<health&&HunterMana.current(p)==paidMana,
                    "A real hostile hit during later Crawl neither evades, teleports, repays nor suppresses actual damage");
            h.runAfterDelay(2,()->{
                try{
                    h.assertTrue(p.position().equals(position),"Traversal recovery does not execute a queued movement from the old hit");
                    float hp=p.getHealth();p.invulnerableTime=0;p.hurt(p.damageSources().mobAttack(attacker),1);
                    h.assertTrue(p.position().distanceToSqr(position)>1&&p.getHealth()==hp&&HunterMana.current(p)==paidMana,
                            "The still-paid legacy stance responds only to a new real hostile hit after native recovery");
                    PowerCombat.clear(p);attacker.discard();fixture.close();h.succeed();
                }catch(RuntimeException|Error failure){PowerCombat.clear(p);attacker.discard();fixture.close();throw failure;}
            });
        }catch(RuntimeException|Error failure){PowerCombat.clear(p);attacker.discard();fixture.close();throw failure;}
    }

    /** Native action state setup is isolated to a GameTest; actual crawl input
     * is independently tested in the integrated client course. */
    private static final class Loaded{
        private static void lateDefense(GameTestHelper h,ServerPlayer p,net.minecraft.world.entity.LivingEntity attacker){
            var parkour=com.alrex.parcool.common.attachment.common.Parkourability.get(p);
            var crawl=parkour.get(com.alrex.parcool.common.action.impl.Crawl.class);
            crawl.start(p,parkour,ByteBuffer.allocate(0));
            try{
                h.assertTrue(crawl.isDoing()&&ParCoolTraversalBridge.isActionLocked(p),"Original native Crawl owns the player after defense payment");
                p.hurt(p.damageSources().mobAttack(attacker),1);
                h.assertTrue(crawl.isDoing(),"A prior paid Sans stance cannot end the current native Crawl action");
            }finally{crawl.finish(p);}
        }
        private static void checkNewMovement(GameTestHelper helper,ServerPlayer p){
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            var parkour=com.alrex.parcool.common.attachment.common.Parkourability.get(p);
            var crawl=parkour.get(com.alrex.parcool.common.action.impl.Crawl.class);
            crawl.start(p,parkour,ByteBuffer.allocate(0));
            try{
                double mana=HunterMana.current(p);float stamina=patch.getStamina();var position=p.position();
                helper.assertTrue(crawl.isDoing()&&ParCoolTraversalBridge.isActionLocked(p),
                        "Actual native traversal owns the actor's full body");
                helper.assertTrue(!com.huntersandgates.families.sans.SansCombatStates.safeExit(p)
                        &&!com.huntersandgates.families.sans.SansNativeEvade.requestReflex(p)
                        &&!com.huntersandgates.families.sans.SansSpatialReversal.requestReversal(p),
                        "New manual movement and common safe-exit checks preserve native traversal ownership");
                helper.assertTrue(crawl.isDoing()&&HunterMana.current(p)==mana&&patch.getStamina()==stamina
                        &&p.position().equals(position)
                        &&!AbilityCooldowns.isOnCooldown(p,"huntersgates",com.huntersandgates.families.sans.SansNativeEvade.ROOT)
                        &&!AbilityCooldowns.isOnCooldown(p,"huntersgates",com.huntersandgates.families.sans.SansSpatialReversal.REVERSAL),
                        "Rejected direct inputs neither cancel traversal nor spend resources, teleport or start recovery");
            }finally{crawl.finish(p);}
        }
        private static void checkCrawl(GameTestHelper helper,ServerPlayer p){
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            helper.assertTrue(patch!=null,"Native combat patch required");
            patch.toMode(PlayerPatch.PlayerMode.VANILLA,false);
            var parkour=com.alrex.parcool.common.attachment.common.Parkourability.get(p);
            var crawl=parkour.get(com.alrex.parcool.common.action.impl.Crawl.class);
            crawl.start(p,parkour,ByteBuffer.allocate(0));
            try{helper.assertTrue(crawl.isDoing()&&ParCoolTraversalBridge.isActionLocked(p),"Real native crawl state must be visible");
                rejectedThenNoSpend(helper,p);
            }finally{crawl.finish(p);}
            helper.assertTrue(!crawl.isDoing(),"Native crawl recovery must clear state");
            allowedPaidCast(helper,p);
        }
    }
}
