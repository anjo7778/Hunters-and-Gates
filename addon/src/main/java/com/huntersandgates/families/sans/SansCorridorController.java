package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.EpicFightGuardBridge;
import com.huntersandgates.integration.ParCoolTraversalBridge;
import com.huntersandgates.mixin.SansShadowExchangeAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.tournament.TournamentSuppression;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Paid, finite apertures. All transport is atomic; no traveler is stored inside a portal. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansCorridorController extends LeasedFamilyController {
    public static final String ID="sans_infinite_corridor";
    public static DeferredHolder<EntityType<?>,EntityType<SansCorridorController>> TYPE;
    private static final EntityDataAccessor<CompoundTag> APERTURES=SynchedEntityData.defineId(SansCorridorController.class,EntityDataSerializers.COMPOUND_TAG);
    private static final Set<SansCorridorController> LIVE=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<LivingEntity,Long> LAST_TRAVEL=new WeakHashMap<>();
    private static final Map<ServerPlayer,Selection> SELECTIONS=new WeakHashMap<>();
    private record Selection(ServerLevel level,UUID session,SansCorridorGeometry.Endpoint[] points) {}
    private FamilyExecution retained;
    private List<SansCorridorGeometry.Pair> pairs=List.of();
    private final Map<UUID,Vec3> previous=new HashMap<>();
    private boolean admitted;
    public SansCorridorController(EntityType<? extends SansCorridorController> type,Level level){super(type,level);}
    static void register(FamilyModule.Registrar registrar){
        TYPE=registrar.controller("infinite_corridor",SansCorridorController::new,.1f,.1f);
        registrar.handler("infinite_corridor",new Handler());
    }
    private static final class Handler implements FamilyModule.Handler {
        public Set<String> parameters(){return Set.of("range","duration_ticks");}
        public FamilyModule.Limits limits(){return new FamilyModule.Limits(1,4,400,128);}
        public boolean extendedRange(){return true;}
        public boolean fundedControllerAdmission(){return true;}
        public double nativeManaPercent(PowerCatalog.Step step){return 10;}
        public Map<String,FamilyModule.SpendRule> nativeSpends(){return Map.of(
                "second_pair",new FamilyModule.SpendRule(10,400),"upkeep",new FamilyModule.SpendRule(1,20),"second_upkeep",new FamilyModule.SpendRule(1,20));}
        public void validate(PowerCatalog.Step step){if(step.integer("duration_ticks",0)!=400||step.number("range",0)!=128)throw new IllegalArgumentException("Unreviewed corridor geometry");}
        public boolean execute(FamilyExecution e){return e.actor() instanceof ServerPlayer&&e.spawnFunded(new SansCorridorController(TYPE.get(),e.level()));}
    }
    private static boolean permitted(ServerPlayer owner){
        return SansQualification.trueAuthority(owner)&&SansPassiveRules.awakened(owner)
                &&!SansShadowExchangeAccess.restricted(owner)&&!owner.level().dimension().equals(JudgmentHall.DIMENSION)
                &&!PowerOperations.suppressed(owner);
    }
    private static double radius(ServerPlayer owner){return SansQualification.godQualified(owner)?64:32;}
    private static boolean observedEndpoint(ServerPlayer owner,SansCorridorGeometry.Endpoint endpoint){
        if(endpoint==null||owner.position().distanceToSqr(endpoint.feet())>radius(owner)*radius(owner)
                ||!owner.serverLevel().isPositionEntityTicking(BlockPos.containing(endpoint.feet()))||!PowerTargets.standable(owner,endpoint.feet()))return false;
        var middle=endpoint.feet().add(0,1,0);
        return PowerCombat.blockedEnd(owner.serverLevel(),owner,owner.getEyePosition(),middle).distanceToSqr(middle)<.001;
    }
    /** Selection comes only from the current native view; there is no coordinate packet or saved entitlement. */
    public static boolean select(ServerPlayer owner,int slot,boolean here){
        if(!permitted(owner)||slot<0||slot>3||slot>1&&!SansQualification.godQualified(owner))return false;
        Vec3 feet;
        if(here)feet=owner.position();
        else{
            Vec3 eye=owner.getEyePosition(),point=PowerCombat.blockedEnd(owner.serverLevel(),owner,eye,eye.add(owner.getLookAngle().scale(radius(owner))));
            BlockPos floor=BlockPos.containing(point.add(0,-.01,0));feet=new Vec3(floor.getX()+.5,floor.getY()+1,floor.getZ()+.5);
        }
        Vec3 normal=(here?owner.getLookAngle().scale(-1):owner.position().subtract(feet)).multiply(1,0,1);
        if(normal.lengthSqr()<.001)return false;
        var endpoint=new SansCorridorGeometry.Endpoint(feet,normal.normalize());if(!observedEndpoint(owner,endpoint))return false;
        var old=SELECTIONS.get(owner);var points=old!=null&&old.level()==owner.serverLevel()&&PowerCombat.isCurrentSession(owner,old.session())
                ?old.points().clone():new SansCorridorGeometry.Endpoint[4];points[slot]=endpoint;
        SELECTIONS.put(owner,new Selection(owner.serverLevel(),PowerCombat.castSession(owner),points));return true;
    }
    public static void clearSelection(ServerPlayer owner){SELECTIONS.remove(owner);}
    public static boolean consent(ServerPlayer player,boolean enabled){
        if(player==null||player.level().isClientSide||!player.server.isSameThread())return false;
        var saved=player.getPersistentData().getCompound("PlayerPersisted");saved.putBoolean("huntersgates_corridor_consent",enabled);
        player.getPersistentData().put("PlayerPersisted",saved);return true;
    }
    private static boolean consenting(ServerPlayer player){return player.getPersistentData().getCompound("PlayerPersisted").getBoolean("huntersgates_corridor_consent");}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){builder.define(APERTURES,new CompoundTag());}
    @Override protected boolean followsOwner(){return true;}
    @Override protected boolean initialize(FamilyExecution e){
        if(!(e.actor() instanceof ServerPlayer owner)||!permitted(owner)||!SansCombatStates.safeExit(owner)||LIVE.size()>=128)return false;
        if(e.level().getEntitiesOfClass(SansCorridorController.class,owner.getBoundingBox().inflate(128),c->c.ownedBy(owner)&&!c.isRemoved()).size()>0)return false;
        var selection=SELECTIONS.get(owner);if(selection==null||selection.level()!=e.level()||!PowerCombat.isCurrentSession(owner,selection.session()))return false;
        var selected=selection.points();var planned=new ArrayList<SansCorridorGeometry.Pair>();
        for(int i=0;i<4;i+=2){
            if(i==2&&selected[i]==null&&selected[i+1]==null)break;
            if(i==2&&!SansQualification.godQualified(owner)||!observedEndpoint(owner,selected[i])||!observedEndpoint(owner,selected[i+1]))return false;
            double separation=selected[i].feet().distanceTo(selected[i+1].feet());if(separation<2||separation>radius(owner)*2)return false;
            planned.add(new SansCorridorGeometry.Pair(new UUID(getUUID().getMostSignificantBits(),getUUID().getLeastSignificantBits()^(i/2)),selected[i],selected[i+1]));
        }
        if(planned.isEmpty())return false;
        int price=NativePercentRules.quote(net.solocraft.api.HunterMana.maximum(owner),10);
        if(price<=0||net.solocraft.api.HunterMana.current(owner)<(long)price*planned.size())return false;
        retained=e;pairs=List.copyOf(planned);setPos(owner.position());return validateFundedPlan(e);
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){
        return e.actor() instanceof ServerPlayer p&&permitted(p)&&e.planningValid()&&!pairs.isEmpty()
                &&(pairs.size()==1||SansQualification.godQualified(p))
                &&pairs.stream().allMatch(pair->observedEndpoint(p,pair.first())&&observedEndpoint(p,pair.second()));
    }
    private boolean active(){return admitted&&!isRemoved()&&fundedActive()&&leaseValid()&&validateFundedPlan(retained);}
    @Override protected void serverTick(FamilyExecution e,int age){
        if(!validateFundedPlan(e)){discard();return;}
        var owner=(ServerPlayer)e.actor();
        if(age==1){
            if(pairs.size()==2&&!e.spend("second_pair",0)){discard();return;}
            if(LIVE.size()>=128){discard();return;}admitted=true;LIVE.add(this);SELECTIONS.remove(owner);
        }
        if(age%20==0&&(!e.spend("upkeep",SansAutomaticControls.reserve(owner))
                ||pairs.size()==2&&!e.spend("second_upkeep",SansAutomaticControls.reserve(owner)))){discard();return;}
        if(age==1||age%4==0)publish(age);
        var current=new HashMap<UUID,Vec3>();int examined=0;
        for(var pair:pairs)for(boolean reverse:new boolean[]{false,true}){
            var entrance=reverse?pair.second():pair.first();var exit=reverse?pair.first():pair.second();
            var box=new AABB(entrance.feet().add(-3,-.2,-3),entrance.feet().add(3,4.2,3));
            for(var traveler:e.level().getEntitiesOfClass(LivingEntity.class,box,this::allowedTraveler)){
                if(++examined>16)break;
                Vec3 center=traveler.position().add(0,traveler.getBbHeight()/2,0),before=previous.get(traveler.getUUID());current.put(traveler.getUUID(),center);
                if(before==null)continue;Vec3 movement=center.subtract(before);if(movement.lengthSqr()<.00001||movement.lengthSqr()>9)continue;
                double at=SansCorridorGeometry.crossing(entrance,before,movement.normalize(),movement.length(),traveler.getBbWidth()/2);
                if(at>=0)travel(traveler,entrance,exit,before.add(movement.normalize().scale(at)));
            }
        }
        previous.clear();previous.putAll(current);
    }
    private boolean allowedTraveler(LivingEntity traveler){
        if(retained==null||!traveler.isAlive()||traveler.isRemoved()||traveler.isSpectator()||traveler.isPassenger()||traveler.isVehicle()
                ||traveler.getBbWidth()>=4||traveler.getBbHeight()>4||traveler.level()!=level())return false;
        var owner=(ServerPlayer)retained.actor();
        return traveler==owner||traveler instanceof ServerPlayer player&&consenting(player)&&PowerTargets.ally(owner,player)
                ||traveler instanceof ColossusBody body&&body.trialOwnedBy(owner);
    }
    private boolean travel(LivingEntity traveler,SansCorridorGeometry.Endpoint entrance,SansCorridorGeometry.Endpoint exit,Vec3 point){
        if(!active()||!allowedTraveler(traveler)||PowerOperations.externalMotionBlocked(traveler)
                ||PowerOperations.suppressed(traveler)||TournamentSuppression.limited(traveler)
                ||Math.abs(point.y-entrance.center().y)>2-traveler.getBbHeight()/2+.00001
                ||level().getGameTime()-LAST_TRAVEL.getOrDefault(traveler,Long.MIN_VALUE/2)<10)return false;
        if(traveler instanceof ServerPlayer player&&(EpicFightGuardBridge.isActionLocked(player)
                ||ParCoolTraversalBridge.isActionLocked(player)||SansShadowExchangeAccess.restricted(player)))return false;
        Vec3 center=SansCorridorGeometry.exitPoint(point,entrance,exit).add(exit.normal().scale(traveler.getBbWidth()/2+.15));
        Vec3 destination=center.add(0,-traveler.getBbHeight()/2,0);
        if(!PowerTargets.standable(traveler,destination)||traveler instanceof ColossusBody body&&!body.corridorReady((ServerPlayer)retained.actor(),destination))return false;
        if(!permitTravel(retained,traveler,destination))return false;
        Vec3 from=traveler.position();relocate(traveler,destination);LAST_TRAVEL.put(traveler,level().getGameTime());
        if(traveler==retained.actor())com.huntersandgates.progression.PowerMasteryEvents.teleported(traveler,from,destination,retained.lease());
        return true;
    }
    private static boolean permitTravel(FamilyExecution e,LivingEntity traveler,Vec3 destination){
        if(!e.paidSource()||!PowerTargets.standable(traveler,destination)||SansSpatialFields.blocksTeleport(e.actor(),traveler,destination,e.lease()))return false;
        var event=NeoForge.EVENT_BUS.post(new EntityTeleportEvent(traveler,destination.x,destination.y,destination.z));
        return !event.isCanceled()&&event.getTarget().distanceToSqr(destination)<.00001&&e.paidSource();
    }
    private static void relocate(LivingEntity traveler,Vec3 destination){
        if(traveler instanceof ServerPlayer player)player.connection.teleport(destination.x,destination.y,destination.z,player.getYRot(),player.getXRot());
        else traveler.teleportTo(destination.x,destination.y,destination.z);
        traveler.setDeltaMovement(Vec3.ZERO);traveler.fallDistance=0;traveler.hurtMarked=true;
    }
    public static boolean useClosest(ServerPlayer traveler){
        for(var source:List.copyOf(LIVE))if(source.level()==traveler.level()&&source.active()&&source.allowedTraveler(traveler))
            for(var pair:source.pairs)for(boolean reverse:new boolean[]{false,true}){
                var entry=reverse?pair.second():pair.first();var exit=reverse?pair.first():pair.second();
                if(traveler.position().distanceToSqr(entry.feet())<=6.25&&source.travel(traveler,entry,exit,entry.feet().add(0,traveler.getBbHeight()/2,0)))return true;
            }
        return false;
    }
    public static int close(ServerPlayer owner){int count=0;for(var source:List.copyOf(LIVE))if(source.ownedBy(owner)){source.discard();count++;}return count;}
    private static List<SansCorridorGeometry.Pair> ownedPairs(LivingEntity owner){
        var result=new ArrayList<SansCorridorGeometry.Pair>();
        for(var source:List.copyOf(LIVE))if(source.ownedBy(owner)&&source.active())for(var pair:source.pairs)if(result.size()<2)result.add(pair);
        return result;
    }
    public static SansCorridorGeometry.Trace trace(FamilyExecution source,Vec3 origin,Vec3 direction,double range,double width){
        return trace(source.actor(),source.lease(),origin,direction,range,width,Set.of(),source.paidSource());
    }
    /** Read-only fast path for existing finite projectiles; no route state or payment permission is issued. */
    public static boolean hasActiveRoute(LivingEntity owner,PowerEngine.StepLease lease){
        if(!(owner instanceof ServerPlayer player)||lease==null||!lease.valid(owner)
                ||!(NativeCastCommits.paidPlayerLease(player,lease)||lease.livePaidProfileSource(owner)))return false;
        var ability=PowerCatalog.get().abilities().get(lease.abilityId());
        return ability!=null&&ability.family().equals("sans")&&!ownedPairs(owner).isEmpty();
    }
    /** Original finite attacks retain their owner, lease, pierce set and native payment; no new hit is made here. */
    public static SansCorridorGeometry.Trace trace(LivingEntity owner,PowerEngine.StepLease lease,Vec3 origin,Vec3 direction,
                                                    double range,double width,Set<UUID> used){
        boolean paid=owner instanceof ServerPlayer player&&lease!=null
                &&(NativeCastCommits.paidPlayerLease(player,lease)||lease.livePaidProfileSource(owner));
        return trace(owner,lease,origin,direction,range,width,used,paid);
    }
    private static SansCorridorGeometry.Trace trace(LivingEntity owner,PowerEngine.StepLease lease,Vec3 origin,Vec3 direction,
                                                     double range,double width,Set<UUID> used,boolean paid){
        if(!(owner.level() instanceof ServerLevel level))throw new IllegalArgumentException("A corridor trace is server owned");
        var ability=lease==null?null:PowerCatalog.get().abilities().get(lease.abilityId());
        var pairs=paid&&lease!=null&&lease.valid(owner)&&ability!=null&&ability.family().equals("sans")?ownedPairs(owner):List.<SansCorridorGeometry.Pair>of();
        return SansCorridorGeometry.trace(origin,direction,range,width,pairs,used,
                (a,b)->PowerCombat.blockedEnd(level,owner,a,b),p->PowerCombat.isLoadedAndUnobstructed(level,owner,new AABB(p.subtract(width,width,width),p.add(width,width,width))));
    }
    /** A paid resisted impulse may cross a pair only within its existing total movement budget. */
    public static Vec3 displacedDestination(FamilyExecution source,LivingEntity target,Vec3 from,Vec3 requested){
        Vec3 delta=requested.subtract(from);double distance=delta.length();
        if(!source.paidSource()||distance<.05||target.isPassenger()||target.isVehicle()||target.getBbWidth()>=4||target.getBbHeight()>4)return requested;
        var trace=trace(source,from.add(0,target.getBbHeight()/2,0),delta.normalize(),distance,target.getBbWidth()/2);
        if(trace.pairs().isEmpty())return requested;Vec3 destination=trace.end().add(0,-target.getBbHeight()/2,0);
        return source.actor().distanceToSqr(destination)<=source.limits().range()*source.limits().range()&&permitTravel(source,target,destination)?destination:requested;
    }
    private void publish(int age){
        var points=new ListTag();for(var pair:pairs)for(var endpoint:List.of(pair.first(),pair.second())){
            var point=new CompoundTag();point.putDouble("x",endpoint.feet().x);point.putDouble("y",endpoint.feet().y);point.putDouble("z",endpoint.feet().z);
            point.putDouble("nx",endpoint.normal().x);point.putDouble("nz",endpoint.normal().z);points.add(point);
        }
        var frame=new CompoundTag();frame.put("points",points);frame.putInt("remaining",Math.max(0,400-age));entityData.set(APERTURES,frame);
    }
    public int visualRemaining(){return entityData.get(APERTURES).getInt("remaining");}
    public List<SansCorridorGeometry.Endpoint> visualEndpoints(){
        var points=entityData.get(APERTURES).getList("points",Tag.TAG_COMPOUND);if(points.size()>4)return List.of();
        var result=new ArrayList<SansCorridorGeometry.Endpoint>();
        for(int i=0;i<points.size();i++){var p=points.getCompound(i);try{
            result.add(new SansCorridorGeometry.Endpoint(new Vec3(p.getDouble("x"),p.getDouble("y"),p.getDouble("z")),new Vec3(p.getDouble("nx"),0,p.getDouble("nz"))));
        }catch(IllegalArgumentException invalid){return List.of();}}
        return List.copyOf(result);
    }
    @Override protected void cleanup(FamilyExecution e){admitted=false;LIVE.remove(this);entityData.set(APERTURES,new CompoundTag());previous.clear();}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){LIVE.clear();SELECTIONS.clear();LAST_TRAVEL.clear();}
}
