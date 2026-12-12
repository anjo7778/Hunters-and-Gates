package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Actual native animations, stamina consumer and damage-source immunity; no fake hurt-time window. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansNativeCombatGameTests {
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;final TestHunters f;final LivingEntity attacker;boolean closed;
        Fixture(GameTestHelper h,int level,PowerMastery mastery){this(h,level,mastery,false);}
        Fixture(GameTestHelper h,int level,PowerMastery mastery,boolean ordinaryBaseline){
            this.h=h;f=FormationGameTests.prepare(h,ordinaryBaseline?PowerMastery.BEGINNER:mastery);f.state().Level=level;f.state().prevLevel=level;
            PowerProfiles.ensureAwakening(f.player);net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            for(int x=2;x<=14;x++)for(int z=2;z<=17;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            var pos=h.absolutePos(new BlockPos(8,2,8));f.player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            f.player.setNoGravity(false);f.player.setOnGround(true);f.player.setYRot(0);f.player.setXRot(0);f.player.doTick();
            var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);patch.toEpicFightMode(false);patch.setModelYRot(0,true);
            patch.setStamina(patch.getMaxStamina());f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            attacker=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,10));attacker.setNoGravity(true);
            h.onEachTick(()->{if(!closed&&!f.player.isRemoved())f.player.doTick();});
        }
        void later(int ticks,Runnable action){h.runAfterDelay(ticks,()->{try{action.run();}catch(RuntimeException|Error e){close();throw e;}});}
        AttackResult.ResultType nativeResult(){
            var patch=EpicFightCapabilities.getServerPlayerPatch(f.player);patch.updateEntityState();
            return patch.getEntityState().attackResult(f.player.damageSources().mobAttack(attacker));
        }
        void check(boolean valid,String text){h.assertTrue(valid,text);}
        @Override public void close(){if(closed)return;closed=true;ReflectionProbe.closeFor(attacker);PowerCombat.clear(f.player);attacker.discard();f.close();}
    }
    @GameTest(template="formation_arena",batch="class_native_reaction_f19bd7ddf1e0",setupTicks=4,timeoutTicks=50)
    public static void manualReflexPaysNativeStaminaAndClosesItsExactThreeTickWindow(GameTestHelper h){
        var t=new Fixture(h,40,PowerMastery.INTERMEDIATE);
        try{
            var p=t.f.player;var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            var originalDodge=patch.getSkill(SkillSlots.DODGE).getSkill();float before=patch.getStamina(),price=patch.getMaxStamina()*.05f;
            double mana=HunterMana.current(p);float health=p.getHealth();
            var progress=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow();
            var learned=java.util.List.copyOf(net.solocraft.api.skill.HunterSkills.learned(p));
            t.check(!PowerCombat.canUseAbility(p,SansNativeEvade.ROOT),"Intermediate manual qualification cannot unlock the Expert automatic stance");
            try(var retirement=PowerCombat.retireFamilySession(p,com.huntersandgates.power.PowerFamily.SANS).orElseThrow()){
                t.check(!SansNativeEvade.requestReflex(p)&&patch.getStamina()==before&&HunterMana.current(p)==mana
                                &&!AbilityCooldowns.isOnCooldown(p,"huntersgates",SansNativeEvade.ROOT),
                        "The separate manual profile still refuses retiring family custody before any payment or clock");
            }
            t.check(SansNativeEvade.requestReflex(p),"An actual level40 Intermediate Soul Warden can explicitly request Reflex without the legacy Expert stance");
            t.check(Math.abs(patch.getStamina()-(before-price))<.0001&&HunterMana.current(p)==mana
                    &&patch.getSkill(SkillSlots.DODGE).getSkill()==originalDodge,"Real native stamina pays exactly5%; no native dodge skill is installed or replaced");
            t.check(!PowerCombat.canUseAbility(p,SansNativeEvade.ROOT)
                            &&progress.equals(com.huntersandgates.progression.PowerProgression.get(p).orElseThrow())
                            &&learned.equals(net.solocraft.api.skill.HunterSkills.learned(p)),
                    "Paid manual Reflex changes no earned research or native learned stance list");
            t.check(AbilityCooldowns.remainingTicks(p,"huntersgates",SansNativeEvade.ROOT)==220
                    &&AbilityCooldowns.remainingTicks(p,"huntersgates",SansNativeEvade.MOVEMENT_RECOVERY)==160,
                    "Manual Reflex starts actual root220tick clock and shared160tick floor");
            t.check(t.nativeResult()==AttackResult.ResultType.MISSED&&!p.hurt(p.damageSources().mobAttack(t.attacker),4)&&p.getHealth()==health,
                    "Native DodgeAnimation rejects a real qualifying incoming hit");
            t.check(patch.getEntityState().attackResult(p.damageSources().magic())==AttackResult.ResultType.SUCCESS,
                    "Original native magic/bypass exclusions remain damageable during Reflex");
            float paid=patch.getStamina();t.check(!SansNativeEvade.requestReflex(p)&&patch.getStamina()==paid,"A current native action cannot extend or repay its dodge window");
            t.later(2,()->{
                t.check(t.nativeResult()==AttackResult.ResultType.MISSED,"The last permitted native Reflex tick remains eligible");
                t.later(1,()->{
                    t.check(t.nativeResult()==AttackResult.ResultType.SUCCESS,"At three elapsed server ticks the native evade has ended exactly");
                    t.check(AbilityCooldowns.isOnCooldown(p,"huntersgates",SansNativeEvade.ROOT),"Expiry preserves original root recovery");
                    t.close();h.succeed();
                });
            });
        }catch(RuntimeException|Error e){t.close();throw e;}
    }
    @GameTest(template="formation_arena",batch="class_native_reaction_79282ab81302",setupTicks=4,timeoutTicks=50)
    public static void onlyCompletedNewTranscendenceExtendsManualReflexToFiveTicks(GameTestHelper h){
        var t=new Fixture(h,100,PowerMastery.TRANSCENDENT);
        try{
            var p=t.f.player;SansQualificationFixture.newTranscendent(p);
            t.check(SansNativeEvade.requestReflex(p),"Actual independent completed qualification admits upgraded Reflex");
            t.later(4,()->{
                t.check(t.nativeResult()==AttackResult.ResultType.MISSED,"Qualified upgraded native Reflex retains its fifth permitted tick");
                t.later(1,()->{
                    t.check(t.nativeResult()==AttackResult.ResultType.SUCCESS,"New Transcendent Reflex ends at five elapsed server ticks");
                    t.close();h.succeed();
                });
            });
        }catch(RuntimeException|Error e){t.close();throw e;}
    }
    @GameTest(template="formation_arena",batch="class_native_reaction_afc16e38aa76",setupTicks=4,timeoutTicks=60)
    public static void phantomPaysBothNativeResourcesCommitsTellAndBoundsSafeBlink(GameTestHelper h){
        var t=new Fixture(h,65,PowerMastery.EXPERT);
        try{
            var p=t.f.player;var patch=EpicFightCapabilities.getServerPlayerPatch(p);var origin=p.position();
            t.attacker.discard();
            var ability=PowerCatalog.get().abilities().get("sans_phantom_step");t.check(ability!=null,"Authored Phantom root must exist in the native catalog");
            double before=HunterMana.current(p),price=Math.ceil(HunterMana.maximum(p)*.05);float stamina=patch.getStamina(),staminaPrice=patch.getMaxStamina()*.05f;
            HunterAbilityRegistry.cast(p,ability.name());
            t.check(HunterMana.current(p)==before-price&&AbilityCooldowns.remainingTicks(p,"huntersgates",ability.id())==240,
                    "Original native cast commits one exact5%mana debit and240tick cooldown");
            t.later(2,()->{
                t.check(p.position().distanceToSqr(origin)<.001&&Math.abs(patch.getStamina()-(stamina-staminaPrice))<.001,
                        "Paid native action consumes exact5%stamina while retaining the three-tick tell");
                t.check(t.nativeResult()==AttackResult.ResultType.SUCCESS,"The Phantom tell has no evade immunity");
                t.later(4,()->{
                    double distance=p.position().distanceToSqr(origin);
                    t.check(distance>1&&distance<=36.001&&t.nativeResult()==AttackResult.ResultType.MISSED,
                            "Actual loaded safe blink moves at mostsixblocks before bounded native evade: distanceSquared="+distance
                            +", result="+t.nativeResult()+", animation="+patch.getServerAnimator().animationPlayer.getRealAnimation());
                    t.later(3,()->{
                        t.check(t.nativeResult()==AttackResult.ResultType.SUCCESS&&HunterMana.current(p)==before-price,
                                "Phantom native immunity ends without repeated mana payment");
                        t.close();h.succeed();
                    });
                });
            });
        }catch(RuntimeException|Error e){t.close();throw e;}
    }
    @GameTest(template="formation_arena",batch="class_native_reaction_dfad286f8be6",setupTicks=4,timeoutTicks=80)
    public static void spatialCounterWaitsForActualNativeGuardAndPaysOnlyForSafeMovement(GameTestHelper h){
        var t=new Fixture(h,50,PowerMastery.ADVANCED);
        try{
            var p=t.f.player;var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));p.doTick();p.setOnGround(true);
            patch.getSkill(SkillSlots.GUARD).setSkill(yesman.epicfight.registry.entries.EpicFightSkills.GUARD.get());
            SansReactionPreferences.set(p,"spatial",true);
            var origin=p.position();double mana=HunterMana.current(p);int price=(int)Math.ceil(HunterMana.maximum(p)*.05);
            float health=p.getHealth();
            t.check(patch.getSkill(SkillSlots.GUARD).requestHold(patch,new net.minecraft.nbt.CompoundTag()),
                    "The original learned sword guard admits its native hold");
            p.hurt(p.damageSources().mobAttack(t.attacker),4);
            t.check(p.getHealth()==health&&p.position().equals(origin)&&HunterMana.current(p)==mana,
                    "Actual native block resolves before a spatial offer; it does not immediately move or charge during guard commitment");
            patch.resetHolding();
            t.later(20,()->{
                double distance=p.position().distanceToSqr(origin);
                t.check(distance>.25&&distance<=16&&HunterMana.current(p)==mana-price,
                        "Safe native recovery admits one at-mostfourblock movement and one exact5%mana payment; distance="+distance);
                t.check(AbilityCooldowns.isOnCooldown(p,"huntersgates",SansSpatialReversal.SPATIAL)
                        &&AbilityCooldowns.isOnCooldown(p,"huntersgates",SansNativeEvade.MOVEMENT_RECOVERY),
                        "Actual spatial movement starts native root recovery and the shared movement floor");
                float stamina=patch.getStamina();t.check(!SansNativeEvade.requestReflex(p)&&patch.getStamina()==stamina,
                        "Manual Reflex cannot bypass Spatial Counter's actual shared recovery");
                t.close();h.succeed();
            });
        }catch(RuntimeException|Error e){t.close();throw e;}
    }
    @GameTest(template="formation_arena",batch="class_native_reaction_cc946fc844d2",setupTicks=4,timeoutTicks=80)
    public static void soulReversalUsesRealNativeDeflectionAndHalfAttributedFireballDamage(GameTestHelper h){
        var t=new Fixture(h,45,PowerMastery.ADVANCED);
        LargeFireball projectile=EntityType.FIREBALL.create(h.getLevel());
        try{
            var p=t.f.player;double mana=HunterMana.current(p);int price=(int)Math.ceil(HunterMana.maximum(p)*.05);float health=p.getHealth();
            t.check(!SansSpatialReversal.requestReversal(p)&&HunterMana.current(p)==mana,"An unenabled reaction cannot arm or debit native mana");
            SansReactionPreferences.set(p,"reversal",true);
            t.attacker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);t.attacker.setHealth(1000);
            t.attacker.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            t.attacker.setPos(p.getX(),p.getY(),p.getZ()+6);
            var observation=ReflectionProbe.watch(t.attacker,p,projectile);
            t.check(SansSpatialReversal.requestReversal(p)&&HunterMana.current(p)==mana-price
                    &&AbilityCooldowns.remainingTicks(p,"huntersgates",SansSpatialReversal.REVERSAL)==300,
                    "Explicit six-tick response pays one5%native mana debit and its300tick recovery");
            projectile.setOwner(t.attacker);projectile.setPos(p.getX(),p.getEyeY(),p.getZ()+2);
            projectile.setDeltaMovement(0,0,-1.2);h.getLevel().addFreshEntity(projectile);
            t.later(3,()->{
                t.check(projectile.getOwner()==p&&p.getHealth()==health,
                        "An actual native projectile collision calls original deflect and transfers protected ownership to the paid defender");
                t.later(15,()->{
                    try{
                        t.check(t.attacker.getHealth()<1000&&observation.seen&&Math.abs(observation.amount-3)<.001,
                                "Reflected native six-damage fireball actually hits its hostile target at three damage before original armor; observed="+observation.amount);
                        t.check(observation.explosions==1&&observation.canceledExplosions==0&&observation.detonations==1,
                                "The live paid reflection retains its original native explosion");
                        t.check(HunterMana.current(p)==mana-price&&!SansSpatialReversal.requestReversal(p),
                                "The one-use armed response neither repeats payment nor bypasses native recovery");
                        projectile.discard();t.close();h.succeed();
                    }finally{observation.close();}
                });
            });
        }catch(RuntimeException|Error e){projectile.discard();t.close();throw e;}
    }
    @GameTest(template="formation_arena",batch="class_native_reaction_2c60395f5d27",setupTicks=4,timeoutTicks=80)
    public static void reflectedNativeFireballCannotResumeDamageAfterPaidOwnerSessionEnds(GameTestHelper h){
        var t=new Fixture(h,45,PowerMastery.ADVANCED);
        LargeFireball projectile=EntityType.FIREBALL.create(h.getLevel());
        try{
            var p=t.f.player;SansReactionPreferences.set(p,"reversal",true);
            t.attacker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);t.attacker.setHealth(1000);
            t.attacker.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            t.attacker.setPos(p.getX(),p.getY(),p.getZ()+6);
            var observation=ReflectionProbe.watch(t.attacker,p,projectile);
            t.check(SansSpatialReversal.requestReversal(p),"Actual paid native response arms before the stale-source test");
            projectile.setOwner(t.attacker);projectile.setPos(p.getX(),p.getEyeY(),p.getZ()+2);
            projectile.setDeltaMovement(0,0,-1.2);h.getLevel().addFreshEntity(projectile);
            t.later(3,()->{
                t.check(projectile.getOwner()==p,"The projectile actually transfers ownership through native deflection");
                var old=com.huntersandgates.power.PowerCombat.castSession(p);
                com.huntersandgates.power.PowerCombat.clear(p);
                var replacement=com.huntersandgates.power.PowerCombat.castSession(p);
                t.check(!old.equals(replacement)&&SansPassiveRules.awakened(p),"A fresh same-owner Sans session cannot inherit the old paid reflection");
                t.later(15,()->{
                    try{
                        t.check(observation.seen&&observation.amount==0&&t.attacker.getHealth()==1000,
                                "The same native fireball reaches its target but old-session impact and explosion damage remain denied"
                                        +"; seen="+observation.seen+", amount="+observation.amount+", health="+t.attacker.getHealth()
                                        +", projectile="+projectile.position()+", motion="+projectile.getDeltaMovement()+", age="+projectile.tickCount
                                        +", removed="+projectile.isRemoved()+", target="+t.attacker.position()+", bounds="+t.attacker.getBoundingBox()
                                        +", owner="+p.position()+", look="+p.getLookAngle()+", burning="+t.attacker.isOnFire()
                                        +", feet="+h.getLevel().getBlockState(t.attacker.blockPosition())+", damage="+observation.history);
                        t.check(observation.explosions==1&&observation.canceledExplosions==1&&observation.detonations==0
                                        &&projectile.isRemoved()&&!t.attacker.isOnFire()
                                        &&!h.getLevel().getBlockState(t.attacker.blockPosition()).is(net.minecraft.tags.BlockTags.FIRE),
                                "The same retired projectile's actual native explosion is canceled before detonation or ignition"
                                        +"; starts="+observation.explosions+", canceled="+observation.canceledExplosions+", detonations="+observation.detonations);
                        projectile.discard();t.close();h.succeed();
                    }finally{observation.close();}
                });
            });
        }catch(RuntimeException|Error e){projectile.discard();t.close();throw e;}
    }
    @GameTest(template="formation_arena",batch="class_native_reaction_8c4c23751dde",setupTicks=4,timeoutTicks=80)
    public static void unmarkedNativeFireballKeepsItsOriginalImpactAndExplosion(GameTestHelper h){
        var t=new Fixture(h,45,PowerMastery.ADVANCED);
        LargeFireball projectile=EntityType.FIREBALL.create(h.getLevel());
        var observation=ReflectionProbe.watch(t.attacker,t.f.player,projectile);
        try{
            var p=t.f.player;t.attacker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);t.attacker.setHealth(1000);
            t.attacker.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            t.attacker.setPos(p.getX(),p.getY(),p.getZ()+6);
            PowerCombat.clear(p);
            projectile.setOwner(p);projectile.setPos(p.getX(),p.getEyeY(),p.getZ()+2);
            projectile.setDeltaMovement(0,0,1.2);h.getLevel().addFreshEntity(projectile);
            t.later(15,()->{
                try{
                    t.check(observation.seen&&Math.abs(observation.amount-6)<.001&&t.attacker.getHealth()<1000,
                            "An ordinary unmarked fireball retains its actual native six-damage impact without a paid Sans session");
                    t.check(observation.explosions==1&&observation.canceledExplosions==0&&observation.detonations==1&&projectile.isRemoved(),
                            "The marked-source retirement hook leaves an ordinary native explosion intact");
                    t.close();h.succeed();
                }finally{observation.close();projectile.discard();}
            });
        }catch(RuntimeException|Error e){observation.close();projectile.discard();t.close();throw e;}
    }
    @GameTest(template="formation_arena",batch="class_native_reaction_1aebcf0ca7d1",setupTicks=4,timeoutTicks=180)
    public static void unbreakableSoulShortensActualNativeStaggerButPreservesKnockdown(GameTestHelper h){
        var baseline=new Fixture(h,77,PowerMastery.EXPERT,true);var qualified=new Fixture(h,78,PowerMastery.EXPERT);
        h.assertTrue(com.huntersandgates.classes.HunterAdvancements.definition(baseline.f.player).isEmpty()
                        &&com.huntersandgates.classes.HunterAdvancements.definition(qualified.f.player).filter(j->j.id().equals("judgment")).isPresent(),
                "The unclaimed native class baseline and actual level78 job isolate the earned stagger passive without a duplicate exclusive claim");
        var base=EpicFightCapabilities.getServerPlayerPatch(baseline.f.player);
        var strong=EpicFightCapabilities.getServerPlayerPatch(qualified.f.player);
        final long[] start={h.getLevel().getGameTime()};final int[] ended={0,0},phase={0};final boolean[] done={false};
        try{
            h.assertTrue(base.applyStun(yesman.epicfight.world.damagesource.StunType.LONG,.5f)
                    &&strong.applyStun(yesman.epicfight.world.damagesource.StunType.LONG,.5f),"Both real players enter the original native long stagger");
            h.onEachTick(()->{
                if(done[0])return;
                try{
                    base.updateEntityState();strong.updateEntityState();int elapsed=(int)(h.getLevel().getGameTime()-start[0]);
                    if(elapsed<1)return;
                    if(ended[0]==0&&!base.getEntityState().hurt())ended[0]=elapsed;
                    if(ended[1]==0&&!strong.getEntityState().hurt())ended[1]=elapsed;
                    if(ended[0]==0||ended[1]==0)return;
                    if(phase[0]==0){
                        h.assertTrue(ended[1]<ended[0]&&ended[1]<=Math.ceil(ended[0]*.85)+1,
                                "Qualified native stagger recovery is15%shorter within one-tick quantization; baseline="+ended[0]+", qualified="+ended[1]);
                        phase[0]=1;ended[0]=ended[1]=0;start[0]=h.getLevel().getGameTime();
                        h.assertTrue(base.applyStun(yesman.epicfight.world.damagesource.StunType.KNOCKDOWN,.5f)
                                &&strong.applyStun(yesman.epicfight.world.damagesource.StunType.KNOCKDOWN,.5f),"Native knockdown remains independently executable");
                    }else{
                        h.assertTrue(ended[0]==ended[1],"Unbreakable never shortens original native knockdown: baseline="+ended[0]+", qualified="+ended[1]);
                        done[0]=true;baseline.close();qualified.close();h.succeed();
                    }
                }catch(RuntimeException|Error e){done[0]=true;baseline.close();qualified.close();throw e;}
            });
        }catch(RuntimeException|Error e){baseline.close();qualified.close();throw e;}
    }
    /** Observe real vanilla projectile damage after the production source modifier. */
    public static final class ReflectionProbe implements AutoCloseable {
        private static final java.util.Map<java.util.UUID,ReflectionProbe> WATCHES=new java.util.HashMap<>();
        private static boolean registered;
        private final java.util.UUID target,owner;private final LargeFireball projectile;boolean seen;float amount;
        int explosions,canceledExplosions,detonations;
        private final java.util.List<String> history=new java.util.ArrayList<>();
        private ReflectionProbe(java.util.UUID target,java.util.UUID owner,LargeFireball projectile){this.target=target;this.owner=owner;this.projectile=projectile;}
        static ReflectionProbe watch(LivingEntity target,LivingEntity owner,LargeFireball projectile){
            if(!registered){net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(ReflectionProbe.class);registered=true;}
            var probe=new ReflectionProbe(target.getUUID(),owner.getUUID(),projectile);WATCHES.put(target.getUUID(),probe);return probe;
        }
        static void closeFor(LivingEntity target){var probe=WATCHES.get(target.getUUID());if(probe!=null)probe.close();}
        @net.neoforged.bus.api.SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
        public static void incoming(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event){
            var probe=WATCHES.get(event.getEntity().getUUID());var source=event.getSource();
            if(probe!=null&&!probe.seen&&source.is(DamageTypes.FIREBALL)&&source.getDirectEntity()==probe.projectile
                    &&source.getEntity()!=null&&source.getEntity().getUUID().equals(probe.owner)){
                probe.amount=event.getAmount();probe.seen=true;
            }
        }
        @net.neoforged.bus.api.SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST,receiveCanceled=true)
        public static void trace(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event){
            var probe=WATCHES.get(event.getEntity().getUUID());if(probe==null||probe.history.size()>=24)return;
            var source=event.getSource();var direct=source.getDirectEntity();
            probe.history.add(source.getMsgId()+":"+event.getAmount()+":"+event.isCanceled()+":"
                    +(direct==null?"none":direct.getClass().getSimpleName())+":health="+event.getEntity().getHealth());
        }
        @net.neoforged.bus.api.SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST,receiveCanceled=true)
        public static void explosion(net.neoforged.neoforge.event.level.ExplosionEvent.Start event){
            for(var probe:WATCHES.values())if(event.getExplosion().getDirectSourceEntity()==probe.projectile){
                probe.explosions++;if(event.isCanceled())probe.canceledExplosions++;
            }
        }
        @net.neoforged.bus.api.SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
        public static void detonated(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event){
            for(var probe:WATCHES.values())if(event.getExplosion().getDirectSourceEntity()==probe.projectile)probe.detonations++;
        }
        @Override public void close(){WATCHES.remove(target,this);}
    }
}
