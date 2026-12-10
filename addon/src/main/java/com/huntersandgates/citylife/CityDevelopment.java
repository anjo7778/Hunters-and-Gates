package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One real shop built on its already admitted land after realized retail
 * demand. The existing Society save owns funding, workforce and custody;
 * InfrastructureGeneration owns every block write and final readiness. */
public final class CityDevelopment {
    private static final double WORK_ARRIVAL_RADIUS=.25;
    private CityDevelopment(){}
    public static boolean serviceReady(ServerLevel level,String id){
        var f=InfrastructureServer.facility(level,id).orElse(null);
        if(f==null||!f.municipalDevelopmentLot())return true;
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society"))return false;
        var state=CityLifeService.state(level.getServer());var p=state==null?null:state.development;
        return p!=null&&MunicipalPowerService.bound(state,InfrastructureServer.planFor(level).orElse(null))&&p.facility.equals(id)&&p.commissioned&&p.cursor==p.steps&&p.repairIndex<0&&!p.cargoReturn&&p.cargoCount==0
                &&state.business(id)!=null&&state.property(id)!=null;
    }
    static boolean assigned(CityLifeState state,Civilian worker){
        return worker!=null&&state.development!=null&&!state.development.commissioned&&worker.id.equals(state.development.worker);
    }
    static boolean eligible(CityLifeState state,Civilian worker,Business company){
        return worker!=null&&company!=null&&worker.job==Job.ENGINEER&&worker.health>=16&&worker.recoveryUntil<0
                &&company.employees.contains(worker.id)&&company.facility.equals(worker.workplace)
                &&(worker.routine==Routine.WORKING||worker.routine==Routine.COMMUTING)
                &&CityRepairCrew.incidentFree(state,worker)&&CityRepairProcurement.carriedJob(state,worker)==null
                &&!MunicipalPlantOperations.assigned(state,worker)
                &&state.repairs.values().stream().noneMatch(r->worker.id.equals(r.repairWorker));
    }
    private static boolean sourceReady(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        if(source==null||!source.municipalRepairSupplier()||!InfrastructureServer.isReady(level,source.id()))return false;
        var p=state.property(source.id());return p!=null&&p.owner.equals(Owner.publicOwner(p.country))&&!p.locked&&p.renter==null&&state.business(p.id)!=null;
    }
    private static boolean loaded(ServerLevel level,InfrastructurePlan.Facility f){
        var b=f.footprint();
        for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)
            for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)if(!level.hasChunk(x,z))return false;
        return true;
    }
    /** Include the prospective consumer in the same bounded allocation order.
     * Both existing consumers must have real commissioned intact observations. */
    private static boolean spareUtilities(ServerLevel level,CityLifeState state,InfrastructurePlan plan,InfrastructurePlan.Facility target){
        MunicipalPowerService.refresh(level,state,plan);MunicipalWaterService.refresh(level,state,plan);
        var source=plan.powerFacilities().stream().filter(f->f.kind()==FacilityKind.GOVERNMENT).findFirst().orElse(null);
        if(source==null||!MunicipalPowerService.commissioned(level,state,source))return false;
        int power=MunicipalPowerService.capacity(state.municipalPowerObservation(source.id()));
        int water=state.municipalWaterObservation(source.id());if(power<0||water<0)return false;
        var powerRequests=new ArrayList<MunicipalUtilityAllocation.Request>();var waterRequests=new ArrayList<MunicipalUtilityAllocation.Request>();
        for(var f:plan.powerFacilities().stream().filter(x->MunicipalPowerFixtures.consumer(x.kind()))
                .sorted(Comparator.comparingInt((InfrastructurePlan.Facility f)->MunicipalPowerFixtures.priority(f.kind())).thenComparing(InfrastructurePlan.Facility::id)).toList()){
            if(!f.id().equals(target.id())&&(!MunicipalPowerService.commissioned(level,state,f)
                    ||state.municipalPowerObservation(f.id())!=1||state.municipalWaterObservation(f.id())!=1))return false;
            powerRequests.add(new MunicipalUtilityAllocation.Request(f.id(),MunicipalPowerFixtures.demand(f.kind())));
            waterRequests.add(new MunicipalUtilityAllocation.Request(f.id(),MunicipalWaterFixtures.demand(f.kind())));
        }
        return MunicipalUtilityAllocation.allocate(power,powerRequests).served().contains(target.id())
                &&MunicipalUtilityAllocation.allocate(water,waterRequests).served().contains(target.id());
    }
    private static long realizedSales(CityLifeState state,InfrastructurePlan.Facility target){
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
        var target=plan.powerFacilities().stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).findFirst().orElse(null);
        if(target==null)return;
        var infrastructure=InfrastructureServer.checkpointFor(level).orElse(null);
        if(infrastructure==null||!infrastructure.landReady(target.id()))return;
        var source=plan.repairSupplier().orElse(null);
        if(!sourceReady(level,state,source))return;
        var steps=DevelopmentBlueprint.steps(target);var project=state.development;
        if(project==null){
            long sales=realizedSales(state,target),cost=DevelopmentPolicy.commitment(steps.size());
            if(sales<DevelopmentPolicy.SALES_THRESHOLD||state.publicBalance(source.countryId())<cost+100
                    ||!loaded(level,target)||!spareUtilities(level,state,plan,target))return;
            var anchor=plan.bySite(target.site()).stream().filter(f->!f.id().equals(target.id())&&InfrastructureServer.isReady(level,f.id())
                    &&state.property(f.id())!=null&&!state.property(f.id()).locked&&state.property(f.id()).renter==null
                    &&f.entrance().distSqr(target.entrance())<=96*96)
                    .min(Comparator.comparingDouble((InfrastructurePlan.Facility f)->f.entrance().distSqr(target.entrance())).thenComparing(InfrastructurePlan.Facility::id)).orElse(null);
            if(anchor==null||!InfrastructureGeneration.developmentClear(level,target,steps,0))return;
            project=new DevelopmentProject(target.id(),source.id(),anchor.id(),sales,cycle,steps.size());
            state.publicFunds.put(source.countryId(),state.publicBalance(source.countryId())-cost);state.development=project;changed(level,state);
        }
        if(!project.facility.equals(target.id())||!project.supplier.equals(source.id())||project.steps!=steps.size())return;
        if(!project.commissioned)refreshDamage(level,state,project,steps);
        if(project.commissioned){
            // A Society checkpoint can reach disk before infrastructure's. No
            // readiness receipt is recreated until the real building is seen.
            if(InfrastructureGeneration.developmentClear(level,target,steps,steps.size()))infrastructure.markDevelopmentComplete(target.id());
            return;
        }
        if(project.cursor==project.steps&&project.repairIndex<0&&project.cargoCount==0){
            if(!spareUtilities(level,state,plan,target)||!InfrastructureGeneration.developmentClear(level,target,steps,steps.size())
                    ||state.property(target.id())!=null||state.properties.size()>=CityLifeState.MAX_PROPERTIES
                    ||state.businesses.size()>=CityLifeState.MAX_BUSINESSES||state.publicBalance(source.countryId())>CityLifeState.MAX_MONEY-project.escrow)return;
            long capital=project.escrow;
            state.publicFunds.put(source.countryId(),state.publicBalance(source.countryId())+capital);
            project.escrow=0;
            if(!state.registerFacility(target.id(),target.kind().name(),target.countryId(),target.cityId(),target.address()))
                throw new IllegalStateException("Development registration rejected after admitted funding");
            // New construction is not an excuse to create saleable stock.
            state.business(target.id()).stock.clear();release(state,project);project.commissioned=true;
            infrastructure.markDevelopmentComplete(target.id());changed(level,state);return;
        }
        var company=state.business(source.id());
        if(project.worker!=null&&!eligible(state,state.civilian(project.worker),company)&&project.cargoCount==0)release(state,project);
        if(project.worker==null){
            var worker=company.employees.stream().map(state::civilian).filter(c->eligible(state,c,company)&&c.trip==null&&c.destination.isEmpty()
                    &&c.routine==Routine.WORKING&&c.location.equals(source.id())).min(Comparator.comparing(Civilian::id)).orElse(null);
            if(worker!=null){project.worker=worker.id;changed(level,state);}
        }
    }
    private static void release(CityLifeState state,DevelopmentProject project){
        if(project.worker!=null){var worker=state.civilian(project.worker);if(worker!=null){worker.lastRoutineSlot=-1;if(worker.trip==null)worker.destination="";}}
        project.worker=null;state.changed();
    }
    static boolean duty(ServerLevel level,CityLifeState state,Civilian worker){
        if(state.reconstructionCommit)return assigned(state,worker);
        if(!assigned(state,worker))return false;
        var p=state.development;var plan=InfrastructureServer.planFor(level).orElse(null);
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
    /** The original work intent already restricts native route selection.
     * Check replacements at the native navigation boundary too: another
     * native behavior may replace a path between ordinary work updates. */
    public static boolean permitsNativeNavigation(Villager body,net.minecraft.world.level.pathfinder.Path path){
        var intent=DevelopmentFloorApproach.active(body);
        if(intent==null||path==null)return true;
        if(!(body.level() instanceof ServerLevel level)||body.level()!=intent.level){
            DevelopmentFloorApproach.clear(body);return true;
        }
        var state=CityLifeService.state(level.getServer());var project=state==null?null:state.development;
        var worker=state==null?null:state.civilian(body.getUUID());
        if(project==null||project!=intent.project||project.cursor!=intent.projectCursor
                ||project.repairIndex!=intent.projectRepairIndex||worker==null||!assigned(state,worker)
                ||worker.trip!=null||!worker.destination.isEmpty()||body.isPassenger()||!body.isAlive()
                ||level.getEntity(worker.id)!=body||!eligible(state,worker,state.business(project.supplier))){
            DevelopmentFloorApproach.clear(body);return true;
        }
        // Supplier/entrance travel retains its original owner. This boundary
        // covers only the current paid cell at its original worksite floor.
        if(!intent.facility.id().equals(project.facility)||!worker.location.equals(project.anchor))return true;
        return supportedPath(level,body,path);
    }
    static boolean physicalResponse(ServerLevel level,CityLifeState state,Civilian worker,Villager body){
        if(state.reconstructionCommit)return assigned(state,worker);
        if(!assigned(state,worker)||worker.trip!=null||body.isPassenger()||!body.isAlive()||level.getEntity(worker.id)!=body){DevelopmentFloorApproach.clear(body);return false;}
        var p=state.development;var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||!eligible(state,worker,state.business(p.supplier))){DevelopmentFloorApproach.clear(body);return false;}
        if(!worker.destination.isEmpty()){DevelopmentFloorApproach.clear(body);body.getNavigation().stop();return true;}
        var target=plan.facility(p.facility).orElse(null);var source=plan.facility(p.supplier).orElse(null);
        if(target==null||!sourceReady(level,state,source)){DevelopmentFloorApproach.clear(body);return true;}
        var steps=DevelopmentBlueprint.steps(target);refreshDamage(level,state,p,steps);
        if(returnCargo(p,steps)){
            if(!worker.location.equals(source.id())){DevelopmentFloorApproach.clear(body);return true;}
            var stock=MunicipalRepairSupply.storage(level,state,source);var pos=MunicipalRepairSupply.locker(source);
            if(stock!=null&&CityRepairCrew.present(level,body,source,pos)){
                var before=MunicipalRawSupply.snapshot(stock);var after=new ArrayList<>(before);
                var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(p.cargoItem));
                if(MunicipalRawSupply.insert(after,new ItemStack(item,p.cargoCount))&&MunicipalRawSupply.unchanged(stock,before)){
                    MunicipalRawSupply.commit(stock,before,after);p.cargoCount=0;p.cargoItem="";
                    if(p.cargoReturn){p.cargoReturn=false;p.repairIndex=-1;}
                    changed(level,state);
                }
            }
            return navigateToSupply(level,worker,body,target,source,pos,p);
        }
        if(p.cargoCount==0){
            if(!worker.location.equals(source.id())||p.cursor>=steps.size()&&p.repairIndex<0){DevelopmentFloorApproach.clear(body);return true;}
            // An unsuccessful write may have retained a material fragment.
            // Do not procure another item for an already occupied next cell.
            if(steps.get(workIndex(p)).cells().stream().anyMatch(c->level.hasChunkAt(c.position())
                    &&(!level.getBlockState(c.position()).isAir()||level.getBlockEntity(c.position())!=null))){DevelopmentFloorApproach.clear(body);return true;}
            var stock=MunicipalRepairSupply.storage(level,state,source);var pos=MunicipalRepairSupply.locker(source);
            var wanted=steps.get(workIndex(p)).item();
            String product=BuiltInRegistries.ITEM.getKey(wanted).toString();
            // Finished stock still follows the original locker pickup. One
            // missing batch may instead be processed at the original bench;
            // its output remains native stock until a later attended pickup.
            if(stock!=null&&CityRepairProcurement.slot(stock,wanted)<0
                    &&MunicipalRepairProduction.developmentAvailable(level,state,p,source,product)){
                var bench=MunicipalRepairProduction.bench(source);
                if(CityRepairCrew.present(level,body,source,bench))
                    MunicipalRepairProduction.produceDevelopment(level,state,p,source,worker,product);
                return navigateToSupply(level,worker,body,target,source,bench,p);
            }
            if(stock!=null&&CityRepairProcurement.slot(stock,wanted)<0){
                var raw=MunicipalRawSupply.developmentTask(level,state,p,source,worker,product);
                if(raw!=null){
                    if(CityRepairCrew.present(level,body,source,raw.position()))
                        MunicipalRawSupply.developmentWork(level,state,p,source,worker,product);
                    return navigateToSupply(level,worker,body,target,source,raw.position(),p);
                }
            }
            if(stock!=null&&CityRepairCrew.present(level,body,source,pos)){
                int desired=p.repairIndex>=0?1:0;
                if(p.repairIndex<0)for(int i=p.cursor;i<steps.size()&&steps.get(i).item()==wanted&&desired<DevelopmentPolicy.MAX_CARGO;i++)desired++;
                for(int slot=0;slot<stock.getContainerSize();slot++)if(MunicipalRepairSupply.matches(stock.getItem(slot),wanted)){
                    int amount=Math.min(desired,stock.getItem(slot).getCount());var cargo=stock.removeItem(slot,amount);
                    if(!cargo.isEmpty()){p.cargoItem=BuiltInRegistries.ITEM.getKey(wanted).toString();p.cargoCount=cargo.getCount();stock.setChanged();changed(level,state);}break;
                }
            }
            return navigateToSupply(level,worker,body,target,source,pos,p);
        }
        if(!worker.location.equals(p.anchor)||p.cursor>=steps.size()&&p.repairIndex<0){DevelopmentFloorApproach.clear(body);return true;}
        var step=steps.get(workIndex(p));
        if(!p.cargoItem.equals(BuiltInRegistries.ITEM.getKey(step.item()).toString())){DevelopmentFloorApproach.clear(body);return true;}
        worker.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        // The infrastructure writer must refuse every occupied native cell.
        // A worker standing in its own next cell needs an actual clear work
        // stance before stopping navigation or reserving construction cargo.
        boolean workCellsClear=step.cells().stream().noneMatch(cell->body.getBoundingBox().intersects(new AABB(cell.position())));
        if(workCellsClear&&present(level,body,step.position())){
            // Native onGround can retain the previous contact while horizontal
            // motion leaves a stair. Require contact under the current feet,
            // using the native support probe without its prior-pose fallback.
            // An unsupported descent keeps its existing path and physics.
            if(body.onGround()){
                var box=body.getBoundingBox();
                var feet=new AABB(box.minX,box.minY-1.0E-6,box.minZ,box.maxX,box.minY,box.maxZ);
                if(level.findSupportingBlock(body,feet).isEmpty())return true;
            }
            // Keep an actual jump under native movement ownership. A body
            // already stationary on supported ground also admits the
            // existing positioned component before its first physics tick.
            if(!body.onGround()&&(Math.abs(body.getY()-body.getBlockY())>=.01||body.getDeltaMovement().lengthSqr()!=0
                    ||!CityLifeService.safeSpawn(level,body.blockPosition(),body)))return true;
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
                    }else changed(level,state);
                }finally{state.reconstructionCommit=false;}
            }
            return true;
        }
        navigate(level,body,target,step.position(),p,workCellsClear);return true;
    }
    private static boolean navigateToSupply(ServerLevel level,Civilian worker,Villager body,
                                           InfrastructurePlan.Facility target,InfrastructurePlan.Facility source,
                                           BlockPos locker,DevelopmentProject project){
        worker.position=new Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        if(CityRepairCrew.present(level,body,source,locker)){
            DevelopmentFloorApproach.clear(body);
            return CityRepairCrew.navigate(level,worker,body,source,locker);
        }
        // A native jump cannot replan ground navigation. Retain any already
        // admitted endpoint until ordinary physics restores support.
        if(!body.onGround())return true;
        var approach=DevelopmentFloorApproach.current(body,project,target,locker);
        if(approach!=null&&approach.destination()!=null){
            if(!approach.arrived(body)){
                if(travelToWork(level,body,approach.destination(),approach))return true;
                approach.invalidate();
            }
        }
        // The existing supplier owner remains the first choice and the only
        // attendance authority. A complete distant route can fail from the
        // partly built interior even when a short floor route is available.
        CityRepairCrew.navigate(level,worker,body,source,locker);
        if(body.getNavigation().getPath()!=null){DevelopmentFloorApproach.clear(body);return true;}
        if(!target.footprint().contains(body.getBlockX(),body.getBlockZ())||!loaded(level,target)){
            DevelopmentFloorApproach.clear(body);return true;
        }
        // Reuse the same bounded endpoint graph to leave the construction
        // floor, then retry the original supplier approach at actual arrival.
        // This neither substitutes a Path nor grants cargo, reach or payment.
        if(approach==null)approach=DevelopmentFloorApproach.create(body,project,target,locker,WORK_ARRIVAL_RADIUS);
        var best=approach.select(level,body,List.of(target.entrance()),path->supportedPath(level,body,path));
        if(best==null){body.getNavigation().stop();return true;}
        if(!travelToWork(level,body,best,approach))approach.invalidate();
        return true;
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
        if(project.commissioned||project.cargoReturn&&project.cargoCount>0)return;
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
        navigate(level,body,target,block,project,true);
    }
    private static void navigate(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block,Object project,boolean workCellsClear){
        // Native ground navigation cannot update a path during a jump. A
        // temporary null query must not retire an already committed route.
        if(!body.onGround())return;
        if(!loaded(level,target)){DevelopmentFloorApproach.clear(body);body.getNavigation().stop();return;}
        var approach=DevelopmentFloorApproach.current(body,project,target,block);
        if(approach==null)approach=DevelopmentFloorApproach.create(body,project,target,block,WORK_ARRIVAL_RADIUS);
        boolean reconsider=approach.destination()==null;
        if(approach!=null&&approach.destination()!=null){
            if(approach.arrived(body))reconsider=true;
            else if(travelToWork(level,body,approach.destination(),approach))return;
            else{approach.invalidate();reconsider=true;}
        }
        // Keep an admitted intermediate endpoint through ordinary updates.
        // Final-stance searches resume at actual intermediate arrival, while
        // an invalid native route causes only a bounded floor-route replan.
        if(reconsider){
            BlockPos best=workStance(level,body,target,block,workCellsClear);
            if(best!=null){
                if(approach!=null)approach.finishAt(best);
                if(travelToWork(level,body,best,approach))return;
                if(approach!=null)approach.invalidate();
            }
        }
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
                    if(travelToWork(level,body,entrance,approach))return;
                    approach.invalidate();
                }
            }
            body.getNavigation().stop();return;
        }
        BlockPos best=approach.select(level,body,workCandidates(level,body,target,block,false),path->supportedPath(level,body,path));
        if(best==null){body.getNavigation().stop();return;}
        if(!travelToWork(level,body,best,approach))approach.invalidate();
    }
    private static boolean loadedApproach(ServerLevel level,Villager body,BlockPos destination){
        int minX=Math.min(body.getBlockX(),destination.getX())-8,maxX=Math.max(body.getBlockX(),destination.getX())+8;
        int minZ=Math.min(body.getBlockZ(),destination.getZ())-8,maxZ=Math.max(body.getBlockZ(),destination.getZ())+8;
        if(maxX-minX>256||maxZ-minZ>256)return false;
        for(int x=Math.floorDiv(minX,16);x<=Math.floorDiv(maxX,16);x++)for(int z=Math.floorDiv(minZ,16);z<=Math.floorDiv(maxZ,16);z++)
            if(!level.hasChunk(x,z))return false;
        return true;
    }
    private static boolean travelToWork(ServerLevel level,Villager body,BlockPos destination,DevelopmentFloorApproach.Intent approach){
        // A reachability query updates native target caching without replacing
        // the active route. Installation still belongs to the travel owner.
        if(!CityLifeService.safeSpawn(level,destination,body)){body.getNavigation().stop();return false;}
        var path=body.getNavigation().getPath();
        if(path!=null&&(!exactPath(path,destination)||!supportedPath(level,body,path)))body.getNavigation().stop();
        var completed=approach.completed(destination);
        if(completed!=null&&(!exactPath(completed,destination)||!supportedPath(level,body,completed)))completed=null;
        var newlyInstalled=HunterCityTravel.navigateTransit(level,body,destination,WORK_ARRIVAL_RADIUS,completed);
        var installed=body.getNavigation().getPath();
        if(installed!=null){
            if(exactPath(installed,destination)&&supportedPath(level,body,installed)){
                if(installed==newlyInstalled)approach.installed(installed,destination);
                return true;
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
    private static boolean exactPath(net.minecraft.world.level.pathfinder.Path path,BlockPos destination){
        return path.canReach()&&path.getTarget().equals(destination)&&path.getEndNode()!=null
                &&path.getEndNode().asBlockPos().equals(destination);
    }
    private static BlockPos workStance(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block){
        return workStance(level,body,target,block,true);
    }
    private static BlockPos workStance(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block,boolean workCellsClear){
        if(!loaded(level,target))return null;
        var feet=body.blockPosition();
        boolean attended=workCellsClear&&present(level,body,block);
        // Already attended work needs no travel, including a native body
        // positioned on supported ground before its first physics tick.
        if(target.footprint().contains(feet.getX(),feet.getZ())&&CityLifeService.safeSpawn(level,feet,body)
                &&attended)return feet;
        if(!body.onGround())return null;
        for(var pos:workCandidates(level,body,target,block,attended)){
            // A wall top can support a body and see the work yet have no
            // stairs. Partial native paths cannot authorize that work stance.
            var path=body.getNavigation().createPath(pos,0);
            if(path!=null&&exactPath(path,pos)&&supportedPath(level,body,path))return pos;
        }
        return null;
    }
    private static List<BlockPos> workCandidates(ServerLevel level,Villager body,InfrastructurePlan.Facility target,BlockPos block,boolean attended){
        var candidates=new ArrayList<BlockPos>();
        // Corner work can be attended from an interior diagonal floor even
        // when the cardinal lines contain walls or exterior forecourts.
        for(int rise=0;rise>=-5;rise--)for(int dz=-4;dz<=4;dz++)for(int dx=-4;dx<=4;dx++){
            if(dx==0&&dz==0)continue;
            var pos=block.offset(dx,rise,dz);
            if(!target.footprint().contains(pos.getX(),pos.getZ())||!CityLifeService.safeSpawn(level,pos,body)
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
    private static boolean supportedPath(ServerLevel level,Villager body,net.minecraft.world.level.pathfinder.Path path){
        // Native pathfinding permits a jump onto a narrow iron-bar post.
        // Work travel requires the same supported, clear body at each active node
        // that its destination requires; no substitute terrain is created.
        // Keep the current transition's predecessor, but do not let retired
        // nodes behind the body hold a route after later construction there.
        for(int i=Math.max(0,path.getNextNodeIndex()-1);i<path.getNodeCount();i++)
            if(!CityLifeService.safeSpawn(level,path.getNode(i).asBlockPos(),body)
                    &&(i!=0||!leavesOccupiedOriginalSupport(level,body,path)))return false;
        // Open door panels can separate two individually clear node centers.
        // Reuse the floor graph's exact cardinal sweep for remaining flat
        // edges; a rectangular union would overstate diagonal/vertical travel.
        for(int i=Math.max(0,path.getNextNodeIndex()-1);i+1<path.getNodeCount();i++){
            var point=path.getNode(i).asBlockPos();var next=path.getNode(i+1).asBlockPos();
            if(point.getY()==next.getY()&&Math.abs(next.getX()-point.getX())+Math.abs(next.getZ()-point.getZ())==1
                    &&!DevelopmentFloorApproach.clearCardinalStep(level,body,point,next))return false;
        }
        return true;
    }
    /** Native physics may already have placed this worker on an original
     * paid bottom stair or iron bar whose top is not a safe new spawn. Admit
     * only that occupied first node when the next native step descends onto
     * the full floor. Every future node keeps the ordinary support test. */
    private static boolean leavesOccupiedOriginalSupport(ServerLevel level,Villager body,net.minecraft.world.level.pathfinder.Path path){
        if(!body.isAlive()||body.isPassenger()||!body.onGround()||level.getEntity(body.getUUID())!=body
                ||path.getNodeCount()<2||!exactPath(path,path.getTarget()))return false;
        var origin=path.getNode(0).asBlockPos();var next=path.getNode(1).asBlockPos();
        int dx=Math.abs(next.getX()-origin.getX()),dz=Math.abs(next.getZ()-origin.getZ());
        if(!origin.equals(body.blockPosition())||Math.abs(body.getY()-origin.getY())>=.01
                ||next.getY()!=origin.getY()-1||dx>1||dz>1||dx+dz==0
                ||!CityLifeService.safeSpawn(level,next,body))return false;
        var state=CityLifeService.state(level.getServer());var project=state==null?null:state.development;
        var worker=state==null?null:state.civilian(body.getUUID());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(project==null||!assigned(state,worker)||!eligible(state,worker,state.business(project.supplier))
                ||!MunicipalPowerService.bound(state,plan))return false;
        var target=plan.facility(project.facility).orElse(null);
        if(target==null||!target.municipalDevelopmentLot()||origin.getY()!=target.groundY()+2
                ||!target.footprint().contains(origin.getX(),origin.getZ())
                ||!target.footprint().contains(next.getX(),next.getZ())
                ||!level.hasChunkAt(origin)||!level.hasChunkAt(origin.above())||!level.hasChunkAt(origin.below()))return false;
        var support=origin.below();var original=ModernFacilityTemplates.block(target,support.getX(),support.getY(),support.getZ());
        if(original==null)return false;
        boolean stair=original.is(Blocks.SMOOTH_QUARTZ_STAIRS)
                &&original.getValue(net.minecraft.world.level.block.StairBlock.HALF)==net.minecraft.world.level.block.state.properties.Half.BOTTOM;
        boolean bar=original.is(Blocks.IRON_BARS);
        if(!stair&&!bar
                ||(bar?!DevelopmentBlueprint.matchesInstalled(level.getBlockState(support),original):!level.getBlockState(support).equals(original))
                ||level.getBlockEntity(support)!=null
                ||!level.noCollision(body,body.getBoundingBox())||level.containsAnyLiquid(body.getBoundingBox())
                ||!level.getEntities(body,body.getBoundingBox(),e->e.isAlive()&&e instanceof net.minecraft.world.entity.LivingEntity).isEmpty())return false;
        if(bar){
            // The same native connection contract permits intact bar arms,
            // while current contact excludes the prior-pose onGround fallback.
            var box=body.getBoundingBox();
            var feet=new AABB(box.minX,box.minY-1.0E-6,box.minZ,box.maxX,box.minY,box.maxZ);
            if(level.findSupportingBlock(body,feet).filter(support::equals).isEmpty())return false;
        }
        var steps=DevelopmentBlueprint.steps(target);
        if(project.steps!=steps.size()||project.cursor<1||project.cursor>steps.size())return false;
        for(int i=0;i<project.cursor;i++)if(i!=project.repairIndex)
            for(var cell:steps.get(i).cells())if(cell.position().equals(support)&&cell.state().equals(original))return true;
        return false;
    }
    static int intakeDemand(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,String item){
        var p=state==null?null:state.development;if(p==null||p.commissioned||!p.supplier.equals(source.id()))return 0;
        var f=InfrastructureServer.facility(level,p.facility).orElse(null);if(f==null)return 0;
        int count=0;var steps=DevelopmentBlueprint.steps(f);
        for(int i=p.cursor;i<steps.size();i++)if(BuiltInRegistries.ITEM.getKey(steps.get(i).item()).toString().equals(item))count++;
        if(p.repairIndex>=0&&!p.cargoReturn&&BuiltInRegistries.ITEM.getKey(steps.get(p.repairIndex).item()).toString().equals(item))count++;
        if(p.cargoItem.equals(item))count-=p.cargoCount;
        return Math.max(0,Math.min(64,count));
    }
    static long intakePrice(String item){return DevelopmentPolicy.price(item);}
    public static List<String> status(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility viewed){
        var plan=InfrastructureServer.planFor(level).orElse(null);if(!MunicipalPowerService.bound(state,plan))return List.of();
        var target=plan.powerFacilities().stream().filter(InfrastructurePlan.Facility::municipalDevelopmentLot).findFirst().orElse(null);
        if(target==null||!viewed.site().equals(target.site()))return List.of();
        var p=state.development;
        if(p==null)return List.of("Reserved shop expansion: "+realizedSales(state,target)+"/"+DevelopmentPolicy.SALES_THRESHOLD+" gold of completed local retail sales.",
                "Funding, loaded clear land, an admitted nearby stop and spare electricity/water are required before construction.");
        if(p.commissioned)return List.of("New shop commissioned after "+p.steps+" funded material placements: "+target.address()+".");
        var rows=new ArrayList<String>();rows.add("Shop construction: "+p.cursor+"/"+p.steps+" placements; "+p.escrow+" gold committed.");
        if(p.cursor<p.steps||p.repairIndex>=0){var step=DevelopmentBlueprint.steps(target).get(workIndex(p));rows.add((p.repairIndex>=0?"Repair of installed work: ":"Next material: ")+BuiltInRegistries.ITEM.getKey(step.item())+"; funded intake at the public workshop.");}
        var current=DevelopmentBlueprint.steps(target);
        if(loaded(level,target)&&!InfrastructureGeneration.developmentClear(level,target,current,p.cursor,p.repairIndex))
            rows.add("Construction held: changed or partially destroyed cells require inspection; no replacement block is overwritten.");
        rows.add(p.worker==null?"Waiting for an available workshop engineer.":p.cargoReturn?"Engineer returning retained replacement stock to its original public workshop.":p.cargoCount>0?"Engineer carrying "+p.cargoCount+" Ãƒâ€” "+p.cargoItem+" via the existing route.":"Engineer collecting actual workshop stock.");
        if(!spareUtilities(level,state,plan,target))rows.add("Construction paused: existing utilities cannot admit the new shop.");
        return List.copyOf(rows);
    }
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}
}
