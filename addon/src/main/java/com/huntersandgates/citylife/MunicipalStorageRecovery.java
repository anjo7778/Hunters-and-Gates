package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.citylife.CityLifeState.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Original public supplier bootstrap. Native player contributions retain
 * their original block-item admission. A recorded loss can also use one real
 * civic reserve barrel via the original repair cargo, crew and native writer. */
final class MunicipalStorageRecovery {
    private MunicipalStorageRecovery(){}

    private static boolean originalOwner(ServerLevel level,CityLifeState state,
                                         InfrastructurePlan plan,InfrastructurePlan.Facility source){
        if(!level.getServer().isSameThread()||level!=level.getServer().overworld()
                ||!MunicipalPowerService.bound(state,plan)
                ||!source.municipalWorkshopAssetRepair()||!MunicipalSupplyIntake.enabled(plan)
                ||plan.repairSupplier(source.site()).filter(source::equals).isEmpty()
                ||!InfrastructureServer.isReady(level,source.id()))return false;
        var property=state.property(source.id());
        return property!=null&&property.owner().equals(CityLifeState.Owner.publicOwner(source.countryId()))
                &&property.country()==source.countryId()&&property.city()==source.cityId()
                &&property.kind().equals(source.kind().name())&&!property.locked()&&property.renter()==null;
    }
    private static boolean originalCell(ServerLevel level,InfrastructurePlan.Facility source,BlockPos pos){
        if(!MunicipalRepairSupply.locker(source).equals(pos)||!source.footprint().contains(pos.getX(),pos.getZ())
                ||pos.getY()<source.minimumY()||pos.getY()>source.maximumY()
                ||!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)
                ||TrainingService.blocksAt(level,pos)||TournamentService.protectedBlock(level,pos))return false;
        var expected=ModernFacilityTemplates.block(source,pos.getX(),pos.getY(),pos.getZ());
        return expected!=null&&expected.is(Blocks.BARREL);
    }
    static boolean missing(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var plan=InfrastructureServer.planFor(level).orElse(null);var pos=MunicipalRepairSupply.locker(source);
        return state!=null&&!state.reconstructionCommit&&originalOwner(level,state,plan,source)&&originalCell(level,source,pos)
                &&level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null;
    }
    static boolean permits(ServerPlayer player,BlockEvent.EntityPlaceEvent event){
        var level=player.serverLevel();var pos=event.getPos();var held=player.getMainHandItem();
        // EntityPlaceEvent has no hand argument. Admit only a real ordinary
        // main-hand barrel with an empty offhand, never a modified offhand item.
        // Native CommonHooks restores the pre-placement stack for this event.
        if(event.isCanceled()||event instanceof BlockEvent.EntityMultiPlaceEvent||event.getEntity()!=player
                ||event.getLevel()!=level||!player.isAlive()||player.isRemoved()||player.isCreative()
                ||player.isSpectator()||!player.isShiftKeyDown()||!player.getOffhandItem().isEmpty()
                ||!MunicipalRepairSupply.matches(held,Items.BARREL)||held.getCount()>held.getMaxStackSize()
                ||TrainingService.active(player)||player.distanceToSqr(Vec3.atCenterOf(pos))>8*8)return false;
        var state=CityLifeService.state(level.getServer());var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return false;
        var source=plan.at(pos.getX(),pos.getY(),pos.getZ()).filter(InfrastructurePlan.Facility::municipalRepairSupplier).orElse(null);
        if(state.reconstructionCommit||source==null||!originalOwner(level,state,plan,source)||!originalCell(level,source,pos)
                ||!CityLifeService.mayUse(player,pos,false))return false;
        var snapshot=event.getBlockSnapshot();
        if(!snapshot.getPos().equals(pos)||!snapshot.getDimension().equals(level.dimension())
                ||!snapshot.getState().isAir()||snapshot.getTag()!=null)return false;
        var placed=event.getPlacedBlock();
        // Facing is ordinary native player placement, not storage authority.
        // The native barrel must be closed and truly empty at the original cell.
        if(!placed.is(Blocks.BARREL)||placed.getValue(BarrelBlock.OPEN)||!level.getBlockState(pos).equals(placed)
                ||!(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)
                ||barrel.isRemoved()||barrel.getType()!=BlockEntityType.BARREL)return false;
        if(!pristine(level,barrel))return false;
        return level.getEntities((Entity)null,new AABB(pos),e->e instanceof LivingEntity||e.canBeCollidedWith()).isEmpty();
    }
    static boolean pristine(ServerLevel level,BarrelBlockEntity barrel){
        return MunicipalRepairSupply.ordinaryContainer(level,barrel)&&barrel.isEmpty();
    }

    /** One independent original locker record, never a generic material order. */
    static boolean claim(RepairJob job){
        return job!=null&&job.funding==null&&job.roadTarget==null&&job.work==RepairWork.RESTORE_BLOCK&&job.blocks.size()==1
                &&job.blocks.getFirst().block().equals("minecraft:barrel")&&!job.bucketReturn&&!job.supportState();
    }
    static boolean cargo(RepairJob job){
        return claim(job)&&job.repairCargo!=null&&job.repairCargo.item().equals("minecraft:barrel");
    }
    static boolean ironCargo(RepairJob job){
        return claim(job)&&job.repairCargo!=null&&job.repairCargo.item().equals("minecraft:iron_ingot");
    }
    static boolean seedCargo(RepairJob job){
        return claim(job)&&job.repairCargo!=null&&job.repairCargo.item().equals("minecraft:oak_sapling");
    }
    private static boolean timberCargo(RepairJob job){return ironCargo(job)||seedCargo(job);}
    static boolean reserveCargo(RepairJob job){return cargo(job)||timberCargo(job);}
    private static InfrastructurePlan.Facility workshop(ServerLevel level,CityLifeState state,RepairJob job){
        if(!claim(job)||state.repairs.get(job.id)!=job)return null;
        var source=CityRepairProcurement.supplier(level,state,job);
        if(source==null||!source.municipalWorkshopAssetRepair()||!source.id().equals(job.facility))return null;
        var p=job.blocks.getFirst().position();
        return MunicipalRepairSupply.locker(source).equals(new BlockPos(p.x(),p.y(),p.z()))?source:null;
    }
    private static InfrastructurePlan.Facility target(ServerLevel level,CityLifeState state,RepairJob job){
        var source=workshop(level,state,job);
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(source==null||job.complete()||job.writing||!originalOwner(level,state,plan,source)
                ||!originalCell(level,source,MunicipalRepairSupply.locker(source)))return null;
        var pos=MunicipalRepairSupply.locker(source);
        var required=MunicipalWorkshopAssets.required(source,pos,CityReconstruction.restore(job.blocks.getFirst()));
        return required!=null&&MunicipalRepairUnit.blocked(level,source,MunicipalRepairUnit.resolve(source,pos,required.replacement()))==null
                ?source:null;
    }
    private static InfrastructurePlan.Facility donorIdentity(ServerLevel level,CityLifeState state,RepairJob job,String id){
        var source=workshop(level,state,job);var plan=InfrastructureServer.planFor(level).orElse(null);
        if(source==null||plan==null)return null;
        var donor=plan.facility(id).orElse(null);
        return donor!=null&&RepairMaterialPolicy.reserveDonorKind(donor.kind().name())&&donor.municipalMaterialRepairPilot()
                &&donor.site().equals(source.site())&&!donor.id().equals(source.id())?donor:null;
    }
    private static boolean retailDonor(InfrastructurePlan.Facility donor){
        return !donor.kind().name().equals("GOVERNMENT")&&RepairMaterialPolicy.reserveDonorKind(donor.kind().name());
    }
    static BlockPos reserveBench(InfrastructurePlan.Facility donor){
        return new BlockPos(donor.footprint().minX()+8,donor.groundY()+1,donor.footprint().maxZ()-4);
    }
    /** No retrofit, portable station, or arbitrary nearby table: the exact
     * original public retail crafting table must be loaded and intact. */
    static boolean reserveStation(ServerLevel level,InfrastructurePlan.Facility donor){
        if(!retailDonor(donor))return false;
        var p=reserveBench(donor);var expected=ModernFacilityTemplates.block(donor,p.getX(),p.getY(),p.getZ());
        return expected!=null&&expected.is(Blocks.CRAFTING_TABLE)&&level.hasChunkAt(p)
                &&level.getBlockState(p).equals(expected)&&level.getBlockEntity(p)==null
                &&level.getWorldBorder().isWithinBounds(p)&&!level.isOutsideBuildHeight(p)
                &&!TrainingService.blocksAt(level,p)&&!TournamentService.protectedBlock(level,p);
    }
    static BarrelBlockEntity donorStock(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility donor){
        if(!originalCell(level,donor,MunicipalRepairSupply.locker(donor)))return null;
        return MunicipalRepairSupply.storage(level,state,donor);
    }
    private static MunicipalRepairProduction.Batch reserveBatch(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility donor){
        if(!reserveStation(level,donor))return null;
        var stock=donorStock(level,state,donor);
        if(stock==null||stock.getContainerSize()!=27)return null;
        var before=java.util.List.copyOf(MunicipalRawSupply.snapshot(stock));
        var after=MunicipalRepairProduction.reserveBarrelFirstBatch(level,before);
        return after==null?null:new MunicipalRepairProduction.Batch(stock,before,after);
    }
    private static int spare(BarrelBlockEntity barrel){return ordinarySlot(barrel,Items.BARREL);}
    private static int ordinarySlot(BarrelBlockEntity barrel,net.minecraft.world.item.Item type){
        if(barrel==null)return -1;
        for(int i=0;i<barrel.getContainerSize();i++){
            var item=barrel.getItem(i);
            if(MunicipalRepairSupply.matches(item,type)&&item.getCount()<=item.getMaxStackSize())return i;
        }
        return -1;
    }
    private static InfrastructurePlan.Facility directDonor(ServerLevel level,CityLifeState state,RepairJob job){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||workshop(level,state,job)==null)return null;
        // The saved municipal cohort is bounded to five facilities. Keep
        // existing government spare priority, then other real finished
        // stock, then a complete recipe at an intact original retail bench.
        var donors=plan.powerFacilities(workshop(level,state,job).site()).stream().filter(f->donorIdentity(level,state,job,f.id())!=null)
                .sorted(java.util.Comparator.comparing((InfrastructurePlan.Facility f)->retailDonor(f))
                        .thenComparing(InfrastructurePlan.Facility::id)).toList();
        for(var f:donors)if(spare(donorStock(level,state,f))>=0)return f;
        for(var f:donors)if(reserveBatch(level,state,f)!=null)return f;
        for(var f:donors)if(timberTask(level,state,f)!=null)return f;
        return null;
    }
    private static InfrastructurePlan.Facility timberSite(ServerLevel level,CityLifeState state,RepairJob job){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||workshop(level,state,job)==null)return null;
        return plan.powerFacilities(workshop(level,state,job).site()).stream().filter(f->f.municipalTimberSupplier()
                &&donorIdentity(level,state,job,f.id())!=null).findFirst().orElse(null);
    }
    private static int ironNeed(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility timber){
        return timber!=null&&reserveStation(level,timber)
                ?MunicipalTimberSupply.ironNeed(level,state,timber,donorStock(level,state,timber)):0;
    }
    private static boolean seedNeed(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility timber){
        if(timber==null||!reserveStation(level,timber))return false;
        int missing=MunicipalTimberSupply.seedIronNeed(level,state,timber,donorStock(level,state,timber));
        return missing==0||missing>0&&ironOrigin(level,state,job,timber,missing)!=null;
    }
    private record IronOffer(InfrastructurePlan.Facility origin,InfrastructurePlan.Facility timber,int missing){}
    /** No purchase or stock generator. The whole current shortage must
     * already exist in one surviving original public locker before pickup.
     * The existing cargo owner carries one exact ingot per ordinary journey. */
    private static IronOffer ironOffer(ServerLevel level,CityLifeState state,RepairJob job){
        if(target(level,state,job)==null||job.repairCargo!=null)return null;
        var timber=timberSite(level,state,job);int missing=ironNeed(level,state,timber);
        var origin=ironOrigin(level,state,job,timber,missing);
        return origin==null?null:new IronOffer(origin,timber,missing);
    }
    /** Read-only stock proof, also usable while the original seed is in custody. */
    private static InfrastructurePlan.Facility ironOrigin(ServerLevel level,CityLifeState state,RepairJob job,
                                                          InfrastructurePlan.Facility timber,int missing){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||timber==null||missing<=0||missing>3)return null;
        var donors=plan.powerFacilities(timber.site()).stream().filter(f->!f.equals(timber)
                &&!f.kind().name().equals("SUPERMARKET")&&donorIdentity(level,state,job,f.id())!=null)
                .sorted(java.util.Comparator.comparing((InfrastructurePlan.Facility f)->retailDonor(f))
                        .thenComparing(InfrastructurePlan.Facility::id)).toList();
        for(var f:donors){
            var stock=donorStock(level,state,f);
            if(stock==null)continue;
            int available=0;
            for(var item:MunicipalRawSupply.snapshot(stock))
                if(MunicipalRepairSupply.matches(item,Items.IRON_INGOT)&&item.getCount()<=item.getMaxStackSize())
                    available+=item.getCount();
            if(available>=missing)return f;
        }
        return null;
    }
    /** Only a surviving ordinary public seed that enables a real planting task. */
    private static InfrastructurePlan.Facility seedDonor(ServerLevel level,CityLifeState state,RepairJob job){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||target(level,state,job)==null||job.repairCargo!=null)return null;
        var timber=timberSite(level,state,job);
        if(!seedNeed(level,state,job,timber))return null;
        return plan.powerFacilities(timber.site()).stream().filter(f->!f.equals(timber)
                &&!f.kind().name().equals("SUPERMARKET")&&donorIdentity(level,state,job,f.id())!=null)
                .sorted(java.util.Comparator.comparing((InfrastructurePlan.Facility f)->retailDonor(f))
                        .thenComparing(InfrastructurePlan.Facility::id))
                .filter(f->ordinarySlot(donorStock(level,state,f),Items.OAK_SAPLING)>=0)
                .findFirst().orElse(null);
    }
    private static InfrastructurePlan.Facility donor(ServerLevel level,CityLifeState state,RepairJob job){
        var direct=directDonor(level,state,job);
        if(direct!=null)return direct;
        var offer=ironOffer(level,state,job);
        return offer!=null?offer.origin():seedDonor(level,state,job);
    }
    /** The sole admitted timber facility is derived from the frozen plan.
     * A newly sufficient local tool/stock, finished reserve, missing plot,
     * or external restoration supersedes this delivery. */
    private static InfrastructurePlan.Facility timberDestination(ServerLevel level,CityLifeState state,RepairJob job){
        if(!timberCargo(job)||target(level,state,job)==null||directDonor(level,state,job)!=null)return null;
        var timber=timberSite(level,state,job);
        var origin=donorIdentity(level,state,job,job.repairCargo.supplier());
        if(origin==null||origin.equals(timber)||origin.kind().name().equals("SUPERMARKET"))return null;
        return (ironCargo(job)?ironNeed(level,state,timber)>0:seedNeed(level,state,job,timber))?timber:null;
    }
    private static MunicipalTimberSupply.Task timberTask(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility donor){
        return donor.municipalTimberSupplier()&&reserveStation(level,donor)
                ?MunicipalTimberSupply.task(level,state,donor,donorStock(level,state,donor)):null;
    }
    static boolean donorTrip(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(!claim(job)||worker.destination.isEmpty())return false;
        if(job.repairCargo==null)return donorIdentity(level,state,job,worker.destination)!=null;
        // A booked native delivery remains valid even when demand changes
        // mid-trip; arrival is followed by revalidation or physical return.
        var timber=timberCargo(job)?timberSite(level,state,job):null;
        return timber!=null&&timber.id().equals(worker.destination);
    }
    private static boolean settled(Civilian worker,InfrastructurePlan.Facility f){
        return worker.trip==null&&worker.destination.isEmpty()&&f.id().equals(worker.location);
    }
    private static boolean at(ServerLevel level,Civilian worker,InfrastructurePlan.Facility f){
        return settled(worker,f)&&CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),f,MunicipalRepairSupply.locker(f));
    }
    private static void changed(ServerLevel level,CityLifeState state){state.changed();SocietyServices.changed(level.getServer());}

    /** The original repair pass reserves only its ordinary eligible engineer.
     * A real public reserve or already retained cargo is mandatory. */
    static Civilian readyWorker(ServerLevel level,CityLifeState state,RepairJob job){
        var source=target(level,state,job);
        if(!state.reconstructionCommit||source==null)return null;
        if(!reserveCargo(job)&&donor(level,state,job)==null){
            // An already admitted trip/visit can finish without synthesizing stock.
            if(job.repairWorker==null)return null;
            var previous=state.civilian(job.repairWorker);
            if(previous==null||previous.trip==null){CityRepairCrew.release(level,state,job);return null;}
        }
        var worker=CityRepairCrew.reserveWorker(level,state,job,state.property(source.id()),state.business(source.id()));
        return worker!=null&&cargo(job)&&job.repairCargo.carrier().equals(worker.id)&&at(level,worker,source)?worker:null;
    }
    /** The existing repair job holds one actual ordinary barrel in transit.
     * A public-to-public reserve transfer does not create a sale or debit. */
    private static boolean pickup(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,
                                  InfrastructurePlan.Facility donor,net.minecraft.world.item.Item type){
        if(state.reconstructionCommit||target(level,state,job)==null||job.repairCargo!=null
                ||!worker.id.equals(job.repairWorker)||CityRepairProcurement.carriedJob(state,worker)!=null
                ||!at(level,worker,donor)||donorIdentity(level,state,job,donor.id())==null)return false;
        if(type==Items.IRON_INGOT){
            var offer=directDonor(level,state,job)==null?ironOffer(level,state,job):null;
            if(offer==null||!offer.origin().equals(donor))return false;
        }else if(type==Items.OAK_SAPLING){
            if(directDonor(level,state,job)!=null||ironOffer(level,state,job)!=null
                    ||!donor.equals(seedDonor(level,state,job)))return false;
        }else if(type!=Items.BARREL)return false;
        var stock=donorStock(level,state,donor);int slot=ordinarySlot(stock,type);
        if(slot<0)return false;
        state.reconstructionCommit=true;
        try{
            var held=stock.getItem(slot).copy();
            if(!MunicipalRepairSupply.matches(held,type)||held.getCount()>held.getMaxStackSize())return false;
            var remaining=held.getCount()==1?ItemStack.EMPTY:held.copyWithCount(held.getCount()-1);
            // A native notification may throw after its ordinary slot write.
            // Retain custody if and only if that exact extraction is visible.
            try{stock.setItem(slot,remaining);}
            finally{
                if(ItemStack.matches(stock.getItem(slot),remaining)){
                    job.repairCargo=new RepairCargo(donor.id(),worker.id,type==Items.BARREL?"minecraft:barrel"
                            :type==Items.IRON_INGOT?"minecraft:iron_ingot":"minecraft:oak_sapling",0);
                    changed(level,state);
                }
            }
            return reserveCargo(job);
        }finally{state.reconstructionCommit=false;}
    }
    static boolean duty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(!claim(job))return false;
        var source=target(level,state,job);
        if(source==null){CityRepairCrew.release(level,state,job);returnDuty(level,state,job,worker);return true;}
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(worker.trip!=null)return true;
        if(timberCargo(job)){
            if(!job.repairCargo.carrier().equals(worker.id))return true;
            var timber=timberDestination(level,state,job);
            if(timber==null){CityRepairCrew.release(level,state,job);returnDuty(level,state,job,worker);return true;}
            if(settled(worker,timber)){
                worker.routine=Routine.WORKING;
                if(at(level,worker,timber))deposit(level,state,job,worker,timber);
            }else{worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,timber.id());}
            return true;
        }
        if(cargo(job)){
            if(!job.repairCargo.carrier().equals(worker.id))return true;
            if(settled(worker,source))worker.routine=Routine.WORKING;
            else{worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,source.id());}
            return true;
        }
        var donor=donor(level,state,job);
        if(donor==null){CityRepairCrew.release(level,state,job);return true;}
        if(settled(worker,donor)){
            worker.routine=Routine.WORKING;
            if(spare(donorStock(level,state,donor))>=0)pickup(level,state,job,worker,donor,Items.BARREL);
            else if(reserveBatch(level,state,donor)!=null)produceReserve(level,state,job,worker,donor);
            else if(timberTask(level,state,donor)!=null)
                MunicipalTimberSupply.work(level,state,job,donor,worker,donorStock(level,state,donor));
            else{
                var offer=ironOffer(level,state,job);
                if(offer!=null&&offer.origin().equals(donor))pickup(level,state,job,worker,donor,Items.IRON_INGOT);
                else pickup(level,state,job,worker,donor,Items.OAK_SAPLING);
            }
        }
        else{worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,donor.id());}
        return true;
    }
    /** One attended native batch against the same managed repair stock.
     * No cargo or payment is created by production. The next ordinary duty
     * re-plans from live stock and uses the existing pickup when ready. */
    private static boolean produceReserve(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,InfrastructurePlan.Facility donor){
        if(state.reconstructionCommit||target(level,state,job)==null||job.repairCargo!=null
                ||!worker.id.equals(job.repairWorker)||CityRepairProcurement.carriedJob(state,worker)!=null
                ||!settled(worker,donor)||!donor.equals(donor(level,state,job))
                ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),donor,reserveBench(donor)))return false;
        var batch=reserveBatch(level,state,donor);
        if(batch==null||donorStock(level,state,donor)!=batch.barrel()
                ||!MunicipalRawSupply.unchanged(batch.barrel(),batch.before()))return false;
        state.reconstructionCommit=true;
        try{
            MunicipalRawSupply.commit(batch.barrel(),batch.before(),batch.after());return true;
        }finally{
            try{changed(level,state);}finally{state.reconstructionCommit=false;}
        }
    }
    /** Observe real native elapsed work from the existing physical response
     * cadence; the ordinary duty alone owns the actual seed placement. */
    static void timberAttendance(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(state.reconstructionCommit||!claim(job)||job.repairCargo!=null||target(level,state,job)==null
                ||!worker.id.equals(job.repairWorker))return;
        var donor=donor(level,state,job);
        if(donor==null||!settled(worker,donor)||spare(donorStock(level,state,donor))>=0
                ||reserveBatch(level,state,donor)!=null)return;
        var task=timberTask(level,state,donor);
        if(task!=null&&(task.kind()==MunicipalTimberSupply.Kind.LOG||task.kind()==MunicipalTimberSupply.Kind.LEAF))
            MunicipalTimberSupply.work(level,state,job,donor,worker,donorStock(level,state,donor));
    }
    /** Same exact native inventory transfer for unused returns and the
     * admitted local iron delivery. No account or work fee changes. */
    private static boolean deposit(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,InfrastructurePlan.Facility destination){
        if(state.reconstructionCommit||!reserveCargo(job)||!job.repairCargo.carrier().equals(worker.id)
                ||!at(level,worker,destination))return false;
        var original=job.repairCargo;
        var type=ironCargo(job)?Items.IRON_INGOT:seedCargo(job)?Items.OAK_SAPLING:Items.BARREL;
        var stock=donorStock(level,state,destination);
        if(stock==null)return false;
        var before=MunicipalRawSupply.snapshot(stock);var after=new java.util.ArrayList<>(before);
        if(!MunicipalRawSupply.insert(after,new ItemStack(type))||!MunicipalRawSupply.unchanged(stock,before))return false;
        // A one-item deposit changes precisely one slot. The actual receipt
        // must not depend on unrelated slots remaining unchanged after a
        // synchronous native notification. Otherwise an accepted item can
        // remain in cargo and be delivered again on the next ordinary duty.
        int destinationSlot=-1;
        for(int i=0;i<before.size();i++)if(!ItemStack.matches(before.get(i),after.get(i))){
            if(destinationSlot>=0)return false;
            destinationSlot=i;
        }
        if(destinationSlot<0)return false;
        var expected=after.get(destinationSlot);
        state.reconstructionCommit=true;
        try{
            try{stock.setItem(destinationSlot,expected.copy());}
            finally{
                if(job.repairCargo==original&&ItemStack.matches(stock.getItem(destinationSlot),expected)){
                    job.repairCargo=null;worker.lastRoutineSlot=-1;changed(level,state);
                }
            }
            return job.repairCargo==null;
        }finally{state.reconstructionCommit=false;}
    }
    static boolean returnDuty(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker){
        if(!reserveCargo(job)||!job.repairCargo.carrier().equals(worker.id))return false;
        var donor=donorIdentity(level,state,job,job.repairCargo.supplier());
        if(donor==null)return true;
        if(worker.trip!=null)CityLifeService.updateTrip(level.getServer(),state,worker);
        if(worker.trip!=null)return true;
        if(settled(worker,donor)){
            worker.routine=Routine.WORKING;
            deposit(level,state,job,worker,donor);
        }else{worker.routine=Routine.COMMUTING;CityLifeService.travel(level.getServer(),state,worker,donor.id());}
        return true;
    }
    static CityRepairProcurement.Approach approach(ServerLevel level,CityLifeState state,Civilian worker,RepairJob job,boolean assigned){
        if(!claim(job))return null;
        InfrastructurePlan.Facility f;
        if(timberCargo(job)){
            f=assigned?timberDestination(level,state,job):null;
            if(f==null)f=donorIdentity(level,state,job,job.repairCargo.supplier());
        }else f=cargo(job)?assigned&&target(level,state,job)!=null?workshop(level,state,job)
                :donorIdentity(level,state,job,job.repairCargo.supplier()):assigned?donor(level,state,job):null;
        if(f==null||!settled(worker,f))return null;
        var point=MunicipalRepairSupply.locker(f);
        if(job.repairCargo==null&&spare(donorStock(level,state,f))<0){
            if(reserveBatch(level,state,f)!=null)point=reserveBench(f);
            else{
                var timber=timberTask(level,state,f);
                if(timber!=null)point=timber.position();
            }
        }
        return new CityRepairProcurement.Approach(f,point);
    }
    /** The native unit owns the write outcome, including failed callbacks.
     * Keep cargo only when the native unit proves its attempted write rolled back. */
    static boolean write(ServerLevel level,CityLifeState state,RepairJob job,InfrastructurePlan.Facility source,
                         Civilian worker,MunicipalRepairUnit.Unit unit){
        if(!state.reconstructionCommit||!job.writing||!cargo(job)||!job.repairCargo.carrier().equals(worker.id)
                ||!worker.id.equals(job.repairWorker)||!at(level,worker,source))return false;
        var attempt=MunicipalRepairUnit.attempt(level,source,unit);
        try{return attempt.write()==MunicipalRepairUnit.WriteOutcome.COMPLETED;}
        finally{
            if(attempt.outcome()!=MunicipalRepairUnit.WriteOutcome.ROLLED_BACK){job.repairCargo=null;changed(level,state);}
        }
    }
}
