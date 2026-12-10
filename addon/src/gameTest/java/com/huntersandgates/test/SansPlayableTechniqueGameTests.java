package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real survival native registry, transformed payment frame, physical collision and retained-source lifecycle. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansPlayableTechniqueGameTests {
    private static TestHunters prepare(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.EXPERT);f.state().Level=80;f.state().prevLevel=80;
        PowerProfiles.ensureAwakening(f.player);PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
        f.player.getFoodData().setFoodLevel(10);f.player.getFoodData().setSaturation(0);return f;
    }
    private static int paid(GameTestHelper h,TestHunters f,String id,double percent){
        var ability=PowerCatalog.get().abilities().get(id);double before=HunterMana.current(f.player);
        int price=(int)Math.ceil(HunterMana.maximum(f.player)*percent/100);
        var receipts=new ArrayList<NativeCastCommits.Receipt>();
        try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
            HunterAbilityRegistry.cast(f.player,ability.name());
        }
        h.assertTrue(receipts.size()==1&&receipts.getFirst().abilityId().equals(id)&&receipts.getFirst().paidAmount()==price
                &&HunterMana.current(f.player)==before-price&&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),
                "One exact native percentage debit and native cooldown for "+id+"; receipts="+receipts.size());
        return price;
    }
    private static SansSpatialController spatial(GameTestHelper h,TestHunters f){
        var list=h.getLevel().getEntitiesOfClass(SansSpatialController.class,f.player.getBoundingBox().inflate(32),c->c.ownedBy(f.player));
        h.assertTrue(list.size()==1,"Exactly one paid spatial source");return list.getFirst();
    }
    private static SansSoulController soul(GameTestHelper h,TestHunters f){
        var list=h.getLevel().getEntitiesOfClass(SansSoulController.class,f.player.getBoundingBox().inflate(32),c->c.ownedBy(f.player));
        h.assertTrue(list.size()==1,"Exactly one paid soul source");return list.getFirst();
    }
    private static SansBoneStructureController bones(GameTestHelper h,TestHunters f){
        var list=h.getLevel().getEntitiesOfClass(SansBoneStructureController.class,f.player.getBoundingBox().inflate(32),c->c.ownedBy(f.player));
        h.assertTrue(list.size()==1,"Exactly one paid bone source");return list.getFirst();
    }
    private static void close(TestHunters f,LivingEntity... targets){PowerCombat.clear(f.player);for(var t:targets)t.discard();f.close();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansplayabletechniquegametests_671c969df37b")
    public static void anchorReturnUsesOriginalPaidSourceAndCannotReplay(GameTestHelper h){
        try(var f=prepare(h)){
            var player=f.player;Vec3 anchor=player.position();var ability=PowerCatalog.get().abilities().get("sans_shortcut_anchor");
            h.assertTrue(!PowerEngine.execute(player,ability),"Direct execution cannot produce an unpaid anchor");
            f.state().MP=0;HunterAbilityRegistry.cast(player,ability.name());
            h.assertTrue(PowerCombat.activeConstructs(player)==0&&!AbilityCooldowns.isOnCooldown(player,"huntersgates",ability.id()),"Zero native mana has no anchor or cooldown");
            f.state().MP=HunterMana.maximum(player);paid(h,f,ability.id(),5);var source=spatial(h,f);source.tick();
            double balance=HunterMana.current(player);player.setPos(anchor.add(3,0,0));
            h.assertTrue(source.returnToAnchor(player)&&player.position().distanceToSqr(anchor)<.001,"Return moves to the actual saved supported position");
            h.assertTrue(HunterMana.current(player)==balance&&source.isRemoved()&&!source.returnToAnchor(player),"The included return neither charges again nor replays");
            PowerCombat.clear(player);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansplayabletechniquegametests_cd89aa0a7b03")
    public static void pursuitTelegraphsThenApproachesAndNewCoverCancelsPaidMovement(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);try{
                Vec3 start=f.player.position();paid(h,f,"sans_spatial_pursuit",5);var source=spatial(h,f);
                for(int i=0;i<4;i++)source.tick();h.assertTrue(f.player.position().equals(start),"Four ticks of visible departure precede motion");
                source.tick();double stop=f.player.distanceTo(target);
                h.assertTrue(stop>=2&&stop<=4.01&&!f.player.position().equals(start)&&source.isRemoved(),"Pursuit safely stops two to four blocks away");
                PowerCombat.clear(f.player);AbilityCooldowns.clear(f.player,"huntersgates","sans_spatial_pursuit");f.player.setPos(start);
                paid(h,f,"sans_spatial_pursuit",5);source=spatial(h,f);double balance=HunterMana.current(f.player);
                for(int x=4;x<=12;x++)for(int y=2;y<=5;y++)h.setBlock(new BlockPos(x,y,11),Blocks.STONE);
                for(int i=0;i<5;i++)source.tick();
                h.assertTrue(f.player.position().equals(start)&&source.isRemoved()&&HunterMana.current(f.player)==balance,"Cover appearing during charge cancels movement without refund");
            }finally{target.discard();PowerCombat.clear(f.player);}
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansplayabletechniquegametests_3fcc97189f58")
    public static void exchangeMovesBothActorsOnlyAfterOneResistedCommit(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);try{
                target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);Vec3 from=f.player.position(),to=target.position();
                paid(h,f,"sans_spatial_exchange",10);var source=spatial(h,f);
                for(int i=0;i<11;i++)source.tick();h.assertTrue(f.player.position().equals(from)&&target.position().equals(to),"Exchange retains both positions throughout warning");
                source.tick();h.assertTrue(f.player.position().distanceToSqr(to)<.001&&target.position().distanceToSqr(from)<.001&&source.isRemoved(),"Both complete native positions exchange together");
            }finally{target.discard();PowerCombat.clear(f.player);}
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansplayabletechniquegametests_1ec6cd573b18")
    public static void platformBuildsRealSupportAndSourceRevocationRemovesCollision(GameTestHelper h){
        var f=prepare(h);
        try{
            paid(h,f,"sans_bone_platform",2);var source=bones(h,f);source.tick();
            h.assertTrue(source.panels().size()==1&&!source.panels().getFirst().solid(),"One paid surface begins with a noncrushing build tell");
            var panel=source.panels().getFirst();
            h.runAfterDelay(14,()->{
                try{
                    h.assertTrue(panel.solid(),"The finite build activates real collision");var box=panel.getBoundingBox();
                    f.player.setPos(box.getCenter().x,box.maxY+1,box.getCenter().z);f.player.move(MoverType.SELF,new Vec3(0,-3,0));
                    h.assertTrue(Math.abs(f.player.getY()-box.maxY)<.02,"Vanilla movement lands on the actual temporary support surface");
                    PowerCombat.clear(f.player);h.assertTrue(panel.isRemoved()&&!panel.canBeCollidedWith(),"Revoking the paid source removes its physics body");
                    close(f);h.succeed();
                }catch(RuntimeException|Error error){close(f);throw error;}
            });
        }catch(RuntimeException|Error error){close(f);throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_sansplayabletechniquegametests_54a594445a8a")
    public static void cageAndFortressHaveBoundedNativeHealthAndBreakableExits(GameTestHelper h){
        var f=prepare(h);var target=FormationGameTests.enemy(h);
        try{
            paid(h,f,"sans_bone_cage",5);var cage=bones(h,f);cage.tick();
            h.assertTrue(cage.panels().size()==4&&Math.abs(cage.panels().stream().mapToDouble(LivingEntity::getMaxHealth).sum()-f.player.getMaxHealth()*.5)<.01,"Cage distributes one50%casterhealth budget across actual bodies");
            var exit=cage.panels().getLast();h.assertTrue(exit.hurt(target.damageSources().mobAttack(target),1000)&&exit.isRemoved(),"Native hostile damage can break an entire exit panel");
            PowerCombat.clear(f.player);target.discard();
            paid(h,f,"sans_bone_fortress",18);var fortress=bones(h,f);fortress.tick();
            h.assertTrue(fortress.panels().size()==8&&Math.abs(fortress.panels().stream().mapToDouble(LivingEntity::getMaxHealth).sum()-f.player.getMaxHealth()*2)<.01,"Fortress has eight destructible pieces and one200%casterhealth budget");
            var doorway=f.player.getBoundingBox().move(0,0,3.5);
            h.assertTrue(fortress.panels().stream().noneMatch(panel->panel.getBoundingBox().intersects(doorway)),"A two-block south doorway remains open without breaking terrain");
            close(f);h.succeed();
        }catch(RuntimeException|Error error){close(f,target);throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_sansplayabletechniquegametests_434af3dc534a")
    public static void drainUsesActualDamageAndNeverRefundsMoreThanHalfItsOwnPayment(GameTestHelper h){
        var f=prepare(h);var target=FormationGameTests.enemy(h);
        try{
            float health=target.getHealth();int price=paid(h,f,"sans_soul_drain",10);double balance=HunterMana.current(f.player);
            double budget=PowerEngine.damage(f.player,PowerCatalog.get().abilities().get("sans_soul_impact").steps().getFirst().number("damage",0));
            h.runAfterDelay(65,()->{
                try{
                    double actual=health-target.getHealth(),refund=HunterMana.current(f.player)-balance;
                    h.assertTrue(actual>0&&actual<=budget+.01&&refund>=0&&refund<=price*.5+.01,"Six paid pulses share one scaled Impact; only actual damage returns at most half the receipt cost");
                    h.assertTrue(h.getLevel().getEntitiesOfClass(SansSoulController.class,f.player.getBoundingBox().inflate(24),c->c.ownedBy(f.player)).isEmpty(),"Finite drain releases its source and link");
                    close(f,target);h.succeed();
                }catch(RuntimeException|Error error){close(f,target);throw error;}
            });
        }catch(RuntimeException|Error error){close(f,target);throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansplayabletechniquegametests_108a6b16cc21")
    public static void levitationUsesFundedNativeFlightAndExitRecovery(GameTestHelper h){
        var f=prepare(h);
        try{
            f.player.setNoGravity(false);int price=paid(h,f,"sans_soul_levitation",1);var source=soul(h,f);double balance=HunterMana.current(f.player);
            source.tick();h.assertTrue(f.player.mayFly()&&f.player.getAbilities().flying,"Only activated native funding grants the owned flight modifier");
            h.runAfterDelay(23,()->{
                try{
                    h.assertTrue(HunterMana.current(f.player)==balance-price,"One next native1%debit funds the second second");
                    h.assertTrue(source.release(f.player)&&!f.player.mayFly()&&!f.player.getAbilities().flying
                            &&AbilityCooldowns.remainingTicks(f.player,"huntersgates","sans_soul_levitation")>=39,"Release removes its own flight permission and begins native two-second exit recovery");
                    close(f);h.succeed();
                }catch(RuntimeException|Error error){close(f);throw error;}
            });
        }catch(RuntimeException|Error error){close(f);throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansplayabletechniquegametests_203c4a781a21")
    public static void marionetteUsesResistedClippedImpulseAndCannotRepeatInsideResponseWindow(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);try{
                target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);paid(h,f,"sans_soul_marionette",5);var source=soul(h,f);source.tick();
                Vec3 before=target.position();h.assertTrue(source.impulse(f.player,SansSoulController.Impulse.PULL),"A funded owned link moves a native eligible hostile");
                h.assertTrue(before.distanceTo(target.position())>2.9&&before.distanceTo(target.position())<=3
                        &&!source.impulse(f.player,SansSoulController.Impulse.PULL),"Actual displacement stays at most three blocks and retains the response interval");
                h.assertTrue(source.release(f.player)&&!source.impulse(f.player,SansSoulController.Impulse.PUSH),"A released source cannot issue more impulses");
            }finally{target.discard();PowerCombat.clear(f.player);}
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansplayabletechniquegametests_79aa1adb6a65")
    public static void partialNativeResistanceReducesActualMarionetteDistance(GameTestHelper h){
        try(var f=prepare(h)){
            var target=FormationGameTests.enemy(h);try{
                target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(.5);
                paid(h,f,"sans_soul_marionette",5);var source=soul(h,f);source.tick();Vec3 before=target.position();
                h.assertTrue(source.impulse(f.player,SansSoulController.Impulse.PULL),"Partial native resistance permits a reduced impulse");
                double moved=before.distanceTo(target.position());
                h.assertTrue(moved>1.35&&moved<1.45,"One admitted seven-of-fifteen-tick control scales the physical three-block impulse too; actual="+moved);
            }finally{target.discard();PowerCombat.clear(f.player);}
        }h.succeed();
    }
}
