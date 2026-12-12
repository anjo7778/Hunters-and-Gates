package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import java.util.Optional;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Loaded native terrain/body preflight only. A clear route is neither a safe
 * threat prediction nor permission to move. Native admission, real payment,
 * recovery, action/spatial locks and movement events remain mandatory. Staged. */
public final class RangedMobilityRoute {
    public enum Mode { GROUND_STEP,AERIAL_STEP,SHORTCUT }
    public enum Denial { NONE,CONTEXT,RANGE,BOUNDARY,UNAVAILABLE,BLOCKED,CROWD,HAZARD,UNSUPPORTED,WORK_BUDGET }
    public record Result(Denial denial,Optional<Plan> plan){}
    public static final class Plan {
        private final LivingEntity owner;
        private final ServerLevel world;
        private final UUID session;
        private final int tick;
        private final Vec3 origin,destination;
        private final AABB originalBody;
        private final Mode mode;
        private final double reach;
        private final Predicate<AABB> nativeBoundary;
        private Plan(LivingEntity owner,Vec3 destination,Mode mode,double reach,Predicate<AABB> nativeBoundary){
            this.owner=owner;world=(ServerLevel)owner.level();session=PowerCombat.castSession(owner);
            tick=world.getServer().getTickCount();origin=owner.position();originalBody=owner.getBoundingBox();
            this.destination=destination;this.mode=mode;this.reach=reach;this.nativeBoundary=nativeBoundary;
        }
        public Vec3 destination(){return destination;}
        public Mode mode(){return mode;}
        /** Rechecks the same geometry immediately before native activation;
         * never accepts an old body/position/pose or a replacement UUID. */
        public boolean current(){
            return observationCurrent()&&check(owner,destination,mode,reach,nativeBoundary)==Denial.NONE;
        }
        /** Pure original-body/session/tick bookkeeping. The evasion caller
         * separately checks its full current swept route/forecast at the
         * original real payment and immediate movement boundaries. */
        boolean observationCurrent(){
            return validOwner(owner)&&owner.level()==world&&world.getServer().getTickCount()==tick
                    &&PowerCombat.isCurrentSession(owner,session)&&owner.position().equals(origin)
                    &&owner.getBoundingBox().equals(originalBody);
        }
        boolean boundaryCurrent(){return observationCurrent()&&nativeBoundary.test(originalBody.minmax(originalBody.move(destination.subtract(origin))));}
    }
    private RangedMobilityRoute(){}
    private static boolean validOwner(LivingEntity owner){
        return owner!=null&&owner.level() instanceof ServerLevel level&&level.getServer().isSameThread()
                &&owner.isAlive()&&!owner.isRemoved()&&level.getEntity(owner.getUUID())==owner
                &&(!(owner instanceof ServerPlayer p)||p.server.getPlayerList().getPlayer(p.getUUID())==p);
    }
    private static boolean finite(Vec3 at){return at!=null&&Double.isFinite(at.lengthSqr())
            &&Math.abs(at.x)<29_999_990&&Math.abs(at.z)<29_999_990&&Math.abs(at.y)<30_000_000;}
    public static Result prepare(LivingEntity owner,Vec3 destination,Mode mode,double nativeReach,Predicate<AABB> nativeBoundary){
        var denial=check(owner,destination,mode,nativeReach,nativeBoundary);
        return new Result(denial,denial==Denial.NONE?Optional.of(new Plan(owner,destination,mode,nativeReach,nativeBoundary)):Optional.empty());
    }
    private static Denial check(LivingEntity owner,Vec3 destination,Mode mode,double reach,Predicate<AABB> boundary){
        if(!validOwner(owner)||mode==null||boundary==null)return Denial.CONTEXT;
        if(!finite(destination)||!Double.isFinite(reach)||reach<=0||reach>128)return Denial.RANGE;
        var origin=owner.position();var delta=destination.subtract(origin);double distance=delta.length();
        if(distance<.05||distance>reach||mode!=Mode.SHORTCUT&&distance>8)return Denial.RANGE;
        var body=owner.getBoundingBox();var destinationBody=body.move(delta);
        // The original native boundary owner must check the entire source-to-
        // destination envelope, including a Shortcut that skips intervening
        // terrain. This does not turn a teleport into permission across locks.
        if(!boundary.test(body.minmax(destinationBody)))return Denial.BOUNDARY;
        int segments=mode==Mode.SHORTCUT?1:(int)Math.ceil(distance/2);
        var previous=body;
        for(int i=1;i<=segments;i++){
            var next=body.move(delta.scale(i/(double)segments));
            var swept=mode==Mode.SHORTCUT?next:previous.minmax(next);
            var spatial=RangedLoadedSpace.inspect(owner,swept);
            if(spatial!=RangedLoadedSpace.Result.CLEAR)return switch(spatial){
                case UNAVAILABLE->Denial.UNAVAILABLE;case CROWDED->Denial.CROWD;
                case WORK_BUDGET->Denial.WORK_BUDGET;default->Denial.BLOCKED;
            };
            var level=(ServerLevel)owner.level();var terrain=PowerCombat.loadedTerrainView(level);
            // Foot contact is included for hazards even when it lies just
            // below the body. All block reads use the loaded-only view.
            var contact=swept.expandTowards(0,-.05,0);
            var hazard=hazards(owner,terrain,contact);
            if(hazard!=Denial.NONE)return hazard;
            if(mode==Mode.SHORTCUT){
                var feet=new AABB(next.minX+1e-4,next.minY-.05,next.minZ+1e-4,
                        next.maxX-1e-4,next.minY+1e-5,next.maxZ-1e-4);
                if(!terrain.getBlockCollisions(owner,feet).iterator().hasNext())return Denial.UNSUPPORTED;
            }
            previous=next;
        }
        if(mode==Mode.GROUND_STEP){
            // A clear swept body is not proof of floor support. Check the
            // actual feet throughout the movement, rather than just both ends
            // of a dash over a pit. These reads use no entity collection.
            var terrain=PowerCombat.loadedTerrainView((ServerLevel)owner.level());
            int contacts=(int)Math.ceil(distance/.5);
            for(int i=0;i<=contacts;i++){
                var next=body.move(delta.scale(i/(double)contacts));
                var feet=new AABB(next.minX+1e-4,next.minY-.05,next.minZ+1e-4,
                        next.maxX-1e-4,next.minY+1e-5,next.maxZ-1e-4);
                if(!RangedWorldWorkBudget.tryUse(owner,feet,8))return Denial.WORK_BUDGET;
                if(!terrain.getBlockCollisions(owner,feet).iterator().hasNext())return Denial.UNSUPPORTED;
            }
        }
        return validOwner(owner)&&owner.position().equals(origin)&&owner.getBoundingBox().equals(body)?Denial.NONE:Denial.CONTEXT;
    }
    private static Denial hazards(LivingEntity owner,CollisionGetter terrain,AABB box){
        int minX=(int)Math.floor(box.minX),minY=(int)Math.floor(box.minY),minZ=(int)Math.floor(box.minZ);
        int maxX=(int)Math.floor(Math.nextDown(box.maxX)),maxY=(int)Math.floor(Math.nextDown(box.maxY)),maxZ=(int)Math.floor(Math.nextDown(box.maxZ));
        long cells=(long)(maxX-minX+1)*(maxY-minY+1)*(maxZ-minZ+1);
        if(cells<1||cells>1024||!RangedWorldWorkBudget.tryUse(owner,box,(int)cells))return Denial.WORK_BUDGET;
        var level=(ServerLevel)owner.level();
        for(var pos:BlockPos.betweenClosed(minX,minY,minZ,maxX,maxY,maxZ)){
            if(level.isOutsideBuildHeight(pos)||level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null)
                return Denial.UNAVAILABLE;
            var block=terrain.getBlockState(pos);
            if(!terrain.getFluidState(pos).isEmpty()||block.is(BlockTags.FIRE)||block.is(Blocks.CACTUS)
                    ||block.is(Blocks.MAGMA_BLOCK)||block.is(Blocks.CAMPFIRE)||block.is(Blocks.SOUL_CAMPFIRE)
                    ||block.is(Blocks.SWEET_BERRY_BUSH)||block.is(Blocks.WITHER_ROSE)||block.is(Blocks.POWDER_SNOW)
                    ||block.is(Blocks.POINTED_DRIPSTONE))return Denial.HAZARD;
        }
        return Denial.NONE;
    }
    /** Bounded conservative grounded drift envelope. Uses the same original
     * loaded collision, hazard and work guards; never enlarges their limits. */
    public static boolean supportedForecast(LivingEntity owner,AABB envelope){
        return forecastSpace(owner,envelope)&&forecastFloor(owner,envelope,null);
    }
    /** Fresh within THIS validation boundary only. Collision/hazard coverage
     * is monotonic under containment; floor sampling is NOT. Keep every
     * original floor check, including different heights and partial shapes. */
    static boolean supportedForecasts(LivingEntity owner,List<AABB> envelopes){
        return forecastChecks(owner,envelopes,true);
    }
    /** Only the separately admitted ordinary airborne evasion caller uses
     * this: every body collision/hazard remains, while its real nearby landing
     * is separately revalidated instead of requiring a floor in midair. */
    static boolean airborneForecasts(LivingEntity owner,List<AABB> envelopes){
        return forecastChecks(owner,envelopes,false);
    }
    private static boolean forecastChecks(LivingEntity owner,List<AABB> envelopes,boolean floorRequired){
        if(owner==null||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||envelopes==null||envelopes.isEmpty()||envelopes.size()>8)return false;
        final List<AABB> cover;
        try{cover=RangedEvasionEnvelope.collisionCover(envelopes);}catch(IllegalArgumentException invalid){return false;}
        if(cover.isEmpty())return false;
        var unique=new LinkedHashSet<>(envelopes);
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().inflate(8),8+unique.size()*unique.size()))return false;
        for(var box:cover)if(!forecastSpace(owner,box))return false;
        // Only immutable basic full-cube floor facts are shared inside this
        // one synchronous read-only boundary. Every original height/extent
        // condition still runs. Partial/custom shapes keep their old probes.
        if(floorRequired){
            var fullFloor=new HashSet<BlockPos>();
            for(var box:unique)if(!forecastFloor(owner,box,fullFloor))return false;
        }
        return true;
    }
    private static boolean forecastSpace(LivingEntity owner,AABB envelope){
        if(RangedLoadedSpace.inspect(owner,envelope)!=RangedLoadedSpace.Result.CLEAR)return false;
        var terrain=PowerCombat.loadedTerrainView((ServerLevel)owner.level());
        return hazards(owner,terrain,envelope.expandTowards(0,-.05,0))==Denial.NONE;
    }
    private static boolean forecastFloor(LivingEntity owner,AABB envelope,Set<BlockPos> fullFloor){
        var terrain=PowerCombat.loadedTerrainView((ServerLevel)owner.level());
        // A full native collision cube proves support across its complete
        // floor cell. Charge/read each original cell once per revalidation,
        // instead of querying the same stone block at many sample points.
        // Partial shapes still use the original conservative point probes.
        int floorY=(int)Math.floor(envelope.minY-.05);
        if(floorY+1>=envelope.minY-.05&&floorY+1<=envelope.minY+1e-5){
            int minX=(int)Math.floor(envelope.minX),maxX=(int)Math.floor(Math.nextDown(envelope.maxX));
            int minZ=(int)Math.floor(envelope.minZ),maxZ=(int)Math.floor(Math.nextDown(envelope.maxZ));
            int cells=(maxX-minX+1)*(maxZ-minZ+1);
            int reads=cells;
            if(fullFloor!=null){
                if(!RangedWorldWorkBudget.tryUse(owner,envelope,cells))return false;
                reads=0;for(var pos:BlockPos.betweenClosed(minX,floorY,minZ,maxX,floorY,maxZ))if(!fullFloor.contains(pos))reads++;
            }
            if(reads>0&&!RangedWorldWorkBudget.tryUse(owner,envelope,reads*8))return false;
            boolean complete=true;
            for(var pos:BlockPos.betweenClosed(minX,floorY,minZ,maxX,floorY,maxZ)){
                if(fullFloor!=null&&fullFloor.contains(pos))continue;
                var state=terrain.getBlockState(pos);
                if(!state.isCollisionShapeFullBlock(terrain,pos)){complete=false;break;}
                if(fullFloor!=null&&fullFloor.size()<256&&state.getBlock().getClass()==Block.class)fullFloor.add(pos.immutable());
            }
            if(complete)return true;
        }
        int x=(int)Math.ceil(envelope.getXsize()/.5),z=(int)Math.ceil(envelope.getZsize()/.5);
        long columns=(x+1L)*(z+1L);if(columns>256||!RangedWorldWorkBudget.tryUse(owner,envelope,(int)columns*8))return false;
        for(int i=0;i<=x;i++)for(int j=0;j<=z;j++){
            double atX=envelope.minX+1e-4+(envelope.getXsize()-2e-4)*i/x;
            double atZ=envelope.minZ+1e-4+(envelope.getZsize()-2e-4)*j/z;
            var feet=new AABB(atX-1e-5,envelope.minY-.05,atZ-1e-5,atX+1e-5,envelope.minY+1e-5,atZ+1e-5);
            if(!terrain.getBlockCollisions(owner,feet).iterator().hasNext())return false;
        }
        return true;
    }
}
