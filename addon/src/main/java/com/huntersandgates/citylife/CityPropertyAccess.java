package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Enforces the deed at the physical boundary, including flight, copied cards and revoked guests. */
public final class CityPropertyAccess {
    private record Outside(ServerLevel level,Vec3 position){}
    private static final Map<MinecraftServer,Map<UUID,Outside>> OUTSIDE=new WeakHashMap<>();
    private CityPropertyAccess(){}

    public static void enforce(ServerPlayer player){
        if(!player.isAlive())return;
        ServerLevel level=player.serverLevel();var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null)return;
        var facility=plan.at(player.getBlockX(),player.getBlockY(),player.getBlockZ()).orElse(null);
        CityLifeState state=CityLifeService.state(player.server);if(state==null||!state.bind(plan.fingerprint()))return;
        var remembered=OUTSIDE.computeIfAbsent(player.server,s->new HashMap<>());
        if(!restricted(state,facility,player)){
            // An authorized visit or lease may later be revoked. Keep the
            // last actual public exit instead of replacing it with an interior.
            if((facility==null||!interior(facility,player.position()))&&safe(player,player.position()))
                remembered.put(player.getUUID(),new Outside(level,player.position()));
            return;
        }
        Vec3 exit=null;Outside previous=remembered.get(player.getUUID());
        if(previous!=null&&previous.level==level&&previous.position.distanceToSqr(player.position())<=128*128
                &&publicExit(plan,player,previous.position))exit=previous.position;
        // A ready building always has its generated entrance. Search only already loaded exterior cells.
        if(exit==null){
            BlockPos entrance=facility.entrance();
            for(int outward=0;outward<=4&&exit==null;outward++)for(int lateral=-3;lateral<=3&&exit==null;lateral++){
                BlockPos candidate=entrance.relative(facility.facing(),outward).relative(facility.facing().getClockWise(),lateral);
                Vec3 point=Vec3.atBottomCenterOf(candidate);
                if(publicExit(plan,player,point))exit=point;
            }
        }
        // Never create a teleport into unloaded terrain or replace a block to make an exit.
        if(exit==null){player.setDeltaMovement(Vec3.ZERO);return;}
        player.stopRiding();player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;
        player.connection.teleport(exit.x,exit.y,exit.z,player.getYRot(),player.getXRot());
        remembered.put(player.getUUID(),new Outside(level,exit));
        player.displayClientMessage(Component.literal("Private property: ask the owner for access. The entrance terminal is public."),true);
    }
    private static boolean restricted(CityLifeState state,InfrastructurePlan.Facility facility,ServerPlayer player){
        return restricted(state,facility,player,player.position());
    }
    private static boolean restricted(CityLifeState state,InfrastructurePlan.Facility facility,ServerPlayer player,Vec3 position){
        if(facility==null||!interior(facility,position)||!InfrastructureServer.isReady(player.serverLevel(),facility.id()))return false;
        var property=state.property(facility.id());
        if(property==null){state.registerFacility(facility.id(),facility.kind().name(),facility.countryId(),facility.cityId(),facility.address());property=state.property(facility.id());}
        return property!=null&&!property.mayEnter(player.getUUID(),CityLifeService.cycle(player.server));
    }
    private static boolean interior(InfrastructurePlan.Facility facility,Vec3 position){
        var footprint=facility.footprint();
        if(facility.publicPassage(BlockPos.containing(position)))return false;
        return position.x>footprint.minX()+1&&position.x<footprint.maxX()
                &&position.z>footprint.minZ()+1&&position.z<footprint.maxZ()
                &&position.y>=facility.minimumY()&&position.y<=facility.maximumY();
    }
    /** Recheck the current plan without registering any property at a proposed exit.
     * A public passage is allowed, but another facility's private geometry
     * must not become the fallback destination. */
    private static boolean publicExit(InfrastructurePlan plan,ServerPlayer player,Vec3 position){
        BlockPos pos=BlockPos.containing(position);
        var at=plan.at(pos.getX(),pos.getY(),pos.getZ()).orElse(null);
        return (at==null||!interior(at,position))&&safe(player,position);
    }
    private static boolean safe(ServerPlayer player,Vec3 position){
        ServerLevel level=player.serverLevel();BlockPos pos=BlockPos.containing(position);
        var shifted=player.getBoundingBox().move(position.subtract(player.position()));
        var border=level.getWorldBorder();
        if(pos.getY()<=level.getMinBuildHeight()||shifted.minY<level.getMinBuildHeight()
                ||shifted.maxY>level.getMaxBuildHeight()
                ||shifted.minX<border.getMinX()||shifted.maxX>border.getMaxX()
                ||shifted.minZ<border.getMinZ()||shifted.maxZ>border.getMaxZ())return false;
        // Match native BlockCollisions, including its epsilon at exact integer
        // edges. A ticketed holder alone does not establish completed FULL
        // terrain; do not let support or collision reads wait for generation.
        int minX=(((int)Math.floor(shifted.minX-1.0E-7))-1)>>4,maxX=(((int)Math.floor(shifted.maxX+1.0E-7))+1)>>4;
        int minZ=(((int)Math.floor(shifted.minZ-1.0E-7))-1)>>4,maxZ=(((int)Math.floor(shifted.maxZ+1.0E-7))+1)>>4;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
            if(level.getChunkSource().getChunkNow(x,z)==null)return false;
        return level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)
                &&level.noCollision(player,shifted)&&!level.containsAnyLiquid(shifted);
    }
    public static void forget(ServerPlayer player){var players=OUTSIDE.get(player.server);if(players!=null)players.remove(player.getUUID());}
    public static void stopped(MinecraftServer server){OUTSIDE.remove(server);}
}
