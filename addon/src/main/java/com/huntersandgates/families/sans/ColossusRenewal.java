package com.huntersandgates.families.sans;

import java.util.Objects;
import java.util.Optional;
import java.util.function.IntPredicate;

/** Per-anchor, single-threaded, paid repair and reconstruction. No private mana balance. */
public final class ColossusRenewal {
    public static final int REPAIR_PERCENT=1, REBUILD_PERCENT=18, REBUILD_TICKS=80;
    public static final float REPAIR_HEALTH=.05f;
    public enum Priority { LOW(80), NORMAL(40), HIGH(20); final int interval; Priority(int interval){this.interval=interval;} }
    public enum Beam { AUTOMATIC, MANUAL, DISABLED }
    public record Settings(boolean repair,boolean rebuild,int reserve,Priority priority,Beam beam){
        public static final Settings DEFAULT=new Settings(true,true,25,Priority.NORMAL,Beam.AUTOMATIC);
        public Settings{Objects.requireNonNull(priority);Objects.requireNonNull(beam);if(reserve<0||reserve>90)throw new IllegalArgumentException("Reserve must be 0-90");}
        public String encode(){return "1:"+(repair?1:0)+":"+(rebuild?1:0)+":"+reserve+":"+priority.name()+":"+beam.name();}
        public static Optional<Settings> decode(String value){
            if(value==null||value.length()>80)return Optional.empty();String[] p=value.split(":",-1);
            if(p.length!=6||!p[0].equals("1"))return Optional.empty();
            try{var s=new Settings(p[1].equals("1"),p[2].equals("1"),Integer.parseInt(p[3]),Priority.valueOf(p[4]),Beam.valueOf(p[5]));
                return s.encode().equals(value)?Optional.of(s):Optional.empty();}catch(IllegalArgumentException bad){return Optional.empty();}
        }
        public boolean permitsBeam(boolean manual){return beam==Beam.AUTOMATIC||beam==Beam.MANUAL&&manual;}
    }
    private long repairAt,readyAt=-1;
    private boolean paying;
    public boolean rebuilding(){return readyAt>=0;}
    public long readyAt(){return readyAt;}
    /** Calculate integer native debit; preserve both the user's reserve and the next upkeep bill. */
    public static int debit(double current,double maximum,int percent,int reserve,int active){
        if(!Double.isFinite(current)||!Double.isFinite(maximum)||maximum<=0||current<0||percent<=0||percent>100||reserve<0||reserve>90||active<1||active>3)return -1;
        double amount=Math.ceil(maximum*(percent/100.0)),upkeep=Math.ceil(maximum*.01)*active;
        double floor=Math.max(upkeep,maximum*(reserve/100.0));
        if(amount<1||amount>Integer.MAX_VALUE||current-amount<floor)return -1;
        return (int)amount;
    }
    private boolean pay(IntPredicate debit,int percent){
        if(paying)return false;paying=true;try{return debit.test(percent);}finally{paying=false;}
    }
    boolean repairDue(float health,long now,Settings settings){
        return !paying&&!rebuilding()&&settings.repair&&Float.isFinite(health)&&health>0&&health<1
                &&now>=0&&now>=repairAt&&now<=Long.MAX_VALUE-80;
    }
    public float repair(float health,long now,Settings settings,IntPredicate debit){
        if(!repairDue(health,now,settings))return 0;
        repairAt=now+settings.priority.interval;
        return pay(debit,REPAIR_PERCENT)?Math.min(REPAIR_HEALTH,1-health):0;
    }
    public boolean startAutomatic(long now,Settings settings,IntPredicate debit){
        if(paying||rebuilding()||!settings.rebuild||now<0||now>Long.MAX_VALUE-REBUILD_TICKS)return false;
        return pay(debit,REBUILD_PERCENT)&&startPaid(now);
    }
    /** The initial native cast already paid exactly 18%; no duplicate charge on manual resummon. */
    boolean startPaid(long now){
        if(paying||rebuilding()||now<0||now>Long.MAX_VALUE-REBUILD_TICKS)return false;
        readyAt=now+REBUILD_TICKS;return true;
    }
    /** Consume once before trying to join the new body. A failed join cannot reuse the payment. */
    public boolean finish(long now){
        if(paying||!rebuilding()||now<readyAt)return false;
        readyAt=-1;repairAt=now>Long.MAX_VALUE-40?Long.MAX_VALUE:now+40;return true;
    }
}
