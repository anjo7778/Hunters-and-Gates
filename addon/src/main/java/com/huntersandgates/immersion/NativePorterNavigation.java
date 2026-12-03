package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.monster.MonsterTerrain;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;

/** Only walks loaded licensed porters to existing local secured native Gate stock.
 * No recruitment, entry, chunk tickets, teleportation or independent material owner. */
final class NativePorterNavigation {
    private record Context(HunterSocietySavedData data,SocietyServicesState services,SocietyHunterProfile profile,
                           CountryState countries,int country,GuildData guild){}
    private record Walk(UUID gate,UUID guild,BlockPos anchor,Path path,long started){}
    private static final class Attempt { Walk walk;long retry; }
    private static final class Budget {
        long tick=Long.MIN_VALUE;int used;
        boolean take(long now){
            if(now!=tick){tick=now;used=0;}
            if(used>=PorterRoutePolicy.STARTS_PER_TICK)return false;
            used++;return true;
        }
    }
    private static final Map<HunterEntity,Attempt> ATTEMPTS=new WeakHashMap<>();
    private static final Map<MinecraftServer,Budget> BUDGETS=new WeakHashMap<>();
    private NativePorterNavigation(){}

    private static Context context(HunterEntity body,ServerLevel level){
        if(!level.dimension().equals(Level.OVERWORLD)||!body.isAlive()||body.isRemoved()
                ||body.isNoAi()||body.isPassenger()||body.isInWater()||body.isOnFire()
                ||body.getTarget()!=null||body.getLastDamageSource()!=null)return null;
        var server=level.getServer();var data=SocietyServices.nativeData(server);
        var services=ProfessionDutyService.existingServices(data);if(services==null)return null;
        var profile=HunterPresenceManager.profileFor(data,body);
        if(profile==null||profile.hunterId==null||profile.slrGuildId==null
                ||ProfessionDutyService.publicDuty(services,profile.hunterId)!=ProfessionDutyService.Duty.PORTER)return null;
        int country=services.civic().registration(profile.hunterId).country();
        var saved=CountryServer.data(server);if(!saved.healthy())return null;
        var guild=GuildSavedData.get(server.overworld()).getGuild(profile.slrGuildId);
        if(!NativeMiningWork.eligiblePorter(server,guild,body,country))return null;
        // Do not send another porter to a Gate while its guild shipment awaits delivery.
        if(services.cityLife().parcels().stream().anyMatch(p->p.guildOwned()&&guild.id.equals(p.sender())
                &&p.status()!=com.huntersandgates.citylife.CityLifeState.ParcelStatus.CLAIMED))return null;
        return new Context(data,services,profile,saved.state(),country,guild);
    }

    private static void release(HunterEntity body,Attempt attempt){
        if(attempt!=null&&attempt.walk!=null&&body.getNavigation().getPath()==attempt.walk.path())
            body.getNavigation().stop();
        if(attempt!=null)attempt.walk=null;
    }
    private static boolean stocked(Context c,ServerLevel level,Entity gate){
        return gate!=null&&c.countries().countryAt(gate.getX(),gate.getZ())==c.country()
                &&NativeMiningWork.stockedGate(level.getServer(),c.data(),c.guild(),gate,
                        DungeonExpansionCompatibility.gateRank(gate));
    }
    private static boolean safe(Context c,ServerLevel level,HunterEntity body,Entity gate,BlockPos anchor,BlockPos pos){
        double x=pos.getX()+.5,z=pos.getZ()+.5;
        if(!PorterRoutePolicy.within(Vec3.atCenterOf(anchor).distanceToSqr(Vec3.atCenterOf(pos)),PorterRoutePolicy.SEARCH_RANGE)
                ||!PorterRoutePolicy.clear(x-gate.getX(),z-gate.getZ())
                ||c.countries().countryAt(x,z)!=c.country()
                ||pos.getY()<=level.getMinBuildHeight()||pos.getY()+2>=level.getMaxBuildHeight()
                ||!level.getWorldBorder().isWithinBounds(pos)||!MonsterTerrain.loadedArea(level,pos,1)
                ||TournamentService.protectedBlock(level,pos))return false;
        var floor=level.getBlockState(pos.below());
        if(!floor.isFaceSturdy(level,pos.below(),Direction.UP)
                ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CACTUS)||floor.is(Blocks.POWDER_SNOW)
                ||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE)
                ||!level.getFluidState(pos).isEmpty()||!level.getFluidState(pos.above()).isEmpty())return false;
        AABB box=body.getBoundingBox().move(x-body.getX(),pos.getY()-body.getY(),z-body.getZ());
        return !TournamentService.protectedArea(level,box)
                &&PowerCombat.isLoadedAndUnobstructed(level,body,box)
                &&level.getEntitiesOfClass(Entity.class,box.inflate(2),GuildGateHelper::isDeployableGate).isEmpty();
    }
    private static boolean safePath(Context c,ServerLevel level,HunterEntity body,Entity gate,BlockPos anchor,Path path){
        if(path==null||!path.canReach()||!PorterRoutePolicy.pathSize(path.getNodeCount()))return false;
        for(int i=Math.max(0,path.getNextNodeIndex());i<path.getNodeCount();i++)
            if(!safe(c,level,body,gate,anchor,path.getNodePos(i)))return false;
        return true;
    }

    static void tick(HunterEntity body,ServerLevel level){
        if(!level.getServer().isSameThread())return;
        Attempt attempt=ATTEMPTS.get(body);Context c=context(body,level);
        if(c==null){release(body,attempt);ATTEMPTS.remove(body);return;}
        if(attempt==null){attempt=new Attempt();ATTEMPTS.put(body,attempt);}
        long now=level.getGameTime();var navigation=body.getNavigation();
        if(attempt.walk!=null){
            Walk walk=attempt.walk;
            if(navigation.getPath()!=walk.path()){attempt.walk=null;attempt.retry=now+PorterRoutePolicy.RETRY;return;}
            Entity gate=level.getEntity(walk.gate());
            if(!c.guild().id.equals(walk.guild())||!stocked(c,level,gate)
                    ||PorterRoutePolicy.expired(walk.started(),now)
                    ||!safePath(c,level,body,gate,walk.anchor(),walk.path())){
                release(body,attempt);attempt.retry=now+PorterRoutePolicy.RETRY;return;
            }
            if(PorterRoutePolicy.within(body.distanceToSqr(gate),PorterRoutePolicy.WORK_RANGE)&&body.hasLineOfSight(gate)){
                release(body,attempt);attempt.retry=now+PorterRoutePolicy.RETRY;
                NativeMiningWork.observeWorker(level.getServer(),c.data(),c.services(),c.profile(),body,c.country(),c.data().getSimulationCycle());
            }else if(navigation.isDone()){release(body,attempt);attempt.retry=now+PorterRoutePolicy.RETRY;}
            return;
        }
        if(now<attempt.retry||!navigation.isDone()||!body.onGround())return;
        attempt.retry=now+PorterRoutePolicy.RETRY;
        if(level.players().stream().anyMatch(p->p.isAlive()&&!p.isSpectator()&&body.distanceToSqr(p)<=9))return;
        var measurement=GateScannerService.forPorter(body,c.countries(),c.country(),
                m->stocked(c,level,m.gate()));
        if(measurement==null)return;
        Entity gate=measurement.gate();
        if(PorterRoutePolicy.within(body.distanceToSqr(gate),PorterRoutePolicy.WORK_RANGE)){
            NativeMiningWork.observeWorker(level.getServer(),c.data(),c.services(),c.profile(),body,c.country(),c.data().getSimulationCycle());return;
        }
        double follow=body.getAttributeValue(Attributes.FOLLOW_RANGE);
        if(!Double.isFinite(follow)||follow<=0||follow>48
                ||!MonsterTerrain.loadedArea(level,body.blockPosition(),(int)Math.ceil(follow)+16))return;
        double dx=body.getX()-gate.getX(),dz=body.getZ()-gate.getZ(),length=Math.hypot(dx,dz);
        double x=PorterRoutePolicy.approachCoordinate(gate.getX(),dx,length);
        double z=PorterRoutePolicy.approachCoordinate(gate.getZ(),dz,length);
        if(!Double.isFinite(x)||!Double.isFinite(z))return;
        BlockPos anchor=body.blockPosition(),goal=null;
        for(int dy:new int[]{0,1,-1,2,-2}){
            BlockPos candidate=BlockPos.containing(x,body.getY()+dy,z);
            if(PorterRoutePolicy.within(gate.distanceToSqr(Vec3.atCenterOf(candidate)),PorterRoutePolicy.WORK_RANGE)
                    &&safe(c,level,body,gate,anchor,candidate)){goal=candidate;break;}
        }
        if(goal==null||!BUDGETS.computeIfAbsent(level.getServer(),ignored->new Budget()).take(now))return;
        Path path=navigation.createPath(goal,0);
        if(safePath(c,level,body,gate,anchor,path)&&navigation.moveTo(path,.8)&&navigation.getPath()==path)
            attempt.walk=new Walk(gate.getUUID(),c.guild().id,anchor,path,now);
    }
    static void stopped(MinecraftServer server){
        ATTEMPTS.keySet().removeIf(body->body.getServer()==server);BUDGETS.remove(server);
    }
}
