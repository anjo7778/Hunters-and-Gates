package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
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

/** Repairs recorded public blocks removed to air; the versioned supplier
 * additionally replaces its exact native furnace empty, never its contents. */
public final class CityReconstruction {
    private CityReconstruction() {}
    public static void observe(ServerLevel level,List<BlockPos> threatened){
        var state=CityLifeService.state(level.getServer());var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!MunicipalPowerService.bound(state,plan))return;
        MunicipalPowerService.invalidateThreatened(level,state,plan,threatened);
        MunicipalWaterService.invalidateThreatened(level,state,plan,threatened);
        if(state.repairs.size()>=256)return;
        // Repeated or overlapping native incident observations share the original
        // unpaid repair claim. A completed prefix or paid-ahead physical support
        // may be damaged again and must remain eligible for a distinct new job.
        Map<String,java.util.Set<Position>> outstanding=new LinkedHashMap<>();
        for(RepairJob existing:state.repairs.values()){
            if(existing.work!=RepairWork.RESTORE_BLOCK||existing.complete())continue;
            var claims=outstanding.computeIfAbsent(existing.facility,ignored->new java.util.HashSet<>());
            for(int index=existing.cursor;index<existing.blocks.size();index++){
                if(!existing.paidAhead.contains(index))claims.add(existing.blocks.get(index).position());
            }
        }
        Map<String,List<RepairBlock>> groups=new LinkedHashMap<>();
        Map<String,RepairFunding> funding=new LinkedHashMap<>();
        Map<String,List<RepairBlock>> roadGroups=new LinkedHashMap<>();
        Map<String,RoadRepairTarget> roads=new LinkedHashMap<>();
        Map<String,Map<Position,RepairBlock>> privateStorage=new LinkedHashMap<>();
        Map<String,RepairBlock> storageClaims=new LinkedHashMap<>();int inspected=0;
        for(BlockPos pos:threatened){
            if(++inspected>512)break;if(!level.hasChunkAt(pos))continue;
            var facility=plan.at(pos.getX(),pos.getY(),pos.getZ()).orElse(null);
            if(facility==null){
                var road=CityOriginalRepair.roadObservation(level,state,plan,pos);if(road==null)continue;
                var proof=road.proof();var source=road.source();
                var position=new Position(pos.getX(),pos.getY(),pos.getZ());
                if(outstanding.getOrDefault(source.id(),java.util.Set.of()).contains(position))continue;
                var blocks=roadGroups.computeIfAbsent(source.id(),ignored->new ArrayList<>());
                if(blocks.stream().noneMatch(b->b.position().equals(position)))blocks.add(record(pos,proof.state()));
                roads.put(source.id(),new RoadRepairTarget(proof.fingerprint(),proof.palette(),proof.country(),proof.city()));continue;
            }
            if(CityOriginalRepair.commissioned(state,facility)){
                var property=state.property(facility.id());if(property==null||property.renter!=null)continue;
                var actual=level.getBlockState(pos);var original=CityOriginalRepair.observed(level,state,facility,pos,actual);
                if(original==null)continue;
                var canonical=CityOriginalRepair.canonical(pos,actual);var claim=record(canonical,original);
                if(outstanding.getOrDefault(facility.id(),java.util.Set.of()).contains(claim.position()))continue;
                funding.put(facility.id(),new RepairFunding(property.owner,property.version));
                if(original.is(net.minecraft.world.level.block.Blocks.BARREL)){
                    privateStorage.computeIfAbsent(facility.id(),ignored->new LinkedHashMap<>()).putIfAbsent(claim.position(),claim);continue;
                }
                var blocks=groups.computeIfAbsent(facility.id(),ignored->new ArrayList<>());
                if(blocks.stream().noneMatch(b->b.position().equals(claim.position())))blocks.add(claim);
                continue;
            }
            // Finite public ore is stock, never a repairable construction asset.
            if(com.huntersandgates.city.infrastructure.MunicipalOreYard.cell(facility,pos)!=null
                    ||com.huntersandgates.city.infrastructure.MunicipalRegionalStoneYard.cell(facility,pos)
                    ||com.huntersandgates.city.infrastructure.MunicipalRegionalOreYard.resource(facility,pos)!=null)continue;
            var property=state.property(facility.id());if(property==null||property.owner.kind()!=OwnerKind.PUBLIC
                    ||property.renter!=null||CityLifeState.RESIDENTIAL.contains(property.kind))continue;
            BlockState previous=level.getBlockState(pos);
            // Native timber is a renewable resource, not original paid
            // building material. A disaster must never regenerate its loot.
            if(com.huntersandgates.city.infrastructure.MunicipalTimberYard.resource(facility,pos,previous)
                    ||com.huntersandgates.city.infrastructure.MunicipalRegionalCaneYard.resource(facility,pos,previous))continue;
            if(previous.isAir()||!previous.getFluidState().isEmpty()
                    ||previous.hasBlockEntity()&&!MunicipalWorkshopAssets.recordable(level,state,facility,pos,previous))continue;
            if(MunicipalWorkshopAssets.cell(facility,pos)&&!MunicipalWorkshopAssets.recordable(level,state,facility,pos,previous))continue;
            var structural=MunicipalRepairSupply.structuralCell(facility,pos);
            // Do not turn an unrelated replacement into a template repair order.
            if(structural!=null&&!previous.is(structural))continue;
            Position position=new Position(pos.getX(),pos.getY(),pos.getZ());
            if(outstanding.getOrDefault(facility.id(),java.util.Set.of()).contains(position))continue;
            Map<String,String> properties=new java.util.TreeMap<>();previous.getValues().forEach((key,value)->properties.put(key.getName(),propertyValue(key,value)));
            var record=new RepairBlock(position,BuiltInRegistries.BLOCK.getKey(previous.getBlock()).toString(),properties);
            if(facility.municipalWorkshopAssetRepair()&&pos.equals(MunicipalRepairSupply.locker(facility))
                    &&previous.is(net.minecraft.world.level.block.Blocks.BARREL)){
                // Independent stock-owner repair must not be behind hardware
                // that itself requires this destroyed stock.
                storageClaims.putIfAbsent(facility.id(),record);continue;
            }
            var blocks=groups.computeIfAbsent(facility.id(),ignored->new ArrayList<>());
            if(blocks.stream().anyMatch(b->b.position().equals(position)))continue;
            blocks.add(record);
        }
        long cycle=CityLifeService.cycle(level.getServer());
        for(var entry:storageClaims.entrySet()){
            if(state.repairs.size()>=256)break;
            var job=new RepairJob(UUID.randomUUID(),entry.getKey(),List.of(entry.getValue()),cycle);
            state.repairs.put(job.id,job);state.changed();
        }
        privateLockers:
        for(var entry:privateStorage.entrySet())for(var block:entry.getValue().values()){
            if(state.repairs.size()>=256)break privateLockers;
            var job=new RepairJob(UUID.randomUUID(),entry.getKey(),List.of(block),cycle);job.funding=funding.get(entry.getKey());
            state.repairs.put(job.id,job);state.changed();
        }
        // Keep the original bounded job and save codec. Large incidents
        // can create several jobs for a facility instead of losing records.
        groupJobs:
        for(var entry:groups.entrySet()){
            if(funding.containsKey(entry.getKey()))entry.getValue().sort(java.util.Comparator.comparingInt((RepairBlock b)->b.position().y())
                    .thenComparingInt(b->b.position().z()).thenComparingInt(b->b.position().x()));
            for(var batch:observationBatches(entry.getValue())){
                if(state.repairs.size()>=256)break groupJobs;
                var job=new RepairJob(UUID.randomUUID(),entry.getKey(),batch,cycle);job.funding=funding.get(entry.getKey());
                state.repairs.put(job.id,job);state.changed();
            }
        }
        roadJobs:
        for(var entry:roadGroups.entrySet())for(var batch:observationBatches(entry.getValue())){
            if(state.repairs.size()>=256)break roadJobs;
            var job=new RepairJob(UUID.randomUUID(),entry.getKey(),batch,cycle);job.roadTarget=roads.get(entry.getKey());
            state.repairs.put(job.id,job);state.changed();
        }
        if(!groups.isEmpty()||!storageClaims.isEmpty()||!privateStorage.isEmpty()||!roadGroups.isEmpty())SocietyServices.changed(level.getServer());
    }
    private static RepairBlock record(BlockPos position,BlockState state){
        Map<String,String> properties=new java.util.TreeMap<>();state.getValues().forEach((key,value)->properties.put(key.getName(),propertyValue(key,value)));
        return new RepairBlock(new Position(position.getX(),position.getY(),position.getZ()),BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),properties);
    }
    /** Preserve observed order within each job, keeping both original iron
     * door halves and their supporting floor together across job boundaries.
     * Small incidents retain their existing exact order. */
    static List<List<RepairBlock>> observationBatches(List<RepairBlock> blocks){
        if(blocks.isEmpty())return List.of();
        if(blocks.size()<=128)return List.of(List.copyOf(blocks));
        var sizes=new LinkedHashMap<Position,Integer>();
        for(var block:blocks)sizes.merge(observationUnit(block),1,Integer::sum);
        var batches=new LinkedHashMap<Position,Integer>();
        var rows=new ArrayList<List<RepairBlock>>();
        rows.add(new ArrayList<>());
        int used=0;
        for(var entry:sizes.entrySet()){
            int size=entry.getValue();
            // Distinct original positions admit at most the floor and two
            // door halves per key, within the original persisted job bound.
            if(used+size>128){rows.add(new ArrayList<>());used=0;}
            batches.put(entry.getKey(),rows.size()-1);used+=size;
        }
        for(var block:blocks)rows.get(batches.get(observationUnit(block))).add(block);
        return rows.stream().map(List::copyOf).toList();
    }
    private static Position observationUnit(RepairBlock block){
        var p=block.position();
        if(!"minecraft:iron_door".equals(block.block()))return p;
        int offset=switch(block.properties().getOrDefault("half","lower")){
            case "lower" -> 1;
            case "upper" -> 2;
            default -> 0;
        };
        return p.y()-offset>=-64?new Position(p.x(),p.y()-offset,p.z()):p;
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
            if(inspected>=budget)break;if(job.writing)continue;
            if(job.complete()){
                if(MunicipalBucketReturn.pending(job)){
                    inspected++;
                    if(state.repairs.remove(job.id,job)){state.repairs.put(job.id,job);state.changed();}
                    MunicipalBucketReturn.reserve(level,state,job);
                }else CityRepairCrew.release(level,state,job);
                continue;
            }
            if(cycle<=job.observedCycle)continue;
            // A blocked early job must not monopolize every bounded pass.
            // The existing ordered save array preserves this round-robin
            // scheduling position; each job retains its original block cursor.
            if(state.repairs.remove(job.id,job)){state.repairs.put(job.id,job);state.changed();}
            if(job.work==RepairWork.WATER_REFILL){
                inspected++;written+=MunicipalWaterMaintenance.advance(level,state,job,cycle);continue;
            }
            if(CityOriginalRepair.managed(job)){
                int before=job.restored;var progress=CityOriginalRepair.advance(level,state,job,cycle,budget-inspected);
                inspected+=progress.inspected();written+=progress.written();
                if(job.restored>before||job.complete())CityHistoryRuntime.repair(level,state.property(job.facility),job,cycle);
                continue;
            }
            if(CityRepairProcurement.hasConstructionWork(state,job)){inspected++;continue;}
            var property=state.property(job.facility);var facility=InfrastructureServer.facility(level,job.facility).orElse(null);
            int restoredBefore=job.restored;
            if(property==null||facility==null||property.owner.kind()!=OwnerKind.PUBLIC||property.renter!=null){
                CityRepairCrew.release(level,state,job);job.abandonRemaining();state.changed();
                CityHistoryEvents.repair(level.getServer(),property,job,cycle);
                CityHistoryRuntime.repair(level,property,job,cycle);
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
                BlockState previous=restore(repair);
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
                if(previous==null||previous.hasBlockEntity()&&!MunicipalWorkshopAssets.machine(facility,pos,previous)||!previous.getFluidState().isEmpty()){
                    if(facility.municipalStructuralRepairPilot()||MunicipalWorkshopAssets.cell(facility,pos))break;
                    job.cursor++;state.changed();continue;
                }
                String workshop=CityLifeService.nearest(state,property.country,property.city,java.util.Set.of("WORKSHOP"),"");
                boolean materialBacked=MunicipalRepairSupply.required(facility,pos);
                var required=materialBacked?MunicipalRepairSupply.requiredItem(facility,pos,previous):null;
                boolean unitBacked=facility.municipalStructuralRepairPilot()||MunicipalRepairSupply.waterReservoir(facility,pos)||MunicipalWorkshopAssets.cell(facility,pos);
                var unit=unitBacked&&required!=null
                        ?MunicipalRepairUnit.resolve(facility,pos,required.replacement()):null;
                if(unitBacked){
                    if(required==null||MunicipalRepairUnit.blocked(level,facility,unit)!=null)break;
                    int extra=Math.max(0,MunicipalRepairUnit.missing(level,unit)-1);
                    if(inspected+extra>budget)break;
                    inspected+=extra;
                }
                boolean lockerRecovery=MunicipalStorageRecovery.claim(job)&&facility.municipalWorkshopAssetRepair()
                        &&pos.equals(MunicipalRepairSupply.locker(facility));
                var company=lockerRecovery?state.business(facility.id()):materialBacked?CityRepairCrew.provider(level,state,job,property):state.business(workshop);
                if(company==null||state.publicBalance(property.country)<1||company.cash>=CityLifeState.MAX_MONEY){
                    CityRepairCrew.release(level,state,job);break;
                }
                // Reserve no route chunks and overwrite no replacement block or inventory.
                // Failed native writes are retryable, not completed work. Keep the
                // same original block and payment until the world actually changes.
                Civilian worker=null;
                MunicipalRepairSupply.Input input=null;
                if(lockerRecovery){
                    worker=MunicipalStorageRecovery.readyWorker(level,state,job);
                    if(worker==null)break;
                }else if(materialBacked){
                    input=MunicipalRepairSupply.prepare(level,state,facility,pos,previous);
                    if(input==null){
                        if(!MunicipalRepairProduction.requestWorkshopHardware(level,state,job)
                                &&!CityRepairProcurement.request(level,state,job))CityRepairCrew.release(level,state,job);
                        break;
                    }
                    worker=CityRepairCrew.readyWorker(level,state,job,property,company);
                    if(worker==null)break;
                }
                job.writing=true;
                try{
                    if(lockerRecovery){
                        if(!MunicipalStorageRecovery.write(level,state,job,facility,worker,unit))break;
                    }else if(materialBacked){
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
        state.repairs.entrySet().removeIf(e->e.getValue().complete()&&!e.getValue().bucketReturn&&e.getValue().repairCargo==null
                &&e.getValue().repairPayment==null&&e.getValue().repairEscrow==0
                &&state.constructionWorks.values().stream().noneMatch(w->e.getKey().equals(w.repairJob))&&cycle-e.getValue().observedCycle>30);
        return written;
    }
    /** Exact current native work item; no client supplies its block, position or price. */
    record SponsorTarget(RepairJob job,CityLifeState.Property property,InfrastructurePlan.Facility facility,
                         Business company,int headCursor,int cursor,BlockPos position,BlockState original) {}
    static SponsorTarget sponsorTarget(ServerLevel level,CityLifeState state,RepairJob job,long cycle) {
        if(state.reconstructionCommit||job==null||job.writing||job.work!=RepairWork.RESTORE_BLOCK||state.repairs.get(job.id)!=job||job.complete()||cycle<=job.observedCycle)return null;
        if(CityOriginalRepair.managed(job))return null;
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
        var previous=restore(repair);
        boolean inspectDoor=facility.municipalStructuralRepairPilot()&&previous!=null&&level.hasChunkAt(pos)
                &&MunicipalRepairUnit.doorNeedsInspection(level,facility,pos,previous);
        if(!facility.footprint().contains(point.x(),point.z())||point.y()<facility.minimumY()||
                point.y()>facility.maximumY()||!level.getWorldBorder().isWithinBounds(pos)||!level.hasChunkAt(pos)||
                !level.getBlockState(pos).isAir()&&!inspectDoor||level.getBlockEntity(pos)!=null)return null;
        if(com.huntersandgates.city.infrastructure.MunicipalOreYard.cell(facility,pos)!=null)return null;
        if(previous==null||previous.isAir()||previous.hasBlockEntity()&&!MunicipalWorkshopAssets.machine(facility,pos,previous)||!previous.getFluidState().isEmpty())return null;
        String workshop=CityLifeService.nearest(state,property.country,property.city,java.util.Set.of("WORKSHOP"),"");
        var company=MunicipalRepairSupply.required(facility,pos)?CityRepairCrew.provider(level,state,job,property):state.business(workshop);
        if(company==null||company.cash>=CityLifeState.MAX_MONEY||state.externalInflow>=CityLifeState.MAX_MONEY)return null;
        if(MunicipalRepairSupply.required(facility,pos)&&MunicipalRepairSupply.prepare(level,state,facility,pos,previous)==null)return null;
        if(facility.municipalStructuralRepairPilot()||MunicipalRepairSupply.waterReservoir(facility,pos)||MunicipalWorkshopAssets.cell(facility,pos)){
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
                boolean unitBacked=target.facility().municipalStructuralRepairPilot()
                        ||MunicipalRepairSupply.waterReservoir(target.facility(),target.position())||MunicipalWorkshopAssets.cell(target.facility(),target.position());
                var unit=input!=null&&unitBacked
                        ?MunicipalRepairUnit.resolve(target.facility(),target.position(),input.required().replacement()):null;
                boolean completed=unitBacked?MunicipalRepairSupply.consumeForWrite(level,input,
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

    /** Bounded read-only local terminal details. The locker is a real
     * native barrel, not a button that conjures a supply or reserves labor. */
    public static List<String> supplyStatus(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility facility){
        if(!facility.municipalMaterialRepairPilot()&&!facility.municipalWaterSupplier()&&!facility.municipalWorkshopAssetRepair())return List.of();
        var property=state.property(facility.id());
        if(property==null||!property.owner.equals(Owner.publicOwner(property.country))||property.renter!=null||property.locked)return List.of();
        var rows=new ArrayList<String>();
        if(MunicipalStorageRecovery.missing(level,state,facility)){
            var locker=MunicipalRepairSupply.locker(facility);
            rows.add("Stock barrel destroyed. A recorded loss can use a real public reserve barrel or one crafted from finite municipal stock at an intact original retail bench. Alternatively crouch-place one plain barrel with empty offhand at "+locker.getX()+", "+locker.getY()+", "+locker.getZ()+". Lost contents are never restored.");
        }
        for(var job:state.repairs.values()){
            if(!job.facility.equals(facility.id()))continue;
            if(job.complete()){
                if(job.bucketReturn)rows.add(MunicipalBucketReturn.status(level,state,job));
                else if(job.repairCargo!=null){rows.add(CityRepairProcurement.status(job));rows.add("Repair complete; unused cargo retained for return.");}
                if(rows.size()>=8)break;
                continue;
            }
            if(MunicipalStorageRecovery.claim(job)&&facility.municipalWorkshopAssetRepair()){
                rows.add(MunicipalStorageRecovery.cargo(job)?"One real public reserve barrel is in original engineer custody; awaiting physical installation or return."
                        :MunicipalStorageRecovery.ironCargo(job)?"One real public iron ingot is in the original engineer's custody; awaiting timber tool supply or physical return."
                        :MunicipalStorageRecovery.seedCargo(job)?"One real public oak sapling is in the original engineer's custody; awaiting timber plot supply or physical return."
                        :"Waiting for real public reserve stock, finite native crafting, finite local iron or seed supplies, actual timber growth and an eligible engineer; no stock is generated.");
                if(rows.size()>=8)break;continue;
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
            if(facility.municipalStructuralRepairPilot()||MunicipalRepairSupply.waterReservoir(facility,pos)||MunicipalWorkshopAssets.cell(facility,pos)){
                var required=original==null?null:MunicipalRepairSupply.requiredItem(facility,pos,original);
                String reason=MunicipalRepairUnit.blocked(level,facility,required==null?null:MunicipalRepairUnit.resolve(facility,pos,required.replacement()));
                if(reason!=null)rows.add("Repair held: "+reason);
            }
            if(MunicipalRepairProduction.workshopHardwareAvailable(level,state,job,facility))
                rows.add(job.repairWorker==null?"Replacement hardware recipe ready; waiting for an eligible local engineer."
                        :"Replacement hardware recipe ready; assigned engineer must attend the original workshop work point (stock locker for a missing bench).");
            else {
                var upstream=MunicipalRepairProduction.workshopRawStatus(level,state,job,facility);
                rows.add(upstream!=null?upstream:facility.municipalProcurementPilot()?CityRepairProcurement.status(level,state,job):
                        job.repairWorker==null?"Waiting for an eligible local engineer.":"Engineer assigned; actual worksite attendance required.");
            }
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
