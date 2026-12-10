package com.huntersandgates.citylife;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Civilian identities and transactions owned by the native Society save and clock. */
public final class CityLifeState {
    public static final int MAX_PROPERTIES = 16_384;
    public static final int MAX_CIVILIANS = 8_192;
    public static final int MAX_HOUSEHOLDS = 4_096;
    public static final int MAX_BUSINESSES = 8_192;
    public static final int MAX_INCIDENTS = 512;
    public static final int MAX_REPORTS = 1_024;
    public static final int MAX_DEVELOPMENT_SITES = 288;
    public static final int MAX_DEVELOPMENTS = MAX_DEVELOPMENT_SITES * (2 + DevelopmentSiteIdentity.ADDITIONAL_LOTS_PER_SITE);
    public static final int MAX_HOUSING_RESERVATIONS = MAX_DEVELOPMENT_SITES * (1 + DevelopmentSiteIdentity.ADDITIONAL_LOTS_PER_SITE);
    public static final int MAX_UTILITY_OBSERVATIONS = MAX_DEVELOPMENT_SITES * (5 + DevelopmentSiteIdentity.ADDITIONAL_LOTS_PER_SITE);
    public static final long MAX_MONEY = 1_000_000_000_000_000L;
    public static final Set<String> RESIDENTIAL = Set.of("APARTMENT", "HOUSE", "PENTHOUSE", "MANSION", "ISLAND_ESTATE");
    public static final Set<String> PURCHASABLE = Set.of("APARTMENT", "HOUSE", "PENTHOUSE", "MANSION", "ISLAND_ESTATE", "GARAGE", "HANGAR", "HELIPAD", "TRAINING_CENTER", "LABORATORY");
    public static final Set<String> BUSINESS = Set.of("HOTEL", "SHOP", "SUPERMARKET", "RESTAURANT", "CINEMA", "WORKSHOP", "BANK", "DEALERSHIP", "CLINIC", "HOSPITAL", "TRAINING_CENTER", "LABORATORY", "SCHOOL", "UNIVERSITY", "POLICE", "FIRE_STATION", "GOVERNMENT", "ACADEMY", "MILITARY_BASE", "RESOURCE_DEPOT");

    public enum OwnerKind { PUBLIC, CIVILIAN, PLAYER }
    public enum Routine { HOME, COMMUTING, WORKING, STUDYING, SHOPPING, LEISURE, RECOVERING, EVACUATING, SHELTERED, RESPONDING, DECEASED }
    public enum Job { CLERK, TEACHER, DOCTOR, NURSE, ENGINEER, DRIVER, COOK, POLICE, FIREFIGHTER, RESEARCHER, INSTRUCTOR, STUDENT, RETIRED, SOLDIER, RESOURCE_CLERK }
    public enum IncidentKind { GATE_BREAK, ESCAPED_MONSTER, FIRE, ROAD_ACCIDENT }
    public enum IncidentStatus { REPORTED, EVACUATING, RESPONDING, RECOVERY, CLOSED }
    public enum RepairWork { RESTORE_BLOCK, WATER_REFILL }
    public enum WorkCargoKind { REPAIR, DEVELOPMENT }
    public enum ParcelStatus { IN_TRANSIT, READY, RETURNED, CLAIMED }
    public enum JourneyKind { GUILD_GATE, INDEPENDENT_GATE, EMERGENCY }
    public enum JourneyStage { FIRST_MILE, WAITING, TRAVELLING, LAST_MILE, ARRIVED, CANCELLED }
    public enum Equipment { DUMMY, BARRIER, GRAVITY, REFLEX, ENDURANCE, PRECISION, LABORATORY, SIMULATION, RECOVERY, MEASUREMENT, POWER_TEST }
    public enum Grade { E, D, C, B, A, S, SS, SSS, X }
    public enum Good {
        BREAD("minecraft:bread","Bread",4), APPLE("minecraft:apple","Apple",3),
        BAKED_POTATO("minecraft:baked_potato","Baked potato",5), COOKED_BEEF("minecraft:cooked_beef","Cooked beef",9),
        PRESS_PAPER("minecraft:paper","Printing paper",2), PRESS_BOOK("minecraft:book","Blank book",5),
        PRESS_INK("minecraft:ink_sac","Printing ink",3), PRESS_MAP("minecraft:map","Blank map",8),
        PRESS_FRAME("minecraft:item_frame","Display frame",5),
        IRON_INGOT("minecraft:iron_ingot","Workshop iron ingot",8), STICK("minecraft:stick","Workshop stick",2);
        public boolean pressSupply(){return name().startsWith("PRESS_");}
        private final String item,label;private final long price;
        Good(String item,String label,long price){this.item=item;this.label=label;this.price=price;}
        public String item(){return item;}public String label(){return label;}public long price(){return price;}
        public long supplierPrice(){return Math.max(1,price/2);}
        public boolean workshopSupply(){return this==IRON_INGOT||this==STICK;}
        public boolean foodSupply(){return this==BREAD||this==APPLE||this==BAKED_POTATO||this==COOKED_BEEF;}
        public boolean admitted(String kind){return workshopSupply()?kind.equals("WORKSHOP"):pressSupply()?kind.equals("SHOP"):foodSupply()&&Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(kind);}
    }
    public record Owner(OwnerKind kind, UUID id) {
        public Owner { Objects.requireNonNull(kind); Objects.requireNonNull(id); }
        public static Owner publicOwner(int country) { return new Owner(OwnerKind.PUBLIC, identity("government:" + country)); }
        public static Owner player(UUID id) { return new Owner(OwnerKind.PLAYER, id); }
    }
    public record Outcome(boolean ok, String message, String id) {}
    public record Position(int x, int y, int z) {
        public Position {
            // Native aircraft carry living entities above the block build
            // limit; their actual saved position must remain representable.
            if (Math.abs((long)x) > 2_000_000 || Math.abs((long)z) > 2_000_000 || y < -64 || y > 4095)
                throw new IllegalArgumentException("Invalid civilian position");
        }
    }
    /** Confirmed native death metadata only. The referenced original repair
     * or development cargo remains the sole owner of every actual item. */
    public record ConfirmedWorkCargoDeath(WorkCargoKind kind,String owner,String supplier,String item,int count,int cursor,
                                           String dimension,double x,double y,double z){
        public ConfirmedWorkCargoDeath {
            Objects.requireNonNull(kind);owner=key(owner);supplier=key(supplier);
            if(kind==WorkCargoKind.REPAIR&&!UUID.fromString(owner).toString().equals(owner))throw new IllegalArgumentException("Invalid repair death owner");
            if(item==null||item.length()>128||!item.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    ||dimension==null||dimension.length()>128||!dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    ||count<1||count>DevelopmentPolicy.MAX_CARGO||cursor<0||cursor>DevelopmentPolicy.MAX_STEPS
                    ||kind==WorkCargoKind.REPAIR&&(count!=1||cursor>=128)
                    ||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)
                    ||x < -2_000_000||x >= 2_000_001||z < -2_000_000||z >= 2_000_001||y < -64||y >= 4096)
                throw new IllegalArgumentException("Invalid confirmed work cargo death");
        }
    }

    public static final class Property {
        final String id, kind, address;
        final int country, city;
        final long price, nightlyRent;
        Owner owner;
        boolean listed, locked;
        UUID renter;
        long rentalUntil = -1;
        final Set<UUID> guests = new LinkedHashSet<>();
        Grade grade;
        final Set<Equipment> equipment = new LinkedHashSet<>();
        long version;

        Property(String id, String kind, String address, int country, int city, long price, long rent) {
            this.id = key(id); this.kind = key(kind); this.address = text(address, 160);
            geography(country, city); money(price); money(rent);
            this.country = country; this.city = city; this.price = price; this.nightlyRent = rent;
            owner = Owner.publicOwner(country); listed = PURCHASABLE.contains(kind); locked = RESIDENTIAL.contains(kind);
            grade = Grade.E;
            if (kind.equals("TRAINING_CENTER") || kind.equals("ACADEMY")) {
                equipment.addAll(Set.of(Equipment.DUMMY, Equipment.BARRIER, Equipment.REFLEX, Equipment.PRECISION, Equipment.MEASUREMENT, Equipment.RECOVERY));
            }
            if (kind.equals("LABORATORY")) equipment.add(Equipment.LABORATORY);
        }
        public String id() { return id; }
        public String kind() { return kind; }
        public String address() { return address; }
        public int country() { return country; }
        public int city() { return city; }
        public long price() { return price; }
        public long nightlyRent() { return nightlyRent; }
        public Owner owner() { return owner; }
        public boolean listed() { return listed; }
        public boolean locked() { return locked; }
        public UUID renter() { return renter; }
        public long rentalUntil() { return rentalUntil; }
        public Set<UUID> guests() { return Set.copyOf(guests); }
        public Grade grade() { return grade; }
        public Set<Equipment> equipment() { return Set.copyOf(equipment); }
        public long version() { return version; }
        public boolean mayEnter(UUID actor, long cycle) {
            return !locked || owner.id().equals(actor) || guests.contains(actor)
                    || renter != null && renter.equals(actor) && cycle < rentalUntil;
        }
        public boolean mayManage(UUID actor) { return owner.kind() == OwnerKind.PLAYER && owner.id().equals(actor); }
    }

    public static final class Civilian {
        final UUID id, household;
        final String name;
        String home;
        final int country, city, adultAge;
        Job job;
        String workplace = "", location, destination = "";
        long gold;
        long lastPaidCycle = -1, lastNeedsCycle = -1, lastRoutineSlot = -1;
        // The legacy lastPaidCycle also records an unfunded attempt. This
        // optional receipt records only an actual positive original transfer.
        Long lastWageCycle;
        long nextTravelTick;
        Routine routine = Routine.HOME;
        UUID trip;
        Position position;
        ConfirmedWorkCargoDeath workCargoDeath;
        int health = 20;
        long recoveryUntil = -1;
        Civilian(UUID id, UUID household, String name, String home, int country, int city, int age, Job job, long gold) {
            this.id = Objects.requireNonNull(id); this.household = Objects.requireNonNull(household);
            this.name = text(name, 80); this.home = key(home); geography(country, city);
            if (age < 18 || age > 100) throw new IllegalArgumentException("Invalid adult civilian age");
            this.country = country; this.city = city; this.adultAge = age; this.job = Objects.requireNonNull(job);
            money(gold); this.gold = gold; this.location = home;
        }
        public UUID id() { return id; }
        public UUID household() { return household; }
        public String name() { return name; }
        public String home() { return home; }
        public int country() { return country; }
        public int city() { return city; }
        public int adultAge() { return adultAge; }
        public Job job() { return job; }
        public String workplace() { return workplace; }
        public String location() { return location; }
        public String destination() { return destination; }
        public long gold() { return gold; }
        public Routine routine() { return routine; }
        public UUID trip() { return trip; }
        public Position position() { return position; }
        public ConfirmedWorkCargoDeath workCargoDeath() { return workCargoDeath; }
        public int health() { return health; }
    }
    public record Household(UUID id, String home, List<UUID> members) {
        public Household {
            Objects.requireNonNull(id); key(home); members = List.copyOf(members);
            if (members.isEmpty() || members.size() > 4 || Set.copyOf(members).size() != members.size())
                throw new IllegalArgumentException("Invalid household");
        }
    }
    public static final class Business {
        final String facility;
        final int country;
        final Job job;
        long cash;
        final Set<UUID> employees = new LinkedHashSet<>();
        final Map<Good,Integer> stock=new LinkedHashMap<>();
        long lastRestockCycle=-1;
        FoodIntakeReceipt lastFoodIntake;
        String finiteFoodSupplier;
        final Map<Good,FiniteGoodsIntakeReceipt> finiteGoodsIntakes=new LinkedHashMap<>();
        long totalSales, totalWages;
        Business(String facility, int country, Job job, long cash) {
            this.facility = key(facility); geography(country, 0); this.country = country;
            this.job = Objects.requireNonNull(job); money(cash); this.cash = cash;
        }
        public String facility() { return facility; }
        public int country() { return country; }
        public Job job() { return job; }
        public long cash() { return cash; }
        public Set<UUID> employees() { return Set.copyOf(employees); }
        public long totalSales() { return totalSales; }
        public long totalWages() { return totalWages; }
        public Map<Good,Integer> stock(){return Map.copyOf(stock);}
        public FoodIntakeReceipt lastFoodIntake(){return lastFoodIntake;}
        public String finiteFoodSupplier(){return finiteFoodSupplier;}
        /** A successful original-source receipt is also this good's one-way
         * finite supplier binding. Empty old saves retain legacy restock. */
        public Map<Good,FiniteGoodsIntakeReceipt> finiteGoodsIntakes(){return Map.copyOf(finiteGoodsIntakes);}
    }
    public static final class Incident {
        final UUID id;
        final IncidentKind kind;
        final int country, city;
        final String source;
        final Position position;
        final long openedCycle;
        IncidentStatus status = IncidentStatus.REPORTED;
        long changedCycle;
        String shelter = "", hospital = "", responder = "";
        final Set<UUID> affected = new LinkedHashSet<>();
        final Set<UUID> workers=new LinkedHashSet<>();
        boolean nativeResolved;
        Incident(UUID id, IncidentKind kind, int country, int city, String source, Position position, long cycle) {
            this.id = Objects.requireNonNull(id); this.kind = Objects.requireNonNull(kind); geography(country, city);
            this.country = country; this.city = city; this.source = text(source, 128); this.position = Objects.requireNonNull(position);
            nonnegative(cycle); this.openedCycle = cycle; this.changedCycle = cycle;
        }
        public UUID id() { return id; }
        public IncidentKind kind() { return kind; }
        public String source() { return source; }
        public int country() { return country; }
        public int city() { return city; }
        public Position position() { return position; }
        public IncidentStatus status() { return status; }
        public boolean nativeResolved() { return nativeResolved; }
        public Set<UUID> affected() { return Set.copyOf(affected); }
        public Set<UUID> workers(){return Set.copyOf(workers);}
        public String shelter() { return shelter; }
        public String hospital() { return hospital; }
        public String responder() { return responder; }
    }
    public record TrainingReport(UUID id, UUID actor, String facility, Equipment scenario, Grade grade,
                                 long startedTick, long endedTick, int hits, double damage, int successes,
                                 boolean completed, String reason) {
        public TrainingReport {
            Objects.requireNonNull(id); Objects.requireNonNull(actor); key(facility); Objects.requireNonNull(scenario); Objects.requireNonNull(grade);
            nonnegative(startedTick); if (endedTick < startedTick || hits < 0 || hits > 10_000 || !Double.isFinite(damage)
                    || damage < 0 || damage > 1_000_000_000 || successes < 0 || successes > 10_000)
                throw new IllegalArgumentException("Invalid training report");
            text(reason, 160);
        }
    }
    public record TrainingReservation(UUID id, UUID actor, String facility, Equipment scenario, Grade grade, long startedTick) {
        public TrainingReservation { Objects.requireNonNull(id); Objects.requireNonNull(actor); key(facility); Objects.requireNonNull(scenario); Objects.requireNonNull(grade); nonnegative(startedTick); }
    }
    public record RepairBlock(Position position, String block, Map<String,String> properties) {
        public RepairBlock {
            Objects.requireNonNull(position);
            if(block==null||!block.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")||block.length()>128)throw new IllegalArgumentException("Invalid reconstruction block");
            properties=Map.copyOf(properties);if(properties.size()>16)throw new IllegalArgumentException("Unbounded block properties");
            properties.forEach((key,value)->{text(key,48);text(value,48);});
        }
    }
    /** One ordinary replacement item or the exact empty refill container.
     * The codec admits a bucket only on its completed refill's return receipt;
     * it has no material quote or delivery payment. No second transport actor. */
    public record RepairCargo(String supplier,UUID carrier,String item,int cursor){
        public RepairCargo {
            key(supplier);Objects.requireNonNull(carrier);
            if((CityPropertyRepairFunding.materialPrice(item)<=0&&!"minecraft:bucket".equals(item)&&!RepairMaterialPolicy.reserveCargoItem(item))
                    ||cursor<0||cursor>=128
                    ||("minecraft:bucket".equals(item)||RepairMaterialPolicy.timberReserveItem(item))&&cursor!=0)
                throw new IllegalArgumentException("Invalid repair cargo");
        }
    }
    /** The observed owner/version owns a private repair invoice even if the
     * current deed later changes. Runtime authorization is rechecked before work. */
    public record RepairFunding(Owner owner,long propertyVersion) {
        public RepairFunding { Objects.requireNonNull(owner);nonnegative(propertyVersion); }
    }
    /** A road repair keeps the original surface proof, not a fabricated property. */
    public record RoadRepairTarget(String fingerprint,String palette,int country,int city) {
        public RoadRepairTarget {
            if(fingerprint==null||!fingerprint.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Invalid original road identity");
            palette=text(palette,128);geography(country,city);
            if(!Set.of("legacy_concrete_half_steps_v2","roads_2_0_layered_half_steps_v1").contains(palette))
                throw new IllegalArgumentException("Unsupported original road palette");
        }
    }
    /** One physically processed concrete unit. This receipt owns only stock
     * actually removed from its original workshop or its exact native work cell. */
    public static final class ConstructionWork {
        public enum Phase { IDLE, POWDER, BLOCK, COLLECTED }
        final String supplier;
        boolean waterOwned;
        String target="",product="";
        long openedCycle=-1;
        UUID worker,repairJob;
        int workIndex=-1;
        Phase phase=Phase.IDLE;
        ConstructionWork(String supplier){this.supplier=key(supplier);}
        public String supplier(){return supplier;}public Phase phase(){return phase;}
    }
    public static final class RepairJob {
        final UUID id;
        final String facility;
        final List<RepairBlock> blocks;
        final long observedCycle;
        final RepairWork work;
        int cursor, restored;
        // The ordered prefix remains authoritative. A missing recorded door
        // may temporarily select its exact later recorded supporting floor.
        int supportIndex=-1;
        final Set<Integer> paidAhead=new java.util.TreeSet<>();
        // Native neighbor callbacks must not re-enter this job's in-flight
        // material/world/accounting commit. This is not persisted work state.
        transient boolean writing;
        UUID repairWorker;
        RepairCargo repairCargo;
        RepairCargo repairPayment;
        // One empty container physically produced by this completed refill.
        // Before pickup it remains in the original native worksite locker;
        // afterward the existing repairCargo holds it until actual return.
        boolean bucketReturn;
        RepairFunding funding;
        RoadRepairTarget roadTarget;
        long repairEscrow;
        RepairJob(UUID id,String facility,List<RepairBlock> blocks,long cycle){this(id,facility,blocks,cycle,RepairWork.RESTORE_BLOCK);}
        RepairJob(UUID id,String facility,List<RepairBlock> blocks,long cycle,RepairWork work){
            this.id=Objects.requireNonNull(id);this.facility=key(facility);this.blocks=List.copyOf(blocks);nonnegative(cycle);observedCycle=cycle;
            this.work=Objects.requireNonNull(work);
            if(blocks.isEmpty()||blocks.size()>128||blocks.stream().map(RepairBlock::position).distinct().count()!=blocks.size())throw new IllegalArgumentException("Invalid reconstruction job");
            if(work==RepairWork.WATER_REFILL&&(blocks.size()!=1||!blocks.getFirst().block().equals("minecraft:water_cauldron")
                    ||!blocks.getFirst().properties().equals(Map.of("level","3"))))throw new IllegalArgumentException("Invalid cistern refill job");
        }
        public UUID id(){return id;}public String facility(){return facility;}public List<RepairBlock> blocks(){return blocks;}
        public long observedCycle(){return observedCycle;}public int cursor(){return cursor;}public int restored(){return restored;}
        public boolean complete(){return cursor==blocks.size();}
        public UUID repairWorker(){return repairWorker;}
        public RepairCargo repairCargo(){return repairCargo;}
        public RepairCargo repairPayment(){return repairPayment;}
        public boolean bucketReturn(){return bucketReturn;}
        public RepairFunding funding(){return funding;}
        public RoadRepairTarget roadTarget(){return roadTarget;}
        public long repairEscrow(){return repairEscrow;}
        public RepairWork work(){return work;}
        public int supportIndex(){return supportIndex;}
        public Set<Integer> paidAhead(){return Set.copyOf(paidAhead);}
        int workIndex(){return supportIndex>=0?supportIndex:cursor;}
        boolean supportState(){return supportIndex>=0||!paidAhead.isEmpty();}
        /** Pure saved-record relation. Native state/material eligibility is
         * rechecked by the original repair owner before any real work. */
        boolean supports(int head,int floor){
            if(work!=RepairWork.RESTORE_BLOCK||head<0||floor<=head||floor>=blocks.size())return false;
            var door=blocks.get(head);var support=blocks.get(floor);
            if(!door.block().equals("minecraft:iron_door")||RepairMaterialPolicy.itemFor(support.block())==null
                    ||support.block().equals("minecraft:iron_door")||support.block().equals("minecraft:water_bucket"))return false;
            String half=door.properties().getOrDefault("half","lower");
            if(!half.equals("lower")&&!half.equals("upper"))return false;
            var p=door.position();var q=support.position();
            return p.x()==q.x()&&p.z()==q.z()&&q.y()==p.y()-(half.equals("upper")?2:1);
        }
        boolean supportReceipt(int index){
            if(index<cursor||index>=blocks.size())return false;
            for(int head=0;head<index;head++)if(supports(head,index))return true;
            return false;
        }
        void completedRecord(int index){
            if(index==cursor&&supportIndex<0&&!paidAhead.contains(index)){cursor++;restored++;return;}
            if(index!=supportIndex||!supports(cursor,index)||repairCargo!=null||!paidAhead.add(index))
                throw new IllegalStateException("Original support completion changed during native work");
            supportIndex=-1;
        }
        void acknowledgePaidHead(){
            if(!paidAhead.remove(cursor))throw new IllegalStateException("Missing paid support receipt");
            cursor++;restored++;
        }
        void abandonRemaining(){
            restored+=paidAhead.size();paidAhead.clear();supportIndex=-1;cursor=blocks.size();
        }
    }
    /** One funded building project attached to the frozen infrastructure plan.
     * Materials remain native stock until a real worker collects one stack. */
    public static final class DevelopmentProject {
        final String facility,supplier,anchor;
        final long observedSales,openedCycle;
        final UUID demandHousehold;
        final String reservationFingerprint;
        final int steps;
        int cursor,cargoCount,repairIndex=-1;
        long escrow,lastBuildTick=-1;
        UUID worker;
        String cargoItem="";
        boolean commissioned,cargoReturn;
        DevelopmentProject(String facility,String supplier,String anchor,long sales,long cycle,int steps){
            this(facility,supplier,anchor,sales,cycle,steps,null);
        }
        DevelopmentProject(String facility,String supplier,String anchor,long sales,long cycle,int steps,UUID household){
            this(facility,supplier,anchor,sales,cycle,steps,household,null);
        }
        DevelopmentProject(String facility,String supplier,String anchor,long sales,long cycle,int steps,UUID household,String reservationFingerprint){
            this.facility=key(facility);this.supplier=key(supplier);this.anchor=key(anchor);this.demandHousehold=household;
            if(reservationFingerprint!=null&&!reservationFingerprint.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Invalid growth reservation proof");
            this.reservationFingerprint=reservationFingerprint;
            if(facility.equals(supplier)||facility.equals(anchor)||sales>MAX_MONEY
                    ||(household==null?sales<DevelopmentPolicy.SALES_THRESHOLD:sales!=0))
                throw new IllegalArgumentException("Invalid development demand or endpoints");
            nonnegative(cycle);this.observedSales=sales;this.openedCycle=cycle;this.steps=steps;
            escrow=DevelopmentPolicy.commitment(steps,housing());
        }
        public boolean housing(){return demandHousehold!=null;}
        public UUID demandHousehold(){return demandHousehold;}
        public String reservationFingerprint(){return reservationFingerprint;}
        public String facility(){return facility;}public String supplier(){return supplier;}public String anchor(){return anchor;}
        public int cursor(){return cursor;}public int steps(){return steps;}public int repairIndex(){return repairIndex;}public long escrow(){return escrow;}
        public long observedSales(){return observedSales;}public UUID worker(){return worker;}public boolean commissioned(){return commissioned;}
    }
    /** One funded household request on the fresh reserved house. Held deed
     * money belongs to the original household until actual commissioning.
     * The same identities migrate only after the native arrival witness. */
    public static final class HousingReservation {
        final UUID household;
        final String origin,facility;
        final String reservationFingerprint;
        long originVersion;
        final long openedCycle,price;
        final List<UUID> members;
        final Map<UUID,Long> contributions;
        boolean purchased,occupied;
        long deedVersion=-1,occupancyCycle=-1;
        HousingReservation(UUID household,String origin,String facility,long originVersion,long cycle,List<UUID> members,Map<UUID,Long> contributions){
            this(household,origin,facility,originVersion,cycle,members,contributions,null);
        }
        HousingReservation(UUID household,String origin,String facility,long originVersion,long cycle,List<UUID> members,Map<UUID,Long> contributions,String reservationFingerprint){
            this.household=Objects.requireNonNull(household);this.origin=key(origin);this.facility=key(facility);
            if(!DevelopmentSiteIdentity.reservation(facility,reservationFingerprint))throw new IllegalArgumentException("Invalid housing reservation proof");
            this.reservationFingerprint=reservationFingerprint;
            nonnegative(originVersion);nonnegative(cycle);this.originVersion=originVersion;this.openedCycle=cycle;this.price=CityLifeState.price("HOUSE");
            this.members=List.copyOf(members);this.contributions=new LinkedHashMap<>(contributions);
            if(origin.equals(facility)||!facility.matches("f/[0-9]{1,2}/[0-9]/house/(0|[2-9])")
                    ||members.isEmpty()||members.size()>4||Set.copyOf(members).size()!=members.size()
                    ||contributions.isEmpty()||contributions.size()>4||!members.containsAll(contributions.keySet()))throw new IllegalArgumentException("Invalid housing demand");
            long total=0;for(var entry:contributions.entrySet()){
                Objects.requireNonNull(entry.getKey());long value=Objects.requireNonNull(entry.getValue());
                if(value<1||value>price)throw new IllegalArgumentException("Invalid housing contribution");total=Math.addExact(total,value);
            }
            if(total!=price)throw new IllegalArgumentException("Housing demand must hold its complete existing deed price");
        }
        public UUID household(){return household;}public String origin(){return origin;}public String facility(){return facility;}public List<UUID> members(){return members;}
        public long heldGold(){return purchased?0:price;}public boolean purchased(){return purchased;}public boolean occupied(){return occupied;}
    }
    public record ParcelRecovery(UUID vehicle,UUID incident,long generation) {
        public ParcelRecovery {
            Objects.requireNonNull(vehicle);Objects.requireNonNull(incident);
            if(generation<1)throw new IllegalArgumentException("Invalid parcel recovery generation");
        }
    }
    public static final class Parcel {
        final UUID id,sender,recipient;
        final String origin,destination;
        final long openedCycle;
        UUID trip;
        String item;
        ParcelStatus status=ParcelStatus.IN_TRANSIT;
        long completedCycle=-1;
        ParcelRecovery recovery;
        String returnFacility;
        Integer guildCrystalRank;
        Boolean municipalDonation;
        Boolean municipalPublicSupply;
        Boolean municipalRegionalLeather;
        Parcel(UUID id,UUID sender,UUID recipient,String origin,String destination,String item,long cycle){
            this.id=Objects.requireNonNull(id);this.sender=Objects.requireNonNull(sender);this.recipient=Objects.requireNonNull(recipient);
            this.origin=key(origin);this.destination=key(destination);if(origin.equals(destination))throw new IllegalArgumentException("Parcel must have a destination");
            if(item==null||item.isEmpty()||item.length()>65_536)throw new IllegalArgumentException("Invalid parcel contents");this.item=item;nonnegative(cycle);openedCycle=cycle;
        }
        public UUID id(){return id;}public UUID sender(){return sender;}public UUID recipient(){return recipient;}
        public String origin(){return origin;}public String destination(){return destination;}public UUID trip(){return trip;}
        public ParcelStatus status(){return status;}public long openedCycle(){return openedCycle;}public long completedCycle(){return completedCycle;}
        public boolean guildOwned(){return guildCrystalRank!=null;}
        public boolean municipalDonation(){return Boolean.TRUE.equals(municipalDonation);}
        public boolean municipalPublicSupply(){return Boolean.TRUE.equals(municipalPublicSupply);}
        public boolean municipalRegionalLeather(){return Boolean.TRUE.equals(municipalRegionalLeather);}
        public Integer guildCrystalRank(){return guildCrystalRank;}
        public boolean recovering(){return recovery!=null&&status==ParcelStatus.IN_TRANSIT;}
        public ParcelRecovery recovery(){return recovery;}
        public String collectionFacility(){
            if(status==ParcelStatus.RETURNED||status==ParcelStatus.CLAIMED&&returnFacility!=null)return returnFacility==null?origin:returnFacility;
            return destination;
        }
    }

    /** A transport attachment to the native Hunter/operation, never another Hunter or raid record. */
    public static final class HunterJourney {
        final UUID hunter, operation;
        final JourneyKind kind;
        final String origin, destination;
        final Position target;
        final long createdCycle;
        UUID view, trip, previousGroup;
        JourneyStage stage = JourneyStage.FIRST_MILE;
        long nextAttemptTick, walkDueCycle, changedCycle;
        boolean previousNoAi;
        HunterJourney(UUID hunter, UUID operation, JourneyKind kind, String origin, String destination,
                      Position target, long cycle) {
            this.hunter = Objects.requireNonNull(hunter); this.operation = Objects.requireNonNull(operation);
            this.kind = Objects.requireNonNull(kind); this.origin = key(origin); this.destination = key(destination);
            this.target = Objects.requireNonNull(target); nonnegative(cycle); createdCycle = changedCycle = cycle;
            walkDueCycle = cycle;
        }
        public UUID hunter() { return hunter; }
        public UUID operation() { return operation; }
        public JourneyKind kind() { return kind; }
        public String origin() { return origin; }
        public String destination() { return destination; }
        public Position target() { return target; }
        public UUID view() { return view; }
        public UUID trip() { return trip; }
        public JourneyStage stage() { return stage; }
        public boolean terminal() { return stage == JourneyStage.ARRIVED || stage == JourneyStage.CANCELLED; }
    }

    String infrastructureFingerprint = "";
    final Map<String, Property> properties = new LinkedHashMap<>();
    final Map<UUID, Civilian> civilians = new LinkedHashMap<>();
    final Map<UUID, Household> households = new LinkedHashMap<>();
    final Map<String, Business> businesses = new LinkedHashMap<>();
    final Map<Integer, Long> publicFunds = new LinkedHashMap<>();
    final Map<UUID, Incident> incidents = new LinkedHashMap<>();
    final Map<UUID, TrainingReport> reports = new LinkedHashMap<>();
    final Map<UUID, TrainingReservation> trainingSessions = new LinkedHashMap<>();
    final Map<UUID,RepairJob> repairs=new LinkedHashMap<>();
    // Physical observations only; immutable source/consumer links come from the saved plan.
    final Map<String,Integer> powerObservations=new LinkedHashMap<>();
    final Map<String,Integer> waterObservations=new LinkedHashMap<>();
    String municipalOreSource="";
    long municipalOreMask;
    final Map<String,Long> additionalMunicipalOre=new LinkedHashMap<>();
    // Prospective natural-cell depletion remains in this original owner;
    // the original native stock barrels retain every actual material.
    final MunicipalNaturalDepositLedger naturalDeposits=new MunicipalNaturalDepositLedger();
    DevelopmentProject development;
    DevelopmentProject housingDevelopment;
    HousingReservation housing;
    // Retain the original optional fields for old saves and first-of-kind callers.
    // Every additional receipt belongs to its original frozen facility identity.
    final Map<String,DevelopmentProject> additionalDevelopments=new LinkedHashMap<>();
    final Map<String,HousingReservation> additionalHousing=new LinkedHashMap<>();
    int developmentCursor;
    // The existing reconstruction entrypoints share treasury/provider ledgers.
    // Native callbacks cannot start another repair pass or sponsor commit
    // before the current bounded pass/commit finishes. No saved clock/owner.
    transient boolean reconstructionCommit;
    final Map<UUID,Parcel> parcels=new LinkedHashMap<>();
    final Map<UUID,HunterJourney> hunterJourneys=new LinkedHashMap<>();
    final Map<UUID, Long> recoveryUsedCycle = new LinkedHashMap<>();
    long initialCapital;
    long externalInflow, externalOutflow;
    long changes;
    int facilityCursor, personCursor, incidentCursor, businessCursor, parcelCursor, hunterCursor;
    int density = 24;

    int cityGrowthCursor;
    final LinkedHashMap<String,ConstructionWork> constructionWorks=new LinkedHashMap<>();
    public CityLifeState() {}
    public long changes() { return changes; }
    public String infrastructureFingerprint() { return infrastructureFingerprint; }
    public Collection<Property> properties() { return List.copyOf(properties.values()); }
    public Property property(String id) { return properties.get(id); }
    public Collection<Civilian> civilians() { return List.copyOf(civilians.values()); }
    public Civilian civilian(UUID id) { return civilians.get(id); }
    public Collection<Household> households() { return List.copyOf(households.values()); }
    public Collection<Business> businesses() { return List.copyOf(businesses.values()); }
    public Business business(String id) { return businesses.get(id); }
    public Collection<Incident> incidents() { return List.copyOf(incidents.values()); }
    public Incident incident(UUID id) { return incidents.get(id); }
    public Collection<TrainingReport> reports() { return List.copyOf(reports.values()); }
    public Collection<TrainingReservation> trainingSessions() { return List.copyOf(trainingSessions.values()); }
    public Collection<RepairJob> repairs(){return List.copyOf(repairs.values());}
    public DevelopmentProject development(){return development;}
    /** Original shop access is stable; every project receipt remains visible
     * to custody, death recovery and strict persistence validation. */
    public Collection<DevelopmentProject> developments(){
        var result=new ArrayList<DevelopmentProject>(2+additionalDevelopments.size());
        if(development!=null)result.add(development);
        if(housingDevelopment!=null)result.add(housingDevelopment);
        result.addAll(additionalDevelopments.values());return List.copyOf(result);
    }
    boolean addDevelopment(DevelopmentProject project){
        Objects.requireNonNull(project);
        if(reconstructionCommit||development(project.facility)!=null||developments().size()>=MAX_DEVELOPMENTS)return false;
        var source=property(project.supplier);var anchor=property(project.anchor);
        if(source==null||!source.kind.equals("WORKSHOP")||business(source.id)==null||anchor==null
                ||anchor.country!=source.country||anchor.city!=source.city
                ||!DevelopmentSiteIdentity.matches(project.facility,project.housing(),source.country,source.city)
                ||!DevelopmentSiteIdentity.reservation(project.facility,project.reservationFingerprint)
                ||project.reservationFingerprint!=null&&!source.id.equals("f/"+source.country+"/"+source.city+"/workshop/0"))return false;
        if(project.reservationFingerprint!=null&&developments().stream().filter(p->p.reservationFingerprint!=null)
                .filter(p->{var f=property(p.supplier);return f!=null&&f.country==source.country&&f.city==source.city;}).count()
                >=DevelopmentSiteIdentity.ADDITIONAL_LOTS_PER_SITE)return false;
        if(project.housing()){
            var reservation=housing(project.facility);
            if(reservation==null||!project.demandHousehold.equals(reservation.household)
                    ||!Objects.equals(project.reservationFingerprint,reservation.reservationFingerprint)
                    ||!commissionedDevelopment(source.country,source.city))return false;
            if(housingDevelopment==null)housingDevelopment=project;else additionalDevelopments.put(project.facility,project);
        }else if(development==null)development=project;else additionalDevelopments.put(project.facility,project);
        changed();return true;
    }
    boolean commissionedDevelopment(int country,int city){
        var project=development("f/"+country+"/"+city+"/shop/0");
        var property=project==null?null:property(project.facility);
        return project!=null&&!project.housing()&&project.commissioned&&property!=null&&property.kind.equals("SHOP")
                &&property.country==country&&property.city==city&&business(property.id)!=null;
    }
    /** Exact proof binding, also used before an observed death is confirmed.
     * A second competing original cargo must never be hidden by selection. */
    boolean matchesWorkCargo(Civilian person,ConfirmedWorkCargoDeath proof){
        if(person==null||proof==null||civilians.get(person.id)!=person)return false;
        int owners=0;boolean matches=false;
        for(var job:repairs.values()){
            var cargo=job.repairCargo;if(cargo==null||!cargo.carrier().equals(person.id))continue;
            owners++;matches|=proof.kind()==WorkCargoKind.REPAIR&&proof.owner().equals(job.id.toString())
                    &&proof.supplier().equals(cargo.supplier())&&proof.item().equals(cargo.item())&&proof.count()==1&&proof.cursor()==cargo.cursor();
        }
        for(var project:developments())if(person.id.equals(project.worker)&&project.cargoCount>0){
            owners++;matches|=proof.kind()==WorkCargoKind.DEVELOPMENT&&proof.owner().equals(project.facility)
                    &&proof.supplier().equals(project.supplier)&&proof.item().equals(project.cargoItem)&&proof.count()==project.cargoCount
                    &&proof.cursor()==project.cursor;
        }
        return owners==1&&matches;
    }
    public DevelopmentProject development(String facility){
        if(development!=null&&development.facility.equals(facility))return development;
        if(housingDevelopment!=null&&housingDevelopment.facility.equals(facility))return housingDevelopment;
        return additionalDevelopments.get(facility);
    }
    public HousingReservation housing(){return housing;}
    public Collection<HousingReservation> housingReservations(){
        var result=new ArrayList<HousingReservation>(1+additionalHousing.size());
        if(housing!=null)result.add(housing);result.addAll(additionalHousing.values());return List.copyOf(result);
    }
    public HousingReservation housing(String facility){
        return housing!=null&&housing.facility.equals(facility)?housing:additionalHousing.get(facility);
    }
    public HousingReservation housingFor(UUID member){
        return housingReservations().stream().filter(h->h.members.contains(member)).findFirst().orElse(null);
    }
    int utilityObservationLimit(){return MAX_UTILITY_OBSERVATIONS;}
    int utilityObservationLimit(int country,int city){
        int original=housingObservation("f/"+country+"/"+city+"/house/0")?5:4;
        return original+(int)developments().stream().filter(p->p.commissioned&&p.reservationFingerprint!=null)
                .filter(p->{var f=property(p.facility);return f!=null&&f.country==country&&f.city==city;}).count();
    }
    boolean growthObservation(String id){var project=development(id);return project!=null&&project.commissioned
            &&project.reservationFingerprint!=null&&DevelopmentSiteIdentity.reservation(id,project.reservationFingerprint);}
    String utilityObservationKind(Property property){return growthObservation(property.id)?property.id:property.kind;}
    boolean housingObservation(String id){var project=development(id);return project!=null&&project.housing()&&project.commissioned;}
    private boolean utilityObservationAvailable(String facility){
        var target=property(facility);var ids=new LinkedHashSet<>(powerObservations.keySet());ids.addAll(waterObservations.keySet());ids.add(facility);
        if(ids.size()>MAX_UTILITY_OBSERVATIONS)return false;
        var local=ids.stream().map(this::property).filter(p->p!=null&&p.country==target.country&&p.city==target.city).toList();
        return local.size()<=utilityObservationLimit(target.country,target.city)
                &&local.stream().map(this::utilityObservationKind).distinct().count()==local.size();
    }

    /** -1 means no retained physical observation, not an intact connection. */
    public int municipalPowerObservation(String facility){return powerObservations.getOrDefault(facility,-1);}
    static boolean validPowerObservation(Property p,int mask){
        return p!=null&&mask>=0&&(p.kind.equals("GOVERNMENT")?mask<=7:
                Set.of("SHOP","SUPERMARKET","RESTAURANT","HOUSE").contains(p.kind)&&mask<=1);
    }
    boolean recordPowerObservation(String facility,int mask){
        if(!validPowerObservation(properties.get(facility),mask)||properties.get(facility).kind.equals("HOUSE")&&!housingObservation(facility))throw new IllegalArgumentException("Invalid municipal power observation");
        Integer old=powerObservations.get(facility);
        if(old!=null&&old==mask)return false;
        if(!utilityObservationAvailable(facility))throw new IllegalStateException("Municipal site observation bound exceeded");
        powerObservations.put(facility,mask);
        changed();return true;
    }
    boolean forgetPowerObservation(String facility){
        if(powerObservations.remove(facility)==null)return false;
        changed();return true;
    }
    /** -1 is unknown; a source retains observed cistern capacity, a consumer its valve integrity. */
    public int municipalWaterObservation(String facility){return waterObservations.getOrDefault(facility,-1);}
    static boolean validWaterObservation(Property p,int value){
        return p!=null&&value>=0&&(p.kind.equals("GOVERNMENT")?value<=6:
                Set.of("SHOP","SUPERMARKET","RESTAURANT","HOUSE").contains(p.kind)&&value<=1);
    }
    boolean recordWaterObservation(String facility,int value){
        if(!validWaterObservation(properties.get(facility),value)||properties.get(facility).kind.equals("HOUSE")&&!housingObservation(facility))throw new IllegalArgumentException("Invalid municipal water observation");
        Integer old=waterObservations.get(facility);
        if(old!=null&&old==value)return false;
        if(!utilityObservationAvailable(facility))throw new IllegalStateException("Municipal site observation bound exceeded");
        waterObservations.put(facility,value);
        changed();return true;
    }
    boolean forgetWaterObservation(String facility){
        if(waterObservations.remove(facility)==null)return false;
        changed();return true;
    }
    /** The source and mask are retained once, never reset on depletion. */
    public long municipalOreMask(String facility){
        if(municipalOreSource.isEmpty()||municipalOreSource.equals(facility))return municipalOreMask;
        var retained=additionalMunicipalOre.get(facility);if(retained!=null)return retained;
        var target=property(facility);if(target==null)return -1;
        var sources=new ArrayList<String>(additionalMunicipalOre.keySet());sources.add(municipalOreSource);
        return sources.stream().map(this::property).anyMatch(p->p!=null&&p.country==target.country&&p.city==target.city)?-1:0;
    }
    boolean recordMunicipalOre(String facility,int index){
        var p=properties.get(facility);long mask=municipalOreMask(facility);
        if(p==null||!p.kind.equals("WORKSHOP")||!MunicipalOrePolicy.canExtract(mask,index)
                ||!municipalOreSource.isEmpty()&&!municipalOreSource.equals(facility)&&!additionalMunicipalOre.containsKey(facility)
                &&additionalMunicipalOre.size()>=MAX_DEVELOPMENT_SITES-1)return false;
        if(municipalOreSource.isEmpty()||municipalOreSource.equals(facility)){
            municipalOreSource=facility;municipalOreMask=MunicipalOrePolicy.extract(mask,index);
        }else additionalMunicipalOre.put(facility,MunicipalOrePolicy.extract(mask,index));
        changed();return true;
    }
    /** Ordinary public retail is held while its existing original-block repair
     * records await inspection or restoration. A threatened block is not proof
     * of actual damage. The repair owner advances the saved cursor; no second
     * closure ledger, timer, or authority is introduced. */
    public boolean ordinaryRetailRepairPending(String facility){
        Property p=properties.get(facility);
        return p!=null&&p.owner.kind()==OwnerKind.PUBLIC&&p.renter==null
                &&Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(p.kind)
                &&repairs.values().stream().anyMatch(job->job.facility.equals(facility)&&!job.complete());
    }
    public Collection<Parcel> parcels(){return List.copyOf(parcels.values());}
    public Parcel parcel(UUID id){return parcels.get(id);}
    public Collection<HunterJourney> hunterJourneys(){return List.copyOf(hunterJourneys.values());}
    public HunterJourney hunterJourney(UUID id){return hunterJourneys.get(id);}
    public int density() { return density; }
    public long publicBalance(int country) { return publicFunds.getOrDefault(country, 0L); }
    public long initialCapital() { return initialCapital; }
    public long externalInflow() { return externalInflow; }
    public long externalOutflow() { return externalOutflow; }
    public boolean bind(String fingerprint) {
        if (fingerprint == null || !fingerprint.matches("[a-f0-9]{64}")) throw new IllegalArgumentException("Invalid infrastructure identity");
        if (infrastructureFingerprint.isEmpty()) { infrastructureFingerprint = fingerprint; changed(); }
        return infrastructureFingerprint.equals(fingerprint);
    }
    public void density(int value) {
        if (value < 0 || value > 64) throw new IllegalArgumentException("Civilian density must be 0–64");
        if (density != value) { density = value; changed(); }
    }
    public boolean registerFacility(String id, String kind, int country, int city, String address) {
        Property existing = properties.get(id);
        if (existing != null) {
            if (!existing.kind.equals(kind) || existing.country != country || existing.city != city || !existing.address.equals(address))
                throw new IllegalArgumentException("A registered facility identity cannot move");
            return false;
        }
        if (properties.size() >= MAX_PROPERTIES) return false;
        boolean nativeHome="HOUSE".equals(kind)&&nativeHomeId(id);
        // A separately observed two-bed native home admits the same one
        // original household as a founded legacy house. Refuse before any
        // property, treasury or person mutation if that whole founding cannot
        // fit or its two original grants cannot be funded. Existing entries
        // return above, so commissioning replay never restores spent grants
        // or replaces missing original residents.
        if(nativeHome&&(infrastructureFingerprint.isEmpty()||changes==Long.MAX_VALUE
                ||households.size()>=MAX_HOUSEHOLDS||civilians.size()>MAX_CIVILIANS-2
                ||publicFunds.containsKey(country)&&publicBalance(country)<400))return false;
        Property property = new Property(id, kind, address, country, city, price(kind), rent(kind));
        if (!publicFunds.containsKey(country)) {
            publicFunds.put(country, 1_000_000L); initialCapital = Math.addExact(initialCapital, 1_000_000L);
        }
        properties.put(id, property);
        if (BUSINESS.contains(kind) && businesses.size() < MAX_BUSINESSES) {
            long capital = Math.min(5_000, publicBalance(country));
            publicFunds.put(country, publicBalance(country) - capital);
            Business business=new Business(id,country,job(kind),capital);
            for(Good good:Good.values())if(good.admitted(kind)&&!good.pressSupply())business.stock.put(good,good.workshopSupply()?0:16);
            businesses.put(id,business);
        }
        if(kind.equals("TRAINING_CENTER")||kind.equals("ACADEMY")){
            property.grade=city==0?Grade.B:Grade.D;
            property.equipment.addAll(Set.of(Equipment.GRAVITY,Equipment.ENDURANCE,Equipment.POWER_TEST));
            if(city==0)property.equipment.addAll(Set.of(Equipment.SIMULATION,Equipment.LABORATORY));
        }
        int units=kind.equals("APARTMENT")?12:kind.equals("HOUSE")&&(id.endsWith("/1")||nativeHome)?1:0;
        for(int unit=0;unit<units&&households.size()<MAX_HOUSEHOLDS&&civilians.size()<=MAX_CIVILIANS-2;unit++){
            UUID householdId = identity("household:" + id+":"+unit);
            List<UUID> members = new ArrayList<>();
            for (int index = 0; index < 2; index++) {
                UUID citizenId = identity("civilian:" + id + ":"+unit+":" + index); members.add(citizenId);
                int seed = Math.floorMod(citizenId.hashCode(), 100_000);
                long grant = Math.min(200, publicBalance(country));
                publicFunds.put(country, publicBalance(country) - grant);
                civilians.put(citizenId, new Civilian(citizenId, householdId, firstName(seed) + " " + surname(seed / 13), id,
                        country, city, 21 + seed % 45, seed % 11 == 0 ? Job.STUDENT : Job.CLERK, grant));
            }
            households.put(householdId, new Household(householdId, id, members));
            if(unit==0)property.owner = new Owner(OwnerKind.CIVILIAN, members.getFirst());
            property.listed = false;property.guests.addAll(members);
        }
        changed(); return true;
    }

    private static boolean nativeHomeId(String id){return id!=null&&id.matches("native-building/[a-f0-9]{64}");}
    /** Registration/readback checks the original founding membership, not
     * today's jobs, health or wealth. This read cannot refill grants, invent
     * residents, import a native shopkeeper or materialize an entity. */
    public boolean nativeHomeFounded(String facility){
        if(!nativeHomeId(facility))return false;
        var property=properties.get(facility);if(property==null||!property.kind.equals("HOUSE"))return false;
        var householdId=identity("household:"+facility+":0");var household=households.get(householdId);
        var expected=List.of(identity("civilian:"+facility+":0:0"),identity("civilian:"+facility+":0:1"));
        return household!=null&&household.home().equals(facility)&&household.members().equals(expected)
                &&expected.stream().allMatch(id->{var person=civilians.get(id);return person!=null
                    &&person.household.equals(householdId)&&person.home.equals(facility)
                    &&person.country==property.country&&person.city==property.city;});
    }
    /** Reserve existing household savings, without changing its current home,
     * members, location, deed or the public construction budget. */
    boolean reserveHousing(Household household,String facility,int country,int city,long cycle){
        return reserveHousing(household,facility,country,city,cycle,null);
    }
    boolean housingPossible(Household household,String facility,int country,int city,String reservationFingerprint){
        return housingContributions(household,facility,country,city,reservationFingerprint)!=null;
    }
    private Map<UUID,Long> housingContributions(Household household,String facility,int country,int city,String reservationFingerprint){
        if(reconstructionCommit||housing(facility)!=null||development(facility)!=null||!commissionedDevelopment(country,city)
                ||housingReservations().size()>=MAX_HOUSING_RESERVATIONS
                ||household==null||properties.containsKey(facility)||!DevelopmentSiteIdentity.matches(facility,true,country,city)
                ||!DevelopmentSiteIdentity.reservation(facility,reservationFingerprint)
                ||!publicFunds.containsKey(country)||!household.equals(households.get(household.id())))return null;
        if(housingReservations().stream().anyMatch(h->h.household.equals(household.id())
                ||h.members.stream().anyMatch(household.members()::contains)))return null;
        var origin=properties.get(household.home());
        if(origin==null||!origin.kind.equals("APARTMENT")||origin.country!=country||origin.city!=city
                ||origin.owner.kind()!=OwnerKind.CIVILIAN||household.members().contains(origin.owner.id())
                ||origin.renter!=null||origin.version==Long.MAX_VALUE||!origin.guests.containsAll(household.members())
                ||households.values().stream().filter(h->h.home().equals(origin.id)).count()<2
                ||properties.values().stream().anyMatch(p->RESIDENTIAL.contains(p.kind)&&p.owner.kind()==OwnerKind.CIVILIAN&&household.members().contains(p.owner.id())))return null;
        var contributions=new LinkedHashMap<UUID,Long>();long remaining=price("HOUSE");
        for(UUID id:household.members().stream().sorted().toList()){
            var member=civilians.get(id);if(member==null||member.health<=0||!member.household.equals(household.id())
                    ||!member.home.equals(origin.id)||member.country!=country||member.city!=city)return null;
            long value=Math.min(remaining,Math.max(0,member.gold-100));if(value>0){contributions.put(id,value);remaining-=value;}
        }
        return remaining==0?Map.copyOf(contributions):null;
    }
    boolean reserveHousing(Household household,String facility,int country,int city,long cycle,String reservationFingerprint){
        if(cycle<0)return false;
        var contributions=housingContributions(household,facility,country,city,reservationFingerprint);
        if(contributions==null)return false;
        var origin=properties.get(household.home());
        var demand=new HousingReservation(household.id(),origin.id,facility,origin.version,cycle,household.members(),contributions,reservationFingerprint);
        for(var contribution:contributions.entrySet())civilians.get(contribution.getKey()).gold-=contribution.getValue();
        if(housing==null)housing=demand;else additionalHousing.put(facility,demand);
        changed();return true;
    }
    boolean housingApplicantIntact(){return housingApplicantIntact(housing);}
    boolean housingApplicantIntact(String facility){return housingApplicantIntact(housing(facility));}
    boolean housingApplicantIntact(HousingReservation reservation){
        if(reservation==null||housing(reservation.facility)!=reservation)return false;
        var family=households.get(reservation.household);var origin=properties.get(reservation.origin);
        return family!=null&&origin!=null&&family.members().equals(reservation.members)&&family.home().equals(reservation.origin)&&origin.version==reservation.originVersion
                &&origin.owner.kind()==OwnerKind.CIVILIAN&&!family.members().contains(origin.owner.id())
                &&origin.renter==null&&origin.guests.containsAll(family.members())
                &&family.members().stream().map(civilians::get).allMatch(c->c!=null&&c.health>0&&c.home.equals(reservation.origin));
    }
    boolean canCommissionHousing(String facility,int country,int city){
        var reservation=housing(facility);
        return !reconstructionCommit&&reservation!=null&&!reservation.purchased&&housingApplicantIntact(reservation)
                &&properties.get(reservation.origin).country==country&&properties.get(reservation.origin).city==city
                &&commissionedDevelopment(country,city)&&publicBalance(country)<=MAX_MONEY-reservation.price;
    }
    boolean settleHousingDeed(){return housing!=null&&settleHousingDeed(housing.facility);}
    boolean settleHousingDeed(String facility){
        var reservation=housing(facility);
        if(reservation==null||reservation.purchased)return false;var property=properties.get(reservation.facility);var family=households.get(reservation.household);
        if(property==null||!property.kind.equals("HOUSE")||!canCommissionHousing(property.id,property.country,property.city)
                ||!property.owner.equals(Owner.publicOwner(property.country))||!property.listed||property.renter!=null
                ||property.version!=0||!property.guests.isEmpty())return false;
        publicFunds.put(property.country,publicBalance(property.country)+reservation.price);reservation.purchased=true;
        property.owner=new Owner(OwnerKind.CIVILIAN,family.members().getFirst());property.listed=false;property.locked=true;
        property.guests.addAll(family.members());property.version++;reservation.deedVersion=property.version;changed();return true;
    }
    boolean completeHousingOccupancy(long cycle,Set<UUID> witnessed){return housing!=null&&completeHousingOccupancy(housing.facility,cycle,witnessed);}
    boolean completeHousingOccupancy(String facility,long cycle,Set<UUID> witnessed){
        var reservation=housing(facility);
        if(reconstructionCommit||reservation==null||!reservation.purchased||reservation.occupied||!housingApplicantIntact(reservation)||cycle<reservation.openedCycle)return false;
        var family=households.get(reservation.household);var property=properties.get(reservation.facility);var origin=properties.get(reservation.origin);
        if(!Set.copyOf(family.members()).equals(witnessed)||property==null||property.version!=reservation.deedVersion
                ||!property.owner.equals(new Owner(OwnerKind.CIVILIAN,family.members().getFirst()))||property.renter!=null
                ||!property.guests.containsAll(family.members())||origin.version==Long.MAX_VALUE)return false;
        for(UUID id:family.members()){
            var member=civilians.get(id);if(member.trip!=null||!member.destination.isEmpty()||!member.location.equals(property.id))return false;
        }
        for(UUID id:family.members())civilians.get(id).home=property.id;
        households.put(family.id(),new Household(family.id(),property.id,family.members()));
        // This known household departure changes the apartment's guest set.
        // Preserve other already validated household applications on that same
        // unchanged deed; unrelated owner/permission mutations remain holds.
        var siblings=housingReservations().stream().filter(other->other!=reservation&&!other.occupied
                &&other.origin.equals(origin.id)&&housingApplicantIntact(other)).toList();
        origin.guests.removeAll(family.members());origin.version++;
        for(var other:siblings)other.originVersion=origin.version;
        reservation.occupied=true;reservation.occupancyCycle=cycle;changed();return true;
    }

    public boolean spendCivilian(UUID id, long amount) {
        Civilian c = civilians.get(id); if (c == null || amount < 0 || amount > c.gold || externalOutflow > MAX_MONEY-amount) return false;
        c.gold -= amount; externalOutflow = Math.addExact(externalOutflow, amount); changed(); return true;
    }
    public boolean creditCivilian(UUID id, long amount) {
        Civilian c = civilians.get(id); if (c == null || amount < 0 || amount > MAX_MONEY - c.gold || externalInflow > MAX_MONEY-amount) return false;
        c.gold += amount; externalInflow = Math.addExact(externalInflow, amount); changed(); return true;
    }
    /** Stable transport payer identity; the original facility and business own
     * the cash. This does not allocate a second wallet or a civilian. */
    public static UUID businessAccount(String facility) { return identity("business:" + key(facility)); }
    public Business businessAccount(UUID account) {
        if (account == null || infrastructureFingerprint.isEmpty()) return null;
        Business found = null;
        for (Business candidate : businesses.values()) if (businessAccount(candidate.facility).equals(account)) {
            Property property = properties.get(candidate.facility);
            if (found != null || property == null || property.country != candidate.country) return null;
            found = candidate;
        }
        return found;
    }
    public long balanceBusiness(UUID account) {
        Business business = businessAccount(account); return business == null ? 0 : business.cash;
    }
    public boolean canSpendBusiness(UUID account, long amount) {
        Business business = businessAccount(account);
        return business != null && changes < Long.MAX_VALUE && amount >= 0
                && amount <= business.cash && externalOutflow <= MAX_MONEY - amount;
    }
    public boolean spendBusiness(UUID account, long amount) {
        if (!canSpendBusiness(account, amount)) return false;
        Business business = businessAccount(account);
        business.cash -= amount; externalOutflow += amount; changed(); return true;
    }
    public boolean canCreditBusiness(UUID account, long amount) {
        Business business = businessAccount(account);
        return business != null && changes < Long.MAX_VALUE && amount >= 0 && amount <= MAX_MONEY - business.cash
                && externalInflow <= MAX_MONEY - amount;
    }
    /** A closed shop still owns its refund; current retail admission is not a
     * condition for returning this exact original account's unused fare. */
    public boolean creditBusiness(UUID account, long amount) {
        if (!canCreditBusiness(account, amount)) return false;
        Business business = businessAccount(account);
        business.cash += amount; externalInflow += amount; changed(); return true;
    }
    public boolean spendPublic(int country, long amount) {
        if (!publicFunds.containsKey(country) || amount < 0 || amount > publicBalance(country) || externalOutflow > MAX_MONEY-amount) return false;
        publicFunds.put(country, publicBalance(country) - amount); externalOutflow = Math.addExact(externalOutflow, amount); changed(); return true;
    }
    public boolean creditPublic(int country, long amount) {
        if (!publicFunds.containsKey(country) || amount < 0 || amount > MAX_MONEY - publicBalance(country) || externalInflow > MAX_MONEY-amount) return false;
        publicFunds.put(country, publicBalance(country) + amount); externalInflow = Math.addExact(externalInflow, amount); changed(); return true;
    }
    public long totalGold() {
        long total = 0;
        for (long balance : publicFunds.values()) total = Math.addExact(total, balance);
        for (Civilian c : civilians.values()) total = Math.addExact(total, c.gold);
        for (Business b : businesses.values()) total = Math.addExact(total, b.cash);
        for(var job:repairs.values())total=Math.addExact(total,job.repairEscrow);
        for(var project:developments())total=Math.addExact(total,project.escrow);
        for(var reservation:housingReservations())total=Math.addExact(total,reservation.heldGold());
        return total;
    }
    /** Each actual completed work day pays once, from an existing funded employer. */
    public boolean payWork(UUID id, long cycle) {
        Civilian c = civilians.get(id); if (c == null || cycle <= c.lastPaidCycle || c.routine != Routine.WORKING || c.health <= 0) return false;
        Business b = businesses.get(c.workplace); if (b == null || !b.employees.contains(id)) return false;
        c.lastPaidCycle = cycle;
        long wage = Math.min(wage(c.job), Math.min(b.cash, MAX_MONEY - c.gold));
        if (wage > 0) {
            b.cash -= wage; c.gold += wage; b.totalWages = Math.addExact(b.totalWages, wage);
            c.lastWageCycle = cycle;
        }
        changed(); return wage > 0;
    }
    /** No grant, old attempt marker or other employee's wages qualify this
     * worker. Missing legacy receipts wait for the next actual funded wage;
     * they never replay an already attempted salary or debit another account. */
    public boolean hasFundedWork(UUID id,long cycle) {
        var person=civilians.get(id);
        return cycle>=0&&person!=null&&person.lastWageCycle!=null
                &&person.lastWageCycle==cycle&&person.lastPaidCycle==cycle;
    }
    static final long NECESSITIES_COST=8;
    private enum NecessityBasket { BREAD, MIXED }
    /** Read-only admission shared by shopping destinations and actual settlement.
     * An offer is not a reservation: arrival must recheck the original stock. */
    private NecessityBasket necessitiesBasket(UUID id,String facility,long cycle){
        Civilian c=civilians.get(id);Business b=businesses.get(facility);Property p=properties.get(facility);
        long cost=NECESSITIES_COST;
        if(c==null||b==null||p==null||c.health<=0||cycle<0||c.lastNeedsCycle>=cycle||c.gold<cost
                ||b.cash>MAX_MONEY-cost||b.totalSales>Long.MAX_VALUE-cost
                ||!Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(p.kind)
                ||!p.mayEnter(id,cycle)||ordinaryRetailRepairPending(facility))return null;
        if(2*Good.BREAD.price()==cost&&b.stock.getOrDefault(Good.BREAD,0)>=2)return NecessityBasket.BREAD;
        if(Good.APPLE.price()+Good.BAKED_POTATO.price()==cost
                &&b.stock.getOrDefault(Good.APPLE,0)>=1&&b.stock.getOrDefault(Good.BAKED_POTATO,0)>=1)return NecessityBasket.MIXED;
        return null;
    }
    boolean canPurchaseNecessities(UUID id,String facility,long cycle){return necessitiesBasket(id,facility,cycle)!=null;}
    /** Daily necessities consume the same finite food stock offered to players.
     * No sale, partial basket or daily receipt on shortage. */
    public boolean purchaseNecessities(UUID id,String facility,long cycle){
        var basket=necessitiesBasket(id,facility,cycle);if(basket==null)return false;
        Civilian c=civilians.get(id);Business b=businesses.get(facility);long cost=NECESSITIES_COST;
        if(basket==NecessityBasket.BREAD)b.stock.put(Good.BREAD,b.stock.get(Good.BREAD)-2);
        else{
            b.stock.put(Good.APPLE,b.stock.get(Good.APPLE)-1);
            b.stock.put(Good.BAKED_POTATO,b.stock.get(Good.BAKED_POTATO)-1);
        }
        c.gold-=cost;b.cash+=cost;b.totalSales+=cost;c.lastNeedsCycle=cycle;changed();return true;
    }
    public boolean employ(UUID id, String business) {
        Civilian c = civilians.get(id); Business b = businesses.get(business);
        if (c == null || b == null || !c.workplace.isEmpty() || b.employees.size() >= 8 || c.country != b.country
                || c.job == Job.STUDENT || c.job == Job.RETIRED) return false;
        c.workplace = business; c.job = b.job; b.employees.add(id); changed(); return true;
    }
    /** Read-only original employee eligibility. The Food shipment owns the
     * exclusive reservation; this predicate creates no assignment or worker. */
    public boolean regionalFreightEmployee(UUID id,String facility){
        Civilian person=civilians.get(id);Business business=businesses.get(facility);Property property=properties.get(facility);
        if(person==null||business==null||property==null||infrastructureFingerprint.isEmpty()
                ||!business.employees.contains(id)||!facility.equals(person.workplace)||!facility.equals(person.location)
                ||person.country!=property.country||person.city!=property.city||business.country!=property.country
                ||!(Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(property.kind)&&Set.of(Job.CLERK,Job.COOK).contains(person.job)
                    ||property.kind.equals("WORKSHOP")&&person.job==Job.ENGINEER)||person.job!=business.job
                ||person.health<16||person.recoveryUntil>=0||person.trip!=null||!person.destination.isEmpty()
                ||person.routine!=Routine.WORKING||person.lastPaidCycle<0||person.position==null
                ||property.locked||property.listed||property.renter!=null
                ||repairs.values().stream().anyMatch(job->job.facility.equals(facility)&&!job.complete()))return false;
        return incidents.values().stream().noneMatch(incident->incident.status!=IncidentStatus.CLOSED
                    &&(incident.workers.contains(id)||incident.affected.contains(id)))
                &&trainingSessions.values().stream().noneMatch(session->session.actor().equals(id));
    }
    public enum FoodSupplyAuthority { LEGACY_ABSTRACT, FINITE_DELIVERY_ONLY }
    /** Trusted server enrollment only after physical mapping and supplier
     * admission. Retains existing stock and accounts. Binding is deliberately
     * one-way: an outage, absent supplier or restart must not restore abstract
     * food generation. A separate qualified migration is needed to rebind. */
    public boolean bindFiniteFoodSupplier(String facility,String supplier){
        if(!mayBindFiniteFoodSupplier(facility,supplier))return false;
        var b=businesses.get(facility);
        if(b.finiteFoodSupplier==null){b.finiteFoodSupplier=supplier;changed();}
        return true;
    }
    /** Read-only enrollment preflight; uses the same one-way rules as binding. */
    public boolean mayBindFiniteFoodSupplier(String facility,String supplier){
        var b=businesses.get(facility);var p=properties.get(facility);
        if(b==null||p==null||b.country!=p.country||infrastructureFingerprint.isEmpty()
                ||supplier==null||supplier.isBlank()||supplier.length()>128||supplier.chars().anyMatch(c->c<32)
                ||supplier.equals(facility)||!Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(p.kind))return false;
        if(b.finiteFoodSupplier!=null)return b.finiteFoodSupplier.equals(supplier);
        if(p.locked||p.listed||p.renter!=null||ordinaryRetailRepairPending(facility)
                ||b.lastFoodIntake!=null&&!supplier.equals(b.lastFoodIntake.source()))return false;
        return true;
    }
    public boolean hasFiniteFoodSupplier(String facility,String supplier){
        var b=businesses.get(facility);
        return b!=null&&supplier!=null&&supplier.equals(b.finiteFoodSupplier);
    }
    private static final int SUPPLY_TARGET=32,SUPPLY_BATCH=8,SUPPLY_CAPACITY=64;
    private static int supplyDeficit(Business business,Good good){
        return Math.min(SUPPLY_BATCH,Math.max(0,SUPPLY_TARGET-business.stock.getOrDefault(good,0)));
    }
    /** Read-only maximum intake per eligible food item. This is a deficit,
     * not an order or reservation: the future delivery owner must account for
     * incoming shipments, current stock, price, funding, and site readiness. */
    public Map<Good,Integer> foodSupplyDemand(String facility){
        Business b=businesses.get(facility);Property p=properties.get(facility);
        if(b==null||p==null||b.cash<=0||ordinaryRetailRepairPending(facility))return Map.of();
        Map<Good,Integer> demand=new LinkedHashMap<>();
        for(Good good:Good.values())if(good.foodSupply()&&good.admitted(p.kind)){
            int needed=supplyDeficit(b,good);if(needed>0)demand.put(good,needed);
        }
        return Map.copyOf(demand);
    }
    /** Source ledger shipment sequence is globally increasing at dispatch.
     * The future bridge must bind the exact source manifest, use one outstanding
     * shipment per destination, and reconcile its acknowledgement before issuing
     * a newer one. Never accept a client-supplied or independently minted receipt. */
    public record FoodIntakeReceipt(long shipmentSequence,String source,String destination,Good good,int quantity,long payment){
        public FoodIntakeReceipt {
            source=key(source);destination=key(destination);Objects.requireNonNull(good);
            if(shipmentSequence<=0||!good.foodSupply()||quantity<1||quantity>SUPPLY_BATCH
                    ||payment<=0||payment>100_000L*quantity)throw new IllegalArgumentException("Invalid finite food intake");
        }
    }
    public enum FoodIntakeResult { ACCEPTED, ALREADY_ACCEPTED, REJECTED }
    /** Receiver-side settlement for the future combined-source shipment owner.
     * Its caller must validate the actual reserved source item, price, mapped
     * destination, arrival and commissioned site, and retain the reservation
     * until acknowledgement. This method cannot authenticate another ledger.
     * Stock, external payment and receipt change together in the city save.
     * Exact latest receipt retries are idempotent; older/mismatched ones fail.
     * Cross-save crash recovery must be established before any runtime caller. */
    public FoodIntakeResult quoteFoodIntake(FoodIntakeReceipt receipt,FoodSupplyAuthority authority){
        if(receipt==null||authority!=FoodSupplyAuthority.FINITE_DELIVERY_ONLY)return FoodIntakeResult.REJECTED;
        Business b=businesses.get(receipt.destination());Property p=properties.get(receipt.destination());
        if(b==null||p==null||b.country!=p.country||!receipt.good().admitted(p.kind)
                ||b.finiteFoodSupplier!=null&&!b.finiteFoodSupplier.equals(receipt.source()))return FoodIntakeResult.REJECTED;
        var previous=b.lastFoodIntake;
        if(previous!=null){
            if(previous.equals(receipt))return FoodIntakeResult.ALREADY_ACCEPTED;
            if(receipt.shipmentSequence()<=previous.shipmentSequence())return FoodIntakeResult.REJECTED;
        }
        // A live latest receipt must never name a second destination.
        // The source owner remains responsible for all older consumed manifests.
        if(businesses.values().stream().anyMatch(other->other.lastFoodIntake!=null
                &&other.lastFoodIntake.shipmentSequence()==receipt.shipmentSequence()))return FoodIntakeResult.REJECTED;
        if(p.locked||p.listed||p.renter!=null||ordinaryRetailRepairPending(p.id)
                ||supplyDeficit(b,receipt.good())<receipt.quantity()||b.cash<receipt.payment()
                ||externalOutflow>MAX_MONEY-receipt.payment())return FoodIntakeResult.REJECTED;
        return FoodIntakeResult.ACCEPTED;
    }
    public FoodIntakeResult settleFoodIntake(FoodIntakeReceipt receipt,FoodSupplyAuthority authority){
        var result=quoteFoodIntake(receipt,authority);
        if(result!=FoodIntakeResult.ACCEPTED)return result;
        Business b=businesses.get(receipt.destination());
        b.cash-=receipt.payment();externalOutflow+=receipt.payment();
        b.stock.put(receipt.good(),b.stock.getOrDefault(receipt.good(),0)+receipt.quantity());
        b.lastFoodIntake=receipt;changed();return FoodIntakeResult.ACCEPTED;
    }

    public static final int FINITE_GOODS_VERSION=1;
    public enum FiniteGoodsOwner { FOOD_ECONOMY, MUNICIPAL_RECOVERY }
    /** Namespace and original source identity are inseparable. An adapter
     * must use its existing saved source, never a new inventory or sequence. */
    public record FiniteGoodsSupplier(int version,FiniteGoodsOwner owner,String source){
        public FiniteGoodsSupplier {
            if(version!=FINITE_GOODS_VERSION)throw new IllegalArgumentException("Unsupported finite goods supplier version");
            Objects.requireNonNull(owner);source=key(source);
        }
    }
    /** Explicit trusted-server authority for one original mapped receiver and
     * one non-food good. This is not a command payload or a saved enrollment;
     * the first proven intake establishes the actual one-way binding. */
    public record FiniteGoodsAdmission(String infrastructure,String destination,Good good,FiniteGoodsSupplier supplier){
        public FiniteGoodsAdmission {
            if(infrastructure==null||!infrastructure.matches("[a-f0-9]{64}"))
                throw new IllegalArgumentException("Invalid finite goods infrastructure");
            destination=key(destination);Objects.requireNonNull(good);Objects.requireNonNull(supplier);
            if(good.foodSupply()||destination.equals(supplier.source()))
                throw new IllegalArgumentException("Invalid finite goods admission");
        }
        public boolean matches(FiniteGoodsIntakeReceipt receipt){
            return receipt!=null&&destination.equals(receipt.destination())&&good==receipt.good()&&supplier.equals(receipt.supplier());
        }
    }
    /** Exact original-source manifest. Sequence is strictly increasing across
     * every good and receiver for this typed supplier. The source must serialize
     * its outstanding intake and retain its exact acknowledgement. */
    public record FiniteGoodsIntakeReceipt(int version,long sequence,FiniteGoodsSupplier supplier,
                                           String destination,Good good,String commodity,int quantity,long payment){
        public FiniteGoodsIntakeReceipt {
            Objects.requireNonNull(supplier);destination=key(destination);Objects.requireNonNull(good);
            if(version!=FINITE_GOODS_VERSION||sequence<=0||good.foodSupply()||!good.item().equals(commodity)
                    ||destination.equals(supplier.source())||quantity<1||quantity>SUPPLY_BATCH
                    ||payment<=0||payment>100_000L*quantity)
                throw new IllegalArgumentException("Invalid finite goods intake");
        }
        public FiniteGoodsIntakeReceipt(long sequence,FiniteGoodsSupplier supplier,String destination,Good good,int quantity,long payment){
            this(FINITE_GOODS_VERSION,sequence,supplier,destination,good,good.item(),quantity,payment);
        }
    }
    public enum FiniteGoodsIntakeResult { ACCEPTED, ALREADY_ACCEPTED, REJECTED }

    public boolean hasFiniteGoodsSupplier(String facility,Good good,FiniteGoodsSupplier supplier){
        Business business=businesses.get(facility);
        var receipt=business==null?null:business.finiteGoodsIntakes.get(good);
        return receipt!=null&&receipt.supplier().equals(supplier);
    }
    /** A watermark derived from original receipt owners, not another ledger.
     * Keeping the latest receipt for every bound good makes it monotonic even
     * after earlier receipts are replaced. Source namespaces cannot collide. */
    public FiniteGoodsIntakeReceipt latestFiniteGoodsIntake(FiniteGoodsSupplier supplier){
        if(supplier==null)return null;
        FiniteGoodsIntakeReceipt latest=null;
        for(Business business:businesses.values())for(var receipt:business.finiteGoodsIntakes.values()){
            if(receipt.supplier().equals(supplier)&&(latest==null||receipt.sequence()>latest.sequence()))latest=receipt;
        }
        return latest;
    }
    private boolean finiteGoodsReceiver(FiniteGoodsAdmission admission){
        if(admission==null||!infrastructureFingerprint.equals(admission.infrastructure()))return false;
        Business business=businesses.get(admission.destination());Property property=properties.get(admission.destination());
        if(business==null||property==null||business.country!=property.country||!admission.good().admitted(property.kind))return false;
        var previous=business.finiteGoodsIntakes.get(admission.good());
        return previous==null||previous.supplier().equals(admission.supplier());
    }
    private boolean finiteGoodsPremisesOpen(String facility){
        Property property=properties.get(facility);
        return property!=null&&!property.locked&&!property.listed&&property.renter==null
                &&repairs.values().stream().noneMatch(job->job.facility.equals(facility)&&!job.complete());
    }
    /** Read-only bounded demand. An offer or absent source never enrolls a
     * receiver. Actual stock, funding, premises and admission are rechecked at
     * settlement; a source may offer fewer units than this deficit. */
    public int finiteGoodsSupplyDemand(FiniteGoodsAdmission admission){
        if(!finiteGoodsReceiver(admission)||!finiteGoodsPremisesOpen(admission.destination()))return 0;
        Business business=businesses.get(admission.destination());
        return business.cash>0?supplyDeficit(business,admission.good()):0;
    }
    /** Trusted receiver-side preflight only. The bounded coordinator must also
     * verify the exact finite cargo, physical arrival and both primary saves.
     * This owner cannot authenticate another save or independently mint proof. */
    public FiniteGoodsIntakeResult quoteFiniteGoodsIntake(FiniteGoodsIntakeReceipt receipt,FiniteGoodsAdmission admission){
        if(admission==null||!admission.matches(receipt)||!finiteGoodsReceiver(admission))return FiniteGoodsIntakeResult.REJECTED;
        Business business=businesses.get(receipt.destination());
        var previous=business.finiteGoodsIntakes.get(receipt.good());
        if(receipt.equals(previous))return FiniteGoodsIntakeResult.ALREADY_ACCEPTED;
        if(changes==Long.MAX_VALUE)return FiniteGoodsIntakeResult.REJECTED;
        var latest=latestFiniteGoodsIntake(receipt.supplier());
        if(latest!=null&&receipt.sequence()<=latest.sequence())return FiniteGoodsIntakeResult.REJECTED;
        // An original reserved first batch may arrive after legacy restock has
        // reached the order target. Accept within the existing physical stock
        // bound; do not strand paid-ready cargo merely because demand changed.
        if(!finiteGoodsPremisesOpen(receipt.destination())
                ||business.stock.getOrDefault(receipt.good(),0)>SUPPLY_CAPACITY-receipt.quantity()
                ||business.cash<receipt.payment()||externalOutflow>MAX_MONEY-receipt.payment())return FiniteGoodsIntakeResult.REJECTED;
        return FiniteGoodsIntakeResult.ACCEPTED;
    }
    /** Stock, original cash, outbound payment, receipt and first enrollment
     * change together in the existing city save. Only this delivered good loses
     * abstract restock. Source acknowledgement must wait for a durable readback.
     * Exact retries remain idempotent through outages; old or altered receipts
     * cannot be replayed into another good or destination. */
    public FiniteGoodsIntakeResult settleFiniteGoodsIntake(FiniteGoodsIntakeReceipt receipt,FiniteGoodsAdmission admission){
        var result=quoteFiniteGoodsIntake(receipt,admission);
        if(result!=FiniteGoodsIntakeResult.ACCEPTED)return result;
        Business business=businesses.get(receipt.destination());
        business.cash-=receipt.payment();externalOutflow+=receipt.payment();
        business.stock.put(receipt.good(),business.stock.getOrDefault(receipt.good(),0)+receipt.quantity());
        business.finiteGoodsIntakes.put(receipt.good(),receipt);changed();
        return FiniteGoodsIntakeResult.ACCEPTED;
    }
    /** Existing worlds on the isolated Citylife lane retain legacy replenishment. */
    public boolean restock(String facility,long cycle){
        return restock(facility,cycle,FoodSupplyAuthority.LEGACY_ABSTRACT);
    }
    /** The existing daily supplier/dividend checkpoint remains the only
     * clock. Finite-delivery mode must never create or charge for food;
     * non-food replenishment remains legacy until that exact good has a
     * successful finite-source intake. Dividends remain independent. */
    public boolean restock(String facility,long cycle,FoodSupplyAuthority authority){
        Objects.requireNonNull(authority);
        Business b=businesses.get(facility);Property p=properties.get(facility);
        if(b==null||p==null||cycle<=b.lastRestockCycle||cycle<0
                ||(!Set.of("WORKSHOP","SHOP","SUPERMARKET","RESTAURANT").contains(p.kind)))return false;
        b.lastRestockCycle=cycle;boolean supplied=false;
        for(Good good:Good.values()){
            if(!good.admitted(p.kind)||b.finiteGoodsIntakes.containsKey(good)||good.foodSupply()
                    &&(b.finiteFoodSupplier!=null||authority==FoodSupplyAuthority.FINITE_DELIVERY_ONLY))continue;
            int units=(int)Math.min(supplyDeficit(b,good),b.cash/good.supplierPrice());
            long price=units*good.supplierPrice();if(units==0||publicBalance(b.country)>MAX_MONEY-price)continue;
            b.cash-=price;publicFunds.put(b.country,publicBalance(b.country)+price);b.stock.put(good,b.stock.getOrDefault(good,0)+units);supplied=true;
        }
        // The existing saved daily restock checkpoint also bounds profit distributions.
        // Preserve a working capital reserve; a private owner receives only real cash.
        if(p.owner.kind()==OwnerKind.CIVILIAN){
            Civilian owner=civilians.get(p.owner.id());
            if(owner!=null&&owner.health>0&&b.cash>5000){
                long dividend=Math.min(100,Math.min((b.cash-5000)/10,MAX_MONEY-owner.gold));
                if(dividend>0){b.cash-=dividend;owner.gold+=dividend;}
            }
        }
        changed();return supplied;
    }

    /** An unlocked civic or operating civilian workshop may share its existing
     * installed city bay with assigned native specialists. A deed is not a
     * grant to install machines or to consume the owner's stock. */
    public boolean sharedNativeWorkshop(String facility){
        Property p=properties.get(facility);Business b=businesses.get(facility);
        if(p==null||b==null||!"WORKSHOP".equals(p.kind)||b.country!=p.country
                ||p.locked||p.listed||p.renter!=null)return false;
        if(p.owner.equals(Owner.publicOwner(p.country)))return true;
        if(p.owner.kind()!=OwnerKind.CIVILIAN)return false;
        Civilian owner=civilians.get(p.owner.id());
        return owner!=null&&owner.health>0&&owner.country==p.country&&owner.city==p.city
            &&facility.equals(owner.workplace)&&b.employees.contains(owner.id);
    }

    /** An existing employee can buy the commercial property and its existing company.
     * The capital is retained by the company, not paid to a second fictitious owner. */
    public boolean tryAcquireBusiness(UUID actor,String facility){
        Civilian c=civilians.get(actor);Business b=businesses.get(facility);Property p=properties.get(facility);
        if(c==null||b==null||p==null||!Set.of("WORKSHOP","SHOP","SUPERMARKET","RESTAURANT").contains(p.kind)
                ||p.owner.kind()!=OwnerKind.PUBLIC||p.locked||p.listed||p.renter!=null||p.version==Long.MAX_VALUE
                ||ordinaryRetailRepairPending(facility)
                ||repairs.values().stream().anyMatch(job->job.repairCargo!=null&&job.repairCargo.supplier().equals(facility))
                ||c.health<=0||c.routine!=Routine.WORKING||c.trip!=null||!facility.equals(c.workplace)||!facility.equals(c.location)
                ||c.country!=p.country||c.city!=p.city||!b.employees.contains(actor)
                ||properties.values().stream().anyMatch(other->other.owner.kind()==OwnerKind.CIVILIAN
                    &&other.owner.id().equals(actor)&&Set.of("WORKSHOP","SHOP","SUPERMARKET","RESTAURANT").contains(other.kind)))return false;
        if(b.cash>MAX_MONEY-1000)return false;
        long price=1000+b.cash;
        if(c.gold<price+100||publicBalance(p.country)>MAX_MONEY-price)return false;
        c.gold-=price;publicFunds.put(p.country,publicBalance(p.country)+price);
        p.owner=new Owner(OwnerKind.CIVILIAN,actor);p.version++;changed();return true;
    }
    /** A ready public shop's real existing stock; no duplicate dynamic-item inventory. */
    public long pressSupplyQuote(String facility,Good substrate,boolean display,boolean publicFunded){
        Property p=properties.get(facility);Business b=businesses.get(facility);
        if(p==null||b==null||!p.kind.equals("SHOP")||p.owner.kind()!=OwnerKind.PUBLIC||p.renter!=null
                ||(display?substrate!=Good.PRESS_MAP:substrate!=Good.PRESS_PAPER&&substrate!=Good.PRESS_BOOK))return -1;
        if(b.stock.getOrDefault(substrate,0)<1||b.stock.getOrDefault(Good.PRESS_INK,0)<1
                ||display&&b.stock.getOrDefault(Good.PRESS_FRAME,0)<1)return -1;
        long cost=substrate.price()+Good.PRESS_INK.price()+(display?Good.PRESS_FRAME.price():0);
        if(b.cash>MAX_MONEY-cost||b.totalSales>Long.MAX_VALUE-cost
                ||(publicFunded?publicBalance(p.country)<cost:externalInflow>MAX_MONEY-cost))return -1;
        return cost;
    }
    /** Server transaction caller has already verified the native reporter's external wallet.
     * Publicly funded displays transfer within this same city ledger. */
    public boolean commitPressSupply(String facility,Good substrate,boolean display,boolean publicFunded,long expected){
        if(expected<=0||pressSupplyQuote(facility,substrate,display,publicFunded)!=expected)return false;
        Business b=businesses.get(facility);Property p=properties.get(facility);
        b.stock.put(substrate,b.stock.get(substrate)-1);
        b.stock.put(Good.PRESS_INK,b.stock.get(Good.PRESS_INK)-1);
        if(display)b.stock.put(Good.PRESS_FRAME,b.stock.get(Good.PRESS_FRAME)-1);
        if(publicFunded)publicFunds.put(p.country,publicBalance(p.country)-expected);
        else externalInflow+=expected;
        b.cash+=expected;b.totalSales+=expected;changed();return true;
    }
    public boolean grant(UUID owner, String id, UUID guest, boolean allow) {
        Property p = properties.get(id);
        if (p == null || !p.mayManage(owner) || guest == null || allow && p.guests.size() >= 32 && !p.guests.contains(guest)) return false;
        boolean change = allow ? p.guests.add(guest) : p.guests.remove(guest);
        if (change) { p.version++; changed(); } return change;
    }
    public void trainingReport(TrainingReport report) {
        if (reports.containsKey(report.id())) return;
        while (reports.size() >= MAX_REPORTS) reports.remove(reports.keySet().iterator().next());
        reports.put(report.id(), report); changed();
    }
    public Incident reportIncident(UUID id, IncidentKind kind, int country, int city, String source, Position position, long cycle) {
        Incident old = incidents.get(id); if (old != null) return old;
        if (incidents.size() >= MAX_INCIDENTS) {
            UUID closed = incidents.values().stream().filter(i -> i.status == IncidentStatus.CLOSED).map(i -> i.id).findFirst().orElse(null);
            if (closed == null) return null; incidents.remove(closed);
        }
        Incident incident = new Incident(id, kind, country, city, source, position, cycle); incidents.put(id, incident); changed(); return incident;
    }
    public void resolveNativeIncident(UUID id) { Incident incident = incidents.get(id); if (incident != null && !incident.nativeResolved) { incident.nativeResolved = true; changed(); } }
    public void changed() { changes++; }

    public static long price(String kind) {
        return switch (kind) {
            case "APARTMENT" -> 5_000; case "HOUSE" -> 12_000; case "PENTHOUSE" -> 70_000;
            case "MANSION" -> 110_000; case "ISLAND_ESTATE" -> 250_000; case "GARAGE" -> 8_000;
            case "HANGAR" -> 60_000; case "HELIPAD" -> 35_000; case "TRAINING_CENTER" -> 25_000;
            case "LABORATORY" -> 40_000; default -> 0;
        };
    }
    public static long rent(String kind) { return kind.equals("HOTEL") ? 30 : RESIDENTIAL.contains(kind) ? Math.max(20, price(kind) / 200) : 0; }
    public static long wage(Job job) { return switch (job) { case DOCTOR, RESEARCHER -> 60; case TEACHER, ENGINEER, INSTRUCTOR -> 45; case POLICE, FIREFIGHTER, NURSE, SOLDIER -> 40; case STUDENT, RETIRED -> 0; default -> 30; }; }
    private static Job job(String kind) { return switch (kind) { case "HOSPITAL", "CLINIC" -> Job.DOCTOR; case "SCHOOL", "UNIVERSITY" -> Job.TEACHER; case "WORKSHOP" -> Job.ENGINEER; case "POLICE" -> Job.POLICE; case "MILITARY_BASE" -> Job.SOLDIER; case "RESOURCE_DEPOT" -> Job.RESOURCE_CLERK; case "FIRE_STATION" -> Job.FIREFIGHTER; case "LABORATORY" -> Job.RESEARCHER; case "ACADEMY", "TRAINING_CENTER" -> Job.INSTRUCTOR; case "RESTAURANT" -> Job.COOK; default -> Job.CLERK; }; }
    private static String firstName(int seed) { return List.of("Alex", "Morgan", "Sam", "Taylor", "Jordan", "Avery", "Riley", "Robin", "Casey", "Jamie", "Drew", "Quinn", "Reese", "Cameron", "Skyler", "Rowan").get(Math.floorMod(seed, 16)); }
    private static String surname(int seed) { return List.of("Park", "Silva", "Walker", "Kim", "Rivera", "Chen", "Singh", "Lee", "Brown", "Mori", "Stone", "Reed", "Khan", "Costa", "Woods", "Lin").get(Math.floorMod(seed, 16)); }
    public static UUID identity(String key) { return UUID.nameUUIDFromBytes(("huntersgates:citylife:" + key).getBytes(StandardCharsets.UTF_8)); }
    static String key(String value) { return text(value, 128); }
    static String text(String value, int max) {
        if (value == null || value.isBlank() || value.length() > max || value.chars().anyMatch(c -> c < 32)) throw new IllegalArgumentException("Invalid bounded city life text");
        return value;
    }
    static void geography(int country, int city) { if (country < 0 || country > 31 || city < 0 || city > 8) throw new IllegalArgumentException("Invalid city identity"); }
    static void money(long amount) { if (amount < 0 || amount > MAX_MONEY) throw new IllegalArgumentException("Invalid gold amount"); }
    static void nonnegative(long value) { if (value < 0) throw new IllegalArgumentException("Invalid negative cycle"); }
}
