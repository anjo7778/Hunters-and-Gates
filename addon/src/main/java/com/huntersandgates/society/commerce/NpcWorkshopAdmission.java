package com.huntersandgates.society.commerce;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.equipment.NativeAnvilWorksite;
import com.huntersandgates.equipment.NativeWorkshopIsolation;
import com.huntersandgates.equipment.NativeStationWorkPlan;
import com.huntersandgates.equipment.EquipmentMarketValue;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import com.huntersandgates.tournament.TournamentSuppression;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/**
 * Read-only admission to a real assigned public workshop. Existing city deed,
 * native staff identity, commerce originals, and Forgeworks retain authority.
 * An admission is not a persistent lease and authorizes no physical transfer.
 */
public final class NpcWorkshopAdmission {
    public record Workplace(String facility,String infrastructure,UUID deedOwner,long version,int country){}
    public record Material(UUID lot,int count,ItemStack original){
        public Material{Objects.requireNonNull(lot);original=original.copy();}
        @Override public ItemStack original(){return original.copy();}
    }
    public record Prepared(UUID hunter,UUID presence,Workplace workplace,NativeAnvilWorksite.Observation site,
                           NativeStationWorkPlan.Plan plan,List<Material> materials,Material pattern,
                           IndustrialKnowledge.Key production,long observedAt){
        public Prepared{materials=List.copyOf(materials);}
    }
    static boolean available(Lot lot,Owner owner,int country){
        return lot.owner.equals(owner)&&lot.status==LotStatus.STORED&&lot.stockCountry==country
            &&!lot.uniqueAegis&&!lot.equipped&&lot.armorSlot.isEmpty()&&lot.armorViewEntity==null
            &&lot.accessorySlot.isEmpty()&&lot.bidder==null&&!lot.regionalBid&&lot.freight==null
            &&lot.workshopFor==null&&lot.refining==null&&lot.refiningFor==null
            &&!lot.dutyArmament&&lot.dungeonMaterialSource==null&&lot.pressShop.isEmpty();
    }
    private static ItemStack decode(MinecraftServer server,Lot lot){return ItemStack.parseOptional(server.registryAccess(),lot.stack);}
    private static boolean nearby(HunterEntity actor,BlockPos position){
        return actor.distanceToSqr(position.getX()+.5,position.getY()+.5,position.getZ()+.5)<=36D;
    }
    private static boolean eligible(HunterEntity actor,SocietyHunterProfile profile,MinecraftServer server){
        return profile!=null&&CommerceService.canWork(server,profile)&&CommerceService.canRepair(server,profile)
            &&actor.isAlive()&&!actor.isRemoved()&&!actor.isNoAi()&&actor.getTarget()==null&&!actor.isPassenger()
            &&actor.getUUID().equals(profile.presenceEntityId)&&!TournamentService.protectedEntity(actor)
            &&!TournamentSuppression.limited(actor)&&!PowerOperations.suppressed(actor)&&!PowerOperations.phasing(actor);
    }
    /** A single designated ground-floor machinery bay in the existing city plan. */
    record Bay(Workplace workplace,BlockPos station,BlockPos pylon,BlockPos approach){}
    static Optional<Bay> assignedBay(HunterEntity actor){
        if(actor==null||!(actor.level() instanceof ServerLevel level)||level!=level.getServer().overworld()
                ||!level.getServer().isSameThread())return Optional.empty();
        var server=level.getServer();var services=SocietyServices.state(server);
        if(services==null)return Optional.empty();
        var data=SocietyServices.nativeData(server);var profile=HunterPresenceManager.profileFor(data,actor);
        if(!eligible(actor,profile,server)||data.getHunterProfile(profile.hunterId)!=profile)return Optional.empty();
        var countries=CountryServer.data(server);
        if(!countries.healthy())return Optional.empty();
        var citizen=countries.state().citizen(profile.hunterId);
        var person=services.life().person(profile.hunterId);
        if(citizen==null||person==null||!Set.of("BLACKSMITH","ENGINEER").contains(person.career().name()))return Optional.empty();
        int country=citizen.residence();
        if(country<0||country>=countries.state().config().countryCount())return Optional.empty();
        return CityAccess.bay(level,profile.hunterId,country,person.career().name(),actor.blockPosition());
    }
    static Optional<UUID> eligibleWorker(HunterEntity actor){
        if(actor==null||!(actor.level() instanceof ServerLevel level)||level!=level.getServer().overworld()
                ||!level.getServer().isSameThread())return Optional.empty();
        var data=SocietyServices.nativeData(level.getServer());
        var profile=HunterPresenceManager.profileFor(data,actor);
        return eligible(actor,profile,level.getServer())&&data.getHunterProfile(profile.hunterId)==profile
            ?Optional.of(profile.hunterId):Optional.empty();
    }
    /**
     * The caller chooses a reviewed stage and a nearby actual controller. No
     * scan of the world, forced chunk load, gold or stock mutation, synthetic
     * city deed, fake player, or fallback manufacturing is performed.
     */
    public static Optional<Prepared> prepare(HunterEntity actor,BlockPos station,ResourceLocation recipe){
        if(actor==null||station==null||recipe==null||!(actor.level() instanceof ServerLevel level)
                ||!level.dimension().equals(Level.OVERWORLD)||!level.getServer().isSameThread()||!nearby(actor,station))
            return Optional.empty();
        var server=level.getServer();
        var services=SocietyServices.state(server);if(services==null)return Optional.empty();
        var data=HunterSocietySavedData.get(server.overworld());
        var profile=HunterPresenceManager.profileFor(data,actor);
        if(!eligible(actor,profile,server)||data.getHunterProfile(profile.hunterId)!=profile)return Optional.empty();
        var state=services.commerce();
        if(CommerceService.activeOrders(state,profile.hunterId)>0||NpcRefining.working(state,profile.hunterId)
                ||WorkshopReservations.working(state,profile.hunterId))return Optional.empty();
        var countries=CountryServer.data(server);
        if(!countries.healthy())return Optional.empty();
        var citizen=countries.state().citizen(profile.hunterId);
        var person=services.life().person(profile.hunterId);
        if(citizen==null||person==null)return Optional.empty();
        int country=citizen.residence();
        if(country<0||country>=countries.state().config().countryCount())return Optional.empty();
        String profession=person.career().name();
        if(!Set.of("BLACKSMITH","ENGINEER").contains(profession))return Optional.empty();
        // This is a new reservation only. Revalidation and settlement of an
        // already admitted original job retain their existing custody rules.
        if(!com.huntersandgates.evolution.time.CalendarPreferencesServer.opening(server,country,
                com.huntersandgates.evolution.time.CalendarPreferences.Service.WORKSHOPS).open())return Optional.empty();
        var workplace=CityAccess.resolve(level,profile.hunterId,country,profession,actor.blockPosition(),station,station).orElse(null);
        if(workplace==null)return Optional.empty();
        var stage=NativeStationWorkPlan.requirements(recipe).orElse(null);if(stage==null)return Optional.empty();
        var result=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(stage.output())));
        var reviewed=EquipmentMarketValue.profile(result).orElse(null);
        if(reviewed==null||reviewed.unique()||reviewed.grade().discoveryOnly()
                ||profile.professionalReputation<result.getRarity().ordinal()*15)return Optional.empty();
        var owner=Owner.hunter(profile.hunterId);
        var stock=new ArrayList<Lot>();var items=new ArrayList<ItemStack>();
        Lot patternLot=null;ItemStack pattern=ItemStack.EMPTY;
        for(var lot:state.lots.values()){
            if(!available(lot,owner,country))continue;
            var item=decode(server,lot);if(item.isEmpty())continue;
            var id=BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
            if(patternLot==null&&stage.pattern()!=null&&stage.pattern().equals(id)&&item.getCount()==1
                    &&ItemStack.matches(item,new ItemStack(item.getItem()))){patternLot=lot;pattern=item;continue;}
            if(!stage.inputs().contains(id))continue;
            if(stock.size()>=NativeStationWorkPlan.MAX_STOCK_LOTS)return Optional.empty();
            stock.add(lot);items.add(item);
        }
        var plan=NativeStationWorkPlan.plan(level,recipe,items,pattern).orElse(null);
        if(plan==null)return Optional.empty();
        var site=NativeAnvilWorksite.inspect(level,station,plan).orElse(null);
        if(site==null||!nearby(actor,site.pylon()))return Optional.empty();
        // Recheck both physical locations against the same existing property.
        if(!CityAccess.resolve(level,profile.hunterId,country,profession,actor.blockPosition(),station,site.pylon())
                .filter(workplace::equals).isPresent())return Optional.empty();
        var industry=NativeIndustrialContext.quote(server,data,state,profile,recipe,result);
        if(industry.key()==null||!state.canReserveProduction(industry.key()))return Optional.empty();
        var debits=new ArrayList<Material>();
        for(var debit:plan.debits())debits.add(new Material(stock.get(debit.stockIndex()).id,debit.count(),items.get(debit.stockIndex())));
        var reusable=patternLot==null?null:new Material(patternLot.id,1,pattern);
        return Optional.of(new Prepared(profile.hunterId,actor.getUUID(),workplace,site,plan,debits,reusable,
            industry.key(),level.getGameTime()));
    }

    /**
     * Convert a freshly authenticated plan to a pre-transfer reservation using
     * the current original serialized lots, never the copied plan as ownership.
     * This is not a scheduler or permission to operate a physical station.
     */
    static Optional<WorkshopReservations.Job> candidate(HunterEntity actor,BlockPos station,ResourceLocation recipe){
        var prepared=prepare(actor,station,recipe).orElse(null);
        if(prepared==null)return Optional.empty();
        var server=actor.level().getServer();
        var services=SocietyServices.state(server);if(services==null)return Optional.empty();
        var state=services.commerce();var owner=Owner.hunter(prepared.hunter());
        var debits=new ArrayList<WorkshopReservations.Debit>();
        var materials=new ArrayList<Material>(prepared.materials());
        if(prepared.pattern()!=null)materials.add(prepared.pattern());
        for(var material:materials){
            var lot=state.lots.get(material.lot());
            if(lot==null||!available(lot,owner,prepared.workplace().country())
                    ||!ItemStack.matches(decode(server,lot),material.original()))return Optional.empty();
            boolean pattern=prepared.pattern()!=null&&material.lot().equals(prepared.pattern().lot());
            debits.add(new WorkshopReservations.Debit(lot.id,material.count(),pattern,lot.stack));
        }
        var site=prepared.site();var place=prepared.workplace();
        return Optional.of(new WorkshopReservations.Job(UUID.randomUUID(),prepared.hunter(),prepared.presence(),
            place.facility(),place.infrastructure(),place.deedOwner(),place.version(),place.country(),site.station(),site.pylon(),
            prepared.production(),prepared.observedAt(),debits));
    }

    /**
     * Future scheduler entry point for a pre-transfer-only reservation.
     * No live callers until the physical workshop is protected against
     * existing menus, capability handlers and external network consumers.
     */
    static Optional<WorkshopReservations.Job> reserveBeforeTransfer(HunterEntity actor,BlockPos station,ResourceLocation recipe){
        var job=candidate(actor,station,recipe).orElse(null);
        if(job==null||!(actor.level() instanceof ServerLevel level))return Optional.empty();
        var server=level.getServer();var services=SocietyServices.state(server);
        if(services==null)return Optional.empty();
        var state=services.commerce();
        if(!WorkshopReservations.reserve(state,job))return Optional.empty();
        SocietyServices.changed(server);
        if(revalidate(actor,job).isPresent())return Optional.of(job);
        // No material has moved. Failure leaves the exact originals locked
        // if their custody is inconsistent, rather than creating a refund.
        cancelBeforeTransfer(server,job.id());
        return Optional.empty();
    }

    /** Never call after the first physical insertion; reserved lots still own
     * their complete original contents in this checkpoint. */
    static boolean cancelBeforeTransfer(MinecraftServer server,UUID id){
        if(server==null||id==null||!server.isSameThread())return false;
        var services=SocietyServices.state(server);
        if(services==null)return false;
        var job=services.commerce().workshopJobs.get(id);
        if(job==null||!WorkshopMachineCustody.unmarkedLoaded(server.overworld(),job)
                ||!WorkshopReservations.release(services.commerce(),id))return false;
        SocietyServices.changed(server);return true;
    }

    /**
     * Revalidate an already locked, pre-transfer job against the actual
     * current world. Reconstruct the native plan from the exact reserved
     * units, never from newly discovered stock. No block or item writes.
     */
    static Optional<NativeStationWorkPlan.Plan> revalidate(HunterEntity actor,WorkshopReservations.Job job){
        if(actor==null||job==null||!(actor.level() instanceof ServerLevel level)
                ||!level.dimension().equals(Level.OVERWORLD)||!level.getServer().isSameThread()
                ||!actor.getUUID().equals(job.presence())||!nearby(actor,job.station())||!nearby(actor,job.pylon())
                ||level.getGameTime()<job.observedAt())return Optional.empty();
        var server=level.getServer();var services=SocietyServices.state(server);
        if(services==null||services.commerce().workshopTransfers.containsKey(job.id())
                ||!WorkshopMachineCustody.unmarkedLoaded(level,job)
                ||!WorkshopReservations.currentOriginals(services.commerce(),job))return Optional.empty();
        var data=HunterSocietySavedData.get(server.overworld());
        var profile=HunterPresenceManager.profileFor(data,actor);
        if(!eligible(actor,profile,server)||!job.hunter().equals(profile.hunterId)
                ||data.getHunterProfile(job.hunter())!=profile)return Optional.empty();
        var countries=CountryServer.data(server);
        if(!countries.healthy())return Optional.empty();
        var citizen=countries.state().citizen(job.hunter());
        var person=services.life().person(job.hunter());
        if(citizen==null||citizen.residence()!=job.country()||person==null
                ||!Set.of("BLACKSMITH","ENGINEER").contains(person.career().name()))return Optional.empty();
        var expected=new Workplace(job.facility(),job.infrastructure(),job.deedOwner(),job.version(),job.country());
        if(CityAccess.resolve(level,job.hunter(),job.country(),person.career().name(),actor.blockPosition(),
                job.station(),job.pylon()).filter(expected::equals).isEmpty())return Optional.empty();
        var recipe=ResourceLocation.parse(job.production().recipe());
        var stage=NativeStationWorkPlan.requirements(recipe).orElse(null);
        if(stage==null||!stage.output().equals(job.production().item()))return Optional.empty();
        var outputId=ResourceLocation.parse(stage.output());
        if(!BuiltInRegistries.ITEM.containsKey(outputId))return Optional.empty();
        var output=new ItemStack(BuiltInRegistries.ITEM.get(outputId));
        var reviewed=EquipmentMarketValue.profile(output).orElse(null);
        if(reviewed==null||reviewed.unique()||reviewed.grade().discoveryOnly()
                ||profile.professionalReputation<output.getRarity().ordinal()*15)return Optional.empty();
        var quote=NativeIndustrialContext.quote(server,data,services.commerce(),profile,recipe,output);
        if(!job.production().equals(quote.key()))return Optional.empty();
        var exact=new ArrayList<ItemStack>();ItemStack pattern=ItemStack.EMPTY;
        for(var debit:job.debits()){
            var lot=services.commerce().lots.get(debit.lot());
            var item=decode(server,lot);
            if(item.isEmpty()||item.getCount()<debit.count()||item.getCount()>item.getMaxStackSize())
                return Optional.empty();
            if(debit.pattern())pattern=item.copy();else exact.add(item.copyWithCount(debit.count()));
        }
        var plan=NativeStationWorkPlan.plan(level,recipe,exact,pattern).orElse(null);
        if(plan==null||plan.debits().size()!=exact.size())return Optional.empty();
        var used=new HashSet<Integer>();
        for(var debit:plan.debits())
            if(!used.add(debit.stockIndex())||debit.count()!=exact.get(debit.stockIndex()).getCount())
                return Optional.empty();
        var site=NativeAnvilWorksite.inspect(level,job.station(),plan).orElse(null);
        if(site==null||!site.pylon().equals(job.pylon())
                ||!NativeWorkshopIsolation.isolated(level,job.station(),job.pylon(),stage.mana()))return Optional.empty();
        return Optional.of(plan);
    }

    /**
     * Exact optional city API from the Phase 4/7 integration. Missing or
     * incompatible city state fails closed; do not create a second deed owner.
     */
    static final class CityAccess{
        private record Api(Method plan,Method ready,Method assigned,Method at,Method fingerprint,
                           Method facilityId,Method kind,Method country,Method passage,
                           Method city,Method cityFingerprint,Method property,Method propertyKind,
                           Method propertyCountry,Method owner,Method ownerKind,Method ownerId,
                           Method locked,Method listed,Method renter,Method version,Method sharedWorkshop){}
        private static final Api API=load();
        private static Api load(){
            try{
                var infra=Class.forName("com.huntersandgates.city.infrastructure.InfrastructureServer");
                var plan=Class.forName("com.huntersandgates.city.infrastructure.InfrastructurePlan");
                var facility=Class.forName("com.huntersandgates.city.infrastructure.InfrastructurePlan$Facility");
                var institution=Class.forName("com.huntersandgates.city.ui.CityInstitutionService");
                var city=Class.forName("com.huntersandgates.citylife.CityLifeService");
                var state=Class.forName("com.huntersandgates.citylife.CityLifeState");
                var property=Class.forName("com.huntersandgates.citylife.CityLifeState$Property");
                var owner=Class.forName("com.huntersandgates.citylife.CityLifeState$Owner");
                return new Api(infra.getMethod("planFor",ServerLevel.class),infra.getMethod("isReady",ServerLevel.class,String.class),
                    institution.getMethod("workplace",plan,UUID.class,int.class,String.class),
                    plan.getMethod("at",int.class,int.class,int.class),plan.getMethod("fingerprint"),
                    facility.getMethod("id"),facility.getMethod("kind"),facility.getMethod("countryId"),facility.getMethod("publicPassage",BlockPos.class),
                    city.getMethod("state",MinecraftServer.class),state.getMethod("infrastructureFingerprint"),state.getMethod("property",String.class),
                    property.getMethod("kind"),property.getMethod("country"),property.getMethod("owner"),owner.getMethod("kind"),owner.getMethod("id"),
                    property.getMethod("locked"),property.getMethod("listed"),property.getMethod("renter"),property.getMethod("version"),
                    state.getMethod("sharedNativeWorkshop",String.class));
            }catch(ReflectiveOperationException|LinkageError|RuntimeException missing){return null;}
        }
        private static Object at(Object plan,BlockPos pos)throws ReflectiveOperationException{
            return ((Optional<?>)API.at.invoke(plan,pos.getX(),pos.getY(),pos.getZ())).orElse(null);
        }
        private static boolean sameFacility(Object plan,Object expected,BlockPos pos)throws ReflectiveOperationException{
            var found=at(plan,pos);
            return found!=null&&API.facilityId.invoke(expected).equals(API.facilityId.invoke(found));
        }
        static Optional<Bay> bay(ServerLevel level,UUID hunter,int country,String profession,BlockPos actor){
            if(API==null)return Optional.empty();
            try{
                var plan=((Optional<?>)API.plan.invoke(null,level)).orElse(null);
                if(plan==null)return Optional.empty();
                var facility=((Optional<?>)API.assigned.invoke(null,plan,hunter,country,profession)).orElse(null);
                if(facility==null||!sameFacility(plan,facility,actor))return Optional.empty();
                var type=facility.getClass();var box=type.getMethod("footprint").invoke(facility);
                int width=((Number)box.getClass().getMethod("width").invoke(box)).intValue();
                int depth=((Number)box.getClass().getMethod("depth").invoke(box)).intValue();
                if(width!=32||depth!=32)return Optional.empty();
                int x=((Number)box.getClass().getMethod("minX").invoke(box)).intValue();
                int z=((Number)box.getClass().getMethod("minZ").invoke(box)).intValue();
                int y=((Number)type.getMethod("groundY").invoke(facility)).intValue();
                // Original modern_furnished_v4 WORKSHOP: near the existing
                // rear workstation row, away from the central entry aisle.
                var station=new BlockPos(x+20,y+1,z+26);var pylon=station.east();
                var approach=station.north(2);
                var workplace=resolve(level,hunter,country,profession,actor,station,pylon).orElse(null);
                if(workplace==null||!sameFacility(plan,facility,pylon.above())||!sameFacility(plan,facility,approach))return Optional.empty();
                return Optional.of(new Bay(workplace,station,pylon,approach));
            }catch(ReflectiveOperationException|LinkageError|RuntimeException incompatible){return Optional.empty();}
        }
        /** The actual chunk's existing city generation proof, not just plan coordinates. */
        static boolean proof(ServerLevel level,Bay bay,BlockPos pos,boolean pristine){
            if(API==null||level.isOutsideBuildHeight(pos))return false;
            var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
            if(chunk==null)return false;
            try{
                var plan=((Optional<?>)API.plan.invoke(null,level)).orElse(null);
                if(plan==null||!bay.workplace().infrastructure().equals(API.fingerprint.invoke(plan)))return false;
                var facility=at(plan,pos);
                if(facility==null||!bay.workplace().facility().equals(API.facilityId.invoke(facility))
                        ||Boolean.TRUE.equals(API.passage.invoke(facility,pos)))return false;
                var infra=Class.forName("com.huntersandgates.city.infrastructure.InfrastructureServer");
                var raw=infra.getField("CHUNK_PROOF").get(null);
                if(!(raw instanceof java.util.function.Supplier<?> supplier))return false;
                var attachment=supplier.get();
                if(!(attachment instanceof net.neoforged.neoforge.attachment.AttachmentType<?> proof))return false;
                if(!chunk.hasData(proof)||!bay.workplace().infrastructure().equals(chunk.getData(proof)))return false;
                if(!pristine)return true;
                var template=Class.forName("com.huntersandgates.city.infrastructure.ModernFacilityTemplates");
                var expected=template.getMethod("block",facility.getClass(),int.class,int.class,int.class)
                    .invoke(null,facility,pos.getX(),pos.getY(),pos.getZ());
                return expected!=null&&expected.equals(level.getBlockState(pos))&&level.getBlockEntity(pos)==null;
            }catch(ReflectiveOperationException|LinkageError|RuntimeException incompatible){return false;}
        }
        /** Fresh authorization for an original civic installation only. */
        static boolean publicDeed(ServerLevel level,Bay bay){
            if(API==null)return false;
            try{
                var place=bay.workplace();
                var state=API.city.invoke(null,level.getServer());
                if(state==null||!place.infrastructure().equals(API.cityFingerprint.invoke(state))
                        ||!Boolean.TRUE.equals(API.sharedWorkshop.invoke(state,place.facility())))return false;
                var property=API.property.invoke(state,place.facility());
                if(property==null||((Number)API.propertyCountry.invoke(property)).intValue()!=place.country())return false;
                var owner=API.owner.invoke(property);
                return owner!=null&&((Enum<?>)API.ownerKind.invoke(owner)).name().equals("PUBLIC")
                    &&place.deedOwner().equals(API.ownerId.invoke(owner))
                    &&place.version()==((Number)API.version.invoke(property)).longValue();
            }catch(ReflectiveOperationException|LinkageError|RuntimeException unavailable){return false;}
        }
        static Optional<Workplace> resolve(ServerLevel level,UUID hunter,int country,String profession,
                                           BlockPos actor,BlockPos station,BlockPos pylon){
            if(API==null)return Optional.empty();
            try{
                var plan=((Optional<?>)API.plan.invoke(null,level)).orElse(null);
                if(plan==null)return Optional.empty();
                var facility=((Optional<?>)API.assigned.invoke(null,plan,hunter,country,profession)).orElse(null);
                if(facility==null||!((Enum<?>)API.kind.invoke(facility)).name().equals("WORKSHOP")
                        ||((Number)API.country.invoke(facility)).intValue()!=country)return Optional.empty();
                String id=(String)API.facilityId.invoke(facility);
                if(!Boolean.TRUE.equals(API.ready.invoke(null,level,id))||!sameFacility(plan,facility,actor)
                        ||!sameFacility(plan,facility,station)||!sameFacility(plan,facility,pylon)
                        ||Boolean.TRUE.equals(API.passage.invoke(facility,station))
                        ||Boolean.TRUE.equals(API.passage.invoke(facility,pylon)))return Optional.empty();
                var state=API.city.invoke(null,level.getServer());
                String fingerprint=(String)API.fingerprint.invoke(plan);
                if(state==null||!fingerprint.equals(API.cityFingerprint.invoke(state)))return Optional.empty();
                var property=API.property.invoke(state,id);
                if(property==null||!"WORKSHOP".equals(API.propertyKind.invoke(property))
                        ||((Number)API.propertyCountry.invoke(property)).intValue()!=country
                        ||Boolean.TRUE.equals(API.locked.invoke(property))||Boolean.TRUE.equals(API.listed.invoke(property))
                        ||API.renter.invoke(property)!=null)return Optional.empty();
                var owner=API.owner.invoke(property);
                if(owner==null||!Boolean.TRUE.equals(API.sharedWorkshop.invoke(state,id)))return Optional.empty();
                return Optional.of(new Workplace(id,fingerprint,(UUID)API.ownerId.invoke(owner),
                    ((Number)API.version.invoke(property)).longValue(),country));
            }catch(ReflectiveOperationException|LinkageError|RuntimeException incompatible){return Optional.empty();}
        }
    }
    private NpcWorkshopAdmission(){}
}
