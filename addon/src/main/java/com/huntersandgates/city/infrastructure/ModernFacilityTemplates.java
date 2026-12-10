package com.huntersandgates.city.infrastructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Original, deterministic modern construction assets. Every cell is a function
 * of its saved reservation, so adjacent chunks can build in either order.
 * Block entities contain no random loot. No external schematic is redistributed.
 */
public final class ModernFacilityTemplates {
    private static final BlockState AIR=Blocks.AIR.defaultBlockState();
    private ModernFacilityTemplates(){}
    /** The original regular apartment's authored five-block stair flight.
     * The two landing cells are on full floors beyond its five stair rows.
     * Special templates have their own geometry and do not use this manifest. */
    public record ApartmentStairFlight(int upperFloor,BlockPos upper,BlockPos lower,java.util.List<BlockPos> steps) {
        public ApartmentStairFlight { steps=java.util.List.copyOf(steps); }
    }
    public static java.util.Optional<ApartmentStairFlight> apartmentStairFlight(InfrastructurePlan.Facility facility,int upperFloor){
        if(facility.kind()!=FacilityKind.APARTMENT||!InfrastructurePlan.TEMPLATE_POLICY.equals(facility.templateId())
                ||upperFloor<1||upperFloor>=facility.kind().floors())return java.util.Optional.empty();
        var box=facility.footprint();int x=box.minX()+box.width()-7;
        int lowerY=facility.groundY()+1+(upperFloor-1)*5;
        var cells=new java.util.ArrayList<BlockPos>(10);
        for(int column=x;column<=x+1;column++)for(int z=4;z<=8;z++)
            cells.add(new BlockPos(column,lowerY+z-4,box.minZ()+z));
        return java.util.Optional.of(new ApartmentStairFlight(upperFloor,
                new BlockPos(x,lowerY+5,box.minZ()+9),new BlockPos(x,lowerY,box.minZ()+3),cells));
    }
    public static BlockState block(InfrastructurePlan.Facility f,int worldX,int y,int worldZ){
        var box=f.footprint();int x=worldX-box.minX(),z=worldZ-box.minZ(),w=box.width(),d=box.depth(),h=y-f.groundY();
        if(x<0||x>=w||z<0||z>=d||y<f.minimumY()||y>f.maximumY())return null;
        var power=MunicipalPowerFixtures.block(f,x,h,z);if(power!=null)return power;
        var water=MunicipalWaterFixtures.block(f,x,h,z);if(water!=null)return water;
        var reservoir=MunicipalWaterReservoir.block(f,x,h,z);if(reservoir!=null)return reservoir;
        var construction=MunicipalConstructionYard.block(f,x,h,z);if(construction!=null)return construction;
        if(f.municipalExpansionLot()&&x==4&&h==1&&z==d-4)return Blocks.BARREL.defaultBlockState();
        var timber=MunicipalTimberYard.block(f,x,h,z);if(timber!=null)return timber;
        var cane=MunicipalRegionalCaneYard.block(f,x,h,z);if(cane!=null)return cane;
        // A distinct finite regional public reserve, outside the utility cohort.
        if(f.regionalRecoveryDonor()&&x==4&&h==1&&z==d-4)return Blocks.BARREL.defaultBlockState();
        if(f.regionalManufacturing()&&x==8&&h==1&&z==d-5)return Blocks.CRAFTING_TABLE.defaultBlockState();
        if(MunicipalRegionalSmelter.cell(f,new BlockPos(worldX,y,worldZ)))
            return Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING,Direction.NORTH);
        if(MunicipalRegionalStoneYard.cell(f,new BlockPos(worldX,y,worldZ)))return Blocks.STONE.defaultBlockState();
        var regionalOre=MunicipalRegionalOreYard.resource(f,new BlockPos(worldX,y,worldZ));
        if(regionalOre!=null)return regionalOre.block.defaultBlockState();
        // A separate, explicitly authored and initially empty construction stock locker.
        if(f.municipalRepairSupplier()&&x==6&&h==1&&z==12)return Blocks.BARREL.defaultBlockState();
        if(f.municipalOreSupplier()&&h==1){
            if(x==10&&z==12)return Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING,Direction.NORTH);
            var ore=MunicipalOreYard.cell(f,new BlockPos(worldX,y,worldZ));
            if(ore!=null)return ore.resource().block.defaultBlockState();
        }
        if(f.kind()==FacilityKind.ISLAND_ESTATE)return island(f,x,h,z);
        if(f.kind().training()&&(x==5||x==6)&&z>=4&&z<=14){
            int stairH=4-z;
            if(h==stairH)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH);
            if(h>stairH&&h<=stairH+3)return AIR;
        }
        if(h<0){
            if(f.kind().training()&&x>=3&&x<w-3&&z>=3&&z<d-3&&h>=-11&&h<=-2){
                if(h==-11||h==-2||x==3||x==w-4||z==3||z==d-4)return Blocks.REINFORCED_DEEPSLATE.defaultBlockState();
                if(h==-10&&(x==4||x==w-5)&&(z%7==0))return Blocks.SEA_LANTERN.defaultBlockState();
                // A two-wide stairwell links the ordinary public entrance to the arena.
                if((x==5||x==6)&&z>=4&&z<=14){int rise=14-z;if(h==-10+rise)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH);if(h>-10+rise)return AIR;}
                return AIR;
            }
            return Blocks.SMOOTH_STONE.defaultBlockState();
        }
        if(h==0){
            if(f.kind().training()&&(x==5||x==6)&&z>=4&&z<=14)return AIR;
            return ground(f,x,z,w,d);
        }
        if(f.kind().outdoor())return outdoor(f,x,h,z,w,d);
        if(f.kind()==FacilityKind.AIRPORT)return airport(f,x,h,z,w,d);
        if(f.kind()==FacilityKind.RAIL_STATION||f.kind()==FacilityKind.RAIL_DEPOT||f.kind()==FacilityKind.METRO_STATION)return station(f,x,h,z,w,d);
        if(f.kind()==FacilityKind.PORT)return port(f,x,h,z,w,d);

        // Forecourts and the four block-wide entrance remain clear even where a building faces sideways.
        if(x<2||x>w-3||z<2||z>d-3)return forecourt(f,x,h,z,w,d);
        int floors=f.kind().floors(),height=f.kind()==FacilityKind.HANGAR?14:floors*5;
        if(h>height+1)return AIR;
        boolean wall=x==2||x==w-3||z==2||z==d-3;
        if(wall){
            boolean vehicleBay=f.kind()==FacilityKind.GARAGE||f.kind()==FacilityKind.DEALERSHIP||f.kind()==FacilityKind.FIRE_STATION||f.kind()==FacilityKind.HANGAR;
            int opening=f.kind()==FacilityKind.HANGAR?Math.min(w,d)/2-4:4;
            boolean facingWall=switch(f.facing()){case NORTH->z==2;case SOUTH->z==d-3;case WEST->x==2;case EAST->x==w-3;default->false;};
            int across=f.facing().getAxis()==Direction.Axis.Z?Math.abs(x-(w-1)/2):Math.abs(z-(d-1)/2);
            if(vehicleBay&&facingWall&&across<=opening&&h<=(f.kind()==FacilityKind.HANGAR?12:4))return AIR;
            if(isDoor(f,x,z,w,d)&&h<=3){
                if(h==1||h==2)return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING,f.facing())
                        .setValue(DoorBlock.HALF,h==1?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER).setValue(DoorBlock.OPEN,true);
                return AIR;
            }
            if(h==height+1)return Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.BOTTOM);
            if(h%5==0)return Blocks.GRAY_CONCRETE.defaultBlockState();
            if(h%5>=2&&h%5<=3&&(x+z)%7!=0)return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
            return Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        if(f.kind()==FacilityKind.HANGAR){
            if(h==height)return Blocks.GRAY_CONCRETE.defaultBlockState();
            if(h==height-1&&x%8==4&&z%8==4)return Blocks.SEA_LANTERN.defaultBlockState();
            return AIR;
        }
        // A compact five-step staircase between each pair of floors. Both ends have landings.
        boolean stair=(x==w-6||x==w-7)&&z>=4&&z<=8;
        int level=(h-1)/5,local=(h-1)%5;
        if(stair&&level<floors-1){int stairH=level*5+(z-4)+1;if(h==stairH)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH);if(h>stairH&&h<=stairH+3)return AIR;}
        if(h%5==0){if(f.kind()==FacilityKind.HANGAR&&h<height)return AIR;if(stair&&h<height)return AIR;return Blocks.SMOOTH_QUARTZ.defaultBlockState();}
        if(h==height+1)return AIR;
        if(h%5==4&&x%8==4&&z%8==4)return Blocks.SEA_LANTERN.defaultBlockState();
        if(f.kind().training())return training(f,worldX,y,worldZ,x,h,z,w,d);
        if(f.kind().residential())return residence(f,x,h,z,w,d);
        return institution(f,x,h,z,w,d);
    }
    private static BlockState ground(InfrastructurePlan.Facility f,int x,int z,int w,int d){
        if(f.kind()==FacilityKind.PARK){if(x>2&&x<w-3&&z>2&&z<d-3&&Math.abs(x-w/2)>1&&Math.abs(z-d/2)>1)return Blocks.GRASS_BLOCK.defaultBlockState();return Blocks.SMOOTH_STONE.defaultBlockState();}
        if(f.kind()==FacilityKind.PARKING||f.kind()==FacilityKind.DEALERSHIP||f.kind()==FacilityKind.GARAGE||f.kind()==FacilityKind.SERVICE_AREA||f.kind()==FacilityKind.AIRPORT||f.kind()==FacilityKind.HELIPAD){
            if(f.kind()==FacilityKind.HELIPAD&&(Math.abs(x-w/2)==5&&Math.abs(z-d/2)<7||Math.abs(z-d/2)<=1&&Math.abs(x-w/2)<6))return Blocks.WHITE_CONCRETE.defaultBlockState();
            if(f.kind()==FacilityKind.AIRPORT&&z>=48&&z<=d-16&&(z==48||z==d-16||x%16<7&&Math.abs(z-(48+d-16)/2)<1))return Blocks.WHITE_CONCRETE.defaultBlockState();
            return x%8==0&&z>3&&z<d-4?Blocks.WHITE_CONCRETE.defaultBlockState():Blocks.GRAY_CONCRETE.defaultBlockState();
        }
        return x<2||x>w-3||z<2||z>d-3?Blocks.SMOOTH_STONE.defaultBlockState():Blocks.SMOOTH_QUARTZ.defaultBlockState();
    }
    private static boolean isDoor(InfrastructurePlan.Facility f,int x,int z,int w,int d){
        return switch(f.facing()){
            case NORTH -> z==2&&Math.abs(x-(w-1)/2)<=1;
            case SOUTH -> z==d-3&&Math.abs(x-(w-1)/2)<=1;
            case WEST -> x==2&&Math.abs(z-(d-1)/2)<=1;
            case EAST -> x==w-3&&Math.abs(z-(d-1)/2)<=1;
            default -> false;
        };
    }
    private static BlockState forecourt(InfrastructurePlan.Facility f,int x,int h,int z,int w,int d){
        // Visible information kiosk one block to the right of the unblocked public entrance.
        BlockPos e=f.entrance();int ex=e.getX()-f.footprint().minX(),ez=e.getZ()-f.footprint().minZ();
        int kx=ex+(f.facing().getAxis()==Direction.Axis.Z?3:0),kz=ez+(f.facing().getAxis()==Direction.Axis.X?3:0);
        if(x==kx&&z==kz){if(h==1)return Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING,f.facing());if(h==3)return Blocks.SEA_LANTERN.defaultBlockState();}
        if((x==1||x==w-2)&&(z==1||z==d-2)){if(h<=3)return Blocks.IRON_BARS.defaultBlockState();if(h==4)return Blocks.SEA_LANTERN.defaultBlockState();}
        return AIR;
    }
    private static BlockState outdoor(InfrastructurePlan.Facility f,int x,int h,int z,int w,int d){
        if(f.kind()==FacilityKind.BUS_STOP){
            if(z>=d-7&&z<=d-3&&x>=3&&x<=w-4){if(h==4)return Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();if(h<4&&(x==3||x==w-4)&&z==d-3)return Blocks.IRON_BARS.defaultBlockState();if(h==1&&z==d-4&&x>=5&&x<=w-6)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH);}
        }
        if(f.kind()==FacilityKind.PARK){
            if(h==1&&((z==5||z==d-6)&&x>=5&&x<=10))return Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,z==5?Direction.SOUTH:Direction.NORTH);
            if((x==5||x==w-6)&&(z==d/2-5||z==d/2+5)){if(h<=3)return Blocks.OAK_LOG.defaultBlockState();if(h<=5)return Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);}
            if(h==1&&x>8&&x<w-9&&z>8&&z<d-9&&Math.abs(x-w/2)>2&&Math.abs(z-d/2)>2)return Blocks.DANDELION.defaultBlockState();
        }
        return forecourt(f,x,h,z,w,d);
    }
    private static BlockState residence(InfrastructurePlan.Facility f,int x,int h,int z,int w,int d){
        int ly=(h-1)%5;
        if(ly!=0&&ly!=1)return AIR;
        if(f.kind()==FacilityKind.PENTHOUSE&&h<(f.kind().floors()-2)*5+1){
            if(ly==0&&x>=5&&x<=8&&z==d-6)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH);
            if(ly==0&&x==6&&z==7)return Blocks.FLOWER_POT.defaultBlockState();
            return AIR;
        }
        // Beds, personal storage, kitchen, sitting room and dining table on every inhabited floor.
        if(ly==0&&x==5&&(z==6||z==7))return Blocks.LIGHT_BLUE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.SOUTH).setValue(BedBlock.PART,z==6?BedPart.FOOT:BedPart.HEAD);
        if(ly==0&&x==5&&z==10)return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING,Direction.UP);
        if(x==w-5&&z==d-5&&ly==0)return Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING,Direction.NORTH);
        if(x==w-6&&z==d-5&&ly==0)return Blocks.CRAFTING_TABLE.defaultBlockState();
        if(x==w-7&&z==d-5&&ly==0)return (f.municipalHousingLot()?Blocks.CAULDRON:Blocks.WATER_CAULDRON).defaultBlockState();
        if(ly==0&&z==d-6&&x>=5&&x<=8)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH);
        if(ly==0&&x==w/2+2&&z==d/2+3)return Blocks.OAK_FENCE.defaultBlockState();
        if(ly==1&&x==w/2+2&&z==d/2+3)return Blocks.OAK_PRESSURE_PLATE.defaultBlockState();
        return AIR;
    }
    private static BlockState island(InfrastructurePlan.Facility f,int x,int h,int z){
        // The estate's water ring is actual terrain, not a label on a mainland
        // mansion. The complete reservation keeps clear air for approach.
        boolean water=x<6||x>57||z<6||z>57;
        if(water){
            if(x>=29&&x<=33&&z>=58){
                if(h==-1)return z==58?Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH):Blocks.SMOOTH_STONE.defaultBlockState();
                if(h==0&&(x==29||x==33)&&z<63)return Blocks.IRON_BARS.defaultBlockState();
            }
            return h<=-2?Blocks.WATER.defaultBlockState():AIR;
        }
        boolean house=x>=16&&x<=47&&z>=8&&z<=39;
        boolean pad=x>=20&&x<=43&&z>=43&&z<=57;
        if(h<0)return h==-1?Blocks.DIRT.defaultBlockState():Blocks.STONE.defaultBlockState();
        if(h==0){
            if(pad)return Math.abs(x-32)==4&&Math.abs(z-50)<=4||Math.abs(z-50)<=1&&Math.abs(x-32)<=4?Blocks.WHITE_CONCRETE.defaultBlockState():Blocks.GRAY_CONCRETE.defaultBlockState();
            if(house)return Blocks.SMOOTH_QUARTZ.defaultBlockState();
            if(x>=30&&x<=33||x>=48&&x<=50)return Blocks.SMOOTH_STONE.defaultBlockState();
            return Blocks.GRASS_BLOCK.defaultBlockState();
        }
        if(x==34&&z==6){if(h==1)return Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING,Direction.NORTH);if(h==3)return Blocks.SEA_LANTERN.defaultBlockState();}
        if(!house||h>10)return AIR;
        boolean wall=x==16||x==47||z==8||z==39;
        if(wall){
            if(z==8&&(x==31||x==32)&&h<=3){
                if(h<=2)return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,h==1?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER).setValue(DoorBlock.OPEN,true);
                return AIR;
            }
            if(h%5==0)return Blocks.GRAY_CONCRETE.defaultBlockState();
            return h%5==2||h%5==3?Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState():Blocks.WHITE_CONCRETE.defaultBlockState();
        }
        if((x==42||x==43)&&z>=12&&z<=16){int step=z-11;
            if(h==step)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH);
            if(h>step&&h<=step+3)return AIR;
        }
        if(h%5==0)return Blocks.SMOOTH_QUARTZ.defaultBlockState();
        if(h%5==4&&x%8==4&&z%8==4)return Blocks.SEA_LANTERN.defaultBlockState();
        return residence(f,x-16,h,z-8,32,32);
    }
    private static BlockState institution(InfrastructurePlan.Facility f,int x,int h,int z,int w,int d){
        int ly=(h-1)%5;if(ly>1)return AIR;
        if(f.kind()==FacilityKind.MILITARY_BASE){
            // Furnished rooms only. Native storage is empty at generation;
            // an armament runtime must provide real owned equipment separately.
            if(h==1&&z==16&&x>=6&&x<=16&&x%2==0)return Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP);
            if(h==1&&z==19&&x>=6&&x<=16&&x%2==0)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH);
            if(h==1&&x==11&&z==14)return Blocks.LECTERN.defaultBlockState();
            if(h<=2&&x==w-4&&z>=14&&z<=d-5&&z%3==0)return Blocks.BARREL.defaultBlockState();
            if(h==6&&x>=5&&x<=w-8&&x%4==1&&(z==d-7||z==d-6))
                return Blocks.GREEN_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.SOUTH)
                        .setValue(BedBlock.PART,z==d-7?BedPart.FOOT:BedPart.HEAD);
            if(h==6&&x>=5&&x<=w-8&&x%4==1&&z==d-9)return Blocks.BARREL.defaultBlockState();
            if(h==6&&x==4&&z==12)return Blocks.BREWING_STAND.defaultBlockState();
        }
        if(f.kind()==FacilityKind.RESOURCE_DEPOT){
            if(h<=2&&x==4&&z>=12&&z<=d-5&&z%3==0)return Blocks.BARREL.defaultBlockState();
            if(h==1&&x>=8&&x<=16&&z==15&&x%4==0)return Blocks.CRAFTING_TABLE.defaultBlockState();
            if(h==1&&x>=8&&x<=16&&z==20&&x%4==0)return Blocks.SMITHING_TABLE.defaultBlockState();
            if(h<=2&&x==w-4&&z>=12&&z<=d-5&&z%3==0)return Blocks.BARREL.defaultBlockState();
            if(h==1&&x==23&&z==16)return Blocks.LECTERN.defaultBlockState();
        }
        if(f.kind()==FacilityKind.HOSPITAL||f.kind()==FacilityKind.CLINIC){
            if(ly==0&&x>=5&&x<w-8&&x%5==0&&(z==d-7||z==d-6))return Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.SOUTH).setValue(BedBlock.PART,z==d-7?BedPart.FOOT:BedPart.HEAD);
            if(ly==0&&x==4&&z==d-4)return Blocks.BREWING_STAND.defaultBlockState();
        }
        if(f.kind()==FacilityKind.WORKSHOP||f.kind()==FacilityKind.GARAGE||f.kind()==FacilityKind.FIRE_STATION){
            if(ly==0&&z==d-5)return switch(x){case 5->Blocks.SMITHING_TABLE.defaultBlockState();case 7->Blocks.ANVIL.defaultBlockState();case 9->Blocks.CRAFTING_TABLE.defaultBlockState();case 11->Blocks.BLAST_FURNACE.defaultBlockState();default->AIR;};
        }
        if(f.kind()==FacilityKind.RESTAURANT||f.kind()==FacilityKind.SUPERMARKET||f.kind()==FacilityKind.SHOP){
            if(ly==0&&x==4&&z%4==0&&z>=8&&z<d-5)return Blocks.BARREL.defaultBlockState();
            if(ly==0&&z==d-5&&x==6)return Blocks.SMOKER.defaultBlockState();
            if(ly==0&&z==d-5&&x==8)return Blocks.CRAFTING_TABLE.defaultBlockState();
            if(ly==0&&x%6==3&&z%6==3&&x>7&&z>7)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH);
        }
        if(f.kind()==FacilityKind.SCHOOL||f.kind()==FacilityKind.UNIVERSITY||f.kind()==FacilityKind.LABORATORY){
            if(x==4&&z>=7&&z<d-5)return Blocks.BOOKSHELF.defaultBlockState();
            if(ly==0&&x%6==4&&z%6==4&&x>7&&z>7)return Blocks.LECTERN.defaultBlockState();
            if(ly==0&&x==w-5&&z==d-5)return Blocks.BREWING_STAND.defaultBlockState();
        }
        if(ly==0&&z==5&&x>=5&&x<=9)return Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP);
        if(ly==0&&x==5&&z==9)return Blocks.LECTERN.defaultBlockState();
        if(ly==0&&x==4&&z==d-4)return Blocks.BARREL.defaultBlockState();
        return AIR;
    }
    private static BlockState training(InfrastructurePlan.Facility f,int wx,int y,int wz,int x,int h,int z,int w,int d){
        if(h==1){
            for(var room:f.rooms())if(!room.kind().equals("combat_arena")&&!room.kind().equals("reception")&&wx==room.minX()&&wz==room.minZ())return switch(room.kind()){
                case "gravity" -> Blocks.LODESTONE.defaultBlockState();case "reflex" -> Blocks.TARGET.defaultBlockState();
                case "endurance" -> Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT,true);
                case "precision" -> Blocks.TARGET.defaultBlockState();case "recovery" -> Blocks.BREWING_STAND.defaultBlockState();
                case "observation" -> Blocks.LECTERN.defaultBlockState();case "simulation" -> Blocks.BEACON.defaultBlockState();
                case "research" -> Blocks.ENCHANTING_TABLE.defaultBlockState();default->Blocks.SMOOTH_STONE.defaultBlockState();};
        }
        return AIR;
    }
    private static BlockState station(InfrastructurePlan.Facility f,int x,int h,int z,int w,int d){
        // Exterior kiosks follow the public entrance for every facing. The
        // interior track clearance must not suppress a sideways-facing kiosk.
        if(x<2||x>w-3||z<2||z>d-3)return forecourt(f,x,h,z,w,d);
        int track=d/2+3;
        if(z>=track-2&&z<=track+2){if(h>=1&&h<=6)return AIR;}
        if(h==1&&z>=d/2-3&&z<=d/2&&x>=2&&x<w-2)return (z==d/2?Blocks.YELLOW_CONCRETE:Blocks.SMOOTH_QUARTZ).defaultBlockState();
        if(h==6&&x>=2&&x<w-2&&z>=2&&z<d/2+1)return Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
        if(h<6&&(x==3||x==w-4)&&(z==3||z==d/2-2))return Blocks.POLISHED_ANDESITE.defaultBlockState();
        if(h==2&&z==4&&x>=8&&x<=12)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH);
        if(h==1&&x==6&&z==6)return Blocks.LECTERN.defaultBlockState();
        return forecourt(f,x,h,z,w,d);
    }
    private static BlockState airport(InfrastructurePlan.Facility f,int x,int h,int z,int w,int d){
        // Unobstructed 160-block runway and a separate two-floor passenger terminal.
        if(x<2||x>w-3||z<2||z>d-3)return forecourt(f,x,h,z,w,d);
        if(z>=40)return AIR;
        if(x>=8&&x<=72&&z>=5&&z<=32){
            if((x==12||x==13)&&z>=12&&z<=16){int stairHeight=z-11;if(h==stairHeight)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH);if(h>stairHeight&&h<=stairHeight+3)return AIR;}
            if(h==10)return Blocks.SMOOTH_QUARTZ.defaultBlockState();
            if(h==5)return Blocks.SMOOTH_QUARTZ.defaultBlockState();
            if(h>10)return AIR;
            if(x==8||x==72||z==5||z==32){if(z==32&&x>=36&&x<=43&&h<=3)return AIR;return h%5>=2?Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState():Blocks.WHITE_CONCRETE.defaultBlockState();}
            if(h==1&&z==10&&x%8==0)return Blocks.LECTERN.defaultBlockState();
            if(h==1&&z==22&&x>=20&&x<=50)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.SOUTH);
            if(h%5==4&&x%12==0&&z%8==0)return Blocks.SEA_LANTERN.defaultBlockState();
        }
        if(x>=w-24&&x<=w-16&&z>=8&&z<=16){
            if(h>17)return AIR;
            boolean wall=x==w-24||x==w-16||z==8||z==16;
            if(wall){if(z==8&&x>=w-21&&x<=w-19&&h<=3)return AIR;return h>=9?Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState():Blocks.WHITE_CONCRETE.defaultBlockState();}
            int stairHeight=-1;Direction up=Direction.SOUTH;
            if(x==w-23&&z>=10&&z<=13)stairHeight=z-9;
            else if(z==14&&x>=w-22&&x<=w-19){stairHeight=x-(w-22)+5;up=Direction.EAST;}
            else if(x==w-18&&z>=10&&z<=13){stairHeight=22-z;up=Direction.NORTH;}
            if(stairHeight>0){if(h==stairHeight)return Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,up);if(h>stairHeight&&h<=stairHeight+3)return AIR;if(h<stairHeight)return Blocks.SMOOTH_STONE.defaultBlockState();}
            if(z==14&&(x==w-23&&h==4||x==w-18&&h==8))return Blocks.SMOOTH_STONE.defaultBlockState();
            if(h==12||h==17)return Blocks.SMOOTH_QUARTZ.defaultBlockState();
            if(h==13&&x==w-20&&z==10)return Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING,Direction.SOUTH);
            if(h==16&&x==w-20&&z==12)return Blocks.SEA_LANTERN.defaultBlockState();
            return AIR;
        }
        return forecourt(f,x,h,z,w,d);
    }
    private static BlockState port(InfrastructurePlan.Facility f,int x,int h,int z,int w,int d){
        if(z<10&&x>=3&&x<w-3){if(h==5)return Blocks.SMOOTH_QUARTZ.defaultBlockState();if(h<5&&(x==3||x==w-4))return Blocks.POLISHED_ANDESITE.defaultBlockState();}
        if(h==1&&x==5&&z==5)return Blocks.LECTERN.defaultBlockState();
        return forecourt(f,x,h,z,w,d);
    }
}
