package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import java.util.*;

/** bounded observations of one real native tree in an explicitly
 * reserved fresh public yard. This record is never an inventory, a growth
 * timer, a native feature replacement or permission to harvest a cold tree.
 * Native growth/harvest/publication gateways must verify their real owner
 * and native transaction before calling these transitions. */
final class MunicipalForestryState {
    static final int MAX_CELLS=512,MAX_RADIUS=6,MAX_HEIGHT=20;
    static final long MAX_GENERATIONS=1_000_000;
    enum Phase { UNSEEDED,GROWING,STANDING,CLEARING,UNCERTAIN }
    record Output(Position position,String item,int count) {
        Output {
            if(position==null||!Set.of("minecraft:oak_log","minecraft:oak_sapling","minecraft:stick","minecraft:apple").contains(item)
                    ||count<1||count>64)throw invalid();
            bounds(position);
        }
    }
    final String infrastructure,supplier;
    final Position bed;
    Phase phase;
    long generation;
    // Only the actual differences from one observed successful native grow
    // belong here. A matching cold block cannot join a saved generation.
    final LinkedHashMap<Position,RepairBlock> standing=new LinkedHashMap<>();
    final LinkedHashMap<UUID,Output> published=new LinkedHashMap<>();
    final List<Output> pending=new ArrayList<>();
    UUID worker;

    MunicipalForestryState(String infrastructure,String supplier,Position bed){
        if(infrastructure==null||!infrastructure.matches("[a-f0-9]{64}")||supplier==null
                ||!supplier.matches("f/(?:[0-9]|[12][0-9]|3[01])/[0-8]/workshop/0")||bed==null)throw invalid();
        this.infrastructure=infrastructure;this.supplier=supplier;this.bed=bed;phase=Phase.UNSEEDED;
        bounds(bed);
    }
    boolean inside(Position p){
        return p!=null&&Math.abs((long)p.x()-bed.x())<=MAX_RADIUS&&Math.abs((long)p.z()-bed.z())<=MAX_RADIUS
                &&p.y()>=bed.y()&&p.y()<=bed.y()+MAX_HEIGHT;
    }
    /** Sole real seed was already removed from native stock and its exact
     * source planting observed. Failure cannot grant a growing receipt. */
    boolean planted(boolean exactNativeSeedPlaced){
        if(!exactNativeSeedPlaced||phase!=Phase.UNSEEDED||!standing.isEmpty()||!pending.isEmpty()||!published.isEmpty())return false;
        phase=Phase.GROWING;return true;
    }
    /** The gateway supplies actual before/after differences from the same
     * uncanceled native TreeGrower call at this original bed. No RNG call,
     * configured-feature choice, growth speed or output is made here. */
    boolean grown(Map<Position,RepairBlock> actualNewNativeCells){
        if(phase!=Phase.GROWING||generation>=MAX_GENERATIONS||actualNewNativeCells==null
                ||actualNewNativeCells.isEmpty()||actualNewNativeCells.size()>MAX_CELLS)return false;
        var admitted=new LinkedHashMap<Position,RepairBlock>();boolean trunk=false;
        for(var e:actualNewNativeCells.entrySet()){
            var p=e.getKey();var block=e.getValue();
            if(!inside(p)||block==null||!p.equals(block.position())||!treeCell(block))return false;
            admitted.put(p,block);trunk|=p.equals(bed)&&block.block().equals("minecraft:oak_log");
        }
        if(!trunk)return false;
        standing.putAll(admitted);generation++;phase=Phase.STANDING;return true;
    }
    /** Known native leaf decay may retire just its original cell. Native
     * drops must be captured independently from that same original call. */
    boolean decayed(Position p,RepairBlock exactBefore,boolean nativeCellNowAir,List<Output> actualNativeLoot){
        var owned=standing.get(p);
        if(!nativeCellNowAir||phase==Phase.UNCERTAIN||owned==null||!owned.equals(exactBefore)||!owned.block().equals("minecraft:oak_leaves")
                ||actualNativeLoot==null||actualNativeLoot.size()>3||pending.size()+published.size()+actualNativeLoot.size()>MAX_CELLS
                ||actualNativeLoot.stream().anyMatch(o->o==null||!p.equals(o.position())||o.item().equals("minecraft:oak_log")
                    ||o.count()>(o.item().equals("minecraft:stick")?2:1))
                ||actualNativeLoot.stream().map(Output::item).distinct().count()!=actualNativeLoot.size())return false;
        standing.remove(p);pending.addAll(actualNativeLoot);retired();return true;
    }
    /** Only the observed native leaf-distance update can refresh an owned
     * leaf snapshot; matching cold leaves cannot be enrolled by this method. */
    boolean leafUpdated(Position p,RepairBlock exactBefore,RepairBlock exactAfter){
        var owned=standing.get(p);
        if(phase==Phase.UNCERTAIN||owned==null||!owned.equals(exactBefore)||!owned.block().equals("minecraft:oak_leaves")
                ||exactAfter==null||!p.equals(exactAfter.position())||!exactAfter.block().equals("minecraft:oak_leaves")||!treeCell(exactAfter))return false;
        standing.put(p,exactAfter);return true;
    }
    /** A successful actual removal reserves its full real loot once before
     * any native inventory callback. No receipt for a changed/unknown cell. */
    boolean harvested(Position p,RepairBlock exactBefore,boolean nativeCellNowAir,List<Output> actualNativeLoot){
        var owned=standing.get(p);
        if(!nativeCellNowAir||(phase!=Phase.STANDING&&phase!=Phase.CLEARING)||owned==null||!owned.equals(exactBefore)
                ||!owned.block().equals("minecraft:oak_log")||actualNativeLoot==null||actualNativeLoot.size()!=1
                ||!actualNativeLoot.getFirst().equals(new Output(p,"minecraft:oak_log",1))||pending.size()+published.size()>=MAX_CELLS)return false;
        standing.remove(p);pending.addAll(actualNativeLoot);phase=Phase.CLEARING;return true;
    }
    /** Actual native leaf loot already joined this same level. Retain its
     * identity, never a second pending copy or a second publication. */
    boolean nativeDecayed(Position p,RepairBlock before,boolean nativeAir,Map<UUID,Output> nativeDrops){
        if(nativeDrops==null||nativeDrops.keySet().stream().anyMatch(id->id==null||published.containsKey(id)))return false;
        var loot=new ArrayList<>(nativeDrops.values());
        if(!decayed(p,before,nativeAir,loot))return false;
        // decayed reserved exactly this actual loot; move that reservation
        // to the existing accepted identities without constructing an item.
        for(int i=0;i<loot.size();i++)pending.removeLast();
        published.putAll(nativeDrops);return true;
    }
    /** Publisher reserves an identity before attempting its actual native
     * join. A verified rejected join may restore only this same pending lot. */
    Output reservePublication(UUID id){
        if(id==null||phase==Phase.UNCERTAIN||pending.isEmpty()||published.containsKey(id)||published.size()>=MAX_CELLS)return null;
        var output=pending.removeFirst();published.put(id,output);return output;
    }
    boolean rejectedPublication(UUID id,Output expected,boolean nativeEntityAbsent){
        if(!nativeEntityAbsent||expected==null||!expected.equals(published.get(id)))return false;
        published.remove(id);pending.addFirst(expected);return true;
    }
    /** Exact real item was already moved into the original source barrel.
     * Missing published entities cannot become pending stock again. */
    boolean collected(UUID id,Output expected,boolean originalNativeStockAccepted){
        if(!originalNativeStockAccepted||expected==null||!expected.equals(published.get(id)))return false;
        published.remove(id);retired();return true;
    }
    private void retired(){
        if(standing.isEmpty()&&pending.isEmpty()&&published.isEmpty()&&phase!=Phase.UNCERTAIN){phase=Phase.UNSEEDED;worker=null;}
    }
    void validate(){
        bounds(bed);
        if(phase==null||generation<0||generation>MAX_GENERATIONS||standing.size()>MAX_CELLS
                ||pending.size()+published.size()>MAX_CELLS
                ||(phase==Phase.UNSEEDED||phase==Phase.GROWING)&&(!standing.isEmpty()||!pending.isEmpty()||!published.isEmpty())
                ||(phase==Phase.STANDING||phase==Phase.CLEARING)&&generation==0)throw invalid();
        standing.forEach((p,b)->{if(!inside(p)||b==null||!p.equals(b.position())||!treeCell(b))throw invalid();});
        if(pending.stream().anyMatch(o->o==null||!inside(o.position()))||published.keySet().stream().anyMatch(Objects::isNull)
                ||published.values().stream().anyMatch(o->o==null||!inside(o.position())))throw invalid();
    }
    private static boolean treeCell(RepairBlock b){
        if(b.block().equals("minecraft:oak_log"))return b.properties().size()==1&&Set.of("x","y","z").contains(b.properties().get("axis"));
        if(!b.block().equals("minecraft:oak_leaves")||!b.properties().keySet().equals(Set.of("distance","persistent","waterlogged")))return false;
        return Set.of("1","2","3","4","5","6","7").contains(b.properties().get("distance"))
                &&b.properties().get("persistent").equals("false")&&b.properties().get("waterlogged").equals("false");
    }
    private static void bounds(Position p){
        if(Math.abs((long)p.x())>2_000_000-MAX_RADIUS||Math.abs((long)p.z())>2_000_000-MAX_RADIUS
                ||p.y()< -64||p.y()>319-MAX_HEIGHT)throw invalid();
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid original observed public forestry generation");}
}
