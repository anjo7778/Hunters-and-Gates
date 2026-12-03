package com.huntersandgates.test;

import com.huntersandgates.monster.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.entity.HunterEntity;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeMonsterPhysicalGameTests {
    private static final org.slf4j.Logger LOGGER=org.slf4j.LoggerFactory.getLogger(NativeMonsterPhysicalGameTests.class);
    private static final TicketType<UUID> FIXTURE_TICKET=TicketType.create("hg_monster_physical_fixture",UUID::compareTo);
    private static void cleanup(GameTestHelper helper,Runnable task) {
        helper.testInfo.addListener(new GameTestListener() {
            private boolean closed;
            private void close(){if(!closed){closed=true;task.run();}}
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){
                LOGGER.error("Native physical test {} failed: {}",info.getTestName(),info.getError());close();
            }
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close();}
        });
    }
    private static MonsterSocietyState state(GameTestHelper helper,BlockPos pos,MonsterSocietyState.Species species) {
        var state=new MonsterSocietyState(helper.getLevel().getSeed(),0);
        state.found(MonsterSocietyState.Region.atBlock(pos.getX(),pos.getZ()),species,0); return state;
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void physicalGuardRetainsNativeInjuryAcrossReleaseAndNbt(GameTestHelper h){
        var level=h.getLevel(); var pos=h.absolutePos(new BlockPos(2,2,2));
        var home=MonsterSocietyState.Region.atBlock(pos.getX(),pos.getZ()); var state=state(h,pos,MonsterSocietyState.Species.ORC);
        var lease=state.reservePresence(home).orElseThrow();
        var guard=MonsterGuardEntity.create(level,lease,state.presenceHealth(home));
        guard.setNoAi(true);guard.setNoGravity(true);guard.setPos(Vec3.atBottomCenterOf(pos));
        h.assertTrue(level.addFreshEntity(guard),"The conserved entity joined the actual level");cleanup(h,guard::discard);
        var identity=state.presenceVitals(home).orElseThrow().individualId();
        guard.hurt(level.damageSources().generic(),7);
        h.assertTrue(guard.getHealth()>0&&guard.getHealth()<guard.getMaxHealth(),"Real accepted native damage injured the sentry");
        h.assertTrue(MonsterGuardRuntime.finish(state,guard),"A live release is settled once");
        float ratio=state.presenceHealth(home);guard.discard();
        var tag=new MonsterSocietySavedData(state).save(new CompoundTag(),level.registryAccess());
        var restored=MonsterSocietySavedData.load(tag,level.registryAccess());
        var next=restored.state().reservePresence(home).orElseThrow();
        var returned=MonsterGuardEntity.create(level,next,restored.state().presenceHealth(home));cleanup(h,returned::discard);
        h.assertTrue(!next.id().equals(lease.id())&&restored.state().presenceVitals(home).orElseThrow().individualId().equals(identity),
                "A new native lease keeps the survivor identity while rejecting old callbacks");
        h.assertTrue(Math.abs(returned.getHealth()/returned.getMaxHealth()-ratio)<.002F&&ratio<1,
                "Release and native NBT reload cannot fully heal an injured guard");
        h.assertTrue(!restored.state().settlePresence(home,lease.id(),false)&&restored.state().presence(home).isPresent(),
                "A stale death cannot consume the returning survivor");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void physicalCoreDeathDebitsOneLeaderAndPreservesDispersal(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(2,2,2));var home=MonsterSocietyState.Region.atBlock(pos.getX(),pos.getZ());
        var state=state(h,pos,MonsterSocietyState.Species.ORC);
        while(state.completedDay()<14)state.advance(14,32);
        var colony=state.colony(home).orElseThrow();var settlement=state.settlement(home).orElseThrow();
        int total=state.summary().population()+state.dispersedSurvivors();
        var lease=state.reservePresence(home).orElseThrow();
        var core=MonsterSettlementEntity.create(level,colony,settlement);core.setNoGravity(true);core.setPos(Vec3.atBottomCenterOf(pos));
        cleanup(h,core::discard);h.assertTrue(level.addFreshEntity(core),"Actual living core admitted");
        core.hurt(level.damageSources().generic(),10_000);
        h.assertTrue(core.confirmedDead()&&MonsterGuardRuntime.synchronizeCore(state,core),"Native accepted death reaches saved core integrity");
        h.assertTrue(state.colony(home).orElseThrow().extinct()&&state.settlement(home).orElseThrow().destroyed(),"The real leader's death ends this colony");
        h.assertTrue(!MonsterGuardRuntime.synchronizeCore(state,core),"Repeated death observation changes nothing");
        h.assertTrue(state.settlePresence(home,lease.id(),true),"Surviving distant sentry is released after its home collapses");
        h.assertTrue(state.summary().population()+state.dispersedSurvivors()==total-1,"Only one leader died; every other member remains managed or explicitly dispersed");
        var restored=MonsterSocietySavedData.load(new MonsterSocietySavedData(state).save(new CompoundTag(),level.registryAccess()),level.registryAccess());
        h.assertTrue(restored.healthy(level.getSeed())&&restored.state().dispersedSurvivors()==state.dispersedSurvivors(),"Native NBT preserves the collapse without inventing casualties or rebuilding the dead leader");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void physicalNavigationRejectsUnloadedTerrainWithoutLoadingIt(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(1,2,1));var state=state(h,pos,MonsterSocietyState.Species.BEAST);
        var home=MonsterSocietyState.Region.atBlock(pos.getX(),pos.getZ());var guard=MonsterGuardEntity.create(level,state.reservePresence(home).orElseThrow());
        cleanup(h,guard::discard);guard.setPos(Vec3.atBottomCenterOf(pos));guard.setOnGround(true);
        BlockPos distant=new BlockPos(27_000_000,80,27_000_000);int cx=Math.floorDiv(distant.getX(),16),cz=Math.floorDiv(distant.getZ(),16);
        h.assertTrue(level.getChunkSource().getChunkNow(cx,cz)==null,"The remote terrain is unavailable before pathfinding");
        h.assertTrue(guard.getNavigation().createPath(distant,1)==null&&!MonsterTerrain.loadedArea(level,distant,2)
                &&MonsterTerrain.surface(level,distant.getX(),distant.getZ())==null,"Pathfinding, site survey and placement fail closed at unloaded terrain");
        h.assertTrue(level.getChunkSource().getChunkNow(cx,cz)==null,"Those checks did not generate or force-load the remote chunk");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=60)
    public static void realExceptionalGuardDiesWithoutResurrectionOrExtraPopulation(GameTestHelper h){
        var state=new MonsterSocietyState(0,0);state.found(new MonsterSocietyState.Region(0,0),MonsterSocietyState.Species.INSECTOID,0);
        while(state.completedDay()<120)state.advance(120,32);
        var colony=state.colonies().stream().filter(c->state.elite(c.region()).filter(MonsterSocietyState.Elite::alive).isPresent()
                &&state.castes(c.region()).exceptional()>0&&c.stock()>0).findFirst().orElseThrow();
        var home=colony.region();var elite=state.elite(home).orElseThrow();int total=state.summary().population();
        MonsterPresences.Lease lease=null;
        for(int i=0;i<3;i++){
            lease=state.reservePresence(home).orElseThrow();
            if(lease.role()==MonsterPresences.Role.EXCEPTIONAL)break;
            h.assertTrue(state.cancelPresence(home,lease.id()),"Ordinary admission can be cleanly canceled while selecting the known champion fixture");
        }
        h.assertTrue(lease!=null&&lease.role()==MonsterPresences.Role.EXCEPTIONAL&&state.summary().population()==total,
                "The emerged champion is reserved from its real roster rather than created anew");
        h.assertTrue(state.presenceVitals(home).orElseThrow().individualId().equals(elite.id())&&state.castes(home).exceptional()==0,
                "Its original elite identity leaves abstract home defense while physically projected");
        var projected=MonsterSocietyState.decode(state.encode());
        h.assertTrue(projected.presence(home).orElseThrow().equals(lease)&&projected.elite(home).orElseThrow().alive(),
                "Checkpoint validation permits the one real champion to be away from home");
        var guard=MonsterGuardEntity.create(h.getLevel(),lease,state.presenceHealth(home));guard.individualId(elite.id());
        guard.setNoAi(true);guard.setNoGravity(true);guard.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2,2,2))));
        cleanup(h,guard::discard);h.assertTrue(h.getLevel().addFreshEntity(guard),"Exceptional physical body joins natively");
        h.assertTrue(guard.getMaxHealth()>MonsterPresences.profile(colony.species(),MonsterPresences.Role.DEFENDER).health()
                &&guard.individualId().equals(elite.id()),"The existing rare individual gets its distinct physical capabilities and synchronized identity");
        var beforeTactics=state.encode();
        guard.setHealth(guard.getMaxHealth()*.25F);
        h.assertTrue(MonsterGuardRuntime.refreshExceptionalTactics(state,guard)
                &&guard.elitePosture()==com.huntersandgates.monster.EliteTactics.Posture.RECOVER
                &&guard.retreating()&&java.util.Arrays.equals(beforeTactics,state.encode()),
            "The real injured exceptional individual chooses self-preservation, without minting resources or another entity");
        guard.individualId(java.util.UUID.randomUUID());
        h.assertTrue(!MonsterGuardRuntime.refreshExceptionalTactics(state,guard),
            "Copied-looking physical identity cannot obtain an exceptional tactical order");
        guard.individualId(elite.id());
        guard.hurt(h.getLevel().damageSources().generic(),10_000);
        h.assertTrue(guard.confirmedDead()&&MonsterGuardRuntime.finish(state,guard),"Actual native exceptional death settles");
        h.assertTrue(state.summary().population()==total-1&&!state.elite(home).orElseThrow().alive()
                &&!MonsterGuardRuntime.finish(state,guard),"One death consumes exactly one champion and cannot replay");
        var reloaded=MonsterSocietyState.decode(state.encode());
        h.assertTrue(reloaded.recoverPresences()==0&&!reloaded.elite(home).orElseThrow().alive(),"Reload cannot resurrect the fallen exceptional monster");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void nativeSourceAttributesScaleBodiesWithoutHealingTheCore(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(2,2,2));var home=MonsterSocietyState.Region.atBlock(pos.getX(),pos.getZ());
        var state=state(h,pos,MonsterSocietyState.Species.ORC);while(state.completedDay()<14)state.advance(14,32);
        var sample=new MonsterDisasters.CombatProfile(400,24,.3,10);
        var lease=state.reservePresence(home).orElseThrow();var guard=MonsterGuardEntity.create(level,lease,.6F);cleanup(h,guard::discard);
        guard.nativeProfile(sample,.6F);
        h.assertTrue(Math.abs(guard.getMaxHealth()-500)<.01&&Math.abs(guard.getHealth()-300)<.01
                &&Math.abs(guard.getAttributeValue(Attributes.ATTACK_DAMAGE)-24)<.01,
                "Automatic role attributes derive from authenticated native source attributes and retain the saved injury fraction");
        guard.nativeProfile(new MonsterDisasters.CombatProfile(400,0,.3,10),.6F);
        h.assertTrue(Math.abs(guard.getAttributeValue(Attributes.ATTACK_DAMAGE)
                -MonsterPresences.profile(lease.species(),lease.role()).damage())<.01&&Math.abs(guard.getHealth()-300)<.01,
                "A native source with procedure-owned damage uses the documented species role damage fallback without healing");
        var core=MonsterSettlementEntity.create(level,state.colony(home).orElseThrow(),state.settlement(home).orElseThrow());
        core.nativeProfile(sample);core.setNoGravity(true);core.setPos(Vec3.atBottomCenterOf(pos));cleanup(h,core::discard);
        h.assertTrue(level.addFreshEntity(core),"Scaled core body joined");
        int before=state.settlement(home).orElseThrow().integrity();core.hurt(level.damageSources().generic(),50);
        h.assertTrue(MonsterGuardRuntime.synchronizeCore(state,core),"Real high-health core damage becomes saved normalized integrity");
        double damaged=state.settlementIntegrity(home);float injured=core.getHealth();
        h.assertTrue(damaged<before&&damaged>0,"Native damage debits part of a stronger core without destroying an unrelated roster");
        for(int i=0;i<50;i++)h.assertTrue(!MonsterGuardRuntime.synchronizeCore(state,core),"An unchanged native health sample must not replay its damage");
        h.assertTrue(Math.abs(core.getHealth()-injured)<.01,"Repeated synchronization neither heals nor erodes native health");
        core.invulnerableTime=0;core.hurt(level.damageSources().generic(),.05F);
        h.assertTrue(MonsterGuardRuntime.synchronizeCore(state,core)&&state.settlementIntegrity(home)<damaged
                &&damaged-state.settlementIntegrity(home)<.1,"A tiny accepted native hit remains fractional instead of costing a full unit of high-rank core integrity");
        damaged=state.settlementIntegrity(home);
        var reloaded=MonsterSocietyState.decode(state.encode());
        var again=MonsterSettlementEntity.create(level,reloaded.colony(home).orElseThrow(),reloaded.settlement(home).orElseThrow());cleanup(h,again::discard);
        again.nativeProfile(sample);
        again.savedIntegrity(reloaded.settlementIntegrity(home),reloaded.settlement(home).orElseThrow().maxIntegrity());
        h.assertTrue(Math.abs(again.getHealth()/again.getMaxHealth()-(float)damaged/before)<.002F,
                "Recreating the scaled noSave core uses persisted injury, not a fresh full-health body");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=12_000,batch="monster_physical_movement")
    public static void injuredGuardActuallyFleesNativeHunter(GameTestHelper h){
        var level=h.getLevel();var center=h.absolutePos(new BlockPos(4,40,4));
        // Deliberate disposable test arena, above other test structures. Production code never creates this terrain.
        List<net.minecraft.world.level.ChunkPos> requested=new ArrayList<>();var token=UUID.randomUUID();
        for(int cx=Math.floorDiv(center.getX()-48,16);cx<=Math.floorDiv(center.getX()+48,16);cx++)
            for(int cz=Math.floorDiv(center.getZ()-48,16);cz<=Math.floorDiv(center.getZ()+48,16);cz++){
                var chunk=new net.minecraft.world.level.ChunkPos(cx,cz);
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET,chunk,2,token,true);requested.add(chunk);
            }
        // Separate ticket identity: cleanup must not remove a following GameTest batch's shared forced flag.
        cleanup(h,()->requested.forEach(chunk->level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,chunk,2,token,true)));
        // Do not synchronously block a ticking GameTest server on fresh chunk generation.
        h.startSequence().thenWaitUntil(()->h.assertTrue(MonsterTerrain.loadedArea(level,center,48),"Disposable navigation terrain is loaded"))
                .thenExecute(()->startFleeAfterLoaded(h,center));
    }
    private static void startFleeAfterLoaded(GameTestHelper h,BlockPos center){
        var level=h.getLevel();
        for(int x=-18;x<=18;x++)for(int z=-18;z<=18;z++){
            var floor=center.offset(x,-1,z);level.setBlock(floor,Blocks.STONE.defaultBlockState(),3);
            for(int y=0;y<4;y++)level.setBlock(center.offset(x,y,z),Blocks.AIR.defaultBlockState(),3);
        }
        var state=state(h,center,MonsterSocietyState.Species.GOBLIN);var home=MonsterSocietyState.Region.atBlock(center.getX(),center.getZ());
        var guard=MonsterGuardEntity.create(level,state.reservePresence(home).orElseThrow());
        guard.setPos(Vec3.atBottomCenterOf(center));guard.setHome(center);guard.setHealth(1);guard.getRandom().setSeed(41L);
        var hunter=(HunterEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("sololeveling:hunter")).create(level);
        hunter.setNoAi(true);hunter.setNoGravity(true);hunter.setPos(Vec3.atBottomCenterOf(center.offset(2,0,0)));
        hunter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);hunter.setHealth(100);
        cleanup(h,()->{guard.discard();hunter.discard();});
        h.assertTrue(level.addFreshEntity(hunter)&&level.addFreshEntity(guard),"Both actual navigation actors joined");
        double initial=guard.distanceToSqr(hunter);var start=guard.position();
        h.runAfterDelay(100,()->{
            h.assertTrue(guard.retreating()&&guard.getTarget()==null,"The hurt guard dropped its attack target");
            h.assertTrue(guard.position().distanceToSqr(start)>4&&guard.distanceToSqr(hunter)>initial+9,
                    "Native avoidance navigation physically moved the injured sentry away from the hunter; start="+start
                    +" now="+guard.position()+" ai="+!guard.isNoAi()+" loaded="+MonsterTerrain.loadedArea(level,guard.blockPosition(),40)
                    +" ground="+guard.onGround()+" path="+guard.getNavigation().getPath());
            // The pinned Hunter owns its own health scaling; actual accepted attack attribution is the stable combat signal.
            h.assertTrue(guard.getLastHurtMob()==null&&hunter.getLastHurtByMob()!=guard,
                    "Retreat did not secretly continue native melee attacks; guard last hit="+guard.getLastHurtMob()
                    +" hunter last attacker="+hunter.getLastHurtByMob());h.succeed();
        });
    }
}
