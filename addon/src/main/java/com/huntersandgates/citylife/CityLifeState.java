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
    public static final long MAX_MONEY = 1_000_000_000_000_000L;
    public static final Set<String> RESIDENTIAL = Set.of("APARTMENT", "HOUSE", "PENTHOUSE", "MANSION", "ISLAND_ESTATE");
    public static final Set<String> PURCHASABLE = Set.of("APARTMENT", "HOUSE", "PENTHOUSE", "MANSION", "ISLAND_ESTATE", "GARAGE", "HANGAR", "HELIPAD", "TRAINING_CENTER", "LABORATORY");
    public static final Set<String> BUSINESS = Set.of("HOTEL", "SHOP", "SUPERMARKET", "RESTAURANT", "CINEMA", "WORKSHOP", "BANK", "DEALERSHIP", "CLINIC", "HOSPITAL", "TRAINING_CENTER", "LABORATORY", "SCHOOL", "UNIVERSITY", "POLICE", "FIRE_STATION", "GOVERNMENT", "ACADEMY", "MILITARY_BASE", "RESOURCE_DEPOT");

    public enum OwnerKind { PUBLIC, CIVILIAN, PLAYER }
    public enum Routine { HOME, COMMUTING, WORKING, STUDYING, SHOPPING, LEISURE, RECOVERING, EVACUATING, SHELTERED, RESPONDING, DECEASED }
    public enum Job { CLERK, TEACHER, DOCTOR, NURSE, ENGINEER, DRIVER, COOK, POLICE, FIREFIGHTER, RESEARCHER, INSTRUCTOR, STUDENT, RETIRED, SOLDIER, RESOURCE_CLERK }
    public enum IncidentKind { GATE_BREAK, ESCAPED_MONSTER, FIRE, ROAD_ACCIDENT }
    public enum IncidentStatus { REPORTED, EVACUATING, RESPONDING, RECOVERY, CLOSED }
    public enum RepairWork { RESTORE_BLOCK, WATER_REFILL, ROAD_CONDUIT_RESTORE }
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
            if((RepairMaterialPolicy.price(item)<=0&&!"minecraft:bucket".equals(item))||cursor<0||cursor>=128
                    ||"minecraft:bucket".equals(item)&&cursor!=0)
                throw new IllegalArgumentException("Invalid repair cargo");
        }
    }
    /** A saved road worksite is tied to one exact country geometry and native
     * source. It is never interpreted as a building-footprint repair. */
    public record ConduitRepairSite(String infrastructure,String roads,String geometry,int country,int fragment,
                                    String source,Position position,String channel){
        public ConduitRepairSite{
            if(infrastructure==null||!infrastructure.matches("[a-f0-9]{64}")||roads==null||!roads.matches("[a-f0-9]{64}")
                    ||geometry==null||!geometry.matches("[a-f0-9]{64}")||country<0||country>31||fragment<0||fragment>=32*65536
                    ||fragment/65536!=country||channel==null||!Set.of("ELECTRICITY","WATER").contains(channel))
                throw new IllegalArgumentException("Invalid original conduit repair site");
            source=key(source);Objects.requireNonNull(position);
        }
        boolean material(String block){
            return channel.equals("WATER")?"minecraft:iron_block".equals(block):Set.of("minecraft:copper_block",
                    "minecraft:exposed_copper","minecraft:weathered_copper","minecraft:oxidized_copper",
                    "minecraft:waxed_copper_block","minecraft:waxed_exposed_copper","minecraft:waxed_weathered_copper","minecraft:waxed_oxidized_copper").contains(block);
        }
    }
    /** A pre-damage claim waits for older actual road work. An empty
     * predecessor means ready for a new native cover inspection, never an
     * exposed legacy write permission. */
    record RoadDeferred(UUID predecessor){}
    public static final class RepairJob {
        final UUID id;
        final String facility;
        final List<RepairBlock> blocks;
        final long observedCycle;
        final RepairWork work;
        final ConduitRepairSite conduitSite;
        RepairCargo roadHeldCargo;
        MunicipalRoadAccessState roadAccess;
        RoadDeferred roadDeferred;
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
        // One empty container physically produced by this completed refill.
        // Before pickup it remains in the original native worksite locker;
        // afterward the existing repairCargo holds it until actual return.
        boolean bucketReturn;
        RepairJob(UUID id,String facility,List<RepairBlock> blocks,long cycle){this(id,facility,blocks,cycle,RepairWork.RESTORE_BLOCK);}
        RepairJob(UUID id,String facility,List<RepairBlock> blocks,long cycle,RepairWork work){
            this(id,facility,blocks,cycle,work,null);
        }
        RepairJob(UUID id,String facility,List<RepairBlock> blocks,long cycle,RepairWork work,ConduitRepairSite conduitSite){
            this.id=Objects.requireNonNull(id);this.facility=key(facility);this.blocks=List.copyOf(blocks);nonnegative(cycle);observedCycle=cycle;
            this.work=Objects.requireNonNull(work);
            this.conduitSite=conduitSite;
            if(blocks.isEmpty()||blocks.size()>128||blocks.stream().map(RepairBlock::position).distinct().count()!=blocks.size())throw new IllegalArgumentException("Invalid reconstruction job");
            if((work==RepairWork.ROAD_CONDUIT_RESTORE)!=(conduitSite!=null)
                    ||conduitSite!=null&&(blocks.size()!=1||!facility.equals(conduitSite.source())
                    ||!blocks.getFirst().position().equals(conduitSite.position())||!conduitSite.material(blocks.getFirst().block())))
                throw new IllegalArgumentException("Road repair requires its exact original cell and authority");
            if(work==RepairWork.WATER_REFILL&&(blocks.size()!=1||!blocks.getFirst().block().equals("minecraft:water_cauldron")
                    ||!blocks.getFirst().properties().equals(Map.of("level","3"))))throw new IllegalArgumentException("Invalid cistern refill job");
        }
        public UUID id(){return id;}public String facility(){return facility;}public List<RepairBlock> blocks(){return blocks;}
        public long observedCycle(){return observedCycle;}public int cursor(){return cursor;}public int restored(){return restored;}
        public boolean complete(){return cursor==blocks.size();}
        public UUID repairWorker(){return repairWorker;}
        public RepairCargo repairCargo(){return repairCargo;}
        public boolean bucketReturn(){return bucketReturn;}
        public RepairWork work(){return work;}
        public ConduitRepairSite conduitSite(){return conduitSite;}
        public RepairCargo roadHeldCargo(){return roadHeldCargo;}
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
            this.facility=key(facility);this.supplier=key(supplier);this.anchor=key(anchor);this.demandHousehold=household;
            if(facility.equals(supplier)||facility.equals(anchor)||sales>MAX_MONEY
                    ||(household==null?sales<DevelopmentPolicy.SALES_THRESHOLD:sales!=0))
                throw new IllegalArgumentException("Invalid development demand or endpoints");
            nonnegative(cycle);this.observedSales=sales;this.openedCycle=cycle;this.steps=steps;
            escrow=DevelopmentPolicy.commitment(steps,housing());
        }
        public boolean housing(){return demandHousehold!=null;}
        public UUID demandHousehold(){return demandHousehold;}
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
        final long originVersion,openedCycle,price;
        final List<UUID> members;
        final Map<UUID,Long> contributions;
        boolean purchased,occupied;
        long deedVersion=-1,occupancyCycle=-1;
        HousingReservation(UUID household,String origin,String facility,long originVersion,long cycle,List<UUID> members,Map<UUID,Long> contributions){
            this.household=Objects.requireNonNull(household);this.origin=key(origin);this.facility=key(facility);
            nonnegative(originVersion);nonnegative(cycle);this.originVersion=originVersion;this.openedCycle=cycle;this.price=CityLifeState.price("HOUSE");
            this.members=List.copyOf(members);this.contributions=new LinkedHashMap<>(contributions);
            if(origin.equals(facility)||!facility.matches("f/[0-9]{1,2}/[0-9]/house/0")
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
        UUID commerceLot;
        MunicipalPurchase municipal;
        Parcel(UUID id,UUID sender,UUID recipient,String origin,String destination,String item,long cycle){
            this(id,sender,recipient,origin,destination,item,cycle,null);
        }
        Parcel(UUID id,UUID sender,UUID recipient,String origin,String destination,String item,long cycle,UUID commerceLot){
            this.id=Objects.requireNonNull(id);this.sender=Objects.requireNonNull(sender);this.recipient=Objects.requireNonNull(recipient);
            this.origin=key(origin);this.destination=key(destination);if(origin.equals(destination))throw new IllegalArgumentException("Parcel must have a destination");
            if(item==null||item.length()>65_536||item.isEmpty()!=(commerceLot!=null))throw new IllegalArgumentException("Invalid parcel contents");
            this.item=item;this.commerceLot=commerceLot;nonnegative(cycle);openedCycle=cycle;
        }
        public UUID id(){return id;}public UUID sender(){return sender;}public UUID recipient(){return recipient;}
        public String origin(){return origin;}public String destination(){return destination;}public UUID trip(){return trip;}
        public ParcelStatus status(){return status;}public long openedCycle(){return openedCycle;}public long completedCycle(){return completedCycle;}
        public boolean guildOwned(){return guildCrystalRank!=null;}
        public boolean commerceOwned(){return commerceLot!=null;}
        public UUID commerceLot(){return commerceLot;}
        public boolean municipalOwned(){return municipal!=null;}
        public Integer guildCrystalRank(){return guildCrystalRank;}
        public boolean recovering(){return recovery!=null&&status==ParcelStatus.IN_TRANSIT;}
        public ParcelRecovery recovery(){return recovery;}
        public String collectionFacility(){
            if(status==ParcelStatus.RETURNED||status==ParcelStatus.CLAIMED&&returnFacility!=null)return returnFacility==null?transportOrigin():returnFacility;
            return destination;
        }
        public String transportOrigin(){return municipal==null?origin:municipal.stop;}
    }

    /** Purchase commitment inside the original parcel, with no copied item or
     * alternate public account. A recovered carrier may retry from its actual
     * reached stop while the original vendor and exact purchase price remain. */
    public static final class MunicipalPurchase {
        final int country;
        final long price;
        long escrow,lastAttemptTick=-1;
        String stop;
        MunicipalPurchase(int country,long price,String stop){
            if(country<0||country>=32||price<1||price>MAX_MONEY)throw new IllegalArgumentException("Invalid municipal purchase");
            this.country=country;this.price=price;escrow=price;this.stop=key(stop);
        }
        public int country(){return country;}public long price(){return price;}public long escrow(){return escrow;}
        public String stop(){return stop;}public long lastAttemptTick(){return lastAttemptTick;}
        public UUID actor(){return new UUID(0,country+1);}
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
    DevelopmentProject development;
    DevelopmentProject housingDevelopment;
    HousingReservation housing;
    final Map<String,MunicipalDistrict> municipalDistricts=new LinkedHashMap<>();
    MunicipalConduitState conduitNetwork;
    int municipalDistrictCursor;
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
    public DevelopmentProject development(){return municipalDistricts.isEmpty()?development:municipalDistricts.values().iterator().next().development;}
    /** Original shop access is stable; every project receipt remains visible
     * to custody, death recovery and strict persistence validation. */
    public Collection<DevelopmentProject> developments(){
        var result=new ArrayList<DevelopmentProject>();if(development!=null)result.add(development);if(housingDevelopment!=null)result.add(housingDevelopment);
        for(var district:municipalDistricts.values()){if(district.development!=null)result.add(district.development);if(district.housingDevelopment!=null)result.add(district.housingDevelopment);}
        return List.copyOf(result);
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
    public DevelopmentProject development(String facility){return developments().stream().filter(p->p.facility.equals(facility)).findFirst().orElse(null);}
    public HousingReservation housing(){return municipalDistricts.isEmpty()?housing:municipalDistricts.values().iterator().next().housing;}
    Collection<HousingReservation> housingReservations(){
        var result=new ArrayList<HousingReservation>();if(housing!=null)result.add(housing);
        for(var district:municipalDistricts.values())if(district.housing!=null)result.add(district.housing);return List.copyOf(result);
    }
    MunicipalDistrict district(String facility){return municipalDistricts.get(MunicipalDistrict.supplierFor(facility));}
    boolean initializeDistricts(com.huntersandgates.city.infrastructure.InfrastructurePlan plan){
        var sources=plan.repairSuppliers().stream().filter(com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility::municipalDistrictSupplier).toList();
        if(sources.isEmpty())return municipalDistricts.isEmpty()&&conduitNetwork==null;
        boolean partitioned=sources.stream().anyMatch(com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility::municipalCountryDistribution);
        if(partitioned&&sources.stream().anyMatch(f->f.municipalDistribution()&&!f.municipalCountryDistribution()))return false;
        if(!municipalDistricts.isEmpty())return municipalDistricts.keySet().equals(sources.stream().map(com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility::id).collect(java.util.stream.Collectors.toSet()))
                &&sources.stream().allMatch(f->municipalDistricts.get(f.id()).services==f.municipalServices()
                        &&municipalDistricts.get(f.id()).distribution==f.municipalDistribution()
                        &&municipalDistricts.get(f.id()).partitioned==f.municipalCountryDistribution())
                &&(conduitNetwork!=null)==sources.stream().anyMatch(com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility::municipalDistribution)
                &&(conduitNetwork==null||conduitNetwork.countryIndexed()==partitioned);
        if(!plan.fingerprint().equals(infrastructureFingerprint)||sources.size()>MunicipalDistrict.MAX_DISTRICTS
                ||development!=null||housingDevelopment!=null||housing!=null||!municipalOreSource.isEmpty()||municipalOreMask!=0
                ||!powerObservations.isEmpty()||!waterObservations.isEmpty())return false;
        var prepared=new LinkedHashMap<String,MunicipalDistrict>();
        for(var source:sources){
            var d=new MunicipalDistrict(source.id(),source.municipalServices(),source.municipalDistribution(),source.municipalCountryDistribution());
            if(source.municipalForestry()){
                var bed=com.huntersandgates.city.infrastructure.MunicipalForestryYard.bed(source);
                d.forestry=new MunicipalForestryState(infrastructureFingerprint,source.id(),new Position(bed.getX(),bed.getY(),bed.getZ()));
                // The explicit new template owns one declared commissioning
                // sapling. This is never repeated on reload or re-enrollment.
                d.forestry.phase=MunicipalForestryState.Phase.GROWING;
            }
            prepared.put(source.id(),d);
        }
        municipalDistricts.putAll(prepared);if(sources.stream().anyMatch(com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility::municipalDistribution))conduitNetwork=new MunicipalConduitState(partitioned?MunicipalConduitState.COUNTRY_POLICY:MunicipalConduitState.POLICY,"",Map.of());
        changed();return true;
    }
    HousingReservation housingFor(String facility){return housingReservations().stream().filter(h->h.facility.equals(facility)).findFirst().orElse(null);}
    HousingReservation housingFor(UUID person){return housingReservations().stream().filter(h->h.members.contains(person)).findFirst().orElse(null);}
    DevelopmentProject districtShop(String facility){var district=district(facility);return district==null?municipalDistricts.isEmpty()?development:null:district.development;}
    void recordDevelopment(String facility,DevelopmentProject project){
        if(project==null||!facility.equals(project.facility)||development(facility)!=null)throw new IllegalArgumentException("Competing development project");
        var district=district(facility);
        if(district!=null){if(project.housing())district.housingDevelopment=project;else district.development=project;}
        else if(municipalDistricts.isEmpty()){if(project.housing())housingDevelopment=project;else development=project;}
        else throw new IllegalArgumentException("Development belongs to an unenrolled city");
    }
    int utilityObservationLimit(){return municipalDistricts.isEmpty()?housingDevelopment!=null&&housingDevelopment.commissioned?5:4:municipalDistricts.values().stream().mapToInt(d->d.services?com.huntersandgates.city.infrastructure.FacilityKind.values().length-1:5).sum();}
    boolean housingObservation(String id){var project=development(id);return project!=null&&project.housing()&&project.commissioned;}

    /** -1 means no retained physical observation, not an intact connection. */
    public int municipalPowerObservation(String facility){return powerObservations.getOrDefault(facility,-1);}
    static boolean validPowerObservation(Property p,int mask){
        return p!=null&&mask>=0&&(p.kind.equals("GOVERNMENT")?mask<=7:
                Set.of("SHOP","SUPERMARKET","RESTAURANT","HOUSE").contains(p.kind)&&mask<=1);
    }
    private boolean serviceObservation(Property p){
        if(p==null)return false;
        var district=district(p.id);
        if(district==null||!district.services||!p.id.equals(district.prefix()+p.kind.toLowerCase(java.util.Locale.ROOT)+"/0"))return false;
        try{return com.huntersandgates.city.infrastructure.FacilityKind.valueOf(p.kind)!=com.huntersandgates.city.infrastructure.FacilityKind.FOOD_DISTRICT;}
        catch(IllegalArgumentException invalid){return false;}
    }
    boolean validPowerObservationFor(Property p,int mask){
        var d=p==null?null:district(p.id);
        return d!=null&&d.services?serviceObservation(p)&&mask>=0&&(p.kind.equals("GOVERNMENT")||mask<=1):validPowerObservation(p,mask);
    }
    boolean validWaterObservationFor(Property p,int value){
        var d=p==null?null:district(p.id);
        return d!=null&&d.services?serviceObservation(p)&&value>=0&&value<=(p.kind.equals("GOVERNMENT")?72:1):validWaterObservation(p,value);
    }
    boolean recordPowerObservation(String facility,int mask){
        if(!municipalDistricts.isEmpty()&&district(facility)==null)throw new IllegalArgumentException("Unenrolled municipal power observation");
        if(!validPowerObservationFor(properties.get(facility),mask)||properties.get(facility).kind.equals("HOUSE")&&!housingObservation(facility))throw new IllegalArgumentException("Invalid municipal power observation");
        if(!powerObservations.containsKey(facility)&&powerObservations.size()>=utilityObservationLimit())throw new IllegalStateException("Municipal pilot observation bound exceeded");
        Integer old=powerObservations.put(facility,mask);
        if(old!=null&&old==mask)return false;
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
        if(!municipalDistricts.isEmpty()&&district(facility)==null)throw new IllegalArgumentException("Unenrolled municipal water observation");
        if(!validWaterObservationFor(properties.get(facility),value)||properties.get(facility).kind.equals("HOUSE")&&!housingObservation(facility))throw new IllegalArgumentException("Invalid municipal water observation");
        if(!waterObservations.containsKey(facility)&&waterObservations.size()>=utilityObservationLimit())throw new IllegalStateException("Municipal water observation bound exceeded");
        Integer old=waterObservations.put(facility,value);
        if(old!=null&&old==value)return false;
        changed();return true;
    }
    boolean forgetWaterObservation(String facility){
        if(waterObservations.remove(facility)==null)return false;
        changed();return true;
    }
    /** The source and mask are retained once, never reset on depletion. */
    public long municipalOreMask(String facility){
        var district=district(facility);if(district!=null&&district.supplier.equals(facility))return district.oreMask;
        if(!municipalDistricts.isEmpty())return -1;
        return municipalOreSource.isEmpty()||municipalOreSource.equals(facility)?municipalOreMask:-1;
    }
    boolean recordMunicipalOre(String facility,int index){
        var p=properties.get(facility);long mask=municipalOreMask(facility);
        if(p==null||!p.kind.equals("WORKSHOP")||!MunicipalOrePolicy.canExtract(mask,index))return false;
        var district=district(facility);
        if(district!=null)district.oreMask=MunicipalOrePolicy.extract(mask,index);
        else{municipalOreSource=facility;municipalOreMask=MunicipalOrePolicy.extract(mask,index);}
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
        int units=kind.equals("APARTMENT")?12:kind.equals("HOUSE")&&id.endsWith("/1")?1:0;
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

    /** Reserve existing household savings, without changing its current home,
     * members, location, deed or the public construction budget. */
    boolean reserveHousing(Household household,String facility,int country,int city,long cycle){
        var district=district(facility);var housing=district==null?this.housing:district.housing;
        var housingDevelopment=district==null?this.housingDevelopment:district.housingDevelopment;
        var development=districtShop(facility);
        if(!municipalDistricts.isEmpty()&&district==null||reconstructionCommit||housing!=null||housingDevelopment!=null||development==null||!development.commissioned
                ||household==null||properties.containsKey(facility)||!facility.equals("f/"+country+"/"+city+"/house/0")
                ||!publicFunds.containsKey(country)||cycle<0||!household.equals(households.get(household.id())))return false;
        var origin=properties.get(household.home());
        if(origin==null||!origin.kind.equals("APARTMENT")||origin.country!=country||origin.city!=city
                ||origin.owner.kind()!=OwnerKind.CIVILIAN||household.members().contains(origin.owner.id())
                ||origin.renter!=null||origin.version==Long.MAX_VALUE||!origin.guests.containsAll(household.members())
                ||households.values().stream().filter(h->h.home().equals(origin.id)).count()<2
                ||properties.values().stream().anyMatch(p->RESIDENTIAL.contains(p.kind)&&p.owner.kind()==OwnerKind.CIVILIAN&&household.members().contains(p.owner.id())))return false;
        var contributions=new LinkedHashMap<UUID,Long>();long remaining=price("HOUSE");
        for(UUID id:household.members().stream().sorted().toList()){
            var member=civilians.get(id);if(member==null||member.health<=0||!member.household.equals(household.id())
                    ||!member.home.equals(origin.id)||member.country!=country||member.city!=city)return false;
            long value=Math.min(remaining,Math.max(0,member.gold-100));if(value>0){contributions.put(id,value);remaining-=value;}
        }
        if(remaining!=0)return false;
        var demand=new HousingReservation(household.id(),origin.id,facility,origin.version,cycle,household.members(),contributions);
        for(var contribution:contributions.entrySet())civilians.get(contribution.getKey()).gold-=contribution.getValue();
        if(district==null)this.housing=demand;else district.housing=demand;changed();return true;
    }
    boolean housingApplicantIntact(){
        return housingApplicantIntact(housing);
    }
    boolean housingApplicantIntact(HousingReservation housing){
        if(housing==null)return false;var family=households.get(housing.household);var origin=properties.get(housing.origin);
        return family!=null&&origin!=null&&family.members().equals(housing.members)&&family.home().equals(housing.origin)&&origin.version==housing.originVersion
                &&origin.owner.kind()==OwnerKind.CIVILIAN&&!family.members().contains(origin.owner.id())
                &&origin.renter==null&&origin.guests.containsAll(family.members())
                &&family.members().stream().map(civilians::get).allMatch(c->c!=null&&c.health>0&&c.home.equals(housing.origin));
    }
    boolean canCommissionHousing(String facility,int country,int city){
        var housing=housingFor(facility);
        return !reconstructionCommit&&housing!=null&&!housing.purchased&&housing.facility.equals(facility)&&housingApplicantIntact(housing)
                &&properties.get(housing.origin).country==country&&properties.get(housing.origin).city==city
                &&publicBalance(country)<=MAX_MONEY-housing.price;
    }
    boolean settleHousingDeed(){
        return housing!=null&&settleHousingDeed(housing.facility);
    }
    boolean settleHousingDeed(String facility){
        var housing=housingFor(facility);
        if(housing==null||housing.purchased)return false;var property=properties.get(housing.facility);var family=households.get(housing.household);
        if(property==null||!property.kind.equals("HOUSE")||!canCommissionHousing(property.id,property.country,property.city)
                ||!property.owner.equals(Owner.publicOwner(property.country))||!property.listed||property.renter!=null
                ||property.version!=0||!property.guests.isEmpty())return false;
        publicFunds.put(property.country,publicBalance(property.country)+housing.price);housing.purchased=true;
        property.owner=new Owner(OwnerKind.CIVILIAN,family.members().getFirst());property.listed=false;property.locked=true;
        property.guests.addAll(family.members());property.version++;housing.deedVersion=property.version;changed();return true;
    }
    boolean completeHousingOccupancy(long cycle,Set<UUID> witnessed){
        return completeHousingOccupancy(housing,cycle,witnessed);
    }
    boolean completeHousingOccupancy(HousingReservation housing,long cycle,Set<UUID> witnessed){
        if(reconstructionCommit||housing==null||!housing.purchased||housing.occupied||!housingApplicantIntact(housing)||cycle<housing.openedCycle)return false;
        var family=households.get(housing.household);var property=properties.get(housing.facility);var origin=properties.get(housing.origin);
        if(!Set.copyOf(family.members()).equals(witnessed)||property==null||property.version!=housing.deedVersion
                ||!property.owner.equals(new Owner(OwnerKind.CIVILIAN,family.members().getFirst()))||property.renter!=null
                ||!property.guests.containsAll(family.members())||origin.version==Long.MAX_VALUE)return false;
        for(UUID id:family.members()){
            var member=civilians.get(id);if(member.trip!=null||!member.destination.isEmpty()||!member.location.equals(property.id))return false;
        }
        for(UUID id:family.members())civilians.get(id).home=property.id;
        households.put(family.id(),new Household(family.id(),property.id,family.members()));
        origin.guests.removeAll(family.members());origin.version++;housing.occupied=true;housing.occupancyCycle=cycle;changed();return true;
    }

    public boolean spendCivilian(UUID id, long amount) {
        Civilian c = civilians.get(id); if (c == null || amount < 0 || amount > c.gold || externalOutflow > MAX_MONEY-amount) return false;
        c.gold -= amount; externalOutflow = Math.addExact(externalOutflow, amount); changed(); return true;
    }
    public boolean creditCivilian(UUID id, long amount) {
        Civilian c = civilians.get(id); if (c == null || amount < 0 || amount > MAX_MONEY - c.gold || externalInflow > MAX_MONEY-amount) return false;
        c.gold += amount; externalInflow = Math.addExact(externalInflow, amount); changed(); return true;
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
        for(var project:developments())total=Math.addExact(total,project.escrow);
        for(var housing:housingReservations())total=Math.addExact(total,housing.heldGold());
        for(var parcel:parcels.values())if(parcel.municipal!=null)total=Math.addExact(total,parcel.municipal.escrow);
        return total;
    }
    /** Each actual completed work day pays once, from an existing funded employer. */
    public boolean payWork(UUID id, long cycle) {
        Civilian c = civilians.get(id); if (c == null || cycle <= c.lastPaidCycle || c.routine != Routine.WORKING || c.health <= 0) return false;
        Business b = businesses.get(c.workplace); if (b == null || !b.employees.contains(id)) return false;
        c.lastPaidCycle = cycle;
        long wage = Math.min(wage(c.job), Math.min(b.cash, MAX_MONEY - c.gold));
        if (wage > 0) { b.cash -= wage; c.gold += wage; b.totalWages = Math.addExact(b.totalWages, wage); }
        changed(); return wage > 0;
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
    private static final int SUPPLY_TARGET=32,SUPPLY_BATCH=8;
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
    /** Existing worlds on the isolated Citylife lane retain legacy replenishment. */
    public boolean restock(String facility,long cycle){
        return restock(facility,cycle,FoodSupplyAuthority.LEGACY_ABSTRACT);
    }
    /** The existing daily supplier/dividend checkpoint remains the only
     * clock. Finite-delivery mode must never create or charge for food;
     * normal non-food replenishment and dividends remain independent. */
    public boolean restock(String facility,long cycle,FoodSupplyAuthority authority){
        Objects.requireNonNull(authority);
        Business b=businesses.get(facility);Property p=properties.get(facility);
        if(b==null||p==null||cycle<=b.lastRestockCycle||cycle<0
                ||(!Set.of("WORKSHOP","SHOP","SUPERMARKET","RESTAURANT").contains(p.kind)))return false;
        b.lastRestockCycle=cycle;boolean supplied=false;
        for(Good good:Good.values()){
            if(!good.admitted(p.kind)||good.foodSupply()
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
                ||district(facility)!=null&&district(facility).forestry!=null
                    &&district(facility).forestry.phase!=MunicipalForestryState.Phase.UNSEEDED
                ||repairs.values().stream().anyMatch(job->job.repairCargo!=null&&job.repairCargo.supplier().equals(facility)
                    ||job.roadHeldCargo!=null&&job.roadHeldCargo.supplier().equals(facility)
                    ||job.roadAccess!=null&&job.roadAccess.recovery!=null
                        &&(job.roadAccess.recovery.unpaidConduit!=null&&job.roadAccess.recovery.unpaidConduit.supplier().equals(facility)
                            ||job.roadAccess.recovery.unpaidCover!=null&&job.roadAccess.recovery.unpaidCover.supplier().equals(facility)))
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
