package com.huntersandgates.families.sans;

/** Deterministic recovery destination policy; never grants or mutates an item. */
public final class OsteoforgeEscrowRules {
    public static final int MAIN_SLOTS=36;
    public enum Phase { PREPARED, HELD, RETURNING }
    public enum Slot { EMPTY, ORIGINAL, MANIFESTED, OTHER }
    public enum Action { FINISH, PLACE, WAIT }
    public record Decision(Action action,int slot){}
    private OsteoforgeEscrowRules(){}
    /** All manifestations are removed before placement; original matching is only a
     * completion witness in the prepared or specifically journaled return slot. */
    public static Decision recover(Phase phase,int originalSlot,int returnSlot,boolean emptyOriginal,Slot[] slots){
        if(phase==null||slots==null||slots.length!=MAIN_SLOTS||originalSlot<0||originalSlot>=9
                ||(phase==Phase.RETURNING?(returnSlot<0||returnSlot>=MAIN_SLOTS):returnSlot!=-1))
            throw new IllegalArgumentException("Invalid escrow recovery request");
        for(var slot:slots)if(slot==null)throw new IllegalArgumentException("Missing inventory observation");
        if(emptyOriginal)return new Decision(Action.FINISH,-1);
        if(phase==Phase.PREPARED&&slots[originalSlot]==Slot.ORIGINAL
                ||phase==Phase.RETURNING&&slots[returnSlot]==Slot.ORIGINAL)
            return new Decision(Action.FINISH,-1);
        if(phase==Phase.RETURNING&&available(slots[returnSlot]))return new Decision(Action.PLACE,returnSlot);
        if(available(slots[originalSlot]))return new Decision(Action.PLACE,originalSlot);
        for(int slot=0;slot<MAIN_SLOTS;slot++)if(available(slots[slot]))return new Decision(Action.PLACE,slot);
        return new Decision(Action.WAIT,-1);
    }
    private static boolean available(Slot slot){return slot==Slot.EMPTY||slot==Slot.MANIFESTED;}
}
