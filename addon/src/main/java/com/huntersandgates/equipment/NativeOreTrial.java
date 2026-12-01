package com.huntersandgates.equipment;

import com.mojang.logging.LogUtils;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.data.DungeonDataTypes;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;

/**
 * First native authored mining trial. Its sole allowed native rank is D.
 * Do not infer gate rank from mob level, human rank or dungeon dimensions.
 */
public final class NativeOreTrial {
    public static final ResourceLocation DUNGEON=ResourceLocation.parse("huntersgates:ore_gallery_trial");
    public static final ResourceLocation DIMENSION=ResourceLocation.parse("sololeveling:dungeon_dimension_d");
    public static final int THREAT=2;
    public static boolean definitionMatches(){
        var definition=DungeonDataManager.snapshot().dungeon(DUNGEON).orElse(null);
        return definition!=null
            &&definition.formatVersion()==3
            &&definition.kind()==DungeonDataTypes.DungeonKind.PRESET
            &&definition.encounters().size()==1
            &&definition.encounters().getFirst().waves().size()==2
            &&!definition.encounters().getFirst().waves().getFirst().boss()
            &&definition.encounters().getFirst().waves().getLast().boss()
            &&definition.allowedRanks().equals(Set.of(ProceduralDungeonRank.D))
            &&definition.structure().filter(NativeMineGallery.TEMPLATE::equals).isPresent()
            &&definition.size().filter(s->s.x()==15&&s.y()==7&&s.z()==13).isPresent();
    }

    /** Observe the actual successful native generation return before native admission. */
    public static void generated(ServerLevel level,ResourceLocation dungeon,
            DungeonRuntimeGenerator.GenerationResult result){
        if(level==null||!DUNGEON.equals(dungeon)||result==null||!result.success()
            ||result.instanceId()==null||!level.getServer().isSameThread()
            ||!DIMENSION.equals(level.dimension().location())||!definitionMatches())return;
        try{
            var instance=DungeonInstanceSavedData.get(level).getInstance(result.instanceId()).orElse(null);
            if(instance==null||!DUNGEON.equals(instance.dungeonId())
                ||instance.participants().isEmpty()||result.roomCount()!=1)return;
            var placement=NativeMineGallery.afterGeneration(level,result,THREAT);
            if(placement.status()!=GateDepositService.Status.PLACED
                &&placement.status()!=GateDepositService.Status.REPLAY){
                LogUtils.getLogger().warn("Hunters & Gates D trial {} deposit skipped: {}",
                    result.instanceId(),placement.status());
            }else{
                LogUtils.getLogger().info("HG_PHASE6_NATIVE_TRIAL instance={} status={} placed={}",
                    result.instanceId(),placement.status(),placement.placed());
            }
        }catch(RuntimeException failure){
            // Native generation/entry remains authoritative. An addon material
            // failure must not abort entry, re-run generation, or force chunks.
            LogUtils.getLogger().error("Hunters & Gates skipped failed D-trial deposit allocation",failure);
        }
    }
    private NativeOreTrial(){}
}
