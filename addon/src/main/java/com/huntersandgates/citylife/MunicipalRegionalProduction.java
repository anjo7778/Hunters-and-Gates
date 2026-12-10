package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.tournament.TournamentService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Item;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.society.SocietyServices;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Demand-driven regional native crafting. Existing public employees
 * must attend the original locker or separately versioned native station.
 * No new worker, stock generator, wage or persistent production owner. */
public final class MunicipalRegionalProduction {
    private MunicipalRegionalProduction(){}

    private static List<Item> demands(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        if(state==null||state.reconstructionCommit||!level.getServer().isSameThread()
                ||level!=level.getServer().overworld()||!MunicipalPowerService.bound(state,plan))return List.of();
        // Regional donors retain their saved original primary workshop;
        // additional local cohorts do not acquire another city's reserves.
        var source=plan.repairSupplier().orElse(null);
        if(source==null||!source.municipalWorkshopAssetRepair()||state.publicBalance(source.countryId())<=100
                ||state.parcels.values().stream().anyMatch(p->p.destination.equals(source.id())&&p.status!=ParcelStatus.CLAIMED
                    &&(p.municipalDonation()||p.municipalPublicSupply())))return List.of();
        var demanded=new java.util.LinkedHashSet<Item>();
        int inspected=0;
        for(var job:state.repairs.values()){
            if(++inspected>256)break;
            var type=MunicipalRepairProduction.workshopHardwareRequired(level,state,job,source);
            if((type==Items.CRAFTING_TABLE||type==Items.FURNACE||type==Items.LECTERN)
                    &&!MunicipalRepairProduction.workshopHardwareAvailable(level,state,job,source)
                    &&MunicipalSupplyIntake.donationPlan(level,state,source.id(),new ItemStack(type))!=null)demanded.add(type);
        }
        return List.copyOf(demanded);
    }

    static RepairJob currentDemand(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Item product){
        if(!demands(level,state,plan).contains(product))return null;
        var source=plan.repairSupplier().orElseThrow();
        int inspected=0;
        for(var job:state.repairs.values()){
            if(++inspected>256)break;
            if(MunicipalRepairProduction.workshopHardwareRequired(level,state,job,source)==product
                    &&!MunicipalRepairProduction.workshopHardwareAvailable(level,state,job,source))return job;
        }
        return null;
    }

    /** v7 may hand-craft a table at its locker, but only v8 or later owns a
     * commissioned and surviving original 3x3 workbench. */
    static BlockPos workpoint(ServerLevel level,InfrastructurePlan.Facility f,Item type){
        if(type==Items.CRAFTING_TABLE)return MunicipalRepairSupply.locker(f);
        if(!f.regionalManufacturing()||type!=Items.FURNACE&&type!=Items.LECTERN)return null;
        var pos=MunicipalStorageRecovery.reserveBench(f);
        if(!level.hasChunkAt(pos)||level.isOutsideBuildHeight(pos)||!level.getWorldBorder().isWithinBounds(pos)
                ||TrainingService.blocksAt(level,pos)||TournamentService.protectedBlock(level,pos)
                ||level.getBlockEntity(pos)!=null)return null;
        var expected=ModernFacilityTemplates.block(f,pos.getX(),pos.getY(),pos.getZ());
        return expected!=null&&expected.is(Blocks.CRAFTING_TABLE)&&level.getBlockState(pos).equals(expected)?pos:null;
    }

    /** A shipment needs actual source leather and an immediately feasible
     * downstream recipient path. This is stricter than voluntary staged
     * intake: a public freight charge cannot be justified by simulated
     * missing leather, wood or cane without real current downstream work. */
    static int leatherFreightNeed(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before){
        if(!f.regionalManufacturing()||workpoint(level,f,Items.LECTERN)==null
                ||MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.LECTERN,before)!=null)return 0;
        int needed=MunicipalRepairProduction.regionalBookContributionNeed(level,before,Items.LEATHER);
        if(needed<1||needed>3)return 0;
        var projected=new ArrayList<>(before);
        if(!MunicipalRawSupply.insert(projected,new ItemStack(Items.LEATHER,needed)))return 0;
        return lecternPath(level,f,projected)?needed:0;
    }
    /** Real finished stock or actual downstream work precedes a paid raw
     * shipment, including an already viable native smelting plan. */
    static boolean lecternPath(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> stock){
        if(MunicipalRawSupply.count(stock,Items.LECTERN)>0)return true;
        if(!f.regionalManufacturing()||workpoint(level,f,Items.LECTERN)==null)return false;
        return MunicipalRepairProduction.regionalHardwareFirstBatch(level,Items.LECTERN,stock)!=null
                ||MunicipalTimberSupply.regionalTaskWithStock(level,f,stock,Items.LECTERN)!=null
                ||MunicipalRegionalCaneSupply.plan(level,f,stock)!=null
                ||MunicipalRegionalIronSupply.plan(level,f,stock,Items.LECTERN)!=null
                ||MunicipalRegionalStoneSupply.oreTask(level,f,stock,Items.LECTERN)!=null;
    }

    /** Only the minimum final missing input for a complete bounded native path. */
    private static int contributionLimit(Item type,Item input){
        if(input==Items.RAW_IRON)return 3;
        if(input==Items.COAL)return 1;
        if(type==Items.CRAFTING_TABLE)return input==Items.OAK_LOG?1:input==Items.OAK_PLANKS?4:0;
        if(type==Items.FURNACE)return input==Items.COBBLESTONE?8:input==Items.IRON_INGOT?3:
                input==Items.STICK||input==Items.OAK_PLANKS?2:input==Items.OAK_LOG?1:0;
        if(type==Items.LECTERN)return input==Items.OAK_LOG?3:input==Items.OAK_PLANKS?9:
                input==Items.OAK_SLAB?4:input==Items.BOOK||input==Items.LEATHER?3:
                input==Items.PAPER||input==Items.SUGAR_CANE?9:input==Items.BOOKSHELF?1:0;
        return 0;
    }
    static InfrastructurePlan.Facility donor(ServerLevel level,CityLifeState state,InfrastructurePlan plan,Civilian person){
        if(person==null||state.civilian(person.id)!=person||person.job!=Job.CLERK||person.health<16||person.recoveryUntil>=0
                ||person.routine!=Routine.WORKING||person.trip!=null||!person.destination.isEmpty()
                ||!state.hasFundedWork(person.id,CityLifeService.cycle(level.getServer()))
                ||!person.location.equals(person.workplace)||!CityRepairCrew.incidentFree(state,person)
                ||CityDevelopment.assigned(state,person)||CityRepairProcurement.carriedJob(state,person)!=null
                ||CityMedicalResponse.reserved(level.getServer(),state,person))return null;
        if(state.housingReservations().stream().anyMatch(h->h.purchased&&!h.occupied&&h.members.contains(person.id)))return null;
        var f=plan.facility(person.workplace).orElse(null);
        var company=state.business(person.workplace);
        return f!=null&&f.regionalRecoveryDonor()&&plan.municipalFreightOrigin(f)
                &&company!=null&&company.job==Job.CLERK&&company.employees.contains(person.id)?f:null;
    }
    /** Voluntary contribution only: exact final missing quantity on a
     * detached native recipe proof, or the bounded book-ingredient stage
     * of one current lectern. No payment or speculative production. */
    public static Outcome contribute(ServerPlayer player,String facility){
        var level=player.serverLevel();var state=CityLifeService.state(level.getServer());
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var required=demands(level,state,plan);
        if(required.isEmpty()||!player.isAlive()||player.isRemoved()||player.isCreative()
                ||player.isSpectator()||!player.isShiftKeyDown()||TrainingService.active(player))
            return CityLifeService.fail("No eligible current regional replacement hardware demand.");
        var f=plan.facility(facility).orElse(null);
        if(f==null||!f.regionalRecoveryDonor()||!plan.municipalFreightOrigin(f))
            return CityLifeService.fail("Use an enrolled regional government reserve.");
        var pos=MunicipalRepairSupply.locker(f);
        if(player.distanceToSqr(Vec3.atCenterOf(pos))>8*8||!CityLifeService.mayUse(player,pos,false))
            return CityLifeService.fail("Attend the original public reserve locker.");
        var barrel=MunicipalStorageRecovery.donorStock(level,state,f);
        if(barrel==null)return CityLifeService.fail("The original public stock is unavailable.");
        var held=player.getMainHandItem();
        if(held.isEmpty()||!MunicipalRepairSupply.matches(held,held.getItem())
                ||held.getCount()>held.getMaxStackSize())return CityLifeService.fail("Hold an ordinary supported recipe input.");
        var before=MunicipalRawSupply.snapshot(barrel);
        for(var type:required){
            if(workpoint(level,f,type)==null||MunicipalRawSupply.count(before,type)>0
                    ||MunicipalRepairProduction.regionalHardwareFirstBatch(level,type,before)!=null)continue;
            int bookNeed=type==Items.LECTERN?MunicipalRepairProduction.regionalBookContributionNeed(level,before,held.getItem()):0;
            for(int count=1;count<=Math.min(held.getCount(),contributionLimit(type,held.getItem()));count++){
                var prospective=new ArrayList<>(before);var offered=held.copyWithCount(count);
                if(!MunicipalRawSupply.insert(prospective,offered))continue;
                boolean finishes=MunicipalRepairProduction.regionalHardwareFirstBatch(level,type,prospective)!=null;
                if(!finishes&&type==Items.FURNACE&&held.getItem()!=Items.COBBLESTONE
                        &&MunicipalRegionalStoneSupply.task(level,f,before)==null
                        &&MunicipalRegionalStoneSupply.replacementBatch(level,f,before)==null)
                    finishes=MunicipalRegionalStoneSupply.replacementBatch(level,f,prospective)!=null;
                if(!finishes&&(held.getItem()==Items.RAW_IRON||held.getItem()==Items.COAL)
                        &&MunicipalRegionalIronSupply.plan(level,f,before,type)==null)
                    finishes=MunicipalRegionalIronSupply.plan(level,f,prospective,type)!=null;
                if(!finishes&&count!=bookNeed)continue;
                var receiving=MunicipalSupplyIntake.receivingSlot(barrel,before,offered);
                if(receiving==null)continue;
                int quantity=count;boolean accepted=false;state.reconstructionCommit=true;
                try{
                    try{barrel.setItem(receiving.slot(),receiving.expected().copy());}
                    finally{
                        if(ItemStack.matches(barrel.getItem(receiving.slot()),receiving.expected())){
                            held.shrink(quantity);accepted=true;
                            state.changed();SocietyServices.changed(level.getServer());
                        }
                    }
                }finally{state.reconstructionCommit=false;}
                return accepted?CityLifeService.ok("Contributed "+quantity+" actual material(s); local staff craft only after the complete native recipe is available.",facility)
                        :CityLifeService.fail("The native reserve did not accept the contribution.");
            }
        }
        return CityLifeService.fail("The offered material does not complete an eligible current recipe or its exact book-ingredient stage.");
    }
    /** The existing once-per-second freight pass tries at most one recipe
     * batch. Actual finished reserves are dispatched before this method. */
    static void advance(ServerLevel level,CityLifeState state){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var required=demands(level,state,plan);
        if(required.isEmpty()){
            advanceConstruction(level,state,plan);return;
        }
        for(var type:required)for(var f:plan.regionalRecoveryDonors()){
            var company=state.business(f.id());
            // Unstaffed/unpaid sources cannot consume the bounded natural
            // query cache ahead of a later actually qualified original worker.
            if(company==null||company.employees.stream().map(state::civilian).noneMatch(p->f.equals(donor(level,state,plan,p))))continue;
            var barrel=MunicipalStorageRecovery.donorStock(level,state,f);
            var point=workpoint(level,f,type);
            if(barrel==null||point==null)continue;
            var before=List.copyOf(MunicipalRawSupply.snapshot(barrel));
            var after=MunicipalRepairProduction.regionalHardwareFirstBatch(level,type,before);
            boolean pickaxeReplacement=false;
            var mining=after==null&&type==Items.FURNACE?MunicipalRegionalStoneSupply.task(level,f,before):null;
            if(after==null&&mining==null&&type==Items.FURNACE)
                after=MunicipalRegionalStoneSupply.replacementBatch(level,f,before);
            var timber=after==null&&mining==null?MunicipalTimberSupply.regionalTask(level,state,f,barrel,type):null;
            if(timber!=null&&timber.kind()==MunicipalTimberSupply.Kind.TOOL){
                after=MunicipalRegionalStoneSupply.timberReplacementBatch(level,f,before,type);
                if(after!=null){
                    timber=null;pickaxeReplacement=true;point=workpoint(level,f,Items.FURNACE);
                    if(point==null)continue;
                }
            }
            var iron=after==null&&mining==null&&timber==null?MunicipalRegionalIronSupply.plan(level,f,before,type):null;
            var ore=after==null&&mining==null&&timber==null&&iron==null
                    ?MunicipalRegionalStoneSupply.oreTask(level,f,before,type):null;
            var cane=after==null&&mining==null&&timber==null&&iron==null&&ore==null&&type==Items.LECTERN
                    ?MunicipalRegionalCaneSupply.plan(level,f,before):null;
            if(after==null&&mining==null&&timber==null&&ore==null&&cane==null&&(iron==null||!iron.actionable()))continue;
            var target=cane!=null?cane.position():ore!=null?ore:iron!=null?iron.position():timber!=null?timber.position():mining==null?point:mining;
            for(var id:company.employees){
                var person=state.civilian(id);
                if(!f.equals(donor(level,state,plan,person)))continue;
                var body=CityLifeService.transitBody(level,id);
                if(!(mining!=null||ore!=null?MunicipalRegionalStoneSupply.present(level,body,f,target):CityRepairCrew.present(level,body,f,target))
                        ||body.isOnFire()||body.isInWater())continue;
                if(MunicipalStorageRecovery.donorStock(level,state,f)!=barrel
                        ||!point.equals(workpoint(level,f,pickaxeReplacement?Items.FURNACE:type))
                        ||!MunicipalRawSupply.unchanged(barrel,before))continue;
                if(cane!=null){
                    MunicipalRegionalStoneSupply.stopped(level);MunicipalTimberSupply.stopRegional(level);
                    MunicipalRegionalCaneSupply.work(level,state,currentDemand(level,state,plan,type),f,person,body,barrel,cane);
                    return;
                }
                if(ore!=null){
                    MunicipalTimberSupply.stopRegional(level);
                    MunicipalRegionalStoneSupply.workOre(level,state,currentDemand(level,state,plan,type),f,person,body,barrel,before,ore,type);
                    return;
                }
                if(iron!=null){
                    MunicipalRegionalStoneSupply.stopped(level);MunicipalTimberSupply.stopRegional(level);
                    MunicipalRegionalIronSupply.work(level,state,currentDemand(level,state,plan,type),f,person,body,barrel,type,iron);
                    return;
                }
                if(timber!=null){
                    MunicipalRegionalStoneSupply.stopped(level);
                    MunicipalTimberSupply.regionalWork(level,state,currentDemand(level,state,plan,type),f,person,barrel,type);
                    return;
                }
                MunicipalTimberSupply.stopRegional(level);
                if(mining!=null){
                    MunicipalRegionalStoneSupply.work(level,state,currentDemand(level,state,plan,type),f,person,body,barrel,before,mining);
                    return;
                }
                MunicipalRegionalStoneSupply.stopped(level);
                state.reconstructionCommit=true;
                try{
                    MunicipalRawSupply.commit(barrel,before,after);
                    state.changed();SocietyServices.changed(level.getServer());
                }finally{state.reconstructionCommit=false;}
                return;
            }
        }
        MunicipalRegionalStoneSupply.stopped(level);
        MunicipalTimberSupply.stopRegional(level);
    }
    /** One ephemeral next action for the same original construction demand.
     * All projections stay detached; the native owners revalidate at commit. */
    private record ConstructionWork(BlockPos point,boolean excavation,boolean ore,List<ItemStack> after,
                                    MunicipalRegionalIronSupply.Plan iron,MunicipalTimberSupply.Task timber){}
    private static ConstructionWork constructionWork(ServerLevel level,InfrastructurePlan.Facility f,List<ItemStack> before,
                                                     MunicipalRegionalStoneSupply.ConstructionDemand demand){
        if(demand==null)return null;
        var point=MunicipalRegionalStoneSupply.constructionTask(level,f,before,demand);
        if(point!=null)return new ConstructionWork(point,true,false,null,null,null);
        var after=MunicipalRegionalStoneSupply.constructionReplacementBatch(level,f,before,demand);
        if(after!=null){
            point=workpoint(level,f,Items.FURNACE);
            return point==null?null:new ConstructionWork(point,false,false,after,null,null);
        }
        var timber=MunicipalTimberSupply.constructionTaskWithStock(level,f,before,demand);
        if(timber!=null)return new ConstructionWork(timber.position(),false,false,null,null,timber);
        var iron=MunicipalRegionalIronSupply.constructionPlan(level,f,before,demand);
        if(iron!=null)return iron.actionable()?new ConstructionWork(iron.position(),false,false,null,iron,null):null;
        point=MunicipalRegionalStoneSupply.constructionOreTask(level,f,before,demand);
        return point==null?null:new ConstructionWork(point,true,true,null,null,null);
    }
    private record ConstructionChoice(MunicipalRegionalStoneSupply.ConstructionDemand demand,ConstructionWork work,
                                      MunicipalTimberSupply.ConstructionOutputDemand output){}
    private static ConstructionChoice constructionChoice(ServerLevel level,CityLifeState state,InfrastructurePlan plan,
                                                         InfrastructurePlan.Facility f,List<ItemStack> before){
        var demand=MunicipalRegionalStoneSupply.constructionDemand(level,state,plan,f);
        var work=constructionWork(level,f,before,demand);
        if(work!=null)return new ConstructionChoice(demand,work,null);
        var output=MunicipalTimberSupply.constructionOutputDemand(level,state,plan,f);
        var timber=MunicipalTimberSupply.constructionOutputTaskWithStock(level,f,before,output);
        if(timber!=null){
            if(timber.kind()==MunicipalTimberSupply.Kind.TOOL){
                var after=MunicipalRegionalStoneSupply.constructionOutputReplacementBatch(level,f,before,output);
                if(after!=null){var point=workpoint(level,f,Items.FURNACE);
                    return point==null?null:new ConstructionChoice(null,new ConstructionWork(point,false,false,after,null,null),output);}
            }
            return new ConstructionChoice(null,new ConstructionWork(timber.position(),false,false,null,null,timber),output);
        }
        var iron=MunicipalRegionalIronSupply.constructionOutputPlan(level,f,before,output);
        if(iron!=null)return iron.actionable()?new ConstructionChoice(null,new ConstructionWork(iron.position(),false,false,null,iron,null),output):null;
        var ore=MunicipalRegionalStoneSupply.constructionOutputOreTask(level,f,before,output);
        return ore==null?null:new ConstructionChoice(null,new ConstructionWork(ore,true,true,null,null,null),output);
    }
    /** The existing local clerk and finite stone owner are reused only
     * after original hardware recovery yields. No new labor or stock owner. */
    private static void advanceConstruction(ServerLevel level,CityLifeState state,InfrastructurePlan plan){
        if(plan!=null)for(var f:plan.regionalRecoveryDonors()){
            var company=state.business(f.id());
            if(company==null||company.employees.stream().map(state::civilian).noneMatch(p->f.equals(donor(level,state,plan,p))))continue;
            var barrel=MunicipalStorageRecovery.donorStock(level,state,f);if(barrel==null)continue;
            var before=MunicipalRawSupply.snapshot(barrel);
            var choice=constructionChoice(level,state,plan,f,before);if(choice==null)continue;
            var demand=choice.demand();var work=choice.work();
            var point=work.point();
            for(var id:company.employees){
                var person=state.civilian(id);if(!f.equals(donor(level,state,plan,person)))continue;
                var body=CityLifeService.transitBody(level,id);
                if(!(work.excavation()?MunicipalRegionalStoneSupply.present(level,body,f,point)
                        :CityRepairCrew.present(level,body,f,point))||body.isOnFire()||body.isInWater())continue;
                boolean current=choice.output()==null?demand.equals(MunicipalRegionalStoneSupply.constructionDemand(level,state,plan,f))
                        :choice.output().equals(MunicipalTimberSupply.constructionOutputDemand(level,state,plan,f));
                if(!current||MunicipalStorageRecovery.donorStock(level,state,f)!=barrel
                        ||!MunicipalRawSupply.unchanged(barrel,before))continue;
                if(work.timber()!=null){
                    MunicipalRegionalStoneSupply.stopped(level);
                    if(choice.output()!=null)MunicipalTimberSupply.constructionOutputWork(level,state,choice.output(),f,person,barrel);
                    else MunicipalTimberSupply.constructionWork(level,state,demand,f,person,barrel);
                    return;
                }
                MunicipalTimberSupply.stopRegional(level);
                if(work.ore()){
                    if(choice.output()!=null)MunicipalRegionalStoneSupply.workConstructionOutputOre(level,state,choice.output(),f,person,body,barrel,before,point);
                    else MunicipalRegionalStoneSupply.workConstructionOre(level,state,demand,f,person,body,barrel,before,point);
                }
                else if(work.excavation())MunicipalRegionalStoneSupply.workConstruction(level,state,demand,f,person,body,barrel,before,point);
                else{
                    MunicipalRegionalStoneSupply.stopped(level);
                    if(work.iron()!=null){
                        if(choice.output()!=null)MunicipalRegionalIronSupply.workConstructionOutput(level,state,choice.output(),f,person,body,barrel,work.iron());
                        else MunicipalRegionalIronSupply.workConstruction(level,state,demand,f,person,body,barrel,work.iron());
                    }
                    else if(point.equals(workpoint(level,f,Items.FURNACE))){
                        // Same-thread original bench and unchanged reserve;
                        // only the first actual vanilla recipe batch commits.
                        state.reconstructionCommit=true;
                        try{
                            MunicipalRawSupply.commit(barrel,before,work.after());
                            state.changed();SocietyServices.changed(level.getServer());
                        }finally{state.reconstructionCommit=false;}
                    }
                }
                return;
            }
        }
        MunicipalRegionalStoneSupply.stopped(level);MunicipalTimberSupply.stopRegional(level);
    }
    /** Existing native worksite navigation, no teleport or forced loading. */
    static boolean physicalResponse(ServerLevel level,CityLifeState state,Civilian person,Villager body){
        if(state==null||body==null||!body.isAlive()||body.isRemoved()||body.isPassenger()
                ||level.getEntity(person.id)!=body)return false;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||plan.regionalRecoveryDonors().isEmpty())return false;
        var f=donor(level,state,plan,person);
        if(f==null)return false;
        var required=demands(level,state,plan);
        var barrel=MunicipalStorageRecovery.donorStock(level,state,f);
        if(barrel==null)return false;
        var before=MunicipalRawSupply.snapshot(barrel);
        if(required.isEmpty()){
            var choice=constructionChoice(level,state,plan,f,before);
            var work=choice==null?null:choice.work();
            return work!=null&&(work.excavation()?MunicipalRegionalStoneSupply.navigate(level,person,body,f,work.point())
                    :CityRepairCrew.navigate(level,person,body,f,work.point()));
        }
        for(var type:required){
            var point=workpoint(level,f,type);
            if(point==null)continue;
            if(MunicipalRepairProduction.regionalHardwareFirstBatch(level,type,before)!=null)
                return CityRepairCrew.navigate(level,person,body,f,point);
            var mining=type==Items.FURNACE?MunicipalRegionalStoneSupply.task(level,f,before):null;
            if(mining!=null)return MunicipalRegionalStoneSupply.navigate(level,person,body,f,mining);
            if(type==Items.FURNACE&&MunicipalRegionalStoneSupply.replacementBatch(level,f,before)!=null)
                return CityRepairCrew.navigate(level,person,body,f,point);
            var timber=MunicipalTimberSupply.regionalTask(level,state,f,barrel,type);
            if(timber!=null){
                if(timber.kind()==MunicipalTimberSupply.Kind.TOOL
                        &&MunicipalRegionalStoneSupply.timberReplacementBatch(level,f,before,type)!=null)
                    return CityRepairCrew.navigate(level,person,body,f,workpoint(level,f,Items.FURNACE));
                return CityRepairCrew.navigate(level,person,body,f,timber.position());
            }
            var iron=MunicipalRegionalIronSupply.plan(level,f,before,type);
            if(iron!=null&&iron.actionable())return CityRepairCrew.navigate(level,person,body,f,iron.position());
            if(iron==null){
                var ore=MunicipalRegionalStoneSupply.oreTask(level,f,before,type);
                if(ore!=null)return MunicipalRegionalStoneSupply.navigate(level,person,body,f,ore);
                var cane=type==Items.LECTERN?MunicipalRegionalCaneSupply.plan(level,f,before):null;
                if(cane!=null)return CityRepairCrew.navigate(level,person,body,f,cane.position());
            }
        }
        return false;
    }
}
