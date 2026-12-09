package com.huntersandgates.food;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.food.compat.NativeFoodCatalog;
import com.huntersandgates.food.compat.NativeCropCatalog;
import com.huntersandgates.food.compat.NativeKitchenEquipment;
import com.huntersandgates.food.compat.NativeRiceFarm;
import com.huntersandgates.food.compat.NativeKoreanPresser;
import com.huntersandgates.food.compat.CoffeeCropProduction;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.food.world.FoodWorldActors;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Isolated, opt-in server controller. Native wallets, navigation, stacks and food remain authoritative. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class FoodRuntime {
    private record Lease(UUID player,String business,long expires,FoodNetwork.Shop menu){}
    private static final Map<MinecraftServer,FoodSavedData> ACTIVE=new WeakHashMap<>();
    private static final Map<UUID,Lease> LEASES=new HashMap<>();
    private static final Map<MinecraftServer,Integer> BUILD_CURSOR=new WeakHashMap<>();
    private static final Map<MinecraftServer,Integer> ACTOR_CURSOR=new WeakHashMap<>();
    private static final Map<MinecraftServer,Integer> COURIER_CURSOR=new WeakHashMap<>();
    private static final Map<MinecraftServer,Map<String,NativeCropCatalog.CropSource>> CROPS=new WeakHashMap<>();
    private static final TagKey<net.minecraft.world.entity.EntityType<?>> EDIBLE_MONSTERS=TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"edible_monsters"));
    private FoodRuntime(){}
    public static FoodSavedData data(MinecraftServer server){
        requireThread(server);
        return ACTIVE.computeIfAbsent(server,key->{
            var storage=key.overworld().getDataStorage();
            var saved=FoodSavedData.readExisting(storage,key.getWorldPath(LevelResource.ROOT).resolve("data"));
            if(saved==null){saved=FoodCityDistricts.requiresExistingOwner(key)?FoodSavedData.unreadableFile():new FoodSavedData();storage.set(FoodSavedData.NAME,saved);}
            return saved;
        });
    }
    /** Existing ownership only, including disabled ledgers and admission before ServerStarted. */
    public static FoodSavedData existingData(MinecraftServer server){
        requireThread(server);
        var active=ACTIVE.get(server);
        if(active!=null)return active;
        var level=server.overworld();
        // Reuse the authoritative checkpoint-aware read: a genuinely absent
        // ledger stays absent; an unreadable/recovery-only checkpoint quarantines.
        // Neither path starts the controller or seeds a new healthy food ledger.
        return level==null?null:FoodSavedData.readExisting(level.getDataStorage(),
                server.getWorldPath(LevelResource.ROOT).resolve("data"));
    }
    public static boolean enabled(MinecraftServer server){
        if(server==null||!server.isSameThread())return false;
        var saved=ACTIVE.get(server);return saved!=null&&saved.healthy()&&saved.settings.enabled()&&FoodCityDistricts.ready(server,saved);
    }
    public static float exhaustion(ServerPlayer player,float value){
        if(!enabled(player.getServer()))return value;
        return data(player.getServer()).settings.exhaustion(value,FoodMeals.active(player,"ration"));
    }
    @SubscribeEvent public static void start(ServerStartedEvent event){
        var server=event.getServer();var saved=data(server);
        var owner=server.getSingleplayerProfile();
        if(owner!=null){
            var requested=NewWorldFoodHandoff.consume(server.getWorldPath(LevelResource.ROOT),owner.getId());
            if(saved.healthy())requested.ifPresent(settings->{
                saved.settings(settings);
                // The authenticated creation handoff applies only to this new world.
                saved.automaticCitySupply(settings.enabled());
            });
        }
        if(saved.healthy()){catalog(server,saved);FoodCityDistricts.initialize(server,saved);}
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event){
        if(ACTIVE.containsKey(event.getServer()))FoodCollectionTeams.clear(ACTIVE.get(event.getServer()));
        FoodCityDistricts.clear(event.getServer());
        ACTIVE.remove(event.getServer());BUILD_CURSOR.remove(event.getServer());ACTOR_CURSOR.remove(event.getServer());COURIER_CURSOR.remove(event.getServer());CROPS.remove(event.getServer());LEASES.clear();
        if(ModList.get().isLoaded("hunter_society"))NativeCitySupplyScheduler.clear(event.getServer());
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();var existing=ACTIVE.get(server);
        if(existing!=null&&existing.healthy()&&!FoodCityDistricts.ready(server,existing)
                &&server.overworld().getGameTime()%200==0)FoodCityDistricts.initialize(server,existing);
        if(!enabled(server))return;
        var saved=data(server);long now=server.overworld().getGameTime();
        buildPending(server,saved);
        if(now%20!=0)return;
        materialize(server,saved);
        observeAnimals(server,saved);
        if(ModList.get().isLoaded("hunter_society"))FoodSociety.before(server,saved);
        FoodCollectionTeams.advance(server,saved,4);
        var gate=new NativeGate(server,saved);
        saved.economy.tick(Math.max(now,saved.economy.now()),64,gate);
        if(ModList.get().isLoaded("hunter_society"))FoodSociety.after(server,saved);
        deliverPantries(server,saved);
        saved.setDirty();
        if(ModList.get().isLoaded("hunter_society")&&NativeCitySupplyScheduler.enabled(saved))
            NativeCitySupplyScheduler.advance(server,saved,now);
        LEASES.entrySet().removeIf(entry->entry.getValue().expires()<now);
    }
    @SubscribeEvent public static void hunger(PlayerTickEvent.Pre event){
        if(!(event.getEntity() instanceof ServerPlayer player)||!enabled(player.getServer()))return;
        if(player.isSpectator()||player.getAbilities().instabuild)return;
        FoodSettings settings=data(player.getServer()).settings;
        if(settings.hunger()==FoodSettings.Hunger.DISABLED){
            player.getFoodData().setFoodLevel(20);player.getFoodData().setSaturation(5);player.getFoodData().setExhaustion(0);
        }else if(settings.hunger()==FoodSettings.Hunger.REALISTIC&&player.tickCount%20==0)
            player.causeFoodExhaustion(.025f);
        if(player.level().getGameTime()%20==0)FoodMeals.tick(player);
    }
    private static void buildPending(MinecraftServer server,FoodSavedData saved){
        int count=saved.districts.size();
        for(int examined=0;examined<count;examined++){
            int index=Math.floorMod(BUILD_CURSOR.getOrDefault(server,0),count);BUILD_CURSOR.put(server,(index+1)%count);
            var district=saved.districts.get(index);
            if(district.commissioned)continue;var level=level(server,district.dimension);
            if(level==null||district.plan().sites().stream().noneMatch(site->FoodDistrictBuilder.anyLoaded(level,site)))continue;
            var progress=FoodDistrictBuilder.placeStep(level,district.plan(),district.nextBlock,256);
            district.nextBlock=progress.nextBlock();saved.notice=progress.pausedReason();
            if(progress.changedBlocks()>0)saved.setDirty();
            if(progress.complete()){
                saved.economy.bootstrap(district.id,position(level,district.origin.above()));
                for(var site:district.plan().sites()){
                    saved.economy.relocateBusiness(site.id(),position(level,site.counter()));
                    var business=saved.economy.business(site.id());
                    for(var employee:business.workers())saved.economy.setCitizenPosition(employee.id(),position(level,site.entrance()));
                    if(business.population()>0){
                        FoodProductionSites.synchronizePopulation(level,site,business.population(),true);
                        saved.livestockFounded.add(site.id());
                    }
                    plantFounders(server,saved,level,site);
                    NativeKitchenEquipment.commission(level,site);
                }
                district.commissioned=true;saved.notice="Food district opened. Startup stock and funds were issued once.";saved.setDirty();
            }
            return;
        }
    }
    private static void catalog(MinecraftServer server,FoodSavedData saved){
        // Build against a detached complete ledger so a changed recipe cannot leave a half-updated live economy.
        try{
            var candidate=FoodEconomy.fromJson(saved.economy.toJson());
            NativeFoodCatalog.apply(server.overworld(),candidate);
            NativeRiceFarm.apply(server.overworld(),candidate);
            var sources=new java.util.LinkedHashMap<String,NativeCropCatalog.CropSource>();
            NativeCropCatalog.apply(server.overworld(),candidate).forEach(source->sources.put(source.recipeId(),source));
            saved.economy=candidate;CROPS.put(server,sources);saved.setDirty();
        }catch(RuntimeException incompatible){
            saved.settings(new FoodSettings(false,saved.settings.hunger()));
            saved.notice="Food economy paused: the native recipe catalog changed. Existing stocks and reservations were preserved.";
            com.mojang.logging.LogUtils.getLogger().error("Food catalog could not be applied atomically",incompatible);
        }
    }
    private static void plantFounders(MinecraftServer server,FoodSavedData saved,ServerLevel level,FoodDistrictPlan.Site site){
        if(site.optionalPlots().isEmpty()&&site.riceBeds().isEmpty()&&site.coffeePlots().isEmpty()||saved.cropAssignments.containsKey(site.id()))return;
        var sources=new ArrayList<>(CROPS.getOrDefault(server,Map.of()).values());
        var assigned=new HashMap<Long,String>();
        for(var plot:site.coffeePlots())if(CoffeeCropProduction.plant(level,plot,saved.economy,site.id()))
            assigned.put(plot.asLong(),CoffeeCropProduction.ID);
        if(!site.riceBeds().isEmpty()&&NativeRiceFarm.plants().isPresent()
                &&saved.economy.importStock(site.id(),NativeRiceFarm.RICE,8)){
            for(var bed:site.riceBeds())if(NativeRiceFarm.plant(level,bed,saved.economy,site.id()))
                assigned.put(bed.asLong(),NativeRiceFarm.RECIPE_ID);
        }
        int offset=site.kind().equals("GREENHOUSE")?8:site.kind().equals("AGRICULTURAL_CENTER")?16:0;
        for(int i=0;i<site.optionalPlots().size()&&i+offset<sources.size();i++){
            var source=sources.get(i+offset);var plot=site.optionalPlots().get(i);
            if(!NativeCropCatalog.plant(level,plot,source))continue;
            // An explicit district's initial seed store is finite, recorded once with the actual planted plot.
            if(!saved.economy.importStock(site.id(),source.seedId(),8)){level.removeBlock(plot,false);continue;}
            assigned.put(plot.asLong(),source.recipeId());
        }
        saved.cropAssignments.put(site.id(),assigned);saved.setDirty();
    }
    private static void observeAnimals(MinecraftServer server,FoodSavedData saved){
        for(var business:saved.economy.businesses()){
            if(business.kind()!=FoodEconomy.BusinessKind.LIVESTOCK&&business.kind()!=FoodEconomy.BusinessKind.FISHERY)continue;
            var s=site(saved,business.id());var level=level(server,business.position().dimension());
            if(s!=null&&level!=null&&FoodDistrictBuilder.ready(level,s)&&saved.livestockFounded.contains(s.id()))
                saved.economy.observePopulation(s.id(),FoodProductionSites.population(level,s));
        }
    }
    public static String commission(ServerPlayer player,String district){
        if(!operator(player))return "Only the world owner or a server operator can commission a district.";
        if(!district.matches("[a-z0-9_]{1,32}"))return "Use a short lowercase district name.";
        var saved=data(player.getServer());
        if(!saved.healthy())return saved.notice;
        if(saved.districts.size()>=6||saved.districts.stream().anyMatch(d->d.id.equals(district)))return "District already exists or world capacity reached.";
        BlockPos origin=player.blockPosition().offset(8,0,8);
        var draft=new FoodSavedData.District(district,player.level().dimension().location().toString(),origin,FoodSavedData.PERIMETER_LOGISTICS_LAYOUT);
        var approval=FoodDistrictBuilder.preflight(player.serverLevel(),draft.plan());
        if(!approval.allowed())return approval.reason()+(approval.obstruction()==null?"":" at "+approval.obstruction().toShortString());
        saved.settings(new FoodSettings(true,saved.settings.hunger()));saved.districts.add(draft);saved.setDirty();
        return "Food district queued: "+draft.plan().sites().size()+" premises. Keep the area loaded while construction finishes.";
    }
    private static void materialize(MinecraftServer server,FoodSavedData saved){
        List<FoodEconomy.CitizenView> citizens=saved.economy.citizens();if(citizens.isEmpty())return;
        int cursor=ACTOR_CURSOR.getOrDefault(server,0),limit=Math.min(12,citizens.size());
        for(int i=0;i<limit;i++){
            var c=citizens.get(Math.floorMod(cursor++,citizens.size()));
            if(c.kind()==FoodEconomy.CitizenKind.PLAYER||saved.nativeHunters.contains(c.id())||!c.available())continue;
            ServerLevel level=level(server,c.position().dimension());if(level==null)continue;
            var business=c.employer()==null?null:saved.economy.business(c.employer());
            var site=business==null?nearestSite(saved,c.position()):site(saved,business.id());if(site==null)continue;
            if(!level.hasChunkAt(site.entrance()))continue;
            var employee=business==null?null:business.workers().stream().filter(w->w.id().equals(c.id())).findFirst().orElse(null);
            String role=employee==null?"CUSTOMER":employee.role().name();
            var result=FoodWorldActors.ensureOnce(level,c.id(),c.name(),site.id(),role,site.entrance(),!saved.materialized.contains(c.id()));
            if(result.created()){saved.materialized.add(c.id());saved.setDirty();}
            if(result.actor()==null)continue;
            saved.economy.setCitizenPosition(c.id(),position(level,result.actor().blockPosition()));
            BlockPos target=site.entrance();
            if(c.targetBusiness()!=null){var destination=site(saved,c.targetBusiness());if(destination!=null)target=destination.counter();}
            else if(employee!=null&&employee.onDuty())target=site.workStation(role);
            // A courier with cargo is moved only by its shipment's route, never by its old work schedule.
            boolean carrying=saved.economy.shipments().stream().anyMatch(s->s.courier().equals(c.id()));
            if(!carrying&&!FoodCollectionTeams.busy(saved,c.id())&&!availableCourier(c,employee))moveWorkerToStation(saved,level,c.id(),employee,site,target);
        }
        ACTOR_CURSOR.put(server,cursor);
        continueAvailableCouriers(server,saved);
    }
    private static boolean availableCourier(FoodEconomy.CitizenView citizen,FoodEconomy.WorkerView worker){
        return citizen!=null&&citizen.available()&&worker!=null&&worker.onDuty()
                &&worker.role()==FoodEconomy.WorkerRole.DRIVER
                &&citizen.activity()!=FoodEconomy.Activity.DELIVERING
                &&citizen.activity()!=FoodEconomy.Activity.DINING&&citizen.activity()!=FoodEconomy.Activity.SHOPPING
                &&(citizen.targetBusiness()==null||worker.businessId().equals(citizen.targetBusiness()));
    }
    private record AvailableCourier(ServerLevel level,FoodEconomy.WorkerView worker,FoodDistrictPlan.Site site){}
    /** View creation rotates separately from continuation of an existing paid
     * driver's route. Native navigation still owns every step and final arrival;
     * no absent body is created here and no cargo, clock or account is changed. */
    private static void continueAvailableCouriers(MinecraftServer server,FoodSavedData saved){
        var occupied=saved.economy.shipments().stream().map(FoodEconomy.ShipmentView::courier).collect(java.util.stream.Collectors.toSet());
        var candidates=new ArrayList<AvailableCourier>();
        for(var business:saved.economy.businesses()){
            var level=level(server,business.position().dimension());if(level==null)continue;
            FoodDistrictPlan.Site site=null;
            for(var worker:business.workers()){
                if(worker.role()!=FoodEconomy.WorkerRole.DRIVER||!worker.onDuty()||occupied.contains(worker.id())
                        ||!availableCourier(saved.economy.citizen(worker.id()),worker)||FoodCollectionTeams.busy(saved,worker.id()))continue;
                var actor=FoodWorldActors.loaded(level,worker.id());
                if(actor==null||!actor.isAlive()||actor.isNoAi()||actor.isPassenger()
                        ||!business.id().equals(FoodWorldActors.businessId(actor))||!"DRIVER".equals(FoodWorldActors.role(actor)))continue;
                if(site==null)site=site(saved,business.id());if(site==null)continue;
                if(actor.distanceToSqr(Vec3.atBottomCenterOf(site.loadingDock()))<=FoodWorldActors.CITY_ARRIVAL_RADIUS*FoodWorldActors.CITY_ARRIVAL_RADIUS
                        &&actor.getNavigation().isDone()
                        &&actor.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).isEmpty())continue;
                candidates.add(new AvailableCourier(level,worker,site));
            }
        }
        if(candidates.isEmpty())return;
        int start=Math.floorMod(COURIER_CURSOR.getOrDefault(server,0),candidates.size()),limit=Math.min(12,candidates.size());
        for(int i=0;i<limit;i++){
            var courier=candidates.get((start+i)%candidates.size());
            moveWorkerToStation(saved,courier.level(),courier.worker().id(),courier.worker(),courier.site(),courier.site().loadingDock());
        }
        COURIER_CURSOR.put(server,(start+limit)%candidates.size());
    }
    public static final class NativeGate implements FoodEconomy.WorkGate {
        private final MinecraftServer server;private final FoodSavedData saved;
        private final Map<String,Boolean> work=new HashMap<>();
        private final Map<UUID,Boolean> dispatch=new HashMap<>();
        private com.huntersandgates.food.economy.FoodDemandPriority fundedDemand;
        private com.huntersandgates.food.economy.FoodDemandPriority fundedDemand(){
            if(fundedDemand==null)fundedDemand=ModList.get().isLoaded("hunter_society")&&NativeCitySupplyScheduler.enabled(saved)
                    ?NativeCitySupplyScheduler.fundedDemand(server,saved)
                    :new com.huntersandgates.food.economy.FoodDemandPriority(saved.economy,java.util.List.of());
            return fundedDemand;
        }
        @Override public int productionPriority(FoodEconomy.BusinessView business,FoodCatalog.Recipe recipe){return fundedDemand().production(business,recipe);}
        @Override public int deliveryPriority(FoodEconomy.BusinessView business,String commodity){return fundedDemand().incoming(business.id(),commodity);}
        @Override public boolean deliveryDispatchAllowed(FoodEconomy.WorkerView worker,String destination,String commodity){
            if(!deliveryDispatchAllowed(worker))return false;
            return !ModList.get().isLoaded("hunter_society")||!NativeCitySupplyScheduler.enabled(saved)
                    ||!NativeCitySupplyScheduler.yieldProcurement(server,fundedDemand(),worker,destination,commodity);
        }
        public NativeGate(MinecraftServer server,FoodSavedData saved){this.server=server;this.saved=saved;}
        public boolean workAllowed(FoodEconomy.BusinessView business){return work.computeIfAbsent(business.id(),ignored->work(business));}
        private boolean work(FoodEconomy.BusinessView business){
            var site=site(saved,business.id());var level=level(server,business.position().dimension());if(site==null||level==null)return false;
            if(!anyLoaded(level,site))return saved.offscreenWorkAllowed(business.id());
            // Partial visibility cannot establish either damage or repair, and must never force-load missing chunks.
            if(!FoodDistrictBuilder.fullyLoaded(level,site))return false;
            boolean ready=FoodProductionSites.ready(level,site);saved.observeSiteReadiness(business.id(),ready);
            return ready;
        }
        public boolean canWork(FoodEconomy.WorkerView worker){
            var b=saved.economy.business(worker.businessId());var s=site(saved,worker.businessId());
            if(b==null||s==null)return false;var level=level(server,b.position().dimension());if(level==null)return false;
            var citizen=saved.economy.citizen(worker.id());
            if(citizen==null||!citizen.available()||citizen.activity()==FoodEconomy.Activity.DINING
                    ||citizen.activity()==FoodEconomy.Activity.SHOPPING)return false;
            if(!anyLoaded(level,s)&&level.getEntity(worker.id())==null)return true;
            return moveWorkerToStation(saved,level,worker.id(),worker,s,s.workStation(worker.role().name()))==FoodWorldActors.Status.ARRIVED;
        }
        public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment){
            var level=level(server,shipment.source().dimension());if(level==null)return true;
            return level.hasChunkAt(block(shipment.source()))||level.hasChunkAt(block(shipment.destination()))||level.getEntity(shipment.courier())!=null;
        }
        @Override public boolean deliveryDispatchAllowed(FoodEconomy.WorkerView worker){
            if(!ModList.get().isLoaded("hunter_society"))return true;
            return dispatch.computeIfAbsent(worker.id(),ignored->!NativeCitySupplyScheduler.yieldInternal(server,saved,worker));
        }
        @Override public void deliveryDispatched(FoodEconomy.ShipmentView shipment){
            if(ModList.get().isLoaded("hunter_society")&&NativeCitySupplyScheduler.enabled(saved)){
                if(fundedDemand().selected(shipment.fromBusiness(),shipment.toBusiness(),shipment.commodity()))
                    NativeCitySupplyScheduler.procurementDispatched(server,shipment.courier());
                else NativeCitySupplyScheduler.internalDispatched(server,shipment.courier());
            }
        }
        public boolean deliveryArrived(FoodEconomy.ShipmentView shipment){
            var level=level(server,shipment.source().dimension());var destination=site(saved,shipment.toBusiness());
            if(level==null||destination==null)return false;
            return moveActor(saved,level,shipment.courier(),destination.id(),destination.loadingDock(),1.7)==FoodWorldActors.Status.ARRIVED;
        }
        public boolean pickupAllowed(FoodEconomy.ShipmentView shipment){
            if(!requiresPhysicalDelivery(shipment))return true;
            var level=level(server,shipment.source().dimension());var source=site(saved,shipment.fromBusiness());
            if(level==null||source==null)return false;
            return moveActor(saved,level,shipment.courier(),source.id(),source.loadingDock(),1.7)==FoodWorldActors.Status.ARRIVED;
        }
        /** Bind the live original cargo, worker and both commissioned endpoints.
         * External routes are limited to a genuinely nearby walkable store.
         * There is no elapsed-time, missing-body or offscreen delivery fallback. */
        private BlockPos cityDestination(FoodEconomy.CitySupplyManifest manifest,FoodEconomy.ShipmentView shipment){
            if(!ModList.get().isLoaded("hunter_society")||!saved.healthy()||!saved.settings.enabled()
                    ||manifest==null||shipment==null||saved.economy.citySupplyEvidence(manifest)
                        !=com.huntersandgates.food.economy.CitySupplyRecovery.Source.RESERVED
                    ||!manifest.shipmentId().equals(shipment.id())||!manifest.source().equals(shipment.fromBusiness())
                    ||!manifest.destination().equals(shipment.toBusiness())||!manifest.commodity().equals(shipment.commodity())
                    ||manifest.quantity()!=shipment.quantity()||shipment.escrow()!=0||!manifest.position().equals(shipment.destination())
                    ||saved.economy.shipments().stream().noneMatch(shipment::equals))return null;
            if(!NativeCitySupplyScheduler.enabled(saved))return null;
            var level=server.overworld();
            var city=com.huntersandgates.society.SocietyServices.publishedCityState(server).orElse(null);
            var route=NativeCitySupplyScheduler.localRoute(level,saved,city,manifest.destination(),manifest.source());
            if(route==null||!manifest.position().equals(position(level,route.destination()))
                    ||!route.operational(level,saved,city)||!workAllowed(saved.economy.business(manifest.source())))return null;
            var worker=saved.economy.citizen(shipment.courier());
            var source=saved.economy.business(manifest.source());
            if(worker==null||!worker.available()||!manifest.source().equals(worker.employer())
                    ||source.workers().stream().noneMatch(w->w.id().equals(shipment.courier())&&w.role()==FoodEconomy.WorkerRole.DRIVER))return null;
            return route.destination();
        }

        @Override public boolean cityPickupAllowed(FoodEconomy.CitySupplyManifest manifest,FoodEconomy.ShipmentView shipment){
            var destination=cityDestination(manifest,shipment);var level=server.overworld();
            if(destination==null){
                if(manifest!=null&&shipment!=null)FoodWorldActors.holdCityCourier(level,shipment.courier(),manifest.source(),FoodWorldActors.Status.BLOCKED);
                return false;
            }
            if(shipment.status()!=FoodEconomy.ShipmentStatus.WAITING_FOR_PICKUP)return false;
            var source=site(saved,manifest.source());
            if(source==null||FoodWorldActors.moveCityCourier(level,shipment.courier(),manifest.source(),source.loadingDock())
                    !=FoodWorldActors.Status.ARRIVED)return false;
            // Actual source docking alone is insufficient: original reserved
            // cargo must already exist on the healthy primary checkpoint.
            return FoodSavedData.primaryCitySupplyEvidence(server.getWorldPath(LevelResource.ROOT).resolve("data"),
                    level.registryAccess(),manifest)==com.huntersandgates.food.economy.CitySupplyRecovery.Source.RESERVED;
        }

        @Override public boolean cityDeliveryArrived(FoodEconomy.CitySupplyManifest manifest,FoodEconomy.ShipmentView shipment){
            var destination=cityDestination(manifest,shipment);var level=server.overworld();
            if(destination==null){
                if(manifest!=null&&shipment!=null)FoodWorldActors.holdCityCourier(level,shipment.courier(),manifest.source(),FoodWorldActors.Status.BLOCKED);
                return false;
            }
            if(shipment.status()!=FoodEconomy.ShipmentStatus.IN_TRANSIT&&shipment.status()!=FoodEconomy.ShipmentStatus.WAITING_FOR_ARRIVAL)return false;
            return FoodWorldActors.moveCityCourier(level,shipment.courier(),manifest.source(),destination)==FoodWorldActors.Status.ARRIVED;
        }
        public boolean customerPresent(UUID id,String business){
            if(FoodCollectionTeams.busy(saved,id))return false;
            var b=saved.economy.business(business);var s=site(saved,business);if(b==null||s==null)return false;
            var level=level(server,b.position().dimension());if(level==null)return false;
            ServerPlayer player=server.getPlayerList().getPlayer(id);
            if(player!=null)return player.isAlive()&&!player.isSpectator()&&player.level()==level&&player.distanceToSqr(Vec3.atCenterOf(s.counter()))<=64;
            if(saved.nativeHunters.contains(id))return ModList.get().isLoaded("hunter_society")&&FoodSociety.move(server,saved,id,s.counter(),level);
            var citizen=saved.economy.citizen(id);
            if(citizen==null||!citizen.available())return false;
            var entity=level.getEntity(id);
            if(entity==null&&!anyLoaded(level,s)&&!level.hasChunkAt(block(citizen.position())))return true;
            BlockPos target=s.counter();
            var order=saved.economy.orders().stream().filter(o->o.customer().equals(id)&&o.businessId().equals(business)).findFirst().orElse(null);
            if(order!=null&&!s.seats().isEmpty()){
                var seat=s.seats().get(Math.floorMod(order.table(),s.seats().size()));
                for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL)if(FoodDistrictBuilder.walkable(level,seat.relative(direction))){target=seat.relative(direction);break;}
            }
            return moveActor(saved,level,id,s.id(),target,2)==FoodWorldActors.Status.ARRIVED;
        }
        public boolean citizenCanEat(UUID id){
            var c=saved.economy.citizen(id);if(c==null||!c.available())return false;
            if(saved.nativeHunters.contains(id))return ModList.get().isLoaded("hunter_society")&&FoodSociety.eligible(server,id);
            return c.kind()!=FoodEconomy.CitizenKind.PLAYER || server.getPlayerList().getPlayer(id)!=null;
        }
        public boolean commitProduction(FoodEconomy.BusinessView business,FoodCatalog.Recipe recipe){
            if(!workAllowed(business))return false;
            var s=site(saved,business.id());var level=level(server,business.position().dimension());
            // Unloaded crops/animals cannot satisfy a native harvest. Keep their already reserved inputs/jobs
            // until actual mature plants or finite animals are available again; never request a chunk here.
            if(s==null||level==null||FoodProductionSites.requiresPhysicalProduction(s.kind(),recipe)
                    &&!FoodDistrictBuilder.fullyLoaded(level,s))return false;
            if(recipe.id().equals(CoffeeCropProduction.ID)){
                var plots=saved.cropAssignments.getOrDefault(business.id(),Map.of()).entrySet().stream()
                        .filter(e->e.getValue().equals(recipe.id())).map(e->BlockPos.of(e.getKey())).toList();
                return !plots.isEmpty()&&FoodDistrictBuilder.fullyLoaded(level,s)&&CoffeeCropProduction.harvest(level,plots,recipe);
            }
            if(recipe.id().equals(NativeRiceFarm.RECIPE_ID)){
                var beds=saved.cropAssignments.getOrDefault(business.id(),Map.of()).entrySet().stream()
                        .filter(e->e.getValue().equals(recipe.id())).map(e->BlockPos.of(e.getKey())).toList();
                return beds.size()>=2&&s!=null&&level!=null&&NativeRiceFarm.plants().isPresent()
                        &&(!anyLoaded(level,s)||NativeRiceFarm.harvest(level,beds,recipe));
            }
            if(recipe.id().startsWith(NativeCropCatalog.PREFIX)){
                var source=CROPS.getOrDefault(server,Map.of()).get(recipe.id());
                var plots=saved.cropAssignments.getOrDefault(business.id(),Map.of()).entrySet().stream()
                        .filter(e->e.getValue().equals(recipe.id())).map(e->BlockPos.of(e.getKey())).toList();
                return source!=null&&!plots.isEmpty()&&s!=null&&level!=null&&(!anyLoaded(level,s)||NativeCropCatalog.harvest(level,plots,source,recipe));
            }
            if(!recipe.id().startsWith("huntersgates:")||recipe.id().startsWith(NativeKoreanPresser.PREFIX)){
                if(s==null||level==null||!NativeFoodCatalog.isCurrentNativePlan(level,recipe))return false;
                if(anyLoaded(level,s)&&!NativeKitchenEquipment.canProcess(level,s,recipe))return false;
            }
            return s!=null&&level!=null&&(!anyLoaded(level,s)||FoodProductionSites.commitProduction(level,s,recipe));
        }
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event){
        if(event.getEntity() instanceof ServerPlayer player&&enabled(player.getServer())&&FoodWorldActors.isFoodActor(event.getTarget())){
            String business=FoodWorldActors.businessId(event.getTarget());
            open(player,business,"");event.setCancellationResult(InteractionResult.SUCCESS);event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void nativeFarmOwnership(net.neoforged.neoforge.event.entity.EntityMobGriefingEvent event){
        if(event.getEntity().getServer()!=null&&enabled(event.getEntity().getServer()))FoodWorldActors.restrictNativeFarming(event);
    }
    @SubscribeEvent public static void blockInteract(PlayerInteractEvent.RightClickBlock event){
        if(!(event.getEntity() instanceof ServerPlayer player)||!enabled(player.getServer()))return;
        var saved=data(player.getServer());
        for(var district:saved.districts)if(district.commissioned&&district.dimension.equals(player.level().dimension().location().toString()))
            for(var s:district.plan().sites())if(s.contains(event.getPos())&&
                    (event.getPos().distSqr(s.counter())<=16||player.level().getBlockEntity(event.getPos()) instanceof net.minecraft.world.Container)){
                if(open(player,s.id(),"")){event.setCancellationResult(InteractionResult.SUCCESS);event.setCanceled(true);}return;
            }
    }
    public static boolean open(ServerPlayer player,String business,String notice){
        if(!enabled(player.getServer())||!player.isAlive()||player.isSpectator())return false;
        var saved=data(player.getServer());var b=saved.economy.business(business);var s=site(saved,business);
        if(b==null||s==null||b.menu().isEmpty()||!new NativeGate(player.getServer(),saved).customerPresent(player.getUUID(),business))return false;
        if(!WorldCredits.available(player)){player.displayClientMessage(Component.literal("Your Credits account is unavailable."),true);return false;}
        if(WorldCredits.balance(player)>FoodEconomy.MAX_BALANCE){
            player.displayClientMessage(Component.literal("Your Credits account exceeds the supported food transaction range."),true);return false;
        }
        ensurePlayer(player,saved);
        if(b.kind()==FoodEconomy.BusinessKind.GUILD_CAFETERIA&&!saved.economy.citizen(player.getUUID()).guildMember()){
            player.displayClientMessage(Component.literal("This cafeteria serves guild members."),true);return false;
        }
        var rows=new ArrayList<FoodNetwork.Row>();
        for(var entry:b.menu().entrySet().stream().sorted(Comparator.<Map.Entry<String,Integer>>comparingInt(e->b.stock().getOrDefault(e.getKey(),0)>0?0:1).thenComparing(Map.Entry.comparingByKey())).toList()){
            if(rows.size()>=24)break;var id=ResourceLocation.tryParse(entry.getKey());
            if(id==null||!BuiltInRegistries.ITEM.containsKey(id))continue;
            ItemStack stack=NativeFoodCatalog.canonicalStack(entry.getKey());if(stack.isEmpty())continue;
            rows.add(new FoodNetwork.Row(entry.getKey(),stack.getHoverName().getString(),entry.getValue(),b.stock().getOrDefault(entry.getKey(),0)));
        }
        UUID token=UUID.randomUUID();var view=new FoodNetwork.Shop(b.id(),b.name(),WorldCredits.balance(player),rows,token,notice);
        LEASES.put(player.getUUID(),new Lease(player.getUUID(),business,player.serverLevel().getGameTime()+200,view));FoodNetwork.open(player,view);return true;
    }
    public static void purchase(ServerPlayer player,UUID token,int row){
        if(!enabled(player.getServer()))return;var lease=LEASES.remove(player.getUUID());
        if(lease==null||!lease.menu().token().equals(token)||lease.expires()<player.serverLevel().getGameTime()
                ||row<0||row>=lease.menu().rows().size())return;
        var saved=data(player.getServer());var offer=lease.menu().rows().get(row);var gate=new NativeGate(player.getServer(),saved);
        if(!player.isAlive()||player.isSpectator()||!gate.customerPresent(player.getUUID(),lease.business()))return;
        if(!WorldCredits.available(player)||WorldCredits.balance(player)>FoodEconomy.MAX_BALANCE)return;
        if(player.getInventory().getFreeSlot()<0){open(player,lease.business(),"Make room in your inventory before purchasing.");return;}
        ItemStack stack=NativeFoodCatalog.canonicalStack(offer.item());
        if(stack.isEmpty())return;
        ensurePlayer(player,saved);
        var q=saved.economy.quote(player.getUUID(),lease.business(),offer.item(),1,false);
        if(!q.available()||q.cost()!=offer.price()){open(player,lease.business(),"Stock or price changed. Review the refreshed menu.");return;}
        var receipt=saved.economy.purchase(saved.economy.nextTransactionId(player.getUUID()),player.getUUID(),lease.business(),offer.item(),1,false,gate,
                amount->WorldCredits.spend(player,amount));
        if(!receipt.success()){
            open(player,lease.business(),receipt.message());return;
        }
        if(!saved.economy.takeFromPantry(player.getUUID(),offer.item(),1))throw new IllegalStateException("Paid food lost its custody");
        player.getInventory().add(stack);player.containerMenu.broadcastChanges();saved.setDirty();
        open(player,lease.business(),"Purchased "+offer.name()+" for "+receipt.cost()+" Credits.");
    }
    private static void ensurePlayer(ServerPlayer player,FoodSavedData saved){
        saved.economy.addCitizen(player.getUUID(),player.getName().getString(),FoodEconomy.CitizenKind.PLAYER,position(player.serverLevel(),player.blockPosition()),0);
        saved.economy.setCitizenPosition(player.getUUID(),position(player.serverLevel(),player.blockPosition()));
        saved.economy.setBalance(player.getUUID(),WorldCredits.balance(player));
        saved.economy.setGuildMembership(player.getUUID(),ModList.get().isLoaded("hunter_society")&&FoodSociety.guildMember(player));
    }
    private static void deliverPantries(MinecraftServer server,FoodSavedData saved){
        for(ServerPlayer player:server.getPlayerList().getPlayers()){
            var c=saved.economy.citizen(player.getUUID());if(c==null||c.kind()!=FoodEconomy.CitizenKind.PLAYER)continue;
            for(var entry:c.pantry().entrySet()){
                if(player.getInventory().getFreeSlot()<0)break;
                var id=ResourceLocation.tryParse(entry.getKey());if(id==null||!BuiltInRegistries.ITEM.containsKey(id))continue;
                ItemStack stack=NativeFoodCatalog.canonicalStack(entry.getKey());if(stack.isEmpty())continue;
                if(saved.economy.takeFromPantry(c.id(),entry.getKey(),1))player.getInventory().add(stack);
            }
        }
    }
    @SubscribeEvent public static void death(LivingDeathEvent event){
        if(event.getEntity().level().isClientSide||!FoodWorldActors.isFoodActor(event.getEntity()))return;
        var server=event.getEntity().getServer();if(!enabled(server))return;var saved=data(server);
        if(saved.economy.citizen(event.getEntity().getUUID())!=null){saved.economy.setCitizenAvailability(event.getEntity().getUUID(),false);saved.setDirty();}
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST) public static void monsterDrops(LivingDropsEvent event){
        var actor=event.getEntity();var server=actor.getServer();
        if(!enabled(server))return;
        FoodCollectionTeams.died(server,data(server),actor);
        if(!actor.getType().is(EDIBLE_MONSTERS)||!actor.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))return;
        if(!(event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player)
                &&!(event.getSource().getEntity() instanceof net.solocraft.entity.HunterEntity))return;
        event.getDrops().add(new ItemEntity(actor.level(),actor.getX(),actor.getY(),actor.getZ(),new ItemStack(FoodItems.EDIBLE_MONSTER_CUT.get())));
    }
    public static boolean operator(ServerPlayer player){
        var owner=player.getServer().getSingleplayerProfile();return player.hasPermissions(2)||owner!=null&&owner.getId().equals(player.getUUID());
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        var root=Commands.literal("hgfood").executes(ctx->{var p=ctx.getSource().getPlayerOrException();var d=data(p.getServer());
            ctx.getSource().sendSuccess(()->Component.literal("Food economy "+(d.settings.enabled()?"enabled":"disabled")+" · "+d.settings.hunger().label()+
                    " · "+d.economy.businesses().size()+" businesses · "+d.economy.completedDeliveries()+" deliveries · "+d.economy.mealsEaten()+" meals. "+d.notice),false);return 1;});
        root.then(Commands.literal("enable").executes(ctx->{var p=ctx.getSource().getPlayerOrException();if(!operator(p))return 0;
            var d=data(p.getServer());d.settings(new FoodSettings(true,d.settings.hunger()));catalog(p.getServer(),d);return 1;}));
        root.then(Commands.literal("disable").executes(ctx->{var p=ctx.getSource().getPlayerOrException();if(!operator(p))return 0;
            var d=data(p.getServer());d.settings(new FoodSettings(false,d.settings.hunger()));return 1;}));
        root.then(Commands.literal("district").then(Commands.argument("name",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(ctx->{
            String result=commission(ctx.getSource().getPlayerOrException(),com.mojang.brigadier.arguments.StringArgumentType.getString(ctx,"name"));
            ctx.getSource().sendSuccess(()->Component.literal(result),false);return 1;})));
        for(var mode:FoodSettings.Hunger.values())root.then(Commands.literal("hunger").then(Commands.literal(mode.name().toLowerCase(java.util.Locale.ROOT)).executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();if(!operator(p))return 0;var d=data(p.getServer());d.settings(new FoodSettings(d.settings.enabled(),mode));return 1;})));
        root.then(Commands.literal("menu").executes(ctx->{var p=ctx.getSource().getPlayerOrException();var d=data(p.getServer());
            var nearby=nearestSite(d,position(p.serverLevel(),p.blockPosition()));return nearby!=null&&open(p,nearby.id(),"")?1:0;}));
        root.then(Commands.literal("sell").executes(ctx->{var p=ctx.getSource().getPlayerOrException();String result=sellHeld(p);
            ctx.getSource().sendSuccess(()->Component.literal(result),false);return 1;}));
        event.getDispatcher().register(root);
    }
    public static String sellHeld(ServerPlayer player){
        if(!enabled(player.getServer())||!player.isAlive()||player.isSpectator())return "Food businesses are unavailable.";
        if(!WorldCredits.available(player))return "Your Credits account is unavailable.";
        var saved=data(player.getServer());var nearest=nearestSite(saved,position(player.serverLevel(),player.blockPosition()));
        var gate=new NativeGate(player.getServer(),saved);
        if(nearest==null||!gate.customerPresent(player.getUUID(),nearest.id()))return "Visit a food-business counter to sell ingredients.";
        var buyer=saved.economy.business(nearest.id());
        if(buyer==null||!gate.workAllowed(buyer)||buyer.workers().stream().noneMatch(w->w.onDuty()
                &&(w.role()==FoodEconomy.WorkerRole.CLERK||w.role()==FoodEconomy.WorkerRole.CHEF||w.role()==FoodEconomy.WorkerRole.SERVER)&&gate.canWork(w)))
            return "Wait for an on-duty employee at this counter.";
        long wallet=WorldCredits.balance(player);
        if(wallet<0||wallet>FoodEconomy.MAX_BALANCE)return "Your Credits account exceeds the supported food transaction range.";
        ItemStack held=player.getMainHandItem();if(held.isEmpty()||!NativeFoodCatalog.acceptsCommodity(held))return "Hold a plain food ingredient, water bottle or inspected monster cut.";
        String item=BuiltInRegistries.ITEM.getKey(held.getItem()).toString();if(saved.economy.food(item)==null)return "This business cannot accept that ingredient.";
        ensurePlayer(player,saved);if(!saved.economy.importPantry(player.getUUID(),item,1))return "Your food collection inventory is full.";
        var receipt=saved.economy.sell(saved.economy.nextTransactionId(player.getUUID()),player.getUUID(),nearest.id(),item,1,
                amount->WorldCredits.add(player,amount));
        if(!receipt.success()){saved.economy.takeFromPantry(player.getUUID(),item,1);return receipt.message();}
        held.shrink(1);
        saved.setDirty();return "Sold one ingredient for "+receipt.cost()+" Credits.";
    }
    static FoodDistrictPlan.Site site(FoodSavedData saved,String id){for(var d:saved.districts)if(d.commissioned)for(var s:d.plan().sites())if(s.id().equals(id))return s;return null;}
    private static FoodWorldActors.Status moveWorkerToStation(FoodSavedData saved,ServerLevel level,UUID actor,
                                                               FoodEconomy.WorkerView worker,FoodDistrictPlan.Site site,BlockPos target){
        // The scheduler links optional native Society owners even when only
        // reading its pilot flag. Guard class resolution before every call.
        boolean localCityDock=ModList.get().isLoaded("hunter_society")&&NativeCitySupplyScheduler.enabled(saved)&&worker!=null&&worker.onDuty()
                &&worker.role()==FoodEconomy.WorkerRole.DRIVER
                &&(site.kind().equals("WAREHOUSE")||site.kind().equals("AGRICULTURAL_CENTER"))
                &&target.equals(site.loadingDock())
                &&!FoodCollectionTeams.busy(saved,actor)
                &&saved.economy.shipments().stream().noneMatch(shipment->shipment.courier().equals(actor));
        if(localCityDock){
            var body=FoodWorldActors.loaded(level,actor);
            // The final local approach uses the same authenticated movement
            // and radius as pickup. A broader work radius can leave a driver
            // stopped outside the scheduler's strictly observed dock boundary.
            if(body!=null&&body.distanceToSqr(Vec3.atBottomCenterOf(target))<=FoodWorldActors.MAX_CITY_WALK*FoodWorldActors.MAX_CITY_WALK)
                return FoodWorldActors.moveCityCourier(level,actor,site.id(),target);
        }
        return moveActor(saved,level,actor,site.id(),target,localCityDock?FoodWorldActors.CITY_ARRIVAL_RADIUS:1.7);
    }
    private static FoodWorldActors.Status moveActor(FoodSavedData saved,ServerLevel level,UUID actor,String business,BlockPos target,double radius){
        for(var d:saved.districts)if(d.commissioned&&d.dimension.equals(level.dimension().location().toString())&&d.plan().sites().stream().anyMatch(s->s.id().equals(business)))
            return FoodWorldActors.moveAlongDistrict(level,actor,d.plan(),target,radius);
        return FoodWorldActors.Status.MISSING;
    }
    static FoodDistrictPlan.Site nearestSite(FoodSavedData saved,FoodEconomy.Position pos){
        return saved.districts.stream().filter(d->d.commissioned&&d.dimension.equals(pos.dimension())).flatMap(d->d.plan().sites().stream())
                .min(Comparator.comparingDouble(s->s.counter().distSqr(block(pos)))).orElse(null);
    }
    static boolean anyLoaded(ServerLevel level,FoodDistrictPlan.Site site){return FoodDistrictBuilder.anyLoaded(level,site);}
    static ServerLevel level(MinecraftServer server,String id){var key=ResourceLocation.tryParse(id);return key==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,key));}
    static BlockPos block(FoodEconomy.Position p){return new BlockPos(p.x(),p.y(),p.z());}
    public static FoodEconomy.Position position(ServerLevel level,BlockPos pos){return new FoodEconomy.Position(level.dimension().location().toString(),pos.getX(),pos.getY(),pos.getZ());}
    private static void requireThread(MinecraftServer server){if(server==null||!server.isSameThread())throw new IllegalStateException("Food economy requires the server thread");}
}
