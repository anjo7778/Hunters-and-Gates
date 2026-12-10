package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import java.util.*;

/** Bounded progress and native-custody receipts inside an original repair
 * job. This is not stock: recovered material lives in native inventory or
 * one explicit pending output reserved after a confirmed native harvest. */
final class MunicipalRoadAccessState {
    static final int MAX_PARTS=32;
    record Part(RepairBlock before,RepairBlock after,String item,int count){
        Part{
            Objects.requireNonNull(before);Objects.requireNonNull(after);Objects.requireNonNull(item);
            if(!before.position().equals(after.position()))throw invalid();
            if(before.block().equals("minecraft:air")){
                if(!after.block().equals("minecraft:air")||!before.properties().isEmpty()||!after.properties().isEmpty()||!item.isEmpty()||count!=0)throw invalid();
            }else{
                if(!MunicipalRoadCoverPolicy.admitted(before.block())||!after.block().equals(MunicipalRoadCoverPolicy.replacement(before.block()))
                        ||!item.equals(after.block())||!after.properties().equals(after.block().equals(before.block())?before.properties():Map.of()))throw invalid();
                int expected=before.block().equals("minecraft:polished_blackstone_slab")&&before.properties().getOrDefault("type","").equals("double")?2:1;
                if(before.block().startsWith("roads:asphalt")&&!"16".equals(before.properties().get("layers")))throw invalid();
                if(count!=expected)throw invalid();
            }
        }
        boolean material(){return count>0;}
    }
    final String plan,direction;final List<Part> parts;
    int excavation,backfill,supplyIndex=-1,pendingPart=-1,pendingCount;
    long harvested;
    boolean placed,uncertain,pendingBackfill;
    UUID carrier;
    MunicipalRoadTool.Lease tool;
    RepairCargo settledMaterial,coverCargo,coverUnsettled;
    MunicipalRoadRecoveryState recovery;
    MunicipalRoadAccessState(String plan,String direction,List<Part> parts){
        if(plan==null||!plan.matches("[a-f0-9]{64}")||direction==null||!Set.of("NORTH","SOUTH","EAST","WEST").contains(direction)
                ||parts==null||parts.isEmpty()||parts.size()>MAX_PARTS
                ||parts.stream().map(p->p.before().position()).distinct().count()!=parts.size())throw invalid();
        this.plan=plan;this.direction=direction;this.parts=List.copyOf(parts);
    }
    void validate(){
        int size=parts.size();long prefix=(1L<<excavation)-1;
        if(excavation<0||excavation>size||backfill<0||backfill>size||harvested<0||(harvested&~prefix)!=0
                ||backfill>0&&!placed||placed&&excavation!=size||pendingBackfill!=(placed&&pendingCount>0)||placed&&pendingCount>0&&(backfill==size||pendingPart!=size-1-backfill)
                ||settledMaterial!=null&&!placed||tool!=null&&carrier==null
                ||pendingPart< -1||pendingPart>=excavation||pendingCount<0
                ||(pendingPart==-1)!=(pendingCount==0)
                ||pendingPart>=0&&(carrier==null||!pendingBackfill&&(harvested&(1L<<pendingPart))==0||pendingCount>parts.get(pendingPart).count())
                ||supplyIndex< -1||supplyIndex>=size||supplyIndex>=0&&(!placed||backfill==size||supplyIndex!=size-1-backfill))throw invalid();
        if(coverCargo!=null&&coverUnsettled!=null||coverUnsettled!=null&&!uncertain)throw invalid();
        for(var cargo:Arrays.asList(coverCargo,coverUnsettled))if(cargo!=null&&(!placed||supplyIndex<0||carrier==null
                ||!carrier.equals(cargo.carrier())||cargo.cursor()!=supplyIndex||!cargo.item().equals(parts.get(supplyIndex).item())))throw invalid();
        for(int index=0;index<size;index++)if((harvested&(1L<<index))!=0&&!parts.get(index).material())throw invalid();
    }
    boolean backfilled(){return placed&&backfill==parts.size();}
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid bounded original road access receipt");}
}
