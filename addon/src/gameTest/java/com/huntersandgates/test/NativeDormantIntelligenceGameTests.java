package com.huntersandgates.test;

import com.huntersandgates.monster.intelligence.MonsterIntelligenceSavedData;
import com.huntersandgates.monster.intelligence.model.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.*;

/** Native persistence and hard bounds for dormant lifetime development, independent of optional Society. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeDormantIntelligenceGameTests {
    private static final String BATCH="dormant_intelligence_native";
    private NativeDormantIntelligenceGameTests(){}
    private static Observation hit(UUID identity,UUID opponent,long sequence,long tick){
        return new Observation(new UUID(99,sequence),opponent,identity,"fixture:learned",Observation.Sense.DAMAGE,
                Observation.Outcome.HIT,tick,new Observation.Point(1,64,1),.9);
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void dormantIntelligenceRetainsDevelopmentAndReplayAfterNativeReload(GameTestHelper helper){
        var registries=helper.getLevel().registryAccess();long seed=helper.getLevel().getSeed(),now=helper.getLevel().getGameTime();
        var data=new MonsterIntelligenceSavedData(seed);var settings=IntelligenceSettings.defaults().withRetention(IntelligenceSettings.Retention.ENCOUNTER);data.settings(settings);
        UUID id=UUID.randomUUID(),opponent=UUID.randomUUID();var live=data.getOrCreate(id,"goblin",false,now).orElseThrow();
        var first=hit(id,opponent,1,now);for(int n=1;n<=3;n++)helper.assertTrue(data.observe(id,hit(id,opponent,n,now),now),"Distinct native-shaped facts are committed once");
        var traits=live.traits();double morale=live.morale();long experience=live.learnedExposures();int before=data.encodedBytes();long expired=now+1_201;
        helper.assertTrue(data.expire(expired,Set.of(),16)==1&&data.size()==0&&data.dormantCount()==1&&data.find(id).isEmpty()
                &&data.encodedBytes()<before,"Expired unloaded encounter facts free full-mind capacity while retaining compact development");
        var encoded=data.save(new CompoundTag(),registries);var restored=MonsterIntelligenceSavedData.load(encoded,registries);
        helper.assertTrue(restored.healthy(seed)&&restored.size()==0&&restored.dormantCount()==1&&restored.encodedBytes()==data.encodedBytes(),
                "The actual schema2 native codec retains one accurately accounted dormant identity");
        var awakened=restored.getOrCreate(id,"dragon",true,expired+1).orElseThrow();
        helper.assertTrue(awakened.traits().equals(traits)&&awakened.learnedExposures()==experience&&awakened.morale()==morale
                &&restored.size()==1&&restored.dormantCount()==0&&awakened.opponentCount()==0,
                "Reactivation preserves original traits, experience and morale instead of rerolling from a caller's species or rank hint");
        restored.settings(settings.withRetention(IntelligenceSettings.Retention.LIFETIME));
        helper.assertTrue(!restored.observe(id,first,expired+1),"Extending retention cannot resurrect an old evicted event as fresh learning");
        helper.assertTrue(restored.observe(id,hit(id,opponent,4,expired+2),expired+2)&&awakened.learnedExposures()==experience+1,
                "A genuine subsequent observation continues the same lifetime development");
        helper.assertTrue(restored.encodedBytes()==payloadBytes(restored.save(new CompoundTag(),registries)),"Accounting includes both archive and full-mind payloads");
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void dormantIntelligenceMigratesV1AndQuarantinesInvalidArchives(GameTestHelper helper){
        var registries=helper.getLevel().registryAccess();long seed=helper.getLevel().getSeed();var data=new MonsterIntelligenceSavedData(seed);
        UUID id=UUID.randomUUID(),opponent=UUID.randomUUID();data.getOrCreate(id,"orc",false,10);data.observe(id,hit(id,opponent,5,10),10);
        var legacy=data.save(new CompoundTag(),registries);legacy.putInt("schema",1);legacy.remove("dormant");
        var migrated=MonsterIntelligenceSavedData.load(legacy,registries);
        helper.assertTrue(migrated.healthy(seed)&&migrated.size()==1&&migrated.dormantCount()==0&&migrated.find(id).orElseThrow().learnedExposures()==1,
                "Schema1 migrates its real live knowledge with no invented dormant history");
        var upgraded=migrated.save(new CompoundTag(),registries);helper.assertTrue(upgraded.getInt("schema")==2&&upgraded.getList("dormant",Tag.TAG_COMPOUND).isEmpty(),
                "The next native checkpoint writes the versioned archive shape");
        var invalid=upgraded.copy();invalid.putInt("schema",99);
        var quarantined=MonsterIntelligenceSavedData.load(invalid,registries);
        helper.assertTrue(!quarantined.healthy(seed)&&quarantined.save(new CompoundTag(),registries).equals(invalid),"An unknown future schema remains exact and read-only");
        invalid=upgraded.copy();var archives=new ListTag();archives.add(invalid.getList("minds",Tag.TAG_COMPOUND).getCompound(0).copy());invalid.put("dormant",archives);
        quarantined=MonsterIntelligenceSavedData.load(invalid,registries);
        helper.assertTrue(!quarantined.healthy(seed)&&quarantined.save(new CompoundTag(),registries).equals(invalid),
                "A duplicate or noncompact full mind cannot be smuggled into the dormant owner");
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    public static void dormantIntelligenceHardIdentityCapPreservesHistoryUntilConfirmedDeath(GameTestHelper helper){
        var data=new MonsterIntelligenceSavedData(helper.getLevel().getSeed());
        var settings=new IntelligenceSettings(IntelligenceSettings.Sophistication.ADVANCED,IntelligenceSettings.Retention.ENCOUNTER,1,1,16,1,10,16,1);data.settings(settings);
        for(int n=0;n<MonsterIntelligenceSavedData.MAX_IDENTITIES;n++){
            helper.assertTrue(data.getOrCreate(new UUID(100,n),"goblin",false,0).isPresent(),"A distinct identity fits the remaining explicit lifetime capacity");
            if(n%16==15)helper.assertTrue(data.expire(1_201,Set.of(),16)==16,"Only full encounter capacity is reclaimed by archival");
        }
        int bytes=data.encodedBytes();UUID extra=new UUID(101,0);
        helper.assertTrue(data.size()==0&&data.dormantCount()==MonsterIntelligenceSavedData.MAX_IDENTITIES
                &&data.getOrCreate(extra,"goblin",false,1_202).isEmpty()&&data.encodedBytes()==bytes,
                "A full lifetime identity ledger rejects new admission instead of silently deleting living development");
        UUID survivor=new UUID(100,0);helper.assertTrue(data.getOrCreate(survivor,"goblin",false,1_202).isPresent()
                &&data.size()==1&&data.dormantCount()==MonsterIntelligenceSavedData.MAX_IDENTITIES-1,
                "The exact existing identity can reactivate at the hard cap without becoming another record");
        data.retire(survivor);data.retire(new UUID(100,1));
        helper.assertTrue(data.find(survivor).isEmpty()&&data.dormantCount()==MonsterIntelligenceSavedData.MAX_IDENTITIES-2
                &&data.getOrCreate(extra,"goblin",false,1_203).isPresent(),"Confirmed retirement removes either full or dormant identity and frees actual capacity");
        helper.assertTrue(data.encodedBytes()==payloadBytes(data.save(new CompoundTag(),helper.getLevel().registryAccess())),"Saturated archive accounting is exact");
        helper.succeed();
    }
    private static int payloadBytes(CompoundTag tag){
        int bytes=0;for(String key:List.of("minds","dormant"))for(Tag raw:tag.getList(key,Tag.TAG_COMPOUND))bytes+=((CompoundTag)raw).getByteArray("state").length;
        return bytes;
    }
}
