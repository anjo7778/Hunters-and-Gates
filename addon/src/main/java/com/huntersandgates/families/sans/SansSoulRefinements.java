package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.AbilityCooldowns;

/** Earned on-hit refinement and free targeting intent. Neither creates a cast or grants damage. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansSoulRefinements {
    private static final Set<String> SOUL=Set.of("sans_soul_impact","sans_soul_grip","sans_blue_soul","sans_soul_slam",
            "sans_soul_crush","sans_soul_immobilization","sans_gravity_reversal","sans_soul_dominion","sans_soul_drain","sans_soul_marionette");
    private static final Map<LivingEntity,Map<ServerPlayer,ArrayDeque<Long>>> STACKS=new WeakHashMap<>();
    private static final Map<LivingEntity,Long> LAST_STACK=new WeakHashMap<>();
    private record Mark(UUID target,long until,UUID session) {}
    private static final Map<ServerPlayer,Mark> MARKS=new WeakHashMap<>();
    private SansSoulRefinements() {}
    private static boolean qualified(ServerPlayer owner){return SansPassiveRules.qualified(owner,84,PowerMastery.MASTER)
            &&SansQualification.branchCertified(owner,SansBranchMastery.Branch.SOUL);}
    public static void outcome(LivingEntity actor,LivingEntity target,PowerEngine.StepLease lease){
        // Anonymous legacy controls have no canonical Soul ability and cannot earn this refinement.
        if(!(actor instanceof ServerPlayer p)||target==null||lease==null||lease.abilityId()==null||!SOUL.contains(lease.abilityId())||!lease.valid(p)
                ||!qualified(p)||!target.isAlive()||!NativeHunterAccess.isValidTarget(p,target))return;
        if(NativeCastCommits.paidPlayerLease(p,lease))stack(p,target,lease);
        else NativeCastCommits.afterCommit(p,lease,receipt->{
            if(receipt.paidAmount()>0&&!receipt.borrowed()&&receipt.eventId().equals(lease.nativeCastIdentity()))stack(p,target,lease);
        });
    }
    private static void stack(ServerPlayer owner,LivingEntity target,PowerEngine.StepLease lease){
        double range=SansQualification.godQualified(owner)?128:SansQualification.trueAuthority(owner)?96:SansQualification.newTranscendent(owner)?64:32;
        if(!qualified(owner)||!lease.valid(owner)||!target.isAlive()||target.level()!=owner.level()
                ||owner.distanceToSqr(target)>range*range
                ||!NativeHunterAccess.isValidTarget(owner,target)||!PowerCombat.hasLoadedLineOfSight(owner,target)
                ||STACKS.size()>=256&&!STACKS.containsKey(target))return;
        long now=owner.serverLevel().getGameTime();if(now-LAST_STACK.getOrDefault(target,Long.MIN_VALUE/2)<20)return;
        var owners=STACKS.computeIfAbsent(target,k->new WeakHashMap<>());
        if(owners.size()>=8&&!owners.containsKey(owner))return;
        var expiry=owners.computeIfAbsent(owner,k->new ArrayDeque<>());expiry.removeIf(t->t<=now);
        if(expiry.size()>=3)return;expiry.addLast(now+120);LAST_STACK.put(target,now);
    }
    public static int stacks(LivingEntity target){
        var owners=STACKS.get(target);if(owners==null)return 0;long now=target.level().getGameTime();
        owners.entrySet().removeIf(entry->{entry.getValue().removeIf(t->t<=now);
            return entry.getValue().isEmpty()||!qualified(entry.getKey())||entry.getKey().level()!=target.level();});
        if(owners.isEmpty()){STACKS.remove(target);return 0;}
        return owners.values().stream().mapToInt(ArrayDeque::size).max().orElse(0);
    }
    public static double resistance(LivingEntity target,double nativeResistance){
        if(!Double.isFinite(nativeResistance)||nativeResistance<=0||nativeResistance>=1)return nativeResistance;
        return nativeResistance*(1-.05*stacks(target));
    }
    public static boolean cleanse(LivingEntity target){LAST_STACK.remove(target);return STACKS.remove(target)!=null;}
    private static boolean authorityIntent(ServerPlayer owner){
        return owner!=null&&SansPassiveRules.awakened(owner)&&JudgmentAuthorityProgress.partialQualified(owner);
    }
    private static double condemnRange(ServerPlayer owner){
        return SansQualification.godQualified(owner)?512:SansQualification.trueAuthority(owner)?256:64;
    }
    public static LivingEntity priority(ServerPlayer owner){
        var mark=MARKS.get(owner);if(mark==null)return null;
        var entity=owner.serverLevel().getEntity(mark.target());double range=condemnRange(owner);
        if(!authorityIntent(owner)||mark.until()<=owner.serverLevel().getGameTime()||!PowerCombat.isCurrentSession(owner,mark.session())
                ||!(entity instanceof LivingEntity target)||!NativeHunterAccess.isValidTarget(owner,target)||owner.distanceToSqr(target)>range*range
                ||!SansBlasterProfiles.observed(owner,target,range)){MARKS.remove(owner);return null;}
        return (LivingEntity)entity;
    }
    public static boolean condemn(ServerPlayer owner){
        if(!authorityIntent(owner)||AbilityCooldowns.isOnCooldown(owner,HuntersGates.ID,"sans_condemn"))return false;
        var target=SansBlasterProfiles.aimed(owner,condemnRange(owner));if(target==null)return false;
        MARKS.put(owner,new Mark(target.getUUID(),owner.serverLevel().getGameTime()+300,PowerCombat.castSession(owner)));
        AbilityCooldowns.set(owner,HuntersGates.ID,"sans_condemn",40);return true;
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        if(event.getServer().getTickCount()%10!=0)return;
        for(var target:List.copyOf(STACKS.keySet())) {
            int count=target.isAlive()?stacks(target):0;if(count==0){STACKS.remove(target);continue;}
            if(target.level() instanceof net.minecraft.server.level.ServerLevel level)
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,target.getX(),target.getEyeY()+.25,target.getZ(),count,.15,.05,.15,0);
        }
        for(var owner:List.copyOf(MARKS.keySet())){var target=priority(owner);if(target!=null)
            owner.serverLevel().sendParticles(ParticleTypes.END_ROD,target.getX(),target.getEyeY()+.6,target.getZ(),2,.12,.1,.12,0);}
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("huntersans").then(Commands.literal("condemn").executes(c->{
            boolean changed=condemn(c.getSource().getPlayerOrException());
            if(changed)c.getSource().sendSuccess(()->Component.literal("Marked one observed hostile as a 15-second priority for your authorized sources."),false);
            else c.getSource().sendFailure(Component.literal("Condemn requires earned Partial Judgment Authority, a visible hostile within 64 blocks (256 with Complete Authority), and its two-second reassignment interval."));return changed?1:0;
        })));
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){STACKS.clear();LAST_STACK.clear();MARKS.clear();}
}
