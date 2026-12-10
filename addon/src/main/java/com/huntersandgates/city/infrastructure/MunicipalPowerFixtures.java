package com.huntersandgates.city.infrastructure;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Original native feeder and meter cells, inside their own saved footprints.
 * The inter-facility connection is an abstract grid link, not a claimed cable. */
public final class MunicipalPowerFixtures {
    public static final int FEEDS=3, UNITS_PER_FEED=2;
    public static final int SERVICE_FEEDS=31;
    public static int feeds(InfrastructurePlan.Facility f){return f.municipalServices()?SERVICE_FEEDS:FEEDS;}
    public static int sourceMask(InfrastructurePlan.Facility f){return f.municipalServices()?Integer.MAX_VALUE:(1<<FEEDS)-1;}
    public static int demand(InfrastructurePlan.Facility f){
        if(!f.municipalServices())return demand(f.kind());
        return switch(f.kind()){
            case GOVERNMENT,FOOD_DISTRICT->0;
            case HOSPITAL,AIRPORT->4;
            case WORKSHOP,PORT,FREIGHT_TERMINAL->3;
            case SUPERMARKET,RESTAURANT,RAIL_STATION,RAIL_DEPOT,METRO_STATION,TRAINING_CENTER,ACADEMY,LABORATORY->2;
            default->1;
        };
    }
    public static int priority(InfrastructurePlan.Facility f){
        if(!f.municipalServices())return priority(f.kind());
        return switch(f.kind()){
            case HOSPITAL,CLINIC,FIRE_STATION,POLICE,CONTAINMENT->0;
            case WORKSHOP,SUPERMARKET,RESTAURANT,RESOURCE_DEPOT->1;
            case APARTMENT,HOUSE,HOTEL,PENTHOUSE,MANSION,ISLAND_ESTATE->2;
            default->3;
        };
    }
    private MunicipalPowerFixtures(){}

    /** Pure coordinates of the original copper handoff blocks; no registry initialization. */
    public static List<BlockPos> connectionPorts(InfrastructurePlan.Facility f){
        if(!f.municipalPowerPilot())return List.of();
        var result=new ArrayList<BlockPos>();var box=f.footprint();
        if(f.kind()==FacilityKind.GOVERNMENT){
            for(int i=0;i<feeds(f);i++)result.add(new BlockPos(box.minX()+8+2*(f.municipalServices()?i%8:i),f.groundY()+1,
                    box.minZ()+(f.municipalServices()?12+2*(i/8):12)+1));
        }else if(consumer(f))result.add(new BlockPos(box.maxX()-4,f.groundY()+1,box.maxZ()-4));
        return List.copyOf(result);
    }

    public static boolean consumer(FacilityKind kind){
        return kind==FacilityKind.SUPERMARKET||kind==FacilityKind.RESTAURANT||kind==FacilityKind.SHOP;
    }
    public static boolean consumer(InfrastructurePlan.Facility facility){return facility.municipalServices()?facility.kind()!=FacilityKind.GOVERNMENT&&facility.kind()!=FacilityKind.FOOD_DISTRICT:consumer(facility.kind())||facility.municipalHousingLot();}
    public static boolean supported(FacilityKind kind){return kind==FacilityKind.GOVERNMENT||consumer(kind);}
    public static int demand(FacilityKind kind){return switch(kind){
        case SUPERMARKET,RESTAURANT->2;
        case SHOP,HOUSE->1;
        default->0;
    };}
    public static int priority(FacilityKind kind){return switch(kind){
        case SUPERMARKET->0;case RESTAURANT->1;case SHOP->2;default->3;
    };}
    public record Cell(BlockPos position,Block block,int bit){}
    /** Only the eight ordinary full copper blocks represent the original
     * conductor. Natural oxidation and waxing change its surface, not its
     * electrical connection. Cut copper, grates and other shapes do not. */
    public static boolean fullCopper(Block block){
        return block==Blocks.COPPER_BLOCK||block==Blocks.EXPOSED_COPPER
                ||block==Blocks.WEATHERED_COPPER||block==Blocks.OXIDIZED_COPPER
                ||block==Blocks.WAXED_COPPER_BLOCK||block==Blocks.WAXED_EXPOSED_COPPER
                ||block==Blocks.WAXED_WEATHERED_COPPER||block==Blocks.WAXED_OXIDIZED_COPPER;
    }
    public static boolean intact(BlockState actual,Block original){
        return actual.is(original)||original==Blocks.COPPER_BLOCK&&fullCopper(actual.getBlock());
    }
    static BlockState block(InfrastructurePlan.Facility f,int x,int h,int z){
        if(!f.municipalPowerPilot()||h!=1)return null;
        if(f.kind()==FacilityKind.GOVERNMENT){
            if(f.municipalServices()){
                for(int i=0;i<SERVICE_FEEDS;i++)if(x==8+2*(i%8)){
                    int row=12+2*(i/8);
                    if(z==row)return Blocks.REDSTONE_BLOCK.defaultBlockState();
                    if(z==row+1)return Blocks.COPPER_BLOCK.defaultBlockState();
                }
                return null;
            }
            if(x>=8&&x<=12&&(x-8)%2==0){
                if(z==12)return Blocks.REDSTONE_BLOCK.defaultBlockState();
                if(z==13)return Blocks.COPPER_BLOCK.defaultBlockState();
            }
        }else if(consumer(f)&&x==f.footprint().width()-5){
            if(z==f.footprint().depth()-5)return Blocks.COPPER_BLOCK.defaultBlockState();
            if(z==f.footprint().depth()-4)return Blocks.IRON_BLOCK.defaultBlockState();
        }
        return null;
    }
    public static List<Cell> cells(InfrastructurePlan.Facility f){
        if(!f.municipalPowerPilot())return List.of();
        var box=f.footprint();var result=new ArrayList<Cell>();
        if(f.kind()==FacilityKind.GOVERNMENT){
            for(int i=0;i<feeds(f);i++){
                int x=8+2*(f.municipalServices()?i%8:i),z=f.municipalServices()?12+2*(i/8):12;
                result.add(new Cell(new BlockPos(box.minX()+x,f.groundY()+1,box.minZ()+z),Blocks.REDSTONE_BLOCK,i));
                result.add(new Cell(new BlockPos(box.minX()+x,f.groundY()+1,box.minZ()+z+1),Blocks.COPPER_BLOCK,i));
            }
        }else if(consumer(f)){
            result.add(new Cell(new BlockPos(box.maxX()-4,f.groundY()+1,box.maxZ()-4),Blocks.COPPER_BLOCK,0));
            result.add(new Cell(new BlockPos(box.maxX()-4,f.groundY()+1,box.maxZ()-3),Blocks.IRON_BLOCK,0));
        }
        return List.copyOf(result);
    }
}
