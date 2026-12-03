package com.huntersandgates.families.sans.gametest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentHallTestAccess;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentSessionTestAccess;
import com.huntersandgates.families.sans.gametest.mixin.JudgmentStoreTestAccess;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** A synthetic PRIOR practice certificate admits the real restraint encounter.
 * No current objective, attunement, native job or Authority grant is seeded.
 * This is protection/admission acceptance, not a full higher-trial playthrough. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class JudgmentHigherTrialGameTests {
    @GameTest(template="formation_arena",batch="judgment_authority_sanctuary",setupTicks=4,timeoutTicks=600)
    public static void announcedSanctuaryRejectsActualNativeOffenseBeforePaymentAndCannotGrantAuthority(GameTestHelper h){
        var f=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);var p=f.player;
        boolean[] closed={false},checked={false};
        Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;
            try{JudgmentHallTestAccess.leave(p,false);}finally{try{f.acknowledgeNativeTeleports();}finally{f.close();}}
        };
        h.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner runner){cleanup.run();}
        });
        var nativeState=f.state();nativeState.Player=false;nativeState.Level=nativeState.prevLevel=100;
        var ground=h.absolutePos(new BlockPos(8,1,8));h.getLevel().setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
        p.setPos(ground.getX()+.5,ground.getY()+1,ground.getZ()+.5);p.setNoGravity(false);p.setOnGround(true);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
        EpicFightCapabilities.getServerPlayerPatch(p).toEpicFightMode(false);
        PowerProfiles.ensureAwakening(p);
        NativeHunterAccess.learn(p,PowerCatalog.get().abilities().get("sans_bone_lance").name());
        var previous=new JudgmentTrialProgress(p.getUUID(),JudgmentTrialProgress.Trial.AUTHORITY.bit(),null,null,0);
        p.setData(JudgmentStoreTestAccess.state().get(),previous.encode());
        nativeState.MP=HunterMana.maximum(p);nativeState.syncPlayerVariables(p);
        String entered=practice(p,JudgmentTrialProgress.Trial.AUTHORITY);
        h.assertTrue(p.level().dimension().equals(JudgmentHall.DIMENSION),"Actual authored restraint practice admission: "+entered);
        var session=(JudgmentSessionTestAccess)JudgmentHallTestAccess.sessions().get(p.getServer());
        h.assertTrue(session!=null&&session.chamber()==JudgmentTrialRules.Chamber.RESTRAINT&&session.enemies().size()==4,
                "Practice creates the four actual server-owned restraint guardians");
        var guardians=List.copyOf(session.enemies().values());
        for(var mob:guardians){mob.setNoAi(true);mob.getNavigation().stop();}
        Set<Long> chunks=new TreeSet<>();
        for(var mob:guardians)for(int x=mob.chunkPosition().x-2;x<=mob.chunkPosition().x+2;x++)for(int z=mob.chunkPosition().z-2;z<=mob.chunkPosition().z+2;z++)
            chunks.add(net.minecraft.world.level.ChunkPos.asLong(x,z));
        for(long chunk:chunks)p.serverLevel().getChunk(net.minecraft.world.level.ChunkPos.getX(chunk),net.minecraft.world.level.ChunkPos.getZ(chunk),ChunkStatus.FULL,true);
        f.acknowledgeNativeTeleports();
        h.onEachTick(()->{
            if(closed[0])return;
            f.acknowledgeNativeTeleports();
            p.doTick();
            if(!checked[0]&&guardians.stream().anyMatch(JudgmentHall::protectedTarget)){
                h.assertTrue(guardians.stream().allMatch(Mob::isAlive)&&guardians.stream().allMatch(JudgmentHall::protectedTarget),
                        "The announced interval protects exactly the live room's owned guardians");
                h.assertTrue(guardians.stream().noneMatch(m->NativeHunterAccess.isValidTarget(p,m)),
                        "Ordinary native target admission recognizes the sanctuary protection");
                h.assertTrue(JudgmentHall.permitsAbilityAdmission(p,"sans_blaster_shield")
                        &&JudgmentHall.permitsAbilityAdmission(p,"sans_instinctive_dodge")
                        &&JudgmentHall.permitsAbilityAdmission(p,"sans_phantom_step"),
                        "Actual non-damaging shields, native evasion and movement retain sanctuary admission");
                var patch=EpicFightCapabilities.getServerPlayerPatch(p);
                var combo=patch.getSkill(yesman.epicfight.skill.SkillSlots.COMBO_ATTACKS);float stamina=patch.getStamina();
                h.assertTrue(combo.getSkill()!=null&&!combo.requestCasting(patch,new net.minecraft.nbt.CompoundTag())&&patch.getStamina()==stamina,
                        "Original native combo admission is refused before attack execution and stamina consumption");
                var arrow=net.minecraft.world.entity.EntityType.ARROW.create(p.serverLevel());
                h.assertTrue(arrow!=null,"The real native projectile type exists");arrow.setOwner(p);arrow.setPos(p.getEyePosition());
                h.assertTrue(!p.serverLevel().addFreshEntity(arrow),"Owner projectiles cannot enter the protected native room");arrow.discard();
                double mana=HunterMana.current(p);
                h.assertTrue(!AbilityCooldowns.isOnCooldown(p,"huntersgates","sans_bone_lance"),"No prior lance cooldown masks admission");
                HunterAbilityRegistry.cast(p,PowerCatalog.get().abilities().get("sans_bone_lance").name());
                h.assertTrue(HunterMana.current(p)==mana&&!AbilityCooldowns.isOnCooldown(p,"huntersgates","sans_bone_lance"),
                        "Real offensive admission is refused before mana payment or cooldown");
                h.assertTrue(!SansQualification.trueAuthority(p)&&!SansQualification.godQualified(p),
                        "A synthetic prior practice certificate is never native qualification");
                checked[0]=true;
            }
            if(checked[0]&&!p.level().dimension().equals(JudgmentHall.DIMENSION)){
                h.assertTrue(JudgmentTrialStore.read(p).orElseThrow().equals(previous),"Failed restraint practice never changes certificates or grants rewards");
                h.assertTrue(!SansQualification.trueAuthority(p)&&nativeState.JOB==0,"Practice cannot grant Authority or a shadow native job");
                cleanup.run();h.succeed();
            }
        });
    }

    @GameTest(template="formation_arena",batch="judgment_authority_restraint",setupTicks=4,timeoutTicks=1800)
    public static void actualMixedDamageTimedSanctuariesAndGuardianDeathsAdvanceOnlyTheLiveAttempt(GameTestHelper h){
        var f=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);var p=f.player;
        var previous=new JudgmentTrialProgress(p.getUUID(),JudgmentTrialProgress.Trial.AUTHORITY.bit(),null,null,0);
        boolean[] closed={false},protectedLastTick={false};int[] casts={0},intervals={0},protectedTicks={0};long[] actionAt={-1000};
        Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;
            try{JudgmentHallTestAccess.leave(p,false);}finally{try{f.acknowledgeNativeTeleports();}finally{f.close();}}
        };
        h.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner runner){cleanup.run();}
        });
        var state=f.state();state.Player=false;state.Level=state.prevLevel=100;state.Strength=100;
        var ground=h.absolutePos(new BlockPos(8,1,8));h.getLevel().setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
        p.setPos(ground.getX()+.5,ground.getY()+1,ground.getZ()+.5);p.setNoGravity(false);p.setOnGround(true);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));PowerProfiles.ensureAwakening(p);
        for(String id:List.of("sans_bone_lance","gaster_blaster"))NativeHunterAccess.learn(p,PowerCatalog.get().abilities().get(id).name());
        p.setData(JudgmentStoreTestAccess.state().get(),previous.encode());
        state.Mana=HunterMana.maximum(p);state.MP=state.Mana;state.syncPlayerVariables(p);
        String entered=practice(p,JudgmentTrialProgress.Trial.AUTHORITY);
        h.assertTrue(p.level().dimension().equals(JudgmentHall.DIMENSION),"Actual restraint practice admission: "+entered);
        var initial=(JudgmentSessionTestAccess)JudgmentHallTestAccess.sessions().get(p.getServer());
        var guardians=List.copyOf(initial.enemies().values());
        for(var mob:guardians){mob.setNoAi(true);mob.getNavigation().stop();}
        Set<Long> chunks=new TreeSet<>();
        for(var mob:guardians)for(int x=mob.chunkPosition().x-2;x<=mob.chunkPosition().x+2;x++)for(int z=mob.chunkPosition().z-2;z<=mob.chunkPosition().z+2;z++)
            chunks.add(net.minecraft.world.level.ChunkPos.asLong(x,z));
        for(long chunk:chunks)p.serverLevel().getChunk(net.minecraft.world.level.ChunkPos.getX(chunk),net.minecraft.world.level.ChunkPos.getZ(chunk),ChunkStatus.FULL,true);
        f.acknowledgeNativeTeleports();long started=p.level().getGameTime();
        h.onEachTick(()->{
            if(closed[0])return;
            f.acknowledgeNativeTeleports();
            var session=(JudgmentSessionTestAccess)JudgmentHallTestAccess.sessions().get(p.getServer());
            h.assertTrue(session!=null&&p.level().dimension().equals(JudgmentHall.DIMENSION),"The continuous practice encounter remains active");
            if(session.chamber()==JudgmentTrialRules.Chamber.RESISTANCE){
                h.assertTrue(casts[0]>=2&&intervals[0]==2&&protectedTicks[0]>=118,"Both actual sanctuary intervals and mixed paid roots were observed");
                h.assertTrue(guardians.stream().noneMatch(Mob::isAlive),"All four original guardians actually died");
                h.assertTrue(p.level().getGameTime()-started>=1320,"Sanctuary time does not replace sixty seconds of live combat");
                h.assertTrue(JudgmentTrialStore.read(p).orElseThrow().equals(previous),"Practice advances only its in-memory live proof");
                JudgmentHallTestAccess.leave(p,false);f.acknowledgeNativeTeleports();
                h.assertTrue(JudgmentTrialStore.read(p).orElseThrow().equals(previous),"Leaving preserves exactly the earlier certificate");
                String restarted=practice(p,JudgmentTrialProgress.Trial.AUTHORITY);f.acknowledgeNativeTeleports();
                var restart=(JudgmentSessionTestAccess)JudgmentHallTestAccess.sessions().get(p.getServer());
                h.assertTrue(restart!=null&&restart.chamber()==JudgmentTrialRules.Chamber.RESTRAINT&&restart.enemies().size()==4,
                        "A continuous rematch starts from restraint with fresh real guardians: "+restarted);
                h.assertTrue(!SansQualification.trueAuthority(p)&&state.JOB==0,"No practice objective grants Authority or assigns a native job");
                cleanup.run();h.succeed();return;
            }
            h.assertTrue(session.chamber()==JudgmentTrialRules.Chamber.RESTRAINT,"Only the actual first room may run before its objective completion");
            var mobs=session.enemies().values().stream().filter(Mob::isAlive).toList();
            if(mobs.isEmpty())return;
            boolean protectedNow=mobs.stream().anyMatch(JudgmentHall::protectedTarget);
            if(protectedNow){
                if(!protectedLastTick[0])intervals[0]++;protectedLastTick[0]=true;protectedTicks[0]++;return;
            }
            protectedLastTick[0]=false;
            for(var mob:mobs){mob.setNoAi(true);mob.setDeltaMovement(Vec3.ZERO);}
            if(!p.serverLevel().isPositionEntityTicking(p.blockPosition())||mobs.stream().anyMatch(m->m.tickCount==0))return;
            p.doTick();p.setOnGround(true);long now=p.level().getGameTime();
            boolean mixedDamage=JudgmentHallTestAccess.status(p).contains("; 2/2 attack branches;");
            var target=mobs.getFirst();double distance=mixedDamage?1.8:5;int cx=JudgmentArenaLayout.center(JudgmentTrialRules.Chamber.RESTRAINT.ordinal());
            p.setPos(cx+.5,JudgmentArenaLayout.FEET,-1.5);target.setPos(cx+.5,JudgmentArenaLayout.FEET,-1.5+distance);
            p.setYRot(0);p.setXRot(0);p.setYHeadRot(0);EpicFightCapabilities.getServerPlayerPatch(p).setModelYRot(0,true);
            if(casts[0]<2){
                if(now-actionAt[0]<45||NativeActionCastGate.reason(p)!=null)return;
                String id=List.of("sans_bone_lance","gaster_blaster").get(casts[0]);
                p.lookAt(EntityAnchorArgument.Anchor.EYES,target.getEyePosition());p.setYHeadRot(p.getYRot());
                double mana=HunterMana.current(p);boolean handled=HunterAbilityRegistry.cast(p,PowerCatalog.get().abilities().get(id).name());
                h.assertTrue(handled&&HunterMana.current(p)<mana,"The registered native technique pays its real cost: "+id);
                casts[0]++;actionAt[0]=now;
            }else if(mixedDamage&&now-actionAt[0]>=12){actionAt[0]=now;p.attack(target);}
        });
        h.runAfterDelay(1790,()->{if(!closed[0]){String status=JudgmentHallTestAccess.status(p);cleanup.run();h.fail("Real restraint did not complete: "+status);}});
    }

    @GameTest(template="formation_arena",batch="judgment_ascension_native_weapon",setupTicks=4,timeoutTicks=300)
    public static void commandCreditsActualHeldNativeWeaponDamageButNotBareHands(GameTestHelper h){
        var f=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);var p=f.player;
        boolean[] closed={false},unarmedObserved={false};long[] unarmedAt={-1};
        Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;
            try{JudgmentHallTestAccess.leave(p,false);}finally{try{f.acknowledgeNativeTeleports();}finally{f.close();}}
        };
        h.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo a,GameTestInfo b,GameTestRunner runner){cleanup.run();}
        });
        var state=f.state();state.Player=false;state.Level=state.prevLevel=100;
        var ground=h.absolutePos(new BlockPos(8,1,8));h.getLevel().setBlockAndUpdate(ground,Blocks.STONE.defaultBlockState());
        p.setPos(ground.getX()+.5,ground.getY()+1,ground.getZ()+.5);p.setNoGravity(false);p.setOnGround(true);
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);PowerProfiles.ensureAwakening(p);
        var previous=new JudgmentTrialProgress(p.getUUID(),JudgmentTrialProgress.Trial.ASCENSION.bit(),null,null,0);
        p.setData(JudgmentStoreTestAccess.state().get(),previous.encode());
        String entered=practice(p,JudgmentTrialProgress.Trial.ASCENSION);
        h.assertTrue(p.level().dimension().equals(JudgmentHall.DIMENSION),"Actual Command practice admission: "+entered);
        var session=(JudgmentSessionTestAccess)JudgmentHallTestAccess.sessions().get(p.getServer());
        h.assertTrue(session!=null&&session.chamber()==JudgmentTrialRules.Chamber.COMMAND,"Fresh Ascension practice begins in its real Command room");
        var guardians=List.copyOf(session.enemies().values());var target=guardians.getFirst();
        Set<Long> chunks=new TreeSet<>();
        for(var mob:guardians){
            mob.setNoAi(true);mob.getNavigation().stop();
            for(int x=mob.chunkPosition().x-2;x<=mob.chunkPosition().x+2;x++)for(int z=mob.chunkPosition().z-2;z<=mob.chunkPosition().z+2;z++)
                chunks.add(net.minecraft.world.level.ChunkPos.asLong(x,z));
        }
        for(long chunk:chunks)p.serverLevel().getChunk(net.minecraft.world.level.ChunkPos.getX(chunk),net.minecraft.world.level.ChunkPos.getZ(chunk),ChunkStatus.FULL,true);
        f.acknowledgeNativeTeleports();long started=p.level().getGameTime();
        h.onEachTick(()->{
            if(closed[0])return;
            f.acknowledgeNativeTeleports();p.doTick();p.setOnGround(true);
            if(!p.serverLevel().isPositionEntityTicking(p.blockPosition())||target.tickCount==0||p.level().getGameTime()-started<20)return;
            int cx=JudgmentArenaLayout.center(JudgmentTrialRules.Chamber.COMMAND.ordinal());
            p.setPos(cx+.5,JudgmentArenaLayout.FEET,-1.5);target.setPos(cx+.5,JudgmentArenaLayout.FEET,.3);target.setDeltaMovement(Vec3.ZERO);
            p.setYRot(0);p.setXRot(0);p.setYHeadRot(0);
            if(!unarmedObserved[0]){
                float health=target.getHealth();p.attack(target);
                h.assertTrue(target.getHealth()<health,"The bare-hand comparison is an actual native damaging attack");
                h.assertTrue(JudgmentHallTestAccess.status(p).contains("; 0/3 native weapon outcomes;"),"Real bare-hand damage earns no Command weapon witness");
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
                var capability=EpicFightCapabilities.getItemStackCapability(p.getMainHandItem());
                h.assertTrue(capability instanceof yesman.epicfight.world.capabilities.item.WeaponCapability&&!capability.isEmpty(),
                        "The ordinary sword has its actual registered native weapon capability");
                unarmedObserved[0]=true;unarmedAt[0]=p.level().getGameTime();return;
            }
            if(p.level().getGameTime()-unarmedAt[0]<24)return;
            float health=target.getHealth();p.attack(target);
            h.assertTrue(target.getHealth()<health,"The held native sword delivers an actual damaging attack");
            h.assertTrue(JudgmentHallTestAccess.status(p).contains("; 1/3 native weapon outcomes;"),"Real native weapon damage earns exactly one Command witness");
            h.assertTrue(JudgmentTrialStore.read(p).orElseThrow().equals(previous)&&!SansQualification.godQualified(p),"An isolated practice weapon outcome cannot grant qualification");
            cleanup.run();h.succeed();
        });
    }
    private static String practice(net.minecraft.server.level.ServerPlayer player,JudgmentTrialProgress.Trial trial){
        try{
            var method=JudgmentHall.class.getDeclaredMethod("practice",net.minecraft.server.level.ServerPlayer.class,JudgmentTrialProgress.Trial.class);
            method.setAccessible(true);return (String)method.invoke(null,player,trial);
        }catch(ReflectiveOperationException failure){throw new AssertionError("Native practice admission could not be invoked",failure);}
    }
}
