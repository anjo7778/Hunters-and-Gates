package com.huntersandgates.society.commerce;

import java.util.*;
import com.huntersandgates.society.commerce.NpcMaterialAllocation.Stock;

/** Ordinary iron armor reserve; the native combat equip path is deliberately not overridden. */
public final class NpcArmorRules {
    public static final String MATERIAL="minecraft:iron_ingot";
    public static final int MAX_LOTS=8, ALL_SLOTS=15;
    public enum Piece {
        CHEST("chestplate",8,3,3,List.of("I I","III","III")),
        LEGS("leggings",7,3,3,List.of("III","I I","I I")),
        HEAD("helmet",5,3,2,List.of("III","I I")),
        FEET("boots",4,3,2,List.of("I I","I I"));
        public final String id,suffix;
        public final int units,width,height;
        public final List<String> grid;
        Piece(String suffix,int units,int width,int height,List<String> grid){
            this.suffix=suffix;this.id="minecraft:iron_"+suffix;this.units=units;this.width=width;this.height=height;this.grid=List.copyOf(grid);
        }
        public int bit(){return 1<<ordinal();}
        public static Piece fromId(String id){for(var p:values())if(p.id.equals(id))return p;throw new IllegalArgumentException("Unknown armor recipe");}
        /** Only positively identified vanilla armor is classified; other armor must defer reserve decisions. */
        public static Piece knownArmor(String id){
            if("minecraft:turtle_helmet".equals(id))return HEAD;
            for(var p:values())for(String material:List.of("leather","chainmail","golden","iron","diamond","netherite"))
                if(("minecraft:"+material+"_"+p.suffix).equals(id))return p;
            return null;
        }
    }
    public record Take(UUID id,int count,int units){
        public Take{Objects.requireNonNull(id);if(count<1||count>NpcCraftRules.MAX_STACK||units<1||units>count||units>MAX_LOTS)
            throw new IllegalArgumentException("Invalid armor stock reservation");}
        public int left(){return count-units;}
    }
    public record Plan(Piece piece,List<Take> takes){
        public Plan{
            Objects.requireNonNull(piece);takes=List.copyOf(takes);
            if(takes.isEmpty()||takes.size()>piece.units)throw new IllegalArgumentException("Invalid armor stock count");
            var ids=new HashSet<UUID>();int used=0;
            for(int i=0;i<takes.size();i++){
                var t=takes.get(i);
                if(!ids.add(t.id())||i<takes.size()-1&&t.left()!=0)throw new IllegalArgumentException("Duplicate or unnecessary armor lot");
                used+=t.units();
            }
            if(used!=piece.units)throw new IllegalArgumentException("Incorrect armor material total");
        }
        public int freed(){return takes.stream().mapToInt(t->t.left()==0?1:0).sum();}
    }
    private NpcArmorRules(){}
    public static boolean needs(Piece piece,int ownedMask){return piece!=null&&ownedMask>=0&&ownedMask<=ALL_SLOTS&&(ownedMask&piece.bit())==0;}
    public static Plan select(Piece piece,List<Stock> stocks,int lots,int capacity,int ownedMask){
        Objects.requireNonNull(stocks);
        if(!needs(piece,ownedMask)||capacity<1||capacity>NpcMaterialAllocation.MAX_STOCK_LOTS||lots<stocks.size()||lots>capacity)return null;
        var seen=new HashSet<UUID>();var sorted=new ArrayList<>(stocks);
        for(var s:sorted)if(!seen.add(Objects.requireNonNull(s).id()))throw new IllegalArgumentException("Duplicate armor stock");
        sorted.sort(Comparator.comparingInt(Stock::count).thenComparing(Stock::id));
        var takes=new ArrayList<Take>();int remaining=piece.units,freed=0;
        for(var s:sorted){
            if(remaining==0)break;
            int used=Math.min(remaining,s.count());takes.add(new Take(s.id(),s.count(),used));
            remaining-=used;if(used==s.count())freed++;
        }
        return remaining==0&&lots-freed<capacity?new Plan(piece,takes):null;
    }
    /** Current quote for actual missing iron and labor, with no credit. */
    public static boolean affordable(long wallet,long material,long labor){
        return wallet>=0&&material>=0&&material<=CommerceRules.MAX_PRICE&&labor>=1&&labor<=CommerceRules.MAX_PRICE
                &&material+labor<=wallet/4;
    }
}
