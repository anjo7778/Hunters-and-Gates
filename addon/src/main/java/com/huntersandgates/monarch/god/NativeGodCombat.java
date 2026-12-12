package com.huntersandgates.monarch.god;

import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.monarch.MonarchAuthorityRules;
import com.huntersandgates.monarch.MonarchFrostState;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.release.Alpha1Profile;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import fr.saruki.slrdungeons.progress.GodDominion;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** One original native hit may cross a divine ward after an earned Divine
 * return. This owner neither performs damage nor changes its amount. Source
 * scopes can be opened only from the transformed original paid hit/native
 * attack methods. The donor's actual hurt method consumes one source scope;
 * nested, copied, later, foreign-body and raw unpaid calls cannot borrow it.
 * Shared seven-Monarch coverage is limited to original player attacks through
 * PowerTargets and Frost's original paid guardian operator. Generic army AI,
 * ordinary summon melee and attributed owner UUIDs retain their donor behavior. */
public final class NativeGodCombat {
    public interface Scope extends AutoCloseable { @Override void close(); }
    private static final Scope NONE=()->{};
    private static final StackWalker CALLER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final ThreadLocal<Attack> ATTACK=new ThreadLocal<>();
    private static final ThreadLocal<Hit> HIT=new ThreadLocal<>();
    private static final int MAX_DEPTH=16;
    private NativeGodCombat() {}

    private static final class Attack implements Scope {
        final Attack previous;
        final ServerPlayer owner;
        final DungeonMobEntity target;
        final ServerLevel world;
        final UUID session;
        final int tick,depth;
        final FamilyExecution paid;
        final PowerEngine.StepLease monarchLease;
        final MonarchFrostState frostSource;
        final LivingEntity guardian;
        final DamageSource originalMelee;
        final float maximum;
        boolean claimed,closed;
        Attack(Attack previous,ServerPlayer owner,DungeonMobEntity target,FamilyExecution paid,
                PowerEngine.StepLease monarchLease,MonarchFrostState frostSource,LivingEntity guardian,
                DamageSource originalMelee,float maximum) {
            this.previous=previous;this.owner=owner;this.target=target;this.paid=paid;this.maximum=maximum;
            this.monarchLease=monarchLease;this.frostSource=frostSource;this.guardian=guardian;
            this.originalMelee=originalMelee;
            world=owner.serverLevel();session=PowerCombat.castSession(owner);tick=owner.server.getTickCount();
            depth=previous==null?1:previous.depth+1;
        }
        boolean current() {
            return !closed&&ATTACK.get()==this&&NativeGodQualification.physical(owner)
                    &&owner.serverLevel()==world&&owner.server.getTickCount()==tick
                    &&PowerCombat.isCurrentSession(owner,session)&&target.level()==world
                    &&target.isAlive()&&!target.isRemoved()&&world.getEntity(target.getUUID())==target
                    &&(paid==null||paid.actor()==owner&&paid.level()==world&&paid.paidSource()
                        &&paid.lease().nativeCastIdentity()!=null)
                    &&(monarchLease==null||originalMonarchLease(owner,monarchLease)
                        &&(frostSource==null||PowerRuntime.ownsFrostState(owner,monarchLease,frostSource)
                            &&MonarchFrostState.ownsGuardian(owner,monarchLease,guardian)));
        }
        @Override public void close() {
            if(closed)return;closed=true;
            if(ATTACK.get()!=this){for(var active=ATTACK.get();active!=null;active=active.previous)active.closed=true;ATTACK.remove();return;}
            if(previous==null)ATTACK.remove();else ATTACK.set(previous);
        }
    }

    private static final class Hit implements Scope {
        final Hit previous;
        final Attack attack;
        final DungeonMobEntity target;
        final DamageSource source;
        final NativeGodQualification.Earned earned;
        final int depth;
        boolean closed,factored;
        Hit(Hit previous,Attack attack,DungeonMobEntity target,DamageSource source,NativeGodQualification.Earned earned) {
            this.previous=previous;this.attack=attack;this.target=target;this.source=source;this.earned=earned;
            depth=previous==null?1:previous.depth+1;
        }
        boolean current(DungeonMobEntity actual,DamageSource damage) {
            return !closed&&HIT.get()==this&&attack!=null&&earned!=null&&target==actual&&source==damage
                    &&attack.current()&&attack.target==target&&source.getEntity()==attack.owner
                    &&source.getDirectEntity()==attack.owner&&earned.current();
        }
        @Override public void close() {
            if(closed)return;closed=true;
            if(HIT.get()!=this){for(var active=HIT.get();active!=null;active=active.previous)active.closed=true;HIT.remove();return;}
            if(previous==null)HIT.remove();else HIT.set(previous);
        }
    }

    /** Called by the exact FamilyExecution hitExposure invocation, after its
     * original exposure, LOS, range, funding and native step checks. Returning
     * a scope is not payment and never executes a hit. */
    public static Scope paidHit(FamilyExecution source,Entity actor,Entity target,float maximum) {
        if(CALLER.getCallerClass()!=FamilyExecution.class||source==null||source.actor()!=actor
                ||!Float.isFinite(maximum)||maximum<=0||!source.paidSource()
                ||source.lease().nativeCastIdentity()==null)return NONE;
        return attack(actor,target,source,null,null,null,null,maximum);
    }

    /** Only the exact shared hit implementation may open this path, after its
     * original lease, target and damage checks. The retained lease must still
     * match its own positive completed native player receipt; a new lease,
     * remembered ability name or borrowed/unfinished cast is not funding. */
    public static Scope paidMonarchHit(LivingEntity owner,LivingEntity target,PowerEngine.StepLease lease,float maximum) {
        if(CALLER.getCallerClass()!=PowerTargets.class||!(owner instanceof ServerPlayer player)
                ||!Float.isFinite(maximum)||maximum<=0||!originalMonarchLease(player,lease))return NONE;
        return attack(owner,target,null,lease,null,null,null,maximum);
    }

    /** Frost's original guardian deliberately attributes damage as assistance,
     * so it does not pass through the generic hit operator. Keep that exact
     * original paid source and real guardian body rather than treating any
     * credited summon, tag, owner UUID or ordinary mob attack as permission. */
    public static Scope paidFrostGuardian(MonarchFrostState source,LivingEntity owner,LivingEntity guardian,
            LivingEntity target,PowerEngine.StepLease lease,float maximum) {
        if(CALLER.getCallerClass()!=MonarchFrostState.class||!(owner instanceof ServerPlayer player)
                ||source==null||!source.ownedBy(owner,lease)||!Float.isFinite(maximum)||maximum<=0
                ||!originalMonarchLease(player,lease)||!PowerRuntime.ownsFrostState(owner,lease,source)
                ||!MonarchFrostState.ownsGuardian(owner,lease,guardian))return NONE;
        return attack(owner,target,null,lease,source,guardian,null,maximum);
    }

    private static boolean originalMonarchLease(ServerPlayer owner,PowerEngine.StepLease lease) {
        if(!NativeGodQualification.physical(owner)||lease==null||lease.nativeCastIdentity()==null
                ||MonarchTechniques.requiredIdentity(lease.abilityId()).filter(MonarchAuthorityRules.IDENTITIES::contains).isEmpty())return false;
        var original=PowerCatalog.get().abilities().get(lease.abilityId());
        return original!=null&&original.steps().stream().anyMatch(step->step==lease.step())
                &&MonarchTechniques.canUse(owner,original)&&NativeCastCommits.paidPlayerLease(owner,lease);
    }

    /** Only Player.attack can open the ordinary melee path. The amount is
     * still calculated by native attack/weapon/critical/resistance handling. */
    public static Scope nativeMelee(Player owner,Entity target,DamageSource original,float amount) {
        return CALLER.getCallerClass()==Player.class&&original!=null&&original.getEntity()==owner
                &&original.getDirectEntity()==owner&&original.is(DamageTypes.PLAYER_ATTACK)
                &&Float.isFinite(amount)&&amount>0?attack(owner,target,null,null,null,null,original,amount):NONE;
    }

    private static Scope attack(Entity actor,Entity target,FamilyExecution paid,PowerEngine.StepLease monarchLease,
            MonarchFrostState frostSource,LivingEntity guardian,DamageSource originalMelee,float maximum) {
        if(!Alpha1Profile.monarchsDevelopment()||!(actor instanceof ServerPlayer owner)
                ||!(target instanceof DungeonMobEntity body)||!NativeGodQualification.physical(owner)
                ||body.level()!=owner.level()||!GodDominion.isDivine(body))return NONE;
        var previous=ATTACK.get();if(previous!=null&&previous.depth>=MAX_DEPTH)return NONE;
        var opened=new Attack(previous,owner,body,paid,monarchLease,frostSource,guardian,originalMelee,maximum);ATTACK.set(opened);
        if(!opened.current()){opened.close();return NONE;}return opened;
    }

    /** Exact donor hurt entry, before its refusal check. A denied/nested entry
     * still shadows any outer hit until finally, so no reentrant hurt can use
     * another call's already consumed attack scope. */
    public static Scope nativeHit(DungeonMobEntity target,DamageSource source,float amount) {
        if(CALLER.getCallerClass()!=DungeonMobEntity.class||!Alpha1Profile.monarchsDevelopment())return NONE;
        var previous=HIT.get();
        if(previous==null&&!GodDominion.isDivine(target))return NONE;
        if(previous!=null&&previous.depth>=MAX_DEPTH)throw new IllegalStateException("Native God hit recursion exceeded its bound");
        var attack=ATTACK.get();NativeGodQualification.Earned earned=null;
        if(previous==null&&attack!=null&&!attack.claimed&&attack.current()&&attack.target==target
                &&source!=null&&source.getEntity()==attack.owner&&source.getDirectEntity()==attack.owner
                &&Float.isFinite(amount)&&amount>0&&amount<=attack.maximum
                &&(attack.paid!=null||attack.monarchLease!=null||source==attack.originalMelee&&source.is(DamageTypes.PLAYER_ATTACK))) {
            attack.claimed=true;earned=NativeGodQualification.original(attack.owner).orElse(null);
        }
        var opened=new Hit(previous,attack,target,source,earned);HIT.set(opened);return opened;
    }

    /** Read-only permission inside the same genuine hurt. No credited summon,
     * detached UUID, public status observation or copied source can supply it. */
    public static boolean permitsWard(DungeonMobEntity target,DamageSource source) {
        var hit=HIT.get();return hit!=null&&hit.current(target,source);
    }

    /** Called only at the pinned donor factor boundary after original ward
     * resistance. Consume that one factor decision without producing an
     * amount, a percentage floor, a cap, healing or an extra damage call. */
    public static boolean preserveNativeWard(DungeonMobEntity target,DamageSource source,float damage,float warded) {
        if(CALLER.getCallerClass()!=GodDominion.class||!Float.isFinite(damage)||damage<=0
                ||!Float.isFinite(warded)||warded<0)return false;
        var hit=HIT.get();if(hit==null||hit.factored||!hit.current(target,source))return false;
        hit.factored=true;return true;
    }
}
