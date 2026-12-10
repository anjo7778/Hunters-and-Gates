package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.MunicipalRainCollector;
import com.huntersandgates.city.infrastructure.MunicipalWaterReservoir;
import net.minecraft.world.level.block.Blocks;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Repairs recorded public blocks removed to air. Exact v5 utility containers
 * are rebuilt empty; all other inventory-bearing blocks remain excluded. */
public final class CityReconstruction {
    private CityReconstruction() {}
    public static void observe(ServerLevel level,List<BlockPos> threatened){
        var state=CityLifeService.state(level.getServer());var plan=InfrastructureServer.planFor(level).orElse(null);
        if(state==null||plan==null)return;
        MunicipalPowerService.invalidateThreatened(level,state,plan,threatened);
        MunicipalWaterService.invalidateThreatened(level,state,plan,threatened);
        if(state.repairs.size()>=256)return;
        Map<String,List<RepairBlock>> groups=new LinkedHashMap<>();int inspected=0;
        for(BlockPos pos:threatened){
            if(++inspected>512)break;if(!level.hasChunkAt(pos))continue;
            var facility=plan.at(pos.getX(),pos.getY(),pos.getZ()).orElse(null);if(facility==null)continue;
            // Finite public ore is stock, never a repairable construction asset.
            if(com.huntersandgates.city.infrastructure.MunicipalOreYard.cell(facility,pos)!=null)continue;
            var property=state.property(facility.id());if(property==null||property.owner.kind()!=OwnerKind.PUBLIC
                    ||property.renter!=null||CityLifeState.RESIDENTIAL.contains(property.kind))continue;
            BlockState previous=level.getBlockState(pos);if(previous.isAir()||!previous.getFluidState().isEmpty())continue;
            if(previous.hasBlockEntity()){
                previous=MunicipalEquipmentRepair.canonical(facility,pos,previous);if(previous==null)continue;
            }
            previous=emptyWaterVessel(facility,pos,previous);
            var structural=MunicipalRepairSupply.structuralCell(facility,pos);
            // Do not turn an unrelated replacement into a template repair order.
            if(structural!=null&&!previous.is(structural))continue;
            var blocks=groups.computeIfAbsent(facility.id(),ignored->new ArrayList<>());if(blocks.size()>=128)continue;
            Position position=new Position(pos.getX(),pos.getY(),pos.getZ());if(blocks.stream().anyMatch(b->b.position().equals(position)))continue;
            Map<String,String> properties=new java.util.TreeMap<>();previous.getValues().forEach((key,value)->properties.put(key.getName(),propertyValue(key,value)));
            blocks.add(new RepairBlock(position,BuiltInRegistries.BLOCK.getKey(previous.getBlock()).toString(),properties));
        }
        long cycle=CityLifeService.cycle(level.getServer());
        for(var entry:groups.entrySet()){
            if(state.repairs.size()>=256)break;
            var job=new RepairJob(UUID.randomUUID(),entry.getKey(),entry.getValue(),cycle);state.repairs.put(job.id,job);state.changed();
        }
        if(!groups.isEmpty())SocietyServices.changed(level.getServer());
    }
    @SuppressWarnings({"rawtypes","unchecked"}) private static String propertyValue(Property property,Comparable value){return property.getName(value);}
    public static int advance(ServerLevel level,CityLifeState state,long cycle,int budget){
        if(state.reconstructionCommit)return 0;
        state.reconstructionCommit=true;
        try{return advancePass(level,state,cycle,budget);}
        finally{state.reconstructionCommit=false;}
    }
    /** One ordinary bounded pass owns the shared reconstruction ledgers,
     * including cistern refills. Internal jobs still run in their normal
     * sequential order; synchronous native callbacks cannot nest a pass. */
    private static int advancePass(ServerLevel level,CityLifeState state,long cycle,int budget){
        int written=0,inspected=0;
        for(RepairJob job:List.copyOf(state.repairs.values())){
            if(inspected>=budget)break;if(job.writing)continue;if(job.complete()){
                if(job.bucketReturnPending())MunicipalBucketReturn.releaseInvalid(level,state,job);
                else CityRepairCrew.release(level,state,job);
                continue;
            }if(cycle<=job.observedCycle)continue;
            // A blocked early job must not monopolize every bounded pass.
            // The existing ordered save array preserves this round-robin
            // scheduling position; each job retains its original block cursor.
            if(state.repairs.remove(job.id,job)){state.repairs.put(job.id,job);state.changed();}
            if(job.work==RepairWork.WATER_REFILL){
                inspected++;written+=MunicipalWaterMaintenance.advance(level,state,job,cycle);continue;
            }
            var property=state.property(job.facility);var facility=InfrastructureServer.facility(level,job.facility).orElse(null);
            int restoredBefore=job.restored;
            if(property==null||facility==null||property.owner.kind()!=OwnerKind.PUBLIC||property.renter!=null){
                CityRepairCrew.release(level,state,job);job.abandonRemaining();state.changed();
                CityHistoryEvents.repair(level.getServer(),property,job,cycle);
                continue;
            }
            // Match the existing sponsored path: temporarily unavailable construction
            // or locked public property must not be modified or declared restored.
            if(property.locked||!InfrastructureServer.isReady(level,job.facility)){CityRepairCrew.release(level,state,job);continue;}
            if(job.supportState()&&!facility.municipalStructuralRepairPilot()){CityRepairCrew.release(level,state,job);continue;}
            while(job.cursor<job.blocks.size()&&inspected<budget){
                if(job.paidAhead.contains(job.cursor)){
                    inspected++;
                    if(!MunicipalRepairSelection.paidHeadPresent(level,facility,job))break;
                    job.acknowledgePaidHead();state.changed();continue;
                }
                if(MunicipalRepairSelection.refresh(level,facility,job))state.changed();
                boolean support=job.supportIndex>=0;
                int index=job.workIndex();
                RepairBlock repair=job.blocks.get(index);Position point=repair.position();BlockPos pos=new BlockPos(point.x(),point.y(),point.z());
                if(!level.hasChunkAt(pos))break;
                int inspectionCost=support?2:1; // Current door plus its exact selected floor.
                if(inspected+inspectionCost>budget)break;
                inspected+=inspectionCost;
                if(support&&!MunicipalRepairSelection.ready(level,facility,job))break;
                BlockState previous=emptyWaterVessel(facility,pos,restore(repair));
                boolean inspectDoor=facility.municipalStructuralRepairPilot()&&previous!=null
                        &&MunicipalRepairUnit.doorNeedsInspection(level,facility,pos,previous);
                if(!facility.footprint().contains(point.x(),point.z())||point.y()<facility.minimumY()
                        ||point.y()>facility.maximumY()||!level.getWorldBorder().isWithinBounds(pos)
                        ||!level.getBlockState(pos).isAir()&&!inspectDoor||level.getBlockEntity(pos)!=null){
                    if(support)break;job.cursor++;state.changed();continue;
                }
                // People and native vehicle collision bodies may move away later. Do not
                // abandon their original block permanently, and do not mistake loose
                // explosion drops for an occupied room or delete those item entities.
                if(!level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(pos),entity->
                        entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith()).isEmpty())break;
                if(com.huntersandgates.city.infrastructure.MunicipalOreYard.cell(facility,pos)!=null){job.cursor++;state.changed();continue;}
                if(previous==null||previous.hasBlockEntity()&&MunicipalEquipmentRepair.canonical(facility,pos,previous)==null
                        ||!previous.getFluidState().isEmpty()){
                    if(facility.municipalStructuralRepairPilot())break;
                    job.cursor++;state.changed();continue;
                }
                String workshop=CityLifeService.nearest(state,property.country,property.city,java.util.Set.of("WORKSHOP"),"");
                boolean materialBacked=MunicipalRepairSupply.required(facility,pos);
                var required=materialBacked?MunicipalRepairSupply.requiredItem(facility,pos,previous):null;
                boolean nativeUnit=facility.municipalStructuralRepairPilot()||facility.municipalOperatingUtilities()
                        ||MunicipalEquipmentRepair.canonical(facility,pos,previous)!=null;
                var unit=nativeUnit&&required!=null
                        ?MunicipalRepairUnit.resolve(facility,pos,required.replacement()):null;
                if(facility.municipalStructuralRepairPilot()||nativeUnit&&materialBacked){
                    if(required==null||MunicipalRepairUnit.blocked(level,facility,unit)!=null)break;
                    int extra=Math.max(0,MunicipalRepairUnit.missing(level,unit)-1);
                    if(inspected+extra>budget)break;
                    inspected+=extra;
                }
                var company=materialBacked?CityRepairCrew.provider(level,state,job,property):state.business(workshop);
                if(company==null||state.publicBalance(property.country)<1||company.cash>=CityLifeState.MAX_MONEY){
                    CityRepairCrew.release(level,state,job);break;
                }
                // Reserve no route chunks and overwrite no replacement block or inventory.
                // Failed native writes are retryable, not completed work. Keep the
                // same original block and payment until the world actually changes.
                Civilian worker=null;
                MunicipalRepairSupply.Input input=null;
                if(materialBacked){
                    input=MunicipalRepairSupply.prepare(level,state,facility,pos,previous);
                    if(input==null){if(!CityRepairProcurement.request(level,state,job))CityRepairCrew.release(level,state,job);break;}
                    worker=CityRepairCrew.readyWorker(level,state,job,property,company);
                    if(worker==null)break;
                }
                job.writing=true;
                try{
                    if(materialBacked){
                        var reserved=input;
                        boolean completed=unit==null?MunicipalRepairSupply.consumeForWrite(level,reserved,
                                ()->writeOriginal(level,pos,reserved.required().replacement())):
                                MunicipalRepairSupply.consumeForWrite(level,reserved,MunicipalRepairUnit.attempt(level,facility,unit));
                        if(!completed)break;
                    }else{
                        CityRepairCrew.release(level,state,job);
                        if(!writeOriginal(level,pos,previous))break;
                    }
                    // The supporting floor is its own paid original record.
                    // Its receipt joins the prefix later without a second
                    // input, work fee, wage call or claimed native write.
                    state.publicFunds.put(property.country,state.publicBalance(property.country)-1);company.cash++;
                    job.completedRecord(index);written++;
                    if(worker!=null)state.payWork(worker.id,cycle);
                    state.changed();
                }finally{job.writing=false;}
                if(support)break; // Continue the same saved door on the ordinary next pass.
            }
            if(job.complete())CityRepairCrew.release(level,state,job);
            if(job.restored>restoredBefore||job.complete())
                CityHistoryEvents.repair(level.getServer(),property,job,cycle);
        }
        state.repairs.entrySet().removeIf(e->e.getValue().complete()&&!e.getValue().bucketReturnPending()&&e.getValue().repairCargo==null&&cycle-e.getValue().observedCycle>30);
        return written;
    }
    /** Exact current native work item; no client supplies its block, position or price. */
    record SponsorTarget(RepairJob job,CityLifeState.Property property,InfrastructurePlan.Facility facility,
                         Business company,int headCursor,int cursor,BlockPos position,BlockState original) {}
    static SponsorTarget sponsorTarget(ServerLevel level,CityLifeState state,RepairJob job,long cycle) {
        if(state.reconstructionCommit||job==null||job.writing||job.work!=RepairWork.RESTORE_BLOCK||state.repairs.get(job.id)!=job||job.complete()||cycle<=job.observedCycle)return null;
        var property=state.property(job.facility);
        var facility=InfrastructureServer.facility(level,job.facility).orElse(null);
        if(property==null||facility==null||property.owner.kind()!=OwnerKind.PUBLIC||property.renter!=null||
                property.locked||CityLifeState.RESIDENTIAL.contains(property.kind)||
                !InfrastructureServer.isReady(level,job.facility))return null;
        if(job.supportState()&&!facility.municipalStructuralRepairPilot()
                ||job.paidAhead.contains(job.workIndex())||job.supportIndex>=0&&job.repairCargo!=null
                ||!MunicipalRepairSelection.ready(level,facility,job))return null;
        int index=job.workIndex();var repair=job.blocks.get(index);var point=repair.position();
        var pos=new BlockPos(point.x(),point.y(),point.z());
        var previous=emptyWaterVessel(facility,pos,restore(repair));
        boolean inspectDoor=facility.municipalStructuralRepairPilot()&&previous!=null&&level.hasChunkAt(pos)
                &&MunicipalRepairUnit.doorNeedsInspection(level,facility,pos,previous);
        if(!facility.footprint().contains(point.x(),point.z())||point.y()<facility.minimumY()||
                point.y()>facility.maximumY()||!level.getWorldBorder().isWithinBounds(pos)||!level.hasChunkAt(pos)||
                !level.getBlockState(pos).isAir()&&!inspectDoor||level.getBlockEntity(pos)!=null)return null;
        if(com.huntersandgates.city.infrastructure.MunicipalOreYard.cell(facility,pos)!=null)return null;
        if(previous==null||previous.isAir()||previous.hasBlockEntity()&&MunicipalEquipmentRepair.canonical(facility,pos,previous)==null
                ||!previous.getFluidState().isEmpty())return null;
        String workshop=CityLifeService.nearest(state,property.country,property.city,java.util.Set.of("WORKSHOP"),"");
        var company=MunicipalRepairSupply.required(facility,pos)?CityRepairCrew.provider(level,state,job,property):state.business(workshop);
        if(company==null||company.cash>=CityLifeState.MAX_MONEY||state.externalInflow>=CityLifeState.MAX_MONEY)return null;
        if(MunicipalRepairSupply.required(facility,pos)&&MunicipalRepairSupply.prepare(level,state,facility,pos,previous)==null)return null;
        if(facility.municipalStructuralRepairPilot()||(facility.municipalOperatingUtilities()
                ||MunicipalEquipmentRepair.canonical(facility,pos,previous)!=null)&&MunicipalRepairSupply.required(facility,pos)){
            var required=MunicipalRepairSupply.requiredItem(facility,pos,previous);
            if(required==null||MunicipalRepairUnit.blocked(level,facility,MunicipalRepairUnit.resolve(facility,pos,required.replacement()))!=null)return null;
        }
        return new SponsorTarget(job,property,facility,company,job.cursor,index,pos,previous);
    }

    /** Same original-block work, paid from an explicit sponsor rather than the public treasury. */
    static boolean sponsor(ServerPlayer player,CityLifeState state,SponsorTarget target,long cycle) {
        if(state.reconstructionCommit)return false;
        var level=player.serverLevel();
        var current=sponsorTarget(level,state,target.job(),cycle);
        if(current==null||!current.equals(target)||!player.isAlive()||player.isRemoved()||player.isCreative()||
                player.isSpectator()||player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(target.position()))>8*8||
                TrainingService.active(player)||!PlayerGuildFunds.spend(player,1))return false;
        boolean paid=false;
        state.reconstructionCommit=true;
        target.job().writing=true;
        try {
            if(MunicipalRepairSupply.required(target.facility(),target.position())){
                var input=MunicipalRepairSupply.prepare(level,state,target.facility(),target.position(),target.original());
                boolean nativeUnit=target.facility().municipalStructuralRepairPilot()||target.facility().municipalOperatingUtilities()
                        ||MunicipalEquipmentRepair.canonical(target.facility(),target.position(),target.original())!=null;
                var unit=input!=null&&nativeUnit
                        ?MunicipalRepairUnit.resolve(target.facility(),target.position(),input.required().replacement()):null;
                boolean completed=nativeUnit?MunicipalRepairSupply.consumeForWrite(level,input,
                        MunicipalRepairUnit.attempt(level,target.facility(),unit)):
                        MunicipalRepairSupply.consumeForWrite(level,input,()->writeOriginal(level,target.position(),input.required().replacement()));
                if(!completed)return false;
            }else if(!writeOriginal(level,target.position(),target.original()))return false;
            target.company().cash++;state.externalInflow++;
            target.job().completedRecord(target.cursor());state.changed();
            if(target.job().complete())CityRepairCrew.release(level,state,target.job());
            paid=true;
            SocietyServices.changed(level.getServer());
            return true;
        } finally {
            try{
                if(!paid&&!PlayerGuildFunds.add(player,1))
                    throw new IllegalStateException("Native wallet could not refund failed sponsored repair");
            }finally{
                target.job().writing=false;
                state.reconstructionCommit=false;
            }
        }
    }

    /** Bootstrap only the destroyed authored stock locker from its existing
     * unpaid courier item. No destination inventory exists to receive it.
     * The same worker must arrive and perform native work before either the
     * supplier's delivery price or ordinary one-gold labor fee is settled. */
    static boolean restoreCarriedUtility(ServerLevel level,CityLifeState state,RepairJob job,Civilian worker,
                                         InfrastructurePlan.Facility source){
        if(state==null||!level.getServer().isSameThread()||CityLifeService.state(level.getServer())!=state
                ||state.reconstructionCommit||job==null||job.writing||job.complete()
                ||job.work!=RepairWork.RESTORE_BLOCK||state.repairs.get(job.id)!=job||worker==null||source==null)return false;
        var facility=InfrastructureServer.facility(level,job.facility).orElse(null);
        var cargo=job.repairCargo;
        boolean depot=CityRepairProcurement.depotRecovery(level,state,job,source);
        long cycle=CityLifeService.cycle(level.getServer());
        if(facility==null||!MunicipalEquipmentRepair.publicSite(level,facility)||cycle<=job.observedCycle
                ||!facility.site().equals(source.site())||cargo==null||!cargo.item().equals("minecraft:barrel")
                ||!cargo.supplier().equals(source.id())||!cargo.carrier().equals(worker.id)
                ||!worker.id.equals(job.repairWorker)||cargo.cursor()!=job.workIndex()
                ||job.supportState()||job.paidAhead.contains(job.workIndex())
                ||worker.job!=Job.ENGINEER||worker.routine!=Routine.WORKING||worker.health<16||worker.recoveryUntil>=0
                ||!CityRepairCrew.incidentFree(state,worker)||CityDevelopment.assigned(state,worker)
                ||!(depot?facility.id():source.id()).equals(worker.workplace)||!CityRepairProcurement.settledAt(worker,facility))return false;
        if(InfrastructureServer.planFor(level).flatMap(p->p.repairSupplierAt(facility.site()))
                .filter((depot?facility:source)::equals).isEmpty())return false;
        String employer=worker.workplace;
        var company=state.business(employer);var supplier=state.property(source.id());
        if(company==null||company.job!=Job.ENGINEER||!company.employees.contains(worker.id)
                ||supplier==null||!supplier.owner.equals(Owner.publicOwner(source.countryId()))
                ||supplier.locked||supplier.renter!=null||!source.kind().name().equals(depot?"GOVERNMENT":"WORKSHOP")
                ||!InfrastructureServer.isReady(level,source.id())
                ||InfrastructureServer.facility(level,source.id()).filter(source::equals).isEmpty())return false;
        int index=job.workIndex();var record=job.blocks.get(index);var p=record.position();
        var pos=new BlockPos(p.x(),p.y(),p.z());
        if(!MunicipalRepairSupply.locker(facility).equals(pos)
                ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),facility,pos))return false;
        var required=MunicipalRepairSupply.requiredItem(facility,pos,restore(record));
        if(required==null||required.item()!=net.minecraft.world.item.Items.BARREL||required.count()!=1)return false;
        var unit=MunicipalRepairUnit.resolve(facility,pos,required.replacement());
        if(MunicipalRepairUnit.blocked(level,facility,unit)!=null)return false;
        long price=depot?0:RepairMaterialPolicy.price(cargo.item());
        if(!carriedUtilityPayable(state,facility,company,worker,cycle,price))return false;
        var write=MunicipalRepairUnit.attempt(level,facility,unit);
        state.reconstructionCommit=true;job.writing=true;
        try{
            if(write.write()!=MunicipalRepairUnit.WriteOutcome.COMPLETED)return false;
            // Synchronous native callbacks may alter custody or permission.
            // Such a retained physical item cannot justify a second cargo,
            // negative account, payment, or a completed work receipt.
            if(state.repairs.get(job.id)!=job||job.workIndex()!=index||!cargo.equals(job.repairCargo)
                    ||!MunicipalEquipmentRepair.publicSite(level,facility)
                    ||state.civilian(worker.id)!=worker||!worker.workplace.equals(employer)||state.business(employer)!=company
                    ||!company.employees.contains(worker.id)||worker.job!=Job.ENGINEER||worker.routine!=Routine.WORKING
                    ||worker.health<16||worker.recoveryUntil>=0||!CityRepairCrew.incidentFree(state,worker)||CityDevelopment.assigned(state,worker)
                    ||state.property(source.id())!=supplier||!supplier.owner.equals(Owner.publicOwner(source.countryId()))
                    ||supplier.locked||supplier.renter!=null||!InfrastructureServer.isReady(level,source.id())
                    ||InfrastructureServer.facility(level,source.id()).filter(source::equals).isEmpty()
                    ||!worker.id.equals(job.repairWorker)||!CityRepairProcurement.settledAt(worker,facility)
                    ||!CityRepairCrew.present(level,CityLifeService.transitBody(level,worker.id),facility,pos)
                    ||!carriedUtilityPayable(state,facility,company,worker,cycle,price))return false;
            state.publicFunds.put(facility.countryId(),state.publicBalance(facility.countryId())-price-1);
            company.cash+=price+1;company.totalSales+=price;job.repairCargo=null;
            job.completedRecord(index);state.payWork(worker.id,cycle);state.changed();
            if(job.complete())CityRepairCrew.release(level,state,job);
            CityHistoryRuntime.repair(level,state.property(facility.id()),job,cycle);
            SocietyServices.changed(level.getServer());return true;
        }finally{
            if(write.outcome()!=MunicipalRepairUnit.WriteOutcome.ROLLED_BACK&&cargo.equals(job.repairCargo)){
                job.repairCargo=null;state.changed();SocietyServices.changed(level.getServer());
            }
            job.writing=false;state.reconstructionCommit=false;
        }
    }

    private static boolean carriedUtilityPayable(CityLifeState state,InfrastructurePlan.Facility facility,Business company,
                                                  Civilian worker,long cycle,long price){
        if(price<0||company.country!=facility.countryId()||state.publicBalance(facility.countryId())<price+1
                ||company.cash>CityLifeState.MAX_MONEY-price-1||company.totalSales>Long.MAX_VALUE-price)return false;
        long wage=cycle<=worker.lastPaidCycle?0:Math.min(CityLifeState.wage(worker.job),
                Math.min(company.cash+price+1,CityLifeState.MAX_MONEY-worker.gold));
        return company.totalWages<=Long.MAX_VALUE-wage;
    }

    /** Bounded read-only local terminal details. The locker is a real
     * native barrel, not a button that conjures a supply or reserves labor. */
    public static List<String> supplyStatus(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility){
        if(!facility.municipalMaterialRepairPilot()&&!facility.municipalOperatingUtilities()&&!facility.municipalOperatingSupplier())return List.of();
        var property=state.property(facility.id());
        if(property==null||!property.owner.equals(Owner.publicOwner(property.country))||property.renter!=null||property.locked)return List.of();
        var rows=new ArrayList<String>();
        for(var job:state.repairs.values()){
            if(!job.facility.equals(facility.id()))continue;
            if(job.complete()){
                if(job.bucketReturnPending()||job.repairCargo!=null){rows.add(CityRepairProcurement.status(job));
                    if(!job.bucketReturnPending()&&!job.emptyBucketCargo())rows.add("Repair complete; unused cargo retained for return.");}
                if(rows.size()>=8)break;
                continue;
            }
            String supportStatus=MunicipalRepairSelection.status(level,facility,job);
            if(supportStatus!=null)rows.add(supportStatus);
            if(job.paidAhead.contains(job.cursor)){
                rows.add("Previously paid support awaits loaded original-state inspection; no second material or work fee is due.");
                if(rows.size()>=8)break;continue;
            }
            var selected=job.supportIndex<0?null:MunicipalRepairSelection.at(facility,job,job.supportIndex);
            if(selected!=null&&MunicipalRepairUnit.completed(level,facility,selected.unit())){
                if(job.repairCargo!=null)rows.add(CityRepairProcurement.status(job));
                if(rows.size()>=8)break;continue;
            }
            var block=job.blocks.get(job.workIndex());var p=block.position();var pos=new BlockPos(p.x(),p.y(),p.z());
            if(job.work==RepairWork.WATER_REFILL){
                rows.add(MunicipalWaterMaintenance.status(level,state,facility,pos));
                rows.add(CityRepairProcurement.status(level,state,job));
                if(rows.size()>=8)break;
                continue;
            }
            if(!MunicipalRepairSupply.required(facility,pos))continue;
            var original=restore(block);
            rows.add(original==null?"Unsupported original repair material.":MunicipalRepairSupply.materialStatus(level,state,facility,pos,original));
            if(facility.municipalStructuralRepairPilot()||facility.municipalOperatingUtilities()
                    ||MunicipalEquipmentRepair.authored(facility,pos)!=null){
                var required=original==null?null:MunicipalRepairSupply.requiredItem(facility,pos,original);
                String reason=MunicipalRepairUnit.blocked(level,facility,required==null?null:MunicipalRepairUnit.resolve(facility,pos,required.replacement()));
                if(reason!=null)rows.add("Repair held: "+reason);
            }
            rows.add(CityRepairProcurement.supplied(facility)?CityRepairProcurement.status(level,state,job):
                    job.repairWorker==null?"Waiting for an eligible local engineer.":"Engineer assigned; actual worksite attendance required.");
            if(rows.size()>=8)break;
        }
        return rows.stream().limit(8).toList();
    }
    /** Used by both native funded repair paths; never load or overwrite a block/body. */
    private static boolean writeOriginal(ServerLevel level,BlockPos pos,BlockState previous) {
        return level.hasChunkAt(pos)&&level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null&&
                level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(pos),entity->
                        entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith()).isEmpty()&&
                level.setBlock(pos,previous,3);
    }

    /** The vessel is infrastructure; collected water is finite stock. A
     * legacy saved full-collector or reservoir record must not restore water for a fee. */
    private static BlockState emptyWaterVessel(InfrastructurePlan.Facility facility,BlockPos pos,BlockState previous){
        if(previous==null||!previous.is(Blocks.WATER_CAULDRON))return previous;
        boolean collector=facility.municipalRainSupplier()&&MunicipalRainCollector.position(facility).equals(pos);
        boolean operatingVessel=facility.municipalOperatingUtilities()&&(
                com.huntersandgates.city.infrastructure.MunicipalWaterFixtures.cells(facility).stream()
                    .anyMatch(c->c.block()==Blocks.WATER_CAULDRON&&c.position().equals(pos))
                ||com.huntersandgates.city.infrastructure.MunicipalWaterFixtures.operatingPositions(facility).contains(pos));
        return collector||operatingVessel||MunicipalWaterReservoir.cells(facility).contains(pos)
                ?Blocks.CAULDRON.defaultBlockState():previous;
    }

    static BlockState restore(RepairBlock repair){
        ResourceLocation key=ResourceLocation.tryParse(repair.block());if(key==null||!BuiltInRegistries.BLOCK.containsKey(key))return null;
        var block=BuiltInRegistries.BLOCK.get(key);BlockState state=block.defaultBlockState();
        for(var entry:repair.properties().entrySet()){
            var property=block.getStateDefinition().getProperty(entry.getKey());if(property==null)return null;
            state=withValue(state,property,entry.getValue());if(state==null)return null;
        }
        return state;
    }
    private static <T extends Comparable<T>> BlockState withValue(BlockState state,Property<T> property,String value){var decoded=property.getValue(value);return decoded.isPresent()?state.setValue(property,decoded.get()):null;}
}
