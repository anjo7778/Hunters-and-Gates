package com.huntersandgates.test;

import com.google.gson.Gson;
import com.huntersandgates.monster.MonsterTerrain;
import com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime;
import com.huntersandgates.monster.intelligence.MonsterIntelligenceSavedData;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.Observation;
import com.mojang.logging.LogUtils;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Measured native workload, separate from correctness of a particular dodge. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeBudgetIntelligenceGameTests {
    private static final int ACTIVE=16, STORED=2048, BUDGET=4, SAMPLE_TICKS=40;
    private static final TicketType<UUID> TICKET=TicketType.create("hg_intelligence_budget_fixture",UUID::compareTo);

    @GameTest(template="empty",timeoutTicks=12000,batch="monster_intelligence_budget")
    public static void monsterIntelligenceMeasuresEveryPresetAndFairNativeBacklog(GameTestHelper helper) {
        var fixture=new Workload(helper);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info,GameTestRunner runner){fixture.close();}
            @Override public void testFailed(GameTestInfo info,GameTestRunner runner){fixture.close();}
            @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){fixture.close();}
        });
        fixture.requestTerrain();
        helper.startSequence().thenWaitUntil(()->helper.assertTrue(
                MonsterTerrain.loadedArea(helper.getLevel(),fixture.center,48),"The finite diagnostic arena is loaded"))
                .thenExecute(fixture::prepare);
    }

    private static final class Workload implements AutoCloseable {
        final GameTestHelper helper;
        final ServerLevel level;
        final BlockPos center;
        final UUID ticketOwner=UUID.randomUUID();
        final List<ChunkPos> tickets=new ArrayList<>();
        final List<Mob> mobs=new ArrayList<>();
        final Map<UUID,Double> speeds=new HashMap<>();
        final List<Map<String,Object>> rows=new ArrayList<>();
        final List<Long> tickNanos=new ArrayList<>(),cognitionNanos=new ArrayList<>();
        final Map<UUID,Long> serviced=new HashMap<>();
        final Consumer<ServerTickEvent.Pre> before=this::beforeTick;
        final Consumer<ServerTickEvent.Post> after=this::afterTick;
        final MonsterIntelligenceSavedData stored;
        final IntelligenceSettings original;
        TestHunters target;
        IntelligenceSettings current;
        long beganTick,tickStarted;
        int maxDecisions,maxDeferred;
        boolean listening,sampling,closed;

        Workload(GameTestHelper helper) {
            this.helper=helper;level=helper.getLevel();center=helper.absolutePos(new BlockPos(4,40,4));
            original=MonsterIntelligenceRuntime.settings(level);
            stored=new MonsterIntelligenceSavedData(level.getSeed());
        }
        void requestTerrain() {
            for(int x=Math.floorDiv(center.getX()-48,16);x<=Math.floorDiv(center.getX()+48,16);x++)
                for(int z=Math.floorDiv(center.getZ()-48,16);z<=Math.floorDiv(center.getZ()+48,16);z++) {
                    var chunk=new ChunkPos(x,z);tickets.add(chunk);
                    level.getChunkSource().addRegionTicket(TICKET,chunk,2,ticketOwner,true);
                }
        }
        void prepare() {
            for(int x=-18;x<=18;x++)for(int z=-18;z<=18;z++) {
                level.setBlock(center.offset(x,-1,z),Blocks.STONE.defaultBlockState(),3);
                for(int y=0;y<4;y++)level.setBlock(center.offset(x,y,z),Blocks.AIR.defaultBlockState(),3);
            }
            target=TestHunters.unawakened(helper);
            target.player.setPos(Vec3.atBottomCenterOf(center));target.player.setInvulnerable(true);
            level.addNewPlayer(target.player);
            for(int i=0;i<ACTIVE;i++) {
                var mob=EntityType.HUSK.create(level);
                helper.assertTrue(mob!=null,"The benchmark uses an ordinary native hostile");
                double angle=2*Math.PI*i/ACTIVE;
                mob.setPos(center.getX()+.5+Math.sin(angle)*8,center.getY(),center.getZ()+.5+Math.cos(angle)*8);
                mob.setYRot((float)(180-Math.toDegrees(angle)));mob.setYHeadRot(mob.getYRot());mob.setYBodyRot(mob.getYRot());
                helper.assertTrue(level.addFreshEntity(mob),"Each diagnostic body has one native owner");
                mob.setTarget(target.player);mobs.add(mob);speeds.put(mob.getUUID(),mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
            }
            // Synthetic stored records measure the save owner; they do not join the
            // world, convey live knowledge or claim 2,048 simultaneous combatants.
            long now=level.getGameTime();UUID opponent=new UUID(7,1);
            for(int i=0;i<STORED;i++) {
                UUID id=new UUID(42,i+1);
                stored.getOrCreate(id,"goblin",false,now).orElseThrow();
                helper.assertTrue(stored.observe(id,new Observation(new UUID(43,i+1),opponent,id,"benchmark_cue",
                        Observation.Sense.VISUAL,Observation.Outcome.SEEN,now,new Observation.Point(0,64,0),.8),now),
                        "A large stored fixture has real bounded encoded records");
            }
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,ServerTickEvent.Pre.class,before);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ServerTickEvent.Post.class,after);listening=true;
            var sequence=helper.startSequence().thenIdle(10);
            for(var sophistication:IntelligenceSettings.Sophistication.values())for(var retention:IntelligenceSettings.Retention.values()) {
                var settings=new IntelligenceSettings(sophistication,retention,8,8,128,BUDGET,1,2048,16);
                sequence.thenExecute(()->begin(settings)).thenIdle(SAMPLE_TICKS).thenExecute(this::finishSample);
            }
            sequence.thenExecute(()->{
                helper.assertTrue(rows.size()==16,"Every sophistication and retention pair was measured");
                var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("fixture","native_monster_intelligence");
                report.put("active_bodies",ACTIVE);report.put("stored_fixture_identities",STORED);
                report.put("target_invulnerable",true);report.put("stored_records_join_world",false);
                report.put("samples",List.copyOf(rows));
                LogUtils.getLogger().info("HG_INTELLIGENCE_BENCH {}",new Gson().toJson(report));
                close();
            }).thenSucceed();
        }
        void begin(IntelligenceSettings settings) {
            current=settings;MonsterIntelligenceRuntime.data(level).settings(settings);stored.settings(settings);
            tickNanos.clear();cognitionNanos.clear();serviced.clear();maxDecisions=0;maxDeferred=0;
            beganTick=level.getGameTime();sampling=true;
        }
        void beforeTick(ServerTickEvent.Pre event) {
            if(!closed&&sampling&&event.getServer()==level.getServer())tickStarted=System.nanoTime();
        }
        void afterTick(ServerTickEvent.Post event) {
            if(closed||!sampling||event.getServer()!=level.getServer()||tickStarted==0)return;
            if(tickNanos.size()>=SAMPLE_TICKS+2)return;
            var d=MonsterIntelligenceRuntime.diagnostics(level);
            tickNanos.add(Math.max(0,System.nanoTime()-tickStarted));cognitionNanos.add(d.lastNanos());
            maxDecisions=Math.max(maxDecisions,d.lastDecisions());maxDeferred=Math.max(maxDeferred,d.deferred());
            for(var mob:mobs) {
                long tick=MonsterIntelligenceRuntime.lastDecisionTick(mob);
                if(tick>=beganTick)serviced.putIfAbsent(mob.getUUID(),tick-beganTick);
            }
        }
        void finishSample() {
            sampling=false;
            helper.assertTrue(tickNanos.size()>=SAMPLE_TICKS-2,"Each profile includes native server-tick samples");
            helper.assertTrue(maxDecisions>0&&maxDecisions<=BUDGET,"Actual cognition obeys the configured per-tick ceiling");
            helper.assertTrue(maxDeferred>0&&serviced.size()==ACTIVE,"The finite queue eventually serves every active body");
            for(var mob:mobs)helper.assertTrue(mob.isAlive()&&!mob.isNoAi()
                    &&mob.getAttributeValue(Attributes.MOVEMENT_SPEED)==speeds.get(mob.getUUID()),
                    "Measurement keeps ordinary native AI and native movement statistics");
            long serializationStarted=System.nanoTime();int nbtBytes;
            try(var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes)) {
                NbtIo.write(stored.save(new CompoundTag(),level.registryAccess()),out);out.flush();nbtBytes=bytes.size();
            }catch(IOException error){throw new IllegalStateException("Cannot measure native cognition save",error);}
            long serializationNanos=Math.max(0,System.nanoTime()-serializationStarted);
            helper.assertTrue(stored.size()==STORED&&stored.encodedBytes()<=MonsterIntelligenceSavedData.MAX_BYTES,
                    "Every stored identity remains inside the explicit checkpoint budget");
            var row=new LinkedHashMap<String,Object>();row.put("sophistication",current.sophistication().name());row.put("retention",current.retention().name());
            row.put("sample_ticks",tickNanos.size());row.put("decision_budget",BUDGET);row.put("max_decisions",maxDecisions);
            row.put("max_deferred",maxDeferred);row.put("served_bodies",serviced.size());
            row.put("max_first_service_ticks",Collections.max(serviced.values()));
            row.put("server_tick_nanos",summary(tickNanos));row.put("cognition_tick_nanos",summary(cognitionNanos));
            row.put("stored_identities",stored.size());row.put("encoded_mind_bytes",stored.encodedBytes());row.put("native_nbt_bytes",nbtBytes);
            row.put("serialization_nanos",serializationNanos);
            row.put("process_heap_used_bytes",Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory());
            rows.add(row);
        }
        static Map<String,Long> summary(List<Long> samples) {
            var sorted=new ArrayList<>(samples);sorted.sort(Long::compare);
            long sum=0;for(long value:sorted)sum+=value;
            return Map.of("mean",sum/sorted.size(),"p95",sorted.get(Math.min(sorted.size()-1,(int)Math.ceil(sorted.size()*.95)-1)),"max",sorted.getLast());
        }
        @Override public void close() {
            if(closed)return;closed=true;sampling=false;
            if(listening){NeoForge.EVENT_BUS.unregister(before);NeoForge.EVENT_BUS.unregister(after);}
            MonsterIntelligenceRuntime.data(level).settings(original);
            mobs.forEach(Mob::discard);if(target!=null)target.close();
            tickets.forEach(chunk->level.getChunkSource().removeRegionTicket(TICKET,chunk,2,ticketOwner,true));
        }
    }
}
