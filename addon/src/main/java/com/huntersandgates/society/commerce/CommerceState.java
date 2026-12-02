package com.huntersandgates.society.commerce;

import java.util.ArrayList;
import java.util.LinkedHashMap;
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
    public static final int MAX_ORDERS = 256;
    public static final int MAX_PAYMENTS = 1024;
    public static final int MAX_CONTRACTS = 512;
    public static final int MAX_ACTORS = 16_384;
    public static final long MAX_PRICE = 1_000_000_000_000L;

    public enum Kind { PLAYER, HUNTER, GUILD }
    public enum LotStatus { STORED, AUCTION, CLAIMED, IN_TRANSIT, IN_WORKSHOP }
    public enum OrderStatus { WORKING, READY, CANCELLED, CLAIMED }
    public enum ContractKind { MANAGER, SPONSORSHIP, INSURANCE, SECURITY }
    public enum ContractStatus { ACTIVE, COMPLETED, EXPIRED }
    public record Owner(Kind kind, UUID id) {
        public Owner { Objects.requireNonNull(kind); Objects.requireNonNull(id); }
        public static Owner player(UUID id) { return new Owner(Kind.PLAYER, id); }
        public static Owner hunter(UUID id) { return new Owner(Kind.HUNTER, id); }
        public static Owner guild(UUID id) { return new Owner(Kind.GUILD, id); }
    }

    /** A lot is the sole stored copy; a loaded NPC's equipment is its view. */
    public static final class Lot {
        public final UUID id;
        public Owner owner;
        public CompoundTag stack;
        public String title;
        public LotStatus status = LotStatus.STORED;
        public long createdCycle;
        /** Last day this exact item entered available stock; resale age is not listing age. */
        public long availableSinceCycle;
        public long openedCycle;
        public long endsCycle;
        public long reserve;
        public long bid;
        public Owner bidder;
        public int bids;
        public boolean equipped;
        public String precedingWeapon = "";
        public long lastActionCycle = -1;
        /** Frozen stock location for a listed lot; -1 retains legacy unlocated ownership. */
        public int stockCountry = -1;
        public boolean regionalBid;
        public RegionalFreightRouting.Transit freight;
        public Lot(UUID id, Owner owner, CompoundTag stack, String title, long cycle) {
            this.id = Objects.requireNonNull(id); this.owner = Objects.requireNonNull(owner);
            this.stack = Objects.requireNonNull(stack).copy(); this.title = bounded(title, 160);
            this.createdCycle = nonnegative(cycle);this.availableSinceCycle=cycle;
        }
        public void markAvailable(long cycle){
            availableSinceCycle=Math.max(availableSinceCycle,nonnegative(cycle));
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

    /** Actual lot custody stays with the original customer while the paid order reserves both stacks. */
    public record NpcRepair(UUID equipment,UUID material,int country,int maxDamage,int fromDamage,int toDamage,int units) {
        public NpcRepair {
            Objects.requireNonNull(equipment);Objects.requireNonNull(material);
            var plan=NpcRepairRules.plan(maxDamage,fromDamage,units);
            if(equipment.equals(material)||country<0||country>31||plan==null
                    ||plan.units()!=units||plan.damageAfter()!=toDamage)
                throw new IllegalArgumentException("Invalid NPC repair reservation");
        }
    }

    /** Exact ordinary iron-sword stock; no speculative output stack is saved. */
    public record NpcCraft(UUID iron,UUID sticks,int country,int ironCount,int stickCount,
                           NpcCraftRules.Quality quality,int baseDurability,NpcCraftRules.Recipe recipe,
                           List<NpcMaterialAllocation.Take> primaryLots) {
        public NpcCraft {
            Objects.requireNonNull(iron);Objects.requireNonNull(sticks);Objects.requireNonNull(quality);Objects.requireNonNull(recipe);
            primaryLots=List.copyOf(primaryLots);
            NpcMaterialAllocation.validate(primaryLots,quality.ironUnits());
            if(country<0||country>31||stickCount<1||stickCount>NpcCraftRules.MAX_STACK
                    ||!primaryLots.getFirst().id().equals(iron)||primaryLots.getFirst().count()!=ironCount
                    ||primaryLots.stream().anyMatch(t->t.id().equals(sticks))
                    ||(quality==NpcCraftRules.Quality.ORDINARY?baseDurability!=0:quality.durability(baseDurability)==0))
                throw new IllegalArgumentException("Invalid NPC craft reservation");
        }
        public NpcCraft(UUID iron,UUID sticks,int country,int ironCount,int stickCount,
                        NpcCraftRules.Quality quality,int baseDurability,NpcCraftRules.Recipe recipe){
            this(iron,sticks,country,ironCount,stickCount,quality,baseDurability,recipe,
                    List.of(new NpcMaterialAllocation.Take(iron,ironCount,quality.ironUnits())));
        }
        public NpcCraft(UUID iron,UUID sticks,int country,int ironCount,int stickCount,NpcCraftRules.Quality quality,int baseDurability){
            this(iron,sticks,country,ironCount,stickCount,quality,baseDurability,NpcCraftRules.Recipe.IRON_SWORD);
        }
        public NpcCraft(UUID iron,UUID sticks,int country,int ironCount,int stickCount){
            this(iron,sticks,country,ironCount,stickCount,NpcCraftRules.Quality.ORDINARY,0,NpcCraftRules.Recipe.IRON_SWORD);
        }
    }

    /** Ordinary bow recipe: two independent, exact material groups in the same regional custody. */
    public record NpcBow(int country,NpcBowRules.Plan plan){
        public NpcBow{Objects.requireNonNull(plan);if(country<0||country>31)throw new IllegalArgumentException("Invalid bow region");}
    }

    /** Finite ordinary arrow production uses the same exclusive native lot custody. */
    public record NpcArrows(int country,NpcArrowRules.Plan plan){
        public NpcArrows{Objects.requireNonNull(plan);if(country<0||country>31)throw new IllegalArgumentException("Invalid arrow region");}
    }

    /** A paid iron-armor reserve order; no live entity equip slot is claimed. */
    public record NpcArmor(int country,NpcArmorRules.Plan plan,int baseDurability){
        public NpcArmor{
            Objects.requireNonNull(plan);
            var quality=plan.spec().quality();
            if(country<0||country>31||(quality==NpcCraftRules.Quality.ORDINARY?baseDurability!=0:quality.durability(baseDurability)==0))
                throw new IllegalArgumentException("Invalid armor reservation");
        }
        public NpcArmor(int country,NpcArmorRules.Plan plan){this(country,plan,0);}
    }

    public static final class Order {
        public final UUID id;
        public final UUID player;
        public final Owner customer;
        public final UUID specialist;
        public final String description;
        public final List<CompoundTag> inputs;
        public final List<CompoundTag> outputs;
        public final long fee;
        public final int requiredWork;
        public String profession="";
        MasterworkDesigns.Key designStudy;
        NpcRepair npcRepair;
        public NpcRepair npcRepair(){return npcRepair;}
        NpcCraft npcCraft;
        public NpcCraft npcCraft(){return npcCraft;}
        NpcBow npcBow;
        public NpcBow npcBow(){return npcBow;}
        NpcArrows npcArrows;
        public NpcArrows npcArrows(){return npcArrows;}
        NpcArmor npcArmor;
        public NpcArmor npcArmor(){return npcArmor;}
        public int completedWork;
        public long lastWorkCycle;
        public OrderStatus status = OrderStatus.WORKING;
        public Order(UUID id, UUID player, UUID specialist, String description,
                     List<CompoundTag> inputs, List<CompoundTag> outputs, long fee,
                     int requiredWork, long cycle) {
            this(id,Owner.player(player),specialist,description,inputs,outputs,fee,requiredWork,cycle);
        }
        public Order(UUID id,Owner customer,UUID specialist,String description,
                     List<CompoundTag> inputs,List<CompoundTag> outputs,long fee,int requiredWork,long cycle){
            this.id=Objects.requireNonNull(id);this.customer=Objects.requireNonNull(customer);this.player=customer.id();
            if(customer.kind()==Kind.GUILD)throw new IllegalArgumentException("Unsupported commission customer");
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
    final LinkedHashMap<UUID, Payment> payments = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Order> orders = new LinkedHashMap<>();
    final LinkedHashMap<UUID, Contract> contracts = new LinkedHashMap<>();
    OrganizationsState organizations = new OrganizationsState();
    MasterworkDesigns designs = new MasterworkDesigns();
    boolean autonomousWorkshops;
    final ArrayList<UUID> pendingHunters = new ArrayList<>();
    long pendingCycle = -1;
    int hunterCursor;
    int lotCursor;
    int orderCursor;
    int contractCursor;
    long insuranceReserve;
    long changes;

    public CommerceState() {}
    public long changes() { return changes; }
    public List<Lot> lots() { return List.copyOf(lots.values()); }
    public List<Order> orders() { return List.copyOf(orders.values()); }
    public List<Contract> contracts() { return List.copyOf(contracts.values()); }
    public List<Payment> payments() { return List.copyOf(payments.values()); }
    public OrganizationsState organizations() { return organizations; }
    public boolean autonomousWorkshops(){return autonomousWorkshops;}
    public void autonomousWorkshops(boolean enabled){if(autonomousWorkshops!=enabled){autonomousWorkshops=enabled;changed();}}
    public List<MasterworkDesigns.Evidence> learnedDesigns(UUID smith) { return designs.learned(smith); }
    public Lot lot(UUID id) { return lots.get(id); }
    public Order order(UUID id) { return orders.get(id); }
    public long insuranceReserve() { return insuranceReserve; }
    public int pendingActors() { return pendingHunters.size() - hunterCursor; }
    void changed() { changes = changes == Long.MAX_VALUE ? 1 : changes + 1; }

    public CompoundTag toTag() {
        CompoundTag root = new CompoundTag(); root.putInt("schema", 1);
        if(autonomousWorkshops)root.putBoolean("autonomous_workshops",true);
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
            if(lot.availableSinceCycle!=lot.createdCycle)tag.putLong("available_since",lot.availableSinceCycle);
            tag.putLong("reserve", lot.reserve); tag.putLong("bid", lot.bid); tag.putInt("bids", lot.bids);
            if (lot.bidder != null) tag.put("bidder", ownerTag(lot.bidder));
            tag.putBoolean("equipped", lot.equipped); tag.putString("previous_weapon", lot.precedingWeapon);
            tag.putLong("last_action", lot.lastActionCycle);
            tag.putInt("stock_country", lot.stockCountry); tag.putBoolean("regional_bid", lot.regionalBid);
            if (lot.freight != null) {
                var transit = lot.freight; CompoundTag freight = new CompoundTag();
                freight.putInt("from", transit.leg().from()); freight.putInt("to", transit.leg().to());
                freight.putInt("days", transit.leg().days()); freight.putInt("worked", transit.workedDays());
                freight.putLong("last_cycle", transit.lastCycle()); tag.put("freight", freight);
            }
            lotTags.add(tag);
        }
        root.put("lots", lotTags);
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
            if(order.customer.kind()==Kind.HUNTER)tag.putString("customer_kind","HUNTER");
            if(order.npcRepair!=null){
                var r=order.npcRepair;var repair=new CompoundTag();
                repair.putUUID("equipment",r.equipment());repair.putUUID("material",r.material());
                repair.putInt("country",r.country());repair.putInt("max_damage",r.maxDamage());
                repair.putInt("from_damage",r.fromDamage());repair.putInt("to_damage",r.toDamage());
                repair.putInt("units",r.units());tag.put("npc_repair",repair);
            }
            tag.put("inputs", stackTags(order.inputs)); tag.put("outputs", stackTags(order.outputs));
            tag.putLong("fee", order.fee); tag.putInt("required", order.requiredWork); tag.putInt("completed", order.completedWork);
            tag.putString("profession",order.profession);
            if(order.npcArmor!=null){
                var armor=order.npcArmor;var reservation=new CompoundTag();
                reservation.putInt("country",armor.country());reservation.putString("recipe",armor.plan().spec().id());
                boolean legacy=armor.plan().spec().tier()==NpcArmorRules.Tier.IRON&&armor.plan().spec().quality()==NpcCraftRules.Quality.ORDINARY;
                if(!legacy){
                    reservation.putString("quality",armor.plan().spec().quality().name());
                    reservation.putInt("base_durability",armor.baseDurability());
                }
                var takes=new ListTag();
                for(var t:armor.plan().takes()){
                    var tagPart=new CompoundTag();tagPart.putUUID("lot",t.id());tagPart.putInt("count",t.count());tagPart.putInt("units",t.units());
                    takes.add(tagPart);
                }
                reservation.put(legacy?"iron":"materials",takes);tag.put("npc_armor",reservation);
            }
            if(order.npcArrows!=null){
                var arrows=order.npcArrows;var reservation=new CompoundTag();
                reservation.putInt("country",arrows.country());
                reservation.put("flint",bowTakes(List.of(arrows.plan().flint())));
                reservation.put("stick",bowTakes(List.of(arrows.plan().stick())));
                reservation.put("feather",bowTakes(List.of(arrows.plan().feather())));
                tag.put("npc_arrows",reservation);
            }
            if(order.npcBow!=null){
                var bow=order.npcBow;var reservation=new CompoundTag();
                reservation.putInt("country",bow.country());
                reservation.put("sticks",bowTakes(bow.plan().sticks()));reservation.put("string",bowTakes(bow.plan().string()));
                if(bow.plan().recipe()==NpcBowRules.Recipe.CROSSBOW){
                    reservation.putString("recipe","minecraft:crossbow");
                    reservation.put("iron",bowTakes(bow.plan().iron()));reservation.put("hook",bowTakes(bow.plan().hook()));
                }
                tag.put("npc_bow",reservation);
            }
            if(order.npcCraft!=null){
                var craft=order.npcCraft;var reservation=new CompoundTag();
                reservation.putUUID("iron",craft.iron());reservation.putUUID("sticks",craft.sticks());
                reservation.putInt("country",craft.country());reservation.putInt("iron_count",craft.ironCount());
                reservation.putInt("stick_count",craft.stickCount());
                if(craft.quality()!=NpcCraftRules.Quality.ORDINARY){
                    reservation.putString("quality",craft.quality().name());
                    reservation.putInt("base_durability",craft.baseDurability());
                }
                if(craft.recipe()!=NpcCraftRules.Recipe.IRON_SWORD)reservation.putString("recipe",craft.recipe().id);
                if(craft.primaryLots().size()>1){
                    var primary=new ListTag();
                    for(var take:craft.primaryLots()){
                        var t=new CompoundTag();t.putUUID("lot",take.id());t.putInt("count",take.count());t.putInt("units",take.units());
                        primary.add(t);
                    }
                    reservation.put("primary_lots",primary);
                }
                tag.put("npc_craft",reservation);
            }
            if(order.designStudy!=null&&order.status==OrderStatus.WORKING){
                var study=new CompoundTag();study.putString("recipe",order.designStudy.recipe());study.putString("item",order.designStudy.item());
                tag.put("design_study",study);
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
        root.put("contracts", contractTags); root.put("organizations",organizations.toTag());
        if(designs.size()>0)root.putByteArray("masterwork_designs",designs.save());return root;
    }

    /** Invalid/future records must be quarantined by the enclosing native carrier. */
    public static CommerceState fromTag(CompoundTag root) {
        if (!root.contains("schema", Tag.TAG_INT) || root.getInt("schema") != 1) throw new IllegalArgumentException("Unknown commerce schema");
        CommerceState state = new CommerceState();
        if(root.contains("autonomous_workshops"))state.autonomousWorkshops=flag(root,"autonomous_workshops");
        if(root.contains("masterwork_designs")){
            if(!root.contains("masterwork_designs",Tag.TAG_BYTE_ARRAY))throw new IllegalArgumentException("Invalid design book");
            state.designs=MasterworkDesigns.load(root.getByteArray("masterwork_designs"));
        }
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
            if(lot.owner.kind()==Kind.GUILD)throw new IllegalArgumentException("Unsupported item owner");
            lot.openedCycle = number(tag, "opened", 0, Long.MAX_VALUE); lot.endsCycle = number(tag, "ends", 0, Long.MAX_VALUE);
            if(tag.contains("available_since"))lot.availableSinceCycle=number(tag,"available_since",lot.createdCycle,Long.MAX_VALUE);
            // Legacy lots retain their original age until a real arrival, return or sale establishes a new one.
            lot.reserve = number(tag, "reserve", 0, MAX_PRICE); lot.bid = number(tag, "bid", 0, MAX_PRICE);
            lot.bids = integer(tag, "bids", 0, 1_000_000); lot.bidder = tag.contains("bidder") ? owner(tag, "bidder") : null;
            if ((lot.bidder == null) != (lot.bid == 0) || lot.owner.equals(lot.bidder)) throw new IllegalArgumentException("Invalid auction escrow");
            lot.equipped = flag(tag, "equipped"); lot.precedingWeapon = string(tag, "previous_weapon", 256);
            lot.lastActionCycle = number(tag, "last_action", -1, Long.MAX_VALUE);
            if (tag.contains("stock_country")) lot.stockCountry = integer(tag, "stock_country", -1, 31);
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
            if(lot.status==LotStatus.IN_WORKSHOP&&(lot.owner.kind()!=Kind.HUNTER||lot.equipped
                    ||lot.stockCountry<0||lot.regionalBid||lot.freight!=null||lot.bidder!=null||lot.lastActionCycle<0))
                throw new IllegalArgumentException("Invalid workshop lot custody");
            if (lot.status == LotStatus.AUCTION && (lot.reserve < 1 || lot.endsCycle <= lot.openedCycle || lot.equipped))
                throw new IllegalArgumentException("Invalid active auction");
            if (lot.status != LotStatus.AUCTION && lot.bidder != null) throw new IllegalArgumentException("Closed auction retains escrow");
            if (lot.status == LotStatus.CLAIMED && (!lot.stack.isEmpty() || lot.equipped)) throw new IllegalArgumentException("Claimed lot retains item");
            if (lot.status != LotStatus.CLAIMED && lot.stack.isEmpty()) throw new IllegalArgumentException("Live lot lost its item");
            uniquePut(state.lots, lot.id, lot);
        }
        for (Tag entry : list(root, "payments", MAX_PAYMENTS)) {
            CompoundTag tag = (CompoundTag) entry;
            Payment payment = new Payment(uuid(tag, "id"), owner(tag, "owner"), number(tag, "amount", 1, MAX_PRICE), string(tag, "reason", 96));
            uniquePut(state.payments, payment.id, payment);
        }
        var reservedLots=new java.util.HashSet<UUID>();
        var repairCustomers=new java.util.HashSet<UUID>();
        for (Tag entry : list(root, "orders", MAX_ORDERS)) {
            CompoundTag tag = (CompoundTag) entry;
            Owner customer=Owner.player(uuid(tag,"player"));
            if(tag.contains("customer_kind")){
                if(!"HUNTER".equals(string(tag,"customer_kind",16)))throw new IllegalArgumentException("Invalid customer kind");
                customer=Owner.hunter(customer.id());
            }
            Order order = new Order(uuid(tag, "id"), customer, uuid(tag, "specialist"), string(tag, "description", 160),
                    readStacks(tag, "inputs"), readStacks(tag, "outputs"), number(tag, "fee", 1, MAX_PRICE),
                    integer(tag, "required", 1, 30), number(tag, "last_work", 0, Long.MAX_VALUE));
            order.completedWork = integer(tag, "completed", 0, order.requiredWork);
            order.profession=tag.contains("profession")?string(tag,"profession",32):"";
            order.status = OrderStatus.valueOf(string(tag, "status", 24));
            if(tag.contains("design_study")){
                var study=compound(tag,"design_study");
                if(!study.getAllKeys().equals(java.util.Set.of("recipe","item"))||order.status!=OrderStatus.WORKING
                        ||!order.profession.equals("BLACKSMITH")||order.requiredWork<3||order.completedWork>=order.requiredWork
                        ||order.inputs.isEmpty()||order.outputs.isEmpty())throw new IllegalArgumentException("Invalid pending design study");
                order.designStudy=new MasterworkDesigns.Key(order.specialist,string(study,"recipe",MasterworkDesigns.MAX_ID),
                        string(study,"item",MasterworkDesigns.MAX_ID));
            }
            if(order.customer.kind()==Kind.HUNTER){
                if(order.requiredWork>12||!order.inputs.isEmpty()||!order.outputs.isEmpty()||order.designStudy!=null
                        ||order.customer.id().equals(order.specialist)
                        ||!(order.profession.equals("BLACKSMITH")||order.profession.equals("ENGINEER")))
                    throw new IllegalArgumentException("Invalid NPC workshop order");
                if(order.status==OrderStatus.WORKING){
                    boolean repair=tag.contains("npc_repair"),craft=tag.contains("npc_craft"),bow=tag.contains("npc_bow"),arrows=tag.contains("npc_arrows"),armor=tag.contains("npc_armor");
                    if((repair?1:0)+(craft?1:0)+(bow?1:0)+(arrows?1:0)+(armor?1:0)!=1||order.completedWork>=order.requiredWork||!repairCustomers.add(order.customer.id()))
                        throw new IllegalArgumentException("Invalid or duplicate NPC workshop reservation");
                    List<UUID> stock;int country;
                    if(repair){
                        var r=compound(tag,"npc_repair");
                        if(!r.getAllKeys().equals(java.util.Set.of("equipment","material","country","max_damage","from_damage","to_damage","units"))
                                ||order.requiredWork!=1||order.completedWork!=0)
                            throw new IllegalArgumentException("Invalid NPC repair");
                        order.npcRepair=new NpcRepair(uuid(r,"equipment"),uuid(r,"material"),integer(r,"country",0,31),
                                integer(r,"max_damage",4,NpcRepairRules.MAX_DURABILITY),
                                integer(r,"from_damage",1,NpcRepairRules.MAX_DURABILITY),
                                integer(r,"to_damage",0,NpcRepairRules.MAX_DURABILITY),integer(r,"units",1,NpcRepairRules.MAX_UNITS));
                        stock=List.of(order.npcRepair.equipment(),order.npcRepair.material());country=order.npcRepair.country();
                    }else if(armor){
                        var r=compound(tag,"npc_armor");
                        boolean legacy=r.getAllKeys().equals(java.util.Set.of("country","recipe","iron"));
                        if(!order.profession.equals("BLACKSMITH")||!legacy&&!r.getAllKeys().equals(
                                java.util.Set.of("country","recipe","materials","quality","base_durability")))
                            throw new IllegalArgumentException("Invalid NPC armor order");
                        var quality=legacy?NpcCraftRules.Quality.ORDINARY:NpcCraftRules.Quality.valueOf(string(r,"quality",24));
                        var spec=NpcArmorRules.Spec.fromId(string(r,"recipe",96),quality);
                        if(legacy&&spec.tier()!=NpcArmorRules.Tier.IRON
                                ||!legacy&&spec.tier()==NpcArmorRules.Tier.IRON&&quality==NpcCraftRules.Quality.ORDINARY
                                ||order.requiredWork<1+quality.extraDays||order.requiredWork>8+quality.extraDays
                                ||quality==NpcCraftRules.Quality.SIGNATURE&&!state.designs.unlocked(
                                    new MasterworkDesigns.Key(order.specialist,spec.id(),spec.id())))
                            throw new IllegalArgumentException("Invalid armor quality or learned design");
                        int base=legacy?0:integer(r,"base_durability",0,5000);
                        var takes=new ArrayList<NpcArmorRules.Take>();
                        for(Tag part:list(r,legacy?"iron":"materials",NpcArmorRules.MAX_LOTS)){
                            var t=(CompoundTag)part;
                            if(!t.getAllKeys().equals(java.util.Set.of("lot","count","units")))
                                throw new IllegalArgumentException("Invalid armor lot fields");
                            takes.add(new NpcArmorRules.Take(uuid(t,"lot"),integer(t,"count",1,NpcCraftRules.MAX_STACK),
                                    integer(t,"units",1,NpcArmorRules.MAX_LOTS)));
                        }
                        var plan=new NpcArmorRules.Plan(spec,takes);
                        order.npcArmor=new NpcArmor(integer(r,"country",0,31),plan,base);
                        stock=plan.takes().stream().map(NpcArmorRules.Take::id).toList();country=order.npcArmor.country();
                    }else if(arrows){
                        var r=compound(tag,"npc_arrows");
                        if(!r.getAllKeys().equals(java.util.Set.of("country","flint","stick","feather"))
                                ||!order.profession.equals("BLACKSMITH")||order.requiredWork>8)
                            throw new IllegalArgumentException("Invalid NPC arrow order");
                        var plan=new NpcArrowRules.Plan(readArrowTake(r,"flint"),readArrowTake(r,"stick"),readArrowTake(r,"feather"));
                        order.npcArrows=new NpcArrows(integer(r,"country",0,31),plan);
                        stock=plan.all().stream().map(NpcMaterialAllocation.Take::id).toList();country=order.npcArrows.country();
                    }else if(bow){
                        var r=compound(tag,"npc_bow");
                        boolean legacy=r.getAllKeys().equals(java.util.Set.of("country","sticks","string"));
                        if(!order.profession.equals("BLACKSMITH")||order.requiredWork>8
                                ||!legacy&&(!r.getAllKeys().equals(java.util.Set.of("country","recipe","sticks","string","iron","hook"))
                                    ||!"minecraft:crossbow".equals(string(r,"recipe",96))))
                            throw new IllegalArgumentException("Invalid NPC ranged order");
                        var plan=legacy?new NpcBowRules.Plan(readBowTakes(r,"sticks"),readBowTakes(r,"string")):
                                new NpcBowRules.Plan(NpcBowRules.Recipe.CROSSBOW,readBowTakes(r,"sticks"),
                                        readBowTakes(r,"string"),readBowTakes(r,"iron"),readBowTakes(r,"hook"));
                        order.npcBow=new NpcBow(integer(r,"country",0,31),plan);
                        stock=plan.all().stream().map(NpcMaterialAllocation.Take::id).toList();country=order.npcBow.country();
                    }else{
                        var r=compound(tag,"npc_craft");
                        var fields=new java.util.HashSet<>(r.getAllKeys());
                        boolean multiple=fields.remove("primary_lots");
                        var recipe=fields.remove("recipe")?NpcCraftRules.Recipe.fromId(string(r,"recipe",96)):NpcCraftRules.Recipe.IRON_SWORD;
                        boolean legacy=fields.equals(java.util.Set.of("iron","sticks","country","iron_count","stick_count"));
                        if(!order.profession.equals("BLACKSMITH")||!legacy&&!fields.equals(
                                java.util.Set.of("iron","sticks","country","iron_count","stick_count","quality","base_durability")))
                            throw new IllegalArgumentException("Invalid NPC craft");
                        var quality=legacy?NpcCraftRules.Quality.ORDINARY:NpcCraftRules.Quality.valueOf(string(r,"quality",24));
                        int base=legacy?0:integer(r,"base_durability",100,5000);
                        if(!legacy&&quality==NpcCraftRules.Quality.ORDINARY
                                ||order.requiredWork<1+quality.extraDays||order.requiredWork>8+quality.extraDays
                                ||quality==NpcCraftRules.Quality.SIGNATURE&&!state.designs.unlocked(
                                        new MasterworkDesigns.Key(order.specialist,recipe.id,recipe.id)))
                            throw new IllegalArgumentException("Invalid NPC craft quality or learned design");
                        UUID first=uuid(r,"iron"),sticks=uuid(r,"sticks");int countryId=integer(r,"country",0,31);
                        int firstCount=integer(r,"iron_count",1,NpcCraftRules.MAX_STACK),stickCount=integer(r,"stick_count",1,NpcCraftRules.MAX_STACK);
                        if(multiple){
                            var takes=new ArrayList<NpcMaterialAllocation.Take>();
                            for(Tag part:list(r,"primary_lots",NpcMaterialAllocation.MAX_RESERVED_LOTS)){
                                var t=(CompoundTag)part;
                                if(!t.getAllKeys().equals(java.util.Set.of("lot","count","units")))
                                    throw new IllegalArgumentException("Invalid primary lot fields");
                                takes.add(new NpcMaterialAllocation.Take(uuid(t,"lot"),integer(t,"count",1,NpcCraftRules.MAX_STACK),
                                        integer(t,"units",1,NpcMaterialAllocation.MAX_RESERVED_LOTS)));
                            }
                            if(takes.size()<2)throw new IllegalArgumentException("Invalid split material reservation");
                            order.npcCraft=new NpcCraft(first,sticks,countryId,firstCount,stickCount,quality,base,recipe,takes);
                        }else order.npcCraft=new NpcCraft(first,sticks,countryId,firstCount,stickCount,quality,base,recipe);
                        var allStock=new ArrayList<UUID>();order.npcCraft.primaryLots().forEach(t->allStock.add(t.id()));
                        allStock.add(order.npcCraft.sticks());stock=allStock;country=order.npcCraft.country();
                    }
                    for(UUID id:stock){
                        var lot=state.lots.get(id);
                        if(lot==null||lot.status!=LotStatus.IN_WORKSHOP||!lot.owner.equals(order.customer)
                                ||lot.stockCountry!=country||!reservedLots.add(id))
                            throw new IllegalArgumentException("Missing or multiply reserved workshop lot");
                    }
                }else if(order.status!=OrderStatus.CLAIMED||tag.contains("npc_repair")||tag.contains("npc_craft")||tag.contains("npc_bow")||tag.contains("npc_arrows")||tag.contains("npc_armor"))
                    throw new IllegalArgumentException("Invalid finished NPC order");
            }else if(tag.contains("npc_repair")||tag.contains("npc_craft")||tag.contains("npc_bow")||tag.contains("npc_arrows")||tag.contains("npc_armor"))
                throw new IllegalArgumentException("Player order contains NPC workshop reservation");
            if (order.status == OrderStatus.CLAIMED && (!order.inputs.isEmpty() || !order.outputs.isEmpty()))
                throw new IllegalArgumentException("Claimed order retains items");
            if (order.status == OrderStatus.READY && (!order.inputs.isEmpty() || order.completedWork != order.requiredWork))
                throw new IllegalArgumentException("Completed order retained ingredients");
            if (order.status == OrderStatus.CANCELLED && !order.outputs.isEmpty()) throw new IllegalArgumentException("Cancelled order retains products");
            uniquePut(state.orders, order.id, order);
        }
        if(state.lots.values().stream().anyMatch(l->l.status==LotStatus.IN_WORKSHOP&&!reservedLots.contains(l.id)))
            throw new IllegalArgumentException("Orphaned workshop lot");
        for (Tag entry : list(root, "contracts", MAX_CONTRACTS)) {
            CompoundTag tag = (CompoundTag) entry;
            Contract contract = new Contract(uuid(tag, "id"), ContractKind.valueOf(string(tag, "kind", 24)), owner(tag, "customer"),
                    tag.contains("specialist") ? uuid(tag, "specialist") : null,
                    number(tag, "created", 0, Long.MAX_VALUE), number(tag, "ends", 0, Long.MAX_VALUE),
                    number(tag, "escrow", 0, MAX_PRICE), number(tag, "checkpoint", 0, Long.MAX_VALUE), number(tag, "rate", 0, MAX_PRICE));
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
    private static ListTag bowTakes(List<NpcMaterialAllocation.Take> takes){
        var list=new ListTag();
        for(var t:takes){
            var tag=new CompoundTag();tag.putUUID("lot",t.id());tag.putInt("count",t.count());tag.putInt("units",t.units());list.add(tag);
        }
        return list;
    }
    private static List<NpcMaterialAllocation.Take> readBowTakes(CompoundTag root,String key){
        var result=new ArrayList<NpcMaterialAllocation.Take>();
        for(Tag part:list(root,key,NpcBowRules.UNITS)){
            var t=(CompoundTag)part;
            if(!t.getAllKeys().equals(java.util.Set.of("lot","count","units")))throw new IllegalArgumentException("Invalid bow stock fields");
            result.add(new NpcMaterialAllocation.Take(uuid(t,"lot"),integer(t,"count",1,NpcCraftRules.MAX_STACK),
                    integer(t,"units",1,NpcBowRules.UNITS)));
        }
        return result;
    }
    private static NpcMaterialAllocation.Take readArrowTake(CompoundTag root,String key){
        var takes=readBowTakes(root,key);
        if(takes.size()!=1||takes.getFirst().units()!=1)throw new IllegalArgumentException("Invalid arrow ingredient group");
        return takes.getFirst();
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
