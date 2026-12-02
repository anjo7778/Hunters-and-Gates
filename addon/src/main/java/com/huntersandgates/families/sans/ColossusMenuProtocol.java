package com.huntersandgates.families.sans;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

/** Bounded owner-menu messages and single-use request sequencing. No combat authority. */
public final class ColossusMenuProtocol {
    public static final int SETTINGS_LIMIT=80, ACTION_LIMIT=24, MESSAGE_LIMIT=160, PHASE_LIMIT=64;
    public static final long SESSION_TICKS=6000, REQUEST_INTERVAL=4;
    private ColossusMenuProtocol(){}
    public enum Action {
        REFRESH, SAVE, FOLLOW, GUARD, ATTACK, HOLD, RIDE, LAND, DISMISS,
        CLAW, BITE, TAIL_SWEEP, GROUND_SLAM, GASTER_BEAM, SELECT_1, SELECT_2, SELECT_3;
        public int selection(){return switch(this){case SELECT_1->0;case SELECT_2->1;case SELECT_3->2;default->-1;};}
        public static Optional<Action> parse(String raw){
            if(raw==null||raw.length()>ACTION_LIMIT)return Optional.empty();
            try{return Optional.of(valueOf(raw));}catch(IllegalArgumentException invalid){return Optional.empty();}
        }
    }
    public static boolean validFields(Action action,String baseline,String draft){
        if(action==null||baseline==null||draft==null||baseline.length()>SETTINGS_LIMIT||draft.length()>SETTINGS_LIMIT)return false;
        return action==Action.SAVE?!baseline.isEmpty()&&!draft.isEmpty():baseline.isEmpty()&&draft.isEmpty();
    }
    public record SlotView(int slot,int healthBps,String phase,boolean active,boolean orders){
        public SlotView {
            if(slot<0||slot>2||healthBps< -1||healthBps>10000||phase==null||phase.length()>PHASE_LIMIT||orders&&!active)
                throw new IllegalArgumentException("Invalid Colossus slot view");
        }
    }
    /** Exactly three bounded display records. They contain no command or payment authority. */
    public record RosterView(int capacity,int selected,List<SlotView> slots){
        public RosterView {
            if(capacity<0||capacity>3||slots==null||slots.size()!=3
                    ||(capacity==0?selected!=-1:selected<0||selected>=capacity))
                throw new IllegalArgumentException("Invalid Colossus roster view");
            slots=List.copyOf(slots);
            for(int i=0;i<3;i++)if(slots.get(i).slot()!=i||i>=capacity&&slots.get(i).active())
                throw new IllegalArgumentException("Invalid Colossus slot ordering or capacity");
        }
        public int activeCount(){return (int)slots.stream().filter(SlotView::active).count();}
        public static RosterView unavailable(){return new RosterView(0,-1,List.of(
                new SlotView(0,-1,"Locked",false,false),new SlotView(1,-1,"Locked",false,false),new SlotView(2,-1,"Locked",false,false)));}
    }
    public static boolean sameSelection(int viewedSlot,UUID viewedSource,int currentSlot,UUID currentSource){
        return viewedSlot>=0&&viewedSlot<3&&viewedSlot==currentSlot&&viewedSource!=null&&viewedSource.equals(currentSource);
    }
    public static boolean requiresSource(Action action){
        return action!=null&&action!=Action.REFRESH&&action!=Action.SAVE&&action.selection()<0;
    }
    /** The client must echo the exact displayed selection, not just a live menu token. */
    public static boolean validRequestSource(Action action,int viewedSlot,UUID viewedSource,int sentSlot,UUID sentSource){
        if(action==null)return false;
        return requiresSource(action)?sameSelection(viewedSlot,viewedSource,sentSlot,sentSource):viewedSlot==-1&&viewedSource==null;
    }
    public enum Admission { ACCEPT, WRONG_TOKEN, EXPIRED, REPLAY, RATE_LIMIT }
    public static final class Gate {
        private final UUID token;
        private long expires,last;
        private int sequence;
        public Gate(UUID token,long now){
            if(token==null||now<0||now>Long.MAX_VALUE-SESSION_TICKS)throw new IllegalArgumentException("Invalid menu session");
            this.token=token;expires=now+SESSION_TICKS;last=now;
        }
        public UUID token(){return token;}
        public boolean live(long now){return now>=last&&now<=expires&&now<=Long.MAX_VALUE-SESSION_TICKS;}
        public Admission admit(UUID requestToken,int next,long now){
            if(!token.equals(requestToken))return Admission.WRONG_TOKEN;
            if(!live(now))return Admission.EXPIRED;
            if(next<=sequence||next<=0||(long)next-sequence>1024)return Admission.REPLAY;
            if(sequence>0&&now-last<REQUEST_INTERVAL)return Admission.RATE_LIMIT;
            sequence=next;last=now;expires=now+SESSION_TICKS;return Admission.ACCEPT;
        }
    }
}
