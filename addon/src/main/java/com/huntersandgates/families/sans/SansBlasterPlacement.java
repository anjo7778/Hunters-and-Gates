package com.huntersandgates.families.sans;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.PowerProgression;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bounded server-observed placement. This class grants no cast, price, damage or
 * exposure. A caller retains an admitted placement for its whole warned shot. */
public final class SansBlasterPlacement {
    public enum Mode {
        PERSONAL, BLIND_SPOT, SURROUND, AERIAL, AMBUSH, PREDICTIVE, MANUAL, ADAPTIVE;
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public static Optional<Mode> parse(String value){
            try{return Optional.of(valueOf(value.trim().toUpperCase(Locale.ROOT)));}
            catch(RuntimeException invalid){return Optional.empty();}
        }
    }
    public record Settings(Mode mode,ResourceLocation dimension,Vec3 manualPoint) {
        public static final Settings PERSONAL=new Settings(Mode.PERSONAL,null,null);
        public Settings {
            if(mode==null||manualPoint!=null&&!finite(manualPoint))throw new IllegalArgumentException("Invalid placement settings");
        }
    }
    public record Placement(Vec3 origin,Vec3 aimPoint,Mode mode) {}
    private record Candidate(Mode mode,Vec3 center,Vec3 facing,double rotation) {}
    private static final String KEY="huntersgates_sans_placement_v1";
    private static final Vec3 FORWARD=new Vec3(0,0,1);
    private static final java.util.Map<SansBlasterProfiles.Quote,Director> CAST_DIRECTORS=new java.util.WeakHashMap<>();
    private SansBlasterPlacement(){}
    /** Several original single-skull entities still share one native cast quote
     * and therefore one planning allowance, rather than one allowance per skull. */
    public static Director forQuote(SansBlasterProfiles.Quote quote,UUID nativeSource){
        if(quote==null||nativeSource==null)throw new IllegalArgumentException("A placement needs its exact native cast");
        return CAST_DIRECTORS.computeIfAbsent(quote,value->new Director(nativeSource,value.placement(),value.refinement()));
    }

    public static Settings snapshot(LivingEntity actor){
        if(!(actor instanceof ServerPlayer player))return Settings.PERSONAL;
        var data=preferences(player);Mode mode=Mode.parse(data.getString("mode")).orElse(Mode.PERSONAL);
        ResourceLocation dimension=ResourceLocation.tryParse(data.getString("dimension"));
        Vec3 point=data.contains("x")&&data.contains("y")&&data.contains("z")
                ?new Vec3(data.getDouble("x"),data.getDouble("y"),data.getDouble("z")):null;
        return new Settings(mode,dimension,point!=null&&finite(point)?point:null);
    }
    public static boolean mode(ServerPlayer player,Mode mode){
        if(!owned(player)||mode==null)return false;
        var data=preferences(player);data.putString("mode",mode.id());save(player,data);return true;
    }
    /** Mark the actual loaded point under the server's view; no client coordinates
     * or terrain requests enter the placement contract. The largest earned range
     * only bounds this saved cursor, never a later node's own entitlement. */
    public static boolean mark(ServerPlayer player){
        if(!owned(player))return false;
        Vec3 view=player.getLookAngle();if(!finite(view)||view.lengthSqr()<.5)return false;
        double reach=SansBlasterProfiles.generalRange(player);
        for(var profile:SansBlasterProfiles.Profile.values())reach=Math.max(reach,SansBlasterProfiles.variantRange(player,profile));
        reach=Math.min(1036,reach+12);
        Vec3 eye=player.getEyePosition(),stop=PowerCombat.blockedEnd(player.serverLevel(),player,eye,eye.add(view.scale(reach)));
        if(eye.distanceToSqr(stop)<2.25)return false;
        Vec3 point=stop.subtract(view.scale(.8));
        if(!clearBody(player,point,.55))return false;
        var data=preferences(player);data.putString("dimension",player.level().dimension().location().toString());
        data.putDouble("x",point.x);data.putDouble("y",point.y);data.putDouble("z",point.z);save(player,data);return true;
    }
    private static boolean owned(ServerPlayer player){
        return player!=null&&!player.level().isClientSide&&player.server.isSameThread()&&PowerProgression.owns(player,"sans");
    }
    private static CompoundTag preferences(ServerPlayer player){return player.getPersistentData().getCompound("PlayerPersisted").getCompound(KEY);}
    private static void save(ServerPlayer player,CompoundTag data){
        var persisted=player.getPersistentData().getCompound("PlayerPersisted");persisted.put(KEY,data);player.getPersistentData().put("PlayerPersisted",persisted);
    }
    private static boolean finite(Vec3 point){return Double.isFinite(point.x)&&Double.isFinite(point.y)&&Double.isFinite(point.z);}
    private static Vec3 horizontal(Vec3 direction){
        var flat=direction.multiply(1,0,1);return flat.lengthSqr()>.0001?flat.normalize():FORWARD;
    }
    private static Vec3 right(Vec3 direction){return new Vec3(-direction.z,0,direction.x);}
    private static Vec3 rotate(Vec3 direction,double angle){return direction.scale(Math.cos(angle)).add(right(direction).scale(Math.sin(angle)));}
    private static boolean clearBody(LivingEntity owner,Vec3 origin,double radius){
        if(!(owner.level() instanceof ServerLevel level)||!finite(origin)||!Double.isFinite(radius)||radius<.1||radius>2)return false;
        var body=new AABB(origin.subtract(radius,radius,radius),origin.add(radius,radius,radius));
        if(!PowerCombat.isLoadedAndUnobstructed(level,owner,body))return false;
        for(double x:new double[]{body.minX,Math.nextDown(body.maxX)})for(double z:new double[]{body.minZ,Math.nextDown(body.maxZ)})
            if(!level.isPositionEntityTicking(BlockPos.containing(x,origin.y,z)))return false;
        return PowerCombat.blockedEnd(level,owner,owner.getEyePosition(),origin).distanceToSqr(origin)<.001;
    }
    /** Validate again at the actual shot boundary. An unloaded body or covered
     * mouth cannot become an invisible attack merely because planning succeeded. */
    public static boolean valid(LivingEntity owner,LivingEntity target,Placement placement,double nodeRange,double activityEnvelope,double width){
        if(placement==null||!Double.isFinite(nodeRange)||nodeRange<=0||nodeRange>1024
                ||!Double.isFinite(activityEnvelope)||activityEnvelope<=0||activityEnvelope>1024
                ||!Double.isFinite(width)||width<=0||width>1.5)return false;
        double reach=Math.min(nodeRange,activityEnvelope);Vec3 origin=placement.origin(),aim=placement.aimPoint();
        if(!finite(origin)||!finite(aim)||owner.position().distanceToSqr(origin)>(nodeRange+12)*(nodeRange+12)
                ||origin.distanceToSqr(aim)>nodeRange*nodeRange+.000001
                ||!clearBody(owner,origin,.35*Math.max(1,width)))return false;
        if(target!=null){
            if(!SansBlasterProfiles.observed(owner,target,reach))return false;
            if(placement.mode()!=Mode.PERSONAL&&origin.distanceToSqr(target.getEyePosition())>144)return false;
        }else if(placement.mode()!=Mode.PERSONAL&&placement.mode()!=Mode.MANUAL)return false;
        return owner.level() instanceof ServerLevel level
                &&PowerCombat.blockedEnd(level,owner,origin,aim).distanceToSqr(aim)<.001;
    }

    public static final class Director {
        private final Settings settings;private final int phase;
        private final double observedWeight;
        private UUID ownerId;private ResourceLocation dimension;
        private UUID observedTarget;private long nextPlan=Long.MIN_VALUE,observedTick=Long.MIN_VALUE;
        private Vec3 observedPosition,velocity=Vec3.ZERO;private Candidate chosen;
        private int candidates;
        public Director(UUID source,Settings settings){
            this(source,settings,0);
        }
        public Director(UUID source,Settings settings,double refinement){
            if(source==null||settings==null)throw new IllegalArgumentException("A placement director needs its source and immutable settings");
            this.settings=settings;phase=Math.floorMod(source.hashCode(),4);
            observedWeight=SansV2Scaling.observedVelocityWeight(refinement);
        }
        public Settings settings(){return settings;}
        public int candidatesLastUpdate(){return candidates;}
        /** Refresh observed prediction without relocating a warned muzzle. The
         * caller still applies its profile's angular limit and four-tick aim lock. */
        public Vec3 aimPoint(LivingEntity owner,LivingEntity target,Mode mode,int leadTicks){
            if(owner==null||target==null||target.level()!=owner.level()||!(owner.level() instanceof ServerLevel level)
                    ||!level.getServer().isSameThread()||ownerId!=null&&!ownerId.equals(owner.getUUID()))return null;
            if(mode!=Mode.PREDICTIVE&&mode!=Mode.AMBUSH)return target.getEyePosition();
            long now=level.getGameTime();
            if(!target.getUUID().equals(observedTarget)||now-observedTick>=4)observe(target,now);
            return predicted(owner,target,leadTicks);
        }

        /** At most eight formation-anchor candidates per four-tick update. Node
         * offsets are deterministic; every resulting body and mouth is checked,
         * without repeating an eight-candidate search for every rendered skull. */
        public Placement place(LivingEntity owner,LivingEntity target,int index,int count,Vec3 personalOrigin,
                               double nodeRange,double activityEnvelope,double width,int leadTicks){
            if(owner==null||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                    ||index<0||count<1||count>64||index>=count||personalOrigin==null||!finite(personalOrigin)
                    ||!Double.isFinite(nodeRange)||nodeRange<=0||nodeRange>1024
                    ||!Double.isFinite(activityEnvelope)||activityEnvelope<=0||activityEnvelope>1024)return null;
            if(!owner.isAlive()||owner.isRemoved())return null;
            if(ownerId==null){ownerId=owner.getUUID();dimension=level.dimension().location();}
            else if(!owner.getUUID().equals(ownerId)||!level.dimension().location().equals(dimension))return null;
            double reach=Math.min(nodeRange,activityEnvelope);
            if(target!=null&&!SansBlasterProfiles.observed(owner,target,reach))return null;
            Vec3 fallbackAim=target==null?PowerCombat.blockedEnd(level,owner,personalOrigin,personalOrigin.add(owner.getLookAngle().normalize().scale(nodeRange))):target.getEyePosition();
            if(settings.mode()==Mode.PERSONAL){
                var result=new Placement(personalOrigin,fallbackAim,Mode.PERSONAL);
                return valid(owner,target,result,nodeRange,activityEnvelope,width)?result:null;
            }
            if(settings.mode()==Mode.MANUAL){
                if(settings.manualPoint()==null||!owner.level().dimension().location().equals(settings.dimension()))return null;
                Vec3 origin=node(new Candidate(Mode.MANUAL,settings.manualPoint(),horizontal(owner.getLookAngle()),0),index,count,personalOrigin);
                var result=new Placement(origin,target==null?PowerCombat.blockedEnd(level,owner,origin,origin.add(owner.getLookAngle().normalize().scale(nodeRange))):target.getEyePosition(),Mode.MANUAL);
                return valid(owner,target,result,nodeRange,activityEnvelope,width)?result:null;
            }
            if(target==null)return null;
            long now=level.getGameTime();
            if(now>=nextPlan){
                observe(target,now);chosen=null;candidates=0;
                for(int attempt=0;attempt<8;attempt++){
                    candidates++;
                    Candidate candidate=candidate(owner,target,attempt,leadTicks);
                    Vec3 origin=node(candidate,index,count,personalOrigin),aim=aim(owner,target,candidate.mode(),leadTicks);
                    if(valid(owner,target,new Placement(origin,aim,candidate.mode()),nodeRange,activityEnvelope,width)){
                        chosen=candidate;break;
                    }
                }
                nextPlan=now+4;nextPlan+=Math.floorMod(-phase-Math.floorMod(nextPlan,4),4);
            }
            if(chosen==null||!target.getUUID().equals(observedTarget))return null;
            var result=new Placement(node(chosen,index,count,personalOrigin),aim(owner,target,chosen.mode(),leadTicks),chosen.mode());
            return valid(owner,target,result,nodeRange,activityEnvelope,width)?result:null;
        }
        private void observe(LivingEntity target,long now){
            Vec3 actual=target.getDeltaMovement();
            // Native velocity is primary. The same observed entity's displacement
            // can confirm movement, but a completed teleport/throw never becomes
            // invented continuing acceleration or a guaranteed interception.
            if(target.getUUID().equals(observedTarget)&&observedPosition!=null&&now>observedTick){
                Vec3 measured=target.position().subtract(observedPosition).scale(1.0/(now-observedTick));
                if(actual.lengthSqr()>.0001&&measured.lengthSqr()<4&&actual.dot(measured)>0)
                    actual=actual.scale(1-observedWeight).add(measured.scale(observedWeight));
            }
            velocity=finite(actual)&&actual.lengthSqr()<=4?actual:Vec3.ZERO;
            observedTarget=target.getUUID();observedPosition=target.position();observedTick=now;
        }
        private Vec3 predicted(LivingEntity owner,LivingEntity target,int leadTicks){
            Vec3 delta=velocity.scale(Math.max(0,Math.min(20,leadTicks)));
            if(delta.lengthSqr()>100)delta=delta.normalize().scale(10);
            return PowerCombat.blockedEnd((ServerLevel)owner.level(),owner,target.getEyePosition(),target.getEyePosition().add(delta));
        }
        private Vec3 aim(LivingEntity owner,LivingEntity target,Mode mode,int leadTicks){
            return mode==Mode.PREDICTIVE||mode==Mode.AMBUSH?predicted(owner,target,leadTicks):target.getEyePosition();
        }
        private Candidate candidate(LivingEntity owner,LivingEntity target,int attempt,int leadTicks){
            Mode mode=settings.mode();
            if(mode==Mode.ADAPTIVE){
                Mode preferred=velocity.lengthSqr()>.01?Mode.PREDICTIVE
                        :target instanceof Mob mob&&mob.getTarget()==owner?Mode.BLIND_SPOT:Mode.SURROUND;
                mode=switch(attempt){case 0,1->preferred;case 2,3->Mode.AERIAL;case 4,5->Mode.SURROUND;case 6->Mode.BLIND_SPOT;default->Mode.PERSONAL;};
            }
            Vec3 facing=horizontal(target.getLookAngle()),eye=target.getEyePosition();
            double rotation=(attempt%4)*Math.PI/4;
            Vec3 center=switch(mode){
                case BLIND_SPOT->eye.subtract(facing.scale(4)).add(right(facing).scale((attempt%3-1)*1.3)).add(0,.6+attempt/4,0);
                case SURROUND->eye.add(0,.6+attempt/4,0);
                case AERIAL->eye.add(0,6+attempt%3,0);
                case AMBUSH->eye.add(horizontal(velocity.lengthSqr()>.01?velocity:facing).scale(4))
                        .add(right(facing).scale(attempt%2==0?4:-4)).add(0,.7+attempt/4,0);
                case PREDICTIVE->{
                    Vec3 point=predicted(owner,target,leadTicks),behind=horizontal(velocity.lengthSqr()>.01?velocity:facing);
                    Vec3 proposal=point.subtract(behind.scale(4)).add(right(behind).scale((attempt%3-1)*1.3)).add(0,1+attempt/4,0);
                    Vec3 relative=proposal.subtract(eye);yield relative.lengthSqr()>81?eye.add(relative.normalize().scale(9)):proposal;
                }
                default->owner.getEyePosition();
            };
            return new Candidate(mode,center,facing,rotation);
        }
        private static Vec3 node(Candidate candidate,int index,int count,Vec3 personalOrigin){
            if(candidate.mode()==Mode.PERSONAL)return personalOrigin;
            int perRing=Math.min(16,count),ring=index/perRing,within=index%perRing;
            int ringCount=Math.min(perRing,count-ring*perRing);
            double angle=2*Math.PI*within/ringCount+candidate.rotation();
            if(candidate.mode()==Mode.SURROUND||candidate.mode()==Mode.AERIAL){
                double radius=candidate.mode()==Mode.SURROUND?4:2.5;
                return candidate.center().add(rotate(candidate.facing(),angle).scale(radius)).add(0,ring*.8,0);
            }
            if(count==1)return candidate.center();
            double spread=Math.min(2.2,.65*Math.sqrt(count));
            return candidate.center().add(right(candidate.facing()).scale(Math.sin(angle)*spread))
                    .add(candidate.facing().scale(Math.cos(angle)*.55)).add(0,ring*.7,0);
        }
    }
}
