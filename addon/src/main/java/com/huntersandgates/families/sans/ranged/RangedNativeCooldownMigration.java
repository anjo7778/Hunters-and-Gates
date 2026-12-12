package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.mixin.RangedAbilityCooldownKeyAccess;
import com.huntersandgates.mixin.RangedCooldownPrefixAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.NativeCastCommits;
import java.util.EnumMap;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.util.CooldownManager;

/** Migration helper only. The actual actor migration owner must first archive
 * original history, restore custody and block active legacy routes. This helper
 * cannot grant learning, stage, resources, a cast or migration completion.
 * Original alias clocks remain intact. Only an existing canonical native clock
 * may be extended to the conservative group deadline, through native setters.
 * Unwired/unqualified until the separate ranged branch's native migration tests. */
final class RangedNativeCooldownMigration {
    private record Clock(long expiry,boolean fullDuration) {}
    private RangedNativeCooldownMigration() {}
    private static Clock read(ServerPlayer owner,String root,long now){
        String nativeKey=RangedAbilityCooldownKeyAccess.nativeKey(HuntersGates.ID,root);
        String expiry=RangedCooldownPrefixAccess.expiryPrefix()+nativeKey;
        String full=RangedCooldownPrefixAccess.fullDurationPrefix()+nativeKey;
        var raw=owner.getPersistentData();
        if(raw.contains(expiry)&&!raw.contains(expiry,Tag.TAG_LONG)
                ||raw.contains(full)&&(!raw.contains(full,Tag.TAG_BYTE)||raw.getByte(full)<0||raw.getByte(full)>1))
            throw new IllegalStateException("Malformed native cooldown retained; migration must quarantine");
        long deadline=raw.contains(expiry)?raw.getLong(expiry):0;
        if(deadline<0||deadline>now&&deadline-now>Integer.MAX_VALUE)
            throw new IllegalStateException("Unrepresentable native cooldown retained; migration must quarantine");
        return new Clock(deadline,deadline>now&&raw.getBoolean(full));
    }
    private static long nativeNow(ServerPlayer owner){
        if(owner==null||owner.getServer()==null||!owner.getServer().isSameThread()||!owner.isAlive()
                ||owner.isRemoved()||owner.isSpectator()||!PowerCombat.eligible(owner,PowerFamily.SANS))
            throw new IllegalArgumentException("Actual native Sans owner on its server thread required");
        // Native creative queries/setters can clear clocks. Defer migration;
        // returning zero here could mark it ready and leave canonical clocks
        // empty when the owner later returns to survival with old aliases live.
        if(owner.getAbilities().instabuild)
            throw new IllegalStateException("Keep actor migration pending until native paid survival context is available");
        long now=owner.level().getGameTime();
        if(now<0||now>Long.MAX_VALUE-Integer.MAX_VALUE)
            throw new IllegalStateException("Unrepresentable original native clock");
        return now;
    }
    /** Future ranged native admission must query the complete merged group on
     * every cast, including requests through old learned aliases. This is a
     * read-only veto proposal, never native cast/payment authorization. */
    static int currentGroupRemaining(ServerPlayer owner,String legacyRoot){
        long now=nativeNow(owner);
        if(RangedUtilityRules.mode(legacyRoot).isPresent()){
            var current=RangedCurrentRoutes.route(com.huntersandgates.policy.PowerPolicyServer.sansRangedVersion(owner.server),legacyRoot).orElse(null);
            if(current==null||current.utility()==null||!RangedJobTrial.adopted(owner))throw new IllegalArgumentException("New utility requires the original adopted owner");
            return Math.toIntExact(Math.max(0,read(owner,current.canonicalRoot(),now).expiry-now));
        }
        var destination=RangedLegacyRoutes.route(legacyRoot).orElseThrow(()->new IllegalArgumentException("Unknown ranged root")).destination();
        if(!destination.castRequest())throw new IllegalArgumentException("Archived/passive roots cannot request a merged cast");
        long until=read(owner,destination.canonicalRoot,now).expiry;
        for(String root:RangedLegacyRoutes.legacyIds())if(RangedLegacyRoutes.route(root).orElseThrow().destination()==destination)
            until=Math.max(until,read(owner,root,now).expiry);
        return Math.toIntExact(Math.max(0,until-now));
    }
    /** Must be called by the future private ranged native commit path before
     * publishing commit callbacks. Only an actual completed native player
     * receipt can extend the group's canonical clock; no caller ticks/paid
     * flags, fabricated receipts or independent timer are accepted. Unwired. */
    static int preserveCommittedAlias(ServerPlayer owner,NativeCastCommits.Receipt receipt){
        if(owner==null||receipt==null)return 0;
        long now=nativeNow(owner);
        if(receipt.level()!=owner.level()||!receipt.actorId().equals(owner.getUUID())
                ||!PowerCombat.isCurrentSession(owner,receipt.castSession())||receipt.borrowed()
                ||receipt.paymentKind()!=NativeCastCommits.PaymentKind.PLAYER_MANA||receipt.paidAmount()<1
                ||!receipt.ability().family().equals("sans")
                ||com.huntersandgates.platform.PowerCatalog.get().abilities().get(receipt.abilityId())!=receipt.ability())return 0;
        if(RangedUtilityRules.mode(receipt.abilityId()).isPresent()){
            if(!RangedJobTrial.adopted(owner)||receipt.tick()!=now)return 0;
            if(read(owner,receipt.abilityId(),now).expiry<=now)throw new IllegalStateException("Actual committed native utility clock missing");
            return 0; // No aliases or historical migration writes for new roots.
        }
        var route=RangedLegacyRoutes.route(receipt.abilityId()).orElse(null);
        if(route==null||!route.destination().castRequest()||receipt.tick()!=now)return 0;
        if(read(owner,receipt.abilityId(),now).expiry<=now)
            throw new IllegalStateException("Actual committed native alias clock missing; retain original state and deny further admission");
        return preserveGroupDeadlines(owner);
    }
    static int preserveGroupDeadlines(ServerPlayer owner){
        return preserveAt(owner,nativeNow(owner));
    }
    /** The archive/custody owner holds admission closed while migrating clocks.
     * This separate entry cannot be used to cast through a retiring family. */
    static int preservePausedGroupDeadlines(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread()||!owner.isAlive()||owner.isRemoved()||owner.isSpectator()
                ||owner.getAbilities().instabuild||owner.server.getPlayerList().getPlayer(owner.getUUID())!=owner
                ||owner.serverLevel().getEntity(owner.getUUID())!=owner
                ||!RangedJobTrial.custodyEligible(owner)
                ||!com.huntersandgates.policy.PowerPolicyServer.healthy(owner.server)
                ||com.huntersandgates.policy.PowerPolicyServer.sansRangedVersion(owner.server)!=1
                ||PowerCombat.familyAdmissionOpen(owner,PowerFamily.SANS))
            throw new IllegalStateException("Original native paused migration owner required");
        long now=owner.level().getGameTime();
        if(now<0||now>Long.MAX_VALUE-Integer.MAX_VALUE)throw new IllegalStateException("Unrepresentable original native clock");
        return preserveAt(owner,now);
    }
    private static int preserveAt(ServerPlayer owner,long now){
        var original=new EnumMap<RangedLegacyRoutes.Destination,Clock>(RangedLegacyRoutes.Destination.class);
        var target=new EnumMap<RangedLegacyRoutes.Destination,Clock>(RangedLegacyRoutes.Destination.class);
        for(var destination:RangedLegacyRoutes.Destination.values())if(destination.castRequest()){
            var clock=read(owner,destination.canonicalRoot,now);original.put(destination,clock);target.put(destination,clock);
        }
        // Validate ALL relevant original clocks before making any native write.
        for(String root:RangedLegacyRoutes.legacyIds()){
            var route=RangedLegacyRoutes.route(root).orElseThrow();var destination=route.destination();
            if(!destination.castRequest())continue;
            var clock=read(owner,root,now);var prior=target.get(destination);
            target.put(destination,new Clock(Math.max(prior.expiry,clock.expiry),prior.fullDuration||clock.fullDuration));
        }
        int writes=0;
        for(var entry:target.entrySet()){
            var destination=entry.getKey();var clock=entry.getValue();var before=original.get(destination);
            // A shorter active alias can carry the native full-duration flag.
            // Preserve it even when the canonical clock already ends later;
            // keeping the deadline alone would discard native reduction rules.
            if(clock.expiry<=now||clock.expiry<=before.expiry&&(!clock.fullDuration||before.fullDuration))continue;
            int remaining=Math.toIntExact(clock.expiry-now);
            if(clock.fullDuration)CooldownManager.setFullDuration(owner,
                    RangedAbilityCooldownKeyAccess.nativeKey(HuntersGates.ID,destination.canonicalRoot),remaining);
            else AbilityCooldowns.set(owner,HuntersGates.ID,destination.canonicalRoot,remaining);
            // Same server-thread native clock; no refund or shortening is legal.
            if(AbilityCooldowns.remainingTicks(owner,HuntersGates.ID,destination.canonicalRoot)!=remaining)
                throw new IllegalStateException("Native cooldown transfer changed; migration must remain pending");
            if(clock.fullDuration&&!read(owner,destination.canonicalRoot,now).fullDuration)
                throw new IllegalStateException("Native full-duration flag transfer changed; migration must remain pending");
            writes++;
        }
        return writes;
    }
}
