package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalPowerFixtures;
import com.huntersandgates.city.infrastructure.MunicipalWaterFixtures;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Finite native vessels own all water, wastewater and filter media. There
 * is no virtual stock, offline pumping, generated fuel or second save owner. */
public final class MunicipalWaterWorks {
    private MunicipalWaterWorks(){}
    private static boolean observed(ServerLevel level,BlockPos pos,BlockState state){
        return level.hasChunkAt(pos)&&level.getBlockEntity(pos)==null&&level.getBlockState(pos).equals(state);
    }
    private static boolean writable(ServerLevel level,BlockPos pos){
        if(!level.hasChunkAt(pos)||!level.getWorldBorder().isWithinBounds(pos)||level.isOutsideBuildHeight(pos)
                ||TrainingService.blocksAt(level,pos)||TournamentService.protectedBlock(level,pos))return false;
        // Native block/comparator notifications can inspect adjacent corners.
        // Refuse an unloaded boundary before asking vanilla to perform a write.
        for(int x:new int[]{-2,0,2})for(int z:new int[]{-2,0,2})if(!level.hasChunkAt(pos.offset(x,0,z)))return false;
        return true;
    }
    static boolean loaded(ServerLevel level,InfrastructurePlan.Facility source){
        if(MunicipalWaterFixtures.cells(source).stream().anyMatch(c->!level.hasChunkAt(c.position()))
                ||MunicipalWaterFixtures.pumpCells(source).stream().anyMatch(c->!level.hasChunkAt(c.position()))
                ||MunicipalWaterFixtures.wastewaterValves(source).stream().anyMatch(c->!level.hasChunkAt(c.position())))return false;
        for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)
            if(!level.hasChunkAt(MunicipalWaterFixtures.wastewater(source,i)))return false;
        return true;
    }
    static boolean pumpIntact(ServerLevel level,InfrastructurePlan.Facility source){
        return MunicipalWaterFixtures.pumpCells(source).stream()
                .allMatch(c->level.hasChunkAt(c.position())&&MunicipalPowerFixtures.intact(level.getBlockState(c.position()),c.block()));
    }
    private static boolean wasteConnected(ServerLevel level,InfrastructurePlan.Facility source,int index){
        var tank=MunicipalWaterFixtures.wastewater(source,index);
        return level.hasChunkAt(tank)&&MunicipalWaterFixtures.tank(level.getBlockState(tank))
                &&MunicipalWaterFixtures.wastewaterValves(source).stream().filter(c->c.module()==index)
                    .allMatch(c->level.hasChunkAt(c.position())&&MunicipalPowerFixtures.intact(level.getBlockState(c.position()),c.block()));
    }
    static int wastewaterSpace(ServerLevel level,InfrastructurePlan.Facility source){
        int space=0;
        for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++)if(wasteConnected(level,source,i))
            space+=3-MunicipalWaterFixtures.waterLevel(level.getBlockState(MunicipalWaterFixtures.wastewater(source,i)));
        return space;
    }
    private static boolean cleanConnected(ServerLevel level,InfrastructurePlan.Facility source,int index){
        var tank=MunicipalWaterFixtures.cistern(source,index);
        return level.hasChunkAt(tank)&&level.hasChunkAt(tank.south())&&MunicipalWaterFixtures.tank(level.getBlockState(tank))
                &&level.getBlockState(tank.south()).is(Blocks.IRON_BLOCK);
    }
    private static boolean admitted(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility source){
        return level.getServer().isSameThread()&&MunicipalPowerService.bound(state,plan)
                &&CityLifeService.state(level.getServer())==state&&InfrastructureServer.planFor(level).orElse(null)==plan
                &&source!=null&&source.municipalOperatingUtilities()&&source.kind()==FacilityKind.GOVERNMENT
                &&plan.facility(source.id()).filter(source::equals).isPresent()
                &&MunicipalPowerService.commissioned(level,state,source)&&loaded(level,source)&&pumpIntact(level,source)
                &&MunicipalPowerService.reading(level.getServer(),source.id()).available();
    }
    private record Change(BlockPos pos,BlockState before,BlockState after){}
    /** A short compare-and-write operation. Unknown callback changes keep
     * consumed inputs; rollback never overwrites somebody else's block. */
    private static final class Transfer {
        final ServerLevel level;final List<Change> changes;final List<Change> attempted=new ArrayList<>();
        Transfer(ServerLevel level,List<Change> changes){this.level=level;this.changes=List.copyOf(changes);}
        boolean original(){return changes.stream().allMatch(c->observed(level,c.pos,c.before));}
        boolean completed(){return changes.stream().allMatch(c->observed(level,c.pos,c.after));}
        boolean write(){
            if(!original()||changes.stream().anyMatch(c->!writable(level,c.pos)))return false;
            boolean complete=false;
            try{
                for(var change:changes){
                    if(!writable(level,change.pos)||!observed(level,change.pos,change.before))return false;
                    attempted.add(change);
                    if(!level.setBlock(change.pos,change.after,3)||!observed(level,change.pos,change.after))return false;
                }
                complete=completed();return complete;
            }finally{if(!complete)rollback();}
        }
        void rollback(){
            // Recreating the input is safe only if every written output is
            // still ours. A changed output may already have been consumed.
            if(attempted.stream().anyMatch(c->!observed(level,c.pos,c.after)))return;
            for(int i=attempted.size()-1;i>=0;i--){var c=attempted.get(i);
                if(!writable(level,c.pos))return;
                if(observed(level,c.pos,c.after)&&!level.setBlock(c.pos,c.before,3))return;
                if(!observed(level,c.pos,c.before))return;
            }
        }
    }
    private static Change contents(ServerLevel level,BlockPos pos,int amount){
        return new Change(pos,level.getBlockState(pos),MunicipalWaterFixtures.contents(amount));
    }
    /** Reserve one real level for one complete service settlement. Failed
     * financial/stock preflight returns unchanged water and sewer contents. */
    static boolean use(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility source,BooleanSupplier settlement){
        return use(level,state,plan,source,()->true,settlement);
    }
    static boolean use(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility source,
                       BooleanSupplier connectionCurrent,BooleanSupplier settlement){
        if(state==null||state.municipalWaterCommit)return false;
        state.municipalWaterCommit=true;
        try{return useOnce(level,state,plan,source,connectionCurrent,settlement);}
        finally{state.municipalWaterCommit=false;}
    }
    private static boolean useOnce(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility source,
                                   BooleanSupplier connectionCurrent,BooleanSupplier settlement){
        if(!admitted(level,state,plan,source)||!connectionCurrent.getAsBoolean())return false;
        BlockPos from=null,to=null;
        for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++){
            var clean=MunicipalWaterFixtures.cistern(source,i);var waste=MunicipalWaterFixtures.wastewater(source,i);
            if(from==null&&cleanConnected(level,source,i)&&MunicipalWaterFixtures.waterLevel(level.getBlockState(clean))>0&&writable(level,clean))from=clean;
            if(to==null&&wasteConnected(level,source,i)&&MunicipalWaterFixtures.waterLevel(level.getBlockState(waste))<3&&writable(level,waste))to=waste;
        }
        if(from==null||to==null)return false;
        var transfer=new Transfer(level,List.of(contents(level,from,MunicipalWaterFixtures.waterLevel(level.getBlockState(from))-1),
                contents(level,to,MunicipalWaterFixtures.waterLevel(level.getBlockState(to))+1)));
        if(!transfer.write())return false;
        if(!admitted(level,state,plan,source)||!connectionCurrent.getAsBoolean()){
            transfer.rollback();return false;
        }
        // A throwing settlement may have committed payment. Do not turn that
        // unknown result into free water by refunding it automatically.
        boolean settled=settlement.getAsBoolean();
        if(!settled)transfer.rollback();
        MunicipalWaterService.refreshGrid(level,state,plan.waterGridAt(source.site()));return settled;
    }
    private static MunicipalRepairSupply.Input filter(ServerLevel level,InfrastructurePlan.Facility source){
        var pos=MunicipalWaterFixtures.filterStorage(source);
        if(!writable(level,pos)||!level.getBlockState(pos).is(Blocks.BARREL)
                ||!(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)
                ||!MunicipalPlantOperations.plainContainer(level,barrel))return null;
        for(int slot=0;slot<barrel.getContainerSize();slot++)if(MunicipalRepairSupply.matches(barrel.getItem(slot),Items.CHARCOAL))
            return new MunicipalRepairSupply.Input(pos,barrel,slot,new MunicipalRepairSupply.Required(Items.CHARCOAL,Blocks.AIR.defaultBlockState()));
        return null;
    }
    private static boolean filtered(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility source,Transfer transfer){
        var input=filter(level,source);if(input==null)return false;
        return MunicipalRepairSupply.exchangeForWrite(level,input,ItemStack.EMPTY,
                ()->{
                    if(!admitted(level,state,plan,source)||!transfer.write())return false;
                    if(admitted(level,state,plan,source))return true;
                    transfer.rollback();return false;
                },transfer::original,transfer::completed);
    }
    /** Called once by the existing CityLife tick owner. Each ten seconds of
     * loaded native time, at most one rain level and one sewage level per
     * admitted city can be processed, each costing one actual charcoal. */
    static void advance(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        if(!level.getServer().isSameThread()||level.getGameTime()%200!=0||!MunicipalPowerService.bound(state,plan))return;
        if(state.municipalWaterCommit||state.municipalWaterLastTick==level.getGameTime())return;
        state.municipalWaterLastTick=level.getGameTime();
        state.municipalWaterCommit=true;
        try{advanceOnce(level,state,plan);}
        finally{state.municipalWaterCommit=false;}
    }
    private static void advanceOnce(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        for(var source:plan.allWaterFacilities()){
            if(!admitted(level,state,plan,source))continue;
            boolean changed=false;
            BlockPos rain=null,clean=null;
            for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++){
                var r=MunicipalWaterFixtures.collector(source,i);var c=MunicipalWaterFixtures.cistern(source,i);
                if(rain==null&&writable(level,r)&&level.canSeeSky(r)&&MunicipalWaterFixtures.waterLevel(level.getBlockState(r))>0)rain=r;
                if(clean==null&&cleanConnected(level,source,i)&&writable(level,c)&&MunicipalWaterFixtures.waterLevel(level.getBlockState(c))<3)clean=c;
            }
            if(rain!=null&&clean!=null)changed=filtered(level,state,plan,source,new Transfer(level,List.of(
                    contents(level,rain,MunicipalWaterFixtures.waterLevel(level.getBlockState(rain))-1),
                    contents(level,clean,MunicipalWaterFixtures.waterLevel(level.getBlockState(clean))+1))));
            for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++){
                var waste=MunicipalWaterFixtures.wastewater(source,i);
                if(wasteConnected(level,source,i)&&writable(level,waste)&&MunicipalWaterFixtures.waterLevel(level.getBlockState(waste))>0){
                    var treatment=new ArrayList<Change>();
                    treatment.add(contents(level,waste,MunicipalWaterFixtures.waterLevel(level.getBlockState(waste))-1));
                    // Recover the filtered level when a connected clean tank
                    // has room; otherwise the plant disposes of treated water.
                    for(int c=0;c<MunicipalWaterFixtures.OPERATING_CISTERNS;c++){
                        var tank=MunicipalWaterFixtures.cistern(source,c);
                        if(cleanConnected(level,source,c)&&writable(level,tank)&&MunicipalWaterFixtures.waterLevel(level.getBlockState(tank))<3){
                            treatment.add(contents(level,tank,MunicipalWaterFixtures.waterLevel(level.getBlockState(tank))+1));break;
                        }
                    }
                    changed|=filtered(level,state,plan,source,new Transfer(level,treatment));break;
                }
            }
            if(changed){MunicipalWaterService.refreshGrid(level,state,plan.waterGridAt(source.site()));SocietyServices.changed(level.getServer());}
        }
    }
    public static List<String> status(ServerLevel level,InfrastructurePlan.Facility source){
        if(!source.municipalOperatingUtilities()||source.kind()!=FacilityKind.GOVERNMENT)return List.of();
        if(!loaded(level,source))return List.of("Waterworks wait for the source and tanks to be loaded.");
        int rain=0;
        for(int i=0;i<MunicipalWaterFixtures.OPERATING_CISTERNS;i++){
            var pos=MunicipalWaterFixtures.collector(source,i);
            if(level.hasChunkAt(pos))rain+=MunicipalWaterFixtures.waterLevel(level.getBlockState(pos));
        }
        var media=MunicipalWaterFixtures.filterStorage(source);
        return List.of("Sewage tank space: "+wastewaterSpace(level,source)+" / "+MunicipalWaterFixtures.OPERATING_CAPACITY+" levels. Collected rain: "+rain+" levels.",
                "Charcoal filter storage: "+media.getX()+", "+media.getY()+", "+media.getZ()+". One charcoal per treated level.",
                "Each routine service uses one clean level and retains one sewage level. Treatment recycles water when a clean tank has room.");
    }
}
