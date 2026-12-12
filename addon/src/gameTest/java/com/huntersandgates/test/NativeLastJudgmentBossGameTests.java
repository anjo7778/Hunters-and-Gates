package com.huntersandgates.test;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;

/** Separate configured-Alpha2 components from an explicitly supplied historical
 * Job holder. These do not qualify the original first Job, later six-phase
 * combat, an earned Last Judgment victory or the four-trial campaign. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeLastJudgmentBossGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_last_judge_unowned")
    public static void unownedLastJudgeBodyCannotAcquirePrivateResourceOrCastingRights(GameTestHelper helper){
        var body=(RangedLastJudgeBossEntity)RangedLastJudgeBoss.create(helper.getLevel());
        helper.assertTrue(body!=null,"Registered original Last Judge type creates an unowned native body");
        try{
            var p=helper.absolutePos(new net.minecraft.core.BlockPos(4,3,4));body.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);
            body.getPersistentData().putUUID("huntersgates_last_judgment",UUID.randomUUID());
            helper.assertTrue(helper.getLevel().addFreshEntity(body),"The original native spatial index contains the negative body");
            helper.assertTrue(!body.isNoAi()&&!body.isNoGravity()&&!body.noPhysics&&!body.isInvulnerable(),
                    "The negative body keeps ordinary native physics, AI and vulnerability flags");
            helper.assertTrue(body.remainingReserve()==0&&body.paidActions()==0&&body.spentReserve()==0&&body.visualCues().isEmpty()
                            &&RangedLastJudgmentTrial.bossPermit(body).isEmpty()&&!RangedLastJudgeBoss.initialize(null)
                            &&RangedLastJudgeBoss.observe(null).isEmpty(),
                    "A copied tag and a registered body cannot mint the private trial permit, reserve, paid source or observation");
            RangedLastJudgeBoss.tick(null);RangedLastJudgeBoss.close(null);
            helper.assertTrue(body.remainingReserve()==0&&body.paidActions()==0&&body.visualCues().isEmpty(),
                    "Unowned tick/cleanup requests remain inert and cannot refill the native body");
        }finally{body.discard();}
        helper.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1800,batch="alpha2_last_judge_actual_damage")
    public static void originalPaidJudgeChargeActuallyDamagesAnExposedNativeBody(GameTestHelper helper){
        var fixture=NativeLastJudgmentFixtures.open(helper);
        var driver=new Object(){
            boolean entered,returning,done;float health;int paidAt=-1,age,spent;RangedLastJudgmentTrial.BossPermit permit;
            void tick(){
                if(done)return;age++;fixture.tick();
                helper.assertTrue(fixture.player.isAlive(),"A single real authored hit must leave the declared prepared holder alive");
                if(!entered){if(fixture.ready()){fixture.automaticDodge(false);fixture.enter();entered=true;}return;}
                if(returning){if(!fixture.returned())return;
                    var ended=RangedLastJudgeBoss.observe(permit).orElseThrow();
                    helper.assertTrue(ended.closed()&&ended.actualHits()>0&&ended.actualDamage()>0&&ended.spent()==spent
                                    &&ended.remaining()+ended.spent()==RangedLastJudgeRules.capacity(),
                            "Actual native damage and positive resource expenditure remain recorded after source cleanup");
                    helper.assertTrue(PowerPolicyServer.lastJudgmentInheritance(fixture.player.server,fixture.player.getUUID()).isEmpty(),
                            "Being hit and leaving cannot manufacture a Last Judgment victory");
                    done=true;fixture.close();helper.succeed();return;}
                var boss=fixture.boss().orElse(null);permit=fixture.permit().orElse(null);if(boss==null||permit==null)return;
                var view=RangedLastJudgeBoss.observe(permit).orElseThrow();
                if(paidAt<0){
                    if(boss.visualCues().stream().noneMatch(c->c.kind()==0&&!c.active()))return;
                    paidAt=age;health=fixture.player.getHealth();spent=view.spent();
                    helper.assertTrue(!fixture.player.isInvulnerable()&&!fixture.player.getAbilities().invulnerable
                                    &&!fixture.player.noPhysics&&!fixture.player.isChangingDimension()
                                    &&!RangedPreferencesStore.read(fixture.player).preferences().orElseThrow().automaticDodge(),
                            "Exposed ordinary body has acknowledged dimension travel and explicitly disabled automatic defense");
                }
                if(view.actualHits()>0){
                    helper.assertTrue(fixture.player.getHealth()<health&&view.actualDamage()>0&&view.paidActions()==1
                                    &&view.spent()==RangedLastJudgeRules.quote(RangedLastJudgeRules.Action.GASTER,1,RangedLastJudgeRules.RAW_OUTPUT),
                            "Original paid charge reaches real native hurt/resistance and reduces health with exactly one resource debit");
                    fixture.requestReturn();returning=true;
                }else helper.assertTrue(age-paidAt<=18,"The first real paid charge must produce actual native damage within its authored charge window");
            }
        };
        helper.onEachTick(driver::tick);
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1800,batch="alpha2_last_judge_paid_evasion")
    public static void originalPaidJudgeChargeCanBeEvadedAndRetiresWithoutARefund(GameTestHelper helper){
        var fixture=NativeLastJudgmentFixtures.open(helper);
        var driver=new Object(){
            int age,paidAt=-1,moves,spent;float health;Vec3 start;AABB originalBounds;
            boolean entered,observedThreat,returning,done;RangedLastJudgeBossEntity boss;
            RangedLastJudgmentTrial.BossPermit permit;RangedLastJudgeBoss.Threat retained;
            void tick(){
                if(done)return;age++;fixture.tick();
                helper.assertTrue(fixture.player.isAlive(),"Actual prepared native player survives; no health or death assertion is waived");
                if(!entered){if(fixture.ready()){fixture.enter();entered=true;}return;}
                if(returning){
                    if(!fixture.returned())return;
                    var closed=RangedLastJudgeBoss.observe(permit).orElseThrow();
                    helper.assertTrue(closed.closed()&&closed.sources()==0&&closed.blasterPoints()==0&&closed.bonePoints()==0
                                    &&boss.visualCues().isEmpty()&&closed.spent()==spent
                                    &&closed.remaining()+closed.spent()==RangedLastJudgeRules.capacity(),
                            "Actual return closes all original cues/sources/capacity and never refunds the boss's real debit");
                    helper.assertTrue(!permit.current()&&!permit.mayAct()&&(retained==null||!retained.current(fixture.player))
                                    &&PowerPolicyServer.lastJudgmentInheritance(fixture.player.server,fixture.player.getUUID()).isEmpty(),
                            "A revoked original permit and retained threat grant no new action or unearned Last Judgment inheritance");
                    done=true;fixture.close();helper.succeed();return;
                }
                if(boss==null||permit==null){boss=fixture.boss().orElse(null);permit=fixture.permit().orElse(null);if(boss==null||permit==null)return;}
                helper.assertTrue(permit.boss()==boss&&permit.challenger()==fixture.player&&permit.mayAct()
                                &&!boss.isNoAi()&&!boss.noPhysics&&!boss.isNoGravity()&&!boss.isInvulnerable(),
                        "Only the actual original private encounter owns this vulnerable live physical boss");
                var view=RangedLastJudgeBoss.observe(permit).orElseThrow();
                if(paidAt<0){
                    var charge=boss.visualCues().stream().filter(c->c.kind()==0&&!c.active()).findFirst().orElse(null);
                    if(charge==null)return;
                    helper.assertTrue(view.paidActions()==1&&view.spent()==RangedLastJudgeRules.quote(RangedLastJudgeRules.Action.GASTER,1,RangedLastJudgeRules.RAW_OUTPUT)
                                    &&view.remaining()+view.spent()==RangedLastJudgeRules.capacity()
                                    &&AbilityCooldowns.remainingTicks(boss,HuntersGates.ID,"last_judge_gaster")>0,
                            "Readable first charge follows exactly one real positive body reserve debit and native cooldown");
                    paidAt=age;spent=view.spent();start=fixture.player.position();originalBounds=fixture.player.getBoundingBox();health=fixture.player.getHealth();
                    helper.assertTrue(RangedBeamGeometry.intersects(charge.from(),charge.to(),charge.width(),originalBounds),
                            "The original committed charge actually threatens the stationary native player");
                    int remaining=boss.remainingReserve();
                    helper.assertTrue(!RangedLastJudgeBoss.initialize(permit)&&boss.remainingReserve()==remaining,
                            "Replaying the exact original permit cannot initialize or refill its body twice");
                    var copy=(RangedLastJudgeBossEntity)RangedLastJudgeBoss.create(fixture.player.serverLevel());
                    helper.assertTrue(copy!=null,"Copied identity negative fixture");copy.setUUID(boss.getUUID());
                    copy.getPersistentData().merge(boss.getPersistentData().copy());
                    helper.assertTrue(RangedLastJudgmentTrial.bossPermit(copy).isEmpty()&&copy.remainingReserve()==0
                                    &&RangedLastJudgeBoss.threats(fixture.player,copy).isEmpty(),
                            "A second object with the same UUID and copied tags cannot borrow the original permit or paid geometry");copy.discard();
                }
                int since=age-paidAt;
                for(var threat:RangedLastJudgeBoss.threats(fixture.player,boss))if(threat.current(fixture.player)
                        &&threat.segments().stream().anyMatch(s->s.intersects(originalBounds))){observedThreat=true;retained=threat;}
                if(since<8){
                    Vec3 destination=fixture.player.position().add(.24,0,0);fixture.move(destination);moves++;
                    helper.assertTrue(fixture.player.position().distanceToSqr(destination)<1e-8,
                            "Original server movement input must physically move the real player along the supported escape route");
                }
                if(since>=16){
                    helper.assertTrue(moves==8&&fixture.player.position().distanceToSqr(start)>3&&observedThreat,
                            "Eight actual bounded inputs leave the original paid charge geometry, whose exact native threat was observed");
                    helper.assertTrue(fixture.player.getHealth()==health&&view.actualHits()==0,
                            "The committed charge misses the actual moved player; no damage cancellation, invulnerability or health reset occurred");
                    helper.assertTrue(view.spent()==spent&&view.remaining()+view.spent()==RangedLastJudgeRules.capacity(),
                            "Evading the actual shot cannot refund or repeat its committed boss payment");
                    fixture.requestReturn();returning=true;
                }
            }
        };
        helper.onEachTick(driver::tick);
    }
}
