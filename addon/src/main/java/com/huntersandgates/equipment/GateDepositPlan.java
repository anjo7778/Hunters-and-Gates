package com.huntersandgates.equipment;

import java.util.*;

/**
 * Bounded deterministic allocations for a fresh, native-owned dungeon instance.
 * These are additional physical ore blocks, NOT native guild crystal reserves,
 * human awakening ranks, or completion rewards.
 */
public final class GateDepositPlan {
    public static final int MAX_CANDIDATES=256, MAX_RADIUS=32, MAX_DEPOSIT=26;
    public enum Metal {
        ARGENTITE, MITHRIL, ADAMANTITE, ORICHALCUM, AETHERIUM, ABYSSIUM,
        ASTRALITE, VOIDSTEEL, PRIMORDIUM;
        public String oreId(){return "huntersgates:"+name().toLowerCase(Locale.ROOT)+"_ore";}
        public String rawId(){return "huntersgates:raw_"+name().toLowerCase(Locale.ROOT);}
    }
    public record Cell(int x,int y,int z) implements Comparable<Cell> {
        @Override public int compareTo(Cell o) {
            int c=Integer.compare(x,o.x);
            if(c==0)c=Integer.compare(y,o.y);
            return c!=0?c:Integer.compare(z,o.z);
        }
        public boolean within(Cell origin){
            return Math.abs((long)x-origin.x)<=MAX_RADIUS
                &&Math.abs((long)y-origin.y)<=MAX_RADIUS
                &&Math.abs((long)z-origin.z)<=MAX_RADIUS;
        }
    }
    public record Quota(Metal metal,int count) {
        public Quota {
            Objects.requireNonNull(metal);
            if(count<1||count>MAX_DEPOSIT)throw new IllegalArgumentException("Invalid ore quota");
        }
    }
    public record Placement(Cell cell,Metal metal) {
        public Placement {Objects.requireNonNull(cell);Objects.requireNonNull(metal);}
    }
    private static Quota q(Metal m,int n){return new Quota(m,n);}
    /** Explicit native threat numbers 1–9; never use equipment grade or NPC rank ordinals. */
    public static List<Quota> quotas(int nativeThreat) {
        return switch(nativeThreat){
            case 1 -> List.of(); // E: retain native resources; no duplicate Mana Iron.
            case 2 -> List.of(q(Metal.ARGENTITE,6));
            case 3 -> List.of(q(Metal.ARGENTITE,4),q(Metal.MITHRIL,6));
            case 4 -> List.of(q(Metal.MITHRIL,6),q(Metal.ADAMANTITE,8));
            case 5 -> List.of(q(Metal.ADAMANTITE,6),q(Metal.ORICHALCUM,10));
            case 6 -> List.of(q(Metal.ORICHALCUM,8),q(Metal.AETHERIUM,10));
            case 7 -> List.of(q(Metal.AETHERIUM,10),q(Metal.ABYSSIUM,12));
            case 8 -> List.of(q(Metal.ABYSSIUM,12),q(Metal.ASTRALITE,14));
            case 9 -> List.of(q(Metal.ASTRALITE,12),q(Metal.VOIDSTEEL,6),q(Metal.PRIMORDIUM,2));
            default -> throw new IllegalArgumentException("Unknown native gate threat");
        };
    }
    public static int count(int nativeThreat){return quotas(nativeThreat).stream().mapToInt(Quota::count).sum();}

    /** Caller supplies only reviewed fresh-generation deposit cells. No world scanning. */
    public static Optional<List<Placement>> plan(long worldSeed,UUID instance,int threat,
                                                  Cell origin,List<Cell> candidates) {
        Objects.requireNonNull(instance);Objects.requireNonNull(origin);Objects.requireNonNull(candidates);
        var quotas=quotas(threat);
        if(candidates.size()>MAX_CANDIDATES)throw new IllegalArgumentException("Oversized candidate list");
        var unique=new TreeSet<Cell>();
        for(Cell c:candidates){
            if(c==null||!c.within(origin))throw new IllegalArgumentException("Candidate outside approved deposit area");
            unique.add(c);
        }
        int count=count(threat);
        if(unique.size()<count)return Optional.empty();
        var cells=new ArrayList<>(unique);
        long seed=mix(worldSeed)^mix(instance.getMostSignificantBits())^mix(instance.getLeastSignificantBits())
            ^mix(threat)^mix(((long)origin.x()<<32)^Integer.toUnsignedLong(origin.z()))^mix(origin.y());
        Collections.shuffle(cells,new Random(seed));
        var result=new ArrayList<Placement>(count);
        int i=0;
        for(var quota:quotas)for(int n=0;n<quota.count();n++)
            result.add(new Placement(cells.get(i++),quota.metal()));
        return Optional.of(List.copyOf(result));
    }
    private static long mix(long n){
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    private GateDepositPlan(){}
}
