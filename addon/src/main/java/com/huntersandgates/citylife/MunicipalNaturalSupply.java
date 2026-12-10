package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A bounded extension of the original regional supplier's worksite. Original
 * chunk witnesses and Society depletion deny reminting; neither owns stock.
 * The normal worker, barrel, native loot, tool and active demand still decide
 * every extraction. There are no tickets, terrain scans or generated inputs. */
final class MunicipalNaturalSupply {
    private static final int RANGE=96,CHUNK_RADIUS=5,MAX_CENSUSES=16;
    private record Witness(MunicipalNaturalDepositCensus census,int index){}
    private record Query(String facility,Block expected,boolean prospective){}
    private record Observed(CityLifeState owner,long tick,java.util.Map<Query,List<BlockPos>> cells){}
    private static final java.util.WeakHashMap<ServerLevel,Observed> OBSERVED=new java.util.WeakHashMap<>();
    private MunicipalNaturalSupply(){}
    private static CityLifeState owner(ServerLevel level,InfrastructurePlan.Facility facility){
        if(!level.getServer().isSameThread()||!facility.regionalExtraction())return null;
        var state=SocietyServices.publishedCityState(level.getServer()).orElse(null);
        var plan=InfrastructureServer.planFor(level).orElse(null);
        return state!=null&&plan!=null&&MunicipalPowerService.bound(state,plan)
                &&plan.regionalRecoveryDonors().contains(facility)?state:null;
    }
    private static boolean sameCountry(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos at){
        return CountryServer.publishedCountries(level.getServer()).orElse(List.of()).stream()
                .filter(c->c.id()==facility.countryId()).anyMatch(c->c.bounds().contains(at.getX()+.5,at.getZ()+.5)
                        &&c.bounds().contains(facility.terminal().getX()+.5,facility.terminal().getZ()+.5));
    }
    private static Witness witness(ServerLevel level,CityLifeState state,BlockPos at){
        var chunk=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        if(chunk==null)return null;
        var census=MunicipalNaturalDepositProvenance.original(level,chunk).orElse(null);
        if(census==null)return null;
        for(int i=0;i<census.cells().size();i++){
            var cell=census.cells().get(i);
            if(cell.x()==(at.getX()&15)&&cell.z()==(at.getZ()&15)&&cell.y()==at.getY()
                    &&census.live(i)&&state.naturalDeposits.available(census.x(),census.z(),census.fingerprint(),census.cells().size(),i))
                return new Witness(census,i);
        }
        return null;
    }
    static boolean safe(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos at,Block expected){
        var state=owner(level,facility);
        if(state==null||facility.terminal().distSqr(at)>RANGE*RANGE||!sameCountry(level,facility,at)
                ||!MunicipalNaturalDepositProvenance.wilderness(level,at.getX()>>4,at.getZ()>>4)
                ||!level.hasChunkAt(at)||level.isOutsideBuildHeight(at)||!level.getWorldBorder().isWithinBounds(at)
                ||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                ||TrainingService.blocksAt(level,at)||TournamentService.protectedBlock(level,at)
                ||level.getBlockEntity(at)!=null||!level.getBlockState(at).is(expected)
                ||!level.getBlockState(at).getFluidState().isEmpty()
                ||!level.getEntities((Entity)null,new AABB(at).inflate(0,1,0),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty())return false;
        var original=witness(level,state,at);
        if(original==null||!original.census().mineable(original.census().cells().get(original.index()))
                ||!original.census().cells().get(original.index()).block().equals(BuiltInRegistries.BLOCK.getKey(expected).toString()))return false;
        // Do not cause fluid ingress, falling terrain, or undermine later
        // player-built support. Every neighboring access stays loaded.
        for(var direction:Direction.values()){
            var neighbor=at.relative(direction);
            if(!level.hasChunkAt(neighbor)||!level.getBlockState(neighbor).getFluidState().isEmpty())return false;
        }
        var above=level.getBlockState(at.above());
        return !(above.getBlock() instanceof FallingBlock)&&(above.isAir()||witness(level,state,at.above())!=null);
    }
    /** At most121 non-loading chunk/census lookups and16 original32-cell
     * block observations per query per20 ticks. Spent or unrelated censuses
     * do not conceal a later available deposit in this fixed neighborhood.
     * Sorting favors nearby actual sites. Authored founding cells retain
     * priority in the caller; these witnesses only extend finite supply. */
    static List<BlockPos> cells(ServerLevel level,InfrastructurePlan.Facility facility,Block expected){
        return cells(level,facility,expected,false);
    }
    /** Original ore with a complete finite witnessed excavation prefix. This
     * is prospective recipe feasibility, never an attendance/loot receipt. */
    static List<BlockPos> prospectiveCells(ServerLevel level,InfrastructurePlan.Facility facility,Block expected){
        return cells(level,facility,expected,true);
    }
    private static List<BlockPos> cells(ServerLevel level,InfrastructurePlan.Facility facility,Block expected,boolean prospective){
        var state=owner(level,facility);if(state==null)return List.of();
        var observed=OBSERVED.get(level);long now=level.getGameTime()/20;
        if(observed==null||observed.owner()!=state||observed.tick()!=now){
            observed=new Observed(state,now,new java.util.HashMap<>());OBSERVED.put(level,observed);
        }
        var query=new Query(facility.id(),expected,prospective);var cached=observed.cells().get(query);
        if(cached!=null)return cached;
        if(observed.cells().size()>=32)return List.of();
        var origin=facility.terminal();var positions=new ArrayList<BlockPos>();var chunks=new ArrayList<BlockPos>();
        int cx=origin.getX()>>4,cz=origin.getZ()>>4;
        for(int x=cx-CHUNK_RADIUS;x<=cx+CHUNK_RADIUS;x++)for(int z=cz-CHUNK_RADIUS;z<=cz+CHUNK_RADIUS;z++)chunks.add(new BlockPos(x,0,z));
        chunks.sort(Comparator.comparingLong(p->(long)(p.getX()-cx)*(p.getX()-cx)+(long)(p.getZ()-cz)*(p.getZ()-cz)));
        int inspectedCensuses=0;
        for(var coordinate:chunks){
            var chunk=level.getChunkSource().getChunkNow(coordinate.getX(),coordinate.getZ());if(chunk==null)continue;
            var census=MunicipalNaturalDepositProvenance.original(level,chunk).orElse(null);
            if(census==null||census.cells().isEmpty())continue;
            boolean relevant=false;String expectedId=BuiltInRegistries.BLOCK.getKey(expected).toString();
            for(int i=0;i<census.cells().size();i++)if(census.mineable(census.cells().get(i))&&census.cells().get(i).block().equals(expectedId)&&census.live(i)
                    &&state.naturalDeposits.available(census.x(),census.z(),census.fingerprint(),census.cells().size(),i)){relevant=true;break;}
            if(!relevant)continue;
            if(inspectedCensuses++==MAX_CENSUSES)break;
            for(var cell:census.cells()){
                var at=new BlockPos((census.x()<<4)+cell.x(),cell.y(),(census.z()<<4)+cell.z());
                if(!census.mineable(cell)||!cell.block().equals(expectedId))continue;
                if(prospective){
                    var prefix=census.quarry()?quarryPrefix(level,facility,at,expected):List.<MiningCell>of();
                    if(!prefix.isEmpty()&&readyMiningCell(level,facility,prefix.getFirst()))positions.add(at);
                }else if(safe(level,facility,at,expected)&&!approaches(level,origin,at,null).isEmpty())positions.add(at);
            }
        }
        positions.sort(Comparator.comparingDouble(origin::distSqr));
        var result=List.copyOf(positions);observed.cells().put(query,result);return result;
    }
    static boolean quarryCell(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos target){
        var state=owner(level,facility);var original=state==null?null:witness(level,state,target);
        return original!=null&&original.census().quarry()&&original.census().mineable(original.census().cells().get(original.index()));
    }
    record MiningCell(BlockPos position,Block block,net.minecraft.world.item.Item drop){}
    /** Deterministic ordinary one-item loot only. Actual native loot and exact
     * inventory receipt remain authoritative at each attended extraction. */
    private static net.minecraft.world.item.Item ordinaryDrop(Block block){
        if(block==net.minecraft.world.level.block.Blocks.STONE)return net.minecraft.world.item.Items.COBBLESTONE;
        if(block==net.minecraft.world.level.block.Blocks.DEEPSLATE)return net.minecraft.world.item.Items.COBBLED_DEEPSLATE;
        if(block==net.minecraft.world.level.block.Blocks.IRON_ORE||block==net.minecraft.world.level.block.Blocks.DEEPSLATE_IRON_ORE)return net.minecraft.world.item.Items.RAW_IRON;
        if(block==net.minecraft.world.level.block.Blocks.COAL_ORE||block==net.minecraft.world.level.block.Blocks.DEEPSLATE_COAL_ORE)return net.minecraft.world.item.Items.COAL;
        if(block==net.minecraft.world.level.block.Blocks.GRASS_BLOCK||block==net.minecraft.world.level.block.Blocks.DIRT)return net.minecraft.world.item.Items.DIRT;
        if(block==net.minecraft.world.level.block.Blocks.ROOTED_DIRT)return net.minecraft.world.item.Items.ROOTED_DIRT;
        if(block==net.minecraft.world.level.block.Blocks.COARSE_DIRT)return net.minecraft.world.item.Items.COARSE_DIRT;
        return null;
    }
    /** At most32 original blocks of one2x2x8 face. Retired air may be walked
     * through, but a retired replacement is never mined again. Unknown blocks,
     * loot, fluids, ownership, or changed originals refuse the entire prefix. */
    static List<MiningCell> quarryPrefix(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos target,Block expected){
        var state=owner(level,facility);if(state==null||facility.terminal().distSqr(target)>RANGE*RANGE
                ||!sameCountry(level,facility,target)||!level.hasChunkAt(target)
                ||!MunicipalNaturalDepositProvenance.wilderness(level,target.getX()>>4,target.getZ()>>4))return List.of();
        var original=witness(level,state,target);
        if(original==null||!original.census().quarry()||!level.getBlockState(target).is(expected))return List.of();
        var census=original.census();
        if(!census.mineable(census.cells().get(original.index())))return List.of();
        if(census.stairway())return stairPrefix(level,facility,state,census,target);
        var remaining=new ArrayList<MiningCell>();
        for(int i=0;i<census.cells().size();i++){
            var cell=census.cells().get(i);var at=new BlockPos((census.x()<<4)+cell.x(),cell.y(),(census.z()<<4)+cell.z());
            if(at.getY()<target.getY()||at.getY()==target.getY()&&!at.equals(target))continue;
            var current=level.getBlockState(at);
            boolean available=census.live(i)&&state.naturalDeposits.available(census.x(),census.z(),census.fingerprint(),census.cells().size(),i);
            if(!available){if(current.isAir())continue;return List.of();}
            if(!BuiltInRegistries.BLOCK.getKey(current.getBlock()).toString().equals(cell.block())
                    ||!current.getFluidState().isEmpty()||current.hasBlockEntity()
                    ||facility.terminal().distSqr(at)>RANGE*RANGE||!sameCountry(level,facility,at)
                    ||level.isOutsideBuildHeight(at)||!level.getWorldBorder().isWithinBounds(at)
                    ||TrainingService.blocksAt(level,at)||TournamentService.protectedBlock(level,at))return List.of();
            var drop=ordinaryDrop(current.getBlock());if(drop==null)return List.of();
            remaining.add(new MiningCell(at,current.getBlock(),drop));
        }
        remaining.sort(Comparator.comparingInt((MiningCell c)->c.position().getY()).reversed()
                .thenComparingInt(c->c.position().getZ()).thenComparingInt(c->c.position().getX()));
        return List.copyOf(remaining);
    }
    private static BlockPos absolute(MunicipalNaturalDepositCensus census,MunicipalNaturalDepositCensus.Position point){
        return new BlockPos((census.x()<<4)+point.x(),point.y(),(census.z()<<4)+point.z());
    }
    private static boolean allowedAccess(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos at){
        return facility.terminal().distSqr(at)<=RANGE*RANGE&&sameCountry(level,facility,at)&&level.hasChunkAt(at)
                &&!level.isOutsideBuildHeight(at)&&level.getWorldBorder().isWithinBounds(at)
                &&!TrainingService.blocksAt(level,at)&&!TournamentService.protectedBlock(level,at)
                &&level.getBlockEntity(at)==null&&level.getBlockState(at).getFluidState().isEmpty();
    }
    /** Three-block descending clearance retains every original full support
     * floor. Each partial cut admits the reverse one-block ascent; roof caps
     * confer no material authority. Restored retired cells refuse the route. */
    private static List<MiningCell> stairPrefix(ServerLevel level,InfrastructurePlan.Facility facility,CityLifeState state,
                                              MunicipalNaturalDepositCensus census,BlockPos target){
        var originals=new java.util.HashMap<BlockPos,Integer>();
        for(int i=0;i<census.cells().size();i++)originals.put(absolute(census,census.cells().get(i).position()),i);
        var order=new java.util.LinkedHashSet<BlockPos>();
        for(var point:census.access()){
            var foot=absolute(census,point);var floor=foot.below();
            var floorIndex=originals.get(floor);
            if(!allowedAccess(level,facility,floor)||floorIndex==null||!census.live(floorIndex)
                    ||!state.naturalDeposits.available(census.x(),census.z(),census.fingerprint(),census.cells().size(),floorIndex))return List.of();
            var support=level.getBlockState(floor);var id=BuiltInRegistries.BLOCK.getKey(support.getBlock()).toString();
            if(!id.equals(census.cells().get(floorIndex).block())||(!MunicipalNaturalDepositCensus.BLOCKS.contains(id)&&!MunicipalNaturalDepositCensus.SOILS.contains(id))
                    ||!support.isCollisionShapeFullBlock(level,floor))return List.of();
            order.add(foot.above(2));order.add(foot.above());order.add(foot);
        }
        order.add(absolute(census,census.target()));
        // Validate empty original slots too: later player blocks are not a
        // new excavation authority. No chunk loading or additional search.
        var all=new java.util.LinkedHashSet<>(order);
        for(var point:census.access())all.add(absolute(census,point).above(3));
        all.add(absolute(census,census.target()).above());
        for(var at:all){
            if(!allowedAccess(level,facility,at))return List.of();
            var current=level.getBlockState(at);var index=originals.get(at);
            if(index==null){if(!current.isAir())return List.of();continue;}
            boolean live=census.live(index)&&state.naturalDeposits.available(census.x(),census.z(),census.fingerprint(),census.cells().size(),index);
            if(!live){if(!current.isAir())return List.of();continue;}
            if(!BuiltInRegistries.BLOCK.getKey(current.getBlock()).toString().equals(census.cells().get(index).block()))return List.of();
        }
        var remaining=new ArrayList<MiningCell>();boolean found=false;
        for(var at:order){
            if(!level.getBlockState(at).isAir()){
                var block=level.getBlockState(at).getBlock();var drop=ordinaryDrop(block);if(drop==null)return List.of();
                remaining.add(new MiningCell(at,block,drop));
            }
            if(at.equals(target)){found=true;break;}
        }
        return found?List.copyOf(remaining):List.of();
    }
    static boolean readyMiningCell(ServerLevel level,InfrastructurePlan.Facility facility,MiningCell cell){
        return safe(level,facility,cell.position(),cell.block())&&!approaches(level,facility.terminal(),cell.position(),null).isEmpty();
    }
    /** The depletion witness is saved before block removal or item credit.
     * An interrupted/failed save leaves the material uncredited and retired
     * conservatively. No backup promotion and no direct primary-file write. */
    static boolean retireBeforeExtraction(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility,BlockPos at,Block expected){
        if(owner(level,facility)!=state||!safe(level,facility,at,expected))return false;
        var original=witness(level,state,at);if(original==null)return false;
        // Keep the existing combined city domain budget, with room for one
        // bounded witness; a near-full owner pauses rather than growing limits.
        if(CityLifeCodec.encode(state).getBytes(java.nio.charset.StandardCharsets.UTF_8).length>CityLifeCodec.MAX_BYTES-1024)return false;
        var census=original.census();
        if(!state.naturalDeposits.retire(census.x(),census.z(),census.fingerprint(),census.cells().size(),original.index()))return false;
        state.changed();SocietyServices.changed(level.getServer());
        return SocietyServices.checkpointPublishedCity(level.getServer(),state);
    }
    private static boolean loadedBetween(ServerLevel level,BlockPos first,BlockPos last){
        for(int x=Math.min(first.getX(),last.getX())>>4;x<=(Math.max(first.getX(),last.getX())>>4);x++)
            for(int z=Math.min(first.getZ(),last.getZ())>>4;z<=(Math.max(first.getZ(),last.getZ())>>4);z++)if(!level.hasChunk(x,z))return false;
        return true;
    }
    static boolean present(ServerLevel level,Villager body,InfrastructurePlan.Facility facility,BlockPos target){
        if(body==null||body.level()!=level||!body.isAlive()||body.isRemoved()||body.isPassenger()||!body.onGround()
                ||body.isInWater()||body.isOnFire()||body.blockPosition().below().equals(target)
                ||body.distanceToSqr(Vec3.atCenterOf(target))>36||facility.terminal().distSqr(body.blockPosition())>RANGE*RANGE
                ||!CityLifeService.safeSpawn(level,body.blockPosition(),body)||!loadedBetween(level,body.blockPosition(),target))return false;
        var city=owner(level,facility);var original=city==null?null:witness(level,city,target);
        // Descend each actual excavated layer before mining the next one.
        // This avoids cutting an unwalkable multi-block shaft from its rim.
        if(original!=null&&original.census().quarry()&&body.getY()>target.getY()+1.01)return false;
        var hit=level.clip(new ClipContext(body.getEyePosition(),Vec3.atCenterOf(target),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(target);
    }
    /** The same36 loaded stances are used for planning and actual navigation.
     * A completely buried cell must not conceal a later exposed witness.
     * Planning ignores transient occupants; the actual worker still requires
     * safeSpawn, native path reachability and final physical attendance.
     * This does not remove overburden or assert a route from the worker. */
    private static List<BlockPos> approaches(ServerLevel level,BlockPos origin,BlockPos target,Villager body){
        var candidates=new ArrayList<BlockPos>();
        for(var direction:Direction.Plane.HORIZONTAL)for(int distance=1;distance<=3;distance++)for(int rise=-1;rise<=1;rise++){
            var approach=target.relative(direction,distance).above(rise);
            if(origin.distSqr(approach)>RANGE*RANGE||approach.below().equals(target)
                    ||level.isOutsideBuildHeight(approach)||level.isOutsideBuildHeight(approach.above())
                    ||!level.getWorldBorder().isWithinBounds(approach)||!loadedBetween(level,approach,target)
                    ||!level.hasChunkAt(approach.below())||!level.hasChunkAt(approach.above()))continue;
            if(body!=null){if(!CityLifeService.safeSpawn(level,approach,body))continue;}
            else{
                var volume=new AABB(approach.getX()+.2,approach.getY(),approach.getZ()+.2,
                        approach.getX()+.8,approach.getY()+1.95,approach.getZ()+.8);
                if(!level.getBlockState(approach.below()).isFaceSturdy(level,approach.below(),Direction.UP)
                        ||!level.noCollision(null,volume)||level.containsAnyLiquid(volume))continue;
            }
            var hit=level.clip(new ClipContext(Vec3.atBottomCenterOf(approach).add(0,body==null?1.62:body.getEyeHeight(),0),
                    Vec3.atCenterOf(target),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,
                    body==null?net.minecraft.world.phys.shapes.CollisionContext.empty():net.minecraft.world.phys.shapes.CollisionContext.of(body)));
            if(hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(target))candidates.add(approach);
        }
        return candidates;
    }
    static boolean navigate(ServerLevel level,CityLifeState.Civilian worker,Villager body,InfrastructurePlan.Facility facility,BlockPos target){
        if(body==null||body.isPassenger()||body.level()!=level||facility.terminal().distSqr(target)>RANGE*RANGE
                ||facility.terminal().distSqr(body.blockPosition())>RANGE*RANGE||!loadedBetween(level,body.blockPosition(),target))return false;
        worker.position=new CityLifeState.Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        if(present(level,body,facility,target)){
            body.getNavigation().stop();body.getLookControl().setLookAt(target.getX()+.5,target.getY()+.5,target.getZ()+.5);return true;
        }
        var candidates=approaches(level,facility.terminal(),target,body);
        candidates.sort(Comparator.comparingDouble(p->body.distanceToSqr(Vec3.atBottomCenterOf(p))));
        for(var approach:candidates){
            var path=body.getNavigation().createPath(approach,0);
            if(path==null||!path.canReach()||!path.getTarget().equals(approach)||path.getEndNode()==null||!path.getEndNode().asBlockPos().equals(approach))continue;
            boolean bounded=true;
            for(int i=0;i<path.getNodeCount();i++){
                var at=path.getNode(i).asBlockPos();if(facility.terminal().distSqr(at)>RANGE*RANGE||!level.hasChunkAt(at)||at.below().equals(target)){bounded=false;break;}
            }
            if(!bounded)continue;
            HunterCityTravel.navigateTransit(level,body,approach,.25);return true;
        }
        body.getNavigation().stop();return true;
    }
}
