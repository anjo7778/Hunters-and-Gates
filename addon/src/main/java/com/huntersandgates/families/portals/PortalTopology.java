package com.huntersandgates.families.portals;

import java.util.Arrays;

/** Finite paired adjacency. No entities, world ticks or transport are owned here. */
public final class PortalTopology {
    private final int pairs;
    private final boolean[] open;
    private int rotation;
    public PortalTopology(int pairs) {
        if(pairs<1 || pairs>3) throw new IllegalArgumentException("One to three portal pairs only");
        this.pairs=pairs; open=new boolean[pairs*2]; Arrays.fill(open,true);
    }
    public int nodes() { return pairs*2; }
    public int destination(int node) {
        if(node<0 || node>=nodes() || !open[node]) return -1;
        int pair=node/2;
        int result=node%2==0 ? ((pair+rotation)%pairs)*2+1 : Math.floorMod(pair-rotation,pairs)*2;
        return open[result] ? result : -1;
    }
    public boolean close(int node) {
        if(node<0 || node>=nodes() || !open[node]) return false;
        int other=destination(node); open[node]=false;
        if(other>=0) open[other]=false;
        return true;
    }
    public boolean relink() {
        if(pairs!=3) return false;
        for(boolean value:open) if(!value) return false;
        rotation=(rotation+1)%pairs; return true;
    }
    public boolean open(int node) { return node>=0 && node<open.length && open[node]; }
    public int[] links() {
        int[] result=new int[nodes()]; for(int i=0;i<nodes();i++) result[i]=destination(i); return result;
    }
    /** One actor on one controller: a traversal must leave all apertures and wait real ticks. */
    public static final class TransitGuard {
        private long last=Long.MIN_VALUE;
        private boolean left=true;
        public void observe(boolean inside) { if(!inside) left=true; }
        public boolean ready(long tick) { return tick>=0 && left && (last==Long.MIN_VALUE || tick>=last && tick-last>=20); }
        /** Reserve before the real transport callback, including a native veto. */
        public boolean traverse(long tick,java.util.function.BooleanSupplier nativeTransport) {
            java.util.Objects.requireNonNull(nativeTransport);
            if(!ready(tick)) return false;
            committed(tick);
            return nativeTransport.getAsBoolean();
        }
        public void committed(long tick) {
            if(!ready(tick)) throw new IllegalStateException("Portal reentry is not admitted");
            last=tick; left=false;
        }
    }
}
