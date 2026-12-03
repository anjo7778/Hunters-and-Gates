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
    public enum LotStatus { STORED, AUCTION, CLAIMED }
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
        public long openedCycle;
        public long endsCycle;
        public long reserve;
        public long bid;
        public Owner bidder;
        public int bids;
        public boolean equipped;
        /** Exact conventional duty item. Never a native magical weapon loadout. */
        public boolean dutyArmament;
        /** Finite paid native inventory stock, never a main-hand equipment lot. */
        public boolean dutySupply;
        /** Native drop identity; a material lot keeps its exact source through sale and claim. */
        public UUID dungeonMaterialSource;
        /** The sole source lot has been transformed by an admitted native workshop recipe. */
        public boolean materialProcessed;
        // A fixed-price consignment remains the original NPC-owned exact item lot.
        public String pressShop = "";
        public String precedingWeapon = "";
        public long lastActionCycle = -1;
        public Lot(UUID id, Owner owner, CompoundTag stack, String title, long cycle) {
            this.id = Objects.requireNonNull(id); this.owner = Objects.requireNonNull(owner);
            this.stack = Objects.requireNonNull(stack).copy(); this.title = bounded(title, 160);
            this.createdCycle = nonnegative(cycle);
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
        // Additive metadata. Legacy orders have no print specification.
        public PublicityOrder publicity;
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
    boolean pruneClaimedLots(){
        boolean changed=false;
        var iterator=lots.values().iterator();
        while(iterator.hasNext()){
            Lot lot=iterator.next();
            if(lot.status!=LotStatus.CLAIMED)continue;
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
    public OrganizationsState organizations() { return organizations; }
    public Lot lot(UUID id) { return lots.get(id); }
    public Order order(UUID id) { return orders.get(id); }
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
        ListTag lotTags = new ListTag();
        for (Lot lot : lots.values()) {
            CompoundTag tag = new CompoundTag(); tag.putUUID("id", lot.id); tag.put("owner", ownerTag(lot.owner));
            tag.put("stack", lot.stack.copy()); tag.putString("title", lot.title); tag.putString("status", lot.status.name());
            tag.putLong("created", lot.createdCycle); tag.putLong("opened", lot.openedCycle); tag.putLong("ends", lot.endsCycle);
            tag.putLong("reserve", lot.reserve); tag.putLong("bid", lot.bid); tag.putInt("bids", lot.bids);
            if (lot.bidder != null) tag.put("bidder", ownerTag(lot.bidder));
            tag.putBoolean("equipped", lot.equipped); tag.putString("previous_weapon", lot.precedingWeapon);
            if(!lot.pressShop.isEmpty())tag.putString("press_shop",lot.pressShop);
            if(lot.dutyArmament)tag.putBoolean("duty_armament",true);
            if(lot.dutySupply)tag.putBoolean("duty_supply",true);
            if(lot.dungeonMaterialSource!=null)tag.putUUID("dungeon_material_source",lot.dungeonMaterialSource);
            if(lot.materialProcessed)tag.putBoolean("material_processed",true);
            tag.putLong("last_action", lot.lastActionCycle); lotTags.add(tag);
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
        for (Tag entry : list(root, "lots", MAX_LOTS)) {
            CompoundTag tag = (CompoundTag) entry;
            Lot lot = new Lot(uuid(tag, "id"), owner(tag, "owner"), compound(tag, "stack"),
                    string(tag, "title", 160), number(tag, "created", 0, Long.MAX_VALUE));
            lot.status = LotStatus.valueOf(string(tag, "status", 24));
            lot.dungeonMaterialSource=tag.contains("dungeon_material_source")?uuid(tag,"dungeon_material_source"):null;
            if(lot.owner.kind()==Kind.GUILD&&lot.dungeonMaterialSource==null)
                throw new IllegalArgumentException("Unsupported unproven guild item owner");
            lot.openedCycle = number(tag, "opened", 0, Long.MAX_VALUE); lot.endsCycle = number(tag, "ends", 0, Long.MAX_VALUE);
            lot.reserve = number(tag, "reserve", 0, MAX_PRICE); lot.bid = number(tag, "bid", 0, MAX_PRICE);
            lot.bids = integer(tag, "bids", 0, 1_000_000); lot.bidder = tag.contains("bidder") ? owner(tag, "bidder") : null;
            if ((lot.bidder == null) != (lot.bid == 0) || lot.owner.equals(lot.bidder)) throw new IllegalArgumentException("Invalid auction escrow");
            lot.equipped = flag(tag, "equipped"); lot.precedingWeapon = string(tag, "previous_weapon", 256);
            lot.pressShop=tag.contains("press_shop")?string(tag,"press_shop",96):"";
            lot.dutyArmament=tag.contains("duty_armament")&&flag(tag,"duty_armament");
            lot.dutySupply=tag.contains("duty_supply")&&flag(tag,"duty_supply");
            if(lot.dutySupply&&!lot.dutyArmament)throw new IllegalArgumentException("Duty supply requires duty ownership");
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
            if (lot.status == LotStatus.AUCTION && (lot.reserve < 1 || lot.endsCycle <= lot.openedCycle || lot.equipped))
                throw new IllegalArgumentException("Invalid active auction");
            if (lot.status != LotStatus.AUCTION && lot.bidder != null) throw new IllegalArgumentException("Closed auction retains escrow");
            if (lot.status == LotStatus.CLAIMED && (!lot.stack.isEmpty() || lot.equipped)) throw new IllegalArgumentException("Claimed lot retains item");
            if (lot.status != LotStatus.CLAIMED && lot.stack.isEmpty()) throw new IllegalArgumentException("Live lot lost its item");
            uniquePut(state.lots, lot.id, lot);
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
        for (Tag entry : list(root, "orders", MAX_ORDERS)) {
            CompoundTag tag = (CompoundTag) entry;
            Order order = new Order(uuid(tag, "id"), uuid(tag, "player"), uuid(tag, "specialist"), string(tag, "description", 160),
                    readStacks(tag, "inputs"), readStacks(tag, "outputs"), number(tag, "fee", 1, MAX_PRICE),
                    integer(tag, "required", 1, 30), number(tag, "last_work", 0, Long.MAX_VALUE));
            order.completedWork = integer(tag, "completed", 0, order.requiredWork);
            order.profession=tag.contains("profession")?string(tag,"profession",32):"";
            order.status = OrderStatus.valueOf(string(tag, "status", 24));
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
    private static <T> void uniquePut(Map<UUID,T> map, UUID id, T value) { if (map.putIfAbsent(id, value) != null) throw new IllegalArgumentException("Duplicate commerce identity"); }
}
