package com.huntersandgates.families.sans;

import java.util.*;

/** Server-thread combat scheduling for admitted Colossi. No entity, skill or mana ownership here. */
public final class ColossusCombatController {
    public static final int MAX_SUMMONS=3, UPKEEP_TICKS=20, BEAM_SPACING_TICKS=10;
    /** Adapter must read/spend the owner's actual native mana, not a private balance. */
    public interface Mana {
        double current();
        double maximum();
        boolean spend(int amount);
    }
    public enum Command { FOLLOW, GUARD, ATTACK, HOLD, RIDE, LAND }
    public enum Attack {
        CLAW(8,60,0), BITE(12,100,0), TAIL_SWEEP(16,160,0), GROUND_SLAM(20,300,0), GASTER_BEAM(20,200,4);
        public final int windupTicks,cooldownTicks,manaPercent;
        Attack(int windup,int cooldown,int mana){windupTicks=windup;cooldownTicks=cooldown;manaPercent=mana;}
    }
    /** Opaque, single-use strike permission. A ticket is not a native cast receipt. */
    public static final class Ticket {
        public final UUID body;
        public final Attack attack;
        public final long strikeTick;
        public final boolean manual;
        private Ticket(UUID body,Attack attack,long strikeTick,boolean manual){this.body=body;this.attack=attack;this.strikeTick=strikeTick;this.manual=manual;}
    }
    private static final class Slot {
        UUID body;
        long upkeepAt,readyAt;
        final long[] cooldowns=new long[Attack.values().length];
        Ticket pending;
        Command command=Command.FOLLOW;
    }
    // Slot recovery survives dismissal/replacement within the same owner session.
    private final Slot[] slots={new Slot(),new Slot(),new Slot()};
    private final LinkedHashMap<UUID,Slot> active=new LinkedHashMap<>();
    private long lastTick=-1,nextBeamStrike;
    private List<UUID> paidUpkeep=List.of();
    /** Consume the exact successful upkeep receipts once; not an admission or damage token. */
    public List<UUID> takePaidUpkeep(){var result=paidUpkeep;paidUpkeep=List.of();return result;}

    public int size(){return active.size();}
    public List<UUID> bodies(){return List.copyOf(active.keySet());}
    /** Call only after exact native paid admission, valid lease and global budget checks. */
    public boolean admitPaid(UUID body,int earnedLimit,long now){
        if(body==null||!safeTick(now)||now<lastTick||earnedLimit<1||earnedLimit>MAX_SUMMONS
                ||active.size()>=earnedLimit||active.containsKey(body))return false;
        for(int i=0;i<earnedLimit;i++)if(slots[i].body==null)return admitPaid(body,earnedLimit,i,now);
        return false;
    }
    /** Durable roster index and transient cooldown index must agree. */
    public boolean admitPaid(UUID body,int earnedLimit,int index,long now){
        if(body==null||!safeTick(now)||now<lastTick||earnedLimit<1||earnedLimit>MAX_SUMMONS||index<0||index>=earnedLimit
                ||active.size()>=earnedLimit||active.containsKey(body)||slots[index].body!=null)return false;
        var slot=slots[index];slot.body=body;slot.upkeepAt=now+UPKEEP_TICKS;slot.command=Command.FOLLOW;slot.pending=null;
        active.put(body,slot);return true;
    }
    public boolean dismiss(UUID body){
        Slot slot=active.remove(body);if(slot==null)return false;
        slot.body=null;slot.pending=null;return true;
    }
    private UUID newest(){return active.lastEntry().getKey();}
    private void retire(UUID body,List<UUID> removed){if(dismiss(body))removed.add(body);}
    private void retireAll(List<UUID> removed){while(!active.isEmpty())retire(newest(),removed);}
    private static boolean safeTick(long tick){return tick>=0&&tick<=Long.MAX_VALUE-600;}
    /** Integer native debit, rounded up; -1 means the amount cannot be represented safely. */
    public static int cost(double maximum,int percent){
        if(!Double.isFinite(maximum)||maximum<=0||percent<0||percent>100)return -1;
        if(percent==0)return 0;
        double amount=Math.ceil(maximum*(percent/100.0));
        return amount>Integer.MAX_VALUE?-1:Math.max(1,(int)amount);
    }
    private static boolean usable(Mana mana){return mana!=null&&Double.isFinite(mana.current())&&mana.current()>0;}
    private long dueCost(long now,int unit){return active.values().stream().filter(s->s.upkeepAt<=now).count()*unit;}

    /** Run once per world tick, before strikes. Retained bodies must have valid paid owner leases.
     * Returned UUIDs must be removed by the world owner. No fixed lifetime or free catch-up.
     */
    public List<UUID> advance(long now,Set<UUID> retained,int earnedLimit,Mana mana){
        Objects.requireNonNull(retained);
        paidUpkeep=List.of();
        var removed=new ArrayList<UUID>();
        if(!safeTick(now)||now<lastTick||earnedLimit<0||earnedLimit>MAX_SUMMONS){retireAll(removed);return List.copyOf(removed);}
        if(now==lastTick)return List.of();
        lastTick=now;
        for(UUID id:bodies()){
            Slot slot=active.get(id);
            if(!retained.contains(id)||now-slot.upkeepAt>=UPKEEP_TICKS)retire(id,removed);
            else if(slot.pending!=null&&now>slot.pending.strikeTick)slot.pending=null;
        }
        for(int index=slots.length-1;index>=earnedLimit;index--)if(slots[index].body!=null)retire(slots[index].body,removed);
        while(size()>earnedLimit)retire(newest(),removed);
        if(active.isEmpty())return List.copyOf(removed);
        int unit=mana==null?-1:cost(mana.maximum(),1);
        if(unit<1||!usable(mana)){retireAll(removed);return List.copyOf(removed);}
        long due=dueCost(now,unit);
        while(!active.isEmpty()&&(due>Integer.MAX_VALUE||due>mana.current())){
            retire(newest(),removed);due=dueCost(now,unit);
        }
        if(due>0){
            if(!mana.spend((int)due)||!usable(mana)){retireAll(removed);return List.copyOf(removed);}
            var receipts=new ArrayList<UUID>();
            for(var entry:active.entrySet())if(entry.getValue().upkeepAt<=now){
                entry.getValue().upkeepAt+=UPKEEP_TICKS;receipts.add(entry.getKey());
            }
            paidUpkeep=List.copyOf(receipts);
        }
        return List.copyOf(removed);
    }
    public boolean command(UUID body,Command next,long now){
        Slot slot=active.get(body);
        if(slot==null||next==null||now!=lastTick)return false;
        if(slot.command!=next){slot.command=next;slot.pending=null;} // keep already committed recovery
        return true;
    }
    private static boolean mayAttack(Slot slot,boolean manual){
        return slot.command!=Command.HOLD&&slot.command!=Command.LAND&&(slot.command!=Command.RIDE||manual);
    }
    private boolean canAffordBeam(Mana mana){
        if(!usable(mana))return false;
        int beam=cost(mana.maximum(),4),unit=cost(mana.maximum(),1);
        return beam>0&&unit>0&&mana.current()-beam>=(long)unit*size();
    }
    /** AI/ride commands share one cadence; beam affordability is checked before telegraph and again at fire. */
    public Optional<Ticket> begin(UUID body,Attack attack,boolean manual,long now,Mana mana){
        Slot slot=active.get(body);
        if(slot==null||attack==null||now!=lastTick||!safeTick(now)||!usable(mana)||!mayAttack(slot,manual)
                ||slot.pending!=null||now<slot.readyAt||now<slot.cooldowns[attack.ordinal()])return Optional.empty();
        long strike=now+attack.windupTicks;
        if(attack==Attack.GASTER_BEAM){
            if(strike<nextBeamStrike||!canAffordBeam(mana))return Optional.empty();
            nextBeamStrike=strike+BEAM_SPACING_TICKS;
        }
        slot.cooldowns[attack.ordinal()]=now+attack.cooldownTicks;
        slot.readyAt=strike+10;
        Ticket ticket=new Ticket(body,attack,strike,manual);slot.pending=ticket;
        return Optional.of(ticket);
    }
    /** Caller revalidates target, geometry and lease. True admits one strike, not guaranteed damage.
     * Physical strikes do not call spend; a beam pays exactly once before its effects.
     */
    public boolean resolve(Ticket ticket,long now,boolean validTargetAndGeometry,Mana mana){
        if(ticket==null||now!=lastTick)return false;
        Slot slot=active.get(ticket.body);
        if(slot==null||slot.pending!=ticket||now!=ticket.strikeTick)return false;
        slot.pending=null;
        if(!validTargetAndGeometry||!usable(mana))return false;
        if(ticket.attack!=Attack.GASTER_BEAM)return true;
        return canAffordBeam(mana)&&mana.spend(cost(mana.maximum(),4));
    }
}
