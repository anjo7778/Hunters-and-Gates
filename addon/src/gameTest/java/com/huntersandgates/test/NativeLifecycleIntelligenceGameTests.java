package com.huntersandgates.test;

import com.huntersandgates.monster.intelligence.*;
import com.huntersandgates.monster.intelligence.model.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.gametest.*;

/** Native removal events release permanent ordinary identities while preserving surviving body transitions. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeLifecycleIntelligenceGameTests {
    private static final String BATCH="monster_lifecycle_intelligence_native";
    private NativeLifecycleIntelligenceGameTests(){}

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void ordinaryIntelligencePermanentDiscardRetiresOnlyItsOwnHistory(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper)){
            var first=fixture.mob(new BlockPos(2,2,2));var survivor=fixture.mob(new BlockPos(5,2,2));
            var original=fixture.learn(first);var retained=fixture.learn(survivor);int active=MonsterIntelligenceRuntime.diagnostics(helper.getLevel()).active();
            var copied=EntityType.HUSK.create(helper.getLevel());helper.assertTrue(copied!=null,"A copied callback fixture exists");
            copied.setUUID(first.getUUID());copied.remove(Entity.RemovalReason.DISCARDED);
            MonsterIntelligenceRuntime.left(new EntityLeaveLevelEvent(copied,helper.getLevel()));
            helper.assertTrue(MonsterIntelligenceRuntime.diagnostics(helper.getLevel()).active()==active
                    &&fixture.data.find(first.getUUID()).orElseThrow()==original&&helper.getLevel().getEntity(first.getUUID())==first,
                    "A leave callback from another object with a copied UUID cannot evict or retire the actual registered body");
            int before=fixture.data.encodedBytes();first.discard();
            helper.assertTrue(first.getRemovalReason()==Entity.RemovalReason.DISCARDED&&fixture.data.find(first.getUUID()).isEmpty()
                    &&fixture.data.size()==1&&fixture.data.encodedBytes()<before&&fixture.data.find(survivor.getUUID()).orElseThrow()==retained,
                    "The actual permanent native discard frees only its own stored identity and bytes");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    public static void ordinaryIntelligenceUnloadRejoinAndDormantDiscardKeepCorrectOwner(GameTestHelper helper)throws Exception{
        try(var fixture=new Fixture(helper)){
            var snapshots=new ArrayList<CompoundTag>();
            for(var reason:List.of(Entity.RemovalReason.UNLOADED_TO_CHUNK,Entity.RemovalReason.UNLOADED_WITH_PLAYER,Entity.RemovalReason.CHANGED_DIMENSION)){
                var source=fixture.mob(new BlockPos(3,2,3));var mind=fixture.learn(source);float health=source.getHealth();
                var snapshot=new CompoundTag();helper.assertTrue(source.save(snapshot),"The native body serializes before its surviving transition");snapshots.add(snapshot);
                source.remove(reason);
                helper.assertTrue(fixture.data.find(source.getUUID()).orElseThrow()==mind,"A non-destroying native removal preserves development: "+reason);
                var returned=fixture.reload(snapshot);
                helper.assertTrue(MonsterIntelligenceRuntime.mind(returned).orElseThrow()==mind&&mind.learnedExposures()==1&&returned.getHealth()==health,
                        "Real native entity NBT and rejoin restore the same knowledge and health after "+reason);
                returned.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            }
            helper.assertTrue(fixture.data.expire(fixture.tick+1_201,Set.of(),16)==3&&fixture.data.size()==0&&fixture.data.dormantCount()==3,
                    "The three unloaded individuals retain compact lifetime development when encounter memory expires");
            int before=fixture.data.encodedBytes();var discarded=fixture.reload(snapshots.getFirst());
            // No new observation or mind admission occurs between the actual rejoin and permanent removal.
            discarded.discard();
            helper.assertTrue(fixture.data.dormantCount()==2&&fixture.data.encodedBytes()<before,
                    "Permanent discard also frees the exact dormant identity without requiring fresh learning or touching other survivors");
        }
        helper.succeed();
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;final MinecraftServer server;final long tick;
        final Map<MinecraftServer,MonsterIntelligenceSavedData> cache;final boolean existed;final MonsterIntelligenceSavedData previous,data;
        final List<Mob> bodies=new ArrayList<>();
        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper)throws ReflectiveOperationException{
            this.helper=helper;server=helper.getLevel().getServer();tick=server.overworld().getGameTime();
            var field=MonsterIntelligenceRuntime.class.getDeclaredField("SAVES");field.setAccessible(true);
            cache=(Map<MinecraftServer,MonsterIntelligenceSavedData>)field.get(null);existed=cache.containsKey(server);previous=cache.get(server);
            data=new MonsterIntelligenceSavedData(server.overworld().getSeed());data.settings(IntelligenceSettings.defaults().withRetention(IntelligenceSettings.Retention.ENCOUNTER));cache.put(server,data);
        }
        Mob mob(BlockPos pos){
            var body=EntityType.HUSK.create(helper.getLevel());helper.assertTrue(body!=null,"An ordinary supported native body exists");
            body.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos)));body.setNoAi(true);body.setNoGravity(true);bodies.add(body);
            helper.assertTrue(helper.getLevel().addFreshEntity(body)&&helper.getLevel().getEntity(body.getUUID())==body,"The exact ordinary body joins native runtime ownership");return body;
        }
        MonsterMind learn(Mob body){
            var mind=MonsterIntelligenceRuntime.mind(body).orElseThrow();UUID id=body.getUUID();
            helper.assertTrue(data.observe(id,new Observation(UUID.randomUUID(),UUID.randomUUID(),id,"fixture:lifecycle",Observation.Sense.VISUAL,
                    Observation.Outcome.SEEN,tick,new Observation.Point(body.getX(),body.getY(),body.getZ()),.9),tick),"One factual observation belongs to this exact native identity");return mind;
        }
        Mob reload(CompoundTag snapshot){
            var entity=EntityType.loadEntityRecursive(snapshot.copy(),helper.getLevel(),value->value);
            helper.assertTrue(entity instanceof Mob,"The native saved body decodes as its original mob type");var body=(Mob)entity;bodies.add(body);
            helper.assertTrue(helper.getLevel().addFreshEntity(body)&&helper.getLevel().getEntity(body.getUUID())==body,"The exact saved UUID rejoins native ownership once");return body;
        }
        @Override public void close(){for(var body:bodies)body.discard();if(existed)cache.put(server,previous);else cache.remove(server);}
    }
}
