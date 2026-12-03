package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.NativeCastCommits;
import java.util.*;
import java.util.function.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Exact native invocation/receipt correlation for real, useful outcomes inside one live trial room. */
public final class JudgmentTrialEvidence implements AutoCloseable {
    public enum Kind { DAMAGE, CONTROL, TELEPORT, HEAL, DEFENSE }
    public record Outcome(UUID event,UUID target,String ability,Kind kind,double amount,Vec3 from,Vec3 to){}
    private static final Map<ServerPlayer,JudgmentTrialEvidence> ACTIVE=new IdentityHashMap<>();
    private final ServerPlayer owner;private final BooleanSupplier live;private final Predicate<LivingEntity> target;
    private final Consumer<Outcome> sink;private final LinkedHashMap<UUID,NativeCastCommits.Receipt> paid=new LinkedHashMap<>();
    private NativeCastCommits.Subscription watch;private long renewAt;private boolean closed;
    private JudgmentTrialEvidence(ServerPlayer owner,BooleanSupplier live,Predicate<LivingEntity> target,Consumer<Outcome> sink){
        this.owner=owner;this.live=live;this.target=target;this.sink=sink;
    }
    static JudgmentTrialEvidence open(ServerPlayer owner,BooleanSupplier live,Predicate<LivingEntity> target,Consumer<Outcome> sink){
        if(owner==null||ACTIVE.containsKey(owner)||owner.getServer()==null||!owner.getServer().isSameThread())return null;
        var value=new JudgmentTrialEvidence(owner,live,target,sink);ACTIVE.put(owner,value);
        if(!value.renew()){value.close();return null;}return value;
    }
    boolean tick(){return valid()&&(owner.serverLevel().getGameTime()<renewAt||renew());}
    private boolean valid(){return !closed&&ACTIVE.get(owner)==this&&owner.isAlive()&&owner.getServer().isSameThread()&&live.getAsBoolean();}
    private boolean renew(){
        if(watch!=null)watch.close();watch=NativeCastCommits.observe(owner,180,this::valid,this::paid).orElse(null);
        renewAt=owner.serverLevel().getGameTime()+120;return watch!=null;
    }
    private void paid(NativeCastCommits.Receipt receipt){
        if(!valid()||receipt.level()!=owner.level()||!receipt.actorId().equals(owner.getUUID())||receipt.borrowed()
                ||receipt.paymentKind()!=NativeCastCommits.PaymentKind.PLAYER_MANA||receipt.paidAmount()<=0)return;
        paid.put(receipt.eventId(),receipt);while(paid.size()>128)paid.remove(paid.keySet().iterator().next());
    }
    private void observe(LivingEntity subject,PowerEngine.StepLease lease,Kind kind,double amount,Vec3 from,Vec3 to){
        if(!valid()||lease==null||!lease.valid(owner)||lease.nativeCastIdentity()==null||!Double.isFinite(amount)||amount<=0
                ||subject!=null&&(subject.level()!=owner.level()||!target.test(subject)))return;
        var observation=new Outcome(UUID.randomUUID(),subject==null?owner.getUUID():subject.getUUID(),lease.abilityId(),kind,amount,from,to);
        var receipt=paid.get(lease.nativeCastIdentity());
        if(receipt!=null){deliver(lease,receipt,observation);return;}
        // Immediate damage/control occurs inside native execution before its payment boundary.
        // The exact callback is discarded if that same native cast fails payment or cooldown.
        NativeCastCommits.afterCommit(owner,lease,committed->{paid(committed);deliver(lease,committed,observation);});
    }
    private void deliver(PowerEngine.StepLease lease,NativeCastCommits.Receipt receipt,Outcome observation){
        if(valid()&&lease.valid(owner)&&receipt==paid.get(lease.nativeCastIdentity())
                &&receipt.eventId().equals(lease.nativeCastIdentity())&&receipt.abilityId().equals(observation.ability()))sink.accept(observation);
    }
    public static void damage(LivingEntity actor,LivingEntity subject,PowerEngine.StepLease lease,double actual,boolean hostile){
        if(hostile&&actor instanceof ServerPlayer owner){var value=ACTIVE.get(owner);if(value!=null)value.observe(subject,lease,Kind.DAMAGE,actual,null,null);}
    }
    public static void control(LivingEntity actor,LivingEntity subject,PowerEngine.StepLease lease,boolean changed){
        if(changed&&actor instanceof ServerPlayer owner){var value=ACTIVE.get(owner);if(value!=null)value.observe(subject,lease,Kind.CONTROL,1,null,null);}
    }
    public static void teleported(LivingEntity actor,Vec3 start,Vec3 end,PowerEngine.StepLease lease){
        if(start!=null&&end!=null&&start.distanceToSqr(end)>=4&&actor instanceof ServerPlayer owner){
            var value=ACTIVE.get(owner);if(value!=null)value.observe(null,lease,Kind.TELEPORT,start.distanceTo(end),start,end);
        }
    }
    public static void healed(LivingEntity actor,LivingEntity subject,PowerEngine.StepLease lease,double actual){
        if(actor==subject&&actor instanceof ServerPlayer owner){var value=ACTIVE.get(owner);if(value!=null)value.observe(subject,lease,Kind.HEAL,actual,null,null);}
    }
    public static void defended(LivingEntity actor,LivingEntity attacker,PowerEngine.StepLease lease,double actual){
        if(actor instanceof ServerPlayer owner){var value=ACTIVE.get(owner);if(value!=null)value.observe(attacker,lease,Kind.DEFENSE,actual,null,null);}
    }
    @Override public void close(){
        if(closed)return;closed=true;ACTIVE.remove(owner,this);if(watch!=null){watch.close();watch=null;}paid.clear();
    }
}
