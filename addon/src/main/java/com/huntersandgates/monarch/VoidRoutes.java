package com.huntersandgates.monarch;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.EpicFightGuardBridge;
import com.huntersandgates.integration.ParCoolTraversalBridge;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.society.NativeMonarchState.Waypoint;
import com.huntersandgates.society.SocietyPowerAccess;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;

/** Paid owned routes. Locations grant no chunk load, native Shadow anchor or dungeon escape permission. */
public final class VoidRoutes {
    private record PlayerSnapshot(CompoundTag original,MonarchRouteState state) {}
    private VoidRoutes() {}

    private static Optional<PlayerSnapshot> snapshot(ServerPlayer player){
        if(!player.hasData(PowerProfiles.MONARCH_ROUTES))return Optional.of(new PlayerSnapshot(null,MonarchRouteState.empty(player.getUUID())));
        var tag=player.getData(PowerProfiles.MONARCH_ROUTES);
        try{
            var state=MonarchRouteState.decode(tag);
            return state.owner().equals(player.getUUID())?Optional.of(new PlayerSnapshot(tag.copy(),state)):Optional.empty();
        }catch(RuntimeException malformed){return Optional.empty();} // Preserve the unreadable original attachment.
    }

    private static boolean current(ServerPlayer player,PlayerSnapshot expected){
        return expected.original()==null?!player.hasData(PowerProfiles.MONARCH_ROUTES)
                :player.hasData(PowerProfiles.MONARCH_ROUTES)&&expected.original().equals(player.getData(PowerProfiles.MONARCH_ROUTES));
    }

    private static boolean ready(LivingEntity actor,PowerEngine.StepLease lease){
        if(actor==null||lease==null||!MonarchTechniques.VOID_ROUTE.equals(lease.abilityId())
                ||lease.step().type()!=PowerCatalog.Operator.ANCHOR||!lease.valid(actor)
                ||!(actor.level() instanceof ServerLevel level)||restricted(level)
                ||actor.isPassenger()||actor.isVehicle()||PowerOperations.externalMotionBlocked(actor)
                ||com.huntersandgates.tournament.TournamentSuppression.limited(actor))return false;
        return !(actor instanceof ServerPlayer player)||!player.isSleeping()&&!player.isUsingItem()
                &&!EpicFightGuardBridge.isActionLocked(player)&&!ParCoolTraversalBridge.isActionLocked(player)
                &&!com.huntersandgates.mixin.SansShadowExchangeAccess.restricted(player);
    }

    public static boolean activate(LivingEntity actor,PowerEngine.StepLease lease){
        if(!ready(actor,lease))return false;
        if(actor instanceof ServerPlayer player)return player(player,lease);
        return actor instanceof HunterEntity hunter&&ModList.get().isLoaded("hunter_society")&&npc(hunter,lease);
    }

    private static boolean player(ServerPlayer player,PowerEngine.StepLease lease){
        var read=snapshot(player);if(read.isEmpty())return false;
        var before=read.get();
        var point=before.state().waypoints().stream().filter(p->p.slot()==before.state().selected()).findFirst();
        if(player.isShiftKeyDown()||point.isEmpty()){
            if(!standable(player,player.serverLevel(),player.position()))return false;
            var placed=point(player,before.state().selected());
            if(point.filter(p->samePoint(p,placed)).isPresent()||before.state().revision()==Long.MAX_VALUE)return false;
            var next=before.state().place(placed);
            return NativeCastCommits.afterCommit(player,lease,receipt->{
                if(paid(player,lease,receipt)&&ready(player,lease)&&current(player,before)&&samePoint(placed,point(player,placed.slot()))
                        &&standable(player,player.serverLevel(),player.position())){
                    player.setData(PowerProfiles.MONARCH_ROUTES,next.encode());show(player,player.position());
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal("Void route "+(placed.slot()+1)+" recorded."),true);
                }
            });
        }
        var target=point.get();var destination=destination(player,target);
        if(!travelReady(player,lease,target,destination))return false;
        return NativeCastCommits.afterCommit(player,lease,receipt->{
            if(!paid(player,lease,receipt)||!current(player,before)||!travelReady(player,lease,target,destination))return;
            Vec3 from=player.position(),to=position(target);
            if(destination==player.serverLevel())PowerTargets.safeTeleport(player,to,lease);
            else {
                // Only already visited, owned and loaded locations; no native Shadow permissions are copied.
                show(player,from);player.teleportTo(destination,to.x,to.y,to.z,player.getYRot(),player.getXRot());
                if(player.serverLevel()==destination&&player.position().distanceToSqr(to)<.01){
                    player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;show(player,to);
                }
            }
        });
    }

    private static boolean npc(HunterEntity hunter,PowerEngine.StepLease lease){
        var read=com.huntersandgates.society.NativeSocietyMonarchAccess.voidRoutes(hunter);
        if(read.isEmpty())return false;
        var before=read.get();var target=hunter.getTarget();
        var usable=target!=null&&SocietyPowerAccess.mayAdvance(hunter)?before.waypoints().stream()
                .filter(p->p.dimension().equals(hunter.level().dimension().location().toString()))
                .filter(p->position(p).distanceToSqr(target.position())+4<hunter.distanceToSqr(target))
                .filter(p->travelReady(hunter,lease,p,(ServerLevel)hunter.level()))
                .min(Comparator.comparingDouble(p->position(p).distanceToSqr(target.position()))):Optional.<Waypoint>empty();
        if(usable.isPresent()){
            var at=usable.get();
            return NativeCastCommits.afterCommit(hunter,lease,receipt->{
                if(!paid(hunter,lease,receipt)||!ready(hunter,lease)||!SocietyPowerAccess.mayAdvance(hunter)
                        ||hunter.getTarget()!=target||!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(hunter,target)
                        ||position(at).distanceToSqr(target.position())+4>=hunter.distanceToSqr(target))return;
                var current=com.huntersandgates.society.NativeSocietyMonarchAccess.voidRoutes(hunter);
                if(current.isPresent()&&current.get().revision()==before.revision()&&current.get().waypoints().contains(at)
                        &&travelReady(hunter,lease,at,(ServerLevel)hunter.level()))PowerTargets.safeTeleport(hunter,position(at),lease);
            });
        }
        if(!standable(hunter,(ServerLevel)hunter.level(),hunter.position())||before.waypoints().stream().anyMatch(p->
                p.dimension().equals(hunter.level().dimension().location().toString())&&position(p).distanceToSqr(hunter.position())<9))return false;
        int capacity=MonarchResearch.has(hunter,MonarchResearch.VOID_FOLD)?4:2;
        int slot=0;while(slot<capacity){final int candidate=slot;if(before.waypoints().stream().noneMatch(p->p.slot()==candidate))break;slot++;}
        if(slot==capacity)slot=before.waypoints().stream().filter(p->p.slot()<capacity)
                .min(Comparator.comparingLong(Waypoint::recordedTick)).orElseThrow().slot();
        var placed=point(hunter,slot);var next=new ArrayList<>(before.waypoints());next.removeIf(p->p.slot()==placed.slot());next.add(placed);
        return NativeCastCommits.afterCommit(hunter,lease,receipt->{
            if(paid(hunter,lease,receipt)&&ready(hunter,lease)&&samePoint(placed,point(hunter,placed.slot()))
                    &&standable(hunter,(ServerLevel)hunter.level(),hunter.position())
                    &&com.huntersandgates.society.NativeSocietyMonarchAccess.updateVoidRoutes(hunter,before,next))show(hunter,hunter.position());
        });
    }

    private static boolean travelReady(LivingEntity actor,PowerEngine.StepLease lease,Waypoint point,ServerLevel destination){
        if(!ready(actor,lease)||destination==null||restricted(destination)||!standable(actor,destination,position(point)))return false;
        if(actor.level()==destination){
            double distance=actor.position().distanceToSqr(position(point));
            double range=lease.step().number("range",48);
            return distance>=4&&distance<=range*range
                    &&!com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,actor,position(point),lease);
        }
        // Cross-level travel is an earned refinement and never moves a Society presence out of its owner world.
        return actor instanceof ServerPlayer player&&MonarchResearch.has(player,MonarchResearch.VOID_FOLD)
                &&com.huntersandgates.integration.NativeHunterAccess.level(player)>=150
                &&!com.huntersandgates.families.sans.SansSpatialFields.blocksTeleport(actor,actor,actor.position(),lease)
                &&!com.huntersandgates.families.sans.SansSpatialFields.interdictedDestination(destination,position(point));
    }

    private static boolean restricted(ServerLevel level){
        String path=level.dimension().location().getPath();
        return level.dimension().equals(com.huntersandgates.families.sans.JudgmentHall.DIMENSION)
                ||com.huntersandgates.endgame.PrivateSanctuary.isSanctuary(level)
                ||path.contains("dungeon")||path.contains("castle");
    }
    private static boolean standable(LivingEntity actor,ServerLevel level,Vec3 at){
        var feet=BlockPos.containing(at);var body=actor.getBoundingBox().move(at.subtract(actor.position()));
        return level.getWorldBorder().isWithinBounds(body)&&feet.getY()>level.getMinBuildHeight()+1&&feet.getY()<level.getMaxBuildHeight()-2
                &&level.hasChunkAt(feet.below())&&PowerCombat.isLoadedAndUnobstructed(level,actor,body)
                &&!level.containsAnyLiquid(body)&&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)
                &&level.getEntitiesOfClass(LivingEntity.class,body,e->e!=actor&&e.isAlive()).isEmpty();
    }
    private static ServerLevel destination(LivingEntity actor,Waypoint point){
        return actor.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(point.dimension())));
    }
    private static Waypoint point(LivingEntity actor,int slot){return new Waypoint(slot,actor.level().dimension().location().toString(),
            actor.getX(),actor.getY(),actor.getZ(),actor.level().getGameTime());}
    private static Vec3 position(Waypoint point){return new Vec3(point.x(),point.y(),point.z());}
    private static boolean samePoint(Waypoint a,Waypoint b){return a.dimension().equals(b.dimension())&&position(a).distanceToSqr(position(b))<.01;}
    private static boolean paid(LivingEntity actor,PowerEngine.StepLease lease,NativeCastCommits.Receipt receipt){
        return receipt.actorId().equals(actor.getUUID())&&receipt.level()==actor.level()&&receipt.abilityId().equals(lease.abilityId())
                &&receipt.eventId().equals(lease.nativeCastIdentity())&&receipt.paidAmount()>0&&!receipt.borrowed()
                &&receipt.tick()==actor.level().getGameTime()&&lease.valid(actor);
    }
    private static void show(LivingEntity actor,Vec3 at){PowerEffectEntity.spawn(actor,MonarchTechniques.VOID_ROUTE,
            PowerEffectEntity.PORTAL,at,at.add(0,2,0),1.2f,30);}

    public static boolean select(ServerPlayer player,int slot){
        if(slot<0||slot>=4||!player.server.isSameThread()||MonarchNativeAccess.identity(player).filter("void"::equals).isEmpty())return false;
        var read=snapshot(player);if(read.isEmpty())return false;
        try{var next=read.get().state().select(slot);if(!current(player,read.get()))return false;
            player.setData(PowerProfiles.MONARCH_ROUTES,next.encode());return true;}
        catch(RuntimeException exhausted){return false;}
    }
    public static List<String> describe(ServerPlayer player){
        if(MonarchNativeAccess.identity(player).filter("void"::equals).isEmpty())return List.of("Sovereign routes require the earned Void Monarch identity.");
        var read=snapshot(player);if(read.isEmpty())return List.of("Saved routes are unreadable and preserved; route changes are paused.");
        var state=read.get().state();var lines=new ArrayList<String>();
        lines.add("Selected Void route: "+(state.selected()+1)+". Sneak-cast Sovereign Route to place it; cast normally to travel.");
        for(var point:state.waypoints())lines.add((point.slot()+1)+": "+point.dimension()+" at "+Math.round(point.x())+", "+Math.round(point.y())+", "+Math.round(point.z()));
        lines.add("Select with /huntermonarch routes select <1-4>. Cross-dimension travel needs native level 150 and earned Fold research.");
        return List.copyOf(lines);
    }
}
