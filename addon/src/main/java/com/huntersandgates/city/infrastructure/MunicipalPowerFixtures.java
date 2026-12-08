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
    // Expanded sources contain two native modules per bank. Both modules must
    // remain intact; the original three-bit save mask is not reinterpreted for legacy templates.
    public static final int EXPANDED_UNITS_PER_FEED=4, EXPANDED_ENDPOINTS=9;
    public static final int OPERATING_UNITS_PER_FEED=8, OPERATING_ENDPOINTS=14;
    private MunicipalPowerFixtures(){}
    public static boolean consumer(FacilityKind kind){
        return kind==FacilityKind.SUPERMARKET||kind==FacilityKind.RESTAURANT||kind==FacilityKind.SHOP;
    }
    public static boolean supported(FacilityKind kind){return kind==FacilityKind.GOVERNMENT||consumer(kind);}
    public static boolean essentialConsumer(FacilityKind kind){return switch(kind){
        case HOSPITAL,CLINIC,POLICE,FIRE_STATION,APARTMENT->true;
        default->false;
    };}
    public static boolean expandedSupported(FacilityKind kind){return supported(kind)||essentialConsumer(kind);}
    public static boolean operatingSupported(FacilityKind kind){return expandedSupported(kind)||switch(kind){
        case HOUSE,HOTEL,PENTHOUSE,MANSION->true;default->false;
    };}
    public static boolean powerConsumer(InfrastructurePlan.Facility f){
        return consumer(f.kind())||f.municipalEssentialPower()&&essentialConsumer(f.kind())
                ||f.municipalOperatingUtilities()&&f.kind()!=FacilityKind.GOVERNMENT&&operatingSupported(f.kind());
    }
    public static int unitsPerFeed(InfrastructurePlan.Facility f){
        return f.municipalOperatingUtilities()?OPERATING_UNITS_PER_FEED
                :f.municipalEssentialPower()?EXPANDED_UNITS_PER_FEED:UNITS_PER_FEED;
    }
    public static int powerDemand(InfrastructurePlan.Facility f){
        if(!f.municipalEssentialPower())return demand(f.kind());
        return switch(f.kind()){
            case HOSPITAL,APARTMENT,HOTEL,PENTHOUSE,MANSION->2;
            case CLINIC,POLICE,FIRE_STATION,HOUSE->1;
            default->demand(f.kind());
        };
    }
    public static int powerPriority(InfrastructurePlan.Facility f){
        if(!f.municipalEssentialPower())return priority(f.kind());
        if(!f.municipalOperatingUtilities())return switch(f.kind()){
            case HOSPITAL->0;case CLINIC->1;case FIRE_STATION->2;case POLICE->3;
            case SUPERMARKET->4;case APARTMENT->5;case RESTAURANT->6;case SHOP->7;default->8;
        };
        return switch(f.kind()){
            case HOSPITAL->0;case CLINIC->1;case FIRE_STATION->2;case POLICE->3;
            case SUPERMARKET->4;case APARTMENT->5;case HOUSE->6;case HOTEL->7;
            case RESTAURANT->8;case SHOP->9;case PENTHOUSE->10;case MANSION->11;default->12;
        };
    }
    public static int demand(FacilityKind kind){return switch(kind){
        case SUPERMARKET,RESTAURANT->2;
        case SHOP->1;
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
        var plant=MunicipalPlantFixtures.block(f,x,h,z);if(plant!=null)return plant;
        if(!f.municipalPowerPilot()||h!=1)return null;
        if(f.kind()==FacilityKind.GOVERNMENT){
            if(x>=8&&x<=12&&(x-8)%2==0||f.municipalEssentialPower()&&x>=16&&x<=20&&(x-16)%2==0){
                if(z==12)return Blocks.REDSTONE_BLOCK.defaultBlockState();
                if(z==13)return Blocks.COPPER_BLOCK.defaultBlockState();
            }
        }else if(powerConsumer(f)&&x==f.footprint().width()-5){
            // Essential-service meters must not replace the apartment kitchen,
            // hospital beds or existing retail furniture.
            int meter=meterZ(f);
            if(z==meter)return Blocks.COPPER_BLOCK.defaultBlockState();
            if(z==meter+1)return Blocks.IRON_BLOCK.defaultBlockState();
        }
        return null;
    }
    public static List<Cell> cells(InfrastructurePlan.Facility f){
        if(!f.municipalPowerPilot())return List.of();
        var box=f.footprint();var result=new ArrayList<Cell>();
        if(f.kind()==FacilityKind.GOVERNMENT){
            for(int i=0;i<FEEDS;i++){
                result.add(new Cell(new BlockPos(box.minX()+8+2*i,f.groundY()+1,box.minZ()+12),Blocks.REDSTONE_BLOCK,i));
                result.add(new Cell(new BlockPos(box.minX()+8+2*i,f.groundY()+1,box.minZ()+13),Blocks.COPPER_BLOCK,i));
                if(f.municipalEssentialPower()){
                    result.add(new Cell(new BlockPos(box.minX()+16+2*i,f.groundY()+1,box.minZ()+12),Blocks.REDSTONE_BLOCK,i));
                    result.add(new Cell(new BlockPos(box.minX()+16+2*i,f.groundY()+1,box.minZ()+13),Blocks.COPPER_BLOCK,i));
                }
            }
        }else if(powerConsumer(f)){
            int meter=box.minZ()+meterZ(f);
            result.add(new Cell(new BlockPos(box.maxX()-4,f.groundY()+1,meter),Blocks.COPPER_BLOCK,0));
            result.add(new Cell(new BlockPos(box.maxX()-4,f.groundY()+1,meter+1),Blocks.IRON_BLOCK,0));
        }
        result.addAll(MunicipalPlantFixtures.cells(f));
        return List.copyOf(result);
    }
    static int meterZ(InfrastructurePlan.Facility f){
        return f.footprint().depth()-(!consumer(f.kind())?8:5);
    }
}
