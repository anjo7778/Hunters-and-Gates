package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.city.infrastructure.MunicipalOreYard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Original public production, intake and storage assets. The existing
 * repair record, real stock/cargo, native writer, crew and payment own
 * replacement. No original inventory contents are recorded or replayed. */
final class MunicipalWorkshopAssets {
    private MunicipalWorkshopAssets(){}
    static boolean cell(InfrastructurePlan.Facility facility,BlockPos position){
        return facility!=null&&facility.municipalWorkshopAssetRepair()
                &&(position.equals(MunicipalRepairProduction.bench(facility))||position.equals(MunicipalOreYard.furnace(facility))
                    ||position.equals(facility.terminal())||position.equals(MunicipalRepairSupply.locker(facility)));
    }
    static MunicipalRepairSupply.Required required(InfrastructurePlan.Facility facility,BlockPos position,BlockState original){
        if(!cell(facility,position)||original==null||!original.getFluidState().isEmpty())return null;
        var expected=ModernFacilityTemplates.block(facility,position.getX(),position.getY(),position.getZ());
        if(expected==null)return null;
        // The location, not the donated barrel's facing or contents, owns storage.
        if(position.equals(MunicipalRepairSupply.locker(facility)))
            return expected.is(Blocks.BARREL)&&original.is(Blocks.BARREL)
                    ?new MunicipalRepairSupply.Required(Items.BARREL,expected.setValue(net.minecraft.world.level.block.BarrelBlock.OPEN,false)):null;
        if(position.equals(MunicipalRepairProduction.bench(facility)))
            return expected.is(Blocks.CRAFTING_TABLE)&&original.equals(expected)
                    ?new MunicipalRepairSupply.Required(Items.CRAFTING_TABLE,expected):null;
        // The original terminal reopens empty; native books and redstone
        // activity are not recoverable from the recorded block properties.
        if(position.equals(facility.terminal()))
            return expected.is(Blocks.LECTERN)&&original.is(Blocks.LECTERN)
                    &&original.setValue(LecternBlock.HAS_BOOK,false).setValue(LecternBlock.POWERED,false).equals(expected)
                    ?new MunicipalRepairSupply.Required(Items.LECTERN,expected):null;
        // LIT is native process state, never replacement fuel or work. Fixed
        // orientation must still be the recorded original template asset.
        return expected.is(Blocks.FURNACE)&&original.is(Blocks.FURNACE)
                &&original.setValue(FurnaceBlock.LIT,false).equals(expected)
                ?new MunicipalRepairSupply.Required(Items.FURNACE,expected):null;
    }
    static boolean machine(InfrastructurePlan.Facility facility,BlockPos position,BlockState state){
        var required=required(facility,position,state);
        return required!=null&&(required.item()==Items.FURNACE||required.item()==Items.LECTERN||required.item()==Items.BARREL);
    }
    static boolean recordable(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility,BlockPos position,BlockState previous){
        if(required(facility,position,previous)==null||!MunicipalPowerService.bound(state,InfrastructureServer.planFor(level).orElse(null)))return false;
        var property=state.property(facility.id());
        if(property==null||!property.owner().equals(CityLifeState.Owner.publicOwner(facility.countryId()))
                ||property.country()!=facility.countryId()||property.city()!=facility.cityId()
                ||!property.kind().equals(facility.kind().name())||property.locked()||property.renter()!=null)return false;
        if(!previous.hasBlockEntity())return true;
        if(previous.is(Blocks.BARREL))return level.getBlockEntity(position) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel
                &&!barrel.isRemoved()&&barrel.getType()==BlockEntityType.BARREL;
        if(previous.is(Blocks.LECTERN))return level.getBlockEntity(position) instanceof LecternBlockEntity lectern
                &&!lectern.isRemoved()&&lectern.getType()==BlockEntityType.LECTERN;
        return level.getBlockEntity(position) instanceof FurnaceBlockEntity furnace&&!furnace.isRemoved()
                &&furnace.getType()==BlockEntityType.FURNACE;
    }
    /** Inspect the native object created by this missing-cell write. Never
     * empty, load NBT into, reset or replace a surviving inventory/process. */
    static boolean pristine(ServerLevel level,BlockPos position,BlockState expected){
        if(!level.hasChunkAt(position)||!level.getBlockState(position).equals(expected))return false;
        if(expected.is(Blocks.BARREL)){
            return !expected.getValue(net.minecraft.world.level.block.BarrelBlock.OPEN)
                    &&level.getBlockEntity(position) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel
                    &&MunicipalStorageRecovery.pristine(level,barrel);
        }
        if(expected.is(Blocks.LECTERN)){
            if(expected.getValue(LecternBlock.HAS_BOOK)||expected.getValue(LecternBlock.POWERED)
                    ||!(level.getBlockEntity(position) instanceof LecternBlockEntity lectern)
                    ||lectern.isRemoved()||lectern.getType()!=BlockEntityType.LECTERN||!lectern.getBook().isEmpty())return false;
            var tag=lectern.saveWithoutMetadata(level.registryAccess());
            return !tag.contains("Book")&&tag.getInt("Page")==0;
        }
        if(!expected.is(Blocks.FURNACE)||expected.getValue(FurnaceBlock.LIT)
                ||!(level.getBlockEntity(position) instanceof FurnaceBlockEntity furnace)
                ||furnace.isRemoved()||furnace.getType()!=BlockEntityType.FURNACE||!furnace.isEmpty())return false;
        var tag=furnace.saveWithoutMetadata(level.registryAccess());
        return tag.contains("BurnTime",Tag.TAG_ANY_NUMERIC)&&tag.getInt("BurnTime")==0
                &&tag.contains("CookTime",Tag.TAG_ANY_NUMERIC)&&tag.getInt("CookTime")==0
                &&tag.getCompound("RecipesUsed").isEmpty()&&!tag.contains("CustomName")
                &&tag.getString("Lock").isEmpty();
    }
    /** The ordinary reconstruction pass may ask the development owner for a
     * settled idle-handed engineer only after this exact work is actionable. */
    static InfrastructurePlan.Facility readyWork(ServerLevel level,CityLifeState state,CityLifeState.RepairJob job,
                                                 CityLifeState.Business company){
        if(!level.getServer().isSameThread()||!state.reconstructionCommit||job==null||state.repairs.get(job.id)!=job
                ||job.complete()||job.writing||job.repairWorker!=null||job.repairCargo!=null||job.supportState()
                ||job.work!=CityLifeState.RepairWork.RESTORE_BLOCK)return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return null;
        var source=plan.facility(job.facility).filter(InfrastructurePlan.Facility::municipalRepairSupplier).orElse(null);
        if(source==null||!source.municipalWorkshopAssetRepair()||!source.id().equals(job.facility)
                ||company==null||company!=state.business(source.id())||company.cash>=CityLifeState.MAX_MONEY
                ||state.publicBalance(source.countryId())<1)return null;
        var record=job.blocks.get(job.cursor);var p=record.position();var position=new BlockPos(p.x(),p.y(),p.z());
        var original=CityReconstruction.restore(record);
        var required=MunicipalRepairSupply.waterReservoir(source,position)
                ?MunicipalRepairSupply.requiredItem(source,position,original):required(source,position,original);
        return required!=null
                &&MunicipalRepairUnit.blocked(level,source,MunicipalRepairUnit.resolve(source,position,required.replacement()))==null
                &&(MunicipalRepairSupply.prepare(level,state,source,position,original)!=null
                    ||MunicipalRepairProduction.workshopHardwareReadyForHandover(level,state,job,source))
                ?source:null;
    }
    /** A lost recorded terminal can be behind other original damage in
     * the same immutable ordered job. Do not reorder records, advance cursors
     * or create a second repair owner just to bootstrap intake. */
    static boolean terminalRecoveryPending(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(state==null||state.reconstructionCommit||!source.municipalWorkshopAssetRepair()
                ||!MunicipalPowerService.bound(state,InfrastructureServer.planFor(level).orElse(null))
                ||MunicipalRepairSupply.storage(level,state,source)==null)return false;
        var terminal=source.terminal();
        if(!level.hasChunkAt(terminal)||!level.getBlockState(terminal).isAir()||level.getBlockEntity(terminal)!=null)return false;
        var position=new CityLifeState.Position(terminal.getX(),terminal.getY(),terminal.getZ());
        for(var job:state.repairs.values()){
            if(job.complete()||job.writing||job.work!=CityLifeState.RepairWork.RESTORE_BLOCK
                    ||!source.id().equals(job.facility))continue;
            for(int index=job.cursor;index<job.blocks.size();index++){
                if(job.paidAhead.contains(index))continue;
                var record=job.blocks.get(index);
                if(!record.position().equals(position))continue;
                var required=required(source,terminal,CityReconstruction.restore(record));
                if(required!=null&&required.item()==Items.LECTERN)return true;
            }
        }
        return false;
    }
    /** Only current finite finished hardware, never general materials or
     * later records, can use the emergency sale. The original live work
     * and storage predicates still authorize each individual replacement. */
    static boolean emergencyIntakeDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String item){
        if(!java.util.Set.of("minecraft:crafting_table","minecraft:furnace","minecraft:lectern").contains(item))return false;
        return terminalRecoveryPending(level,state,source)&&intakeDemand(level,state,source,item)==1;
    }
    /** One current actual missing hardware item may use the existing funded
     * supplier intake. No raw recipe can manufacture its own missing bench,
     * and no courier sale from this supplier to itself is created. */
    static int intakeDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String item){
        if(state==null||state.reconstructionCommit||!source.municipalWorkshopAssetRepair()
                ||!MunicipalPowerService.bound(state,InfrastructureServer.planFor(level).orElse(null))
                ||MunicipalRepairSupply.storage(level,state,source)==null)return 0;
        for(var job:state.repairs.values()){
            if(job.complete()||job.writing||job.repairCargo!=null||job.work!=CityLifeState.RepairWork.RESTORE_BLOCK
                    ||!source.id().equals(job.facility)||job.supportState())continue;
            var record=job.blocks.get(job.cursor);var p=record.position();var position=new BlockPos(p.x(),p.y(),p.z());
            var required=required(source,position,CityReconstruction.restore(record));
            if(required==null||required.item()==Items.BARREL
                    ||!BuiltInRegistries.ITEM.getKey(required.item()).toString().equals(item))continue;
            var unit=MunicipalRepairUnit.resolve(source,position,required.replacement());
            if(MunicipalRepairUnit.blocked(level,source,unit)==null)return 1;
        }
        return 0;
    }
}
