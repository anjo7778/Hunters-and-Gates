package com.huntersandgates.equipment;

import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.data.DungeonDataTypes;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;

/**
 * Explicit, narrowly approved D-S authored ore trials. The native gate's
 * singleton supported rank defines the budget, never the monster's level,
 * human awakening rank, dimension name alone or an arbitrary datapack ID.
 */
public final class NativeOreTrial {
    public static final ResourceLocation DUNGEON=ResourceLocation.parse("huntersgates:ore_gallery_trial");
    public static final ResourceLocation DIMENSION=ResourceLocation.parse("sololeveling:dungeon_dimension_d");
    public static final int THREAT=2;
    public record Trial(ResourceLocation dungeon,ResourceLocation dimension,ProceduralDungeonRank rank,
                        int threat,int level,ResourceLocation normalPool,ResourceLocation bossPool,
                        ResourceLocation normalEntity,ResourceLocation bossEntity,NativeMineGallery.Layout layout){}
    private static Trial trial(String id,ProceduralDungeonRank rank,int threat,int level,
                               String normalPool,String bossPool,String normalEntity,String bossEntity){
        return new Trial(ResourceLocation.fromNamespaceAndPath("huntersgates",id),
            ResourceLocation.fromNamespaceAndPath("sololeveling","dungeon_dimension_"+rank.name().toLowerCase(Locale.ROOT)),
            rank,threat,level,ResourceLocation.fromNamespaceAndPath("huntersgates",normalPool),
            ResourceLocation.fromNamespaceAndPath("huntersgates",bossPool),
            ResourceLocation.parse(normalEntity),ResourceLocation.parse(bossEntity),
            NativeMineGallery.findLayout(ResourceLocation.fromNamespaceAndPath("huntersgates","gates/"+id.replace("_trial",""))).orElseThrow());
    }
    private static final List<Trial> TRIALS=List.of(
        trial("ore_gallery_trial",ProceduralDungeonRank.D,2,2,"ore_gallery/slimes","ore_gallery/orc_guard","huntersgates:green_slime","huntersgates:orc_warrior"),
        trial("mithril_crypt_trial",ProceduralDungeonRank.C,3,12,"mithril_crypt/warriors","mithril_crypt/brute","sololeveling:skeleton_warrior","sololeveling:skeleton_brute"),
        trial("adamantite_vault_trial",ProceduralDungeonRank.B,4,25,"adamantite_vault/sentinels","adamantite_vault/guardian","sololeveling:mini_gem_golem","sololeveling:gem_golem"),
        trial("orichalcum_den_trial",ProceduralDungeonRank.A,5,45,"orichalcum_den/orcs","orichalcum_den/dragon","huntersgates:orc_warrior","huntersgates:young_dragon"),
        trial("aetherium_vault_trial",ProceduralDungeonRank.S,6,70,"aetherium_vault/knights","aetherium_vault/guardian","sololeveling:demon_knight","sololeveling:cerberus")
    );
    public static List<Trial> trials(){return TRIALS;}
    public static Optional<Trial> find(ResourceLocation id){
        return TRIALS.stream().filter(t->t.dungeon().equals(id)).findFirst();
    }
    public static boolean definitionMatches(){return definitionMatches(TRIALS.getFirst());}
    public static boolean definitionMatches(Trial trial){
        if(trial==null||!TRIALS.contains(trial))return false;
        var snapshot=DungeonDataManager.snapshot();
        var definition=snapshot.dungeon(trial.dungeon()).orElse(null);
        if(definition==null||definition.formatVersion()!=3
            ||definition.kind()!=DungeonDataTypes.DungeonKind.PRESET
            ||!definition.allowedRanks().equals(Set.of(trial.rank()))
            ||!definition.structure().filter(trial.layout().template()::equals).isPresent()
            ||!definition.size().filter(s->s.x()==trial.layout().size().getX()&&s.y()==trial.layout().size().getY()&&s.z()==trial.layout().size().getZ()).isPresent()
            ||definition.encounters().size()!=1||definition.markers().size()!=5)return false;
        var encounter=definition.encounters().getFirst();
        if(!encounter.triggerRegion().filter("gallery"::equals).isPresent()||encounter.waves().size()!=2)return false;
        var normal=encounter.waves().getFirst();var boss=encounter.waves().getLast();
        return !normal.boss()&&normal.count().min()==2&&normal.count().max()==2
            &&normal.delayTicks()==0&&normal.mobPool().equals(trial.normalPool())
            &&boss.boss()&&boss.count().min()==1&&boss.count().max()==1
            &&boss.delayTicks()==20&&boss.mobPool().equals(trial.bossPool())
            &&snapshot.mobPool(trial.normalPool()).filter(pool->pool.entries().size()==1
                &&pool.entries().getFirst().selector().id().equals(trial.normalEntity())).isPresent()
            &&snapshot.mobPool(trial.bossPool()).filter(pool->pool.entries().size()==1
                &&pool.entries().getFirst().selector().id().equals(trial.bossEntity())).isPresent();
    }
    /** Observe native generation exactly once before admission. Never cancel or load chunks. */
    public static void generated(ServerLevel level,ResourceLocation dungeon,
            DungeonRuntimeGenerator.GenerationResult result){
        var trial=find(dungeon).orElse(null);
        if(level==null||trial==null||result==null||!result.success()||result.instanceId()==null
            ||!level.getServer().isSameThread()||!trial.dimension().equals(level.dimension().location()))return;
        try{
            if(!definitionMatches(trial))return;
            var instance=DungeonInstanceSavedData.get(level).getInstance(result.instanceId()).orElse(null);
            if(instance==null||!trial.dungeon().equals(instance.dungeonId())
                ||instance.participants().isEmpty()||result.roomCount()!=1)return;
            var placement=NativeMineGallery.afterGeneration(level,result,trial.threat(),trial.layout().template());
            if(placement.status()!=GateDepositService.Status.PLACED&&placement.status()!=GateDepositService.Status.REPLAY)
                LogUtils.getLogger().warn("Hunters & Gates {} trial {} deposit skipped: {}",trial.rank(),result.instanceId(),placement.status());
            else LogUtils.getLogger().info("HG_PHASE6_NATIVE_TRIAL instance={} status={} placed={} rank={}",
                result.instanceId(),placement.status(),placement.placed(),trial.rank());
        }catch(RuntimeException failure){
            LogUtils.getLogger().error("Hunters & Gates skipped failed authored trial allocation",failure);
        }
    }
    private NativeOreTrial(){}
}
