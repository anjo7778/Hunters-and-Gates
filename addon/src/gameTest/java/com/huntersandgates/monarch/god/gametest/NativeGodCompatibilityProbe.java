package com.huntersandgates.monarch.god.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchFrostState;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.monarch.god.NativeGodCombat;
import com.huntersandgates.monarch.god.NativeGodQualification;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import fr.saruki.slrdungeons.entity.boss.DungeonBossEntity;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import fr.saruki.slrdungeons.dungeon.DivineAltars;
import fr.saruki.slrdungeons.progress.GodDominion;
import fr.saruki.slrdungeons.progress.MonarchIdentity;
import fr.saruki.slrdungeons.config.SlrGameRules;
import fr.saruki.slrdungeons.util.SlrWorlds;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Test-module observer for a real returned Divine owner and a separately
 * acquired, live donor GOD encounter. This helper supplies no actor, boss,
 * qualification, attack, payment, altar window or survival resource. A private
 * Monarch trial alone cannot satisfy this donor combat qualification.
 *
 * The harness must first call rejectPublicScopes, then perform real native
 * inputs while this observer is open, and finally require the routes it claims
 * through assertQualified. Optional paid-lease rejection requires the actual
 * retained lease, never a copy or an invented receipt. */
public final class NativeGodCompatibilityProbe implements AutoCloseable {
    public enum Route { NATIVE_MELEE, PAID_MANIFESTATION_MELEE, PAID_MONARCH, FROST_GUARDIAN, PAID_JUDGMENT }
    public record Observation(int hits,double damage) {}
    private record Pending(LivingDamageEvent.Pre original,Route route,float warded,PowerEngine.StepLease manifestation) {}
    private static final StackWalker STACK=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private final GameTestHelper helper;
    private final ServerPlayer owner;
    private final DungeonMobEntity target;
    private final ServerLevel level;
    private final UUID session;
    private final Map<DamageSource,Pending> pending=new IdentityHashMap<>();
    private final Map<Route,Observation> observed=new EnumMap<>(Route.class);
    private final Consumer<LivingDamageEvent.Pre> before=this::beforeWard;
    private final Consumer<LivingDamageEvent.Pre> after=this::afterWard;
    private final Consumer<LivingDamageEvent.Post> damage=this::damaged;
    private boolean closed,publicRejected,paidLeaseRejected;

    public NativeGodCompatibilityProbe(GameTestHelper helper,ServerPlayer owner,DungeonMobEntity target) {
        this.helper=helper;this.owner=owner;this.target=target;level=owner.serverLevel();session=PowerCombat.castSession(owner);
        helper.assertTrue(owner.server instanceof GameTestServer&&!owner.server.isPublished(),
                "Native God qualification requires its isolated actual GameTest server");
        ready();
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL,false,LivingDamageEvent.Pre.class,before);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Pre.class,after);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,damage);
    }

    private void ready() {
        var melee=owner.damageSources().playerAttack(owner);
        helper.assertTrue(!closed&&NativeGodQualification.earned(owner)&&owner.serverLevel()==level
                        &&PowerCombat.isCurrentSession(owner,session)&&target.level()==level
                        &&target.isAlive()&&!target.isRemoved()&&level.getEntity(target.getUUID())==target
                        &&GodDominion.isDivine(target)&&SlrWorlds.inADungeon(target)
                        &&level.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE)
                        &&!MonarchIdentity.complete(owner)&&!DivineAltars.isOpen(target)&&!GodDominion.wieldsDivineBlade(melee),
                "The same original returned Divine actor faces a real protected donor GOD body, without a native Shadow, Blade or altar exception");
    }

    /** Even the genuinely earned owner cannot lend its qualification to raw
     * damage by externally opening a public scope or asking for a ward factor. */
    public void rejectPublicScopes() {
        ready();
        DamageSource melee=owner.damageSources().playerAttack(owner);
        float original=target.getHealth()+target.getAbsorptionAmount();
        try(var attack=NativeGodCombat.nativeMelee(owner,target,melee,1);
                var hit=NativeGodCombat.nativeHit(target,melee,1)) {
            helper.assertTrue(!NativeGodCombat.permitsWard(target,melee)
                            &&!NativeGodCombat.preserveNativeWard(target,melee,1,1)
                            &&GodDominion.refuses(target,melee),
                    "External calls cannot impersonate the original Player.attack, donor hurt or donor factor boundary");
            helper.assertTrue(!NativeHunterAccess.hurt(owner,target,1)
                            &&target.getHealth()+target.getAbsorptionAmount()==original&&pending.isEmpty()&&observed.isEmpty(),
                    "Actual raw attributed native damage remains refused before any damage callback, even for an earned Divine owner");
        }
        helper.assertTrue(!NativeGodCombat.permitsWard(target,melee)&&GodDominion.refuses(target,melee),
                "Closing externally requested scopes leaves native God protection intact");
        publicRejected=true;
    }

    /** The actual retained positive paid lease still cannot be replayed from
     * this unrelated helper to authorize a raw hit. No fake lease is accepted. */
    public void rejectPublicPaidLease(PowerEngine.StepLease originalLease) {
        ready();
        helper.assertTrue(publicRejected&&NativeCastCommits.paidPlayerLease(owner,originalLease),
                "The negative replay must use an original current positive player payment");
        helper.assertTrue(PowerRuntime.paidMonarchManifestationLease(owner,originalLease.abilityId())==null,
                "Public diagnostics cannot retrieve an active effect lease");
        float original=target.getHealth()+target.getAbsorptionAmount();
        var melee=owner.damageSources().playerAttack(owner);
        var counts=Map.copyOf(observed);
        try(var scope=NativeGodCombat.paidMonarchHit(owner,target,originalLease,1)) {
            helper.assertTrue(!NativeHunterAccess.hurt(owner,target,1)&&!NativeGodCombat.permitsWard(target,melee)
                            &&GodDominion.refuses(target,melee)&&target.getHealth()+target.getAbsorptionAmount()==original
                            &&counts.equals(observed),
                    "A retained paid lease cannot be borrowed outside its transformed original shared hit method");
        }
        paidLeaseRejected=true;
    }

    private boolean match(DamageSource source,net.minecraft.world.entity.LivingEntity body) {
        return !closed&&body==target&&source.getEntity()==owner&&source.getDirectEntity()==owner;
    }

    private Route route() {
        // Read-only call-stack observation classifies the actual production
        // input; it creates no source, receipt, ward permission or hit.
        return STACK.walk(frames->frames.map(frame->{
            var source=frame.getDeclaringClass();var method=frame.getMethodName();
            if(source==MonarchFrostState.class&&method.equals("tick"))return Route.FROST_GUARDIAN;
            if(source==PowerTargets.class&&method.equals("hit"))return Route.PAID_MONARCH;
            if(source==FamilyExecution.class&&method.equals("hitExposure"))return Route.PAID_JUDGMENT;
            if(source==Player.class&&method.equals("attack"))return paidIronManifestation()==null?Route.NATIVE_MELEE:Route.PAID_MANIFESTATION_MELEE;
            return null;
        }).filter(java.util.Objects::nonNull).findFirst().orElse(null));
    }

    /** Iron's actual paid manifestation strengthens the existing native
     * attack; it is not a PowerTargets hit or a borrowed reflected source. */
    private PowerEngine.StepLease paidIronManifestation() {
        return originalPaidManifestation(MonarchTechniques.IRON_MANIFESTATION);
    }

    /** Test-module read of an already installed source, never a production
     * capability getter, constructor, native payment or scope installation. */
    public PowerEngine.StepLease originalPaidManifestation(String ability) {
        helper.assertTrue(owner.server instanceof GameTestServer&&!owner.server.isPublished(),
                "Private original source observation belongs only to this isolated native component");
        if(!PowerRuntime.activeTechniques(owner,com.huntersandgates.platform.PowerCatalog.Operator.TRANSFORMATION).contains(ability))return null;
        try{
            var active=PowerRuntime.class.getDeclaredField("ACTIVE");active.setAccessible(true);
            var states=((Map<?,?>)active.get(null)).get(owner);if(!(states instanceof java.util.List<?> original))return null;
            for(var state:original){
                var field=state.getClass().getDeclaredField("lease");field.setAccessible(true);
                if(field.get(state) instanceof PowerEngine.StepLease lease&&lease.abilityId().equals(ability)
                        &&lease.step().type()==com.huntersandgates.platform.PowerCatalog.Operator.TRANSFORMATION
                        &&PowerRuntime.ownsPaidMonarchLease(owner,lease)&&NativeCastCommits.paidPlayerLease(owner,lease))return lease;
            }
            return null;
        }catch(ReflectiveOperationException unavailable){throw new AssertionError("Original paid source observation unavailable",unavailable);}
    }

    private void beforeWard(LivingDamageEvent.Pre event) {
        if(!match(event.getSource(),event.getEntity()))return;
        ready();var source=event.getSource();var route=route();float amount=event.getNewDamage();
        helper.assertTrue(publicRejected&&route!=null&&pending.size()<16&&Float.isFinite(amount)&&amount>0
                        &&!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)&&NativeGodCombat.permitsWard(target,source),
                "Every observed hit must enter through its exact genuine native source while the protected donor hurt is active");
        float resistance=target instanceof DungeonBossEntity boss?boss.wardAfterArmour(source):1;
        float warded=(float)((double)amount*(double)resistance);
        helper.assertTrue(Float.isFinite(warded)&&warded>=0&&!pending.containsKey(source),
                "The original native ward is finite and a source cannot borrow another in-flight hit");
        var manifestation=route==Route.PAID_MANIFESTATION_MELEE?paidIronManifestation():null;
        helper.assertTrue(route!=Route.PAID_MANIFESTATION_MELEE||manifestation!=null,
                "A manifested native melee observation retains the exact original positive paid source");
        pending.put(source,new Pending(event,route,warded,manifestation));
    }

    private void afterWard(LivingDamageEvent.Pre event) {
        if(!match(event.getSource(),event.getEntity()))return;
        var captured=pending.get(event.getSource());
        // Pinned GodDominion.onGodPre runs at LOW. A NORMAL/LOWEST observer
        // straddles that original call without changing any event amount.
        helper.assertTrue(captured!=null&&captured.original()==event&&NativeGodCombat.permitsWard(target,event.getSource())
                        &&Float.isFinite(event.getNewDamage())&&event.getNewDamage()>=0
                        &&event.getNewDamage()<=captured.warded()+Math.ulp(captured.warded()),
                "The earned route retains native post-armour ward resistance and adds no percentage-of-health damage floor");
    }

    private void damaged(LivingDamageEvent.Post event) {
        if(!match(event.getSource(),event.getEntity()))return;
        var captured=pending.remove(event.getSource());
        helper.assertTrue(captured!=null&&(target.isDeadOrDying()||NativeGodCombat.permitsWard(target,event.getSource()))
                        &&Float.isFinite(event.getNewDamage())&&event.getNewDamage()>=0
                        &&event.getNewDamage()<=captured.warded()+Math.ulp(captured.warded()),
                "Actual native damage remains inside the original hit and its unchanged warded amount");
        helper.assertTrue(captured.manifestation()==null||paidIronManifestation()==captured.manifestation(),
                "The same original paid Iron manifestation survives this native attack's actual damage boundary");
        if(event.getNewDamage()<=0)return;
        var previous=observed.getOrDefault(captured.route(),new Observation(0,0));
        observed.put(captured.route(),new Observation(previous.hits()+1,previous.damage()+event.getNewDamage()));
    }

    /** No route is qualified merely because the helper loaded or an unrelated
     * route hit. Paid shared coverage additionally proves real-lease replay is
     * refused. Generic summon AI is outside this deliberately exact scope. */
    public Map<Route,Observation> assertQualified(Set<Route> required) {
        helper.assertTrue(!closed&&publicRejected&&!required.isEmpty()&&pending.isEmpty(),
                "An actual bounded donor qualification must complete its explicit negatives and damage observations");
        for(var route:required){
            var count=observed.get(route);
            helper.assertTrue(count!=null&&count.hits()>0&&count.damage()>0
                            &&(route!=Route.PAID_MONARCH&&route!=Route.PAID_MANIFESTATION_MELEE||paidLeaseRejected),
                    "Real protected donor GOD damage is required for the claimed route: "+route);
        }
        var melee=owner.damageSources().playerAttack(owner);
        helper.assertTrue(!NativeGodCombat.permitsWard(target,melee),"No permission survives the original synchronous native hit");
        return Map.copyOf(observed);
    }

    /** Read-only input-driver observation; assertQualified remains mandatory. */
    public Map<Route,Observation> observations() { return Map.copyOf(observed); }

    @Override public void close() {
        if(closed)return;closed=true;NeoForge.EVENT_BUS.unregister(before);NeoForge.EVENT_BUS.unregister(after);
        NeoForge.EVENT_BUS.unregister(damage);pending.clear();
    }
}
