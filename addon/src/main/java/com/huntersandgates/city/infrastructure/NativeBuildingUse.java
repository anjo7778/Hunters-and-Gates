package com.huntersandgates.city.infrastructure;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Frozen physical use of an original nonretail native ground floor. This
 * receipt grants no resident, staff, account, inventory or responder itself. */
public sealed interface NativeBuildingUse permits NativeBuildingUse.Home,NativeBuildingUse.Police {
    int version();
    String interior();
    String nativeType();
    FacilityKind facilityKind();
    String policy();
    List<Fixture> fixtures();
    String canonical();

    record Fixture(BlockPos position,String block,String physicalFingerprint){
        public Fixture{
            if(position==null||Math.abs((long)position.getX())>2_000_000||Math.abs((long)position.getZ())>2_000_000
                    ||position.getY()< -63||position.getY()>313||block==null||!(bedBlock(block)||Set.of("minecraft:lectern","minecraft:bell").contains(block))
                    ||!InfrastructurePlan.digest(physicalFingerprint))throw new IllegalArgumentException("Invalid native building fixture");
            position=position.immutable();
        }
        String canonical(){return position.asLong()+"|"+block+"|"+physicalFingerprint+"\n";}
    }
    record Bed(Fixture head,Fixture foot,Direction facing){
        public Bed{
            if(head==null||foot==null||facing==null||!facing.getAxis().isHorizontal()||!bedBlock(head.block())
                    ||!head.block().equals(foot.block())||!foot.position().relative(facing).equals(head.position()))
                throw new IllegalArgumentException("A native home bed needs matching original adjacent head and foot blocks");
        }
        String canonical(){return facing+"\n"+head.canonical()+foot.canonical();}
    }
    record Home(int version,String interior,List<Bed> beds) implements NativeBuildingUse {
        public Home{
            if(version!=1||!text(interior)||beds==null||beds.size()!=2||beds.stream().anyMatch(Objects::isNull))
                throw new IllegalArgumentException("A native home needs two complete beds");
            beds=beds.stream().sorted(Comparator.comparingLong(b->b.head().position().asLong())).toList();
            var positions=new HashSet<BlockPos>();for(var bed:beds){positions.add(bed.head().position());positions.add(bed.foot().position());}
            if(positions.size()!=4)throw new IllegalArgumentException("Native home beds overlap");
        }
        @Override public String nativeType(){return "HouseLot";}
        @Override public FacilityKind facilityKind(){return FacilityKind.HOUSE;}
        @Override public String policy(){return "native_home_v1";}
        @Override public List<Fixture> fixtures(){return beds.stream().flatMap(b->java.util.stream.Stream.of(b.head(),b.foot())).toList();}
        @Override public String canonical(){var s=new StringBuilder("native_home_use_v1\n").append(interior.length()).append(':').append(interior).append('\n');beds.forEach(b->s.append(b.canonical()));return s.toString();}
    }
    /** Explicit police service in an eligible original civic building. This
     * never claims CityWorld generated a PoliceLot, and excludes its schools. */
    record Police(int version,String interior,Fixture lectern,Fixture bell) implements NativeBuildingUse {
        public Police{
            if(version!=1||interior==null||!Set.of("City hall","Courthouse").contains(interior)||lectern==null||bell==null
                    ||!lectern.block().equals("minecraft:lectern")||!bell.block().equals("minecraft:bell")
                    ||lectern.position().equals(bell.position()))throw new IllegalArgumentException("Invalid original government police-use evidence");
        }
        @Override public String nativeType(){return "GovernmentBuildingLot";}
        @Override public FacilityKind facilityKind(){return FacilityKind.POLICE;}
        @Override public String policy(){return "native_police_v1";}
        @Override public List<Fixture> fixtures(){return List.of(lectern,bell);}
        @Override public String canonical(){return "native_police_use_v1\n"+interior.length()+":"+interior+"\n"+lectern.canonical()+bell.canonical();}
    }
    static boolean bedBlock(String block){return block!=null&&block.matches("minecraft:(white|orange|magenta|light_blue|yellow|lime|pink|gray|light_gray|cyan|purple|blue|brown|green|red|black)_bed");}
    private static boolean text(String value){return value!=null&&value.length()<=256&&value.chars().noneMatch(Character::isISOControl);}
}
