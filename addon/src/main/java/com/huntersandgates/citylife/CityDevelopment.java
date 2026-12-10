package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.behavior.VillagerPanicTrigger;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

/** Each enrolled city develops its own reserved shop and household-funded home.
 * Society owns demand, funding, workforce and custody;
 * InfrastructureGeneration owns every block write and final readiness. */
public final class CityDevelopment {
    private static final double WORK_ARRIVAL_RADIUS=.25;
    private static final int PROJECT_VISITS=8;
    // At most one transient claim per actually registered work body. Values
    // never retain the weak body key; invalidation and entity leave remove it.
    private static final Map<Villager,NativeMovementOwner> NATIVE_MOVEMENT=new WeakHashMap<>();
    private CityDevelopment(){}
    public static boolean serviceReady(ServerLevel level,String id){
        var f=InfrastructureServer.facility(level,id).orElse(null);
        if(f==null||!f.municipalDevelopmentLot())return true;
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))return false;
        var state=CityLifeService.state(level.getServer());var p=state==null?null:state.development(id);
        return p!=null&&MunicipalPowerService.bound(state,InfrastructureServer.planFor(level).orElse(null))&&p.facility.equals(id)&&p.commissioned&&p.cursor==p.steps&&p.repairIndex<0&&!p.cargoReturn&&p.cargoCount==0
                &&(f.municipalHousingLot()||state.business(id)!=null)&&state.property(id)!=null;
    }
    static boolean assigned(CityLifeState state,Civilian worker){
        return assignedProject(state,worker)!=null;
    }
    private static DevelopmentProject assignedProject(CityLifeState state,Civilian worker){
        return worker==null?null:state.developments().stream().filter(p->!p.commissioned&&worker.id.equals(p.worker)).findFirst().orElse(null);
    }
    static boolean eligible(CityLifeState state,Civilian worker,Business company){
        return worker!=null&&company!=null&&worker.job==Job.ENGINEER&&worker.health>=16&&worker.recoveryUntil<0
                &&company.employees.contains(worker.id)&&company.facility.equals(worker.workplace)
                &&(worker.routine==Routine.WORKING||worker.routine==Routine.COMMUTING)
                &&CityRepairCrew.incidentFree(state,worker)&&CityRepairProcurement.carriedJob(state,worker)==null
                &&state.repairs.values().stream().noneMatch(r->worker.id.equals(r.repairWorker));
    }
    static boolean sourceReady(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(source==null||!source.municipalRepairSupplier()||!InfrastructureServer.isReady(level,source.id()))return false;
        var p=state.property(source.id());return p!=null&&p.owner.equals(Owner.publicOwner(p.country))&&!p.locked&&p.renter==null&&state.business(p.id)!=null;
    }
    private record NativeMovementOwner(CityLifeState state,InfrastructurePlan plan,Civilian worker,
                                       DevelopmentProject project,InfrastructurePlan.Facility target,
                                       InfrastructurePlan.Facility source,List<DevelopmentBlueprint.Step> steps){}
    /** Native Brain locomotion yields only to this original local work duty.
     * Ordinary HOME/POI admission, AI, navigation and physics remain native. */
    public static boolean ownsNativeMovement(ServerLevel level,Mob entity){
        return nativeMovementOwner(level,entity)!=null;
    }
    private static NativeMovementOwner nativeMovementOwner(ServerLevel level,Mob entity){
        if(level==null||entity==null||entity.level()!=level||!level.getServer().isSameThread()
                ||!net.neoforged.fml.ModList.get().isLoaded("hunter_society")||!(entity instanceof Villager body))return null;
        var owner=NATIVE_MOVEMENT.get(body);
        if(owner==null)return null;
        if(!validNativeOwner(level,body,owner)){releaseNativeMovement(body);return null;}
        return owner;
    }
    private static boolean nativeEmergency(Villager body){
        var brain=body.getBrain();
        return VillagerPanicTrigger.isHurt(body)||VillagerPanicTrigger.hasHostile(body)
                ||brain.isActive(Activity.PANIC)||brain.isActive(Activity.PRE_RAID)
                ||brain.isActive(Activity.RAID)||brain.isActive(Activity.HIDE);
    }
    private static boolean validNativeOwner(ServerLevel level,Villager body,NativeMovementOwner owner){
        if(level==null||!level.getServer().isSameThread()||level!=level.getServer().overworld()
                ||body.level()!=level||!body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                ||level.getEntity(body.getUUID())!=body||!body.isAlive()||body.isRemoved()||body.isPassenger()
                ||body.isSleeping()||body.isNoAi()||body.isNoGravity()||body.getHealth()<16||nativeEmergency(body)
                ||!level.hasChunkAt(body.blockPosition()))return false;
        var state=CityLifeService.state(level.getServer());var plan=InfrastructureServer.planFor(level).orElse(null);
        if(state!=owner.state||plan!=owner.plan||!MunicipalPowerService.bound(state,plan)||state.reconstructionCommit)return false;
        var worker=owner.worker;var project=owner.project;
        if(state.civilian(body.getUUID())!=worker||project.commissioned||!worker.id.equals(project.worker)
                ||project.cursor==project.steps&&project.repairIndex<0&&project.cargoCount==0
                ||worker.routine!=Routine.WORKING||worker.trip!=null||!worker.destination.isEmpty()
                ||CityMedicalResponse.reserved(level.getServer(),state,worker)
                ||!eligible(state,worker,state.business(project.supplier))
                ||state.development(project.facility)!=project
                ||state.developments().stream().filter(p->!p.commissioned&&worker.id.equals(p.worker)).count()!=1)return false;
        var target=plan.facility(project.facility).orElse(null);var source=plan.facility(project.supplier).orElse(null);
        if(target==null||!target.equals(owner.target)||!java.util.Objects.equals(source,owner.source)
                ||!target.municipalDevelopmentLot()||!loaded(level,target)||!sourceReady(level,state,source)
                ||!worker.location.equals(project.anchor)&&!worker.location.equals(project.supplier)
                ||project.housing()!=target.municipalHousingLot()
                ||!java.util.Objects.equals(project.reservationFingerprint,plan.growthReservation(target.id())
                    .map(InfrastructurePlan.GrowthReservation::fingerprint).orElse(null)))return false;
        if(project.steps!=owner.steps.size()||project.cursor<0||project.cursor>project.steps
                ||project.repairIndex<-1||project.repairIndex>=project.cursor
                ||project.escrow<project.steps-project.cursor||project.cargoCount<0||project.cargoCount>DevelopmentPolicy.MAX_CARGO
                ||project.cargoCount==0&&!project.cargoItem.isEmpty()||project.cargoCount>0&&project.cargoItem.isEmpty())return false;
        return true;
    }
    private static void claimNativeMovement(ServerLevel level,CityLifeState state,Civilian worker,Villager body,
                                            DevelopmentProject project,InfrastructurePlan plan,InfrastructurePlan.Facility target,
                                            InfrastructurePlan.Facility source,List<DevelopmentBlueprint.Step> steps){
        if(level==null||body.level()!=level||!level.getServer().isSameThread())return;
        var owner=NATIVE_MOVEMENT.get(body);
        if(owner==null||owner.state!=state||owner.plan!=plan||owner.worker!=worker||owner.project!=project
                ||!owner.target.equals(target)||!owner.source.equals(source)){
            releaseNativeMovement(body);
            owner=new NativeMovementOwner(state,plan,worker,project,target,source,steps);
            NATIVE_MOVEMENT.put(body,owner);
        }
        if(!validNativeOwner(level,body,owner))releaseNativeMovement(body);
    }
    /** Retain only the exact independently admitted construction path during
     * vanilla sink retirement. Its ordinary memory/private-field cleanup runs. */
    public static boolean preservesNativePath(ServerLevel level,Mob entity,PathNavigation navigation){
        if(!(entity instanceof Villager body)||body.getNavigation()!=navigation)return false;
        var owner=nativeMovementOwner(level,body);
        return owner!=null&&validNativePath(level,body,owner,DevelopmentFloorApproach.existing(body),true);
    }
    private static boolean validNativePath(ServerLevel level,Villager body,NativeMovementOwner owner,
                                          DevelopmentFloorApproach.Intent intent,boolean inspectSpace){
        if(intent==null||intent.nativePath==null||body.getNavigation().getPath()!=intent.nativePath
                ||intent.project!=owner.project||intent.nativeState!=owner.state||intent.nativePlan!=owner.plan
                ||!intent.facility.equals(owner.target)||intent.nativeDestination==null
                ||!intent.nativeDestination.equals(intent.destination()))return false;
        var project=owner.project;
        return intent.nativeCursor==project.cursor&&intent.nativeRepairIndex==project.repairIndex
                &&intent.nativeEscrow==project.escrow&&intent.nativeCargoCount==project.cargoCount
                &&java.util.Objects.equals(intent.nativeCargoItem,project.cargoItem)&&intent.nativeCargoReturn==project.cargoReturn
                &&loadedApproach(level,body,intent.nativeDestination)
                &&exactPath(intent.nativePath,intent.nativeDestination)
                &&(!inspectSpace||CityLifeService.safeSpawn(level,intent.nativeDestination,body)
                    &&supportedPath(level,body,intent.nativePath));
    }
    private static void rememberNativePath(ServerLevel level,Villager body,net.minecraft.world.level.pathfinder.Path path){
        var owner=nativeMovementOwner(level,body);if(owner==null)return;
        var intent=DevelopmentFloorApproach.existing(body);
        if(body.getNavigation().getPath()!=path||intent==null||intent.project!=owner.project||!intent.facility.equals(owner.target)
                ||intent.destination()==null||!exactPath(path,intent.destination()))return;
        var project=owner.project;
        intent.nativeState=owner.state;intent.nativePlan=owner.plan;intent.nativePath=path;
        intent.nativeDestination=intent.destination().immutable();intent.nativeCursor=project.cursor;
        intent.nativeRepairIndex=project.repairIndex;intent.nativeEscrow=project.escrow;
        intent.nativeCargoCount=project.cargoCount;intent.nativeCargoItem=project.cargoItem;intent.nativeCargoReturn=project.cargoReturn;
    }
    /** A sink may already be stopped when construction loses authority. Retire
     * only our exact recorded route; never stop a foreign replacement path. */
    static void beforeNativeTick(Entity entity){
        if(!(entity instanceof Villager body)||!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        var intent=DevelopmentFloorApproach.existing(body);
        var owner=nativeMovementOwner(level,body);
        if(intent!=null&&intent.nativePath!=null&&(owner==null||!validNativePath(level,body,owner,intent,false)))
            DevelopmentFloorApproach.clear(body);
        if(owner==null)return;
        // Mob navigation runs before Brain. Retire an already-running sink
        // here, before it can queue another foreign movement or jump request.
        for(var behavior:body.getBrain().getRunningBehaviors())if(behavior instanceof MoveToTargetSink movement)
            movement.doStop(level,body,level.getGameTime());
    }
    static void releaseNativeMovement(Entity entity){
        if(!(entity instanceof Villager body)||!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        NATIVE_MOVEMENT.remove(body);
        var intent=DevelopmentFloorApproach.existing(body);
        if(intent!=null&&intent.nativePath!=null)DevelopmentFloorApproach.clear(body);
    }
    static boolean loaded(ServerLevel level,InfrastructurePlan.Facility f){
        var b=f.footprint();
        for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)
            for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)if(!level.hasChunk(x,z))return false;
        return true;
    }
    /** Include the prospective consumer in the same bounded allocation order.
     * Both existing consumers must have real commissioned intact observations. */
    static boolean spareUtilities(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility target){
        if(!target.municipalDevelopmentLot())return false;
        MunicipalPowerService.refresh(level,state,plan,target.site());MunicipalWaterService.refresh(level,state,plan,target.site());
        var cohort=plan.powerFacilities(target.site());
        if(cohort.stream().noneMatch(f->f.id().equals(target.id())))return false;
        var source=cohort.stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElse(null);
        if(source==null||!MunicipalPowerService.commissioned(level,state,source))return false;
        int power=MunicipalPowerService.capacity(state.municipalPowerObservation(source.id()));
        int water=state.municipalWaterObservation(source.id());if(power<0||water<0)return false;
        var powerRequests=new ArrayList<MunicipalUtilityAllocation.Request>();var waterRequests=new ArrayList<MunicipalUtilityAllocation.Request>();
        for(var f:cohort.stream().filter(x->MunicipalPowerFixtures.consumer(x))
                .sorted(Comparator.comparingInt((InfrastructurePlan.Facility f)->MunicipalPowerFixtures.priority(f.kind())).thenComparing(InfrastructurePlan.Facility::id)).toList()){
            if(!f.id().equals(target.id())&&f.municipalHousingLot()
                    &&(state.development(f.id())==null||!state.development(f.id()).commissioned))continue;
            if(!f.id().equals(target.id())&&(!MunicipalPowerService.commissioned(level,state,f)
                    ||state.municipalPowerObservation(f.id())!=1||state.municipalWaterObservation(f.id())!=1))return false;
            powerRequests.add(new MunicipalUtilityAllocation.Request(f.id(),MunicipalPowerFixtures.demand(f.kind())));
            waterRequests.add(new MunicipalUtilityAllocation.Request(f.id(),MunicipalWaterFixtures.demand(f.kind())));
        }
        return MunicipalUtilityAllocation.servesAll(power,powerRequests,target.municipalHousingPilot(),cohort.stream().anyMatch(InfrastructurePlan.Facility::municipalExpansionLot))
                &&MunicipalUtilityAllocation.servesAll(water,waterRequests,target.municipalHousingPilot(),cohort.stream().anyMatch(InfrastructurePlan.Facility::municipalExpansionLot));
    }
    static long realizedSales(CityLifeState state,InfrastructurePlan.Facility target){
        long total=0;for(var p:state.properties.values())if(p.country==target.countryId()&&p.city==target.cityId()
                &&Set.of("SUPERMARKET","RESTAURANT").contains(p.kind)){
            var b=state.business(p.id);if(b!=null)total=Math.min(CityLifeState.MAX_MONEY,total+Math.min(CityLifeState.MAX_MONEY-total,b.totalSales));
        }
        return total;
    }
    public static void advance(ServerLevel level,CityLifeState state,long cycle){
        if(state.reconstructionCommit)return;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!level.getServer().isSameThread()||!MunicipalPowerService.bound(state,plan))return;
        var lots=plan.powerFacilities().stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot)
                .sorted(Comparator.comparingInt(InfrastructurePlan.Facility::countryId)
                        .thenComparingInt(InfrastructurePlan.Facility::cityId)
                        .thenComparingInt(f->f.municipalHousingLot()?1:0).thenComparing(InfrastructurePlan.Facility::id)).toList();
        if(lots.isEmpty())return;
        // Bound expensive native blueprint inspections. Unloaded sites never
        // force a chunk and never prevent another loaded city's progress.
        // The saved cursor resumes fair inspection after an ordinary reload.
        int start=Math.floorMod(state.developmentCursor,lots.size()),examined=0,visited=0;
        boolean upgradeAdmitted=false;
        while(examined<lots.size()&&visited<PROJECT_VISITS){
            var target=lots.get((start+examined++)%lots.size());
            if(!loaded(level,target))continue;
            visited++;
            if(target.municipalHousingLot()){
                if(!state.commissionedDevelopment(target.countryId(),target.cityId()))continue;
                CityHousingDemand.advance(level,state,plan,target,cycle);
            }
            advanceProject(level,state,cycle,plan,target,state.development(target.id()));
            if(!upgradeAdmitted)upgradeAdmitted=CityBuildingUpgrade.admit(level,state,plan,target,cycle);
        }
        int next=(start+examined)%lots.size();
        if(state.developmentCursor!=next){state.developmentCursor=next;changed(level,state);}
        long beforeGrowth=state.changes();CityGrowthDevelopment.advance(level,state,plan,cycle);
        if(state.changes()!=beforeGrowth)changed(level,state);
    }
    /** Reject duplicate or saturated registration before opening escrow,
     * and recheck at commissioning. Existing paid projects keep custody. */
    static boolean registrationAvailable(CityLifeState state,String facility,boolean housing){
        // An admitted project already owns its future registry slot. Count
        // other unpaid projects before taking another city's commitment.
        var pending=state.developments().stream().filter(p->!p.commissioned&&!p.facility.equals(facility)).toList();
        return state.property(facility)==null&&state.business(facility)==null
                &&state.properties.size()+pending.size()<CityLifeState.MAX_PROPERTIES
                &&(housing||state.businesses.size()+pending.stream().filter(p->!p.housing()).count()<CityLifeState.MAX_BUSINESSES);
    }
    /** Shared native admission for new projects, including preflight before
     * an original household commits its savings. No new owner or route is
     * created here; normal travel still owns actual route admission. */
    private static InfrastructurePlan.Facility openingAnchor(ServerLevel level,CityLifeState state,InfrastructurePlan plan,
            InfrastructurePlan.Facility target,InfrastructurePlan.Facility source,List<DevelopmentBlueprint.Step> steps){
        var infrastructure=InfrastructureServer.checkpointFor(level).orElse(null);
        boolean housing=target.municipalHousingLot();
        long cost=DevelopmentPolicy.commitment(steps.size(),housing);
        if(infrastructure==null||!infrastructure.landReady(target.id())||!sourceReady(level,state,source)
                ||!registrationAvailable(state,target.id(),housing)
                ||state.publicBalance(source.countryId())<cost+100||!loaded(level,target)
                ||!spareUtilities(level,state,plan,target)||!InfrastructureGeneration.developmentClear(level,target,steps,0))return null;
        if(target.municipalExpansionLot()){
            var reservation=plan.growthReservation(target.id()).orElse(null);
            return reservation!=null&&InfrastructureGrowthPlanner.accessReady(level,reservation)
                    ?plan.facility(reservation.anchor()).orElse(null):null;
        }
        return plan.bySite(target.site()).stream().filter(f->!f.id().equals(target.id())&&InfrastructureServer.isReady(level,f.id())
                &&state.property(f.id())!=null&&!state.property(f.id()).locked&&state.property(f.id()).renter==null
                &&f.entrance().distSqr(target.entrance())<=96*96)
                .min(Comparator.comparingDouble((InfrastructurePlan.Facility f)->f.entrance().distSqr(target.entrance())).thenComparing(InfrastructurePlan.Facility::id)).orElse(null);
    }
    static boolean housingOpeningReady(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility target){
        return !state.reconstructionCommit&&target.municipalHousingLot()&&state.development(target.id())==null
                &&state.developments().size()<CityLifeState.MAX_DEVELOPMENTS
                &&state.publicBalance(target.countryId())<=CityLifeState.MAX_MONEY-CityLifeState.price("HOUSE")
                &&openingAnchor(level,state,plan,target,plan.repairSupplier(target.site()).orElse(null),DevelopmentBlueprint.steps(target))!=null;
    }
    private static void advanceProject(ServerLevel level,CityLifeState state,long cycle,InfrastructurePlan plan,
                                       InfrastructurePlan.Facility target,DevelopmentProject project){
        var infrastructure=InfrastructureServer.checkpointFor(level).orElse(null);
        if(infrastructure==null||!infrastructure.landReady(target.id()))return;
        var source=plan.repairSupplier(target.site()).orElse(null);
        if(!sourceReady(level,state,source))return;
        boolean housing=target.municipalHousingLot();var steps=DevelopmentBlueprint.steps(target);
        if(project==null){
            long sales=housing?0:realizedSales(state,target),cost=DevelopmentPolicy.commitment(steps.size(),housing);
            long required=target.municipalExpansionLot()?CityGrowthDevelopment.nextRetailSales(state,source):DevelopmentPolicy.SALES_THRESHOLD;
            if(housing?!state.canCommissionHousing(target.id(),target.countryId(),target.cityId()):required<0||sales<required)return;
            var anchor=openingAnchor(level,state,plan,target,source,steps);
            if(anchor==null)return;
            project=new DevelopmentProject(target.id(),source.id(),anchor.id(),sales,cycle,steps.size(),housing?state.housing(target.id()).household:null,
                    plan.growthReservation(target.id()).map(InfrastructurePlan.GrowthReservation::fingerprint).orElse(null));
            if(!state.addDevelopment(project))return;
            state.publicFunds.put(source.countryId(),state.publicBalance(source.countryId())-cost);
            changed(level,state);
        }
        if(!project.facility.equals(target.id())||!project.supplier.equals(source.id())||project.steps!=steps.size()||project.housing()!=housing
                ||!java.util.Objects.equals(project.reservationFingerprint,plan.growthReservation(target.id()).map(InfrastructurePlan.GrowthReservation::fingerprint).orElse(null)))return;
        if(!project.commissioned)refreshDamage(level,state,project,steps);
        if(project.commissioned){
            // Recreate only a missing infrastructure receipt after the real
            // completed blueprint is observed; never regenerate paid cells.
            if(InfrastructureGeneration.developmentClear(level,target,steps,steps.size()))infrastructure.markDevelopmentComplete(target.id());
            return;
        }
        if(project.cursor==project.steps&&project.repairIndex<0&&project.cargoCount==0){
            if(!spareUtilities(level,state,plan,target)||!InfrastructureGeneration.developmentClear(level,target,steps,steps.size())
                    ||!registrationAvailable(state,target.id(),housing)
                    ||housing&&!state.canCommissionHousing(target.id(),target.countryId(),target.cityId())
                    ||state.publicBalance(source.countryId())>CityLifeState.MAX_MONEY-project.escrow)return;
            long capital=project.escrow;
            state.publicFunds.put(source.countryId(),state.publicBalance(source.countryId())+capital);project.escrow=0;
            if(!state.registerFacility(target.id(),target.kind().name(),target.countryId(),target.cityId(),target.address()))
                throw new IllegalStateException("Development registration rejected after admitted funding");
            if(housing){
                if(!state.settleHousingDeed(target.id()))throw new IllegalStateException("Housing deed rejected after admitted reservation");
            }else state.business(target.id()).stock.clear();
            release(state,project);project.commissioned=true;
            infrastructure.markDevelopmentComplete(target.id());changed(level,state);return;
        }
        var company=state.business(source.id());
        if(project.worker!=null&&!eligible(state,state.civilian(project.worker),company)&&project.cargoCount==0)release(state,project);
        if(project.worker==null){
            var worker=company.employees.stream().map(state::civilian).filter(c->eligible(state,c,company)&&!assigned(state,c)&&c.trip==null&&c.destination.isEmpty()
                    &&c.routine==Routine.WORKING&&c.location.equals(source.id())).min(Comparator.comparing(Civilian::id)).orElse(null);
            if(worker!=null){project.worker=worker.id;changed(level,state);}
        }
    }
    private static void release(CityLifeState state,DevelopmentProject project){
        if(project.worker!=null){var worker=state.civilian(project.worker);if(worker!=null){worker.lastRoutineSlot=-1;if(worker.trip==null)worker.destination="";}}
        project.worker=null;state.changed();
    }
    /** Yield only idle-handed source attendance to an original hardware
     * repair with finished stock or a complete finite native production path.
     * Both existing assignment owners change together; the
     * repair reservation prevents ordinary development from reacquiring this
     * engineer until repair releases it. Project and material custody stay put. */
    static Civilian yieldForWorkshopAssetRepair(ServerLevel level,CityLifeState state,RepairJob job,Business company){
        var source=MunicipalWorkshopAssets.readyWork(level,state,job,company);
        if(source==null)return null;
        for(var project:state.developments()){
            if(project.commissioned||project.worker==null||!source.id().equals(project.supplier)
                    ||project.cargoCount!=0||!project.cargoItem.isEmpty()||project.cargoReturn)continue;
            var target=InfrastructureServer.facility(level,project.facility).orElse(null);
            if(target==null||!target.municipalDevelopmentLot())continue;
            var steps=DevelopmentBlueprint.steps(target);int index=workIndex(project);
            if(project.steps!=steps.size()||index<0||index>=steps.size())continue;
            var worker=state.civilian(project.worker);
            if(!eligible(state,worker,company)||worker.trip!=null||!worker.destination.isEmpty()
                    ||worker.routine!=Routine.WORKING||!source.id().equals(worker.location)
                    ||state.developments().stream().anyMatch(other->other!=project&&worker.id.equals(other.worker)))continue;
            var body=CityLifeService.transitBody(level,worker.id);
            if(body==null||level.getEntity(worker.id)!=body
                    ||!CityRepairCrew.present(level,body,source,MunicipalRepairSupply.locker(source))
                        &&!CityRepairCrew.present(level,body,source,MunicipalRepairProduction.bench(source))
                        &&!CityRepairCrew.present(level,body,source,MunicipalOreYard.furnace(source)))continue;
            project.worker=null;
            job.repairWorker=worker.id;
            worker.lastRoutineSlot=-1;changed(level,state);
            DevelopmentFloorApproach.clear(body);body.getNavigation().stop();
            return worker;
        }
        return null;
    }
    static boolean duty(ServerLevel level,CityLifeState state,Civilian worker){
        if(state.reconstructionCommit)return assigned(state,worker);
        if(!assigned(state,worker))return false;
        var p=assignedProject(state,worker);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||!eligible(state,worker,state.business(p.supplier)))return false;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(worker.trip==null){
            var target=plan.facility(p.facility).orElse(null);
            if(target==null)return false;
            var steps=DevelopmentBlueprint.steps(target);refreshDamage(level,state,p,steps);
            String destination=p.cargoCount>0&&!returnCargo(p,steps)?p.anchor:p.supplier;
            if(worker.location.equals(destination)&&worker.destination.isEmpty())worker.routine=Routine.WORKING;
            else{worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,destination);}
        }
        state.changed();return true;
    }
    static boolean physicalResponse(ServerLevel level,CityLifeState state,Civilian worker,Villager body){
        if(state.reconstructionCommit)return assigned(state,worker);
        if(nativeEmergency(body)){releaseNativeMovement(body);return false;}
        if(!assigned(state,worker)||worker.trip!=null||body.isPassenger()||!body.isAlive()||level.getEntity(worker.id)!=body){DevelopmentFloorApproach.clear(body);return false;}
        var p=assignedProject(state,worker);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||!eligible(state,worker,state.business(p.supplier))){DevelopmentFloorApproach.clear(body);return false;}
        if(!worker.destination.isEmpty()){DevelopmentFloorApproach.clear(body);body.getNavigation().stop();return true;}
        var target=plan.facility(p.facility).orElse(null);var source=plan.facility(p.supplier).orElse(null);
        if(target==null||!sourceReady(level,state,source)){DevelopmentFloorApproach.clear(body);return true;}
        var steps=DevelopmentBlueprint.steps(target);refreshDamage(level,state,p,steps);
        claimNativeMovement(level,state,worker,body,p,plan,target,source,steps);
        if(returnCargo(p,steps)){
            if(!worker.location.equals(source.id())){DevelopmentFloorApproach.clear(body);return true;}
            var stock=MunicipalRepairSupply.storage(level,state,source);var pos=MunicipalRepairSupply.locker(source);
            if(stock!=null&&CityRepairCrew.present(level,body,source,pos))returnToSource(level,state,p,source,stock);
            return navigateSupply(level,worker,body,p,target,source,pos);
        }
        if(p.cargoCount==0){
            if(!worker.location.equals(source.id())||p.cursor>=steps.size()&&p.repairIndex<0){DevelopmentFloorApproach.clear(body);return true;}
            // Finish returning the original producer's held concrete before
            // a new delivery or changed target can hide its native custody.
            if(MunicipalConcreteSupply.active(state,source)){
                var recovery=MunicipalRawSupply.developmentTask(level,state,p,source,worker);
                if(recovery!=null&&recovery.kind()==MunicipalRawSupply.Kind.HARDEN){
                    MunicipalRawSupply.workDevelopment(level,state,p,source,worker);
                    return navigateSupply(level,worker,body,p,target,source,recovery.position());
                }
                DevelopmentFloorApproach.clear(body);return true;
            }
            // No new cargo is acquired while retained fragments or changed
            // paid cells hold the original whole-lot inspection.
            if(!InfrastructureGeneration.developmentClear(level,target,steps,p.cursor,p.repairIndex)){DevelopmentFloorApproach.clear(body);return true;}
            var stock=MunicipalRepairSupply.storage(level,state,source);var pos=MunicipalRepairSupply.locker(source);
            var wanted=steps.get(workIndex(p)).item();
            String product=BuiltInRegistries.ITEM.getKey(wanted).toString();
            if(stock!=null&&MunicipalRawSupply.count(MunicipalRawSupply.snapshot(stock),wanted)==0){
                if(MunicipalRepairProduction.available(level,state,source,product)){
                    MunicipalRepairProduction.produceDevelopment(level,state,p,source,worker,product);
                    return navigateSupply(level,worker,body,p,target,source,MunicipalRepairProduction.bench(source));
                }
                var raw=MunicipalRawSupply.developmentTask(level,state,p,source,worker);
                if(raw!=null){
                    MunicipalRawSupply.workDevelopment(level,state,p,source,worker);
                    return navigateSupply(level,worker,body,p,target,source,raw.position());
                }
            }
            if(stock!=null&&CityRepairCrew.present(level,body,source,pos)){
                int desired=p.repairIndex>=0?1:0;
                if(p.repairIndex<0)for(int i=p.cursor;i<steps.size()&&steps.get(i).item()==wanted&&desired<DevelopmentPolicy.MAX_CARGO;i++)desired++;
                collectFromSource(level,state,p,source,stock,wanted,desired);
            }
            return navigateSupply(level,worker,body,p,target,source,pos);
        }
        if(!worker.location.equals(p.anchor)||p.cursor>=steps.size()&&p.repairIndex<0){DevelopmentFloorApproach.clear(body);return true;}
        var step=steps.get(workIndex(p));
        if(!p.cargoItem.equals(BuiltInRegistries.ITEM.getKey(step.item()).toString())){DevelopmentFloorApproach.clear(body);return true;}
        worker.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        if(present(level,body,step.position())&&clearsWork(body.getBoundingBox(),step)){
            // Native onGround can still describe the preceding vertical
            // collision after horizontal movement has cleared a ledge. Paid
            // work requires a real current footprint contact as well. Keep
            // the stationary supported pre-physics component allowance.
            if(!actualFootContact(level,body)||!body.onGround()&&(Math.abs(body.getY()-body.getBlockY())>=.01
                    ||body.getDeltaMovement().lengthSqr()!=0||!CityLifeService.safeSpawn(level,body.blockPosition(),body)))return true;
            DevelopmentFloorApproach.clear(body);
            body.getNavigation().stop();body.getLookControl().setLookAt(step.position().getX()+.5,step.position().getY()+.5,step.position().getZ()+.5);
            long tick=level.getGameTime();var company=state.business(source.id());
            if(tick<=p.lastBuildTick||p.lastBuildTick>=0&&tick-p.lastBuildTick<20||company.cash>=CityLifeState.MAX_MONEY
                    ||p.repairIndex>=0&&state.publicBalance(source.countryId())<1
                    ||!spareUtilities(level,state,plan,target)||!InfrastructureGeneration.developmentClear(level,target,steps,p.cursor,p.repairIndex))return true;
            var attempt=InfrastructureGeneration.developmentAttempt(level,target,step);
            // Share the existing reconstruction commit guard: a native
            // callback cannot enter another automatic/sponsored repair or
            // development work pass and consume the same treasury/provider.
            state.reconstructionCommit=true;
            String reservedItem=p.cargoItem;
            p.cargoCount--;if(p.cargoCount==0)p.cargoItem="";
            try{
                if(attempt.write()==InfrastructureGeneration.DevelopmentWriteOutcome.COMPLETED){
                    if(p.repairIndex>=0){
                        state.publicFunds.put(source.countryId(),state.publicBalance(source.countryId())-1);p.repairIndex=-1;
                    }else{p.cursor++;p.escrow--;}
                    p.lastBuildTick=tick;company.cash++;
                    state.payWork(worker.id,CityLifeService.cycle(level.getServer()));
                }
            }finally{
                try{
                    if(attempt.outcome()==InfrastructureGeneration.DevelopmentWriteOutcome.ROLLED_BACK){
                        p.cargoCount++;p.cargoItem=reservedItem;
                    }
                    changed(level,state);
                }finally{state.reconstructionCommit=false;}
            }
            return true;
        }
        navigate(level,body,target,step.position(),p,step);return true;
    }
    private static void collectFromSource(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                          InfrastructurePlan.Facility source,BarrelBlockEntity stock,Item wanted,int desired){
        if(state.reconstructionCommit||project.cargoCount!=0||desired<=0)return;
        for(int slot=0;slot<stock.getContainerSize();slot++){
            var actual=stock.getItem(slot);if(!MunicipalRepairSupply.matches(actual,wanted))continue;
            var before=actual.copy();int amount=Math.min(desired,before.getCount());
            state.reconstructionCommit=true;boolean transferred=false;
            try{
                if(MunicipalRepairSupply.storage(level,state,source)!=stock||stock.getItem(slot)!=actual
                        ||!ItemStack.matches(actual,before))return;
                // Native removeItem notifies before returning its result. Move
                // the actual plain stack and settle original cargo first, so
                // even a throwing/reentrant notification sees one custody.
                actual.shrink(amount);project.cargoItem=BuiltInRegistries.ITEM.getKey(wanted).toString();project.cargoCount=amount;
                transferred=true;stock.setChanged();
            }finally{
                try{if(transferred)changed(level,state);}finally{state.reconstructionCommit=false;}
            }
            return;
        }
    }
    private static void returnToSource(ServerLevel level,CityLifeState state,DevelopmentProject project,
                                       InfrastructurePlan.Facility source,BarrelBlockEntity stock){
        if(state.reconstructionCommit||project.cargoCount<=0)return;
        String itemId=project.cargoItem;var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId));
        var before=MunicipalRawSupply.snapshot(stock);var after=new ArrayList<>(before);
        if(!MunicipalRawSupply.insert(after,new ItemStack(item,project.cargoCount))||!MunicipalRawSupply.unchanged(stock,before))return;
        state.reconstructionCommit=true;boolean transferred=false;
        try{
            for(int slot=0;slot<before.size();slot++){
                if(ItemStack.matches(before.get(slot),after.get(slot)))continue;
                if(MunicipalRepairSupply.storage(level,state,source)!=stock||!project.cargoItem.equals(itemId))return;
                var actual=stock.getItem(slot);if(!ItemStack.matches(actual,before.get(slot)))return;
                int amount=after.get(slot).getCount()-before.get(slot).getCount();
                if(amount<=0||amount>project.cargoCount)return;
                // Capacity is preflighted for the entire lot. Each actual
                // native handoff has its own cargo settlement before its
                // notification; a later failure retains only the remainder.
                project.cargoCount-=amount;
                if(project.cargoCount==0){
                    project.cargoItem="";
                    if(project.cargoReturn){project.cargoReturn=false;project.repairIndex=-1;}
                }
                transferred=true;
                if(actual.isEmpty()){
                    // The original native setter installs this plain stack
                    // before setChanged can call another owner or throw.
                    stock.setItem(slot,after.get(slot).copy());
                }else{actual.grow(amount);stock.setChanged();}
            }
        }finally{
            try{if(transferred)changed(level,state);}finally{state.reconstructionCommit=false;}
        }
    }
    private static int workIndex(DevelopmentProject project){return project.repairIndex>=0?project.repairIndex:project.cursor;}
    private static boolean returnCargo(DevelopmentProject project,List<DevelopmentBlueprint.Step> steps){
        if(project.cargoCount==0)return false;if(project.cargoReturn)return true;int index=workIndex(project);
        return index>=steps.size()||!project.cargoItem.equals(BuiltInRegistries.ITEM.getKey(steps.get(index).item()).toString());
    }
    /** A missing original installed step creates new material demand without
     * undoing its already settled cursor or creating fresh escrow. Partial
     * two-cell doors and foreign replacements hold the project for inspection. */
    private static void refreshDamage(ServerLevel level,CityLifeState state,DevelopmentProject project,List<DevelopmentBlueprint.Step> steps){
        if(state.reconstructionCommit||project.commissioned||project.cargoReturn&&project.cargoCount>0)return;
        int missing=-1;
        for(int i=0;i<project.cursor;i++){
            var step=steps.get(i);
            if(step.cells().stream().anyMatch(c->!level.hasChunkAt(c.position())))return;
            if(step.cells().stream().allMatch(c->DevelopmentBlueprint.matchesInstalled(level.getBlockState(c.position()),c.state())
                    &&(!c.state().hasBlockEntity()||level.getBlockEntity(c.position())!=null)))continue;
            if(step.cells().stream().allMatch(c->level.getBlockState(c.position()).isAir()&&level.getBlockEntity(c.position())==null)){missing=i;break;}
            return;
        }
        if(project.repairIndex!=missing){
            // External restoration can retire a requested repair while its
            // real item is still carried, including after the final build
            // cursor. Retain that exact repair receipt until physical return.
            if(project.repairIndex>=0&&project.cargoCount>0){project.cargoReturn=true;changed(level,state);return;}
            project.repairIndex=missing;
            if(missing>=0&&project.cargoCount>0&&!project.cargoItem.equals(BuiltInRegistries.ITEM.getKey(steps.get(missing).item()).toString()))
                project.cargoReturn=true;
            changed(level,state);
        }
    }
    private static boolean present(ServerLevel level,Villager body,BlockPos target){
        if(!level.hasChunkAt(target)||body.distanceToSqr(Vec3.atCenterOf(target))>36)return false;
        for(int x=Math.floorDiv(Math.min(body.getBlockX(),target.getX()),16);x<=Math.floorDiv(Math.max(body.getBlockX(),target.getX()),16);x++)
            for(int z=Math.floorDiv(Math.min(body.getBlockZ(),target.getZ()),16);z<=Math.floorDiv(Math.max(body.getBlockZ(),target.getZ()),16);z++)if(!level.hasChunk(x,z))return false;
        var hit=level.clip(new ClipContext(body.getEyePosition(),Vec3.atCenterOf(target),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(target);
    }
    private static void navigate(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block){
        navigate(level,body,target,block,null);
    }
    private static void navigate(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block,Object project){
        navigate(level,body,target,block,project,null);
    }
    private static void navigate(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block,Object project,DevelopmentBlueprint.Step step){
        // Native ground navigation cannot update a path during a jump. A
        // temporary null query must not retire an already committed route.
        if(!body.onGround())return;
        if(!loaded(level,target)){DevelopmentFloorApproach.clear(body);body.getNavigation().stop();return;}
        var approach=DevelopmentFloorApproach.current(body,project,target,block);
        boolean reconsider=approach==null||approach.destination()==null;
        if(approach!=null&&approach.destination()!=null){
            if(approach.arrived(body))reconsider=true;
            else if(!clearsWork(bodyBoxAt(body,approach.destination()),step)){approach.invalidate();reconsider=true;}
            else if(travelToWork(level,body,approach.destination()))return;
            else{approach.invalidate();reconsider=true;}
        }
        // Keep an admitted intermediate endpoint through ordinary updates.
        // Final-stance searches resume at actual intermediate arrival, while
        // an invalid native route causes only a bounded floor-route replan.
        if(reconsider){
            BlockPos best=workStance(level,body,target,block,step);
            if(best!=null){
                // Direct admission must belong to the same transient intent
                // as intermediate approaches. Otherwise the next update
                // searches again even while its valid native route is active.
                if(approach==null)approach=DevelopmentFloorApproach.create(body,project,target,block,WORK_ARRIVAL_RADIUS);
                approach.finishAt(best);
                if(travelToWork(level,body,best))return;
                approach.invalidate();
            }
        }
        if(approach==null)approach=DevelopmentFloorApproach.create(body,project,target,block,WORK_ARRIVAL_RADIUS);
        // A supplier can lie outside the bounded worksite floor graph. When
        // no supported final route exists, approach the original entrance
        // first. This is only an endpoint: native navigation still has to
        // find and install its exact supported path, and the body must arrive.
        if(!target.footprint().contains(body.getBlockX(),body.getBlockZ())){
            var entrance=target.entrance();
            if(loadedApproach(level,body,entrance)&&CityLifeService.safeSpawn(level,entrance,body)){
                var path=body.getNavigation().createPath(entrance,0);
                if(path!=null&&exactPath(path,entrance)&&supportedPath(level,body,path)){
                    approach.finishAt(entrance);
                    if(travelToWork(level,body,entrance))return;
                    approach.invalidate();
                }
            }
            body.getNavigation().stop();return;
        }
        var candidates=workCandidates(level,body,target,block,false,step);
        // Paid work can leave the actual body on a stair or furniture edge
        // above the floor graph, just as a return to the supplier can. Only
        // after its retained and direct work routes fail, select an adjacent
        // clear floor landing connected to a valid work stance. The same
        // contact, native path and travel owner still perform the descent.
        double drop=body.getY()-(target.groundY()+1);
        if(drop>.01&&drop<=1&&actualFootContact(level,body)){
            var landing=approach.landing(level,body,candidates,path->supportedPath(level,body,path)
                    &&clearsWork(bodyBoxAt(body,path.getTarget()),step));
            if(landing!=null){
                approach.finishAt(landing);
                if(travelToWork(level,body,landing))return;
                approach.invalidate();
            }
        }
        BlockPos best=approach.select(level,body,candidates,path->supportedPath(level,body,path));
        if(best==null){body.getNavigation().stop();return;}
        if(!travelToWork(level,body,best))approach.invalidate();
    }
    /** Empty or invalidated cargo still needs a real return to its public
     * supplier. A distant locker can exceed native exact-path reach while
     * the unfinished interior also contains unsafe shortcut supports. Reuse
     * the existing bounded floor intent to leave this reserved building, then
     * its supplier's original entrance; every segment is an actual native path. */
    private static boolean navigateSupply(ServerLevel level,Civilian worker,Villager body,DevelopmentProject project,
                                          InfrastructurePlan.Facility site,InfrastructurePlan.Facility source,BlockPos point){
        worker.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        if(!body.onGround())return true;
        if(CityRepairCrew.present(level,body,source,point)){
            DevelopmentFloorApproach.clear(body);return CityRepairCrew.navigate(level,worker,body,source,point);
        }
        if(!loadedApproach(level,body,point)){body.getNavigation().stop();return true;}
        var approach=DevelopmentFloorApproach.current(body,project,site,point);
        if(approach!=null&&approach.destination()!=null){
            if(!approach.arrived(body)){
                if(travelToWork(level,body,approach.destination()))return true;
                approach.invalidate();
            }
        }
        // The Crew boolean is ownership, not a successful path receipt. Check
        // its actual installed route before retaining a final supply stance.
        CityRepairCrew.navigate(level,worker,body,source,point);
        var installed=body.getNavigation().getPath();
        if(installed!=null&&exactPath(installed,installed.getTarget())&&supportedPath(level,body,installed)){
            if(approach==null)approach=DevelopmentFloorApproach.create(body,project,site,point,WORK_ARRIVAL_RADIUS);
            approach.finishAt(installed.getTarget());
            retireOccupiedRoundedStart(level,body,installed);
            rememberNativePath(level,body,installed);return true;
        }
        body.getNavigation().stop();
        if(approach==null)approach=DevelopmentFloorApproach.create(body,project,site,point,WORK_ARRIVAL_RADIUS);
        if(site.footprint().contains(body.getBlockX(),body.getBlockZ())
                &&body.distanceToSqr(Vec3.atBottomCenterOf(site.entrance()))>WORK_ARRIVAL_RADIUS*WORK_ARRIVAL_RADIUS){
            if(!loaded(level,site))return true;
            // A grounded body may be on original furniture above the bounded
            // floor graph. Try the actual entrance path before asking that
            // graph for intermediate floor endpoints; every native node still
            // has to satisfy the same support and collision admission.
            var exit=site.entrance();
            if(CityLifeService.safeSpawn(level,exit,body)){
                var direct=body.getNavigation().createPath(exit,0);
                if(direct!=null&&exactPath(direct,exit)&&supportedPath(level,body,direct)){
                    approach.finishAt(exit);
                    if(travelToWork(level,body,exit))return true;
                    approach.invalidate();
                }
            }
            // A rejected long shortcut cannot strand an already supported
            // body one block above this floor. Select only an adjacent clear
            // landing connected to the same original exit, then let native
            // navigation perform the actual descent before floor routing.
            double drop=body.getY()-(site.groundY()+1);
            if(drop>.01&&drop<=1&&actualFootContact(level,body)){
                var landing=approach.landing(level,body,List.of(exit),path->supportedPath(level,body,path));
                if(landing!=null){
                    approach.finishAt(landing);
                    if(travelToWork(level,body,landing))return true;
                    approach.invalidate();
                }
            }
            var endpoint=approach.select(level,body,List.of(site.entrance()),path->supportedPath(level,body,path));
            if(endpoint!=null&&!travelToWork(level,body,endpoint))approach.invalidate();
            return true;
        }
        var entrance=source.entrance();
        if(body.distanceToSqr(Vec3.atBottomCenterOf(entrance))<=WORK_ARRIVAL_RADIUS*WORK_ARRIVAL_RADIUS
                ||!loadedApproach(level,body,entrance)||!CityLifeService.safeSpawn(level,entrance,body))return true;
        var path=body.getNavigation().createPath(entrance,0);
        if(path!=null&&exactPath(path,entrance)&&supportedPath(level,body,path)){
            approach.finishAt(entrance);
            if(!travelToWork(level,body,entrance))approach.invalidate();
        }
        return true;
    }
    private static boolean loadedApproach(ServerLevel level,Villager body,BlockPos destination){
        int minX=Math.min(body.getBlockX(),destination.getX())-8,maxX=Math.max(body.getBlockX(),destination.getX())+8;
        int minZ=Math.min(body.getBlockZ(),destination.getZ())-8,maxZ=Math.max(body.getBlockZ(),destination.getZ())+8;
        if(maxX-minX>256||maxZ-minZ>256)return false;
        for(int x=Math.floorDiv(minX,16);x<=Math.floorDiv(maxX,16);x++)for(int z=Math.floorDiv(minZ,16);z<=Math.floorDiv(maxZ,16);z++)
            if(!level.hasChunk(x,z))return false;
        return true;
    }
    private static boolean travelToWork(ServerLevel level,Villager body,BlockPos destination){
        // A reachability query updates native target caching without replacing
        // the active route. Installation still belongs to the travel owner.
        if(!CityLifeService.safeSpawn(level,destination,body)){body.getNavigation().stop();return false;}
        var path=body.getNavigation().getPath();
        if(path!=null&&(!exactPath(path,destination)||!supportedPath(level,body,path)))body.getNavigation().stop();
        HunterCityTravel.navigateTransit(level,body,destination,WORK_ARRIVAL_RADIUS);
        var installed=body.getNavigation().getPath();
        if(installed!=null){
            if(exactPath(installed,destination)&&supportedPath(level,body,installed)){
                retireOccupiedRoundedStart(level,body,installed);
                rememberNativePath(level,body,installed);return true;
            }
            body.getNavigation().stop();return false;
        }
        if(body.distanceToSqr(Vec3.atBottomCenterOf(destination))<=WORK_ARRIVAL_RADIUS*WORK_ARRIVAL_RADIUS)return true;
        // Classify the existing travel owner's traffic/chunk holds without
        // selecting another path or retiring a still legitimate endpoint.
        if(!com.huntersandgates.transport.roads.RoadFurnitureServer.mayCross(level,body.position(),Vec3.atBottomCenterOf(destination)))return true;
        int minX=Math.min(body.getBlockX(),destination.getX())-8,maxX=Math.max(body.getBlockX(),destination.getX())+8;
        int minZ=Math.min(body.getBlockZ(),destination.getZ())-8,maxZ=Math.max(body.getBlockZ(),destination.getZ())+8;
        if(maxX-minX>256||maxZ-minZ>256)return true;
        for(int x=Math.floorDiv(minX,16);x<=Math.floorDiv(maxX,16);x++)for(int z=Math.floorDiv(minZ,16);z<=Math.floorDiv(maxZ,16);z++)
            if(!level.hasChunk(x,z))return true;
        return false;
    }
    /** A rounded stair node can describe the contact already under this body,
     * not a place it must first enter. Native MoveControl jumps when the body
     * center enters that stair cell below the shape's top, even when the next
     * wanted point is lower. After the original travel owner installs its
     * independently admitted path, retire only that occupied anchor before a
     * native tick can follow it. Coordinates, endpoint and native physics stay
     * unchanged; the next lower node is still unfinished and must be reached. */
    private static boolean retireOccupiedRoundedStart(ServerLevel level,Villager body,net.minecraft.world.level.pathfinder.Path path){
        if(body==null||path==null||body.getNavigation().getPath()!=path||!roundedStartDepartureClear(level,body,path))return false;
        path.advance();return true;
    }
    private static boolean roundedStartDepartureClear(ServerLevel level,Villager body,net.minecraft.world.level.pathfinder.Path path){
        if(level==null||body==null||path==null||body.level()!=level||!level.getServer().isSameThread()
                ||level.getEntity(body.getUUID())!=body||!body.isAlive()||body.isRemoved()||body.isPassenger()
                ||body.isNoAi()||body.isNoGravity()||body.isSleeping()||!body.onGround()
                ||path.getNextNodeIndex()!=0||path.getNodeCount()<2||path.getTarget()==null
                ||!exactPath(path,path.getTarget()))return false;
        var first=path.getNode(0).asBlockPos();var next=path.getNode(1).asBlockPos();var support=first.below();
        if(first.getY()!=(int)Math.ceil(body.getY())||first.getY()<=body.getY()||next.getY()>=body.getY()
                ||body.blockPosition().equals(support)||CityLifeService.safeSpawn(level,first,body)
                ||!supportedPath(level,body,path)||!roundedStairOrigin(level,body,first,next,body.getBoundingBox()))return false;
        var supports=occupiedStairSupports(level,body,body.getBoundingBox());
        if(!supports.contains(support))return false;
        var destination=Vec3.atBottomCenterOf(next);
        // Do not steer the center back through any stair already supporting
        // this body. The body may straddle two adjacent original stair edges;
        // the native start names only one of those occupied contacts.
        for(var occupied:supports)if(Math.max(body.getX(),destination.x)>occupied.getX()&&Math.min(body.getX(),destination.x)<occupied.getX()+1
                &&Math.max(body.getZ(),destination.z)>occupied.getZ()&&Math.min(body.getZ(),destination.z)<occupied.getZ()+1)return false;
        // Independently inspect the entire actual-body-to-next volume down to
        // the lower floor. Only these already-contacted stairs may intersect
        // it: horizontal clearance above that contact is still required by the
        // unchanged fractionalPathStart admission, so no upper obstacle is
        // waived. Fluids, other blocks, living bodies and the border stay out.
        var sweep=body.getBoundingBox().expandTowards(destination.subtract(body.position()));
        for(int x=Math.floorDiv((int)Math.floor(sweep.minX),16);x<=Math.floorDiv((int)Math.floor(sweep.maxX),16);x++)
            for(int z=Math.floorDiv((int)Math.floor(sweep.minZ),16);z<=Math.floorDiv((int)Math.floor(sweep.maxZ),16);z++)
                if(level.getChunkSource().getChunkNow(x,z)==null)return false;
        if(level.containsAnyLiquid(sweep)||!level.getEntityCollisions(body,sweep).isEmpty()
                ||!level.getEntities(body,sweep,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty())return false;
        var border=level.getWorldBorder();
        if(border.isInsideCloseToBorder(body,sweep)
                &&Shapes.joinIsNotEmpty(border.getCollisionShape(),Shapes.create(sweep),BooleanOp.AND))return false;
        var collisions=new BlockCollisions<Boolean>(level,body,sweep,false,(pos,collision)->supports.contains(pos));
        while(collisions.hasNext())if(!collisions.next())return false;
        return true;
    }
    private static boolean exactPath(net.minecraft.world.level.pathfinder.Path path,BlockPos destination){
        return path.canReach()&&path.getTarget().equals(destination)&&path.getEndNode()!=null
                &&path.getEndNode().asBlockPos().equals(destination);
    }
    private static BlockPos workStance(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block){
        return workStance(level,body,target,block,null);
    }
    private static BlockPos workStance(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block,DevelopmentBlueprint.Step step){
        if(!loaded(level,target))return null;
        var feet=body.blockPosition();
        // Reach and sight alone cannot authorize a worker to occupy the cell
        // it is about to build. Keep the writer's native collision rejection;
        // the ordinary path owner must first move this same body clear.
        boolean attended=present(level,body,block)&&clearsWork(body.getBoundingBox(),step);
        // Already attended work needs no travel, including a native body
        // positioned on supported ground before its first physics tick.
        if(target.footprint().contains(feet.getX(),feet.getZ())&&CityLifeService.safeSpawn(level,feet,body)
                &&attended)return feet;
        if(!body.onGround())return null;
        for(var pos:workCandidates(level,body,target,block,attended,step)){
            // A wall top can support a body and see the work yet have no
            // stairs. Partial native paths cannot authorize that work stance.
            var path=body.getNavigation().createPath(pos,0);
            if(path!=null&&exactPath(path,pos)&&supportedPath(level,body,path))return pos;
        }
        return null;
    }
    private static List<BlockPos> workCandidates(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block,boolean attended){
        return workCandidates(level,body,target,block,attended,null);
    }
    private static List<BlockPos> workCandidates(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block,boolean attended,DevelopmentBlueprint.Step step){
        var candidates=new ArrayList<BlockPos>();
        // Corner work can be attended from an interior diagonal floor even
        // when the cardinal lines contain walls or exterior forecourts.
        // An appended lot's foundation is paid work at the former surface.
        // Later cells may therefore be reached from an already installed
        // adjacent floor, one block above the remaining foundation cell.
        int highest=target.municipalExpansionLot()&&block.getY()==target.groundY()?1:0;
        for(int rise=highest;rise>=-5;rise--)for(int dz=-4;dz<=4;dz++)for(int dx=-4;dx<=4;dx++){
            if(dx==0&&dz==0)continue;
            var pos=block.offset(dx,rise,dz);
            if(!target.footprint().contains(pos.getX(),pos.getZ())||!CityLifeService.safeSpawn(level,pos,body)
                    ||!clearsWork(bodyBoxAt(body,pos),step)
                    ||Vec3.atBottomCenterOf(pos).distanceToSqr(Vec3.atCenterOf(block))>36)continue;
            // An ideal center can see past a glass corner while the actual
            // eye is still blocked inside native arrival tolerance. That
            // already-arrived stance cannot move this body into attendance.
            if(!attended&&body.distanceToSqr(Vec3.atBottomCenterOf(pos))<=WORK_ARRIVAL_RADIUS*WORK_ARRIVAL_RADIUS)continue;
            var eye=Vec3.atBottomCenterOf(pos).add(0,body.getEyeHeight(),0);
            var hit=level.clip(new ClipContext(eye,Vec3.atCenterOf(block),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,body));
            if(hit.getType()!=HitResult.Type.MISS&&!hit.getBlockPos().equals(block))continue;
            candidates.add(pos);
        }
        candidates.sort(Comparator.comparingDouble(pos->body.distanceToSqr(Vec3.atBottomCenterOf(pos))));
        return candidates;
    }
    private static AABB bodyBoxAt(Villager body,BlockPos feet){
        return body.getBoundingBox().move(Vec3.atBottomCenterOf(feet).subtract(body.position()));
    }
    private static boolean clearsWork(AABB bodyBox,DevelopmentBlueprint.Step step){
        if(step!=null)for(var cell:step.cells())if(bodyBox.intersects(new AABB(cell.position())))return false;
        return true;
    }
    private static boolean supportedPath(ServerLevel level,Villager body,net.minecraft.world.level.pathfinder.Path path){
        // Native pathfinding permits a jump onto a narrow iron-bar post.
        // Work travel requires the same supported, clear body at each active node
        // that its destination requires; no substitute terrain is created.
        // Keep the current transition's predecessor, but do not let retired
        // nodes behind the body hold a route after later construction there.
        boolean occupiedStart=false;
        for(int i=Math.max(0,path.getNextNodeIndex()-1);i<path.getNodeCount();i++){
            if(!CityLifeService.safeSpawn(level,path.getNode(i).asBlockPos(),body)){
                if(i!=0||!occupiedPathStart(level,body,path))return false;
                occupiedStart=true;
            }
        }
        // Two clear native door nodes can still be separated by an open
        // panel. Reject that blocked cardinal translation so the existing
        // stance owner can reconsider its retained endpoint. Diagonal native
        // sliding and height changes keep their original admission rules.
        for(int i=Math.max(1,path.getNextNodeIndex());i<path.getNodeCount();i++){
            var from=path.getNode(i-1).asBlockPos();var to=path.getNode(i).asBlockPos();
            int dx=to.getX()-from.getX(),dz=to.getZ()-from.getZ();
            if(from.getY()!=to.getY()||Math.abs(dx)+Math.abs(dz)!=1)continue;
            // The actual first departure may be above its nominal node,
            // including an already admitted bed or stair contact. Do not
            // project that body down into its supporting native collision.
            if(i==1&&(occupiedStart||Math.abs(body.getY()-from.getY())>=.01))continue;
            var swept=bodyBoxAt(body,from).expandTowards(dx,0,dz);
            for(int x=Math.floorDiv((int)Math.floor(swept.minX),16);x<=Math.floorDiv((int)Math.floor(swept.maxX),16);x++)
                for(int z=Math.floorDiv((int)Math.floor(swept.minZ),16);z<=Math.floorDiv((int)Math.floor(swept.maxZ),16);z++)
                    if(!level.hasChunk(x,z))return false;
            if(!level.noCollision(body,swept))return false;
        }
        return true;
    }
    /** Native navigation may choose a stair corner already supporting this
     * grounded body as its first node. That observed contact may depart to
     * an adjacent full-support node, without admitting any later narrow top.
     * The path, movement and descent still belong to native navigation. */
    private static boolean occupiedPathStart(ServerLevel level,Villager body,net.minecraft.world.level.pathfinder.Path path){
        if(!body.onGround()||path.getNodeCount()<2||path.getNextNodeIndex()>1)return false;
        var first=path.getNode(0).asBlockPos();var next=path.getNode(1).asBlockPos();
        if(Math.abs(body.getY()-first.getY())>=.01)return fractionalPathStart(level,body,first,next);
        if(next.getY()>first.getY()||first.getY()-next.getY()>1
                ||Math.abs(first.getX()-next.getX())>1||Math.abs(first.getZ()-next.getZ())>1
                ||!CityLifeService.safeSpawn(level,next,body))return false;
        var actual=body.getBoundingBox();var support=first.below();
        if(actual.maxX<=first.getX()||actual.minX>=first.getX()+1||actual.maxZ<=first.getZ()||actual.minZ>=first.getZ()+1
                ||!level.hasChunkAt(first)||!level.hasChunkAt(first.above())||!level.hasChunkAt(support))return false;
        for(int x=Math.floorDiv((int)Math.floor(actual.minX),16);x<=Math.floorDiv((int)Math.floor(actual.maxX),16);x++)
            for(int z=Math.floorDiv((int)Math.floor(actual.minZ),16);z<=Math.floorDiv((int)Math.floor(actual.maxZ),16);z++)
                if(!level.hasChunk(x,z))return false;
        var centered=new AABB(first.getX()+.2,first.getY(),first.getZ()+.2,first.getX()+.8,first.getY()+1.95,first.getZ()+.8);
        if(!level.noCollision(body,actual)||!level.noCollision(body,centered)
                ||level.containsAnyLiquid(actual)||level.containsAnyLiquid(centered)
                ||!level.getEntities(body,actual,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty()
                ||!level.getEntities(body,centered,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty())return false;
        var nominal=level.getBlockState(support).getCollisionShape(level,support,net.minecraft.world.phys.shapes.CollisionContext.of(body));
        for(var local:nominal.toAabbs()){
            var contact=local.move(support);
            if(Math.abs(contact.maxY-body.getY())<.01&&contact.maxX>actual.minX&&contact.minX<actual.maxX
                    &&contact.maxZ>actual.minZ&&contact.minZ<actual.maxZ)return true;
        }
        // The nominal feet cell can be beside the full block actually
        // supporting the native body. Preserve its existing nominal contact
        // exception and inspect only adjacent loaded full-sturdy tops across
        // this same small footprint, never a later narrow path node.
        int minX=(int)Math.floor(actual.minX),maxX=(int)Math.floor(actual.maxX-1.0e-7);
        int minZ=(int)Math.floor(actual.minZ),maxZ=(int)Math.floor(actual.maxZ-1.0e-7);
        if(maxX-minX>1||maxZ-minZ>1)return false;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            var at=new BlockPos(x,support.getY(),z);
            if(!level.hasChunkAt(at))return false;
            var block=level.getBlockState(at);
            if(at.equals(support)||!block.isFaceSturdy(level,at,net.minecraft.core.Direction.UP))continue;
            var shape=block.getCollisionShape(level,at,net.minecraft.world.phys.shapes.CollisionContext.of(body));
            for(var local:shape.toAabbs()){
                var contact=local.move(at);
                if(Math.abs(contact.maxY-body.getY())<.01&&contact.maxX>actual.minX&&contact.minX<actual.maxX
                        &&contact.maxZ>actual.minZ&&contact.minZ<actual.maxZ)return true;
            }
        }
        return false;
    }
    /** A native path stores integer node heights, while a bed can support the
     * original body at a fractional height beside that node. Admit only that
     * already occupied contact and a clear downward departure to a fully safe
     * next node. All later nodes retain supportedPath's ordinary admission. */
    private static boolean fractionalPathStart(ServerLevel level,Villager body,BlockPos first,BlockPos next){
        double feet=body.getY(),drop=feet-next.getY();
        int floor=(int)Math.floor(feet);
        if(feet-floor<.01||feet-floor>.99||(first.getY()!=floor&&first.getY()!=floor+1)
                ||drop<=0||drop>1||next.getY()>first.getY()||first.getY()-next.getY()>1
                ||Math.abs(first.getX()-next.getX())>1||Math.abs(first.getZ()-next.getZ())>1
                ||!CityLifeService.safeSpawn(level,next,body))return false;
        var actual=body.getBoundingBox();
        if(actual.maxX<=first.getX()||actual.minX>=first.getX()+1
                ||actual.maxZ<=first.getZ()||actual.minZ>=first.getZ()+1)return false;
        int minX=(int)Math.floor(actual.minX),maxX=(int)Math.floor(actual.maxX-1.0e-7);
        int minZ=(int)Math.floor(actual.minZ),maxZ=(int)Math.floor(actual.maxZ-1.0e-7);
        if(maxX-minX>1||maxZ-minZ>1)return false;
        var destination=Vec3.atBottomCenterOf(next);var delta=destination.subtract(body.position());
        var centered=actual.move(first.getX()+.5-body.getX(),0,first.getZ()+.5-body.getZ());
        var horizontal=actual.expandTowards(delta.x,0,delta.z);
        var descent=actual.move(delta.x,0,delta.z).expandTowards(0,delta.y,0);
        var area=horizontal.minmax(descent).minmax(centered);
        for(int x=Math.floorDiv((int)Math.floor(area.minX),16);x<=Math.floorDiv((int)Math.floor(area.maxX),16);x++)
            for(int z=Math.floorDiv((int)Math.floor(area.minZ),16);z<=Math.floorDiv((int)Math.floor(area.maxZ),16);z++)
                if(!level.hasChunk(x,z))return false;
        // A native stair origin can be rounded above the body's actual lower
        // tread. Its nominal centered body belongs at the native node height,
        // not inside the stair's upper half at the current fractional height.
        // Admit only contact with that same stair within the native step height;
        // the actual body and its horizontal/downward sweeps stay unchanged.
        if(!level.noCollision(body,centered)){
            if(!roundedStairOrigin(level,body,first,next,actual))return false;
            centered=centered.move(0,first.getY()-feet,0);
        }
        for(var space:List.of(actual,centered,horizontal,descent))
            if(!level.noCollision(body,space)||level.containsAnyLiquid(space)
                    ||!level.getEntities(body,space,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty())return false;
        return actualFootContact(level,body);
    }
    private static boolean roundedStairOrigin(ServerLevel level,Villager body,BlockPos first,BlockPos next,AABB actual){
        double rise=first.getY()-body.getY();
        if(first.getY()!=(int)Math.ceil(body.getY())||rise<=0||rise>body.maxUpStep())return false;
        var support=first.below();
        var supports=occupiedStairSupports(level,body,actual);
        if(!supports.contains(support))return false;
        // Native following can approach the first waypoint before retiring it.
        // Keep the entire lower turn toward the next node clear of hazards,
        // including the corner between the first and second approaches.
        // The caller's loaded union already covers this horizontal envelope;
        // only exact stairs currently contacting this body may explain a block
        // collision in it. Adjacent stairs without actual contact remain hazards.
        var approach=actual.expandTowards(first.getX()+.5-body.getX(),0,first.getZ()+.5-body.getZ());
        approach=approach.minmax(actual.expandTowards(next.getX()+.5-body.getX(),0,next.getZ()+.5-body.getZ()));
        if(level.containsAnyLiquid(approach)||!level.getEntityCollisions(body,approach).isEmpty()
                ||!level.getEntities(body,approach,e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty())return false;
        var border=level.getWorldBorder();
        if(border.isInsideCloseToBorder(body,approach)
                &&Shapes.joinIsNotEmpty(border.getCollisionShape(),Shapes.create(approach),BooleanOp.AND))return false;
        var collisions=new BlockCollisions<Boolean>(level,body,approach,false,(pos,collision)->supports.contains(pos));
        while(collisions.hasNext())if(!collisions.next())return false;
        return true;
    }
    /** At most four loaded cells under this actual small footprint. A matching
     * native collision top, not proximity or a stair label, admits each contact. */
    private static Set<BlockPos> occupiedStairSupports(ServerLevel level,Villager body,AABB actual){
        int minX=(int)Math.floor(actual.minX),maxX=(int)Math.floor(actual.maxX-1.0e-7);
        int minZ=(int)Math.floor(actual.minZ),maxZ=(int)Math.floor(actual.maxZ-1.0e-7);
        if(maxX-minX>1||maxZ-minZ>1)return Set.of();
        int y=(int)Math.floor(body.getY()-1.0e-7);
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
            if(level.getChunkSource().getChunkNow(Math.floorDiv(x,16),Math.floorDiv(z,16))==null)return Set.of();
        var supports=new java.util.HashSet<BlockPos>();
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            var at=new BlockPos(x,y,z);var state=level.getBlockState(at);
            if(!(state.getBlock() instanceof net.minecraft.world.level.block.StairBlock))continue;
            var shape=state.getCollisionShape(level,at,net.minecraft.world.phys.shapes.CollisionContext.of(body));
            for(var local:shape.toAabbs()){
                var contact=local.move(at);
                if(Math.abs(contact.maxY-body.getY())<.01&&contact.maxX>actual.minX&&contact.minX<actual.maxX
                        &&contact.maxZ>actual.minZ&&contact.minZ<actual.maxZ){supports.add(at);break;}
            }
        }
        return Set.copyOf(supports);
    }
    /** Read only the loaded collision tops beneath this actual small body.
     * A stale native grounding flag cannot replace the missing surface. */
    private static boolean actualFootContact(ServerLevel level,Villager body){
        var actual=body.getBoundingBox();double feet=body.getY();
        int minX=(int)Math.floor(actual.minX),maxX=(int)Math.floor(actual.maxX-1.0e-7);
        int minZ=(int)Math.floor(actual.minZ),maxZ=(int)Math.floor(actual.maxZ-1.0e-7);
        if(maxX-minX>1||maxZ-minZ>1)return false;
        int supportY=(int)Math.floor(feet-1.0e-7);
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
            if(!level.hasChunkAt(new BlockPos(x,supportY,z)))return false;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            var at=new BlockPos(x,supportY,z);
            var shape=level.getBlockState(at).getCollisionShape(level,at,net.minecraft.world.phys.shapes.CollisionContext.of(body));
            for(var local:shape.toAabbs()){
                var contact=local.move(at);
                if(Math.abs(contact.maxY-feet)<.01&&contact.maxX>actual.minX&&contact.minX<actual.maxX
                        &&contact.maxZ>actual.minZ&&contact.minZ<actual.maxZ)return true;
            }
        }
        return false;
    }
    static int intakeDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String item){
        if(state==null||state.reconstructionCommit)return 0;int count=0;
        for(var p:state.developments()){
            if(p.commissioned||!p.supplier.equals(source.id()))continue;
            var f=InfrastructureServer.facility(level,p.facility).orElse(null);if(f==null)continue;
            var steps=DevelopmentBlueprint.steps(f);
            if(!InfrastructureGeneration.developmentClear(level,f,steps,p.cursor,p.repairIndex))continue;
            for(int i=p.cursor;i<steps.size();i++)if(BuiltInRegistries.ITEM.getKey(steps.get(i).item()).toString().equals(item))count++;
            if(p.repairIndex>=0&&!p.cargoReturn&&BuiltInRegistries.ITEM.getKey(steps.get(p.repairIndex).item()).toString().equals(item))count++;
            if(p.cargoItem.equals(item))count-=p.cargoCount;
        }
        return Math.max(0,Math.min(64,count));
    }
    static long intakePrice(String item){return DevelopmentPolicy.price(item);}
    public static List<String> status(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility viewed){
        var rows=new ArrayList<>(shopStatus(level,state,viewed));rows.addAll(CityHousingDemand.status(level,state,viewed));
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(MunicipalPowerService.bound(state,plan)){
            var added=plan.growthReservations().stream().filter(r->r.facility().site().equals(viewed.site())).toList();
            long complete=added.stream().filter(r->{var p=state.development(r.facility().id());return p!=null&&p.commissioned;}).count();
            if(!added.isEmpty())rows.add("Additional city lots: "+complete+" completed, "+(added.size()-complete)+" reserved or under construction.");
            if(plan.repairSupplier(viewed.site()).filter(InfrastructurePlan.Facility::municipalConstructionWorkshop).isPresent())
                rows.add("Further growth requires new paid demand or household savings, clear land beside a usable road, an available engineer and spare power and water.");
        }
        rows.addAll(CityBuildingUpgrade.status(level,state,viewed));
        return List.copyOf(rows);
    }
    private static List<String> shopStatus(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility viewed){
        var plan=InfrastructureServer.planFor(level).orElse(null);if(!MunicipalPowerService.bound(state,plan))return List.of();
        var target=viewed.municipalDevelopmentLot()&&viewed.kind()==FacilityKind.SHOP?viewed:
                plan.powerFacilities(viewed.site()).stream().filter(f->f.municipalDevelopmentLot()&&f.kind()==FacilityKind.SHOP)
                    .sorted(Comparator.comparing((InfrastructurePlan.Facility f)->{var p=state.development(f.id());return p!=null&&p.commissioned;})
                        .thenComparing(InfrastructurePlan.Facility::id)).findFirst().orElse(null);
        if(target==null||!viewed.site().equals(target.site()))return List.of();
        var p=state.development(target.id());
        if(p==null)return List.of("Reserved shop expansion: "+realizedSales(state,target)+"/"+DevelopmentPolicy.SALES_THRESHOLD+" gold of completed local retail sales.",
                "Funding, loaded clear land, a nearby access point and spare electricity/water are required before construction.");
        if(p.commissioned)return List.of("New shop commissioned after "+p.steps+" funded material placements: "+target.address()+".");
        var rows=new ArrayList<String>();rows.add("Shop construction: "+p.cursor+"/"+p.steps+" placements; "+p.escrow+" gold committed.");
        var current=DevelopmentBlueprint.steps(target);
        boolean held=loaded(level,target)&&!InfrastructureGeneration.developmentClear(level,target,current,p.cursor,p.repairIndex);
        if(p.cursor<p.steps||p.repairIndex>=0){var step=current.get(workIndex(p));rows.add((p.repairIndex>=0?"Repair of installed work: ":"Next material: ")+BuiltInRegistries.ITEM.getKey(step.item())+(held?"; inspection required before further supply.":"; funded intake at the public workshop."));}
        if(held)
            rows.add("Construction held: changed or partially destroyed cells require inspection; no replacement block is overwritten.");
        rows.add(p.worker==null?"Waiting for an available workshop engineer.":p.cargoReturn?"Engineer returning retained replacement stock to its original public workshop.":p.cargoCount>0?"Engineer carrying "+p.cargoCount+" × "+p.cargoItem+(held?"; awaiting site inspection.":" via the existing route."):held?"Engineer awaiting site inspection before collecting more stock.":"Engineer collecting actual workshop stock.");
        if(!spareUtilities(level,state,plan,target))rows.add("Construction paused: existing utilities cannot admit the new shop.");
        return List.copyOf(rows);
    }
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
}
