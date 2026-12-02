package com.huntersandgates.test;

import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.NativeExpansionDepositContext;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.data.DungeonDataManager;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.init.SololevelingModEntities;

/**
 * Actual native gate opening and entity NBT round trip, not an injected rank,
 * direct generator invocation, player admission, or ore placement.
 * Every gate is restricted to the disposable test's bounded local fixture.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeExpansionGateBindingGameTests {
    // Exact S-carrier dungeon IDs present in the hash-pinned Expansion JAR
    // audit artifact 15562011588. The loaded ContentIndex decides real rank.
    private static final List<String> CANDIDATES=List.of(
        "abyssal_prison","corrupted_celestial_citadel","demon_kingdom","demon_kingdoms_deep",
        "infernal_warzone","kamishs_ember","legion_of_the_dead","primordial_dragon_tomb",
        "the_absolute_being","the_brilliant_fragment","the_endless_muster","the_hour_of_the_blade",
        "the_iron_body","the_rulers_vigil","the_shifting_sanctum","the_unending_front",
        "the_widening_rift","throne_of_the_fallen_monarch","void_city","worlds_end");
    private static final List<String> RANKS=List.of("S","SS","NATIONAL","GOD");
    private record Candidate(ResourceLocation dungeon,Object rank,boolean red){}
    private static String name(Object rank){return ((Enum<?>)rank).name();}

    private static Map<String,Candidate> discover(GameTestHelper helper,Class<?> rankType)throws Exception{
        var index=Class.forName("fr.saruki.slrdungeons.dungeon.definition.ContentIndex");
        var entryType=Class.forName("fr.saruki.slrdungeons.dungeon.definition.DungeonEntry");
        var lookup=index.getMethod("dungeon",String.class);
        var entryRank=entryType.getMethod("rank");
        var entryId=entryType.getMethod("id");
        var redGate=entryType.getMethod("redGate");
        var compat=Class.forName("fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat");
        var carrier=compat.getMethod("toSoloCraftRank",rankType);
        var found=new LinkedHashMap<String,Candidate>();
        for(String path:CANDIDATES){
            var id=ResourceLocation.fromNamespaceAndPath("slrdungeons",path);
            var entry=((Optional<?>)lookup.invoke(null,path)).orElse(null);
            if(entry==null)continue;
            helper.assertTrue(entryType.isInstance(entry),"Exact native Expansion entry: "+id);
            var actualId=(String)entryId.invoke(entry);
            helper.assertTrue(path.equals(actualId)||id.toString().equals(actualId),
                "Native content index identity: "+id+"/"+actualId);
            var rank=entryRank.invoke(entry);
            helper.assertTrue(rankType.isInstance(rank),"Actual native Expansion rank: "+id);
            boolean red=(Boolean)redGate.invoke(entry);
            var mapped=carrier.invoke(null,rank);
            var definition=DungeonDataManager.snapshot().dungeon(id).orElse(null);
            LogUtils.getLogger().info("HG_PHASE6_EXPANSION_CONTENT id={} rank={} carrier={} red={} nativeDefinition={} structure={}",
                id,name(rank),mapped,red,definition!=null,definition==null?"none":definition.structure());
            if(!RANKS.contains(name(rank))||mapped!=ProceduralDungeonRank.S||definition==null
                ||!definition.supportsRank(ProceduralDungeonRank.S))continue;
            var candidate=new Candidate(id,rank,red);
            // Prefer ordinary non-red entries, but never invent an alternate rank.
            var previous=found.get(name(rank));
            if(previous==null||previous.red()&&!red)found.put(name(rank),candidate);
        }
        helper.assertTrue(found.keySet().containsAll(RANKS),
            "Every S/SS/National/God rank has a real loaded S-carrier content entry: "+found.keySet());
        return found;
    }

    private static void checkBinding(GameTestHelper helper,DatapackGateEntity gate,Candidate expected,
            Method nativeRank)throws Exception{
        var actual=((Optional<?>)nativeRank.invoke(null,gate)).orElse(null);
        helper.assertTrue(actual==expected.rank(),"Native Expansion rank retained: "+expected.dungeon()
            +" expected="+name(expected.rank())+" actual="+actual);
        helper.assertTrue(DatapackDungeonGateHandler.binding(gate).filter(expected.dungeon()::equals).isPresent(),
            "Actual bound native dungeon ID: "+expected.dungeon());
        helper.assertTrue(DatapackDungeonGateHandler.rank(gate).filter(r->r==ProceduralDungeonRank.S).isPresent(),
            "SLR carrier is S, not a fabricated SS/National/God enum");
        helper.assertTrue(!DatapackDungeonGateHandler.isGenerated(gate),"Opening alone does not generate the dungeon");
        var identity=NativeExpansionDepositContext.identify(gate);
        var eligibility=NativeExpansionDepositContext.resolve(gate);
        if(name(expected.rank()).equals("S")){
            helper.assertTrue(identity.isEmpty()&&eligibility.isEmpty(),"Ordinary S carrier is not an upper-rank ore pilot");
        }else{
            var approved=identity.orElseThrow(()->new AssertionError("Exact upper native gate identity: "+expected.dungeon()));
            helper.assertTrue(approved.gateId().equals(gate.getUUID())
                &&approved.pilot().dungeon().equals(expected.dungeon())
                &&approved.pilot().rank().equals(name(expected.rank()))
                &&approved.destination().location().equals(ResourceLocation.parse("sololeveling:dungeon_dimension_s")),
                "Rank, native gate identity and donor-declared S destination all agree");
            boolean loaded=((ServerLevel)gate.level()).getServer().getLevel(approved.destination())!=null;
            helper.assertTrue(loaded?eligibility.filter(approved::equals).isPresent():eligibility.isEmpty(),
                "A genuine upper-rank identity cannot bypass the loaded-destination requirement");
            LogUtils.getLogger().info("HG_PHASE6_EXPANSION_ELIGIBILITY rank={} dimensionLoaded={} eligible={}",
                name(expected.rank()),loaded,eligibility.isPresent());
        }
    }

    @GameTest(template="empty",batch="expansion_gate_binding",timeoutTicks=80)
    public static void actualExpansionUpperGateBindingRetainsRankAcrossEntitySave(GameTestHelper helper)throws Exception{
        if(!ModList.get().isLoaded("slrdungeons")){helper.succeed();return;}
        var level=helper.getLevel();
        var rankType=Class.forName("fr.saruki.slrdungeons.api.DungeonRank");
        var gates=Class.forName("fr.saruki.slrdungeons.compat.solocraft.GateOpener");
        var access=Class.forName("fr.saruki.slrdungeons.dungeon.access.GateAccessHandler");
        var open=gates.getMethod("openAt",ServerLevel.class,BlockPos.class,float.class,ResourceLocation.class,rankType);
        var release=gates.getMethod("releaseSite",DatapackGateEntity.class,ServerLevel.class);
        var nativeRank=access.getMethod("gateRank",Entity.class);
        var selected=discover(helper,rankType);
        for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)
            helper.setBlock(new BlockPos(x,1,z),Blocks.STONE);
        var pos=helper.absolutePos(new BlockPos(3,2,3));
        var search=new AABB(pos).inflate(4);
        var ledger=GateDepositLedger.get(level.getServer());
        var instances=DungeonInstanceSavedData.get(level.getServer());
        helper.assertTrue(ledger.healthy(),"Existing finite ore ledger healthy");
        int originalReceipts=ledger.size(),originalInstances=instances.size();
        for(String rank:RANKS){
            var expected=selected.get(rank);
            var before=new HashSet<UUID>();
            for(var gate:level.getEntitiesOfClass(DatapackGateEntity.class,search))before.add(gate.getUUID());
            DatapackGateEntity restored=null;
            try{
                helper.assertTrue((Boolean)open.invoke(null,level,pos,0F,expected.dungeon(),expected.rank()),
                    "Actual Expansion public gate opening succeeded: "+rank+"/"+expected.dungeon());
                var created=level.getEntitiesOfClass(DatapackGateEntity.class,search).stream()
                    .filter(g->!before.contains(g.getUUID())).toList();
                helper.assertTrue(created.size()==1,"Exactly one native gate created in the local test: "+rank);
                var gate=created.getFirst();
                checkBinding(helper,gate,expected,nativeRank);
                try(var actor=TestHunters.awakened(helper)){
                    var compass=com.huntersandgates.equipment.CatalogArtifactContent.find("spatial_compass").orElseThrow();
                    var player=actor.player;
                    player.setPos(gate.getX()+1,gate.getY(),gate.getZ());
                    helper.assertTrue(com.huntersandgates.equipment.CatalogArtifactEffects.nearestGate(player,2)
                        .filter(gate::equals).isPresent(),"Spatial compass reads an actual opened bound native gate");
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(compass.item()));
                    compass.item().use(level,player,net.minecraft.world.InteractionHand.MAIN_HAND);
                    helper.assertTrue(compass.remaining(player.getMainHandItem())==compass.charges()-1
                        &&com.huntersandgates.equipment.ArtifactCooldowns.remaining(player,compass.key())==compass.cooldown(),
                        "Actual native gate scan pays one charge and changes no gate state");
                }
                // Normal entity serialization; the reconstructed gate stays detached
                // so it cannot duplicate the real gate or claim a second native site.
                var saved=gate.saveWithoutId(new CompoundTag());
                restored=SololevelingModEntities.DATAPACK_GATE.get().create(level);
                helper.assertTrue(restored!=null,"Native detached gate created for save decoding");
                restored.load(saved.copy());
                helper.assertTrue(restored.getUUID().equals(gate.getUUID()),"Saved native gate UUID retained");
                checkBinding(helper,restored,expected,nativeRank);
                LogUtils.getLogger().info("HG_PHASE6_EXPANSION_BINDING rank={} dungeon={} carrier=S uuid={} red={} savedRankRetained=true",
                    rank,expected.dungeon(),gate.getUUID(),expected.red());
            }finally{
                if(restored!=null)restored.discard();
                // Always release the donor site lease and remove only gates this
                // individual bounded test actually opened, including failures.
                for(var gate:level.getEntitiesOfClass(DatapackGateEntity.class,search)){
                    if(!before.contains(gate.getUUID())){
                        try{release.invoke(null,gate,level);}finally{gate.discard();}
                    }
                }
            }
            helper.assertTrue(level.getEntitiesOfClass(DatapackGateEntity.class,search).stream()
                .allMatch(g->before.contains(g.getUUID())),"No fixture gate remains: "+rank);
            helper.assertTrue(ledger.size()==originalReceipts&&instances.size()==originalInstances,
                "No ore receipt or dungeon instance allocated merely by opening: "+rank);
        }
        helper.succeed();
    }
}
