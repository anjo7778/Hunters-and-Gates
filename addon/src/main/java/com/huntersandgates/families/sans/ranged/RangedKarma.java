package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Marks only actual useful paid native hits on original hostile bodies.
 * No arbitrary event DTO, saved tag, ability name or public number can add a
 * mark. Death, replacement, session change, travel and decay retire this finite
 * combat state. It is not an XP, Authority, inventory or native resource owner. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedKarma {
    private static final int MAX_OWNERS=128,MAX_TARGETS=64,MAX_EVENTS=256;
    private static final IdentityHashMap<ServerPlayer,Book> BOOKS=new IdentityHashMap<>();
    private RangedKarma(){}
    private static final class Book {
        final ServerPlayer owner;final UUID session;
        int lastWitnessTick=-20;
        final IdentityHashMap<LivingEntity,Mark> targets=new IdentityHashMap<>();
        final LinkedHashMap<UUID,Integer> events=new LinkedHashMap<>();
        Book(ServerPlayer owner){this.owner=owner;session=PowerCombat.castSession(owner);}
        boolean current(){return original(owner)&&PowerCombat.isCurrentSession(owner,session);}
    }
    private static final class Mark {
        final Book book;final LivingEntity target;final UUID identity=UUID.randomUUID();
        double amount,windowGain;int changed,lastGain,window=-1;long revision;
        Mark(Book book,LivingEntity target,int now){this.book=book;this.target=target;changed=lastGain=now;}
        boolean current(){return book.current()&&book.targets.get(target)==this&&target.level()==book.owner.level()
                &&target.isAlive()&&!target.isRemoved()&&book.owner.serverLevel().getEntity(target.getUUID())==target;}
        double value(int now){return !current()||now<changed||now-lastGain>RangedKarmaRules.MAX_IDLE_TICKS?0:
                Math.min(RangedKarmaRules.maximum(target.getMaxHealth()),RangedKarmaRules.decayed(amount,now-changed));}
    }
    private static boolean original(ServerPlayer owner){return owner!=null&&owner.server!=null&&owner.server.isSameThread()
            &&owner.isAlive()&&!owner.isRemoved()&&owner.server.getPlayerList().getPlayer(owner.getUUID())==owner
            &&!owner.isCreative()&&!owner.isSpectator()&&!owner.isInvulnerable()&&!owner.noPhysics
            &&!net.solocraft.api.HunterMana.isFree(owner)
            &&owner.serverLevel().getEntity(owner.getUUID())==owner&&RangedJobTrial.adopted(owner)
            &&(JudgmentAwakening.awakened(owner)||RangedJobTrial.completedNativeJob(owner))
            &&RangedPlayerSessions.ready(owner).filter(ready->ready.current(owner)).isPresent();}
    public static boolean eligibleBeforeDamage(ServerPlayer owner,LivingEntity body){
        return JudgmentAwakening.awakened(owner)&&original(owner)&&body!=null&&body.isAlive()&&!body.isRemoved()
                &&owner.serverLevel().getEntity(body.getUUID())==body&&RangedHostility.allowed(owner,body,false)
                &&PowerCombat.hasLoadedLineOfSight(owner,body);
    }
    private static boolean attack(String id){
        var route=RangedLegacyRoutes.route(id).orElse(null);
        return route!=null&&(route.destination()==RangedLegacyRoutes.Destination.GASTER_DOMINION
                ||route.destination()==RangedLegacyRoutes.Destination.BONE_DOMINION
                ||route.destination()==RangedLegacyRoutes.Destination.SOUL_GRAVITY);
    }
    /** Called with the opaque fact created by the original native hit owner.
     * Replaying a still-current fact cannot add another mark. */
    public static void observe(FamilyExecution.PaidDamage paid){
        if(paid==null||!(paid.actor() instanceof ServerPlayer owner)||!original(owner)||!paid.current()
                ||!attack(paid.abilityId())||paid.entryManaPaid()<1||paid.nativeInvocation()==null)return;
        var body=paid.originalTarget();int now=owner.server.getTickCount();
        if(body!=null&&body.isDeadOrDying())JudgmentDevelopment.contact(owner,body,paid,false);
        if(now<0||body==null||!body.isAlive()||body.isRemoved()||owner.serverLevel().getEntity(body.getUUID())!=body
                ||!RangedHostility.allowed(owner,body,false)||!PowerCombat.hasLoadedLineOfSight(owner,body)
                ||!Double.isFinite(body.getMaxHealth())||body.getMaxHealth()<=0)return;
        var book=BOOKS.get(owner);
        if(book!=null&&!book.current()){BOOKS.remove(owner);book=null;}
        if(book==null){if(BOOKS.size()>=MAX_OWNERS)return;book=new Book(owner);BOOKS.put(owner,book);}
        // An opaque PaidDamage is current for one native tick only. Retaining
        // older event IDs would incorrectly cap legitimate sustained combat.
        book.events.entrySet().removeIf(e->e.getValue()!=now);
        if(book.events.containsKey(paid.event())||book.events.size()>=MAX_EVENTS)return;
        book.events.put(paid.event(),now);
        // Use the existing paid-event deduplication and session lifetime.
        // A witness sees the beam or bones, never the private output mode.
        if(now-book.lastWitnessTick>=20&&JudgmentAwakening.awakened(owner)
                &&net.neoforged.fml.ModList.get().isLoaded("hunter_society")){
            book.lastWitnessTick=now;
            com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence.observeJudgment(owner,paid);
        }
        var mark=book.targets.get(body);
        if(mark==null){
            book.targets.entrySet().removeIf(e->!e.getValue().current()||e.getValue().value(now)<=.0001);
            if(book.targets.size()>=MAX_TARGETS)return;mark=new Mark(book,body,now);book.targets.put(body,mark);
        }
        if(mark.revision==Long.MAX_VALUE)return;
        int window=now/RangedKarmaRules.WINDOW_TICKS;if(window!=mark.window){mark.window=window;mark.windowGain=0;}
        // Vanilla's original recent attacker reference is extra retaliation
        // context only. A positive opaque paid outcome is always mandatory.
        int hurtAgo=owner.tickCount-owner.getLastHurtByMobTimestamp();
        boolean retaliation=owner.getLastHurtByMob()==body&&hurtAgo>=0&&hurtAgo<=40;
        double gain=RangedKarmaRules.gain(paid.actualHealthAndAbsorptionLost(),body.getMaxHealth(),mark.windowGain,
                RangedAuthorityController.karmaMultiplier(owner,body),retaliation);
        double before=mark.value(now);gain=Math.min(gain,Math.max(0,RangedKarmaRules.maximum(body.getMaxHealth())-before));
        if(gain<=0)return;
        mark.amount=before+gain;mark.windowGain+=gain;mark.changed=mark.lastGain=now;mark.revision++;
        JudgmentDevelopment.contact(owner,body,paid,true);
    }
    public record Observation(UUID originalTarget,double marks,double maximum,int lastUsefulPaidTick){}
    public static Optional<Observation> observe(ServerPlayer owner,LivingEntity target){
        if(!original(owner)||target==null||!RangedHostility.allowed(owner,target,false)||!PowerCombat.hasLoadedLineOfSight(owner,target))return Optional.empty();
        var book=BOOKS.get(owner);var mark=book==null?null:book.targets.get(target);int now=owner.server.getTickCount();
        if(mark==null||!mark.current()||mark.value(now)<=.0001)return Optional.empty();
        return Optional.of(new Observation(target.getUUID(),mark.value(now),RangedKarmaRules.maximum(target.getMaxHealth()),mark.lastGain));
    }
    /** Private-constructor quote; a numerical observation is never consumable. */
    static final class Claim {
        private final Mark original;private final UUID identity;private final long revision;private final int tick;
        private final double maximum;private boolean consumed;
        private Claim(Mark original,int tick){this.original=original;identity=original.identity;revision=original.revision;this.tick=tick;maximum=original.value(tick);}
        LivingEntity target(){return original.target;}
        double maximum(){return maximum;}
        boolean current(ServerPlayer owner){return !consumed&&original.book.owner==owner&&original.current()
                &&original.identity.equals(identity)&&original.revision==revision&&owner.server.getTickCount()==tick&&original.value(tick)==maximum;}
    }
    static Optional<Claim> claim(ServerPlayer owner,LivingEntity target){
        if(observe(owner,target).isEmpty())return Optional.empty();
        return Optional.of(new Claim(BOOKS.get(owner).targets.get(target),owner.server.getTickCount()));
    }
    /** Only the exact genuinely funded Final Verdict source creates this
     * request. Taking marks precedes native damage and can never be refunded. */
    static double consume(Claim claim,RangedVerdictController source,FamilyExecution execution){
        if(claim==null||source==null||execution==null||claim.consumed||!source.ownsKarmaRequest(claim,execution)
                ||!claim.original.current()||!claim.original.identity.equals(claim.identity))return 0;
        var mark=claim.original;int now=mark.book.owner.server.getTickCount();
        if(now<claim.tick||now-claim.tick>40||mark.revision==Long.MAX_VALUE)return 0;
        claim.consumed=true;double current=mark.value(now),taken=Math.min(claim.maximum,current);
        mark.amount=Math.max(0,current-taken);mark.changed=now;mark.revision++;
        return taken;
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        int now=event.getServer().getTickCount();
        if(now%20!=0)return;
        for(var entry:List.copyOf(BOOKS.entrySet()))if(entry.getKey().server==event.getServer()){
            var book=entry.getValue();if(!book.current()){BOOKS.remove(entry.getKey(),book);continue;}
            book.targets.entrySet().removeIf(e->!e.getValue().current()||e.getValue().value(now)<=.0001);
            book.events.entrySet().removeIf(e->e.getValue()!=now);
            if(book.targets.isEmpty()&&book.events.isEmpty())BOOKS.remove(entry.getKey(),book);
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer owner)BOOKS.remove(owner);}
    @SubscribeEvent public static void stop(ServerStoppedEvent event){BOOKS.keySet().removeIf(owner->owner.server==event.getServer());}
}
