package com.huntersandgates.food.economy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongPredicate;

/**
 * Server-owned, deterministic food simulation. Stocks, cargo, work inputs, orders and cash have one
 * owner at a time. Native world adapters grant physical work and arrival; the domain never teleports
 * an actor, replenishes a shop or settles a loaded delivery from elapsed time alone.
 */
public final class FoodEconomy {
    public static final int SCHEMA = 1;
    public static final int REGIONAL_SCHEMA = 2;
    public static final int MAX_BUSINESSES = 128;
    public static final int MAX_CITIZENS = 4096;
    public static final int MAX_SHIPMENTS = 512;
    private static final int MAX_CITY_SUPPLY_DESTINATIONS = 1024;
    public static final int MAX_ORDERS = 512;
    public static final long MAX_BALANCE = 1_000_000_000_000_000L;
    private static final long WORK_INTERVAL = 100;
    private static final long WAGE_INTERVAL = 1200;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    public enum BusinessKind {
        FARM, GREENHOUSE, LIVESTOCK, FISHERY, FOOD_FACTORY, WAREHOUSE, AGRICULTURAL_CENTER,
        SUPERMARKET, CONVENIENCE_STORE, KOREAN_RESTAURANT, JAPANESE_RESTAURANT, FAST_FOOD,
        STEAKHOUSE, CAFE, BAKERY, BUTCHER, FISH_MARKET, HUNTER_CAFETERIA, GUILD_CAFETERIA;
        public boolean restaurant() { return switch (this) {
            case KOREAN_RESTAURANT,JAPANESE_RESTAURANT,FAST_FOOD,STEAKHOUSE,CAFE,HUNTER_CAFETERIA,GUILD_CAFETERIA -> true;
            default -> false;
        }; }
        public boolean retail() { return !FoodCatalog.menus(this).isEmpty(); }
    }
    public enum WorkerRole { FARMER, RANCHER, FISHER, PROCESSOR, WAREHOUSE, CLERK, CHEF, SERVER, DRIVER }
    public enum CitizenKind { CIVILIAN, HUNTER, GUILD_MEMBER, PLAYER }
    public enum Activity { IDLE, WORKING, SHOPPING, DINING, EATING, DELIVERING, UNAVAILABLE }
    public enum ShipmentStatus { WAITING_FOR_PICKUP, IN_TRANSIT, WAITING_FOR_ARRIVAL, WAITING_FOR_SPACE, WAITING_FOR_CITY_RECEIPT }
    public enum OrderStatus { PREPARING, READY }

    public record Position(String dimension, int x, int y, int z) {
        public Position { FoodCatalog.requireId(dimension); if (Math.abs((long)x)>30_000_000 || Math.abs((long)z)>30_000_000 || y< -4096 || y>4096) throw new IllegalArgumentException("Invalid position"); }
        public double distance(Position other) {
            if (!dimension.equals(other.dimension)) return Double.POSITIVE_INFINITY;
            return Math.sqrt((double)(x-other.x)*(x-other.x)+(double)(z-other.z)*(z-other.z));
        }
    }
    public record WorkerView(UUID id, String businessId, WorkerRole role, int shiftStart, int shiftEnd, boolean onDuty) {}
    public record BusinessView(String id, BusinessKind kind, String name, Position position, long balance,
                               int capacity, Map<String,Integer> stock, List<WorkerView> workers,
                               Map<String,Integer> menu, int tables, int population, int activeJobs, boolean open) {}
    public record CitizenView(UUID id, String name, CitizenKind kind, Position position, long balance,
                              Map<String,Integer> pantry, int hunger, Activity activity, String targetBusiness,
                              String employer, long mealsEaten, String lastMeal, boolean available, boolean guildMember, long rationUntil) {}
    public record ShipmentView(String id, String fromBusiness, String toBusiness, UUID courier,
                               String commodity, int quantity, long dueAt, ShipmentStatus status,
                               long escrow, Position source, Position destination) {}
    /** Exact external manifest. Payment is an invoice, not food-ledger escrow. */
    public record CitySupplyManifest(long sequence,String source,String destination,String commodity,int quantity,long payment,Position position) {
        public CitySupplyManifest {
            if(sequence<=0||!citySourceId(source)||!cityRetailId(destination)||!cityGood(commodity)||quantity<1||quantity>8
                    ||payment<1||payment>100_000L*quantity||position==null)throw new IllegalArgumentException("Invalid city supply manifest");
        }
        public String shipmentId(){return "shipment:"+sequence;}
    }
    public record OrderView(String id, UUID customer, String businessId, String commodity, int table,
                            long readyAt, OrderStatus status, long escrow) {}
    public record Receipt(boolean success, boolean replayed, String message, long cost, String commodity,
                          int quantity, long sequence) {}
    public record Quote(boolean available, String message, long cost, int stock) {}
    public record TickResult(int processed, long produced, long deliveries, long purchases, long meals) {}

    public interface WorkGate {
        boolean workAllowed(BusinessView business);
        boolean requiresPhysicalDelivery(ShipmentView shipment);
        boolean deliveryArrived(ShipmentView shipment);
        boolean customerPresent(UUID customer, String businessId);
        default boolean canWork(WorkerView worker) { return true; }
        /** A bounded scheduler may defer only NEW ordinary parcel admission.
         * Existing shipments, attendance, meals and pay retain their own gates. */
        default boolean canDispatchLocal(WorkerView worker) { return true; }
        default boolean pickupAllowed(ShipmentView shipment) { return true; }
        // An ordinary or unloaded gate can never grant an external city arrival.
        // The combined native owner must authenticate both exact endpoints.
        default boolean cityPickupAllowed(CitySupplyManifest manifest,ShipmentView shipment) { return false; }
        default boolean cityDeliveryArrived(CitySupplyManifest manifest,ShipmentView shipment) { return false; }
        default boolean citizenCanEat(UUID citizen) { return true; }
        /** Native harvest/removal must complete successfully before the ledger creates its reserved output. */
        default boolean commitProduction(BusinessView business, FoodCatalog.Recipe recipe) { return true; }
    }
    /** Only use when all corresponding locations are unloaded, or in a domain test. */
    public static final WorkGate UNLOADED = new WorkGate() {
        public boolean workAllowed(BusinessView business) { return true; }
        public boolean requiresPhysicalDelivery(ShipmentView shipment) { return false; }
        public boolean deliveryArrived(ShipmentView shipment) { return true; }
        public boolean customerPresent(UUID customer, String businessId) { return true; }
    };

    private int schema = SCHEMA;
    private long now;
    private long mealInterval = 2400;
    private int cursor;
    private long shipmentSequence;
    private long orderSequence;
    private long productionCount;
    private long deliveryCount;
    private long purchaseCount;
    private long mealCount;
    private final Set<String> districts = new LinkedHashSet<>();
    private final Map<String, FoodCatalog.Food> foods = new LinkedHashMap<>();
    private final Map<String, FoodCatalog.Recipe> recipes = new LinkedHashMap<>();
    private final Map<BusinessKind, Map<String,Integer>> menuOverrides = new LinkedHashMap<>();
    private final Map<String, Map<String,Integer>> consumptionRemainders = new LinkedHashMap<>();
    private final Set<String> unavailableNamespaces = new LinkedHashSet<>();
    private final Map<String, Business> businesses = new LinkedHashMap<>();
    private final Map<UUID, Citizen> citizens = new LinkedHashMap<>();
    private final Map<String, Shipment> shipments = new LinkedHashMap<>();
    // Latest exact paid source receipt per city destination. Never evict a
    // receipt to make room: replay protection must survive world reopening.
    private final Map<String, CitySupplyManifest> citySupplyAcknowledgements = new LinkedHashMap<>();
    private final Map<String, CitySupplyManifest> cityGoodsAcknowledgements = new LinkedHashMap<>();
    private final Map<String, CitySupplyManifest> citySupplyReturns = new LinkedHashMap<>();
    private final Map<String, RegionalSupplyRoute> regionalRoutes = new LinkedHashMap<>();
    private final Map<Long, RegionalShipment> regionalTerminals = new LinkedHashMap<>();
    private final Map<String, Order> orders = new LinkedHashMap<>();

    private static final class Business {
        String id, name;
        BusinessKind kind;
        Position position;
        long balance, nextWork;
        int capacity, tables, population, recipeCursor;
        boolean open = true;
        Map<String,Integer> stock = new LinkedHashMap<>();
        Map<String,Integer> menu = new LinkedHashMap<>();
        List<Employment> workers = new ArrayList<>();
        Map<String, Job> jobs = new LinkedHashMap<>();
    }
    private static final class Employment {
        UUID id;
        WorkerRole role;
        int start, end;
        long paidUntil;
    }
    private static final class Job {
        String recipe;
        long readyAt;
        Map<String,Integer> outputs = new LinkedHashMap<>();
        int populationDelta;
    }
    private static final class Citizen {
        UUID id;
        String name, targetBusiness, employer, lastMeal = "";
        CitizenKind kind;
        Position position;
        long balance, nextRoutine, nextHunger, meals, nonce, rationUntil;
        int hunger = 20;
        boolean available = true;
        boolean guildMember;
        Activity activity = Activity.IDLE;
        Map<String,Integer> pantry = new LinkedHashMap<>();
    }
    private static final class Shipment {
        String id, from, to, item;
        UUID courier;
        int quantity;
        long dueAt, escrow, travelTicks;
        ShipmentStatus status = ShipmentStatus.WAITING_FOR_PICKUP;
        CitySupplyManifest citySupply;
        RegionalShipment regional;
    }
    private static final class Order {
        String id, business, item;
        UUID customer;
        int table;
        long readyAt, escrow;
        OrderStatus status = OrderStatus.PREPARING;
    }

    public FoodEconomy() {
        FoodCatalog.items().forEach(this::registerFood);
        FoodCatalog.recipes().forEach(this::registerRecipe);
        registerFoodRemainder("minecraft:milk_bucket","minecraft:bucket",1);
        registerFoodRemainder("minecraft:beetroot_soup","minecraft:bowl",1);
        registerFoodRemainder("minecraft:potion","minecraft:glass_bottle",1);
        registerFoodRemainder("huntersgates:coffee","minecraft:glass_bottle",1);
    }

    public long now() { return now; }
    public long productions() { return productionCount; }
    public long completedDeliveries() { return deliveryCount; }
    public long completedPurchases() { return purchaseCount; }
    public long mealsEaten() { return mealCount; }
    public Collection<FoodCatalog.Food> foods() { return List.copyOf(foods.values()); }
    public Collection<FoodCatalog.Recipe> recipes() { return List.copyOf(recipes.values()); }
    public FoodCatalog.Food food(String id) { return foods.get(id); }
    public boolean itemAvailable(String id) { return foods.containsKey(id)&&namespaceAvailable(id); }
    public void setUnavailableNamespaces(Set<String> namespaces) {
        Objects.requireNonNull(namespaces);
        if(namespaces.size()>512)throw new IllegalArgumentException("Too many unavailable namespaces");
        for(String namespace:namespaces)if(namespace==null||!namespace.matches("[a-z0-9_.-]{1,100}")
                ||namespace.equals("minecraft")||namespace.equals("huntersgates"))throw new IllegalArgumentException("Invalid unavailable namespace");
        unavailableNamespaces.clear();unavailableNamespaces.addAll(namespaces.stream().sorted().toList());
    }
    private boolean namespaceAvailable(String id) { int colon=id.indexOf(':');return colon>0&&!unavailableNamespaces.contains(id.substring(0,colon)); }
    private boolean recipeAvailable(FoodCatalog.Recipe recipe) {
        return namespaceAvailable(recipe.id())&&recipe.inputs().keySet().stream().allMatch(this::itemAvailable)
                &&recipe.outputs().keySet().stream().allMatch(this::itemAvailable);
    }

    public void registerFood(FoodCatalog.Food food) {
        Objects.requireNonNull(food);
        if (!foods.containsKey(food.id()) && foods.size() >= 2048) throw new IllegalStateException("Food catalog full");
        FoodCatalog.Food old = foods.get(food.id());
        if (old != null && !old.equals(food)) throw new IllegalArgumentException("Food identity already registered: " + food.id());
        foods.putIfAbsent(food.id(), food);
    }
    public void registerRecipe(FoodCatalog.Recipe recipe) {
        Objects.requireNonNull(recipe);
        if (!recipes.containsKey(recipe.id()) && recipes.size() >= 4096) throw new IllegalStateException("Recipe catalog full");
        recipe.inputs().keySet().forEach(this::requireFood);
        recipe.outputs().keySet().forEach(this::requireFood);
        FoodCatalog.Recipe old = recipes.get(recipe.id());
        if (old != null && !old.equals(recipe)) throw new IllegalArgumentException("Recipe identity already registered: " + recipe.id());
        recipes.putIfAbsent(recipe.id(), recipe);
    }
    public void registerMenu(BusinessKind kind, String item, int price) {
        Objects.requireNonNull(kind); requireFood(item);
        if (price < 1 || price > 1_000_000) throw new IllegalArgumentException("Invalid price");
        menuOverrides.computeIfAbsent(kind, ignored -> new LinkedHashMap<>()).put(item, price);
        businesses.values().stream().filter(b -> b.kind == kind).forEach(b -> b.menu.put(item, price));
    }
    /** Reconcile current optional supply proofs without deleting any owned goods or pending orders. */
    public void retainOptionalMenus(Set<String> namespaces, Set<String> approvedItems) {
        Objects.requireNonNull(namespaces);Objects.requireNonNull(approvedItems);
        if(namespaces.size()>512||approvedItems.size()>2048)throw new IllegalArgumentException("Menu reconciliation too large");
        for(String namespace:namespaces)if(namespace==null||!namespace.matches("[a-z0-9_.-]{1,100}")
                ||namespace.equals("minecraft")||namespace.equals("huntersgates"))throw new IllegalArgumentException("Invalid optional menu namespace");
        for(String item:approvedItems)if(item==null||!item.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))throw new IllegalArgumentException("Invalid approved menu item");
        java.util.function.Predicate<String> remove=item->namespaces.contains(item.substring(0,item.indexOf(':')))&&!approvedItems.contains(item);
        menuOverrides.values().forEach(menu->menu.keySet().removeIf(remove));
        businesses.values().forEach(b->b.menu.keySet().removeIf(remove));
    }
    public void registerFoodRemainder(String item, String container, int count) {
        requireFood(item);requireFood(container);
        if(count<1||count>8)throw new IllegalArgumentException("Invalid consumption remainder");
        consumptionRemainders.put(item,Map.of(container,count));
    }
    public void setMealInterval(long ticks) {
        if (ticks < 200 || ticks > 240_000) throw new IllegalArgumentException("Invalid meal interval");
        mealInterval = ticks;
    }

    public static String businessId(String district, BusinessKind kind) {
        return UUID.nameUUIDFromBytes((district + ":" + kind.name()).getBytes(StandardCharsets.UTF_8)).toString();
    }
    public boolean addBusiness(String id, BusinessKind kind, String name, Position position, long startupBalance,
                               int capacity, int tables) {
        checkLabel(id, 160); checkLabel(name, 120); Objects.requireNonNull(kind); Objects.requireNonNull(position);
        checkBalance(startupBalance);
        if (capacity < 1 || capacity > 1_000_000 || tables < 0 || tables > 64) throw new IllegalArgumentException("Invalid business size");
        if (businesses.containsKey(id)) return false;
        if (businesses.size() >= MAX_BUSINESSES) throw new IllegalStateException("District capacity reached");
        Business b = new Business(); b.id=id; b.kind=kind; b.name=name; b.position=position;
        b.balance=startupBalance; b.capacity=capacity; b.tables=tables;
        b.menu.putAll(FoodCatalog.menus(kind)); b.menu.putAll(menuOverrides.getOrDefault(kind, Map.of()));
        businesses.put(id,b); return true;
    }
    public boolean relocateBusiness(String id, Position position) {
        Business b = businesses.get(id); if (b == null || position == null || !b.jobs.isEmpty()
                || shipments.values().stream().anyMatch(s -> s.from.equals(id)||s.to.equals(id))) return false;
        b.position=position;
        for (Employment e : b.workers) { Citizen c=citizens.get(e.id); if(c!=null)c.position=position; }
        return true;
    }
    public boolean addCitizen(UUID id, String name, CitizenKind kind, Position position, long initialBalance) {
        Objects.requireNonNull(id); checkLabel(name,120); Objects.requireNonNull(kind); Objects.requireNonNull(position); checkBalance(initialBalance);
        if (citizens.containsKey(id)) return false;
        if (citizens.size() >= MAX_CITIZENS) throw new IllegalStateException("Citizen capacity reached");
        Citizen c = new Citizen(); c.id=id; c.name=name; c.kind=kind; c.position=position; c.balance=initialBalance;
        c.guildMember=kind==CitizenKind.GUILD_MEMBER;
        c.nextHunger=safeTime(now,mealInterval+Math.floorMod(id.hashCode(),mealInterval)); c.nextRoutine=now; c.available=kind!=CitizenKind.PLAYER;
        citizens.put(id,c); return true;
    }
    public boolean assignWorker(UUID id, String businessId, WorkerRole role, int startHour, int endHour) {
        Citizen c=citizens.get(id); Business b=businesses.get(businessId);
        if(c==null||b==null||role==null||c.kind==CitizenKind.PLAYER||c.employer!=null||b.workers.size()>=32
                ||startHour<0||startHour>23||endHour<0||endHour>23) return false;
        Employment e=new Employment();e.id=id;e.role=role;e.start=startHour;e.end=endHour;e.paidUntil=now;
        b.workers.add(e);c.employer=businessId;return true;
    }
    public void setCitizenAvailability(UUID id, boolean available) {
        Citizen c=requireCitizen(id); c.available=available;
        if(!available){c.activity=Activity.UNAVAILABLE;c.targetBusiness=null;}
    }
    public void setCitizenPosition(UUID id, Position position) { requireCitizen(id).position=Objects.requireNonNull(position); }
    public void setBalance(UUID id, long balance) { checkBalance(balance); requireCitizen(id).balance=balance; }
    public void setGuildMembership(UUID id, boolean member) { requireCitizen(id).guildMember=member; }
    public long balance(UUID id) { return requireCitizen(id).balance; }
    public void setBusinessOpen(String id, boolean open) { requireBusiness(id).open=open; }
    /** Native deaths or escaped animals remove productive capacity; unknown animals never grant capacity. */
    public boolean observePopulation(String id, int observedCount) {
        if(observedCount<0||observedCount>4096)throw new IllegalArgumentException("Invalid observed population");
        Business b=requireBusiness(id);
        if(b.kind!=BusinessKind.LIVESTOCK&&b.kind!=BusinessKind.FISHERY)return false;
        int alreadyReserved=b.jobs.values().stream().mapToInt(j->Math.min(0,j.populationDelta)).sum();
        int available=Math.max(0,observedCount+alreadyReserved);
        if(available>=b.population)return false;
        b.population=available;return true;
    }
    /** Identity of the existing reserved job, not permission to perform it.
     * Native newborns use this stable deadline with business and recipe to
     * remain tentative while that exact paid-input reservation can replay. */
    public long productionReservationReadyAt(String id, FoodCatalog.Recipe recipe) {
        Business b=businesses.get(id);
        if(b==null||recipe==null)return -1;
        Job job=b.jobs.get(recipe.id());
        return job!=null&&job.recipe.equals(recipe.id())&&job.populationDelta==recipe.populationDelta()
                &&job.outputs.equals(recipe.outputs())?job.readyAt:-1;
    }
    /** Original reserved inputs, current recipe, paid role and ready time.
     * This read does not establish native attendance or authorize output;
     * the caller must still pass the original physical production gate. */
    public boolean hasProductionReservation(String id, FoodCatalog.Recipe recipe) {
        Business b=businesses.get(id);
        long readyAt=productionReservationReadyAt(id,recipe);
        return b!=null&&recipe!=null&&b.open&&readyAt>=0&&now>=readyAt
                &&recipe.equals(recipes.get(recipe.id()))&&recipeAvailable(recipe)
                &&recipe.businesses().contains(b.kind)
                &&b.population-Math.min(0,recipe.populationDelta())>=recipe.minimumPopulation()
                &&b.workers.stream().anyMatch(e->e.role==recipe.role()&&paid(e));
    }
    public BusinessView business(String id) { Business b=businesses.get(id);return b==null?null:view(b); }
    public CitizenView citizen(UUID id) { Citizen c=citizens.get(id);return c==null?null:view(c); }
    public List<BusinessView> businesses(){return businesses.values().stream().map(this::view).toList();}
    public List<CitizenView> citizens(){return citizens.values().stream().map(this::view).toList();}
    public List<ShipmentView> shipments(){return shipments.values().stream().map(this::view).toList();}
    public List<OrderView> orders(){return orders.values().stream().map(this::view).toList();}

    public static boolean cityFood(String item){
        return item!=null&&Set.of("minecraft:bread","minecraft:apple","minecraft:baked_potato","minecraft:cooked_beef").contains(item);
    }
    public static boolean cityGood(String item){
        return cityFood(item)||item!=null&&Set.of("minecraft:paper","minecraft:book","minecraft:ink_sac",
                "minecraft:map","minecraft:item_frame","minecraft:iron_ingot","minecraft:stick").contains(item);
    }
    private static boolean citySourceId(String id){
        return id!=null&&!id.isBlank()&&id.length()<=128&&id.chars().noneMatch(c->c<32);
    }
    private static boolean cityRetailId(String id){
        return id!=null&&(id.matches("f/[0-9]{1,2}/[0-9]/(shop|supermarket|restaurant|workshop)/[0-9]{1,4}")
                ||id.matches("native-storefront/[a-f0-9]{64}"));
    }
    private static boolean citySupplier(Business b){
        return b!=null&&(b.kind==BusinessKind.WAREHOUSE||b.kind==BusinessKind.AGRICULTURAL_CENTER);
    }

    private long citySupplyDestinations(){
        var destinations=new LinkedHashSet<>(citySupplyAcknowledgements.keySet());
        destinations.addAll(citySupplyReturns.keySet());
        cityGoodsAcknowledgements.values().forEach(m->destinations.add(m.destination()));
        shipments.values().stream().filter(s->s.citySupply!=null).forEach(s->destinations.add(s.to));
        return destinations.size();
    }
    public record CitySupplyOffer(CitySupplyManifest manifest,UUID driver){
        public CitySupplyOffer{Objects.requireNonNull(manifest);Objects.requireNonNull(driver);}
    }
    /** Only the existing active shipment registry and latest paid receipt
     * are consulted. These read-only views never reserve an actor or food. */
    public CitySupplyManifest pendingCitySupply(String destination){
        return shipments.values().stream().filter(s->s.citySupply!=null&&cityFood(s.item)&&s.to.equals(destination))
                .map(s->s.citySupply).findFirst().orElse(null);
    }
    public CitySupplyManifest latestCitySupplyAcknowledgement(String destination){
        return citySupplyAcknowledgements.get(destination);
    }

    public CitySupplyManifest pendingExternalSupply(String destination){
        return shipments.values().stream().filter(s->s.citySupply!=null&&s.to.equals(destination)).map(s->s.citySupply).findFirst().orElse(null);
    }
    public List<CitySupplyManifest> externalSupplies(){return shipments.values().stream().filter(s->s.citySupply!=null).map(s->s.citySupply).toList();}
    public CitySupplyManifest pendingCityGoodsFrom(String source){
        return shipments.values().stream().filter(s->s.citySupply!=null&&!cityFood(s.item)&&s.from.equals(source)).map(s->s.citySupply).findFirst().orElse(null);
    }
    public CitySupplyManifest latestCityGoodsAcknowledgement(String source){return cityGoodsAcknowledgements.get(source);}
    private CitySupplyManifest acknowledgement(CitySupplyManifest manifest){
        return cityFood(manifest.commodity())?citySupplyAcknowledgements.get(manifest.destination()):cityGoodsAcknowledgements.get(manifest.source());
    }
    public boolean citySupplyReturnEvidence(CitySupplyManifest manifest){
        return manifest!=null&&manifest.equals(citySupplyReturns.get(manifest.destination()))&&!shipments.containsKey(manifest.shipmentId());
    }
    public List<RegionalSupplyRoute> regionalRoutes(){return List.copyOf(regionalRoutes.values());}
    public List<RegionalShipment> regionalShipments(){
        var result=new ArrayList<RegionalShipment>();
        shipments.values().stream().filter(s->s.regional!=null).forEach(s->result.add(s.regional));
        result.addAll(regionalTerminals.values());return List.copyOf(result);
    }
    public java.util.Optional<RegionalShipment> regionalShipment(long sequence){
        var s=shipments.get("shipment:"+sequence);
        return java.util.Optional.ofNullable(s!=null?s.regional:regionalTerminals.get(sequence));
    }
    /** Exact one-way mapping; the native caller verifies endpoints and saves
     * this original owner before enrolling or dispatching any cargo. */
    public boolean enrollRegionalRoute(RegionalSupplyRoute route){
        if(route==null||!citySupplier(businesses.get(route.supplier()))||!cityRetailId(route.destination()))return false;
        var old=regionalRoutes.get(route.key());
        if(old!=null)return old.equals(route);
        if(regionalRoutes.size()>=MAX_CITY_SUPPLY_DESTINATIONS)return false;
        regionalRoutes.put(route.key(),route);schema=REGIONAL_SCHEMA;return true;
    }
    /** Reserve the destination's original employee and attach the original
     * source courier. No body, item, payment or trip is created here. */
    public boolean attachRegionalShipment(CitySupplyManifest manifest,RegionalSupplyRoute route,UUID receiver){
        if(manifest==null||route==null||receiver==null||!route.equals(regionalRoutes.get(route.key()))||!route.accepts(manifest))return false;
        var s=shipments.get(manifest.shipmentId());
        if(s==null||!manifest.equals(s.citySupply)||s.status!=ShipmentStatus.WAITING_FOR_PICKUP||receiver.equals(s.courier))return false;
        if(s.regional!=null)return s.regional.route().equals(route)&&s.regional.receiver().equals(receiver);
        if(regionalShipments().stream().anyMatch(r->r.receiver().equals(receiver)||r.manifest().destination().equals(manifest.destination())))return false;
        s.regional=new RegionalShipment(manifest,route,s.courier,receiver,RegionalShipment.CargoPhase.TO_ORIGIN,
                RegionalShipment.DriverLeg.TO_TRANSFER,null,null);schema=REGIONAL_SCHEMA;return true;
    }
    /** Compare-and-set of one native-observed handoff. A clock or ordinary
     * WorkGate cannot advance regional custody. Cross-owner saved evidence is
     * still mandatory in the native adapter before it invokes this method. */
    public boolean advanceRegionalShipment(RegionalShipment expected,RegionalShipment next){
        if(!regionalFollows(expected,next))return false;
        var s=shipments.get(expected.manifest().shipmentId());
        if(s==null||!expected.equals(s.regional))return false;
        s.regional=next;
        if(next.ready()){s.status=ShipmentStatus.WAITING_FOR_CITY_RECEIPT;s.dueAt=now;}
        else if(next.phase()!=RegionalShipment.CargoPhase.TO_ORIGIN){s.status=ShipmentStatus.WAITING_FOR_ARRIVAL;s.dueAt=now;}
        return true;
    }
    /** A failed single-owner save may retry one retained forward mutation;
     * a primary with newer or conflicting custody must never be overwritten. */
    public static boolean regionalFollows(RegionalShipment before,RegionalShipment after){
        return before!=null&&after!=null&&before.manifest().equals(after.manifest())&&before.route().equals(after.route())
                &&before.driver().equals(after.driver())&&before.receiver().equals(after.receiver())&&regionalTransition(before,after);
    }
    private static boolean regionalTransition(RegionalShipment before,RegionalShipment after){
        if(before.equals(after))return true;
        var phase=before.phase();var next=after.phase();
        boolean cargo=phase==next||switch(phase){
            case TO_ORIGIN -> next==RegionalShipment.CargoPhase.AT_ORIGIN||next==RegionalShipment.CargoPhase.WITH_RETURN_DRIVER;
            case AT_ORIGIN -> next==RegionalShipment.CargoPhase.LOADING||next==RegionalShipment.CargoPhase.WITH_RETURN_DRIVER;
            case LOADING -> next==RegionalShipment.CargoPhase.CARRIER||next==RegionalShipment.CargoPhase.WITH_RETURN_DRIVER;
            case RELOADING -> next==RegionalShipment.CargoPhase.CARRIER;
            case CARRIER -> next==RegionalShipment.CargoPhase.AT_DESTINATION||next==RegionalShipment.CargoPhase.RECOVERY;
            case AT_DESTINATION -> next==RegionalShipment.CargoPhase.WITH_RECEIVER||next==RegionalShipment.CargoPhase.RECOVERY;
            case WITH_RECEIVER -> next==RegionalShipment.CargoPhase.DELIVERED;
            case RECOVERY -> next==RegionalShipment.CargoPhase.RELOADING||next==RegionalShipment.CargoPhase.AT_RETURN_TERMINAL
                    ||next==RegionalShipment.CargoPhase.AT_DESTINATION&&before.recovery().terminal().equals(before.route().destinationParking());
            case AT_RETURN_TERMINAL -> next==RegionalShipment.CargoPhase.WITH_RETURN_DRIVER;
            case WITH_RETURN_DRIVER -> next==RegionalShipment.CargoPhase.RETURNED;
            default -> false;
        };
        int leg=after.driverLeg().ordinal()-before.driverLeg().ordinal();
        boolean returning=next==RegionalShipment.CargoPhase.WITH_RETURN_DRIVER;
        if(!cargo||leg<0||leg>1&&!returning)return false;
        if(!Objects.equals(before.carrier(),after.carrier())
                &&!(phase==RegionalShipment.CargoPhase.AT_ORIGIN&&next==RegionalShipment.CargoPhase.LOADING)
                &&!(phase==RegionalShipment.CargoPhase.RECOVERY&&next==RegionalShipment.CargoPhase.RELOADING
                    &&before.recovery()!=null&&!before.recovery().terminal().isEmpty()
                    &&after.carrier().origin().equals(before.recovery().terminal())))return false;
        if(!Objects.equals(before.recovery(),after.recovery())){
            boolean capture=next==RegionalShipment.CargoPhase.RECOVERY&&phase!=next&&after.recovery()!=null
                    &&after.recovery().predecessor().equals(before.carrier())&&after.recovery().terminal().isEmpty();
            boolean terminal=phase==RegionalShipment.CargoPhase.RECOVERY&&next==phase&&before.recovery()!=null
                    &&before.recovery().terminal().isEmpty()&&after.recovery()!=null&&!after.recovery().terminal().isEmpty()
                    &&before.recovery().at(after.recovery().terminal()).equals(after.recovery());
            if(!capture&&!terminal)return false;
        }
        return true;
    }
    /** Only an observed return to the original source dock can restore the
     * original reserved stock. It never manufactures a paid receipt. */
    public boolean returnRegionalSupply(RegionalShipment returned){
        if(returned==null||returned.phase()!=RegionalShipment.CargoPhase.RETURNED||returned.driverLeg()!=RegionalShipment.DriverLeg.HOME)return false;
        var s=shipments.get(returned.manifest().shipmentId());var source=businesses.get(returned.manifest().source());
        if(s==null||!returned.equals(s.regional)||source==null||freeSpace(source)<s.quantity
                ||!citySupplyReturns.containsKey(s.to)&&citySupplyReturns.size()>=MAX_CITY_SUPPLY_DESTINATIONS)return false;
        add(source.stock,s.item,s.quantity);citySupplyReturns.put(s.to,s.citySupply);regionalTerminals.put(s.citySupply.sequence(),s.regional);
        shipments.remove(s.id);releaseCourier(s,source);return true;
    }
    /** Caller has independently verified original Society ticket retirement.
     * Retained source/receiver receipts continue to protect invoice replay. */
    public boolean forgetRegionalTerminal(RegionalShipment terminal){
        return terminal!=null&&!shipments.containsKey(terminal.manifest().shipmentId())
                &&regionalTerminals.remove(terminal.manifest().sequence(),terminal);
    }
    private void releaseCourier(Shipment s,Business source){
        Citizen courier=citizens.get(s.courier);
        if(courier!=null&&courier.available){courier.activity=Activity.IDLE;courier.targetBusiness=source.id;}
    }

    /** Preliminary read-only stock/funding signal for one dispatch opportunity.
     * This deliberately does not claim an available driver, sequence or route. */
    public boolean hasCitySupplyStock(String sourceId,String item,long maximumPayment){
        return citySupplyStockAvailable(businesses.get(sourceId),item,1,maximumPayment);
    }

    private boolean citySupplyStockAvailable(Business source,String item,int quantity,long maximumPayment){
        if(!citySupplier(source)||!source.open||!cityGood(item)||!itemAvailable(item)
                ||quantity<1||quantity>8||maximumPayment<0
                ||count(source.stock,item)-reserve(source,item)<quantity)return false;
        long payment=(long)foods.get(item).wholesalePrice()*quantity;
        return payment<=maximumPayment&&source.balance<=MAX_BALANCE-payment;
    }

    /** Read-only exact offer; driverAllowed must be a side-effect-free
     * predicate of the original native driver's current eligibility.
     * No sequence, cargo, account or employee state changes here. */
    public CitySupplyOffer quoteCitySupply(String sourceId,String destination,Position position,String item,int quantity,long maxPayment,
                                         java.util.function.Predicate<UUID> driverAllowed){
        if(driverAllowed==null)return null;
        Business source=businesses.get(sourceId);
        if(!citySourceId(sourceId)||!cityRetailId(destination)||!citySupplier(source)||!source.open
                ||position==null||!position.dimension().equals(source.position.dimension())||businesses.containsKey(destination)
                ||!cityGood(item)||!itemAvailable(item)||quantity<1||quantity>8||maxPayment<0
                ||shipmentSequence==Long.MAX_VALUE||shipments.size()>=MAX_SHIPMENTS
                ||now>Long.MAX_VALUE-1_000_000_000L
                ||!citySupplyAcknowledgements.containsKey(destination)&&citySupplyDestinations()>=MAX_CITY_SUPPLY_DESTINATIONS
                ||shipments.values().stream().anyMatch(s->s.citySupply!=null&&s.to.equals(destination))
                ||!cityFood(item)&&pendingCityGoodsFrom(sourceId)!=null
                ||regionalTerminals.values().stream().anyMatch(r->r.manifest().destination().equals(destination)
                    ||!cityFood(item)&&!cityFood(r.manifest().commodity())&&r.manifest().source().equals(sourceId)))return null;
        if(!citySupplyStockAvailable(source,item,quantity,maxPayment))return null;
        long payment=(long)foods.get(item).wholesalePrice()*quantity;
        long duration=Math.max(100,(long)(source.position.distance(position)*10));
        if(duration>1_000_000_000L)return null;
        Employment driver=source.workers.stream().filter(e->e.role==WorkerRole.DRIVER&&paid(e)
                &&shipments.values().stream().noneMatch(s->e.id.equals(s.courier))
                &&driverAllowed.test(e.id)).findFirst().orElse(null);
        if(driver==null)return null;
        return new CitySupplyOffer(new CitySupplyManifest(shipmentSequence+1,sourceId,destination,item,quantity,payment,position),driver.id);
    }

    /** Reserve exactly the previously quoted manifest and original driver.
     * Trusted callers must establish destination mapping, saved enrollment
     * and the prior paid-receipt barrier before invoking this operation. */
    public CitySupplyManifest reserveCitySupply(CitySupplyOffer offer,java.util.function.Predicate<UUID> driverAllowed){
        if(offer==null||driverAllowed==null)return null;
        var manifest=offer.manifest();
        var current=quoteCitySupply(manifest.source(),manifest.destination(),manifest.position(),manifest.commodity(),
                manifest.quantity(),manifest.payment(),id->id.equals(offer.driver())&&driverAllowed.test(id));
        if(!offer.equals(current))return null;
        Business source=businesses.get(manifest.source());
        long duration=Math.max(100,(long)(source.position.distance(manifest.position())*10));
        Shipment s=new Shipment();s.id=manifest.shipmentId();s.from=manifest.source();s.to=manifest.destination();s.courier=offer.driver();
        s.item=manifest.commodity();s.quantity=manifest.quantity();s.escrow=0;s.travelTicks=duration;s.dueAt=now;s.citySupply=manifest;
        remove(source.stock,s.item,s.quantity);shipmentSequence=manifest.sequence();shipments.put(s.id,s);
        if(!cityFood(s.item))schema=REGIONAL_SCHEMA;
        Citizen courier=citizens.get(s.courier);courier.activity=Activity.DELIVERING;courier.targetBusiness=s.from;
        return manifest;
    }

    /** Original domain fixture/API, retaining its explicit admission contract. */
    public CitySupplyManifest requestCitySupply(String sourceId,String destination,Position position,String item,int quantity,long maxPayment){
        var offer=quoteCitySupply(sourceId,destination,position,item,quantity,maxPayment,id->true);
        return reserveCitySupply(offer,id->true);
    }

    public CitySupplyManifest readyCitySupply(String shipmentId){
        Shipment s=shipments.get(shipmentId);
        return s!=null&&s.status==ShipmentStatus.WAITING_FOR_CITY_RECEIPT?s.citySupply:null;
    }

    /** Exact evidence from this ledger instance only. A caller may use the
     * result as saved evidence only after independently decoding its healthy
     * primary checkpoint. Missing older shipment IDs are NOT paid receipts. */
    public CitySupplyRecovery.Source citySupplyEvidence(CitySupplyManifest manifest){
        if(manifest==null)return CitySupplyRecovery.Source.CONFLICT;
        var source=businesses.get(manifest.source());
        var food=foods.get(manifest.commodity());
        if(!citySupplier(source)||food==null||manifest.payment()!=(long)food.wholesalePrice()*manifest.quantity()
                ||!source.position.dimension().equals(manifest.position().dimension()))return CitySupplyRecovery.Source.CONFLICT;
        var acknowledged=acknowledgement(manifest);
        Shipment shipment=shipments.get(manifest.shipmentId());
        if(shipment!=null){
            if(!manifest.equals(shipment.citySupply)||acknowledged!=null&&acknowledged.sequence()>=manifest.sequence())
                return CitySupplyRecovery.Source.CONFLICT;
            return shipment.status==ShipmentStatus.WAITING_FOR_CITY_RECEIPT
                    ?CitySupplyRecovery.Source.READY:CitySupplyRecovery.Source.RESERVED;
        }
        if(acknowledged!=null&&acknowledged.sequence()>=manifest.sequence())
            return acknowledged.equals(manifest)?CitySupplyRecovery.Source.RETIRED:CitySupplyRecovery.Source.CONFLICT;
        return manifest.sequence()>shipmentSequence?CitySupplyRecovery.Source.NOT_RESERVED:CitySupplyRecovery.Source.CONFLICT;
    }
    public boolean canAcknowledgeCitySupply(CitySupplyManifest receipt){
        if(receipt==null||citySupplyEvidence(receipt)!=CitySupplyRecovery.Source.READY||deliveryCount==Long.MAX_VALUE)return false;
        Business source=businesses.get(receipt.source());
        return source.balance<=MAX_BALANCE-receipt.payment();
    }
    /** Source acknowledgement: caller MUST verify the exact matching city
     * receipt was durably persisted, with the preceding source reservation
     * durable first. This domain method cannot establish cross-file durability.
     * A missing, premature, changed or already consumed manifest cannot pay. */
    public boolean acknowledgeDurableCitySupply(CitySupplyManifest receipt){
        if(!canAcknowledgeCitySupply(receipt))return false;
        Shipment s=shipments.get(receipt.shipmentId());
        Business source=businesses.get(s.from);
        source.balance+=receipt.payment();
        if(cityFood(receipt.commodity()))citySupplyAcknowledgements.put(receipt.destination(),receipt);
        else cityGoodsAcknowledgements.put(receipt.source(),receipt);
        if(s.regional!=null)regionalTerminals.put(receipt.sequence(),s.regional);
        shipments.remove(s.id);deliveryCount++;releaseCourier(s,source);
        return true;
    }

    /** Explicit one-time commissioning stock, never called by tick. Native callers must remove matching source items. */
    public boolean importStock(String businessId, String item, int quantity) {
        requireQuantity(item,quantity);Business b=requireBusiness(businessId);
        if(freeSpace(b)<quantity)return false;add(b.stock,item,quantity);return true;
    }
    public boolean exportStock(String businessId,String item,int quantity){
        requireQuantity(item,quantity);Business b=requireBusiness(businessId);
        if(count(b.stock,item)<quantity)return false;remove(b.stock,item,quantity);return true;
    }
    public boolean importPantry(UUID id,String item,int quantity){
        requireQuantity(item,quantity);Citizen c=requireCitizen(id);
        if(total(c.pantry)+quantity>4096)return false;add(c.pantry,item,quantity);return true;
    }
    public boolean takeFromPantry(UUID id,String item,int quantity){
        requireQuantity(item,quantity);Citizen c=requireCitizen(id);
        if(count(c.pantry,item)<quantity)return false;remove(c.pantry,item,quantity);return true;
    }

    /** No parser-supplied timestamp can reopen an already consumed transaction sequence. */
    public String nextTransactionId(UUID customer) { Citizen c=requireCitizen(customer);return c.id+":"+Math.addExact(c.nonce,1); }
    public Quote quote(UUID customer,String businessId,String commodity,int quantity,boolean dineIn){
        Citizen c=citizens.get(customer);Business b=businesses.get(businessId);
        if(c==null||b==null||quantity<1||quantity>64||!foods.containsKey(commodity))return new Quote(false,"Invalid purchase",0,0);
        if(!itemAvailable(commodity))return new Quote(false,"Required food mod is unavailable",0,count(b.stock,commodity));
        if(b.kind==BusinessKind.GUILD_CAFETERIA&&!c.guildMember)return new Quote(false,"Guild members only",0,count(b.stock,commodity));
        Integer unit=b.menu.get(commodity);int stock=count(b.stock,commodity);
        if(unit==null)return new Quote(false,"Item is not on the menu",0,stock);
        long price=(long)unit*quantity;
        if(!b.open)return new Quote(false,"Business is closed",price,stock);
        if(stock<quantity)return new Quote(false,"Out of stock",price,stock);
        if(c.balance<price)return new Quote(false,"Insufficient funds",price,stock);
        if(b.balance>MAX_BALANCE-price)return new Quote(false,"Business account full",price,stock);
        if(dineIn&&(quantity!=1||!b.kind.restaurant()||!foods.get(commodity).edible()))return new Quote(false,"Not a table meal",price,stock);
        if(dineIn&&orders.values().stream().anyMatch(o->o.customer.equals(customer)))return new Quote(false,"Customer already has a table order",price,stock);
        if(dineIn&&(freeTable(b)<0||orders.size()>=MAX_ORDERS))return new Quote(false,"No free table",price,stock);
        if(!dineIn&&total(c.pantry)+quantity>4096)return new Quote(false,"Pantry full",price,stock);
        return new Quote(true,"Available",price,stock);
    }
    public Receipt purchase(String txId,UUID customer,String businessId,String commodity,int quantity,boolean dineIn){
        return purchase(txId,customer,businessId,commodity,quantity,dineIn,UNLOADED);
    }
    public Receipt purchase(String txId,UUID customer,String businessId,String commodity,int quantity,boolean dineIn,WorkGate gate){
        return purchase(txId,customer,businessId,commodity,quantity,dineIn,gate,amount->true);
    }
    /** External player accounts settle only after every stock, identity and physical-work check. */
    public Receipt purchase(String txId,UUID customer,String businessId,String commodity,int quantity,boolean dineIn,WorkGate gate,LongPredicate debit){
        Citizen c=citizens.get(customer);long sequence=sequence(txId,c);
        if(sequence<0)return failed("Invalid transaction",commodity,quantity,0,0,false);
        if(sequence<=c.nonce)return failed("Already settled",commodity,quantity,0,sequence,true);
        if(sequence!=c.nonce+1)return failed("Transaction sequence gap",commodity,quantity,0,sequence,false);
        Quote quote=quote(customer,businessId,commodity,quantity,dineIn);
        if(!quote.available)return failed(quote.message,commodity,quantity,quote.cost,sequence,false);
        Business b=requireBusiness(businessId);Objects.requireNonNull(gate);
        if(!gate.customerPresent(customer,businessId))return failed("Customer must reach the business",commodity,quantity,quote.cost,sequence,false);
        if(!hasPaidWorker(b,b.kind.restaurant()?WorkerRole.SERVER:WorkerRole.CLERK,gate)
                &&!hasPaidWorker(b,WorkerRole.CHEF,gate))return failed("Waiting for staff",commodity,quantity,quote.cost,sequence,false);
        if(!gate.workAllowed(view(b)))return failed("Waiting for staff at the counter",commodity,quantity,quote.cost,sequence,false);
        if(!Objects.requireNonNull(debit).test(quote.cost))return failed("Credits account cannot cover this purchase",commodity,quantity,quote.cost,sequence,false);
        remove(b.stock,commodity,quantity);c.balance-=quote.cost;c.nonce=sequence;purchaseCount++;
        if(dineIn){
            Order order=new Order();order.id="order:"+(++orderSequence);order.business=businessId;order.customer=customer;
            order.item=commodity;order.table=freeTable(b);order.readyAt=safeTime(now,100);order.escrow=quote.cost;
            orders.put(order.id,order);c.activity=Activity.DINING;c.targetBusiness=businessId;
        }else{b.balance+=quote.cost;add(c.pantry,commodity,quantity);c.targetBusiness=null;c.activity=Activity.IDLE;}
        return new Receipt(true,false,dineIn?"Table reserved; meal paid and preparing":"Purchased",quote.cost,commodity,quantity,sequence);
    }

    /** Collection teams and players sell only registered, inspected food; inputs must already be in their pantry. */
    public Receipt sell(String txId,UUID seller,String businessId,String commodity,int quantity){
        return sell(txId,seller,businessId,commodity,quantity,amount->true);
    }
    /** A rejected external payment preserves the seller's ingredients and the business's cash. */
    public Receipt sell(String txId,UUID seller,String businessId,String commodity,int quantity,LongPredicate credit){
        Citizen c=citizens.get(seller);long seq=sequence(txId,c);
        if(seq<0)return failed("Invalid transaction",commodity,quantity,0,0,false);
        if(seq<=c.nonce)return failed("Already settled",commodity,quantity,0,seq,true);
        if(seq!=c.nonce+1)return failed("Transaction sequence gap",commodity,quantity,0,seq,false);
        Business b=businesses.get(businessId);FoodCatalog.Food f=foods.get(commodity);
        if(b==null||f==null||quantity<1||quantity>64||count(c.pantry,commodity)<quantity)return failed("Missing ingredients",commodity,quantity,0,seq,false);
        if(!itemAvailable(commodity))return failed("Required food mod is unavailable",commodity,quantity,0,seq,false);
        if(!f.edible()&&!f.safeMonsterIngredient()&&!inputsFor(b).contains(commodity))return failed("Not an accepted food ingredient",commodity,quantity,0,seq,false);
        long price=(long)f.wholesalePrice()*quantity;
        if(!b.open||b.balance<price||c.balance>MAX_BALANCE-price||freeSpace(b)<quantity)return failed("Buyer cannot accept this sale",commodity,quantity,price,seq,false);
        if(!Objects.requireNonNull(credit).test(price))return failed("Credits account cannot receive this payment",commodity,quantity,price,seq,false);
        remove(c.pantry,commodity,quantity);add(b.stock,commodity,quantity);b.balance-=price;c.balance+=price;c.nonce=seq;
        return new Receipt(true,false,"Ingredients sold",price,commodity,quantity,seq);
    }

    /** One bounded visit per queued entity; elapsed wall time never grants free catch-up harvests or meals. */
    public TickResult tick(long gameTime,int budget,WorkGate gate){
        Objects.requireNonNull(gate);if(gameTime<0||gameTime<now)throw new IllegalArgumentException("Food clock cannot rewind");
        now=gameTime;int limit=Math.clamp(budget,0,128);
        long p=productionCount,d=deliveryCount,b=purchaseCount,m=mealCount;
        var work=new ArrayList<String>(businesses.size()+citizens.size()+shipments.size()+orders.size());
        businesses.keySet().forEach(id->work.add("b/"+id));citizens.keySet().forEach(id->work.add("c/"+id));
        shipments.keySet().forEach(id->work.add("s/"+id));orders.keySet().forEach(id->work.add("o/"+id));
        if(work.isEmpty())return new TickResult(0,0,0,0,0);
        int processed=Math.min(limit,work.size());
        for(int i=0;i<processed;i++){
            cursor=Math.floorMod(cursor,work.size());String id=work.get(cursor++);
            switch(id.charAt(0)){
                case 'b' -> advanceBusiness(businesses.get(id.substring(2)),gate);
                case 'c' -> advanceCitizen(citizens.get(UUID.fromString(id.substring(2))),gate);
                case 's' -> advanceShipment(shipments.get(id.substring(2)),gate);
                case 'o' -> advanceOrder(orders.get(id.substring(2)),gate);
                default -> throw new IllegalStateException("Unknown work item");
            }
        }
        return new TickResult(processed,productionCount-p,deliveryCount-d,purchaseCount-b,mealCount-m);
    }

    private void advanceBusiness(Business b,WorkGate gate){
        if(b==null||now<b.nextWork||!b.open)return;b.nextWork=safeTime(now,WORK_INTERVAL);
        payWorkers(b);
        if(!gate.workAllowed(view(b)))return;
        for(Job job:List.copyOf(b.jobs.values())){
            FoodCatalog.Recipe recipe=recipes.get(job.recipe);
            if(now>=job.readyAt&&recipe!=null&&recipeAvailable(recipe)
                    &&b.population-Math.min(0,job.populationDelta)>=recipe.minimumPopulation()
                    &&hasPaidWorker(b,recipe.role(),gate)&&gate.commitProduction(view(b),recipe)){
                job.outputs.forEach((id,qty)->add(b.stock,id,qty));
                if(job.populationDelta>0)b.population+=job.populationDelta;
                b.jobs.remove(job.recipe);productionCount++;
            }
        }
        startWork(b,gate);
        requestDelivery(b,gate);
    }
    private void payWorkers(Business b){
        for(Employment e:b.workers){
            Citizen c=citizens.get(e.id);
            if(c==null||!c.available||!inShift(e)||now<e.paidUntil)continue;
            long wage=e.role==WorkerRole.CHEF?3:2;
            if(b.balance>=wage&&c.balance<=MAX_BALANCE-wage){b.balance-=wage;c.balance+=wage;e.paidUntil=safeTime(now,WAGE_INTERVAL);}
        }
    }
    private void startWork(Business b,WorkGate gate){
        if(b.jobs.size()>=2)return;
        long space=planningSpace(b);
        List<FoodCatalog.Recipe> choices=recipes.values().stream().filter(r->r.businesses().contains(b.kind)).toList();
        for(int attempt=0;attempt<choices.size();attempt++){
            FoodCatalog.Recipe r=choices.get(Math.floorMod(b.recipeCursor++,choices.size()));
            if(b.jobs.containsKey(r.id())||!recipeAvailable(r)||!hasPaidWorker(b,r.role(),gate)||b.population<r.minimumPopulation())continue;
            int pendingAnimals=b.jobs.values().stream().mapToInt(j->Math.max(0,j.populationDelta)).sum();
            if(b.population+r.populationDelta()+pendingAnimals>32||b.population+r.populationDelta()<0)continue;
            boolean enough=r.inputs().entrySet().stream().allMatch(e->count(b.stock,e.getKey())>=e.getValue());
            int inputTotal=r.inputs().values().stream().mapToInt(Integer::intValue).sum();
            int outputTotal=r.outputs().values().stream().mapToInt(Integer::intValue).sum();
            if(!enough||space+inputTotal<outputTotal)continue;
            // Keep work bounded by local demand and storage. Crop seed remains in its production output.
            if(!r.outputs().isEmpty()&&r.outputs().entrySet().stream().allMatch(e->count(b.stock,e.getKey())>=96))continue;
            r.inputs().forEach((id,qty)->remove(b.stock,id,qty));
            Job job=new Job();job.recipe=r.id();job.readyAt=safeTime(now,r.durationTicks());job.outputs.putAll(r.outputs());job.populationDelta=r.populationDelta();
            if(job.populationDelta<0)b.population+=job.populationDelta;
            b.jobs.put(job.recipe,job);break;
        }
    }
    private void requestDelivery(Business destination,WorkGate gate){
        if(shipments.size()>=MAX_SHIPMENTS||shipmentSequence==Long.MAX_VALUE)return;
        // A destination's physical capacity is shared by every outstanding internal parcel,
        // not just the commodity currently being requested. Existing cargo keeps its original
        // custody and arrival rules; this only prevents new automatic orders from overbooking it.
        int intakeSpace=(int)Math.max(0L,planningSpace(destination));
        if(intakeSpace<1)return;
        Map<String,Integer> targets=targets(destination);
        var sourceTargets=new LinkedHashMap<String,Map<String,Integer>>();
        List<Business> sources=businesses.values().stream()
                .filter(source->source!=destination&&source.open&&source.position.dimension.equals(destination.position.dimension))
                .sorted(Comparator.comparingDouble((Business source)->source.position.distance(destination.position)).thenComparing(source->source.id))
                .toList();
        if(sources.isEmpty())return;
        var producerKinds=netProducerKinds(targets.keySet());
        List<Map.Entry<String,Integer>> needs=targets.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String,Integer>>comparingInt(e->count(destination.stock,e.getKey())).thenComparing(Map.Entry::getKey)).toList();
        for(var need:needs){
            String item=need.getKey();int have=count(destination.stock,item);
            if(!itemAvailable(item))continue;
            int incoming=shipments.values().stream().filter(s->s.to.equals(destination.id)&&s.item.equals(item)).mapToInt(s->s.quantity).sum();
            if(have+incoming>=need.getValue())continue;
            Set<BusinessKind> producers=producerKinds.getOrDefault(item,Set.of());
            int destinationStage=supplyStage(destination,producers);
            for(Business source:sources){
                int stock=count(source.stock,item);
                if(stock<=0)continue;
                int retained=reserve(source,item);
                if(stock<=retained)continue;
                // Producers supply distributors and consumers; distributors supply consumers.
                // Peer or upstream transfers require genuine surplus, otherwise two buyers
                // can repeatedly buy back the same stock while both remain below target.
                if(supplyStage(source,producers)>=destinationStage)
                    retained=Math.max(retained,sourceTargets.computeIfAbsent(source.id,ignored->targets(source)).getOrDefault(item,0));
                int available=stock-retained;
                if(available<=0)continue;
                int unit=foods.get(item).wholesalePrice();
                int qty=Math.min(Math.min(16,available),Math.min(need.getValue()-have-incoming,intakeSpace));
                qty=(int)Math.min(qty,destination.balance/unit);
                long cost=(long)qty*unit;
                if(qty<1||source.balance>MAX_BALANCE-cost)continue;
                if(!gate.workAllowed(view(source)))continue;
                Employment driver=source.workers.stream().filter(e->e.role==WorkerRole.DRIVER&&paid(e)
                        &&shipments.values().stream().noneMatch(s->e.id.equals(s.courier))
                        &&gate.canDispatchLocal(new WorkerView(e.id,source.id,e.role,e.start,e.end,true))
                        &&gate.canWork(new WorkerView(e.id,source.id,e.role,e.start,e.end,true))).findFirst().orElse(null);
                if(driver==null)continue;
                remove(source.stock,item,qty);destination.balance-=cost;
                Shipment s=new Shipment();s.id="shipment:"+(++shipmentSequence);s.from=source.id;s.to=destination.id;s.courier=driver.id;
                s.item=item;s.quantity=qty;s.escrow=cost;s.travelTicks=Math.max(100,(long)(source.position.distance(destination.position)*10));s.dueAt=now;
                shipments.put(s.id,s);Citizen courier=citizens.get(driver.id);courier.activity=Activity.DELIVERING;courier.targetBusiness=source.id;
                return;
            }
        }
    }
    private void advanceShipment(Shipment s,WorkGate gate){
        if(s==null||!itemAvailable(s.item))return;
        if(s.citySupply!=null){advanceCitySupply(s,gate);return;}
        if(s.status==ShipmentStatus.WAITING_FOR_PICKUP){
            if(gate.requiresPhysicalDelivery(view(s))&&!gate.pickupAllowed(view(s)))return;
            s.status=ShipmentStatus.IN_TRANSIT;s.dueAt=safeTime(now,s.travelTicks);
            Citizen courier=citizens.get(s.courier);if(courier!=null)courier.targetBusiness=s.to;
        }
        if(now<s.dueAt)return;
        Business source=businesses.get(s.from),destination=businesses.get(s.to);
        if(source==null||destination==null)throw new IllegalStateException("Shipment lost its registered owner");
        ShipmentView view=view(s);
        if(gate.requiresPhysicalDelivery(view)&&!gate.deliveryArrived(view)){s.status=ShipmentStatus.WAITING_FOR_ARRIVAL;return;}
        if(freeSpace(destination)<s.quantity||source.balance>MAX_BALANCE-s.escrow){s.status=ShipmentStatus.WAITING_FOR_SPACE;return;}
        add(destination.stock,s.item,s.quantity);source.balance+=s.escrow;shipments.remove(s.id);deliveryCount++;
        Citizen courier=citizens.get(s.courier);if(courier!=null){courier.activity=Activity.IDLE;courier.targetBusiness=source.id;}
    }
    private void advanceCitySupply(Shipment s,WorkGate gate){
        if(s.regional!=null)return;
        if(s.status==ShipmentStatus.WAITING_FOR_CITY_RECEIPT)return;
        Citizen courier=citizens.get(s.courier);
        if(courier==null||!courier.available)return;
        if(s.status==ShipmentStatus.WAITING_FOR_PICKUP){
            if(now>Long.MAX_VALUE-s.travelTicks||!gate.cityPickupAllowed(s.citySupply,view(s)))return;
            s.status=ShipmentStatus.IN_TRANSIT;s.dueAt=safeTime(now,s.travelTicks);
            // City targets are not FoodEconomy business IDs.
            courier.targetBusiness=null;courier.activity=Activity.DELIVERING;
        }
        // A physical courier may navigate during the travel interval, not
        // only after the timer expires. Receipt readiness still needs BOTH
        // the original minimum travel clock and actual final arrival.
        boolean arrived=gate.cityDeliveryArrived(s.citySupply,view(s));
        if(now<s.dueAt)return;
        if(!arrived){s.status=ShipmentStatus.WAITING_FOR_ARRIVAL;return;}
        s.status=ShipmentStatus.WAITING_FOR_CITY_RECEIPT;
    }
    private void advanceCitizen(Citizen c,WorkGate gate){
        if(c==null||c.kind==CitizenKind.PLAYER||!c.available||now<c.nextRoutine)return;
        c.nextRoutine=safeTime(now,100);
        if(now>=c.nextHunger){c.hunger=Math.max(0,c.hunger-(c.rationUntil>now?1:2));c.nextHunger=safeTime(now,mealInterval);}
        if(c.activity==Activity.DELIVERING||orders.values().stream().anyMatch(o->o.customer.equals(c.id)))return;
        if(c.hunger>16){
            Business employer=c.employer==null?null:businesses.get(c.employer);
            boolean working=employer!=null&&employer.workers.stream().anyMatch(worker->worker.id.equals(c.id)&&paid(worker));
            c.activity=working?Activity.WORKING:Activity.IDLE;c.targetBusiness=null;return;
        }
        String meal=c.pantry.keySet().stream().filter(id->itemAvailable(id)&&foods.get(id).edible()
                        &&total(c.pantry)-1+total(consumptionRemainders.getOrDefault(id,Map.of()))<=4096)
                .max(Comparator.comparingInt(id->foods.get(id).nutrition())).orElse(null);
        if(meal!=null&&gate.citizenCanEat(c.id)){remove(c.pantry,meal,1);eat(c,meal);return;}
        List<Business> options=businesses.values().stream().filter(b->b.open&&!b.menu.isEmpty()
                &&(b.kind!=BusinessKind.GUILD_CAFETERIA||c.guildMember)
                &&b.position.dimension.equals(c.position.dimension))
                .sorted(Comparator.comparingDouble((Business b)->c.position.distance(b.position)).thenComparing(b->b.id)).toList();
        for(Business b:options){
            String item=b.menu.keySet().stream().filter(id->itemAvailable(id)&&foods.get(id).edible()&&count(b.stock,id)>0&&b.menu.get(id)<=c.balance)
                    .min(Comparator.<String>comparingDouble(id->(double)b.menu.get(id)/Math.max(1,foods.get(id).nutrition())).thenComparing(id->id)).orElse(null);
            if(item==null)continue;
            c.targetBusiness=b.id;c.activity=Activity.SHOPPING;
            if(!gate.customerPresent(c.id,b.id))return;
            boolean dine=b.kind.restaurant()&&freeTable(b)>=0;
            Receipt result=purchase(nextTransactionId(c.id),c.id,b.id,item,1,dine,gate);
            if(result.success())return;
        }
    }
    private void advanceOrder(Order order,WorkGate gate){
        if(order==null||now<order.readyAt||!itemAvailable(order.item))return;
        Business b=businesses.get(order.business);Citizen c=citizens.get(order.customer);
        if(b==null||c==null)throw new IllegalStateException("Order lost its owner");
        order.status=OrderStatus.READY;
        if(!c.available&&c.kind!=CitizenKind.PLAYER){cancelOrder(order.id);return;}
        if(!b.open||!hasPaidWorker(b,WorkerRole.SERVER,gate)||!gate.workAllowed(view(b))
                ||!gate.customerPresent(c.id,b.id)||!gate.citizenCanEat(c.id)||b.balance>MAX_BALANCE-order.escrow)return;
        // Player table orders are delivered to their owned pantry; only actual native consumption applies player benefits.
        if(c.kind==CitizenKind.PLAYER){if(total(c.pantry)>=4096)return;add(c.pantry,order.item,1);}
        else {if(total(c.pantry)+total(consumptionRemainders.getOrDefault(order.item,Map.of()))>4096)return;eat(c,order.item);}
        b.balance+=order.escrow;orders.remove(order.id);c.targetBusiness=null;c.activity=Activity.IDLE;
    }
    public boolean cancelOrder(String id){
        Order o=orders.get(id);if(o==null)return false;Citizen c=requireCitizen(o.customer);Business b=requireBusiness(o.business);
        if(c.balance>MAX_BALANCE-o.escrow||freeSpace(b)<1)return false;
        c.balance+=o.escrow;add(b.stock,o.item,1);orders.remove(id);c.activity=Activity.IDLE;c.targetBusiness=null;return true;
    }
    private void eat(Citizen c,String item){
        c.hunger=Math.min(20,c.hunger+foods.get(item).nutrition());c.meals++;c.lastMeal=item;mealCount++;c.activity=Activity.EATING;c.targetBusiness=null;
        if(item.equals("huntersgates:dungeon_ration")||item.equals("huntersgates:pre_raid_feast"))c.rationUntil=safeTime(now,6000);
        consumptionRemainders.getOrDefault(item,Map.of()).forEach((container,count)->add(c.pantry,container,count));
    }

    private Map<String,Integer> targets(Business b){
        var result=new LinkedHashMap<String,Integer>();
        // A large optional cuisine catalog does not order thousands of distinct ingredients at once.
        // Baseline staples remain stocked; the additional menu and ingredient selection rotates daily.
        for(String input:inputsFor(b).stream().filter(id->id.startsWith("minecraft:")).sorted().limit(24).toList())result.put(input,12);
        inputsFor(b).stream().filter(id->!id.startsWith("minecraft:")&&itemAvailable(id))
                .filter(id->businesses.values().stream().anyMatch(source->source!=b&&count(source.stock,id)>4))
                .sorted().limit(24).forEach(id->result.put(id,12));
        rotatedTargets(result,inputsFor(b).stream().filter(id->!id.startsWith("minecraft:")).sorted().toList(),12,8);
        FoodCatalog.menus(b.kind).keySet().stream().sorted().forEach(id->result.put(id,16));
        rotatedTargets(result,b.menu.keySet().stream().filter(id->!FoodCatalog.menus(b.kind).containsKey(id)).sorted().toList(),12,8);
        if(b.kind==BusinessKind.WAREHOUSE||b.kind==BusinessKind.AGRICULTURAL_CENTER)
            rotatedTargets(result,foods.values().stream().filter(f->f.edible()&&!f.safeMonsterIngredient())
                    .map(FoodCatalog.Food::id).sorted().toList(),24,16);
        for(String item:List.of("minecraft:paper","minecraft:book","minecraft:stick")){
            boolean supplied=itemAvailable(item)&&recipes.values().stream().anyMatch(r->recipeAvailable(r)
                    &&r.outputs().getOrDefault(item,0)>r.inputs().getOrDefault(item,0));
            if(supplied&&(b.kind==BusinessKind.WAREHOUSE||b.kind==BusinessKind.AGRICULTURAL_CENTER))result.put(item,16);
            if(supplied&&b.kind==BusinessKind.FOOD_FACTORY)recipes.values().stream()
                    .filter(r->r.businesses().contains(BusinessKind.FOOD_FACTORY)&&recipeAvailable(r)
                        &&r.outputs().getOrDefault(item,0)>r.inputs().getOrDefault(item,0))
                    .forEach(r->r.inputs().keySet().forEach(input->result.put(input,12)));
        }
        return result;
    }
    private void rotatedTargets(Map<String,Integer> targets,List<String> choices,int count,int quantity){
        if(choices.isEmpty())return;
        int start=(int)Math.floorMod(now/24000,choices.size());
        for(int i=0;i<Math.min(count,choices.size());i++)targets.putIfAbsent(choices.get((start+i)%choices.size()),quantity);
    }
    private Set<String> inputsFor(Business b){
        var result=new LinkedHashSet<String>();recipes.values().stream().filter(r->r.businesses().contains(b.kind))
                .forEach(r->result.addAll(r.inputs().keySet()));return result;
    }
    private int reserve(Business b,String item){
        if(inputsFor(b).contains(item))return item.endsWith("seeds")?2:4;
        if(b.menu.containsKey(item))return 4;
        return 0;
    }
    /** Classify the current target goods once per planning visit, never once per supplier or recipe attempt. */
    private Map<String,Set<BusinessKind>> netProducerKinds(Set<String> items){
        var result=new LinkedHashMap<String,Set<BusinessKind>>();
        for(var recipe:recipes.values()){
            if(!recipeAvailable(recipe))continue;
            for(var output:recipe.outputs().entrySet())
                if(items.contains(output.getKey())&&output.getValue()>recipe.inputs().getOrDefault(output.getKey(),0))
                    result.computeIfAbsent(output.getKey(),ignored->new LinkedHashSet<>()).addAll(recipe.businesses());
        }
        return result;
    }
    /** Recipe capability is stable across temporary staffing or ingredient shortages. */
    private static int supplyStage(Business business,Set<BusinessKind> producers){
        if(producers.contains(business.kind))return 0;
        return business.kind==BusinessKind.WAREHOUSE||business.kind==BusinessKind.AGRICULTURAL_CENTER?1:2;
    }
    private int freeTable(Business b){
        for(int i=0;i<b.tables;i++){int seat=i;if(orders.values().stream().noneMatch(o->o.business.equals(b.id)&&o.table==seat))return i;}return -1;
    }
    private boolean inShift(Employment e){
        int hour=(int)(Math.floorMod(now+6000,24000)/1000);
        return e.start==e.end||e.start<e.end&&hour>=e.start&&hour<e.end||e.start>e.end&&(hour>=e.start||hour<e.end);
    }
    private boolean paid(Employment e){Citizen c=citizens.get(e.id);return c!=null&&c.available&&inShift(e)&&now<e.paidUntil;}
    private boolean hasPaidWorker(Business b,WorkerRole role,WorkGate gate){return b.workers.stream().anyMatch(e->e.role==role&&paid(e)
            &&gate.canWork(new WorkerView(e.id,b.id,e.role,e.start,e.end,true)));}
    private int freeSpace(Business b){return b.capacity-total(b.stock)-b.jobs.values().stream().mapToInt(j->total(j.outputs)).sum();}
    /** Only new automatic reservations share this budget; original cargo still settles into actual free space. */
    private long planningSpace(Business b){
        return (long)freeSpace(b)-shipments.values().stream().filter(s->s.citySupply==null&&s.to.equals(b.id))
                .mapToLong(s->s.quantity).sum();
    }
    private BusinessView view(Business b){return new BusinessView(b.id,b.kind,b.name,b.position,b.balance,b.capacity,Map.copyOf(b.stock),
            b.workers.stream().map(e->new WorkerView(e.id,b.id,e.role,e.start,e.end,paid(e))).toList(),Map.copyOf(b.menu),b.tables,b.population,b.jobs.size(),b.open);}
    private CitizenView view(Citizen c){return new CitizenView(c.id,c.name,c.kind,c.position,c.balance,Map.copyOf(c.pantry),c.hunger,c.activity,c.targetBusiness,c.employer,c.meals,c.lastMeal,c.available,c.guildMember,c.rationUntil);}
    private ShipmentView view(Shipment s){return new ShipmentView(s.id,s.from,s.to,s.courier,s.item,s.quantity,s.dueAt,s.status,s.escrow,requireBusiness(s.from).position,s.citySupply==null?requireBusiness(s.to).position:s.citySupply.position());}
    private OrderView view(Order o){return new OrderView(o.id,o.customer,o.business,o.item,o.table,o.readyAt,o.status,o.escrow);}

    /** Finite commissioning package, exactly once for a named district. No player owns or subsidizes it. */
    public boolean bootstrap(String district,Position anchor){
        checkLabel(district,80);Objects.requireNonNull(anchor);
        if(districts.contains(district))return false;
        int peopleNeeded=16;
        for(BusinessKind kind:BusinessKind.values())peopleNeeded+=roles(kind).size()*2;
        if(businesses.size()+BusinessKind.values().length>MAX_BUSINESSES||citizens.size()+peopleNeeded>MAX_CITIZENS)throw new IllegalStateException("District capacity reached");
        int probe=0;
        for(BusinessKind kind:BusinessKind.values()){
            String id=businessId(district,kind);
            if(businesses.containsKey(id))throw new IllegalStateException("District business identity already belongs to another commissioning");
            new Position(anchor.dimension,Math.addExact(anchor.x,(probe%5)*24),anchor.y,Math.addExact(anchor.z,(probe/5)*24));probe++;
            for(WorkerRole role:roles(kind))for(String suffix:List.of("",":night")){
                UUID identity=UUID.nameUUIDFromBytes((id+":"+role+suffix).getBytes(StandardCharsets.UTF_8));
                if(citizens.containsKey(identity))throw new IllegalStateException("District employee identity already exists");
            }
        }
        for(int i=0;i<16;i++){
            UUID identity=UUID.nameUUIDFromBytes((district+":resident:"+i).getBytes(StandardCharsets.UTF_8));
            if(citizens.containsKey(identity))throw new IllegalStateException("District resident identity already exists");
            new Position(anchor.dimension,Math.addExact(anchor.x,-12+(i%4)*4),anchor.y,Math.addExact(anchor.z,-12+(i/4)*4));
        }
        districts.add(district);int index=0;
        for(BusinessKind kind:BusinessKind.values()){
            String id=businessId(district,kind);Position pos=new Position(anchor.dimension,anchor.x+(index%5)*24,anchor.y,anchor.z+(index/5)*24);index++;
            addBusiness(id,kind,title(kind),pos,3000,2048,kind.restaurant()?4:0);
            Business b=requireBusiness(id);b.population=kind==BusinessKind.LIVESTOCK?8:kind==BusinessKind.FISHERY?16:0;
            for(WorkerRole role:roles(kind)){
                UUID worker=UUID.nameUUIDFromBytes((id+":"+role).getBytes(StandardCharsets.UTF_8));
                addCitizen(worker,title(role)+" · "+title(kind),kind==BusinessKind.GUILD_CAFETERIA?CitizenKind.GUILD_MEMBER:CitizenKind.CIVILIAN,pos,80);
                // Two complementary shifts are modeled by separate workers, not a permanently awake person.
                assignWorker(worker,id,role,6,18);
                UUID night=UUID.nameUUIDFromBytes((id+":"+role+":night").getBytes(StandardCharsets.UTF_8));
                addCitizen(night,"Evening "+title(role)+" · "+title(kind),kind==BusinessKind.GUILD_CAFETERIA?CitizenKind.GUILD_MEMBER:CitizenKind.CIVILIAN,pos,80);
                assignWorker(night,id,role,18,6);
            }
            seed(b);
        }
        for(int i=0;i<16;i++){
            UUID person=UUID.nameUUIDFromBytes((district+":resident:"+i).getBytes(StandardCharsets.UTF_8));
            addCitizen(person,i%4==0?"Hunter "+(i+1):i%4==1?"Guild member "+(i+1):"Resident "+(i+1),
                    i%4==0?CitizenKind.HUNTER:i%4==1?CitizenKind.GUILD_MEMBER:CitizenKind.CIVILIAN,
                    new Position(anchor.dimension,anchor.x-12+(i%4)*4,anchor.y,anchor.z-12+(i/4)*4),120);
        }
        return true;
    }
    private static Set<WorkerRole> roles(BusinessKind kind){
        var roles=new LinkedHashSet<WorkerRole>();
        switch(kind){
            case FARM,GREENHOUSE,AGRICULTURAL_CENTER -> roles.add(WorkerRole.FARMER);
            case LIVESTOCK -> roles.add(WorkerRole.RANCHER);
            case FISHERY -> roles.add(WorkerRole.FISHER);
            case FOOD_FACTORY -> {roles.add(WorkerRole.PROCESSOR);roles.add(WorkerRole.CHEF);}
            case WAREHOUSE -> roles.add(WorkerRole.WAREHOUSE);
            default -> {if(kind.restaurant()||kind==BusinessKind.BAKERY)roles.add(WorkerRole.CHEF);roles.add(WorkerRole.CLERK);}
        }
        if(kind.restaurant())roles.add(WorkerRole.SERVER);roles.add(WorkerRole.DRIVER);return roles;
    }
    private void seed(Business b){
        switch(b.kind){
            case FARM,AGRICULTURAL_CENTER -> stock(b,"wheat_seeds",24,"carrot",12,"potato",12,"pumpkin_seeds",12);
            case GREENHOUSE -> stock(b,"beetroot_seeds",24,"sugar_cane",12,"cocoa_beans",12,"huntersgates:coffee_beans",8);
            case LIVESTOCK -> stock(b,"wheat",24,"wheat_seeds",24,"carrot",24,"bucket",8);
            case FISHERY -> stock(b,"kelp",24,"bucket",8);
            case FOOD_FACTORY -> stock(b,"wheat",24,"sugar_cane",12,"beef",12,"cod",12,"potato",12,"bowl",12,"glass_bottle",24,"bucket",8);
            case WAREHOUSE -> stock(b,"wheat",24,"bread",24,"carrot",16,"beef",16,"cod",16,"bowl",16,"bucket",16,"glass_bottle",24);
            case BAKERY -> stock(b,"wheat",24,"cocoa_beans",12,"bread",12,"cookie",12);
            default -> {
                if(b.kind.restaurant())stock(b,"beef",8,"cod",8,"salmon",8,"potato",8,"beetroot",8,"bowl",8,"egg",8);
                // Optional mod foods must be made from their discovered inputs; commissioning never fabricates their menus.
                for(String item:FoodCatalog.menus(b.kind).keySet().stream().sorted().toList())
                    if(!item.startsWith("huntersgates:")){int amount=Math.min(8,freeSpace(b));if(amount>0&&!importStock(b.id,item,amount))throw new IllegalStateException("Commissioning inventory overflow");}
            }
        }
    }
    private void stock(Business b,Object...pairs){FoodCatalog.quantities(pairs).forEach((id,qty)->{if(!importStock(b.id,id,qty))throw new IllegalStateException("Commissioning inventory overflow");});}
    private static String title(Enum<?> value){String text=value.name().toLowerCase(java.util.Locale.ROOT).replace('_',' ');return Character.toUpperCase(text.charAt(0))+text.substring(1);}

    public long totalMoney(){
        long result=0;
        for(Business b:businesses.values())result=Math.addExact(result,b.balance);
        for(Citizen c:citizens.values())result=Math.addExact(result,c.balance);
        for(Shipment s:shipments.values())result=Math.addExact(result,s.escrow);
        for(Order o:orders.values())result=Math.addExact(result,o.escrow);
        return result;
    }
    public long totalCommodity(String item){
        requireFood(item);long result=0;
        for(Business b:businesses.values())result+=count(b.stock,item);
        for(Citizen c:citizens.values())result+=count(c.pantry,item);
        for(Shipment s:shipments.values())if(s.item.equals(item))result+=s.quantity;
        for(Order o:orders.values())if(o.item.equals(item))result++;
        return result;
    }
    public JsonObject toJson(){
        var json=GSON.toJsonTree(this).getAsJsonObject();
        if(citySupplyAcknowledgements.isEmpty())json.remove("citySupplyAcknowledgements");
        if(schema==SCHEMA)for(String field:List.of("cityGoodsAcknowledgements","citySupplyReturns","regionalRoutes","regionalTerminals"))json.remove(field);
        return json;
    }
    public static FoodEconomy fromJson(JsonObject json){
        if(json==null||!json.has("schema")||!json.get("schema").isJsonPrimitive()
                ||!Set.of(Integer.toString(SCHEMA),Integer.toString(REGIONAL_SCHEMA)).contains(json.get("schema").getAsString()))
            throw new IllegalArgumentException("Unsupported or incomplete food save");
        for(String required:List.of("now","mealInterval","cursor","shipmentSequence","orderSequence","productionCount",
                "deliveryCount","purchaseCount","mealCount","districts","foods","recipes","menuOverrides",
                "consumptionRemainders","unavailableNamespaces","businesses","citizens","shipments","orders"))
            if(!json.has(required)||json.get(required).isJsonNull())throw new IllegalArgumentException("Missing food save field: "+required);
        for(String field:List.of("cityGoodsAcknowledgements","citySupplyReturns","regionalRoutes","regionalTerminals")){
            if(json.get("schema").getAsInt()==SCHEMA&&json.has(field)
                    ||json.get("schema").getAsInt()==REGIONAL_SCHEMA&&(!json.has(field)||!json.get(field).isJsonObject()))
                throw new IllegalArgumentException("Missing or ambiguous regional custody: "+field);
        }
        if(json.get("schema").getAsInt()==SCHEMA&&json.get("shipments").isJsonObject())
            for(var row:json.getAsJsonObject("shipments").entrySet())
                if(row.getValue().isJsonObject()&&row.getValue().getAsJsonObject().has("regional"))
                    throw new IllegalArgumentException("Regional custody in legacy food schema");
        if(json.has("citySupplyAcknowledgements")&&!json.get("citySupplyAcknowledgements").isJsonObject())
            throw new IllegalArgumentException("Invalid city supply acknowledgement map");
        if(!json.get("citizens").isJsonObject())throw new IllegalArgumentException("Invalid citizen save map");
        for(var row:json.getAsJsonObject("citizens").entrySet()){
            if(!row.getValue().isJsonObject())throw new IllegalArgumentException("Invalid citizen save row");
            var citizen=row.getValue().getAsJsonObject();
            for(String key:List.of("id","balance","nonce","pantry","nextHunger","nextRoutine","hunger","meals","guildMember","rationUntil"))
                if(!citizen.has(key)||citizen.get(key).isJsonNull())throw new IllegalArgumentException("Missing citizen custody field: "+key);
        }
        try{FoodEconomy value=GSON.fromJson(json,FoodEconomy.class);value.validate();return value;}
        catch(RuntimeException invalid){throw new IllegalArgumentException("Invalid food save; original state must be retained",invalid);}
    }
    public void validate(){
        if(schema!=SCHEMA&&schema!=REGIONAL_SCHEMA||now<0||mealInterval<200||mealInterval>240_000||cursor<0||shipmentSequence<0||orderSequence<0
                ||productionCount<0||deliveryCount<0||purchaseCount<0||mealCount<0||districts==null||districts.size()>MAX_BUSINESSES
                ||foods==null||foods.size()>2048||recipes==null||recipes.size()>4096||menuOverrides==null||businesses==null
                ||businesses.size()>MAX_BUSINESSES||citizens==null||citizens.size()>MAX_CITIZENS||shipments==null||shipments.size()>MAX_SHIPMENTS
                ||orders==null||orders.size()>MAX_ORDERS||citySupplyAcknowledgements==null
                ||citySupplyAcknowledgements.size()>MAX_CITY_SUPPLY_DESTINATIONS
                ||cityGoodsAcknowledgements==null||cityGoodsAcknowledgements.size()>MAX_BUSINESSES
                ||citySupplyReturns==null||citySupplyReturns.size()>MAX_CITY_SUPPLY_DESTINATIONS
                ||regionalRoutes==null||regionalRoutes.size()>MAX_CITY_SUPPLY_DESTINATIONS
                ||regionalTerminals==null||regionalTerminals.size()>MAX_CITY_SUPPLY_DESTINATIONS
                ||consumptionRemainders==null||consumptionRemainders.size()>2048
                ||unavailableNamespaces==null||unavailableNamespaces.size()>512)throw new IllegalArgumentException("Invalid food save bounds");
        for(String namespace:unavailableNamespaces)if(namespace==null||!namespace.matches("[a-z0-9_.-]{1,100}")
                ||namespace.equals("minecraft")||namespace.equals("huntersgates"))throw new IllegalArgumentException("Invalid unavailable namespace");
        for(var entry:foods.entrySet()){if(entry.getValue()==null||!entry.getKey().equals(entry.getValue().id()))throw new IllegalArgumentException("Invalid food identity");}
        for(var entry:recipes.entrySet()){
            FoodCatalog.Recipe r=entry.getValue();if(r==null||!entry.getKey().equals(r.id()))throw new IllegalArgumentException("Invalid recipe identity");
            r.inputs().keySet().forEach(this::requireFood);r.outputs().keySet().forEach(this::requireFood);
        }
        for(var remainder:consumptionRemainders.entrySet()){requireFood(remainder.getKey());validateStock(remainder.getValue(),8);}
        var assigned=new LinkedHashSet<UUID>();
        for(var entry:businesses.entrySet()){
            Business b=entry.getValue();if(b==null||!entry.getKey().equals(b.id)||b.kind==null||b.position==null||b.capacity<1||b.capacity>1_000_000
                    ||b.tables<0||b.tables>64||b.population<0||b.population>32||b.nextWork<0||b.workers==null||b.workers.size()>32
                    ||b.jobs==null||b.jobs.size()>2)throw new IllegalArgumentException("Invalid business");
            checkLabel(b.id,160);checkLabel(b.name,120);checkBalance(b.balance);validateStock(b.stock,b.capacity);validateStock(b.menu,Integer.MAX_VALUE);
            if(freeSpace(b)<0)throw new IllegalArgumentException("Overcommitted inventory");
            for(Employment e:b.workers){
                Citizen c=citizens.get(e.id);
                if(e.role==null||e.start<0||e.start>23||e.end<0||e.end>23||e.paidUntil<0||c==null
                        ||c.kind==CitizenKind.PLAYER||!b.id.equals(c.employer)||!assigned.add(e.id))throw new IllegalArgumentException("Invalid employee");
            }
            for(var jobEntry:b.jobs.entrySet()){
                Job j=jobEntry.getValue();FoodCatalog.Recipe r=recipes.get(j.recipe);
                if(r==null||!jobEntry.getKey().equals(j.recipe)||j.readyAt<0||!r.outputs().equals(j.outputs)
                        ||r.populationDelta()!=j.populationDelta||!r.businesses().contains(b.kind))throw new IllegalArgumentException("Invalid production reservation");
            }
        }
        for(var entry:citizens.entrySet()){
            Citizen c=entry.getValue();if(c==null||!entry.getKey().equals(c.id)||c.kind==null||c.position==null||c.activity==null
                    ||c.hunger<0||c.hunger>20||c.meals<0||c.nonce<0||c.nextRoutine<0||c.nextHunger<0||c.rationUntil<0||c.rationUntil>safeTime(now,6000)
                    ||c.employer!=null&&!assigned.contains(c.id)||c.targetBusiness!=null&&!businesses.containsKey(c.targetBusiness))throw new IllegalArgumentException("Invalid citizen");
            checkLabel(c.name,120);checkBalance(c.balance);validateStock(c.pantry,4096);
        }
        var acknowledgedSequences=new LinkedHashSet<Long>();
        for(var entry:citySupplyAcknowledgements.entrySet()){
            var receipt=entry.getValue();
            if(receipt==null||!cityFood(receipt.commodity())||!entry.getKey().equals(receipt.destination())||businesses.containsKey(receipt.destination())
                    ||!acknowledgedSequences.add(receipt.sequence())||receipt.sequence()>shipmentSequence
                    ||shipments.containsKey(receipt.shipmentId())||!citySupplier(businesses.get(receipt.source()))
                    ||!businesses.get(receipt.source()).position.dimension().equals(receipt.position().dimension())
                    ||receipt.payment()!=(long)requireFood(receipt.commodity()).wholesalePrice()*receipt.quantity())
                throw new IllegalArgumentException("Invalid paid city supply acknowledgement");
        }
        for(var entry:cityGoodsAcknowledgements.entrySet()){
            var receipt=entry.getValue();
            if(receipt==null||cityFood(receipt.commodity())||!entry.getKey().equals(receipt.source())
                    ||!acknowledgedSequences.add(receipt.sequence())||!validExternalReceipt(receipt))
                throw new IllegalArgumentException("Invalid paid finite-goods acknowledgement");
        }
        if((long)citySupplyAcknowledgements.size()+cityGoodsAcknowledgements.size()>deliveryCount)
            throw new IllegalArgumentException("Missing completed delivery count");
        for(var entry:citySupplyReturns.entrySet()){
            var receipt=entry.getValue();
            if(receipt==null||!entry.getKey().equals(receipt.destination())||!validExternalReceipt(receipt)
                    ||!acknowledgedSequences.add(receipt.sequence()))throw new IllegalArgumentException("Invalid original cargo return");
        }
        for(var entry:regionalRoutes.entrySet()){
            var route=entry.getValue();
            if(route==null||!entry.getKey().equals(route.key())||!citySupplier(businesses.get(route.supplier()))||!cityRetailId(route.destination()))
                throw new IllegalArgumentException("Invalid regional route binding");
        }
        var regionalReceivers=new LinkedHashSet<UUID>();
        for(var entry:regionalTerminals.entrySet()){
            var terminal=entry.getValue();
            if(terminal==null||entry.getKey()!=terminal.manifest().sequence()||!validExternalReceipt(terminal.manifest())
                    ||!terminal.ready()&&!citySupplyReturnEvidence(terminal.manifest())
                    ||terminal.ready()&&!terminal.manifest().equals(acknowledgement(terminal.manifest())))
                throw new IllegalArgumentException("Invalid original terminal custody");
            validateRegional(terminal,regionalReceivers);
        }
        if(schema==SCHEMA&&(!cityGoodsAcknowledgements.isEmpty()||!citySupplyReturns.isEmpty()||!regionalRoutes.isEmpty()||!regionalTerminals.isEmpty()))
            throw new IllegalArgumentException("Regional custody requires current schema");
        var drivers=new LinkedHashSet<UUID>();
        var cityDestinations=new LinkedHashSet<String>();var goodsSources=new LinkedHashSet<String>();
        for(var entry:shipments.entrySet()){
            Shipment s=entry.getValue();
            if(s==null||!entry.getKey().equals(s.id)||!businesses.containsKey(s.from)||s.from.equals(s.to)
                    ||!citizens.containsKey(s.courier)||!drivers.add(s.courier)||s.status==null||s.quantity<1||s.quantity>64||s.dueAt<0
                    ||s.travelTicks<100||s.travelTicks>1_000_000_000L||!s.from.equals(citizens.get(s.courier).employer))throw new IllegalArgumentException("Invalid shipment");
            var food=requireFood(s.item);
            if(s.citySupply==null){
                if(!businesses.containsKey(s.to)||s.escrow<1||s.escrow>MAX_BALANCE||s.status==ShipmentStatus.WAITING_FOR_CITY_RECEIPT)
                    throw new IllegalArgumentException("Invalid internal shipment");
            }else{
                var manifest=s.citySupply;var source=businesses.get(s.from);
                var acknowledged=acknowledgement(manifest);
                if(!citySupplier(source)||businesses.containsKey(s.to)||!cityDestinations.add(s.to)
                        ||!cityFood(s.item)&&(!goodsSources.add(s.from)||schema==SCHEMA)
                        ||acknowledged!=null&&acknowledged.sequence()>=manifest.sequence()
                        ||!manifest.shipmentId().equals(s.id)||!manifest.source().equals(s.from)||!manifest.destination().equals(s.to)
                        ||!manifest.commodity().equals(s.item)||manifest.quantity()!=s.quantity||s.escrow!=0
                        ||manifest.payment()!=(long)food.wholesalePrice()*s.quantity||!source.position.dimension().equals(manifest.position().dimension())
                        ||s.travelTicks!=Math.max(100,(long)(source.position.distance(manifest.position())*10))
                        ||s.status==ShipmentStatus.WAITING_FOR_SPACE
                        ||s.status==ShipmentStatus.WAITING_FOR_CITY_RECEIPT&&s.dueAt>now)
                    throw new IllegalArgumentException("Invalid external city shipment");
            }
            if(s.regional!=null){
                if(schema==SCHEMA||!s.regional.manifest().equals(s.citySupply)||!s.regional.driver().equals(s.courier)
                        ||s.regional.ready()!=(s.status==ShipmentStatus.WAITING_FOR_CITY_RECEIPT))
                    throw new IllegalArgumentException("Invalid attached regional shipment");
                validateRegional(s.regional,regionalReceivers);
            }
            if(!validGeneratedId(s.id,"shipment:",shipmentSequence))throw new IllegalArgumentException("Shipment counter would reuse an owned ID");
            if(businesses.get(s.from).workers.stream().noneMatch(e->e.id.equals(s.courier)&&e.role==WorkerRole.DRIVER))throw new IllegalArgumentException("Shipment has no driver");
        }
        if(citySupplyDestinations()>MAX_CITY_SUPPLY_DESTINATIONS)throw new IllegalArgumentException("Too many city supply destinations");
        var seats=new LinkedHashSet<String>();var diners=new LinkedHashSet<UUID>();
        for(var entry:orders.entrySet()){
            Order o=entry.getValue();Business b=o==null?null:businesses.get(o.business);
            if(o==null||!entry.getKey().equals(o.id)||b==null||!citizens.containsKey(o.customer)||o.status==null||o.readyAt<0||o.escrow<1
                    ||o.escrow>MAX_BALANCE||o.table<0||o.table>=b.tables||!seats.add(o.business+":"+o.table)||!diners.add(o.customer))throw new IllegalArgumentException("Invalid order");
            requireFood(o.item);
            if(!validGeneratedId(o.id,"order:",orderSequence))throw new IllegalArgumentException("Order counter would reuse an owned ID");
        }
        totalMoney();
    }
    private boolean validExternalReceipt(CitySupplyManifest receipt){
        return receipt.sequence()<=shipmentSequence&&!shipments.containsKey(receipt.shipmentId())
                &&!businesses.containsKey(receipt.destination())&&citySupplier(businesses.get(receipt.source()))
                &&businesses.get(receipt.source()).position.dimension().equals(receipt.position().dimension())
                &&receipt.payment()==(long)requireFood(receipt.commodity()).wholesalePrice()*receipt.quantity();
    }
    private void validateRegional(RegionalShipment shipment,Set<UUID> receivers){
        if(!shipment.route().equals(regionalRoutes.get(shipment.route().key()))||!receivers.add(shipment.receiver())
                ||!citizens.containsKey(shipment.driver())||businesses.get(shipment.manifest().source()).workers.stream()
                    .noneMatch(e->e.id.equals(shipment.driver())&&e.role==WorkerRole.DRIVER))
            throw new IllegalArgumentException("Invalid regional employee or route custody");
    }
    private void validateStock(Map<String,Integer> stock,int capacity){
        if(stock==null||stock.size()>2048)throw new IllegalArgumentException("Invalid stock");
        stock.forEach((id,qty)->{requireFood(id);if(qty==null||qty<1||qty>1_000_000)throw new IllegalArgumentException("Invalid stock quantity");});
        if(total(stock)>capacity)throw new IllegalArgumentException("Inventory capacity exceeded");
    }
    private FoodCatalog.Food requireFood(String id){FoodCatalog.Food f=foods.get(id);if(f==null)throw new IllegalArgumentException("Unknown food: "+id);return f;}
    private Business requireBusiness(String id){Business b=businesses.get(id);if(b==null)throw new IllegalArgumentException("Unknown business");return b;}
    private Citizen requireCitizen(UUID id){Citizen c=citizens.get(id);if(c==null)throw new IllegalArgumentException("Unknown citizen");return c;}
    private void requireQuantity(String item,int quantity){requireFood(item);if(quantity<1||quantity>1_000_000)throw new IllegalArgumentException("Invalid quantity");}
    private static int count(Map<String,Integer> stock,String item){return stock.getOrDefault(item,0);}
    private static int total(Map<String,Integer> stock){int total=0;for(int quantity:stock.values())total=Math.addExact(total,quantity);return total;}
    private static void add(Map<String,Integer> stock,String item,int quantity){stock.put(item,Math.addExact(count(stock,item),quantity));}
    private static void remove(Map<String,Integer> stock,String item,int quantity){int left=count(stock,item)-quantity;if(left<0)throw new IllegalStateException("Stock underflow");if(left==0)stock.remove(item);else stock.put(item,left);}
    private static void checkBalance(long balance){if(balance<0||balance>MAX_BALANCE)throw new IllegalArgumentException("Invalid balance");}
    private static void checkLabel(String value,int max){if(value==null||value.isBlank()||value.length()>max)throw new IllegalArgumentException("Invalid label");}
    private static long safeTime(long now,long delta){return Math.addExact(now,delta);}
    private static long sequence(String tx,Citizen c){
        if(tx==null||c==null||!tx.startsWith(c.id+":"))return -1;
        try{String suffix=tx.substring(37);long n=Long.parseLong(suffix);return n>0&&Long.toString(n).equals(suffix)?n:-1;}catch(RuntimeException invalid){return -1;}
    }
    private static boolean validGeneratedId(String id,String prefix,long last){
        if(id==null||!id.startsWith(prefix))return false;
        try{String suffix=id.substring(prefix.length());long sequence=Long.parseLong(suffix);
            return sequence>0&&sequence<=last&&suffix.equals(Long.toString(sequence));}
        catch(NumberFormatException invalid){return false;}
    }
    private static Receipt failed(String message,String item,int quantity,long cost,long sequence,boolean replay){return new Receipt(false,replay,message,cost,item,quantity,sequence);}
}
