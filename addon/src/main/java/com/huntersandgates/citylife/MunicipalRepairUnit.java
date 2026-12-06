package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.tournament.TournamentService;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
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
    private MunicipalRepairUnit(){}

    static Unit resolve(InfrastructurePlan.Facility facility,BlockPos position,BlockState state){
        if(state==null||state.isAir()||state.hasBlockEntity()||!state.getFluidState().isEmpty())return null;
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
        if(!actual.is(expected.getBlock())||actual.hasBlockEntity()||!actual.getFluidState().isEmpty())return false;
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
        if(unit==null)return "The retained original state has no supported native repair unit.";
        if(!level.getServer().isSameThread()||!InfrastructureServer.isReady(level,facility.id())
                ||InfrastructureServer.facility(level,facility.id()).filter(facility::equals).isEmpty())return "The original worksite is not ready.";
        if(!level.hasChunkAt(unit.requested()))return "Native repair waits for its original work cell to be loaded.";
        for(var cell:unit.cells()){
            var pos=cell.position();
            if(!inside(facility,pos)||!level.getWorldBorder().isWithinBounds(pos)||level.isOutsideBuildHeight(pos))return "The original repair leaves its reserved site.";
            if(!loadedNeighbors(level,pos))return "Native repair waits for its actual neighboring terrain to be loaded.";
            if(TrainingService.blocksAt(level,pos)||TournamentService.protectedBlock(level,pos))return "Native repair is paused by active site protection.";
            if(level.getBlockEntity(pos)!=null)return "A changed inventory or block entity occupies the original repair.";
            var current=level.getBlockState(pos);
            if(!current.isAir()&&!(unit.cells().size()==2&&matches(current,cell.state())))
                return "A changed door counterpart must be inspected before repair.";
            if(!level.getEntities((Entity)null,new AABB(pos),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty())
                return "Native repair waits for an occupied work cell to clear.";
            boolean upper=cell.state().getBlock() instanceof DoorBlock&&cell.state().getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER;
            if(!upper&&!cell.state().canSurvive(level,pos))return "The original block is missing its native support.";
        }
        return missing(level,unit)==0?"The complete original repair unit already exists.":null;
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
                if(!level.getBlockState(cell.position()).isAir())continue;
                if(!cell.state().canSurvive(level,cell.position()))return false;
                // Retain the reservation unless rollback proves it is safe to
                // return it, including when a native callback throws.
                outcome=WriteOutcome.MATERIAL_RETAINED;
                written.add(cell);
                if(!level.setBlock(cell.position(),cell.state(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))return false;
            }
            for(var cell:written){
                var actual=level.getBlockState(cell.position());
                if(!matches(actual,cell.state()))return false;
                var shaped=Block.updateFromNeighbourShapes(actual,level,cell.position());
                if(!matches(shaped,cell.state())||!shaped.canSurvive(level,cell.position()))return false;
                if(!actual.equals(shaped)&&!level.setBlock(cell.position(),shaped,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))return false;
            }
            for(var cell:written){
                var actual=level.getBlockState(cell.position());
                if(!matches(actual,cell.state()))return false;
                actual.updateNeighbourShapes(level,cell.position(),Block.UPDATE_ALL);
                level.updateNeighborsAt(cell.position(),actual.getBlock());
            }
            for(var cell:unit.cells()){
                var actual=level.getBlockState(cell.position());
                if(!matches(actual,cell.state())||!actual.canSurvive(level,cell.position())||level.getBlockEntity(cell.position())!=null)return false;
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
                    if(level.hasChunkAt(cell.position())&&level.getBlockEntity(cell.position())==null
                            &&matches(level.getBlockState(cell.position()),cell.state()))
                        if(level.setBlock(cell.position(),Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))removed.add(cell);
                }
                for(var cell:removed)if(level.hasChunkAt(cell.position()))level.updateNeighborsAt(cell.position(),cell.state().getBlock());
            }finally{
                // Check after synchronous rollback notifications too. Unknown
                // unloaded or changed native state cannot justify a refund.
                if(written.stream().allMatch(cell->level.hasChunkAt(cell.position())
                        &&level.getBlockEntity(cell.position())==null&&level.getBlockState(cell.position()).isAir()))
                    outcome=WriteOutcome.ROLLED_BACK;
            }
        }
    }
}
