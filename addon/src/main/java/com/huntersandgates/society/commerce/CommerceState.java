package com.huntersandgates.society.commerce;

import com.huntersandgates.immersion.PublicityOrder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Item and payment escrow, saved inside the native society save. There are no
 * personal money balances here: available money remains in the native wallets.
 */
public final class CommerceState {
    public static final int MAX_LOTS = 512;
    /** Never evict a recovery receipt just because its item was sold. */
    public static final int MAX_MATERIAL_SOURCES = 65_536;
    public static final int MAX_ORDERS = 256;
    public static final int MAX_PAYMENTS = 1024;
    public static final int MAX_CONTRACTS = 512;
    public static final int MAX_ACTORS = 16_384;
    public static final long MAX_PRICE = 1_000_000_000_000L;

    public enum Kind { PLAYER, HUNTER, GUILD, CIVILIAN }
    public enum LotStatus { STORED, AUCTION, CLAIMED, IN_TRANSIT, REFINING, WORKSHOP_RESERVED, WORKSHOP_SETTLED, FIXED_PRICE, WORKSHOP_FUEL }
    public enum OrderStatus { WORKING, READY, CANCELLED, CLAIMED }
    public enum ContractKind { MANAGER, SPONSORSHIP, INSURANCE, SECURITY }
    public enum ContractStatus { ACTIVE, COMPLETED, EXPIRED }
    public record Owner(Kind kind, UUID id) {
        public Owner { Objects.requireNonNull(kind); Objects.requireNonNull(id); }
        public static Owner player(UUID id) { return new Owner(Kind.PLAYER, id); }
        public static Owner hunter(UUID id) { return new Owner(Kind.HUNTER, id); }
        public static Owner guild(UUID id) { return new Owner(Kind.GUILD, id); }
        public static Owner civilian(UUID id) { return new Owner(Kind.CIVILIAN, id); }
    }

    /** A lot is the sole stored copy; a loaded NPC's equipment is its view. */
    public static final class Lot {
        public final UUID id;
        public Owner owner;
        public CompoundTag stack;
        public String title;
        public LotStatus status = LotStatus.STORED;
        public long createdCycle;
        public long ownedSinceCycle;
        public long openedCycle;
        public long endsCycle;
        public long reserve;
        public long bid;
        public Owner bidder;
        public int bids;
        public boolean equipped;
        // Empty denotes the original main-hand path. Armor has a separate slot
        // and a lease on exactly one physical entity.
        public String armorSlot="";
        public UUID armorViewEntity;
        // Logical accessory slot references the original stored lot; no physical copy.
        public String accessorySlot="";
        public long accessorySelectedAt=-1;
        /** Exact conventional duty item. Never a native magical weapon loadout. */
        public boolean dutyArmament;
        /** Native drop identity; a material lot keeps its exact source through sale and claim. */
        public UUID dungeonMaterialSource;
        /** The sole source lot has been transformed by an admitted native workshop recipe. */
        public boolean materialProcessed;
        // A fixed-price consignment remains the original NPC-owned exact item lot.
        public String pressShop = "";
        public String precedingWeapon = "";
        public long lastActionCycle = -1;
        /** Frozen stock location from the Phase 3.16 regional custody owner. */
        public int stockCountry = -1;
        private WorkshopStock workshopStock;

        /** A completed physical job is the source. A seller's current address is not evidence. */
        void bindWorkshopOutput(WorkshopReservations.Job job) {
            if (workshopStock != null || !id.equals(job.id()) || !owner.equals(Owner.hunter(job.hunter()))
                    || stockCountry != job.country()) throw new IllegalStateException("Wrong workshop output");
            workshopStock = new WorkshopStock(id, job.hunter(), stockCountry, job.infrastructure(),
                    job.facility(), job.deedOwner(), job.version());
        }

        /** Additional locality check only. The caller must authenticate the live plan, deed and desk. */
        public boolean stockedAt(int country, String infrastructure, String facility, UUID deedOwner, long version) {
            return matchesWorkshopSource(country, infrastructure, facility, version)
                    && (workshopStock == null || workshopStock.deedOwner().equals(deedOwner));
        }

        boolean matchesWorkshopSource(int country, String infrastructure, String facility, long version) {
            if (country < 0 || country > 31 || stockCountry != -1 && stockCountry != country) return false;
            return workshopStock == null || workshopStock.matches(this)
                    && workshopStock.infrastructure().equals(infrastructure)
                    && workshopStock.facility().equals(facility) && workshopStock.version() == version;
        }

        // Only committed transfers end the original seller's workshop custody. Expiry does not.
        void transferTo(Owner recipient) {
            Objects.requireNonNull(recipient);
            if (!owner.equals(recipient)) workshopStock = null;
            owner = recipient;
        }
        public boolean regionalBid;
        public RegionalFreightRouting.Transit freight;
        WorkshopShipment workshopShipment;
        public WorkshopShipment workshopShipment() { return workshopShipment; }
        public RefiningJob refining;
        public UUID refiningFor;
        UUID workshopFor;
        /** Explicit ledger-backed unique custody; ordinary appraisal stays unavailable. */
        public boolean uniqueAegis;
        public long uniqueLastPaid;
        /** The same real Fragment remains in this original lot; these are custody receipts, never stock or entitlements. */
        public UUID authorityFragment;
        public com.huntersandgates.monarch.AuthorityFragmentReceipt authorityReceipt;
        /** The warehouse keeps the lot ID across resales. A Market action identifies
         * the particular Hunter consignment too, including a same-price relisting. */
        public String marketTarget() {
            if (status != LotStatus.FIXED_PRICE || owner.kind() != Kind.HUNTER) return id.toString();
            String quote = id + "/" + owner.id() + "/" + openedCycle + "/" + endsCycle + "/" + reserve;
            return id + "@" + UUID.nameUUIDFromBytes(quote.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        // A restored decision queue may belong to a previous market cycle.
        boolean availableForDecision(long decisionCycle, long currentCycle) {
            return decisionCycle == currentCycle && openedCycle <= currentCycle && currentCycle < endsCycle
                    && (status == LotStatus.AUCTION || status == LotStatus.FIXED_PRICE);
        }

        public Lot(UUID id, Owner owner, CompoundTag stack, String title, long cycle) {
            this.id = Objects.requireNonNull(id); this.owner = Objects.requireNonNull(owner);
            this.stack = Objects.requireNonNull(stack).copy(); this.title = bounded(title, 160);
            this.createdCycle = nonnegative(cycle); this.ownedSinceCycle=this.createdCycle;
        }
    }

    /** Optional on the original output only. Country-only lots keep their existing behavior. */
    private record WorkshopStock(UUID lot, UUID hunter, int country, String infrastructure,
                                 String facility, UUID deedOwner, long version) {
        boolean matches(Lot current) {
            return lot.equals(current.id) && Owner.hunter(hunter).equals(current.owner)
                    && current.stockCountry == country;
        }

        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putUUID("lot", lot);
            tag.putUUID("hunter", hunter);
            tag.putInt("country", country);
            tag.putString("infrastructure", infrastructure);
            tag.putString("facility", facility);
            tag.putUUID("deed_owner", deedOwner);
            tag.putLong("version", version);
            return tag;
        }

        static WorkshopStock load(CompoundTag tag, Lot lot) {
            var stock = new WorkshopStock(uuid(tag, "lot"), uuid(tag, "hunter"), integer(tag, "country", 0, 31),
                    string(tag, "infrastructure", 256), string(tag, "facility", 256), uuid(tag, "deed_owner"),
                    number(tag, "version", 0, Long.MAX_VALUE));
            if (stock.infrastructure.isBlank() || stock.facility.isBlank() || !stock.matches(lot)
                    || !stock.save().equals(tag)) throw new IllegalArgumentException("Invalid workshop stock");
            return stock;
        }
    }

    /** Two existing original lots locked together; no duplicate output or inventory. */
    public record RefiningJob(UUID fuel,IndustrialKnowledge.Key production,int required,int completed){
        public RefiningJob{
            Objects.requireNonNull(fuel);Objects.requireNonNull(production);
            if(required<1||required>30||completed<0||completed>=required)
                throw new IllegalArgumentException("Invalid refining progress");
        }
    }

    /** One payable is the remaining escrow from one completed transaction. */
    public static final class Payment {
        public final UUID id;
        public final Owner owner;
        public final long amount;
        public final String reason;
        public Payment(UUID id, Owner owner, long amount, String reason) {
            this.id = Objects.requireNonNull(id); this.owner = Objects.requireNonNull(owner);
            this.amount = price(amount); this.reason = bounded(reason, 96);
        }
    }

    public static final class Order {
        public final UUID id;
        public final UUID player;
        public final UUID specialist;
        public final String description;
        public final List<CompoundTag> inputs;
        public final List<CompoundTag> outputs;
        public final long fee;
        public final int requiredWork;
        public String profession="";
        /** Only newly accepted reviewed manufacturing commissions reserve an evidence key. */
        public IndustrialKnowledge.Key production;
        // Additive metadata. Legacy orders have no print specification.
        public PublicityOrder publicity;
        /** Explicit newly paid material research; legacy ordinary refining stays ordinary. */
        public com.huntersandgates.equipment.MaterialAssay assay;
        public int completedWork;
        public long lastWorkCycle;
        public OrderStatus status = OrderStatus.WORKING;
        public Order(UUID id, UUID player, UUID specialist, String description,
                     List<CompoundTag> inputs, List<CompoundTag> outputs, long fee,
                     int requiredWork, long cycle) {
            this.id = Objects.requireNonNull(id); this.player = Objects.requireNonNull(player);
            this.specialist = Objects.requireNonNull(specialist); this.description = bounded(description, 160);
            this.inputs = copyStacks(inputs); this.outputs = copyStacks(outputs); this.fee = price(fee);
            if (requiredWork < 1 || requiredWork > 30) throw new IllegalArgumentException("Invalid commission duration");
            this.requiredWork = requiredWork; this.lastWorkCycle = nonnegative(cycle);
        }
    }

    public static final class Contract {
        public final UUID id;
        public final ContractKind kind;
        public final Owner customer;
        public final UUID specialist;
        public UUID sponsorGuild;
        public final long createdCycle;
        public final long endsCycle;
        public long lastWorkCycle;
        public long escrow;
        public long checkpoint;
        public long rate;
        public boolean claimObserved;
        public boolean addedAlliance;
        public ContractStatus status = ContractStatus.ACTIVE;
        public Contract(UUID id, ContractKind kind, Owner customer, UUID specialist,
                        long cycle, long end, long escrow, long checkpoint, long rate) {
            this.id = Objects.requireNonNull(id); this.kind = Objects.requireNonNull(kind);
            this.customer = Objects.requireNonNull(customer); this.specialist = specialist;
            this.createdCycle = nonnegative(cycle); this.endsCycle = nonnegative(end);
            if (end <= cycle || end - cycle > 60) throw new IllegalArgumentException("Invalid contract duration");
            this.lastWorkCycle = cycle; this.escrow = nonnegative(escrow);
            this.checkpoint = nonnegative(checkpoint); this.rate = nonnegative(rate);
            if (escrow > MAX_PRICE || rate > MAX_PRICE) throw new IllegalArgumentException("Contract value too large");
        }
    }

    static final int MAX_ARTIFACT_DEADLINES=4096;
    static final java.util.Set<String> NPC_ARTIFACT_FAMILIES=java.util.Set.of(
        "catalog_mercy_pendant","catalog_clarity_pendant","catalog_frost_ward","catalog_cinderbreak_seal","catalog_breathstone",
        "catalog_ember_ward","catalog_tidal_pendant","catalog_windstep_ring","catalog_feather_charm","catalog_bastion_ring","catalog_valor_band",
        "catalog_suppression_bracelet","catalog_snare_seal","catalog_hunters_mark",
        "catalog_field_medic_charm","catalog_purity_seal","catalog_scouts_beacon","catalog_iron_covenant",
        "catalog_frostbind_sigil","catalog_emberfang_seal","catalog_kinetic_gauntlet","catalog_nullstone_relic",
        "catalog_soul_anchor","catalog_monarchs_crown","catalog_dimensional_ring",
        "guardian_pendant","regeneration_ring","phantom_cloak","catalog_spatial_compass","catalog_springheel_ring","catalog_nightglass_charm","catalog_miners_seal","mana_heart");
    static final int MAX_SCOUT_REPORTS=4096;
    /** A historical paid observation, never permission to claim or enter a Gate. */
    public record ScoutReport(UUID gate,String dimension,String dungeon,String rank,int x,int y,int z,long observedAt){
        public ScoutReport{
            Objects.requireNonNull(gate);
            if(dimension==null||dimension.length()>128||!dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    ||dungeon==null||dungeon.length()>160||!dungeon.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    ||rank==null||rank.isBlank()||rank.length()>48||observedAt<0)
                throw new IllegalArgumentException("Invalid paid gate survey");
        }
    }
    final LinkedHashMap<UUID,ScoutReport> scoutReports=new LinkedHashMap<>();
    public java.util.Optional<ScoutReport> scoutReport(UUID hunter){return java.util.Optional.ofNullable(scoutReports.get(hunter));}
    record ArtifactDeadline(UUID hunter,String family){}
    final LinkedHashMap<ArtifactDeadline,Long> npcArtifactDeadlines=new LinkedHashMap<>();
    final java.util.Set<UUID> activatingArtifacts=new java.util.HashSet<>();
    public long npcArtifactReadyAt(UUID hunter,String family){
        return npcArtifactDeadlines.getOrDefault(new ArtifactDeadline(hunter,family),0L);
    }

    private static final int MAX_PRODUCTION_KEYS=8192;
    final LinkedHashMap<IndustrialKnowledge.Key,IndustrialKnowledge.Evidence> production=new LinkedHashMap<>();
    public java.util.Optional<IndustrialKnowledge.Evidence> productionEvidence(IndustrialKnowledge.Key key){
        return java.util.Optional.ofNullable(production.get(key));
    }
    boolean canReserveProduction(IndustrialKnowledge.Key key){
        if(key==null||production.containsKey(key))return true;
        var reserved=new java.util.HashSet<IndustrialKnowledge.Key>(production.keySet());
        for(var order:orders.values())if(order.status==OrderStatus.WORKING&&order.production!=null)reserved.add(order.production);
        for(var lot:lots.values())if(lot.refining!=null)reserved.add(lot.refining.production());
        for(var job:workshopJobs.values())reserved.add(job.production());
        return reserved.contains(key)||reserved.size()<MAX_PRODUCTION_KEYS;
    }
    boolean recordProduction(IndustrialKnowledge.Key key,long cycle){
        if(key==null)return true;
        var old=production.get(key);
        if(cycle<0||old!=null&&cycle<old.lastCycle()||old==null&&production.size()>=MAX_PRODUCTION_KEYS)return false;
        production.put(key,old==null?new IndustrialKnowledge.Evidence(1,cycle,cycle):old.observe(cycle));
        changed();return true;
    }
    private static CompoundTag productionKeyTag(IndustrialKnowledge.Key key){
        var tag=new CompoundTag();tag.putLong("seed",key.countrySeed());tag.putInt("country",key.country());
        tag.putString("recipe",key.recipe());tag.putString("item",key.item());return tag;
    }
    private static IndustrialKnowledge.Key productionKey(CompoundTag tag){
        return new IndustrialKnowledge.Key(number(tag,"seed",Long.MIN_VALUE,Long.MAX_VALUE),integer(tag,"country",0,31),
            string(tag,"recipe",192),string(tag,"item",192));
    }
    final LinkedHashMap<UUID, WorkshopReservations.Job> workshopJobs = new LinkedHashMap<>();
    final LinkedHashMap<UUID, WorkshopTransfers.Transfer> workshopTransfers = new LinkedHashMap<>();
    final LinkedHashMap<UUID, WorkshopCollection.Capture> workshopCaptures = new LinkedHashMap<>();
    final LinkedHashMap<UUID, WorkshopCollection.Closed> workshopClosed = new LinkedHashMap<>();
    final LinkedHashMap<String, WorkshopCityFurnishing.Installation> workshopFurnishings = new LinkedHashMap<>();
    final LinkedHashMap<UUID, WorkshopFuel.Charge> workshopFuel = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Lot> lots = new LinkedHashMap<>();
    private final LinkedHashSet<UUID> retiredMaterialSources = new LinkedHashSet<>();
    final LinkedHashMap<UUID, Payment> payments = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Order> orders = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Contract> contracts = new LinkedHashMap<>();
    OrganizationsState organizations = new OrganizationsState();
    final ArrayList<UUID> pendingHunters = new ArrayList<>();
    long pendingCycle = -1;
    int hunterCursor;
    int lotCursor;
    int orderCursor;
    int contractCursor;
    long insuranceReserve;
    long changes;

    public CommerceState() {}
    public static UUID materialLotId(UUID dropId) {
        return UUID.nameUUIDFromBytes(("dungeon-material:"+Objects.requireNonNull(dropId))
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    public boolean materialRecovered(UUID source) {
        return source!=null&&(retiredMaterialSources.contains(source)
                ||lots.containsKey(materialLotId(source)));
    }
    int materialSourceCount(){
        return retiredMaterialSources.size()+(int)lots.values().stream()
                .filter(lot->lot.dungeonMaterialSource!=null).count();
    }
    boolean canRecoverMaterial(UUID source){
        return source!=null&&!materialRecovered(source)&&materialSourceCount()<MAX_MATERIAL_SOURCES;
    }
    /** Compact claimed lots into source-only receipts rather than erase their replay boundary. */
    /** Convert one fully settled, local original material lot into ordinary paid
     * warehouse custody. The source receipt is retained in the same saved owner,
     * without a second live stack or an additional warehouse slot.
     * Caller must verify the actual reviewed raw metal and specialist eligibility. */
    boolean handoffRecoveredOre(Lot original,int country,long cycle){
        if(original==null||country<0||cycle<0||lots.get(original.id)!=original
                ||original.dungeonMaterialSource==null||original.materialProcessed
                ||!original.id.equals(materialLotId(original.dungeonMaterialSource))
                ||original.owner.kind()!=Kind.HUNTER||original.status!=LotStatus.STORED
                ||original.stack.isEmpty()||original.stockCountry!=country
                ||original.bids<=0||original.ownedSinceCycle<=original.createdCycle
                ||original.endsCycle<=0||cycle<=original.endsCycle||cycle<original.ownedSinceCycle
                ||original.equipped||original.bidder!=null||original.bid!=0||original.regionalBid
                ||original.freight!=null||original.uniqueAegis||original.dutyArmament||!original.pressShop.isEmpty()
                ||!original.accessorySlot.isEmpty()||!original.armorSlot.isEmpty()||original.armorViewEntity!=null
                ||original.refining!=null||original.refiningFor!=null||original.workshopFor!=null)return false;
        UUID source=original.dungeonMaterialSource;
        if(retiredMaterialSources.contains(source)||retiredMaterialSources.size()>=MAX_MATERIAL_SOURCES)return false;
        UUID id=UUID.nameUUIDFromBytes(("recovered-ore-input:"+source).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if(lots.containsKey(id)||id.equals(original.id))return false;
        var destination=new Lot(id,original.owner,original.stack,original.title,original.createdCycle);
        destination.ownedSinceCycle=original.ownedSinceCycle;destination.stockCountry=country;
        destination.lastActionCycle=cycle;
        retiredMaterialSources.add(source);lots.remove(original.id);lots.put(id,destination);
        changed();return true;
    }
    boolean pruneClaimedLots(){
        boolean changed=false;
        var iterator=lots.values().iterator();
        while(iterator.hasNext()){
            Lot lot=iterator.next();
            if(lot.status!=LotStatus.CLAIMED)continue;
            if(lot.authorityReceipt!=null)continue; // Keep an interrupted native removal until the shared journal reconciles it.
            if(lot.dungeonMaterialSource!=null){
                if(retiredMaterialSources.size()>=MAX_MATERIAL_SOURCES
                        &&!retiredMaterialSources.contains(lot.dungeonMaterialSource))continue;
                retiredMaterialSources.add(lot.dungeonMaterialSource);
            }
            iterator.remove();changed=true;
        }
        return changed;
    }
    public long changes() { return changes; }
    public List<Lot> lots() { return List.copyOf(lots.values()); }
    public List<Order> orders() { return List.copyOf(orders.values()); }
    public List<Contract> contracts() { return List.copyOf(contracts.values()); }
    public List<Payment> payments() { return List.copyOf(payments.values()); }

    /** A funded sale needs both Hunter records for ownership and trade history.
     * Unresolved identities keep the original lot and bid together for the next review. */
    boolean readyToSettle(Lot lot, long cycle, java.util.function.Predicate<UUID> registeredHunter) {
        if (lots.get(lot.id) != lot || lot.status != LotStatus.AUCTION || cycle < lot.endsCycle
                || payments.size() >= MAX_PAYMENTS - 2) return false;
        if (lot.bidder == null) return true;
        return (lot.owner.kind() != Kind.HUNTER || registeredHunter.test(lot.owner.id()))
                && (lot.bidder.kind() != Kind.HUNTER || registeredHunter.test(lot.bidder.id()));
    }

    /** Player proceeds are claimed separately. Retry unavailable accounts behind unvisited payees
     * using the insertion order already persisted by the payments list. Never create a new payable. */
    void deliverPending(int budget, java.util.function.Predicate<Payment> credit) {
        if (budget <= 0 || payments.isEmpty()) return;
        var batch = new ArrayList<Payment>(Math.min(budget, payments.size()));
        boolean more = false;
        for (var payment : payments.values()) {
            if (payment.owner.kind() == Kind.PLAYER) continue;
            if (batch.size() == budget) {
                more = true;
                break;
            }
            batch.add(payment);
        }
        for (var payment : batch) {
            if (payments.get(payment.id) != payment) continue;
            if (credit.test(payment)) {
                payments.remove(payment.id);
                changed();
            } else if (more) {
                payments.putLast(payment.id, payment);
                changed();
            }
        }
    }
    public OrganizationsState organizations() { return organizations; }
    /** Resolve only the current Market row. The purchase owner still checks price,
     * item, buyer, route and the native clock before charging. */
    public Lot marketLot(String target) {
        if (target == null || (target.length() != 36 && target.length() != 73)) return null;
        UUID id;
        try { id = UUID.fromString(target.substring(0, 36)); }
        catch (IllegalArgumentException invalid) { return null; }
        var current = lots.get(id);
        return current != null && current.marketTarget().equals(target) ? current : null;
    }

    public Lot lot(UUID id) { return lots.get(id); }
    public Order order(UUID id) { return orders.get(id); }
    // The same UUID in a detached snapshot cannot advance the installed order.
    boolean canWorkOrder(Order order, long cycle) {
        return order != null && orders.get(order.id) == order && order.status == OrderStatus.WORKING
                && cycle > order.lastWorkCycle && payments.size() < MAX_PAYMENTS - 2;
    }
    public long insuranceReserve() { return insuranceReserve; }
    public int pendingActors() { return pendingHunters.size() - hunterCursor; }
    void changed() { changes = changes == Long.MAX_VALUE ? 1 : changes + 1; }

    public CompoundTag toTag() {
        CompoundTag root = new CompoundTag(); root.putInt("schema", 1);
        root.putLong("insurance_reserve", insuranceReserve); root.putLong("pending_cycle", pendingCycle);
        root.putInt("hunter_cursor", hunterCursor); root.putInt("lot_cursor", lotCursor);
        root.putInt("order_cursor", orderCursor); root.putInt("contract_cursor", contractCursor);
        ListTag hunters = new ListTag();
        for (UUID id : pendingHunters) { CompoundTag tag = new CompoundTag(); tag.putUUID("id", id); hunters.add(tag); }
        root.put("pending_hunters", hunters);
        ListTag artifactTags=new ListTag();
        for(var entry:npcArtifactDeadlines.entrySet()){
            var tag=new CompoundTag();tag.putUUID("hunter",entry.getKey().hunter());
            tag.putString("family",entry.getKey().family());tag.putLong("ready_at",entry.getValue());
            artifactTags.add(tag);
        }
        root.put("npc_artifact_deadlines",artifactTags);
        ListTag surveyTags=new ListTag();
        for(var entry:scoutReports.entrySet()){
            var tag=new CompoundTag();var report=entry.getValue();
            tag.putUUID("hunter",entry.getKey());tag.putUUID("gate",report.gate());
            tag.putString("dimension",report.dimension());tag.putString("dungeon",report.dungeon());tag.putString("rank",report.rank());
            tag.putInt("x",report.x());tag.putInt("y",report.y());tag.putInt("z",report.z());tag.putLong("observed_at",report.observedAt());
            surveyTags.add(tag);
        }
        root.put("npc_gate_surveys",surveyTags);
        ListTag productionTags=new ListTag();
        for(var entry:production.entrySet()){
            var tag=productionKeyTag(entry.getKey());var evidence=entry.getValue();
            tag.putLong("completed",evidence.completedOrders());tag.putLong("first",evidence.firstCycle());tag.putLong("last",evidence.lastCycle());
            productionTags.add(tag);
        }
        root.put("regional_production",productionTags);
        if(!workshopJobs.isEmpty())root.put("workshop_jobs",WorkshopReservations.save(this));
        if(!workshopTransfers.isEmpty())root.put("workshop_transfers",WorkshopTransfers.save(this));
        if(!workshopCaptures.isEmpty())root.put("workshop_captures",WorkshopCollection.saveCaptures(this));
        if(!workshopClosed.isEmpty())root.put("workshop_closed",WorkshopCollection.saveClosed(this));
        if(!workshopFurnishings.isEmpty())root.put("workshop_furnishings",WorkshopCityFurnishing.save(this));
        if(!workshopFuel.isEmpty())root.put("workshop_fuel",WorkshopFuel.save(this));
        ListTag lotTags = new ListTag();
        for (Lot lot : lots.values()) {
            CompoundTag tag = new CompoundTag(); tag.putUUID("id", lot.id); tag.put("owner", ownerTag(lot.owner));
            tag.put("stack", lot.stack.copy()); tag.putString("title", lot.title); tag.putString("status", lot.status.name());
            tag.putLong("created", lot.createdCycle); tag.putLong("owned_since",lot.ownedSinceCycle); tag.putLong("opened", lot.openedCycle); tag.putLong("ends", lot.endsCycle);
            tag.putLong("reserve", lot.reserve); tag.putLong("bid", lot.bid); tag.putInt("bids", lot.bids);
            if (lot.bidder != null) tag.put("bidder", ownerTag(lot.bidder));
            tag.putBoolean("equipped", lot.equipped); tag.putString("previous_weapon", lot.precedingWeapon);
            if(!lot.pressShop.isEmpty())tag.putString("press_shop",lot.pressShop);
            if(lot.dutyArmament)tag.putBoolean("duty_armament",true);
            if(lot.dungeonMaterialSource!=null)tag.putUUID("dungeon_material_source",lot.dungeonMaterialSource);
            if(lot.materialProcessed)tag.putBoolean("material_processed",true);
            tag.putString("armor_slot",lot.armorSlot);
            if(lot.armorViewEntity!=null)tag.putUUID("armor_view_entity",lot.armorViewEntity);
            tag.putString("accessory_slot",lot.accessorySlot);
            tag.putLong("accessory_selected_at",lot.accessorySelectedAt);
            tag.putLong("last_action", lot.lastActionCycle);
            tag.putInt("stock_country", lot.stockCountry); tag.putBoolean("regional_bid", lot.regionalBid);
            if (lot.workshopStock != null) {
                if (!lot.workshopStock.matches(lot)) throw new IllegalStateException("Lost workshop stock custody");
                tag.put("workshop_stock", lot.workshopStock.save());
            }
            if (lot.workshopShipment != null) {
                if (!lot.workshopShipment.matches(lot)) throw new IllegalStateException("Lost shipment custody");
                tag.put("workshop_shipment", lot.workshopShipment.save());
            }
            if (lot.freight != null) {
                var transit = lot.freight; CompoundTag freight = new CompoundTag();
                freight.putInt("from", transit.leg().from()); freight.putInt("to", transit.leg().to());
                freight.putInt("days", transit.leg().days()); freight.putInt("worked", transit.workedDays());
                freight.putLong("last_cycle", transit.lastCycle()); tag.put("freight", freight);
            }
            if(lot.refining!=null){
                var work=productionKeyTag(lot.refining.production());
                work.putUUID("fuel",lot.refining.fuel());work.putInt("required",lot.refining.required());work.putInt("completed",lot.refining.completed());
                tag.put("refining",work);
            }
            if(lot.refiningFor!=null)tag.putUUID("refining_for",lot.refiningFor);
            if(lot.workshopFor!=null)tag.putUUID("workshop_for",lot.workshopFor);
            if(lot.uniqueAegis){tag.putBoolean("unique_aegis",true);tag.putLong("unique_last_paid",lot.uniqueLastPaid);}
            if(lot.authorityFragment!=null)tag.putUUID("authority_fragment",lot.authorityFragment);
            if(lot.authorityReceipt!=null)tag.put("authority_receipt",com.huntersandgates.monarch.AuthorityFragmentReceiptNbt.write(lot.authorityReceipt));
            lotTags.add(tag);
        }
        root.put("lots", lotTags);
        if(!retiredMaterialSources.isEmpty()){
            ListTag receipts=new ListTag();
            for(UUID source:retiredMaterialSources){
                CompoundTag receipt=new CompoundTag();receipt.putUUID("source",source);receipts.add(receipt);
            }
            root.put("retired_material_sources",receipts);
        }
        ListTag paymentTags = new ListTag();
        for (Payment payment : payments.values()) {
            CompoundTag tag = new CompoundTag(); tag.putUUID("id", payment.id); tag.put("owner", ownerTag(payment.owner));
            tag.putLong("amount", payment.amount); tag.putString("reason", payment.reason); paymentTags.add(tag);
        }
        root.put("payments", paymentTags);
        ListTag orderTags = new ListTag();
        for (Order order : orders.values()) {
            CompoundTag tag = new CompoundTag(); tag.putUUID("id", order.id); tag.putUUID("player", order.player);
            tag.putUUID("specialist", order.specialist); tag.putString("description", order.description);
            tag.put("inputs", stackTags(order.inputs)); tag.put("outputs", stackTags(order.outputs));
            tag.putLong("fee", order.fee); tag.putInt("required", order.requiredWork); tag.putInt("completed", order.completedWork);
            tag.putString("profession",order.profession);
            if(order.production!=null)tag.put("production",productionKeyTag(order.production));
            if(order.assay!=null){
                var assay=new CompoundTag();assay.putString("metal",order.assay.metal().name());
                assay.putLong("started",order.assay.startedCycle());tag.put("assay",assay);
            }
            if(order.publicity!=null){
                CompoundTag print=new CompoundTag();
                print.putUUID("subject",order.publicity.subject());
                print.putInt("country",order.publicity.country());
                print.putString("edition",order.publicity.edition().name());
                tag.put("publicity",print);
            }
            tag.putLong("last_work", order.lastWorkCycle); tag.putString("status", order.status.name()); orderTags.add(tag);
        }
        root.put("orders", orderTags);
        ListTag contractTags = new ListTag();
        for (Contract contract : contracts.values()) {
            CompoundTag tag = new CompoundTag(); tag.putUUID("id", contract.id); tag.putString("kind", contract.kind.name());
            tag.put("customer", ownerTag(contract.customer));
            if (contract.specialist != null) tag.putUUID("specialist", contract.specialist);
            if (contract.sponsorGuild != null) tag.putUUID("sponsor_guild",contract.sponsorGuild);
            tag.putLong("created", contract.createdCycle); tag.putLong("ends", contract.endsCycle);
            tag.putLong("last_work", contract.lastWorkCycle); tag.putLong("escrow", contract.escrow);
            tag.putLong("checkpoint", contract.checkpoint); tag.putLong("rate", contract.rate);
            tag.putBoolean("claim_observed", contract.claimObserved); tag.putBoolean("added_alliance", contract.addedAlliance);
            tag.putString("status", contract.status.name()); contractTags.add(tag);
        }
        root.put("contracts", contractTags); root.put("organizations",organizations.toTag()); return root;
    }

    /** Invalid/future records must be quarantined by the enclosing native carrier. */
    public static CommerceState fromTag(CompoundTag root) {
        if (!root.contains("schema", Tag.TAG_INT) || root.getInt("schema") != 1) throw new IllegalArgumentException("Unknown commerce schema");
        CommerceState state = new CommerceState();
        if(root.contains("organizations"))state.organizations=OrganizationsState.fromTag(compound(root,"organizations"));
        state.insuranceReserve = number(root, "insurance_reserve", 0, MAX_PRICE);
        state.pendingCycle = number(root, "pending_cycle", -1, Long.MAX_VALUE);
        ListTag actors = list(root, "pending_hunters", MAX_ACTORS);
        var unique = new java.util.HashSet<UUID>();
        for (Tag actor : actors) {
            UUID id = uuid((CompoundTag) actor, "id");
            if (!unique.add(id)) throw new IllegalArgumentException("Duplicate queued hunter");
            state.pendingHunters.add(id);
        }
        state.hunterCursor = integer(root, "hunter_cursor", 0, state.pendingHunters.size());
        state.lotCursor = integer(root, "lot_cursor", 0, MAX_LOTS);
        state.orderCursor = integer(root, "order_cursor", 0, MAX_ORDERS);
        state.contractCursor = integer(root, "contract_cursor", 0, MAX_CONTRACTS);
        if(root.contains("npc_artifact_deadlines"))
            for(Tag value:list(root,"npc_artifact_deadlines",MAX_ARTIFACT_DEADLINES)){
                var tag=(CompoundTag)value;
                var family=string(tag,"family",64);
                if(!NPC_ARTIFACT_FAMILIES.contains(family))throw new IllegalArgumentException("Unsupported NPC artifact family");
                var key=new ArtifactDeadline(uuid(tag,"hunter"),family);
                uniquePut(state.npcArtifactDeadlines,key,number(tag,"ready_at",1,Long.MAX_VALUE));
            }
        if(root.contains("npc_gate_surveys"))
            for(Tag value:list(root,"npc_gate_surveys",MAX_SCOUT_REPORTS)){
                var tag=(CompoundTag)value;
                var report=new ScoutReport(uuid(tag,"gate"),string(tag,"dimension",128),string(tag,"dungeon",160),
                    string(tag,"rank",48),integer(tag,"x",Integer.MIN_VALUE,Integer.MAX_VALUE),
                    integer(tag,"y",Integer.MIN_VALUE,Integer.MAX_VALUE),integer(tag,"z",Integer.MIN_VALUE,Integer.MAX_VALUE),
                    number(tag,"observed_at",0,Long.MAX_VALUE));
                uniquePut(state.scoutReports,uuid(tag,"hunter"),report);
            }
        if(root.contains("regional_production"))
            for(Tag row:list(root,"regional_production",MAX_PRODUCTION_KEYS)){
                var tag=(CompoundTag)row;
                var key=productionKey(tag);
                long first=number(tag,"first",0,Long.MAX_VALUE);
                uniquePut(state.production,key,new IndustrialKnowledge.Evidence(number(tag,"completed",1,Long.MAX_VALUE),
                    first,number(tag,"last",first,Long.MAX_VALUE)));
            }
        var armorSlots=new java.util.HashSet<String>();
        var accessorySlots=new java.util.HashSet<String>();
        boolean liveUnique=false;
        for (Tag entry : list(root, "lots", MAX_LOTS)) {
            CompoundTag tag = (CompoundTag) entry;
            Lot lot = new Lot(uuid(tag, "id"), owner(tag, "owner"), compound(tag, "stack"),
                    string(tag, "title", 160), number(tag, "created", 0, Long.MAX_VALUE));
            lot.status = LotStatus.valueOf(string(tag, "status", 24));
            lot.dungeonMaterialSource=tag.contains("dungeon_material_source")?uuid(tag,"dungeon_material_source"):null;
            lot.authorityFragment=tag.contains("authority_fragment")?uuid(tag,"authority_fragment"):null;
            if(tag.contains("authority_receipt"))
                lot.authorityReceipt=com.huntersandgates.monarch.AuthorityFragmentReceiptNbt.read(compound(tag,"authority_receipt"));
            if(lot.authorityReceipt!=null&&!lot.authorityReceipt.fragment().equals(lot.authorityFragment))
                throw new IllegalArgumentException("Native Authority receipt lost its original lot identity");
            if(lot.owner.kind()==Kind.GUILD&&lot.dungeonMaterialSource==null&&lot.authorityFragment==null)
                throw new IllegalArgumentException("Unsupported unproven guild item owner");
            lot.openedCycle = number(tag, "opened", 0, Long.MAX_VALUE); lot.endsCycle = number(tag, "ends", 0, Long.MAX_VALUE);
            // Legacy stored lots use their latest closed auction as a conservative
            // lower bound for ownership age; never invent an earlier acquisition.
            lot.ownedSinceCycle=tag.contains("owned_since")?number(tag,"owned_since",lot.createdCycle,Long.MAX_VALUE):
                    lot.status==LotStatus.STORED?Math.max(lot.createdCycle,lot.endsCycle):lot.createdCycle;
            lot.reserve = number(tag, "reserve", 0, MAX_PRICE); lot.bid = number(tag, "bid", 0, MAX_PRICE);
            lot.bids = integer(tag, "bids", 0, 1_000_000); lot.bidder = tag.contains("bidder") ? owner(tag, "bidder") : null;
            if ((lot.bidder == null) != (lot.bid == 0) || lot.owner.equals(lot.bidder)) throw new IllegalArgumentException("Invalid auction escrow");
            lot.equipped = flag(tag, "equipped"); lot.precedingWeapon = string(tag, "previous_weapon", 256);
            lot.armorSlot=tag.contains("armor_slot")?string(tag,"armor_slot",16):"";
            lot.armorViewEntity=tag.contains("armor_view_entity")?uuid(tag,"armor_view_entity"):null;
            if(!lot.armorSlot.isEmpty()){
                if(!List.of("HEAD","CHEST","LEGS","FEET").contains(lot.armorSlot)
                        ||!lot.equipped||lot.status!=LotStatus.STORED||lot.owner.kind()!=Kind.HUNTER
                        ||!armorSlots.add(lot.owner.id()+"/"+lot.armorSlot))
                    throw new IllegalArgumentException("Invalid or duplicate owned armor slot");
            }else if(lot.armorViewEntity!=null)throw new IllegalArgumentException("Armor lease without slot");
            lot.accessorySlot=tag.contains("accessory_slot")?string(tag,"accessory_slot",16):"";
            lot.accessorySelectedAt=tag.contains("accessory_selected_at")
                ?number(tag,"accessory_selected_at",-1,Long.MAX_VALUE):-1;
            if(!lot.accessorySlot.isEmpty()){
                if(!List.of("necklace","ring_1","ring_2","back").contains(lot.accessorySlot)
                        ||lot.accessorySelectedAt<0||lot.equipped||!lot.armorSlot.isEmpty()
                        ||lot.status!=LotStatus.STORED||lot.owner.kind()!=Kind.HUNTER
                        ||!accessorySlots.add(lot.owner.id()+"/"+lot.accessorySlot))
                    throw new IllegalArgumentException("Invalid or duplicate NPC accessory slot");
            }else if(lot.accessorySelectedAt!=-1)throw new IllegalArgumentException("Accessory selection clock without slot");
            lot.pressShop=tag.contains("press_shop")?string(tag,"press_shop",96):"";
            lot.dutyArmament=tag.contains("duty_armament")&&flag(tag,"duty_armament");
            lot.materialProcessed=tag.contains("material_processed")&&flag(tag,"material_processed");
            if(lot.materialProcessed&&lot.dungeonMaterialSource==null
                    ||lot.dungeonMaterialSource!=null&&(!lot.id.equals(materialLotId(lot.dungeonMaterialSource))
                    ||lot.owner.kind()==Kind.CIVILIAN
                    ||lot.bidder!=null&&lot.bidder.kind()!=Kind.PLAYER
                        &&(lot.bidder.kind()!=Kind.HUNTER||lot.owner.kind()!=Kind.GUILD||lot.materialProcessed)
                    ||lot.equipped||lot.dutyArmament||!lot.pressShop.isEmpty()
                    ||lot.owner.kind()==Kind.GUILD&&(lot.materialProcessed||lot.status==LotStatus.CLAIMED)
                    ||lot.owner.kind()==Kind.HUNTER&&lot.status==LotStatus.CLAIMED))
                throw new IllegalArgumentException("Invalid native dungeon material lot");
            if(lot.dutyArmament&&(lot.equipped||!lot.pressShop.isEmpty())
                    ||(lot.owner.kind()==Kind.CIVILIAN||lot.bidder!=null&&lot.bidder.kind()==Kind.CIVILIAN)&&!lot.dutyArmament)
                throw new IllegalArgumentException("Invalid civilian duty equipment ownership");
            if(!lot.pressShop.isEmpty()&&(!lot.pressShop.matches("f/[0-9]{1,2}/[0-9]/shop/[0-9]{1,2}")
                    ||lot.owner.kind()!=Kind.HUNTER||lot.status!=LotStatus.STORED||lot.equipped||lot.reserve<1))
                throw new IllegalArgumentException("Invalid press shelf lot");
            lot.lastActionCycle = number(tag, "last_action", -1, Long.MAX_VALUE);
            if (tag.contains("stock_country")) lot.stockCountry = integer(tag, "stock_country", -1, 31);
            if (tag.contains("workshop_stock"))
                lot.workshopStock = WorkshopStock.load(compound(tag, "workshop_stock"), lot);
            if (tag.contains("regional_bid")) lot.regionalBid = flag(tag, "regional_bid");
            if (tag.contains("freight")) {
                var freight = compound(tag, "freight");
                if (!freight.getAllKeys().equals(java.util.Set.of("from","to","days","worked","last_cycle")))
                    throw new IllegalArgumentException("Invalid freight record");
                var leg = new RegionalFreightRouting.Leg(integer(freight,"from",0,31), integer(freight,"to",0,31),
                        integer(freight,"days",1,RegionalFreightRouting.MAX_LEG_DAYS));
                lot.freight = new RegionalFreightRouting.Transit(leg, integer(freight,"worked",0,leg.days()),
                        number(freight,"last_cycle",0,Long.MAX_VALUE));
            }
            if (lot.regionalBid && (lot.status != LotStatus.AUCTION || lot.bidder == null
                    || lot.bidder.kind() != Kind.HUNTER || lot.stockCountry < 0))
                throw new IllegalArgumentException("Invalid funded regional bid");
            if (lot.status == LotStatus.IN_TRANSIT && (lot.owner.kind() != Kind.HUNTER || lot.stockCountry < 0
                    || lot.equipped || lot.lastActionCycle < 0))
                throw new IllegalArgumentException("Invalid regional cargo custody");
            if (lot.freight != null && (lot.status != LotStatus.IN_TRANSIT || lot.freight.arrived()
                    || lot.freight.leg().from() != lot.stockCountry || lot.freight.lastCycle() > lot.lastActionCycle))
                throw new IllegalArgumentException("Invalid regional freight checkpoint");
            if(lot.status==LotStatus.IN_TRANSIT&&(!lot.accessorySlot.isEmpty()||!lot.armorSlot.isEmpty()||lot.armorViewEntity!=null))
                throw new IllegalArgumentException("Undelivered item cannot have a physical or logical equipment slot");
            if(tag.contains("refining")){
                var work=compound(tag,"refining");
                lot.refining=new RefiningJob(uuid(work,"fuel"),productionKey(work),integer(work,"required",1,30),integer(work,"completed",0,29));
            }
            if(tag.contains("refining_for"))lot.refiningFor=uuid(tag,"refining_for");
            if(tag.contains("workshop_for"))lot.workshopFor=uuid(tag,"workshop_for");
            if(lot.status==LotStatus.REFINING){
                if(lot.owner.kind()!=Kind.HUNTER||lot.stockCountry<0||lot.equipped||!lot.accessorySlot.isEmpty()
                        ||!lot.armorSlot.isEmpty()||lot.armorViewEntity!=null||lot.lastActionCycle<0
                        ||(lot.refining==null)==(lot.refiningFor==null))
                    throw new IllegalArgumentException("Invalid locked refining stock");
                if(lot.refining!=null&&(lot.refining.fuel().equals(lot.id)||lot.refining.production().country()!=lot.stockCountry
                        ||!state.canReserveProduction(lot.refining.production())))
                    throw new IllegalArgumentException("Invalid refining evidence reservation");
            }else if(lot.refining!=null||lot.refiningFor!=null)throw new IllegalArgumentException("Unlocked lot retains refining state");
            if(tag.contains("unique_aegis")){
                lot.uniqueAegis=flag(tag,"unique_aegis");
                if(!lot.uniqueAegis)throw new IllegalArgumentException("Unexpected inactive unique custody record");
                lot.uniqueLastPaid=number(tag,"unique_last_paid",0,MAX_PRICE);
                if(lot.equipped||lot.refining!=null||lot.refiningFor!=null
                        ||(!lot.accessorySlot.isEmpty()&&!lot.accessorySlot.equals("necklace"))
                        ||lot.status==LotStatus.REFINING||lot.owner.kind()==Kind.GUILD)
                    throw new IllegalArgumentException("Invalid unique relic custody");
                if(lot.status!=LotStatus.CLAIMED){
                    if(liveUnique||!"huntersgates:eternal_aegis".equals(lot.stack.getString("id")))
                        throw new IllegalArgumentException("Duplicate or invalid unique relic original");
                    liveUnique=true;
                }
            }else if(tag.contains("unique_last_paid"))throw new IllegalArgumentException("Unique paid price without custody");
            if(lot.authorityFragment!=null){
                if(lot.authorityFragment.equals(new UUID(0,0))||lot.owner.kind()==Kind.CIVILIAN
                        ||lot.bidder!=null&&lot.bidder.kind()==Kind.CIVILIAN
                        ||lot.uniqueAegis||lot.dungeonMaterialSource!=null||lot.dutyArmament||lot.equipped
                        ||!lot.pressShop.isEmpty()||!lot.accessorySlot.isEmpty()||!lot.armorSlot.isEmpty()
                        ||lot.armorViewEntity!=null||lot.workshopFor!=null||lot.refining!=null||lot.refiningFor!=null
                        ||!java.util.Set.of(LotStatus.STORED,LotStatus.AUCTION,LotStatus.IN_TRANSIT,LotStatus.CLAIMED).contains(lot.status)
                        ||lot.status!=LotStatus.CLAIMED&&(!"huntersgates:authority_fragment".equals(lot.stack.getString("id"))
                            ||lot.stack.contains("count")&&(!lot.stack.contains("count",Tag.TAG_INT)||lot.stack.getInt("count")!=1)))
                    throw new IllegalArgumentException("Invalid original Authority Fragment lot");
                if(lot.authorityReceipt!=null){
                    boolean removed=lot.authorityReceipt.role()==com.huntersandgates.monarch.AuthorityFragmentReceipt.Role.REMOVED
                            ||lot.authorityReceipt.role()==com.huntersandgates.monarch.AuthorityFragmentReceipt.Role.CONSUMED;
                    if(removed!=(lot.status==LotStatus.CLAIMED))
                        throw new IllegalArgumentException("Native Authority receipt contradicts lot custody");
                }
            }
            if (lot.status == LotStatus.AUCTION && (lot.reserve < 1 || lot.endsCycle <= lot.openedCycle || lot.equipped))
                throw new IllegalArgumentException("Invalid active auction");
            if ((lot.dutyArmament||lot.dungeonMaterialSource!=null||!lot.pressShop.isEmpty())
                    &&(lot.uniqueAegis||!lot.accessorySlot.isEmpty()||!lot.armorSlot.isEmpty()
                        ||lot.workshopFor!=null||lot.refining!=null||lot.refiningFor!=null
                        ||lot.status==LotStatus.FIXED_PRICE))
                throw new IllegalArgumentException("Conflicting special lot custody");
            if (lot.status == LotStatus.FIXED_PRICE && ((lot.owner.kind()!=Kind.PLAYER&&lot.owner.kind()!=Kind.HUNTER)||lot.reserve<1
                    ||lot.openedCycle<lot.createdCycle||lot.endsCycle<=lot.openedCycle
                    ||lot.endsCycle-lot.openedCycle>7||lot.equipped||lot.bids!=0||lot.bid!=0||lot.bidder!=null))
                throw new IllegalArgumentException("Invalid active fixed-price listing");
            if (lot.status != LotStatus.AUCTION && lot.bidder != null) throw new IllegalArgumentException("Closed auction retains escrow");
            if (lot.status == LotStatus.CLAIMED && (!lot.stack.isEmpty() || lot.equipped)) throw new IllegalArgumentException("Claimed lot retains item");
            if (lot.status != LotStatus.CLAIMED && lot.stack.isEmpty()) throw new IllegalArgumentException("Live lot lost its item");
            if (tag.contains("workshop_shipment"))
                lot.workshopShipment = WorkshopShipment.load(compound(tag, "workshop_shipment"), lot);
            uniquePut(state.lots, lot.id, lot);
        }
        var refiningOwners=new java.util.HashSet<Owner>();
        for(var lot:state.lots.values()){
            if(lot.refining!=null){
                var fuel=state.lots.get(lot.refining.fuel());
                if(fuel==null||fuel.status!=LotStatus.REFINING||!lot.id.equals(fuel.refiningFor)
                        ||!lot.owner.equals(fuel.owner)||lot.stockCountry!=fuel.stockCountry||!refiningOwners.add(lot.owner))
                    throw new IllegalArgumentException("Unmatched or duplicate refining custody");
            }
            if(lot.refiningFor!=null){
                var raw=state.lots.get(lot.refiningFor);
                if(raw==null||raw.refining==null||!raw.refining.fuel().equals(lot.id))
                    throw new IllegalArgumentException("Orphan refining fuel");
            }
        }
        if(root.contains("retired_material_sources")){
            for(Tag entry:list(root,"retired_material_sources",MAX_MATERIAL_SOURCES)){
                CompoundTag receipt=(CompoundTag)entry;
                if(!receipt.getAllKeys().equals(java.util.Set.of("source")))
                    throw new IllegalArgumentException("Invalid material recovery receipt");
                UUID source=uuid(receipt,"source");
                if(state.lots.containsKey(materialLotId(source))||!state.retiredMaterialSources.add(source))
                    throw new IllegalArgumentException("Duplicate material recovery identity");
            }
        }
        if(state.materialSourceCount()>MAX_MATERIAL_SOURCES)
            throw new IllegalArgumentException("Material recovery receipt capacity exceeded");
        for (Tag entry : list(root, "payments", MAX_PAYMENTS)) {
            CompoundTag tag = (CompoundTag) entry;
            Payment payment = new Payment(uuid(tag, "id"), owner(tag, "owner"), number(tag, "amount", 1, MAX_PRICE), string(tag, "reason", 96));
            uniquePut(state.payments, payment.id, payment);
        }
        var assayReservations=new java.util.HashSet<String>();
        for (Tag entry : list(root, "orders", MAX_ORDERS)) {
            CompoundTag tag = (CompoundTag) entry;
            Order order = new Order(uuid(tag, "id"), uuid(tag, "player"), uuid(tag, "specialist"), string(tag, "description", 160),
                    readStacks(tag, "inputs"), readStacks(tag, "outputs"), number(tag, "fee", 1, MAX_PRICE),
                    integer(tag, "required", 1, 30), number(tag, "last_work", 0, Long.MAX_VALUE));
            order.completedWork = integer(tag, "completed", 0, order.requiredWork);
            order.profession=tag.contains("profession")?string(tag,"profession",32):"";
            if(tag.contains("production"))order.production=productionKey(compound(tag,"production"));
            order.status = OrderStatus.valueOf(string(tag, "status", 24));
            if(tag.contains("assay")){
                var assay=compound(tag,"assay");
                order.assay=new com.huntersandgates.equipment.MaterialAssay(
                    com.huntersandgates.equipment.GateDepositPlan.Metal.valueOf(string(assay,"metal",24)),
                    number(assay,"started",0,Long.MAX_VALUE));
                if(!java.util.Set.of("BLACKSMITH","ENGINEER").contains(order.profession)||tag.contains("publicity")
                        ||!order.assay.validEscrow(order.status.name(),order.completedWork,order.requiredWork,
                            order.lastWorkCycle,order.inputs.size(),order.outputs.size())
                        ||order.production!=null&&(!order.production.recipe().equals(order.assay.recipe())
                            ||!order.production.item().equals(order.assay.output())))
                    throw new IllegalArgumentException("Invalid paid material assay escrow");
            }
            if(tag.contains("publicity")){
                CompoundTag print=compound(tag,"publicity");
                order.publicity=new PublicityOrder(uuid(print,"subject"),integer(print,"country",0,31),
                        PublicityOrder.Edition.valueOf(string(print,"edition",16)));
                if(!"REPORTER".equals(order.profession)||!PublicityOrder.validEscrow(order.status.name(),
                        order.completedWork,order.requiredWork,order.inputs.size(),order.outputs.size()))
                    throw new IllegalArgumentException("Invalid print commission escrow");
            }
            if (order.status == OrderStatus.CLAIMED && (!order.inputs.isEmpty() || !order.outputs.isEmpty()))
                throw new IllegalArgumentException("Claimed order retains items");
            if (order.status == OrderStatus.READY && (!order.inputs.isEmpty() || order.completedWork != order.requiredWork))
                throw new IllegalArgumentException("Completed order retained ingredients");
            if (order.status == OrderStatus.CANCELLED && !order.outputs.isEmpty()) throw new IllegalArgumentException("Cancelled order retains products");
            if(order.status==OrderStatus.WORKING&&order.production!=null
                    &&(order.completedWork>=order.requiredWork||order.inputs.isEmpty()||order.outputs.isEmpty()
                    ||!state.canReserveProduction(order.production)))
                throw new IllegalArgumentException("Invalid unfinished regional production reservation");
            if(order.assay!=null&&(order.status==OrderStatus.WORKING||order.status==OrderStatus.READY)
                    &&!assayReservations.add(order.player+"/"+order.assay.recipe()))
                throw new IllegalArgumentException("Duplicate pending private material assay");
            uniquePut(state.orders, order.id, order);
        }
        for (Tag entry : list(root, "contracts", MAX_CONTRACTS)) {
            CompoundTag tag = (CompoundTag) entry;
            Contract contract = new Contract(uuid(tag, "id"), ContractKind.valueOf(string(tag, "kind", 24)), owner(tag, "customer"),
                    tag.contains("specialist") ? uuid(tag, "specialist") : null,
                    number(tag, "created", 0, Long.MAX_VALUE), number(tag, "ends", 0, Long.MAX_VALUE),
                    number(tag, "escrow", 0, MAX_PRICE), number(tag, "checkpoint", 0, Long.MAX_VALUE), number(tag, "rate", 0, MAX_PRICE));
            if(contract.customer.kind()==Kind.CIVILIAN)throw new IllegalArgumentException("Civilian equipment owners cannot create Hunter contracts");
            contract.lastWorkCycle = number(tag, "last_work", contract.createdCycle, Long.MAX_VALUE);
            contract.sponsorGuild=tag.contains("sponsor_guild")?uuid(tag,"sponsor_guild"):null;
            contract.claimObserved = flag(tag, "claim_observed"); contract.addedAlliance = flag(tag, "added_alliance");
            contract.status = ContractStatus.valueOf(string(tag, "status", 24));
            if (contract.status != ContractStatus.ACTIVE && contract.escrow != 0) throw new IllegalArgumentException("Closed contract retains escrow");
            if (contract.kind != ContractKind.INSURANCE && contract.specialist == null
                    &&!(contract.kind==ContractKind.SPONSORSHIP&&contract.sponsorGuild!=null)) throw new IllegalArgumentException("Missing service provider");
            if(contract.sponsorGuild!=null&&(contract.kind!=ContractKind.SPONSORSHIP||contract.specialist!=null))throw new IllegalArgumentException("Invalid organization sponsor");
            uniquePut(state.contracts, contract.id, contract);
        }
        WorkshopReservations.load(state,root);
        WorkshopTransfers.load(state,root);
        WorkshopCollection.load(state,root);
        WorkshopCityFurnishing.load(state,root);
        WorkshopFuel.load(state,root);
        return state;
    }

    static long price(long value) { if (value < 1 || value > MAX_PRICE) throw new IllegalArgumentException("Invalid price"); return value; }
    static long nonnegative(long value) { if (value < 0) throw new IllegalArgumentException("Negative commerce value"); return value; }
    static String bounded(String value, int max) {
        Objects.requireNonNull(value);
        if (value.length() > max) throw new IllegalArgumentException("Commerce text too long"); return value;
    }
    private static List<CompoundTag> copyStacks(List<CompoundTag> values) {
        if (values.size() > 32) throw new IllegalArgumentException("Too many commission stacks");
        var result = new ArrayList<CompoundTag>(); for (var value : values) result.add(Objects.requireNonNull(value).copy()); return result;
    }
    private static ListTag stackTags(List<CompoundTag> stacks) { ListTag list = new ListTag(); stacks.forEach(stack -> list.add(stack.copy())); return list; }
    private static List<CompoundTag> readStacks(CompoundTag root, String key) {
        var result = new ArrayList<CompoundTag>(); for (Tag value : list(root, key, 32)) result.add(((CompoundTag) value).copy()); return result;
    }
    private static CompoundTag ownerTag(Owner owner) { CompoundTag tag = new CompoundTag(); tag.putUUID("id", owner.id()); tag.putString("kind", owner.kind().name()); return tag; }
    private static Owner owner(CompoundTag root, String key) { CompoundTag tag = compound(root, key); return new Owner(Kind.valueOf(string(tag, "kind", 16)), uuid(tag, "id")); }
    private static UUID uuid(CompoundTag root, String key) { if (!root.hasUUID(key)) throw new IllegalArgumentException("Missing identity: " + key); return root.getUUID(key); }
    private static String string(CompoundTag root, String key, int max) { if (!root.contains(key, Tag.TAG_STRING)) throw new IllegalArgumentException("Invalid text: " + key); return bounded(root.getString(key), max); }
    private static boolean flag(CompoundTag root, String key) { if (!root.contains(key, Tag.TAG_BYTE) || (root.getByte(key) != 0 && root.getByte(key) != 1)) throw new IllegalArgumentException("Invalid flag: " + key); return root.getBoolean(key); }
    private static CompoundTag compound(CompoundTag root, String key) { if (!root.contains(key, Tag.TAG_COMPOUND)) throw new IllegalArgumentException("Missing record: " + key); return root.getCompound(key); }
    private static long number(CompoundTag root, String key, long min, long max) { if (!root.contains(key, Tag.TAG_LONG)) throw new IllegalArgumentException("Invalid integer: " + key); long v=root.getLong(key); if(v<min||v>max) throw new IllegalArgumentException("Out of range: " + key); return v; }
    private static int integer(CompoundTag root, String key, int min, int max) { if (!root.contains(key, Tag.TAG_INT)) throw new IllegalArgumentException("Invalid integer: " + key); int v=root.getInt(key); if(v<min||v>max) throw new IllegalArgumentException("Out of range: " + key); return v; }
    private static ListTag list(CompoundTag root, String key, int max) {
        if (!(root.get(key) instanceof ListTag list) || list.size() > max || (!list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND))
            throw new IllegalArgumentException("Invalid bounded list: " + key);
        return list;
    }
    private static <K,T> void uniquePut(Map<K,T> map, K id, T value) { if (map.putIfAbsent(id, value) != null) throw new IllegalArgumentException("Duplicate commerce identity"); }
}
