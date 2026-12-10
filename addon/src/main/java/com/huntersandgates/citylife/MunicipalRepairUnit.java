package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.tournament.TournamentService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/** A transient native placement derived from one retained original repair
 * record. The existing repair owner keeps its cursor, material, worker and fee.
 * A native door is one item and one work unit, even if both halves were logged. */
final class MunicipalRepairUnit {
    record Cell(BlockPos position,BlockState state){}
    record Unit(BlockPos requested,List<Cell> cells){
        Unit{cells=List.copyOf(cells);}
    }
    enum WriteOutcome { COMPLETED, ROLLED_BACK, MATERIAL_RETAINED }
    enum Hold { NONE, UNSUPPORTED, UNREADY, UNLOADED, UNSAFE, FOREIGN, OCCUPIED, SUPPORT, COMPLETE }
    record Inspection(Hold hold,String message,BlockPos support){}
    private MunicipalRepairUnit(){}

    static Unit resolve(InfrastructurePlan.Facility facility,BlockPos position,BlockState state){
        if(state==null||state.isAir()||!state.getFluidState().isEmpty())return null;
        if(state.hasBlockEntity()){
            var canonical=MunicipalEquipmentRepair.canonical(facility,position,state);
            return canonical!=null&&inside(facility,position)?new Unit(position,List.of(new Cell(position,canonical))):null;
        }
        if(state.getBlock() instanceof DoorBlock){
            var lower=state.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER?position:position.below();
            if(!inside(facility,lower)||!inside(facility,lower.above()))return null;
            return new Unit(position,List.of(new Cell(lower,state.setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER)),
                    new Cell(lower.above(),state.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER))));
        }
        return inside(facility,position)?new Unit(position,List.of(new Cell(position,state))):null;
    }
    private static boolean inside(InfrastructurePlan.Facility facility,BlockPos position){
        return facility.footprint().contains(position.getX(),position.getZ())
                &&position.getY()>=facility.minimumY()&&position.getY()<=facility.maximumY();
    }
    /** Neighbor connections and ordinary activation are native behavior;
     * block identity, door half/hinge/facing and slab quantity are immutable. */
    static boolean matches(BlockState actual,BlockState expected){
        if(!actual.is(expected.getBlock())||!actual.getFluidState().isEmpty()
                ||actual.hasBlockEntity()&&!expected.is(Blocks.FURNACE)&&!expected.is(Blocks.BARREL))return false;
        for(var property:expected.getProperties()){
            if(Set.of("north","south","east","west","shape","open","powered","lit","distance").contains(property.getName()))continue;
            if(!actual.getValue(property).equals(expected.getValue(property)))return false;
        }
        return true;
    }
    private static boolean loadedNeighbors(ServerLevel level,BlockPos position){
        // Native stair/fence shape resolution can inspect an adjacent corner.
        // Refuse an unloaded edge instead of asking native code to load it.
        for(int x:new int[]{-2,0,2})for(int z:new int[]{-2,0,2})
            if(!level.hasChunkAt(position.offset(x,0,z)))return false;
        return true;
    }
    static String blocked(ServerLevel level,InfrastructurePlan.Facility facility,Unit unit){
        return inspect(level,facility,unit).message();
    }
    private static Inspection held(Hold hold,String message){return new Inspection(hold,message,null);}
    /** Inspect every native cell before diagnosing a dependency. In particular,
     * missing lower-door support must not conceal a foreign/protected upper half. */
    static Inspection inspect(ServerLevel level,InfrastructurePlan.Facility facility,Unit unit){
        if(unit==null)return held(Hold.UNSUPPORTED,"The retained original state has no supported native repair unit.");
        if(!level.getServer().isSameThread()||!InfrastructureServer.isReady(level,facility.id())
                ||InfrastructureServer.facility(level,facility.id()).filter(facility::equals).isEmpty())return held(Hold.UNREADY,"The original worksite is not ready.");
        if(!level.hasChunkAt(unit.requested()))return held(Hold.UNLOADED,"Native repair waits for its original work cell to be loaded.");
        for(var cell:unit.cells()){
            var pos=cell.position();
            if(cell.state().hasBlockEntity()&&(MunicipalEquipmentRepair.canonical(facility,pos,cell.state())==null
                    ||!MunicipalEquipmentRepair.publicSite(level,facility)))
                return held(Hold.UNSAFE,"Only the original public operating equipment can be rebuilt empty.");
            if(!inside(facility,pos)||!level.getWorldBorder().isWithinBounds(pos)||level.isOutsideBuildHeight(pos))return held(Hold.UNSAFE,"The original repair leaves its reserved site.");
            if(!loadedNeighbors(level,pos))return held(Hold.UNLOADED,"Native repair waits for its actual neighboring terrain to be loaded.");
            if(TrainingService.blocksAt(level,pos)||TournamentService.protectedBlock(level,pos))return held(Hold.UNSAFE,"Native repair is paused by active site protection.");
            if(level.getBlockEntity(pos)!=null)return held(Hold.FOREIGN,"A changed inventory or block entity occupies the original repair.");
            var current=level.getBlockState(pos);
            if(!current.isAir()&&!(unit.cells().size()==2&&matches(current,cell.state())))
                return held(Hold.FOREIGN,unit.cells().size()==2?"A changed door counterpart must be inspected before repair."
                        :"A changed original work cell must be inspected before repair.");
            if(!level.getEntities((Entity)null,new AABB(pos),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty())
                return held(Hold.OCCUPIED,"Native repair waits for an occupied work cell to clear.");
        }
        for(var cell:unit.cells()){
            boolean upper=cell.state().getBlock() instanceof DoorBlock&&cell.state().getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER;
            if(!upper&&!cell.state().canSurvive(level,cell.position()))
                return new Inspection(Hold.SUPPORT,"The original block is missing its native support.",cell.position().below());
        }
        return missing(level,unit)==0?held(Hold.COMPLETE,"The complete original repair unit already exists."):held(Hold.NONE,null);
    }
    /** Read back an already paid or externally restored unit. This does not
     * reserve stock or reinterpret an occupied/foreign cell as paid work. */
    static boolean completed(ServerLevel level,InfrastructurePlan.Facility facility,Unit unit){
        if(unit==null||!InfrastructureServer.isReady(level,facility.id()))return false;
        for(var cell:unit.cells()){
            var pos=cell.position();
            if(!inside(facility,pos)||!level.getWorldBorder().isWithinBounds(pos)||level.isOutsideBuildHeight(pos)
                    ||!loadedNeighbors(level,pos))return false;
            var actual=level.getBlockState(pos);
            if(!matches(actual,cell.state())||!actual.canSurvive(level,pos))return false;
            if(cell.state().hasBlockEntity()){
                if(MunicipalEquipmentRepair.canonical(facility,pos,cell.state())==null
                        ||!MunicipalEquipmentRepair.publicSite(level,facility)
                        ||!MunicipalEquipmentRepair.pristine(level,pos,cell.state(),level.getBlockEntity(pos)))return false;
            }else if(level.getBlockEntity(pos)!=null)return false;
        }
        return true;
    }
    static boolean doorNeedsInspection(ServerLevel level,InfrastructurePlan.Facility facility,BlockPos position,BlockState state){
        // An incompatible surviving half must retain the original cursor too.
        // The native pair and original record are sufficient across a reload;
        // no failed-write receipt or fresh material may bypass that inspection.
        if(!(state.getBlock() instanceof DoorBlock))return false;
        var unit=resolve(facility,position,state);return unit==null||unit.cells().stream().anyMatch(c->
                !level.hasChunkAt(c.position())||!matches(level.getBlockState(c.position()),c.state()));
    }
    static boolean needsWork(ServerLevel level,Unit unit){
        return unit!=null&&unit.cells().stream().allMatch(c->level.hasChunkAt(c.position())&&level.getBlockEntity(c.position())==null
                &&(level.getBlockState(c.position()).isAir()||unit.cells().size()==2&&matches(level.getBlockState(c.position()),c.state())))
                &&missing(level,unit)>0;
    }
    static int missing(ServerLevel level,Unit unit){
        if(unit==null)return 0;int count=0;
        for(var cell:unit.cells())if(level.hasChunkAt(cell.position())&&level.getBlockState(cell.position()).isAir())count++;
        return count;
    }
    static WriteAttempt attempt(ServerLevel level,InfrastructurePlan.Facility facility,Unit unit){
        return new WriteAttempt(level,facility,unit);
    }
    /** Per-call ownership only. Failure can refund input only after every cell
     * this call attempted to create has actually returned to air. A changed
     * fragment is preserved with its consumed input and no paid work credit. */
    static final class WriteAttempt {
        private final ServerLevel level;
        private final InfrastructurePlan.Facility facility;
        private final Unit unit;
        private final List<Cell> written=new ArrayList<>();
        private final Map<BlockPos,BlockEntity> created=new HashMap<>();
        private final Set<UUID> existingEquipmentDrops=new HashSet<>();
        private WriteOutcome outcome=WriteOutcome.ROLLED_BACK;
        private boolean started;
        private WriteAttempt(ServerLevel level,InfrastructurePlan.Facility facility,Unit unit){
            this.level=level;this.facility=facility;this.unit=unit;
        }
        WriteOutcome outcome(){return outcome;}
        WriteOutcome write(){
            if(started)throw new IllegalStateException("A native repair write cannot be replayed");
            started=true;
            if(blocked(level,facility,unit)!=null)return outcome;
            for(var cell:unit.cells())if(cell.state().hasBlockEntity())
                for(var drop:level.getEntitiesOfClass(ItemEntity.class,new AABB(cell.position()).inflate(2),
                        e->e.getItem().is(cell.state().getBlock().asItem())))existingEquipmentDrops.add(drop.getUUID());
            try{
                if(writeCells())outcome=WriteOutcome.COMPLETED;
            }finally{
                if(outcome!=WriteOutcome.COMPLETED)rollback();
            }
            return outcome;
        }
        private boolean writeCells(){
            // Delay shape propagation only until both native door halves exist.
            // Existing compatible counterparts are never rewritten.
            for(var cell:unit.cells()){
                if(!loadedNeighbors(level,cell.position()))return false;
                if(!level.getBlockState(cell.position()).isAir())continue;
                if(level.getBlockEntity(cell.position())!=null)return false;
                if(!cell.state().canSurvive(level,cell.position()))return false;
                // Retain the reservation unless rollback proves it is safe to
                // return it, including when a native callback throws.
                outcome=WriteOutcome.MATERIAL_RETAINED;
                written.add(cell);
                if(!level.setBlock(cell.position(),cell.state(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))return false;
                if(cell.state().hasBlockEntity()){
                    var entity=level.getBlockEntity(cell.position());
                    if(!MunicipalEquipmentRepair.pristine(level,cell.position(),cell.state(),entity))return false;
                    created.put(cell.position(),entity);
                }
            }
            for(var cell:written){
                if(!loadedNeighbors(level,cell.position()))return false;
                var actual=level.getBlockState(cell.position());
                if(!matches(actual,cell.state()))return false;
                var shaped=Block.updateFromNeighbourShapes(actual,level,cell.position());
                if(!matches(shaped,cell.state())||!shaped.canSurvive(level,cell.position()))return false;
                if(!actual.equals(shaped)&&!level.setBlock(cell.position(),shaped,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))return false;
            }
            for(var cell:written){
                if(!loadedNeighbors(level,cell.position()))return false;
                var actual=level.getBlockState(cell.position());
                if(!matches(actual,cell.state()))return false;
                actual.updateNeighbourShapes(level,cell.position(),Block.UPDATE_ALL);
                level.updateNeighborsAt(cell.position(),actual.getBlock());
            }
            for(var cell:unit.cells()){
                if(!loadedNeighbors(level,cell.position()))return false;
                var actual=level.getBlockState(cell.position());
                if(!matches(actual,cell.state())||!actual.canSurvive(level,cell.position()))return false;
                if(cell.state().hasBlockEntity()){
                    if(!MunicipalEquipmentRepair.publicSite(level,facility)
                            ||TrainingService.blocksAt(level,cell.position())||TournamentService.protectedBlock(level,cell.position())
                            ||!MunicipalEquipmentRepair.pristine(level,cell.position(),cell.state(),created.get(cell.position())))return false;
                }else if(level.getBlockEntity(cell.position())!=null)return false;
            }
            return true;
        }
        private void rollback(){
            try{
                // Include ordinary native open/connection changes in ownership
                // matching. Only cells written by this attempt are eligible.
                // Never delete a foreign block, changed orientation or inventory.
                var removed=new ArrayList<Cell>();
                for(int i=written.size()-1;i>=0;i--){var cell=written.get(i);
                    boolean owned=cell.state().hasBlockEntity()
                            ?MunicipalEquipmentRepair.publicSite(level,facility)&&loadedNeighbors(level,cell.position())
                                &&!TrainingService.blocksAt(level,cell.position())&&!TournamentService.protectedBlock(level,cell.position())
                                &&MunicipalEquipmentRepair.pristine(level,cell.position(),cell.state(),created.get(cell.position()))
                            :level.hasChunkAt(cell.position())&&level.getBlockEntity(cell.position())==null
                                &&matches(level.getBlockState(cell.position()),cell.state());
                    if(owned)
                        if(level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))removed.add(cell);
                }
                for(var cell:removed)if(level.hasChunkAt(cell.position()))level.updateNeighborsAt(cell.position(),cell.state().getBlock());
            }finally{
                // Check after synchronous rollback notifications too. Unknown
                // unloaded or changed native state cannot justify a refund.
                if(written.stream().allMatch(cell->level.hasChunkAt(cell.position())
                        &&level.getBlockEntity(cell.position())==null&&level.getBlockState(cell.position()).isAir()
                        // A native destruction callback can turn the new shell
                        // into a real item drop. Returning its reserved input
                        // as well would duplicate that finite equipment.
                        &&(!cell.state().hasBlockEntity()||level.getEntitiesOfClass(ItemEntity.class,
                                new AABB(cell.position()).inflate(2),e->e.getItem().is(cell.state().getBlock().asItem())
                                        &&!existingEquipmentDrops.contains(e.getUUID())).isEmpty())))
                    outcome=WriteOutcome.ROLLED_BACK;
            }
        }
    }
}
