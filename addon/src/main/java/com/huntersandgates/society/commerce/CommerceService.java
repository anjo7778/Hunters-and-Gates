package com.huntersandgates.society.commerce;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.equipment.NativeRefiningCommission;
import com.huntersandgates.equipment.EquipmentMarketValue;
import com.huntersandgates.equipment.WorkshopSupplyCatalog;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.ForgePresentation;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.immersion.HunterPublicityService;
import com.huntersandgates.immersion.ProfessionDutyService;
import com.huntersandgates.immersion.PublicityOrder;
import com.huntersandgates.immersion.CollectorMarketPolicy;
import com.huntersandgates.immersion.PrintedCollectible;
import com.huntersandgates.immersion.IndustrialMaterialWork;
import com.huntersandgates.society.commerce.CommerceState.*;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.combat.HunterCombatRelationManager;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.market.HunterMarketManager;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.Holder;
import com.huntersandgates.equipment.GearProfiles;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildSavedData;

/**
 * Real item escrow and native-wallet transactions. Native Society still owns
 * salaries, guild transactions, ordinary markets, progression and population.
 */
public final class CommerceService {
    public record Result(boolean ok, String message, UUID id) {}
    public record AuctionView(UUID id, String title, String status, long currentBid, long reserve,
                              long endsCycle, boolean ownSeller, boolean mayBid, List<String> details) {
        public AuctionView { details=List.copyOf(details); }
        public AuctionView(UUID id,String title,String status,long currentBid,long reserve,long endsCycle,boolean ownSeller,boolean mayBid){
            this(id,title,status,currentBid,reserve,endsCycle,ownSeller,mayBid,List.of());
        }
    }
    public record LotView(UUID id, String title, String status, boolean mayClaim, boolean equipped) {}
    public record OrderView(UUID id, String title, String status, int completedWork, int requiredWork, boolean mayClaim) {}
    public record ContractView(UUID id,String title,String status,long endsCycle,long unusedRetainer,boolean mayCancel) {}
    public record Quote(boolean available,String message,long fee,int days) {}
    public record SpecialistView(UUID id, String name, String profession, boolean canRepair, boolean canCraft,
                                 boolean canManage, boolean canSponsor, boolean canGuard) {}
    public record Snapshot(List<AuctionView> auctions, List<LotView> lots, List<OrderView> orders,
                           List<SpecialistView> specialists, List<String> contracts, long pendingProceeds, int backlog,
                           List<ContractView> contractRows) {}
    private record PreparedCraft(Quote quote,String title,List<CompoundTag> inputs,List<CompoundTag> outputs,int[] used,
                                 IndustrialKnowledge.Key production) {}
    private record PreparedHands(Quote quote,String title,List<CompoundTag> inputs,List<CompoundTag> outputs,int fuelSlot) {}
    private static final long MAX_WALLET = 1_000_000_000_000_000L;
    private static final String OWNED_VIEW = "huntersgates:commerce_owned_view";
    private CommerceService() {}

    public static Result openAuction(ServerPlayer player, HunterSocietySavedData data, CommerceState state,
                                     long reserve, int days) {
        return openListing(player,data,state,reserve,days,false);
    }
    public static Result openFixedPrice(ServerPlayer player,HunterSocietySavedData data,CommerceState state,long price,int days){
        return openListing(player,data,state,price,days,true);
    }
    private static Result openListing(ServerPlayer player,HunterSocietySavedData data,CommerceState state,long reserve,int days,boolean fixed){
        thread(player.server); prune(state);
        if(!player.isAlive()||player.isRemoved()||player.isSpectator())return fail("Return to active play before listing an item.");
        if (reserve < 1 || reserve > CommerceState.MAX_PRICE || days < 1 || days > 7) return fail("Choose a price of at least 1 gold and a duration of 1–7 society days.");
        if (state.lots.size() >= CommerceState.MAX_LOTS) return fail("The marketplace warehouse is full. Claim completed lots first.");
        if (state.lots.values().stream().filter(l -> l.owner.equals(Owner.player(player.getUUID())) 
                && (l.status == LotStatus.AUCTION||l.status==LotStatus.FIXED_PRICE)).count() >= 8)
            return fail("You already have eight open marketplace listings.");
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()||OwnedArmor.hasViewToken(held)) return fail("Hold an independently owned item eligible for the Hunter market.");
        var printed=PrintedCollectible.read(held);
        boolean duty=DutyArmamentService.accepted(held);
        if(duty&&state.lots.values().stream().filter(l->l.status!=LotStatus.CLAIMED&&l.dutyArmament).count()>=DutyArmamentPolicy.MAX_LOTS)
            return fail("The duty equipment allocation is full.");
        if(fixed&&(printed!=null||duty))return fail("Use the existing auction for collectible and duty equipment custody.");
        var reviewed=EquipmentMarketValue.profile(held).orElse(null);
        if(reviewed!=null&&reviewed.unique())
            return fail("World-unique relics require explicit ownership transfer until audited auction settlement is supported.");
        // Exact first-party reviewed stacks and the plain coal required by
        // the nine native refining recipes may enter funded auction escrow.
        // Coal is an explicit input exception, not a broad native whitelist
        // override or a direct buyback; the seller's reserve is a real offer.
        long suggested=reviewed==null?0:marketValue(held,data);
        if(reviewed!=null?suggested<=0:!listingEligible(held,fixed))
            return fail("This item has no valid ordinary market appraisal.");
        if(printed!=null){
            long now=data.getSimulationCycle();
            if(now<0||printed.day()>now)return fail("This collectible has an invalid print date.");
            // Reserve the majority of the existing warehouse for ordinary equipment.
            if(state.lots.values().stream().filter(l->l.status!=LotStatus.CLAIMED)
                    .filter(l->PrintedCollectible.read(decode(l.stack,player.server))!=null)
                    .count()>=CollectorMarketPolicy.MAX_PRESS_LOTS)
                return fail("The collectible auction allocation is full.");
        }
        ItemStack stack = held.copy();
        CompoundTag encoded = encode(stack, player.server);
        if (encoded.toString().length() > 65_536) return fail("This item's data is too large for the auction warehouse.");
        long cycle = data.getSimulationCycle();
        if (cycle < 0 || cycle > Long.MAX_VALUE - days) return fail("The society clock cannot schedule this listing.");
        Lot lot = new Lot(UUID.randomUUID(), Owner.player(player.getUUID()), encoded, name(stack), cycle);
        lot.stockCountry=RegionalFreightService.residence(player.server,lot.owner);
        long regionalSuggestion=suggested>0?regionalMarketValue(player.server,data,state,lot.owner,stack,cycle):0;
        if(state.lots.containsKey(lot.id))return fail("Listing identity unavailable; no item taken.");
        lot.dutyArmament=duty;
        startAuction(lot, reserve, days, cycle);
        if(fixed)lot.status=LotStatus.FIXED_PRICE;
        state.lots.put(lot.id, lot); held.shrink(stack.getCount()); state.changed(); data.setDirty();
        return ok((fixed?"Fixed-price listing opened.":"Auction opened.")+" The exact held item is in escrow; your native gold wallet is unchanged."
            +(reviewed!=null?" Suggested regional appraisal: "+regionalSuggestion+" gold (not a guaranteed sale).":""), lot.id);
    }

    /** Only ordinary, unmodified supply stacks are added to fixed-price listings.
     * Native Hunter market eligibility remains authoritative for all other items. */
    public static boolean listingEligible(ItemStack stack,boolean fixed){
        if(stack==null||stack.isEmpty()||OwnedArmor.hasViewToken(stack)||stack.getCount()>stack.getMaxStackSize())return false;
        if(PrintedCollectible.read(stack)!=null||DutyArmamentService.accepted(stack))return !fixed;
        var reviewed=EquipmentMarketValue.profile(stack).orElse(null);
        if(reviewed!=null)return !reviewed.unique();
        return NpcRefining.plainFuel(stack)||WorkshopSupplyCatalog.plain(stack)||HunterMarketManager.isPersonalMarketSellable(stack)
                ||fixed&&(productionSupply(stack)||ordinaryWorkshopProduct(stack));
    }
    private static boolean productionSupply(ItemStack stack){
        return !stack.isEmpty()&&(stack.is(Items.IRON_INGOT)||stack.is(Items.STICK)||stack.is(Items.OAK_LOG)||stack.is(Items.OAK_PLANKS))
                &&stack.getCount()<=stack.getMaxStackSize()
                &&ItemStack.isSameItemSameComponents(stack,new ItemStack(stack.getItem()));
    }

    /** Purchase the entire original escrowed stack at its exact advertised
     * total price. The native lot and payable are the sole ownership records. */
    public static Result buyFixedPrice(ServerPlayer buyer,HunterSocietySavedData data,CommerceState state,UUID id,long expected){
        thread(buyer.server);
        if(!buyer.isAlive()||buyer.isRemoved()||buyer.isSpectator())return fail("Return to active play before purchasing.");
        return placeFixedPurchase(buyer.server,data,state,state.lot(id),Owner.player(buyer.getUUID()),expected,data.getSimulationCycle(),buyer);
    }
    public static Result buyFixedPriceHunter(MinecraftServer server,HunterSocietySavedData data,CommerceState state,UUID hunterId,UUID id,long expected){
        thread(server);var hunter=data.getHunterProfile(hunterId);var lot=state.lot(id);
        if(!canWork(server,hunter)||lot==null||lot.status!=LotStatus.FIXED_PRICE
                ||expected!=lot.reserve||expected<1||data.getSimulationCycle()>=lot.endsCycle)
            return fail("The Hunter or listing is unavailable.");
        ItemStack item;
        try{item=decode(lot.stack,server);}catch(RuntimeException unavailable){return fail("The original item is unavailable.");}
        if(item.isEmpty()||!weapon(item)||!roleCompatible(hunter,item)
                ||marketValue(item,data)<=0
                ||expected>CommerceRules.npcBidLimit(hunter.marketGold,
                    regionalMarketValue(server,data,state,Owner.hunter(hunterId),item,data.getSimulationCycle()),hunter.greed)
                ||state.lots.values().stream().anyMatch(own->own.owner.equals(Owner.hunter(hunterId))
                &&own.status==LotStatus.STORED&&own.equipped&&sameItem(own,item,server)))
            return fail("The Hunter does not need or cannot afford the listed equipment.");
        return placeFixedPurchase(server,data,state,lot,Owner.hunter(hunterId),expected,data.getSimulationCycle(),null);
    }

    /** One deliberate timber commission may select or fund its collector's actual
     * local tool. This does not broaden combat weapon purchases or invent a loadout. */
    public static Result prepareTimberAxe(HunterEntity body){
        if(body==null||!(body.level() instanceof ServerLevel level)||!level.getServer().isSameThread())
            return fail("The actual collector must be available on the server.");
        var server=level.getServer();var profile=TimberService.eligible(body);
        if(profile==null||!body.getNavigation().isDone()||!body.getOffhandItem().isEmpty())
            return fail("Use an available material collector with idle native navigation and an empty off hand.");
        var data=SocietyServices.nativeData(server);var services=SocietyServices.state(server);
        if(services==null)return fail("The original marketplace warehouse is unavailable.");
        var state=services.commerce();var owner=Owner.hunter(profile.hunterId);
        int country=RegionalFreightService.residence(server,owner);long cycle=data.getSimulationCycle();
        if(country<0||cycle<0)return fail("The collector's current home market is unavailable.");
        Lot equipped=null,stored=null;boolean ownsAxe=false,outstanding=false;
        for(Lot lot:state.lots.values()){
            if(lot.status==LotStatus.AUCTION&&owner.equals(lot.bidder)
                    ||lot.status==LotStatus.IN_TRANSIT&&owner.equals(lot.owner))outstanding=true;
            if(!owner.equals(lot.owner)||lot.status==LotStatus.CLAIMED)continue;
            if(lot.equipped&&lot.armorSlot.isEmpty()){
                if(equipped!=null)return fail("The collector's existing equipment custody must be resolved first.");
                equipped=lot;
            }
            ItemStack original=decode(lot.stack,server);
            if(!original.is(net.minecraft.tags.ItemTags.AXES))continue;
            ownsAxe=true;
            if(stored==null&&lot.status==LotStatus.STORED&&!lot.equipped&&ordinaryTimberToolLot(lot,country)
                    &&cycle>=lot.ownedSinceCycle&&ordinaryTimberAxe(original))stored=lot;
        }
        if(equipped!=null){
            ItemStack original=decode(equipped.stack,server);
            if(equipped.status!=LotStatus.STORED||!ordinaryTimberToolLot(equipped,country)
                    ||!ordinaryTimberAxe(original)||cycle<equipped.ownedSinceCycle
                    ||!"minecraft:iron_axe".equals(profile.mainWeaponId))
                return fail("The collector's selected original weapon is retained; it cannot be replaced by a timber tool.");
            return drawTimberAxe(body,data,state,profile,equipped);
        }
        if(body.getPersistentData().hasUUID(OWNED_VIEW)||!body.getMainHandItem().isEmpty())
            return fail("The collector must sheath their current native item before selecting an original timber tool.");
        if(stored==null){
            // A paid tool in another custody owner is not a reason to buy a second one.
            if(ownsAxe||outstanding)return fail("Wait for the collector's existing original tool or funded purchase to become available.");
            if(state.lots.size()>=CommerceState.MAX_LOTS)
                return fail("The original-item warehouse is full; no tool purchase was made.");
            for(Lot offer:state.lots.values()){
                if(offer.owner.equals(owner)||offer.status!=LotStatus.FIXED_PRICE||offer.equipped
                        ||offer.owner.kind()!=Kind.PLAYER&&offer.owner.kind()!=Kind.HUNTER
                        ||offer.owner.kind()==Kind.HUNTER&&data.getHunterProfile(offer.owner.id())==null
                        ||!ordinaryTimberToolLot(offer,country)||offer.bids!=0
                        ||cycle<offer.openedCycle||cycle>=offer.endsCycle||offer.reserve<1
                        ||offer.reserve>CommerceState.MAX_PRICE)continue;
                var original=decode(offer.stack,server);
                if(!ordinaryTimberAxe(original)||!listingEligible(original,true))continue;
                long value=regionalMarketValue(server,data,state,owner,original,cycle);
                if(value<=0||offer.reserve>CommerceRules.npcBidLimit(profile.marketGold,value,profile.greed))continue;
                if(stored==null||offer.reserve<stored.reserve)stored=offer;
            }
            if(stored==null)return fail("No affordable local original iron axe is offered at a fixed price.");
            var paid=placeFixedPurchase(server,data,state,stored,owner,stored.reserve,cycle,null);
            if(!paid.ok())return paid;
        }
        // Payment and ownership already belong to the normal market. A later
        // failed draw retains that same paid original in storage, without refunds or copies.
        if(SocietyServices.nativeData(server)!=data||SocietyServices.state(server)!=services
                ||TimberService.eligible(body)!=profile||!body.getNavigation().isDone()
                ||!body.getMainHandItem().isEmpty()||!body.getOffhandItem().isEmpty()
                ||body.getPersistentData().hasUUID(OWNED_VIEW)||state.lot(stored.id)!=stored
                ||!stored.owner.equals(owner)||stored.status!=LotStatus.STORED||stored.equipped
                ||!ordinaryTimberToolLot(stored,country)||!ordinaryTimberAxe(decode(stored.stack,server)))
            return fail("The original axe remains owned in its current custody; its native draw was deferred.");
        stored.precedingWeapon=profile.mainWeaponId==null?"":profile.mainWeaponId;
        profile.mainWeaponId="minecraft:iron_axe";profile.weaponLoadoutAssigned=true;
        stored.equipped=true;stored.lastActionCycle=cycle;state.changed();data.setDirty();
        return drawTimberAxe(body,data,state,profile,stored);
    }
    private static boolean ordinaryTimberToolLot(Lot lot,int country){
        return lot.stockCountry==country&&!lot.uniqueAegis&&!lot.dutyArmament
                &&lot.dungeonMaterialSource==null&&!lot.materialProcessed&&lot.pressShop.isEmpty()
                &&lot.armorSlot.isEmpty()&&lot.armorViewEntity==null&&lot.accessorySlot.isEmpty()
                &&lot.bidder==null&&lot.bid==0&&!lot.regionalBid&&lot.freight==null
                &&lot.workshopFor==null&&lot.refining==null&&lot.refiningFor==null;
    }
    private static boolean ordinaryTimberAxe(ItemStack original){
        if(original.getCount()!=1||!original.is(Items.IRON_AXE)||!original.isDamageableItem()
                ||original.getDamageValue()>=original.getMaxDamage()-1)return false;
        var plain=new ItemStack(Items.IRON_AXE);plain.setDamageValue(original.getDamageValue());
        return ItemStack.isSameItemSameComponents(original,plain);
    }
    private static Result drawTimberAxe(HunterEntity body,HunterSocietySavedData data,CommerceState state,
                                      SocietyHunterProfile profile,Lot tool){
        var server=body.level().getServer();var original=decode(tool.stack,server);var persistent=body.getPersistentData();
        if(persistent.hasUUID(OWNED_VIEW)){
            if(!tool.id.equals(persistent.getUUID(OWNED_VIEW))||!ItemStack.matches(original,body.getMainHandItem()))
                return fail("The collector's current physical item does not match the selected original axe.");
        }else if(!body.getMainHandItem().isEmpty()||!equipOwned(body,EquipmentSlot.MAINHAND,"minecraft:iron_axe"))
            return fail("The paid original axe remains selected in storage until its native hand is available.");
        var services=SocietyServices.state(server);
        if(SocietyServices.nativeData(server)!=data||services==null||services.commerce()!=state
                ||data.getHunterProfile(profile.hunterId)!=profile||state.lot(tool.id)!=tool
                ||!tool.owner.equals(Owner.hunter(profile.hunterId))||tool.status!=LotStatus.STORED||!tool.equipped
                ||!persistent.hasUUID(OWNED_VIEW)||!tool.id.equals(persistent.getUUID(OWNED_VIEW))
                ||!ItemStack.matches(original,body.getMainHandItem()))
            return fail("The original axe draw did not retain its exact custody.");
        return ok("The collector's original iron axe is ready; any purchase used their native wallet and the seller's funded payable.",tool.id);
    }
    /** Only the native daily workshop procurement decision calls this
     * exact-lot boundary; the existing auction/fixed-price escrow owns payment. */
    static boolean purchaseWorkshopSupply(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                          SocietyHunterProfile worker,WorkshopSupplySelection.Offer offer,ItemStack expected,long cycle){
        return purchaseWorkshopSupplyResult(server,data,state,worker,offer,expected,cycle).ok();
    }
    static Result purchaseWorkshopSupplyResult(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                          SocietyHunterProfile worker,WorkshopSupplySelection.Offer offer,ItemStack expected,long cycle){
        if(!server.isSameThread()||cycle!=data.getSimulationCycle()||!canWork(server,worker)||!canRepair(server,worker)
                ||offer==null||!WorkshopSupplyCatalog.plain(expected))return fail("Worker, cycle or original input unavailable.");
        var services=SocietyServices.state(server);var owner=Owner.hunter(worker.hunterId);var lot=state.lot(offer.lot());
        if(services==null||services.commerce()!=state||SocietyServices.nativeData(server)!=data
                ||data.getHunterProfile(worker.hunterId)!=worker||lot==null||lot.owner.equals(owner)
                ||lot.uniqueAegis||lot.dutyArmament||lot.dungeonMaterialSource!=null||!lot.pressShop.isEmpty()
                ||lot.equipped||lot.workshopFor!=null||lot.refining!=null||lot.refiningFor!=null
                ||!lot.accessorySlot.isEmpty()||!lot.armorSlot.isEmpty()||lot.armorViewEntity!=null||lot.stockCountry<0
                ||cycle<lot.openedCycle||cycle>=lot.endsCycle
                ||(lot.status!=LotStatus.AUCTION&&lot.status!=LotStatus.FIXED_PRICE)
                ||state.lots.values().stream().anyMatch(l->l.status==LotStatus.AUCTION&&owner.equals(l.bidder)
                    ||l.status==LotStatus.IN_TRANSIT&&owner.equals(l.owner)))return fail("Exact lot custody or outstanding purchase prevents procurement.");
        var actual=decode(lot.stack,server);
        if(!ItemStack.matches(expected,actual)||!WorkshopSupplyCatalog.plain(actual)
                ||!offer.item().equals(WorkshopSupplyCatalog.id(actual))||offer.count()!=actual.getCount())return fail("Original input no longer matches the selected offer.");
        int region=RegionalFreightService.residence(server,owner);
        var route=RegionalFreightService.checkBid(server,lot,owner);
        if(region<0||!route.allowed()||!route.regional()||offer.local()!=(lot.stockCountry==region))return fail("Exact regional supply route changed.");
        long price=lot.status==LotStatus.FIXED_PRICE?lot.reserve:CommerceRules.nextBid(lot.reserve,lot.bid);
        long value=regionalMarketValue(server,data,state,owner,actual,cycle);
        if(price!=offer.price()||price<1||value<1||price>CommerceRules.npcBidLimit(worker.marketGold,value,worker.greed))return fail("Native quote or wallet budget changed.");
        return lot.status==LotStatus.FIXED_PRICE?placeFixedPurchase(server,data,state,lot,owner,price,cycle,null)
            :placeBid(server,data,state,lot,owner,price,cycle,null);
    }
    private static Result placeFixedPurchase(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                             Lot lot,Owner buyer,long expected,long cycle,ServerPlayer present){
        if(lot==null||lot.status!=LotStatus.FIXED_PRICE||cycle<lot.openedCycle||cycle>=lot.endsCycle
                ||(lot.owner.kind()!=Kind.PLAYER&&lot.owner.kind()!=Kind.HUNTER)
                ||lot.owner.equals(buyer)||lot.uniqueAegis||lot.dutyArmament||lot.dungeonMaterialSource!=null
                ||!lot.pressShop.isEmpty()||lot.equipped||!lot.accessorySlot.isEmpty()
                ||!lot.armorSlot.isEmpty()||lot.armorViewEntity!=null||lot.bidder!=null||lot.bid!=0||lot.bids!=0
                ||expected<1||expected!=lot.reserve||expected>CommerceState.MAX_PRICE)
            return fail("The exact fixed-price listing is no longer available.");
        if(state.payments.size()>=CommerceState.MAX_PAYMENTS-2)return fail("The marketplace must settle existing payments first.");
        ItemStack original;
        try{original=decode(lot.stack,server);}catch(RuntimeException unavailable){return fail("The original item is unavailable; no charge.");}
        if(!listingEligible(original,true)||marketValue(original,data)<=0)return fail("The original item is unavailable; no charge.");
        var freight=RegionalFreightService.checkBid(server,lot,buyer);
        if(!freight.allowed())return fail("No lawful regional freight route is available for this purchase.");
        // Prepare the payable and seller record before the only debit.
        var seller=lot.owner;
        var hunterSeller=seller.kind()==Kind.HUNTER?data.getHunterProfile(seller.id()):null;
        if(seller.kind()==Kind.HUNTER&&hunterSeller==null)return fail("The original Hunter seller's account is unavailable; no charge.");
        var sellerProfile=seller.kind()==Kind.PLAYER?data.getOrCreatePlayerProfile(seller.id()):null;
        var payable=new Payment(UUID.randomUUID(),seller,expected,"Fixed-price sale: "+trim(lot.title,72));
        if(state.payments.containsKey(payable.id))return fail("Payment identity unavailable; no charge.");
        boolean funded=present!=null&&buyer.equals(Owner.player(present.getUUID()))
                ?PlayerGuildFunds.balance(present)<=MAX_WALLET&&PlayerGuildFunds.spend(present,expected):spend(server,data,buyer,expected);
        if(!funded)return fail("Insufficient native gold for the exact price.");
        state.payments.put(payable.id,payable);
        lot.owner=buyer;lot.ownedSinceCycle=Math.max(lot.ownedSinceCycle,cycle);
        RegionalFreightService.receive(server,lot,freight.regional(),cycle);
        if(hunterSeller!=null)hunterSeller.marketSales++;
        else if(sellerProfile!=null){sellerProfile.marketSales++;sellerProfile.marketEarnings=cappedAdd(sellerProfile.marketEarnings,expected);}
        if(buyer.kind()==Kind.HUNTER){var profile=data.getHunterProfile(buyer.id());if(profile!=null)profile.marketPurchases++;}
        state.changed();data.setDirty();
        recordCompletedTrade(server,data,seller,buyer);
        return ok("Purchased for "+expected+" native gold. Claim the original item from the warehouse; the seller has funded proceeds.",lot.id);
    }
    public static Result cancelFixedPrice(ServerPlayer seller,HunterSocietySavedData data,CommerceState state,UUID id,long expected){
        thread(seller.server);var lot=state.lot(id);
        if(!seller.isAlive()||seller.isRemoved()||seller.isSpectator()
                ||lot==null||lot.status!=LotStatus.FIXED_PRICE||!lot.owner.equals(Owner.player(seller.getUUID()))
                ||lot.reserve!=expected||lot.bidder!=null||lot.bid!=0||lot.bids!=0)
            return fail("Only the current seller can cancel the exact fixed-price listing.");
        lot.status=LotStatus.STORED;lot.lastActionCycle=-1;state.changed();data.setDirty();
        return ok("Listing cancelled. Claim your original item from the warehouse.",id);
    }

    /** Internal native NPC decision; no player packet can nominate a seller or set its price.
     * List only the actual unused warehouse lot, never a generated loadout or an equipped view. */
    public static Result openHunterFixedPrice(MinecraftServer server,HunterSocietySavedData data,CommerceState state,UUID hunterId,UUID id){
        thread(server);
        return openHunterFixedPrice(server,data,state,data.getHunterProfile(hunterId),state.lot(id),data.getSimulationCycle());
    }
    private static Result openHunterFixedPrice(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                               SocietyHunterProfile hunter,Lot lot,long cycle){
        if(!canWork(server,hunter)||lot==null||!lot.owner.equals(Owner.hunter(hunter.hunterId))
                ||lot.status!=LotStatus.STORED||lot.uniqueAegis||lot.dutyArmament||lot.dungeonMaterialSource!=null
                ||!lot.pressShop.isEmpty()||lot.equipped||lot.bidder!=null||lot.bid!=0
                ||!lot.accessorySlot.isEmpty()||!lot.armorSlot.isEmpty()||lot.armorViewEntity!=null
                ||lot.refining!=null||lot.refiningFor!=null||lot.workshopFor!=null
                ||cycle<lot.ownedSinceCycle||cycle>Long.MAX_VALUE-3)
            return fail("The Hunter does not have an available stored item.");
        if(hunter.presenceEntityId!=null){
            for(ServerLevel level:server.getAllLevels()){
                if(level.getEntity(hunter.presenceEntityId) instanceof HunterEntity entity
                        &&entity.getPersistentData().hasUUID(OWNED_VIEW)
                        &&lot.id.equals(entity.getPersistentData().getUUID(OWNED_VIEW)))
                    return fail("The original item still has a live equipped view.");
            }
        }
        if(state.lots.values().stream().filter(l->l.owner.equals(lot.owner)
                &&(l.status==LotStatus.AUCTION||l.status==LotStatus.FIXED_PRICE)).count()>=8)
            return fail("The Hunter already has eight active marketplace listings.");
        ItemStack original;
        try{original=decode(lot.stack,server);}catch(RuntimeException unavailable){return fail("The original item is unavailable.");}
        if(!listingEligible(original,true)||marketValue(original,data)<=0)
            return fail("The native item is not eligible for the marketplace.");
        int residence=RegionalFreightService.residence(server,lot.owner);
        if(lot.stockCountry>=0&&lot.stockCountry!=residence)return fail("Original stock is in a different region.");
        lot.stockCountry=residence;
        long quote=regionalMarketValue(server,data,state,lot.owner,original,cycle);
        if(quote<=0)return fail("No current ordinary appraisal.");
        startAuction(lot,quote,3,cycle);lot.status=LotStatus.FIXED_PRICE;
        lot.lastActionCycle=cycle;state.changed();data.setDirty();
        return ok("Hunter's original stored item is listed at its native resale value.",lot.id);
    }

    /** Explicit unique listing. Never use ordinary market appraisal or generate an unissued item. */
    public static Result openAegisAuction(ServerPlayer player,HunterSocietySavedData data,CommerceState state,long reserve,int days){
        thread(player.server);prune(state);
        var services=SocietyServices.state(player.server);
        if(services==null||services.commerce()!=state||SocietyServices.nativeData(player.server)!=data
                ||!player.isAlive()||player.isSpectator()||player.getAbilities().instabuild
                ||com.huntersandgates.tournament.TournamentService.protectedEntity(player)
                ||com.huntersandgates.tournament.TournamentSuppression.limited(player))
            return fail("Unique custody is unavailable for this player.");
        if(reserve<1||reserve>CommerceState.MAX_PRICE||days<1||days>7||state.lots.size()>=CommerceState.MAX_LOTS)
            return fail("Choose a valid explicit reserve and 1–7 days; an auction slot must be available.");
        Owner owner=Owner.player(player.getUUID());
        if(!NpcAegisEscrow.identity(player.server,data,owner)
                ||state.lots.values().stream().anyMatch(l->l.uniqueAegis&&l.status!=LotStatus.CLAIMED)
                ||state.lots.values().stream().filter(l->l.owner.equals(owner)&&(l.status==LotStatus.AUCTION||l.status==LotStatus.FIXED_PRICE)).count()>=8)
            return fail("Unique custody or auction capacity is unavailable.");
        var original=player.getMainHandItem().copy();
        var ledger=com.huntersandgates.equipment.UniqueAegisLedger.get(player.server);
        if(!com.huntersandgates.equipment.UniqueAegisService.authorized(ledger.current().orElse(null),owner.id(),original)
                ||OwnedArmor.hasViewToken(original)||encode(original,player.server).toString().length()>65_000)
            return fail("Hold your authentic issued Eternal Aegis, not a copy or an unissued frame.");
        long cycle=data.getSimulationCycle();
        if(cycle<0||cycle>Long.MAX_VALUE-days)return fail("The native clock cannot open this auction.");
        var lot=new Lot(UUID.randomUUID(),owner,encode(original,player.server),name(original),cycle);
        lot.uniqueAegis=true;lot.stockCountry=RegionalFreightService.residence(player.server,owner);
        startAuction(lot,reserve,days,cycle);
        var moved=com.huntersandgates.equipment.UniqueAegisService.rotateCustody(player.server,owner.id(),owner.id(),
            new com.huntersandgates.equipment.ArtifactActivation.Access(){
                public ItemStack read(){return state.lots.get(lot.id)==lot?decode(lot.stack,player.server):player.getMainHandItem();}
                public boolean replace(ItemStack expected,ItemStack replacement){
                    if(state.lots.containsKey(lot.id)||!ItemStack.matches(player.getMainHandItem(),expected))return false;
                    var encoded=encode(replacement,player.server);
                    player.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
                    if(!player.getMainHandItem().isEmpty())return false;
                    lot.stack=encoded;state.lots.put(lot.id,lot);state.changed();data.setDirty();return true;
                }
            });
        return moved==com.huntersandgates.equipment.ArtifactActivation.Result.ACTIVATED
            ?ok("Authentic Eternal Aegis placed into unique auction custody; previous tokens invalidated.",lot.id)
            :fail("Unique custody could not be completed. Existing lineage is preserved for recovery.");
    }

    /** Move one actual proven dungeon drop to the existing exact guild item escrow.
     * A stable source UUID prevents a saved or repeated observation creating another lot. */
    public static boolean collectDungeonMaterial(HunterEntity collector,net.minecraft.world.entity.item.ItemEntity drop){
        UUID guild=com.huntersandgates.immersion.NativeDungeonMaterialWork.collectionOwner(collector,drop);
        if(guild==null)return false;
        var server=((ServerLevel)collector.level()).getServer();thread(server);
        var data=SocietyServices.nativeData(server);var services=SocietyServices.state(server);
        if(services==null)return false;
        var state=services.commerce();
        if(state.lots.size()>=CommerceState.MAX_LOTS
                ||state.lots.values().stream().filter(l->l.owner.equals(Owner.guild(guild))
                &&l.status!=LotStatus.CLAIMED).count()>=16)return false;
        UUID id=CommerceState.materialLotId(drop.getUUID());
        if(!state.canRecoverMaterial(drop.getUUID()))return false;
        var stack=drop.getItem().copy();
        var encoded=encode(stack,server);long cycle=data.getSimulationCycle();
        if(encoded.isEmpty()||encoded.toString().length()>65_536||cycle<0)return false;
        var profile=HunterPresenceManager.profileFor(data,collector);
        if(profile==null||!services.life().recordProfessionalWork(profile.hunterId,cycle))return false;
        Lot lot=new Lot(id,Owner.guild(guild),encoded,name(stack),cycle);
        lot.dungeonMaterialSource=drop.getUUID();
        lot.stockCountry=RegionalFreightService.residence(server,lot.owner);
        state.lots.put(id,lot);
        drop.discard();state.changed();data.setDirty();return true;
    }

    /** Read-only capacity/replay check for a verified mining candidate. */
    public static boolean canAcceptOriginalOre(MinecraftServer server,UUID guild,UUID instance,
            com.huntersandgates.equipment.GateDepositPlan.Placement placement){
        if(server==null||!server.isSameThread()||guild==null||instance==null||placement==null)return false;
        var services=SocietyServices.state(server);
        if(services==null)return false;
        var state=services.commerce();var c=placement.cell();
        var source=com.huntersandgates.immersion.DungeonMaterialPolicy.oreSource(instance,c.x(),c.y(),c.z());
        return state.lots.size()<CommerceState.MAX_LOTS&&state.canRecoverMaterial(source)
                &&state.lots.values().stream().filter(l->l.owner.equals(Owner.guild(guild))
                    &&l.status!=LotStatus.CLAIMED).count()<16;
    }
    /** Actual finite ore removal and native loot -> existing original-material lot.
     * All ordinary denials occur before removal; never emit a second ground drop.
     * Independent chunk and SavedData writes still require crash qualification. */
    public static boolean extractOriginalOre(HunterEntity miner,UUID instance,
            com.huntersandgates.equipment.GateDepositPlan.Placement placement){
        if(!com.huntersandgates.immersion.NativeDungeonMaterialWork.oreSettlementReady(miner,instance,placement))return false;
        var guild=com.huntersandgates.immersion.NativeDungeonMaterialWork.oreOwner(miner,instance,placement);
        if(guild==null)return false;
        var level=(ServerLevel)miner.level();var server=level.getServer();thread(server);
        var data=SocietyServices.nativeData(server);var services=SocietyServices.state(server);
        if(services==null)return false;
        var state=services.commerce();var c=placement.cell();
        var source=com.huntersandgates.immersion.DungeonMaterialPolicy.oreSource(instance,c.x(),c.y(),c.z());
        if(state.lots.size()>=CommerceState.MAX_LOTS||!state.canRecoverMaterial(source)
                ||state.lots.values().stream().filter(l->l.owner.equals(Owner.guild(guild))
                    &&l.status!=LotStatus.CLAIMED).count()>=16)return false;
        var pos=new net.minecraft.core.BlockPos(c.x(),c.y(),c.z());var block=level.getBlockState(pos);
        var tool=miner.getMainHandItem().copy();
        var drops=net.minecraft.world.level.block.Block.getDrops(block,level,pos,null,miner,tool);
        var rawId=net.minecraft.resources.ResourceLocation.parse(placement.metal().rawId());
        var registry=net.minecraft.core.registries.BuiltInRegistries.ITEM;
        if(!registry.containsKey(rawId)||drops.size()!=1)return false;
        var stack=drops.getFirst();
        // Do not accept silk touch, changed datapack outputs, or unrelated components.
        if(stack.isEmpty()||stack.getCount()>Math.min(4,stack.getMaxStackSize())
                ||!stack.is(registry.get(rawId))
                ||!ItemStack.matches(stack,new ItemStack(stack.getItem(),stack.getCount()))
                ||!com.huntersandgates.immersion.NativeDungeonMaterialWork.material(stack))return false;
        var encoded=encode(stack,server);long cycle=data.getSimulationCycle();
        if(encoded.isEmpty()||encoded.toString().length()>65_536||cycle<0)return false;
        var profile=HunterPresenceManager.profileFor(data,miner);
        if(profile==null||!guild.equals(com.huntersandgates.immersion.NativeDungeonMaterialWork.oreOwner(miner,instance,placement))
                ||!ItemStack.matches(tool,miner.getMainHandItem())||!block.equals(level.getBlockState(pos))
                ||!state.canRecoverMaterial(source)||state.lots.size()>=CommerceState.MAX_LOTS
                ||state.lots.values().stream().filter(l->l.owner.equals(Owner.guild(guild))
                    &&l.status!=LotStatus.CLAIMED).count()>=16)return false;
        var lot=new Lot(CommerceState.materialLotId(source),Owner.guild(guild),encoded,name(stack),cycle);
        lot.dungeonMaterialSource=source;
        lot.stockCountry=RegionalFreightService.residence(server,lot.owner);
        var ledger=com.huntersandgates.equipment.GateDepositLedger.get(server);
        if(!ledger.originalCandidate(instance,c)||!ledger.retireOriginal(level.dimension().location().toString(),c))return false;
        // Retire first, and never restore an uncertain candidate after an interrupted mutation.
        if(!level.destroyBlock(pos,false,miner)||!level.getBlockState(pos).isAir())return false;
        if(!state.canRecoverMaterial(source))return false;
        state.lots.put(lot.id,lot);state.changed();data.setDirty();
        if(services.life().recordProfessionalWork(profile.hunterId,cycle))data.setDirty();
        if(ItemStack.matches(tool,miner.getMainHandItem()))
            miner.getMainHandItem().hurtAndBreak(1,miner,EquipmentSlot.MAINHAND);
        return true;
    }

    /** Player bids are prepaid. Being outbid produces a refundable payment, even when offline. */
    public static Result bid(ServerPlayer player, HunterSocietySavedData data, CommerceState state, UUID id, long amount) {
        thread(player.server); Lot lot = state.lots.get(id);
        if (lot == null) return fail("Auction not found.");
        return placeBid(player.server, data, state, lot, Owner.player(player.getUUID()), amount, data.getSimulationCycle(),player);
    }

    public static Result bidHunter(MinecraftServer server,HunterSocietySavedData data,CommerceState state,UUID hunterId,UUID auctionId,long amount) {
        thread(server);var hunter=data.getHunterProfile(hunterId);Lot lot=state.lots.get(auctionId);
        if(lot==null||!canWork(server,hunter))return fail("The hunter or auction is not available.");
        return placeBid(server,data,state,lot,Owner.hunter(hunterId),amount,data.getSimulationCycle());
    }

    public static Result cancelAuction(ServerPlayer player, HunterSocietySavedData data, CommerceState state, UUID id) {
        thread(player.server); Lot lot = state.lots.get(id);
        if (lot == null || !lot.owner.equals(Owner.player(player.getUUID()))) return fail("Only the seller can cancel this auction.");
        if (lot.status != LotStatus.AUCTION) return fail("This auction is already closed.");
        if (lot.bidder != null) return fail("An auction with a funded bid must finish normally.");
        if(lot.uniqueAegis&&!NpcAegisEscrow.authentic(player.server,data,state,lot))return fail("Unique custody requires recovery.");
        lot.status = LotStatus.STORED; lot.endsCycle = data.getSimulationCycle(); state.changed(); data.setDirty();
        return ok("Auction cancelled. Claim your item from the warehouse.", lot.id);
    }

    public static Result claimLot(ServerPlayer player, HunterSocietySavedData data, CommerceState state, UUID id) {
        thread(player.server); Lot lot = state.lots.get(id);
        if (lot == null || !lot.owner.equals(Owner.player(player.getUUID()))) return fail("That lot does not belong to you.");
        if (lot.status != LotStatus.STORED) return fail("This lot is still auctioned or has already been claimed.");
        ItemStack stack = decode(lot.stack, player.server);
        if (stack.isEmpty()) return fail("The original item's registry is unavailable. Its saved data has been preserved.");
        int empty = emptySlot(player);
        if (empty < 0) return fail("Keep one inventory slot empty to claim the complete item safely.");
        if(lot.uniqueAegis){
            if(!NpcAegisEscrow.rotateLot(player.server,data,state,lot,lot.owner))return fail("Unique custody requires recovery.");
            stack=decode(lot.stack,player.server);
        }
        player.getInventory().setItem(empty, stack);
        if(!ItemStack.matches(player.getInventory().getItem(empty),stack))return fail("Claim could not be written safely.");
        lot.stack = new CompoundTag(); lot.status = LotStatus.CLAIMED; state.changed(); data.setDirty();
        return ok("Item claimed with its original components and condition.", id);
    }

    public static Result claimOrder(ServerPlayer player, HunterSocietySavedData data, CommerceState state, UUID id) {
        thread(player.server); Order order = state.orders.get(id);
        if (order == null || !order.player.equals(player.getUUID())) return fail("That commission does not belong to you.");
        if (order.status != OrderStatus.READY && order.status != OrderStatus.CANCELLED) return fail("This commission is not ready to claim.");
        List<CompoundTag> source = order.status == OrderStatus.READY ? order.outputs : order.inputs;
        List<ItemStack> stacks = new ArrayList<>();
        for (CompoundTag tag : source) {
            ItemStack item = decode(tag, player.server); if (item.isEmpty()) return fail("A required item registry is unavailable; the saved commission remains preserved.");
            stacks.add(item);
        }
        List<Integer> slots = emptySlots(player);
        if (slots.size() < stacks.size()) return fail("Keep " + stacks.size() + " inventory slots empty to collect the commission.");
        if(order.assay!=null){
            var services=SocietyServices.state(player.server);
            if(services==null||services.commerce()!=state||SocietyServices.nativeData(player.server)!=data)
                return fail("The original assay owner is unavailable; its escrow is preserved.");
            // Cancelled originals remain recoverable through ordinary commerce,
            // even when the System is locked or its private archive is unavailable.
            // Persist the completed authoritative order before its archive
            // receipt, so a restart cannot roll it back to earlier paid work
            // while retaining a receipt for a different completion cycle.
            if(order.status==OrderStatus.READY&&(!WorkshopSaveCheckpoint.society(player.server.overworld(),state)
                    ||!com.huntersandgates.endgame.PrivateMaterialResearch.archiveCompleted(player,state,order)))
                return fail("The private research receipt could not be checkpointed. The completed original output remains in escrow for retry.");
        }
        for (int i = 0; i < stacks.size(); i++) player.getInventory().setItem(slots.get(i), stacks.get(i));
        order.inputs.clear(); order.outputs.clear(); order.status = OrderStatus.CLAIMED;
        state.changed(); data.setDirty(); return ok("Commission collected.", id);
    }

    public static Result cancelOrder(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID id) {
        thread(player.server);Order order=state.orders.get(id);
        if(order==null||!order.player.equals(player.getUUID())||order.status!=OrderStatus.WORKING)return fail("That working commission does not belong to you.");
        if(state.payments.size()>=CommerceState.MAX_PAYMENTS-3)return fail("Collect existing payments first.");
        long earned=order.fee*order.completedWork/order.requiredWork;
        payment(state,Owner.hunter(order.specialist),earned,"Completed commission work before cancellation");
        payment(state,Owner.player(order.player),order.fee-earned,"Unused commission labor refund");
        order.outputs.clear();order.status=OrderStatus.CANCELLED;state.changed();data.setDirty();
        return ok("Commission cancelled. Original materials and unused labor are ready to collect; completed work has been paid.",id);
    }

    /** Fund a recipient's existing native payment escrow. No offline wallet mutation or separate transfer currency. */
    public static Result queuePlayerTransfer(ServerPlayer sender,ServerPlayer recipient,HunterSocietySavedData data,CommerceState state,long amount) {
        thread(sender.server);
        if(recipient==null||recipient.server!=sender.server||sender.getUUID().equals(recipient.getUUID())
                ||!sender.isAlive()||sender.isRemoved()||sender.isSpectator()
                ||!recipient.isAlive()||recipient.isRemoved()||recipient.isSpectator())
            return fail("Choose another active native player account.");
        return fundPlayerTransfer(sender,recipient.getUUID(),data,state,amount);
    }

    /** An offline destination must be an existing, disclosed player account, not a client-supplied identity. */
    public static CivicState.Registration offlineTransferRecipient(ServerPlayer sender, UUID recipient) {
        thread(sender.server);
        if(recipient==null||sender.getUUID().equals(recipient)||sender.server.getPlayerList().getPlayer(recipient)!=null)
            return null;
        var services=SocietyServices.state(sender.server);
        if(services==null)return null;
        var registration=services.civic().registration(recipient);
        if(registration==null||!registration.player()||registration.concealed()
                ||registration.status()==CivicState.LicenseStatus.UNREGISTERED
                ||registration.status()==CivicState.LicenseStatus.DECEASED)return null;
        var countries=CountryServer.data(sender.server);
        if(!countries.healthy()||registration.country()>=countries.state().config().countryCount())return null;
        var citizen=countries.state().citizen(recipient);
        if(citizen==null||!citizen.player()||!citizen.active()
                ||SocietyServices.nativeData(sender.server).getPlayerProfile(recipient)==null)return null;
        return registration;
    }

    /** Fund existing recipient-only escrow without creating an offline profile or editing a player file. */
    public static Result queueOfflinePlayerTransfer(ServerPlayer sender,UUID recipient,HunterSocietySavedData data,CommerceState state,long amount) {
        thread(sender.server);
        var services=SocietyServices.state(sender.server);
        if(!sender.isAlive()||sender.isRemoved()||sender.isSpectator()||services==null
                ||services.commerce()!=state||SocietyServices.nativeData(sender.server)!=data
                ||offlineTransferRecipient(sender,recipient)==null)
            return fail("Choose another disclosed registered native player account.");
        return fundPlayerTransfer(sender,recipient,data,state,amount);
    }

    private static Result fundPlayerTransfer(ServerPlayer sender,UUID recipient,HunterSocietySavedData data,CommerceState state,long amount) {
        if(amount<1||amount>CommerceState.MAX_PRICE||PlayerGuildFunds.balance(sender)>MAX_WALLET)
            return fail("Invalid transfer amount.");
        // Leave capacity for existing auction and service refund obligations.
        if(state.payments.size()>=CommerceState.MAX_PAYMENTS-16)
            return fail("Native payment escrow is busy. Collect existing proceeds first.");
        UUID id=UUID.randomUUID();
        if(state.payments.containsKey(id))return fail("Retry the transfer.");
        var payment=new Payment(id,Owner.player(recipient),amount,
                trim("Bank transfer from "+sender.getGameProfile().getName(),96));
        if(!PlayerGuildFunds.spend(sender,amount))return fail("Insufficient native gold for that transfer.");
        state.payments.put(id,payment);state.changed();data.setDirty();
        return ok("Transfer of "+amount+" gold funded in the recipient's native payment escrow.",id);
    }

    public static Result claimProceeds(ServerPlayer player, HunterSocietySavedData data, CommerceState state) {
        thread(player.server); long amount = 0; int count = 0;
        for (Payment payment : List.copyOf(state.payments.values())) {
            if (payment.owner.equals(Owner.player(player.getUUID())) && deliverPlayer(player,payment)) {
                amount = Math.addExact(amount, payment.amount); state.payments.remove(payment.id); count++;
            }
        }
        if (count > 0) { state.changed(); data.setDirty(); }
        return count > 0 ? ok("Received " + amount + " gold in your native wallet.", null) : fail("No payable proceeds, or your native wallet cannot receive them yet.");
    }

    /** Uses the actual native recipe, ingredients, result components and container remainders. */
    public static Result commissionRecipe(ServerPlayer player, HunterSocietySavedData data, CommerceState state,
                                          UUID specialistId, ResourceLocation recipeId) {
        return commissionRecipe(player,data,state,specialistId,recipeId,false);
    }
    /** Explicit paid research through the same original recipe, wallet, ingredients and specialist work owner. */
    public static Result commissionAssay(ServerPlayer player,HunterSocietySavedData data,CommerceState state,
                                         UUID specialistId,ResourceLocation recipeId){
        return commissionRecipe(player,data,state,specialistId,recipeId,true);
    }
    private static Result commissionRecipe(ServerPlayer player,HunterSocietySavedData data,CommerceState state,
                                           UUID specialistId,ResourceLocation recipeId,boolean assay){
        thread(player.server);
        if(assay&&(SocietyServices.nativeData(player.server)!=data
                ||!com.huntersandgates.endgame.PrivateMaterialResearch.canCommission(player,state,recipeId)))
            return fail("This private assay is already recorded, reserved or unavailable. No original material or gold was taken.");
        prune(state);PreparedCraft prepared=prepareCraft(player,data,state,specialistId,recipeId,assay);
        if(!prepared.quote.available())return fail(prepared.quote.message());
        long fee=prepared.quote.fee();int days=prepared.quote.days();
        Order order=new Order(UUID.randomUUID(),player.getUUID(),specialistId,prepared.title,prepared.inputs,prepared.outputs,fee,days,data.getSimulationCycle());
        order.profession=profession(player.server,data.getHunterProfile(specialistId));
        order.production=prepared.production;
        if(assay)order.assay=com.huntersandgates.equipment.MaterialAssay.forRecipe(recipeId.toString(),data.getSimulationCycle()).orElseThrow();
        if(!PlayerGuildFunds.spend(player,fee))return fail("This commission costs "+fee+" gold in labor, plus its ingredients.");
        for(int slot=0;slot<prepared.used.length;slot++)if(prepared.used[slot]>0)player.getInventory().getItem(slot).shrink(prepared.used[slot]);
        state.orders.put(order.id,order);state.changed();data.setDirty();
        return ok("Commission accepted: "+fee+" gold, "+days+" completed work days. Materials and fee are in escrow.",order.id);
    }

    public static Quote quoteRecipe(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialistId,ResourceLocation recipeId) {
        thread(player.server);return prepareCraft(player,data,state,specialistId,recipeId).quote;
    }
    public static Quote quoteAssay(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialistId,ResourceLocation recipeId){
        thread(player.server);
        if(SocietyServices.nativeData(player.server)!=data
                ||!com.huntersandgates.endgame.PrivateMaterialResearch.canCommission(player,state,recipeId))
            return new Quote(false,"This private assay is already recorded, reserved or unavailable.",0,0);
        return prepareCraft(player,data,state,specialistId,recipeId,true).quote;
    }
    private static PreparedCraft prepareCraft(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialistId,ResourceLocation recipeId) {
        return prepareCraft(player,data,state,specialistId,recipeId,false);
    }
    private static PreparedCraft prepareCraft(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialistId,ResourceLocation recipeId,boolean assay) {
        SocietyHunterProfile specialist=data.getHunterProfile(specialistId);
        if (!canWork(player.server, specialist) || !specialist(player.server, specialist)) return craftFailure("Choose an available specialist.");
        if(assay){
            var services=SocietyServices.state(player.server);
            var registration=services==null?null:services.civic().registration(specialistId);
            if(services==null||services.commerce()!=state||registration!=null&&registration.concealed())
                return craftFailure("Choose a publicly available blacksmith or equipment engineer.");
        }
        if (state.orders.size() >= CommerceState.MAX_ORDERS || (activeOrders(state, specialistId) >= 3||WorkshopReservations.working(state,specialistId))
                ||NpcRefining.working(state,specialistId))return craftFailure("This workshop's commission queue is full or busy refining its own stock.");
        if(NativeRefiningCommission.approved(recipeId)){
            if(!canRepair(player.server,specialist))return craftFailure("Choose an available blacksmith or equipment engineer for metal refining.");
            var plan=(assay?NativeRefiningCommission.prepareHeld(player,recipeId):NativeRefiningCommission.prepare(player,recipeId)).orElse(null);
            if(plan==null)return craftFailure("Bring one exact raw mineral and one coal; the native smelting recipe must be available.");
            var result=plan.output();int rarity=result.getRarity().ordinal();
            if(rarity>0&&specialist.professionalReputation<rarity*15)
                return craftFailure("This specialist needs more earned professional reputation for that metal.");
            var industry=NativeIndustrialContext.quote(player.server,data,state,specialist,recipeId,result);
            if(!state.canReserveProduction(industry.key()))return craftFailure("Regional production evidence capacity is full.");
            int days=Math.min(30,CommerceRules.workDays(specialist.professionalReputation,rarity)+industry.terms().extraDays());
            long fee=CommerceRules.workFee(nativeValue(result,data),days);
            var inputs=plan.inputs().stream().map(stack->encode(stack,player.server)).toList();
            return new PreparedCraft(new Quote(true,"Refining one actual raw mineral with one coal, plus labor. Native smelting: "+plan.cookingTicks()+" ticks; offscreen work uses normal society days."+industryLabel(industry),
                fee,days),trim((assay?"Material assay: ":"Refine ")+name(result),160),inputs,List.of(encode(result,player.server)),plan.used(),industry.key());
        }
        var holder = player.server.getRecipeManager().byKey(recipeId);
        if (holder.isEmpty() || !(holder.get().value() instanceof CraftingRecipe recipe) || recipe.isSpecial())
            return craftFailure("Choose an ordinary registered crafting recipe; special and unsupported recipe types stay with their native workstations.");
        var ingredients = recipe.getIngredients();
        if (ingredients.isEmpty() || ingredients.size() > 9) return craftFailure("This recipe does not fit a standard workbench.");
        int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        int height = recipe instanceof ShapedRecipe shaped ? shaped.getHeight() : (ingredients.size() + 2) / 3;
        List<ItemStack> grid = new ArrayList<>(); int[] used = new int[player.getInventory().items.size()];
        List<CompoundTag> inputs = new ArrayList<>();
        for (int i = 0; i < width * height; i++) {
            if (i >= ingredients.size() || ingredients.get(i).isEmpty()) { grid.add(ItemStack.EMPTY); continue; }
            var ingredient = ingredients.get(i); int found = -1;
            for (int slot = 0; slot < used.length; slot++) {
                ItemStack candidate = player.getInventory().getItem(slot);
                if (candidate.getCount() > used[slot] && ingredient.test(candidate)) { found = slot; break; }
            }
            if (found < 0) return craftFailure("You do not have every ingredient for this recipe.");
            used[found]++; ItemStack item = player.getInventory().getItem(found).copyWithCount(1);
            grid.add(item); inputs.add(encode(item, player.server));
        }
        CraftingInput input = CraftingInput.of(width, height, grid);
        if (!recipe.matches(input, player.serverLevel())) return craftFailure("The selected ingredients do not satisfy the native recipe.");
        ItemStack result = recipe.assemble(input, player.registryAccess());
        if (result.isEmpty() || result.getCount() > result.getMaxStackSize()) return craftFailure("The native recipe did not produce a supported stack.");
        if(EquipmentMarketValue.profile(result).filter(p->p.discoveryOnly()||p.unique()).isPresent())
            return craftFailure("Omega/God equipment and world-unique relics must be discovered, not manufactured by an ordinary specialist.");
        if (!professionAllows(player.server, specialist, result)) return craftFailure("That recipe belongs to another specialist profession.");
        int rarity = result.getRarity().ordinal();
        if (rarity > 0 && specialist.professionalReputation < rarity * 15) return craftFailure("This specialist needs more earned professional reputation for that item.");
        List<CompoundTag> outputs = new ArrayList<>(); outputs.add(encode(result, player.server));
        for (ItemStack remainder : recipe.getRemainingItems(input)) if (!remainder.isEmpty()) outputs.add(encode(remainder, player.server));
        var industry=NativeIndustrialContext.quote(player.server,data,state,specialist,recipeId,result);
        if(!state.canReserveProduction(industry.key()))return craftFailure("Regional production evidence capacity is full.");
        int days=Math.min(30,CommerceRules.workDays(specialist.professionalReputation,rarity)+industry.terms().extraDays());
        long fee=CommerceRules.workFee(nativeValue(result,data),days);
        return new PreparedCraft(new Quote(true,"Labor plus the selected native recipe's real ingredients."+industryLabel(industry),fee,days),name(result),inputs,outputs,used,industry.key());
    }
    private static String industryLabel(NativeIndustrialContext.Quote quote){
        return quote.key()==null?"":" Regional production: "+quote.terms().status().name().toLowerCase(Locale.ROOT).replace('_',' ')
            +(quote.terms().extraDays()>0?" (+"+quote.terms().extraDays()+" experimental work days).":".");
    }
    private static PreparedCraft craftFailure(String message){return new PreparedCraft(new Quote(false,message,0,0),"",List.of(),List.of(),new int[0],null);}

    public static Quote quoteEnchant(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialist){
        thread(player.server);return prepareEnchant(player,data,state,specialist).quote();
    }
    public static Result commissionEnchant(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialist){
        thread(player.server);prune(state);return commissionHands(player,data,state,specialist,prepareEnchant(player,data,state,specialist));
    }
    private static PreparedHands prepareEnchant(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialistId){
        var specialist=data.getHunterProfile(specialistId);
        if(!canWork(player.server,specialist)||!profession(player.server,specialist).equals("ENCHANTER"))return handsFailure("Choose an available enchanter.");
        if(state.orders.size()>=CommerceState.MAX_ORDERS||(activeOrders(state,specialistId)>=3||WorkshopReservations.working(state,specialistId)))return handsFailure("This workshop's commission queue is full.");
        ItemStack original=player.getMainHandItem(),book=player.getOffhandItem();
        if(original.isEmpty()||original.getCount()!=1||!book.is(net.minecraft.world.item.Items.ENCHANTED_BOOK))return handsFailure("Hold one equipment item and an enchanted book in the other hand.");
        var stored=book.getOrDefault(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        if(stored.isEmpty()||stored.size()>16)return handsFailure("Use a supported enchanted book containing 1–16 enchantments.");
        var merged=new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentsForCrafting(original));
        int maximum=0;boolean improved=false;
        for(var entry:stored.entrySet()){
            var enchantment=entry.getKey();int level=Math.min(entry.getIntValue(),enchantment.value().getMaxLevel());
            if(!enchantment.value().canEnchant(original))return handsFailure("The native enchantment cannot be applied to that item.");
            for(var existing:merged.keySet())if(!existing.equals(enchantment)&&!net.minecraft.world.item.enchantment.Enchantment.areCompatible(existing,enchantment))
                return handsFailure("The book conflicts with an existing native enchantment.");
            if(level>merged.getLevel(enchantment)){merged.upgrade(enchantment,level);improved=true;maximum=Math.max(maximum,level);}
        }
        if(!improved)return handsFailure("This book does not improve the held equipment.");
        if(specialist.professionalReputation<Math.max(0,(maximum-1)*10))return handsFailure("This enchantment needs more earned professional experience.");
        ItemStack result=original.copy();net.minecraft.world.item.enchantment.EnchantmentHelper.setEnchantments(result,merged.toImmutable());
        int days=Math.min(4,1+maximum/2);long fee=CommerceRules.workFee(nativeValue(result,data),days);
        return new PreparedHands(new Quote(true,"Consumes the actual enchanted book; preserves equipment wear and other components.",fee,days),"Enchant "+name(original),
                List.of(encode(original.copy(),player.server),encode(book.copyWithCount(1),player.server)),List.of(encode(result,player.server)),-1);
    }
    public static Quote quoteBrew(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialist){
        thread(player.server);return prepareBrew(player,data,state,specialist).quote();
    }
    public static Result commissionBrew(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialist){
        thread(player.server);prune(state);return commissionHands(player,data,state,specialist,prepareBrew(player,data,state,specialist));
    }
    private static PreparedHands prepareBrew(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialistId){
        var specialist=data.getHunterProfile(specialistId);
        if(!canWork(player.server,specialist)||!profession(player.server,specialist).equals("ALCHEMIST"))return handsFailure("Choose an available alchemist.");
        if(state.orders.size()>=CommerceState.MAX_ORDERS||(activeOrders(state,specialistId)>=3||WorkshopReservations.working(state,specialistId)))return handsFailure("This workshop's commission queue is full.");
        ItemStack base=player.getMainHandItem(),reagent=player.getOffhandItem();var brewing=player.server.potionBrewing();
        if(base.isEmpty()||base.getCount()!=1||reagent.isEmpty()||!brewing.hasMix(base,reagent))return handsFailure("Hold one native brewing input and its valid reagent in the other hand.");
        int fuel=-1;for(int slot=0;slot<player.getInventory().items.size();slot++)
            if(slot!=player.getInventory().selected&&player.getInventory().getItem(slot).is(net.minecraft.world.item.Items.BLAZE_POWDER)){fuel=slot;break;}
        if(fuel<0)return handsFailure("Keep one additional blaze powder in your inventory to fuel the commission.");
        ItemStack result=brewing.mix(reagent.copyWithCount(1),base.copy());
        if(result.isEmpty()||result.getCount()>result.getMaxStackSize()||ItemStack.matches(result,base))return handsFailure("The native brewing registry did not produce a supported result.");
        int rarity=result.getRarity().ordinal();
        if(specialist.professionalReputation<rarity*15)return handsFailure("This recipe requires a more experienced alchemist.");
        List<CompoundTag> outputs=new ArrayList<>();outputs.add(encode(result,player.server));
        if(reagent.hasCraftingRemainingItem()){ItemStack remainder=reagent.copyWithCount(1).getCraftingRemainingItem();if(!remainder.isEmpty())outputs.add(encode(remainder,player.server));}
        int days=CommerceRules.workDays(specialist.professionalReputation,rarity);long fee=CommerceRules.workFee(nativeValue(result,data),days);
        return new PreparedHands(new Quote(true,"Consumes the real brewing input, reagent and one additional blaze powder.",fee,days),"Brew "+name(result),
                List.of(encode(base.copy(),player.server),encode(reagent.copyWithCount(1),player.server),encode(player.getInventory().getItem(fuel).copyWithCount(1),player.server)),outputs,fuel);
    }
    private static PreparedHands handsFailure(String message){return new PreparedHands(new Quote(false,message,0,0),"",List.of(),List.of(),-1);}
    private static Result commissionHands(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialist,PreparedHands prepared){
        if(!prepared.quote.available())return fail(prepared.quote.message());
        Order order=new Order(UUID.randomUUID(),player.getUUID(),specialist,trim(prepared.title,160),prepared.inputs,prepared.outputs,
                prepared.quote.fee(),prepared.quote.days(),data.getSimulationCycle());
        order.profession=profession(player.server,data.getHunterProfile(specialist));
        if(!PlayerGuildFunds.spend(player,prepared.quote.fee()))return fail("Commission labor costs "+prepared.quote.fee()+" gold.");
        player.getMainHandItem().shrink(1);player.getOffhandItem().shrink(1);
        if(prepared.fuelSlot>=0)player.getInventory().getItem(prepared.fuelSlot).shrink(1);
        state.orders.put(order.id,order);state.changed();data.setDirty();return ok("Materials and labor reserved. Collect the native result after the specialist completes the required work.",order.id);
    }

    /** A funded print order uses the ordinary material, payment and claim escrow.
     * No output is authored until the later work day and current disclosure check. */
    public static Result commissionPublicity(ServerPlayer player,UUID subject,PublicityOrder.Edition edition) {
        if(subject==null||edition==null||!HunterPublicityService.canVisitReporter(player))
            return fail("Visit a local reporter outside combat and protected events.");
        var server=player.getServer();
        var data=SocietyServices.nativeData(server);
        var services=SocietyServices.state(server);
        if(services==null)return fail("Public society records are unavailable.");
        var countries=CountryServer.data(server);
        if(!countries.healthy())return fail("Regional records are unavailable.");
        int country=countries.state().countryAt(player.getX(),player.getZ());
        long cycle=data.getSimulationCycle();
        if(country<0||cycle<0||cycle==Long.MAX_VALUE)return fail("No available local printing work day.");
        if(HunterPublicityService.features(data,services.civic(),country,cycle).stream()
                .noneMatch(feature->feature.subject().equals(subject)))
            return fail("That Hunter is not currently featured in local public records.");
        var material=edition==PublicityOrder.Edition.MAGAZINE?Items.BOOK:Items.PAPER;
        var held=player.getMainHandItem();
        var ink=player.getOffhandItem();
        if(!ItemStack.matches(held,new ItemStack(material))||ink.isEmpty()
                ||!ItemStack.matches(ink.copyWithCount(1),new ItemStack(Items.INK_SAC)))
            return fail("Hold one plain "+(edition==PublicityOrder.Edition.MAGAZINE?"book":"paper")+" and a plain ink sac in the off hand.");
        var reporter=HunterPublicityService.availableReporter(player,data,services,country,cycle);
        if(reporter==null)return fail("Meet an available local reporter with an unused work appointment.");
        var state=services.commerce();
        prune(state);
        if(state.orders.size()>=CommerceState.MAX_ORDERS
                ||activeOrders(state,reporter.hunterId)>=PublicityOrder.MAX_PENDING_PER_REPORTER)
            return fail("The printing commission queue is full.");
        var spec=new PublicityOrder(subject,country,edition);
        var order=new Order(UUID.randomUUID(),player.getUUID(),reporter.hunterId,spec.title(),
                List.of(encode(held.copy(),server),encode(ink.copyWithCount(1),server)),List.of(),
                PublicityOrder.LABOR_GOLD,PublicityOrder.WORK_DAYS,cycle);
        order.profession="REPORTER";
        order.publicity=spec;
        if(PlayerGuildFunds.balance(player)>MAX_WALLET||!PlayerGuildFunds.spend(player,order.fee))
            return fail("Printing labor costs "+order.fee+" gold.");
        held.shrink(1);ink.shrink(1);player.getInventory().setChanged();
        state.orders.put(order.id,order);state.changed();data.setDirty();
        return ok("Print order funded. Collect it through Services after the reporter completes a later society work day.",order.id);
    }

    public static Quote quoteRepair(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialistId) {
        thread(player.server);var provider=data.getHunterProfile(specialistId);
        if(!canWork(player.server,provider)||!canRepair(player.server,provider))return new Quote(false,"Choose an available blacksmith or engineer.",0,0);
        ItemStack item=player.getMainHandItem(),material=player.getOffhandItem();
        if(item.isEmpty()||!item.isDamaged()||item.getCount()!=1||material.isEmpty()||!item.getItem().isValidRepairItem(item,material))
            return new Quote(false,"Hold a damaged item and its native repair material in the other hand.",0,0);
        if(state.orders.size()>=CommerceState.MAX_ORDERS||(activeOrders(state,specialistId)>=3||WorkshopReservations.working(state,specialistId)))return new Quote(false,"Workshop queue full.",0,0);
        return new Quote(true,"Native repair materials are required in addition to labor.",CommerceRules.workFee(nativeValue(item,data),1),1);
    }
    public static Quote quoteManager(MinecraftServer server,HunterSocietySavedData data,UUID specialistId,int days) {
        var provider=data.getHunterProfile(specialistId);if(days<1||days>14||!canWork(server,provider)||!canManage(server,provider))return new Quote(false,"Manager unavailable.",0,0);
        return new Quote(true,"Unused retainer is refundable; payment requires completed work.",managerRate(provider)*days,days);
    }
    public static Quote quoteSecurity(ServerPlayer player,HunterSocietySavedData data,UUID guardId,int days) {
        var guard=data.getHunterProfile(guardId);if(days<1||days>7||!canWork(player.server,guard)||guard.slrGuildId!=null||guard.canonical||nearbyGuard(player,guard)==null)
            return new Quote(false,"Meet an available independent hunter within 16 blocks.",0,0);
        return new Quote(true,"Local escort duty only; unused retainer is refundable.",securityRate(guard)*days,days);
    }
    public static Quote quoteInsurance(int days) {
        return days<1||days>14?new Quote(false,"Choose 1–14 days.",0,0):new Quote(true,"One observed death claim, limited by the real premium pool; premium is nonrefundable.",50L*days,days);
    }
    private static long managerRate(SocietyHunterProfile provider){return Math.max(10,Math.min(1000,Math.max(0,provider.dailySalary)/10));}
    private static long securityRate(SocietyHunterProfile provider){return Math.max(25,Math.min(5000,Math.max(0,provider.dailySalary)));}

    public static Result commissionRepair(ServerPlayer player, HunterSocietySavedData data, CommerceState state, UUID specialistId) {
        thread(player.server); prune(state); SocietyHunterProfile specialist = data.getHunterProfile(specialistId);
        if (!canWork(player.server, specialist) || !canRepair(player.server, specialist)) return fail("Choose an available blacksmith or equipment engineer.");
        if (state.orders.size() >= CommerceState.MAX_ORDERS || (activeOrders(state, specialistId) >= 3||WorkshopReservations.working(state,specialistId))) return fail("This workshop's commission queue is full.");
        ItemStack item = player.getMainHandItem(), material = player.getOffhandItem();
        if (item.isEmpty() || !item.isDamaged() || item.getCount() != 1) return fail("Hold one damaged item in your main hand.");
        if (material.isEmpty() || !item.getItem().isValidRepairItem(item, material)) return fail("Hold the item's native repair material in your off hand.");
        int unit = Math.max(1, item.getMaxDamage() / 4);
        int count = Math.min(material.getCount(), (item.getDamageValue() + unit - 1) / unit);
        ItemStack repaired = item.copy(); repaired.setDamageValue(Math.max(0, item.getDamageValue() - unit * count));
        long fee = CommerceRules.workFee(nativeValue(item, data), 1);
        Order order = new Order(UUID.randomUUID(), player.getUUID(), specialistId, trim("Repair " + name(item),160),
                List.of(encode(item.copy(), player.server), encode(material.copyWithCount(count), player.server)),
                List.of(encode(repaired, player.server)), fee, 1, data.getSimulationCycle());
        order.profession=profession(player.server,specialist);
        if (!PlayerGuildFunds.spend(player, fee)) return fail("Repair labor costs " + fee + " gold.");
        item.shrink(1); material.shrink(count); state.orders.put(order.id, order); state.changed(); data.setDirty();
        return ok("Repair commissioned. Original components are preserved; only damage is repaired with the supplied material.", order.id);
    }

    public static Result hireManager(ServerPlayer player, HunterSocietySavedData data, CommerceState state, UUID specialistId, int days) {
        thread(player.server); prune(state); SocietyHunterProfile specialist = data.getHunterProfile(specialistId);
        if (!canWork(player.server, specialist) || !canManage(player.server, specialist)) return fail("Choose an available Association worker, researcher or civilian manager.");
        if (days < 1 || days > 14 || state.contracts.size() >= CommerceState.MAX_CONTRACTS) return fail("Choose 1–14 society days and leave room for the contract.");
        Owner customer = Owner.player(player.getUUID());
        if (state.contracts.values().stream().anyMatch(c -> c.customer.equals(customer) && c.kind == ContractKind.MANAGER && c.status == ContractStatus.ACTIVE)) return fail("You already have an active manager.");
        long daily = managerRate(specialist); long fee = daily * days;
        long cycle = data.getSimulationCycle();
        Contract contract = new Contract(UUID.randomUUID(), ContractKind.MANAGER, customer, specialistId, cycle, cycle + days, fee, 0, daily);
        if (!PlayerGuildFunds.spend(player, fee)) return fail("The manager contract costs " + fee + " gold.");
        state.contracts.put(contract.id, contract); state.changed(); data.setDirty();
        return ok("Manager hired. While available, they collect your payable proceeds and report completed commissions each society day.", contract.id);
    }

    /** A sponsor funds a finite contract from their actual native wallet. */
    public static Result requestSponsorship(ServerPlayer player, HunterSocietySavedData data, CommerceState state, UUID sponsorId) {
        thread(player.server); prune(state); SocietyHunterProfile sponsor = data.getHunterProfile(sponsorId);
        if (!canWork(player.server, sponsor) || !specialist(player.server, sponsor)) return fail("Choose an available specialist sponsor.");
        var applicant = data.getOrCreatePlayerProfile(player.getUUID()); long cycle = data.getSimulationCycle();
        boolean arenaEligible = com.huntersandgates.tournament.TournamentService.sponsorshipEligible(player.server, player.getUUID());
        if (!arenaEligible && (applicant.publicReputation < 10 || applicant.soloGateClears + applicant.partyGateClears < 1))
            return fail("Sponsors require a recorded gate clear and 10 public reputation, or three verified official arena wins and a title.");
        if (cycle > Long.MAX_VALUE - 14 || state.contracts.size() >= CommerceState.MAX_CONTRACTS || state.contracts.values().stream().anyMatch(c -> c.kind == ContractKind.SPONSORSHIP && Objects.equals(c.specialist, sponsorId) && cycle - c.createdCycle < 14)) return fail("This sponsor already funded a recent campaign.");
        long funding = Math.min(5000, Math.max(0, sponsor.marketGold) / 20);
        if (funding < 100) return fail("This sponsor cannot currently fund a campaign.");
        Contract contract = new Contract(UUID.randomUUID(), ContractKind.SPONSORSHIP, Owner.player(player.getUUID()), sponsorId,
                cycle, cycle + 14, funding, applicant.soloGateClears + applicant.partyGateClears, funding);
        sponsor.marketGold -= funding; state.contracts.put(contract.id, contract); state.changed(); data.setDirty();
        return ok("Sponsorship reserved: " + funding + " gold for your next recorded solo or party gate clear within 14 society days.", contract.id);
    }

    /** An economic guild funds its commercial sponsorship from its existing native organization treasury. */
    public static Result requestGuildSponsorship(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID guildId){
        thread(player.server);prune(state);
        if(!canGuildSponsor(player.server,data,guildId))return fail("This native guild business is not currently funding sponsorships.");
        var applicant=data.getOrCreatePlayerProfile(player.getUUID());long cycle=data.getSimulationCycle();
        boolean arenaEligible=com.huntersandgates.tournament.TournamentService.sponsorshipEligible(player.server,player.getUUID());
        if(!arenaEligible&&(applicant.publicReputation<20||applicant.soloGateClears+applicant.partyGateClears<1))
            return fail("Guild business sponsors require a recorded gate clear and 20 public reputation, or three verified official arena wins and a title.");
        if(cycle>Long.MAX_VALUE-14||state.contracts.size()>=CommerceState.MAX_CONTRACTS
                ||state.contracts.values().stream().anyMatch(c->c.kind==ContractKind.SPONSORSHIP&&guildId.equals(c.sponsorGuild)&&cycle-c.createdCycle<14))
            return fail("This guild business has already funded a recent campaign.");
        var guild=GuildSavedData.get(player.server.overworld()).getGuild(guildId);
        long funding=Math.min(5000,GuildTreasuryManager.balance(guild,data)/100);
        if(!GuildOrganizationService.permitsDiscretionarySpending(player.server,data,guild,funding))
            return fail("This guild is preserving its native payroll during financial recovery.");
        Contract contract=new Contract(UUID.randomUUID(),ContractKind.SPONSORSHIP,Owner.player(player.getUUID()),null,cycle,cycle+14,
                funding,applicant.soloGateClears+applicant.partyGateClears,funding);contract.sponsorGuild=guildId;
        if(!GuildTreasuryManager.spend(guild,funding,data,GuildTreasuryManager.FlowKind.OPERATIONS))return fail("The native organization treasury cannot fund this campaign.");
        state.contracts.put(contract.id,contract);state.changed();data.setDirty();
        return ok(guild.name+" reserved "+funding+" gold from its native business treasury for your next recorded gate clear within 14 days.",contract.id);
    }
    public static boolean canGuildSponsor(MinecraftServer server,HunterSocietySavedData data,UUID guildId){
        var guild=GuildSavedData.get(server.overworld()).getGuild(guildId);var profile=data.getProfile(guildId);
        return guild!=null&&profile!=null&&!GuildTreasuryManager.isPlayerOwned(guildId,data)
                &&(profile.strategy==com.nexshey.huntersociety.data.GuildStrategy.ECONOMIC||profile.strategy==com.nexshey.huntersociety.data.GuildStrategy.COMPETITIVE)
                &&GuildOrganizationService.leaderId(server,guildId)!=null&&GuildTreasuryManager.balance(guild,data)>=10_000
                &&GuildOrganizationService.permitsDiscretionarySpending(server,data,guild,Math.min(5000,GuildTreasuryManager.balance(guild,data)/100));
    }

    /** Only existing premium money can fund one documented claim; insurance never creates gold. */
    public static Result buyInsurance(ServerPlayer player, HunterSocietySavedData data, CommerceState state, int days) {
        thread(player.server); prune(state); Owner customer = Owner.player(player.getUUID());
        if (days < 1 || days > 14 || state.contracts.size() >= CommerceState.MAX_CONTRACTS) return fail("Choose 1–14 society days.");
        if (state.contracts.values().stream().anyMatch(c -> c.kind == ContractKind.INSURANCE && c.customer.equals(customer) && c.status == ContractStatus.ACTIVE)) return fail("You already have active insurance.");
        long premium = 50L * days;
        if (state.insuranceReserve > CommerceState.MAX_PRICE - premium) return fail("The insurer is not accepting more premiums.");
        long cycle=data.getSimulationCycle(); Contract contract=new Contract(UUID.randomUUID(),ContractKind.INSURANCE,customer,null,cycle,cycle+days,0,0,premium*3);
        if (!PlayerGuildFunds.spend(player,premium)) return fail("The premium is " + premium + " gold.");
        state.insuranceReserve += premium; state.contracts.put(contract.id,contract); state.changed(); data.setDirty();
        return ok("Insurance active. One actual death pays up to " + contract.rate + " gold from the available premium pool; uncovered funds are never created.",contract.id);
    }

    /** Hiring never materializes a remote NPC or requires a guild: meet the existing hunter. */
    public static Result hireSecurity(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID guardId,int days) {
        thread(player.server); prune(state); SocietyHunterProfile guard=data.getHunterProfile(guardId);
        HunterEntity entity=nearbyGuard(player,guard);
        if (!canWork(player.server,guard) || guard.slrGuildId!=null || guard.canonical || entity==null || entity.getTarget()!=null)
            return fail("Meet an available independent hunter within 16 blocks to hire local security.");
        if (days<1||days>7||state.contracts.size()>=CommerceState.MAX_CONTRACTS) return fail("Choose 1–7 society days.");
        if (HunterCombatRelationManager.isHunterAggressiveToPlayer(player,entity)) return fail("This hunter will not accept a contract while hostile to you.");
        if (state.contracts.values().stream().anyMatch(c->c.kind==ContractKind.SECURITY&&c.status==ContractStatus.ACTIVE
                &&(Objects.equals(c.specialist,guardId)||c.customer.equals(Owner.player(player.getUUID()))))) return fail("The hunter or customer already has a security contract.");
        long rate=securityRate(guard); long fee=rate*days;
        long cycle=data.getSimulationCycle(); Contract contract=new Contract(UUID.randomUUID(),ContractKind.SECURITY,Owner.player(player.getUUID()),guardId,cycle,cycle+days,fee,0,rate);
        if (!PlayerGuildFunds.spend(player,fee)) return fail("The security retainer is "+fee+" gold.");
        guard.setOperationalState(HunterOperationalState.SUPPORTING); state.contracts.put(contract.id,contract); state.changed(); data.setDirty();
        return ok("Local security hired. Your guard follows through loaded terrain, protects against attacking monsters and earns pay only for observed duty. They do not teleport or cross gates.",contract.id);
    }

    public static Result cancelContract(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID id) {
        thread(player.server); Contract contract=state.contracts.get(id);
        if (contract==null||!contract.customer.equals(Owner.player(player.getUUID()))||contract.status!=ContractStatus.ACTIVE)
            return fail("That active contract does not belong to you.");
        if (contract.kind==ContractKind.SPONSORSHIP) return fail("Sponsorship reserves return to the sponsor automatically when the campaign expires.");
        if (state.payments.size()>=CommerceState.MAX_PAYMENTS-2) return fail("Collect existing payments first.");
        if (contract.escrow>0) payment(state,contract.customer,contract.escrow,"Unused service retainer");
        contract.escrow=0; contract.status=ContractStatus.EXPIRED;
        if (contract.kind==ContractKind.SECURITY) releaseGuard(player.server,data,contract);
        state.changed();data.setDirty();return ok("Contract ended. Any unused retainer is ready to collect; insurance premiums are not refundable.",id);
    }

    /** Called by the real death event, never by a client claim packet. */
    public static void recordDeath(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        var services=SocietyServices.state(level.getServer()); if(services==null)return;
        var data=HunterSocietySavedData.get(level.getServer().overworld()); var state=services.commerce();
        Owner victim=null;
        if(entity instanceof ServerPlayer player) victim=Owner.player(player.getUUID());
        else if(entity instanceof HunterEntity hunter) {
            var profile=HunterPresenceManager.profileFor(data,hunter);
            OwnedArmor.detach(hunter,true);
            captureOwnedEquipment(hunter,false);
            Lot detached=null;
            if(hunter.getPersistentData().hasUUID(OWNED_VIEW)) {
                detached=state.lots.get(hunter.getPersistentData().getUUID(OWNED_VIEW));
                // Escrow retains the original estate item. Remove the physical view
                // before vanilla/native equipment drops can create another copy.
                hunter.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);hunter.getPersistentData().remove(OWNED_VIEW);
            } else if(profile!=null&&hunter.getMainHandItem().isEmpty()) {
                Lot sheathed=equippedLot(state,Owner.hunter(profile.hunterId),null);
                if(sheathed!=null){
                    var original=decode(sheathed.stack,level.getServer());
                    if(!original.isEmpty()&&BuiltInRegistries.ITEM.getKey(original.getItem()).toString().equals(profile.mainWeaponId))
                        detached=sheathed;
                }
            }
            if(profile!=null){
                victim=Owner.hunter(profile.hunterId);
                if(detached!=null&&detached.status==LotStatus.STORED&&detached.equipped&&detached.owner.equals(victim)){
                    detached.equipped=false;profile.mainWeaponId="";
                    hunter.getPersistentData().remove(com.nexshey.huntersociety.equipment.HunterEquipmentManager.TAG_WEAPON_MAIN);
                    state.changed();data.setDirty();
                }
            }
        }
        if(victim==null)return;long cycle=data.getSimulationCycle();
        for(Contract contract:state.contracts.values()) if(contract.kind==ContractKind.INSURANCE&&contract.status==ContractStatus.ACTIVE
                &&contract.customer.equals(victim)&&cycle>=contract.createdCycle&&cycle<contract.endsCycle&&!contract.claimObserved){
            contract.claimObserved=true;state.changed();data.setDirty();
        }
    }

    /** Optional civic broker path. The lot must already exist and actually belong to its seller. */
    public static Result purchasePrivateLot(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                             UUID buyer,UUID seller,UUID lotId,long amount) {
        thread(server);Lot lot=state.lots.get(lotId);
        var sellingHunter=data.getHunterProfile(seller);
        if(sellingHunter==null||sellingHunter.status!=HunterLifeStatus.ACTIVE
                ||lot==null||lot.dutyArmament||lot.dungeonMaterialSource!=null||!lot.pressShop.isEmpty()||lot.status!=LotStatus.STORED||lot.equipped||!lot.accessorySlot.isEmpty()
                ||state.activatingArtifacts.contains(seller)||!lot.owner.equals(Owner.hunter(seller))||buyer.equals(seller))
            return fail("This private lot is not available from that seller.");
        int buyerCountry=RegionalFreightService.residence(server,Owner.hunter(buyer));
        int sellerCountry=RegionalFreightService.residence(server,Owner.hunter(seller));
        if(buyerCountry>=0&&sellerCountry>=0&&buyerCountry!=sellerCountry
                ||lot.stockCountry>=0&&(buyerCountry!=lot.stockCountry||sellerCountry!=lot.stockCountry))
            return fail("A local private purchase requires both Hunters and the actual stock in the same region.");
        ItemStack item=decode(lot.stack,server); if(item.isEmpty())return fail("The lot's native item is unavailable.");
        long appraisal=regionalMarketValue(server,data,state,lot.owner,item,data.getSimulationCycle());
        if(appraisal<=0||amount<Math.max(1,appraisal/2)||amount>CommerceState.MAX_PRICE||state.payments.size()>=CommerceState.MAX_PAYMENTS-2)
            return fail("The private sale does not meet its reserve or payment capacity.");
        if(!spend(server,data,Owner.hunter(buyer),amount))return fail("The buyer cannot fund the private purchase.");
        payment(state,lot.owner,amount,"Private lot sale");lot.owner=Owner.hunter(buyer);
        lot.stockCountry=buyerCountry;
        lot.ownedSinceCycle=Math.max(lot.ownedSinceCycle,data.getSimulationCycle());lot.lastActionCycle=-1;
        SocietyHunterProfile buyerProfile=data.getHunterProfile(buyer),sellerProfile=data.getHunterProfile(seller);
        if(buyerProfile!=null)buyerProfile.marketPurchases++;if(sellerProfile!=null)sellerProfile.marketSales++;
        state.changed();data.setDirty();
        recordCompletedTrade(server,data,Owner.hunter(seller),Owner.hunter(buyer));
        return ok("The original item and real payment changed owners.",lotId);
    }

    /** Bounded native-cycle decisions; no wall-clock catch-up, chunk loading or second salary/XP owner. */
    public static void advance(MinecraftServer server, HunterSocietySavedData data, CommerceState state, long cycle, int budget) {
        thread(server); if (cycle < 0 || budget <= 0) return;
        long before = state.changes(); long deadline = System.nanoTime() + 1_000_000L;
        int limit = Math.min(32, budget);
        if (state.hunterCursor >= state.pendingHunters.size() && cycle > state.pendingCycle) {
            state.pendingHunters.clear();
            data.allHunterProfiles().stream().map(p -> p.hunterId).filter(Objects::nonNull).sorted()
                    .limit(CommerceState.MAX_ACTORS).forEach(state.pendingHunters::add);
            state.hunterCursor = 0; state.pendingCycle = cycle; state.changed();
        }
        List<Lot> lots = List.copyOf(state.lots.values()); List<Order> orders = List.copyOf(state.orders.values());
        List<Contract> contracts = List.copyOf(state.contracts.values());
        var market=RegionalAuctionMarket.capture(server,state,cycle);
        for (int work = 0; work < limit && (work == 0 || System.nanoTime() < deadline); work++) {
            if (!lots.isEmpty()) {
                Lot lot = lots.get(state.lotCursor++ % lots.size());
                if (state.lotCursor >= lots.size()) state.lotCursor = 0;
                if (lot.status == LotStatus.AUCTION && cycle >= lot.endsCycle) settle(server, data, state, lot, cycle);
                else if(lot.status==LotStatus.FIXED_PRICE&&cycle>=lot.endsCycle){
                    // Expiry never takes a fee or needs available payment capacity.
                    lot.status=LotStatus.STORED;lot.lastActionCycle=-1;state.changed();
                }
                else if(lot.status==LotStatus.IN_TRANSIT)RegionalFreightService.advance(server,state,lot,cycle);
                else if(lot.status==LotStatus.REFINING&&lot.refining!=null)NpcRefining.advance(server,data,state,lot,cycle);
                else if (lot.owner.kind() == Kind.HUNTER && lot.status == LotStatus.STORED && lot.lastActionCycle < cycle) maintainOwnedLot(server, data, state, lot, cycle,market);
                else if(lot.owner.kind()==Kind.GUILD&&lot.status==LotStatus.STORED&&lot.lastActionCycle<cycle)
                    maintainGuildMaterial(server,data,state,lot,cycle);
            }
            if (!orders.isEmpty()) {
                Order order = orders.get(state.orderCursor++ % orders.size()); if (state.orderCursor >= orders.size()) state.orderCursor = 0;
                workOrder(server, data, state, order, cycle);
            }
            if (!contracts.isEmpty()) {
                Contract contract = contracts.get(state.contractCursor++ % contracts.size()); if (state.contractCursor >= contracts.size()) state.contractCursor = 0;
                workContract(server, data, state, contract, cycle);
            }
            GuildOrganizationService.advanceOne(server,data,state,cycle);
            if (state.hunterCursor < state.pendingHunters.size()) {
                SocietyHunterProfile hunter = data.getHunterProfile(state.pendingHunters.get(state.hunterCursor++));
                if (hunter != null) {
                    boolean supplied=state.pendingCycle==data.getSimulationCycle()
                        &&NpcWorkshopSupply.tryPurchase(server,data,state,hunter,market,state.pendingCycle);
                    long beforeWork=state.changes();
                    if(!supplied){
                        if(profession(server,hunter).equals("BLACKSMITH")){
                            if(state.pendingCycle==data.getSimulationCycle()){
                                long smithBefore=state.changes();
                                autonomousBlacksmith(server,data,state,hunter,state.pendingCycle);
                                if(state.changes()==smithBefore)autonomousBid(server,data,state,hunter,state.pendingCycle,market);
                            }
                        }else autonomousBid(server,data,state,hunter,state.pendingCycle,market);
                    }
                    if(!supplied&&state.changes()==beforeWork&&state.pendingCycle==cycle)
                        CityPressService.produce(server,data,state,hunter,cycle);
                }
                state.changed();
            }
        }
        // Delivery is idempotent and stays pending when an account or registry is unavailable.
        int paid = 0;
        for (Payment payment : List.copyOf(state.payments.values())) {
            if (paid++ >= limit) break;
            if (payment.owner.kind() != Kind.PLAYER && deliver(server, data, payment)) { state.payments.remove(payment.id); state.changed(); }
        }
        if (state.changes() != before) data.setDirty();
    }

    private static ItemStack listingStack(Lot lot,MinecraftServer server){
        try{return decode(lot.stack,server);}catch(RuntimeException unavailable){return ItemStack.EMPTY;}
    }
    private static List<String> listingDetails(ItemStack original){
        return com.huntersandgates.equipment.EquipmentMarketPreview.details(original);
    }
    /** An icon/condition projection only; never transmit exact components, inventory contents or a private lot. */
    public static com.huntersandgates.society.network.SocietyView.ItemPreview previewItem(ItemStack stack){
        if(stack==null||stack.isEmpty())return null;
        try {
            return new com.huntersandgates.society.network.SocietyView.ItemPreview(
                    BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),stack.getCount(),
                    stack.getDamageValue(),stack.getMaxDamage());
        }catch(IllegalArgumentException invalid){return null;}
    }
    /** Extend the basic projection with native, bounded, visible equipment tooltip information. */
    public static com.huntersandgates.society.network.SocietyView.ItemPreview previewItem(ItemStack stack,net.minecraft.core.HolderLookup.Provider registries){
        var basic=previewItem(stack);
        return basic==null?null:new com.huntersandgates.society.network.SocietyView.ItemPreview(
                basic.itemId(),basic.count(),basic.damage(),basic.maxDamage(),PublicItemMetadata.from(stack,registries));
    }
    /** Only invoked for an already authorized, paginated record; recheck visibility against the live lot. */
    public static com.huntersandgates.society.network.SocietyView.ItemPreview previewLot(ServerPlayer viewer,CommerceState state,UUID id){
        Lot lot=state.lots.get(id);
        if(lot==null||!(lot.status==LotStatus.AUCTION||lot.status==LotStatus.FIXED_PRICE
                ||lot.status==LotStatus.STORED&&lot.owner.equals(Owner.player(viewer.getUUID()))))return null;
        try {return previewItem(decode(lot.stack,viewer.server),viewer.registryAccess());}
        catch(RuntimeException invalid){return null;}
    }
    public static Snapshot snapshot(ServerPlayer player, HunterSocietySavedData data, CommerceState state) {
        Owner viewer = Owner.player(player.getUUID()); long cycle = data.getSimulationCycle();
        List<AuctionView> auctions = new ArrayList<>(); List<LotView> lots = new ArrayList<>(); List<OrderView> orders = new ArrayList<>();
        for (Lot lot : state.lots.values()) {
            if (lot.status == LotStatus.AUCTION) auctions.add(new AuctionView(lot.id, lot.title, "AUCTION", lot.bid, lot.reserve, lot.endsCycle,
                    lot.owner.equals(viewer), !lot.owner.equals(viewer) && cycle >= lot.openedCycle && cycle < lot.endsCycle,
                    listingDetails(listingStack(lot,player.server))));
            else if(lot.status==LotStatus.FIXED_PRICE){
                // Expose the existing original escrow lot, not another shop
                // inventory. Missing registry data is retained but not sold.
                ItemStack original=listingStack(lot,player.server);
                boolean eligible=!original.isEmpty()&&listingEligible(original,true)&&marketValue(original,data)>0
                    &&!lot.uniqueAegis&&!lot.equipped&&lot.bidder==null&&lot.bid==0&&lot.bids==0;
                String title=trim(lot.title,145)+(original.isEmpty()?" (unavailable)":" ×"+original.getCount());
                auctions.add(new AuctionView(lot.id,title,"FIXED_PRICE",0,lot.reserve,lot.endsCycle,
                    lot.owner.equals(viewer),eligible&&!lot.owner.equals(viewer)&&cycle>=lot.openedCycle&&cycle<lot.endsCycle,listingDetails(original)));
            }
            if (lot.owner.equals(viewer) && lot.status != LotStatus.CLAIMED) lots.add(new LotView(lot.id, lot.title, lot.status.name(), lot.status == LotStatus.STORED, lot.equipped));
        }
        for (Order order : state.orders.values()) if (order.player.equals(player.getUUID()) && order.status != OrderStatus.CLAIMED)
            orders.add(new OrderView(order.id, order.description, order.status.name(), order.completedWork, order.requiredWork,
                    order.status == OrderStatus.READY || order.status == OrderStatus.CANCELLED));
        List<SpecialistView> specialists = data.allHunterProfiles().stream().filter(p -> canWork(player.server, p))
                .filter(p -> specialist(player.server,p) || canManage(player.server,p) || (p.slrGuildId==null&&!p.canonical&&nearbyGuard(player,p)!=null))
                .sorted(Comparator.comparing((SocietyHunterProfile p)->profession(player.server,p)).thenComparing(CommerceService::safeName).thenComparing(p->p.hunterId))
                .limit(CommerceState.MAX_ACTORS).map(p -> new SpecialistView(p.hunterId, safeName(p), profession(player.server,p), canRepair(player.server,p),
                        specialist(player.server,p), canManage(player.server,p), specialist(player.server,p),p.slrGuildId==null&&!p.canonical&&nearbyGuard(player,p)!=null)).toList();
        List<String> contracts = state.contracts.values().stream().filter(c -> c.customer.equals(viewer))
                .map(c -> c.kind + " · " + c.status + " · ends day " + c.endsCycle).limit(CommerceState.MAX_CONTRACTS).toList();
        long pending = state.payments.values().stream().filter(p -> p.owner.equals(viewer)).mapToLong(p -> p.amount).sum();
        List<ContractView> contractRows=state.contracts.values().stream().filter(c->c.customer.equals(viewer)).limit(CommerceState.MAX_CONTRACTS)
                .map(c->new ContractView(c.id,c.kind.name(),c.status.name(),c.endsCycle,c.escrow,c.status==ContractStatus.ACTIVE&&c.kind!=ContractKind.SPONSORSHIP)).toList();
        return new Snapshot(List.copyOf(auctions), List.copyOf(lots), List.copyOf(orders), specialists, contracts, pending, state.pendingActors(),contractRows);
    }

    /** Call after native equipment ticks. Never overwrite wear, charges or components on a live owned view. */
    public static void applyOwnedEquipment(Entity entity) {
        if (!(entity instanceof HunterEntity hunter) || !(entity.level() instanceof ServerLevel level)
                || !HunterPresenceManager.isSocietyCombatant(hunter)) return;
        var services = SocietyServices.state(level.getServer()); if (services == null) return;
        var data = HunterSocietySavedData.get(level.getServer().overworld());
        SocietyHunterProfile profile = HunterPresenceManager.profileFor(data, hunter);
        if (profile == null || profile.status == HunterLifeStatus.DEAD) return;
        OwnedArmor.captureAll(hunter);
        if(hunter.getPersistentData().hasUUID(OWNED_VIEW)) { captureOwnedEquipment(hunter,false); return; }
        for (Lot lot : services.commerce().lots.values()) {
            if (!lot.equipped || !lot.armorSlot.isEmpty() || lot.status != LotStatus.STORED || !lot.owner.equals(Owner.hunter(profile.hunterId))) continue;
            ItemStack exact = decode(lot.stack, level.getServer());
            if (exact.isEmpty() || !BuiltInRegistries.ITEM.getKey(exact.getItem()).toString().equals(profile.mainWeaponId)) continue;
            ItemStack hand = hunter.getMainHandItem();
            if (!hand.isEmpty() && hand.is(exact.getItem())) {
                hunter.setItemSlot(EquipmentSlot.MAINHAND, exact.copy());hunter.getPersistentData().putUUID(OWNED_VIEW,lot.id);
                hunter.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
            }
            return;
        }
    }

    /** Native equipIfDifferent hook: reconstruction uses the original lot, not a default stack of its item ID. */
    public static boolean equipOwned(HunterEntity hunter,EquipmentSlot slot,String itemId) {
        if(com.huntersandgates.equipment.NpcArmorPreference.supportedSlot(slot))
            return OwnedArmor.interceptNative(hunter,slot);
        if(slot!=EquipmentSlot.MAINHAND||!(hunter.level() instanceof ServerLevel level)||!HunterPresenceManager.isSocietyCombatant(hunter))return false;
        var services=SocietyServices.state(level.getServer());if(services==null)return false;
        var data=HunterSocietySavedData.get(level.getServer().overworld());var profile=HunterPresenceManager.profileFor(data,hunter);
        if(profile==null)return false;
        if(hunter.getPersistentData().hasUUID(OWNED_VIEW)) {
            UUID view=hunter.getPersistentData().getUUID(OWNED_VIEW);Lot owned=services.commerce().lots.get(view);
            captureOwnedEquipment(hunter,false);
            // A worn-out/lost view is consumed; do not let this same native draw recreate it.
            if(owned!=null&&owned.status==LotStatus.CLAIMED)return true;
            if(owned!=null&&owned.status==LotStatus.STORED){
                ItemStack current=decode(owned.stack,level.getServer());
                if(!current.isEmpty()&&!BuiltInRegistries.ITEM.getKey(current.getItem()).toString().equals(itemId)){
                    // A native loadout replacement stores this intact item; it is not a disarm or break.
                    captureOwnedEquipment(hunter,true);owned.equipped=false;services.commerce().changed();data.setDirty();
                }
            }
        }
        for(Lot lot:services.commerce().lots.values()) {
            if(!lot.equipped||!lot.armorSlot.isEmpty()||lot.status!=LotStatus.STORED||!lot.owner.equals(Owner.hunter(profile.hunterId)))continue;
            ItemStack exact=decode(lot.stack,level.getServer());
            if(exact.isEmpty()||!BuiltInRegistries.ITEM.getKey(exact.getItem()).toString().equals(itemId))return false;
            if(!hunter.getPersistentData().hasUUID(OWNED_VIEW))hunter.setItemSlot(EquipmentSlot.MAINHAND,exact.copy());
            hunter.getPersistentData().putUUID(OWNED_VIEW,lot.id);hunter.setDropChance(EquipmentSlot.MAINHAND,0.0F);return true;
        }
        return false;
    }

    /** Before native sheathing/discarding, capture the genuine mutable item and detach only its visual representation. */
    public static void captureOwnedEquipment(HunterEntity hunter,boolean nativeSheathing) {
        if(!(hunter.level() instanceof ServerLevel level)||!hunter.getPersistentData().hasUUID(OWNED_VIEW))return;
        var services=SocietyServices.state(level.getServer());if(services==null)return;
        var data=HunterSocietySavedData.get(level.getServer().overworld());var profile=HunterPresenceManager.profileFor(data,hunter);
        Lot lot=services.commerce().lots.get(hunter.getPersistentData().getUUID(OWNED_VIEW));
        if(profile==null||lot==null||!lot.equipped||lot.status!=LotStatus.STORED||!lot.owner.equals(Owner.hunter(profile.hunterId))) {
            // A stale marked copy after transfer must not remain a second
            // physical item. Leave unrelated replacement items alone.
            if(lot!=null&&!lot.stack.isEmpty()){
                var original=decode(lot.stack,level.getServer());
                if(!original.isEmpty()&&hunter.getMainHandItem().is(original.getItem()))
                    hunter.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            }
            hunter.getPersistentData().remove(OWNED_VIEW);return;
        }
        ItemStack actual=hunter.getMainHandItem(),original=decode(lot.stack,level.getServer());
        if(!actual.isEmpty()&&!original.isEmpty()&&actual.is(original.getItem())) {
            CompoundTag current=encode(actual,level.getServer());
            if(!lot.stack.equals(current)){lot.stack=current;services.commerce().changed();data.setDirty();}
        } else {
            // Broken, consumed or disarmed items cannot be reclaimed from storage.
            // This hook is at clearHands HEAD: an already missing item was lost before native sheathing.
            lot.stack=new CompoundTag();lot.equipped=false;lot.status=LotStatus.CLAIMED;
            profile.mainWeaponId="";hunter.getPersistentData().remove(com.nexshey.huntersociety.equipment.HunterEquipmentManager.TAG_WEAPON_MAIN);
            hunter.getPersistentData().remove(OWNED_VIEW);services.commerce().changed();data.setDirty();
        }
        if(nativeSheathing)hunter.getPersistentData().remove(OWNED_VIEW);
    }

    /** Called after the native entity tick; native combat remains responsible for attacks and resource costs. */
    public static void entityTick(Entity entity) {
        applyOwnedEquipment(entity);
        if(!(entity instanceof HunterEntity hunter)||!(entity.level() instanceof ServerLevel level)||hunter.tickCount%20!=0
                ||!HunterPresenceManager.isSocietyCombatant(hunter))return;
        var services=SocietyServices.state(level.getServer());if(services==null)return;
        var data=HunterSocietySavedData.get(level.getServer().overworld());var profile=HunterPresenceManager.profileFor(data,hunter);
        if(profile==null)return;
        NpcArtifactUse.tick(hunter);
        for(Contract contract:services.commerce().contracts.values()) {
            if(contract.kind!=ContractKind.SECURITY||contract.status!=ContractStatus.ACTIVE||!profile.hunterId.equals(contract.specialist))continue;
            if(profile.status!=HunterLifeStatus.ACTIVE||profile.injuryDaysRemaining>0)return;
            ServerPlayer customer=loadedPlayer(level.getServer(),contract.customer.id());
            if(customer==null||customer.level()!=level||!customer.isAlive()||hunter.distanceToSqr(customer)>48*48)return;
            if(HunterCombatRelationManager.isHunterAggressiveToPlayer(customer,hunter))return;
            if(profile.operationalState!=HunterOperationalState.SUPPORTING&&profile.operationalState!=HunterOperationalState.IDLE)return;
            profile.setOperationalState(HunterOperationalState.SUPPORTING);
            if(!HunterCombatRelationManager.isGameplayAlly(customer,hunter))return;
            if(hunter.getTarget()==null||!hunter.getTarget().isAlive()) {
                var threats=level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,customer.getBoundingBox().inflate(12),
                        mob->mob instanceof net.minecraft.world.entity.monster.Enemy&&mob.isAlive()&&mob.getTarget()==customer&&hunter.hasLineOfSight(mob));
                if(!threats.isEmpty())hunter.setTarget(threats.getFirst());
                else if(hunter.distanceToSqr(customer)>5*5)hunter.getNavigation().moveTo(customer,1.0);
            }
            contract.checkpoint=Math.min(10_000,contract.checkpoint+20);services.commerce().changed();data.setDirty();return;
        }
    }

    /** Mixin availability guard; does not resolve optional native classes on a client. */
    public static boolean securityReserved(UUID hunterId) {
        var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if(server==null||!server.isSameThread())return false;
        var services=SocietyServices.state(server);if(services==null)return false;
        return services.commerce().contracts.values().stream().anyMatch(c->c.kind==ContractKind.SECURITY&&c.status==ContractStatus.ACTIVE&&hunterId.equals(c.specialist));
    }

    /** The native ally resolver calls this only after its own hostile/combat checks. */
    public static boolean isPaidGuard(ServerPlayer customer,HunterEntity hunter){
        if(customer.server==null||!customer.server.isSameThread()||!hunter.isAlive()||!customer.isAlive())return false;
        var services=SocietyServices.state(customer.server);if(services==null)return false;
        var data=HunterSocietySavedData.get(customer.server.overworld());var profile=HunterPresenceManager.profileFor(data,hunter);
        if(profile==null||profile.status==HunterLifeStatus.DEAD||profile.status==HunterLifeStatus.RETIRED)return false;
        return services.commerce().contracts.values().stream().anyMatch(c->c.kind==ContractKind.SECURITY&&c.status==ContractStatus.ACTIVE
                &&c.customer.equals(Owner.player(customer.getUUID()))&&profile.hunterId.equals(c.specialist)&&c.endsCycle>=data.getSimulationCycle());
    }

    static Result placeBid(MinecraftServer server, HunterSocietySavedData data, CommerceState state,
                           Lot lot, Owner bidder, long amount, long cycle) {
        return placeBid(server,data,state,lot,bidder,amount,cycle,null);
    }
    private static Result placeBid(MinecraftServer server, HunterSocietySavedData data, CommerceState state,
                           Lot lot, Owner bidder, long amount, long cycle,ServerPlayer presentPlayer) {
        if (lot.status != LotStatus.AUCTION || cycle >= lot.endsCycle) return fail("This auction has closed.");
        if (lot.owner.equals(bidder)) return fail("The seller cannot bid on their own lot.");
        var item=decode(lot.stack,server);
        if(lot.uniqueAegis){
            if(!NpcAegisEscrow.authentic(server,data,state,lot)||!NpcAegisEscrow.identity(server,data,bidder))
                return fail("Unique lot or recipient identity cannot be authenticated.");
        }else if(item.isEmpty()||EquipmentMarketValue.profile(item).isPresent()&&marketValue(item,data)<=0)
            return fail("The lot has no valid ordinary market appraisal.");
        if(lot.dungeonMaterialSource!=null&&bidder.kind()!=Kind.PLAYER
                &&!eligibleIndustrialBid(server,data,state,lot,bidder,amount,cycle))
            return fail("Only an eligible specialist with a matching native recipe and budget can buy this material.");
        long required = CommerceRules.nextBid(lot.reserve, lot.bid);
        if (required < 0 || amount < required || amount > CommerceState.MAX_PRICE) return fail("The next bid must be at least " + (required < 0 ? "the market limit" : required) + " gold.");
        if (lot.bids >= 1_000_000 || state.payments.size() >= CommerceState.MAX_PAYMENTS - 2) return fail("The auction needs to settle existing payments first.");
        var freightCheck=RegionalFreightService.checkBid(server,lot,bidder);
        if(!freightCheck.allowed())return fail("No lawful regional freight route is available for this purchase.");
        if(bidder.kind()==Kind.CIVILIAN||bidder.kind()==Kind.HUNTER&&lot.dutyArmament){
            if(!DutyArmamentService.eligibleBid(server,data,state,lot,bidder,amount,cycle))
                return fail("The duty worker cannot acquire this original equipment.");
        }
        if(bidder.kind()==Kind.HUNTER){
            var print=PrintedCollectible.read(decode(lot.stack,server));
            if(print!=null&&!eligibleCollectorBid(server,data,state,lot,bidder,print,amount,cycle))
                return fail("This collector cannot fund or accept that souvenir.");
        }
        long debit = bidder.equals(lot.bidder) ? amount - lot.bid : amount;
        boolean funded=presentPlayer!=null&&bidder.equals(Owner.player(presentPlayer.getUUID()))
                ? PlayerGuildFunds.balance(presentPlayer)<=MAX_WALLET&&PlayerGuildFunds.spend(presentPlayer,debit):spend(server,data,bidder,debit);
        if (!funded) return fail("Insufficient available native funds for that bid.");
        if (lot.bidder != null && !bidder.equals(lot.bidder)) payment(state, lot.bidder, lot.bid, "Auction outbid refund");
        lot.bidder = bidder; lot.bid = amount; lot.bids++; lot.regionalBid=freightCheck.regional();state.changed(); data.setDirty();
        return ok("Bid funded and held in escrow.", lot.id);
    }

    private static void settle(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Lot lot,long cycle) {
        if (lot.status != LotStatus.AUCTION || state.payments.size() >= CommerceState.MAX_PAYMENTS - 2) return;
        if(lot.uniqueAegis&&!NpcAegisEscrow.authentic(server,data,state,lot))return;
        Owner settledSeller=lot.bidder==null?null:lot.owner;
        Owner settledBuyer=lot.bidder;
        if (lot.bidder != null) {
            Owner sellerOwner=lot.owner;long paid=lot.bid;
            if(lot.uniqueAegis&&!NpcAegisEscrow.rotateLot(server,data,state,lot,lot.bidder))return;
            lot.owner=lot.bidder;
            if(lot.uniqueAegis)lot.uniqueLastPaid=paid;
            payment(state,sellerOwner,paid,"Auction sale: "+trim(lot.title,72));
            if(sellerOwner.kind()==Kind.HUNTER){var seller=data.getHunterProfile(sellerOwner.id());if(seller!=null)seller.marketSales++;}
            else if(sellerOwner.kind()==Kind.PLAYER){var seller=data.getOrCreatePlayerProfile(sellerOwner.id());seller.marketSales++;seller.marketEarnings=cappedAdd(seller.marketEarnings,paid);}
            lot.ownedSinceCycle=Math.max(lot.ownedSinceCycle,cycle);
            if (lot.owner.kind() == Kind.HUNTER) { var buyer = data.getHunterProfile(lot.owner.id()); if (buyer != null) buyer.marketPurchases++; }
            lot.bidder = null; lot.bid = 0;
            RegionalFreightService.receive(server,lot,lot.regionalBid,cycle);
        }else{
            lot.status=LotStatus.STORED;lot.lastActionCycle=-1;
        }
        // For collectibles the closed day records actual settlement, not an old
        // scheduled date from before a queue backlog. No new saved clock required.
        if(lot.dungeonMaterialSource!=null||PrintedCollectible.read(decode(lot.stack,server))!=null)
            lot.endsCycle=Math.max(lot.endsCycle,cycle);
        state.changed();data.setDirty();
        if(settledSeller!=null)recordCompletedTrade(server,data,settledSeller,settledBuyer);
    }

    /** Observe only committed existing settlements; quotation and unpaid offers are never history. */
    private static void recordCompletedTrade(MinecraftServer server,HunterSocietySavedData data,Owner seller,Owner buyer){
        com.huntersandgates.history.NativeChronicleRuntime.observeMarketSale(server,data,seller.id(),data.getSimulationCycle());
        if(seller.kind()==Kind.HUNTER&&buyer.kind()==Kind.HUNTER)
            com.huntersandgates.history.NativeGuildPolitics.trade(server,data,seller.id(),buyer.id(),data.getSimulationCycle());
    }

    static boolean eligibleCollectorBid(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
            Lot target,Owner buyer,CollectorMarketPolicy.Print print,long amount,long cycle){
        var hunter=data.getHunterProfile(buyer.id());
        // The persisted auction cursor may be catching up; do not use a
        // historical queue day to buy a collectible after its actual deadline.
        if(cycle<0||cycle!=data.getSimulationCycle()||print.day()>cycle||!canWork(server,hunter)
                ||hunter.canonical||!CollectorMarketPolicy.interested(buyer.id())||buyer.id().equals(print.subject())
                ||amount>CollectorMarketPolicy.bidLimit(hunter.marketGold,print.edition()))return false;
        int held=0;
        for(Lot lot:state.lots.values()){
            if(lot==target||lot.status==LotStatus.CLAIMED
                    ||(!buyer.equals(lot.owner)&&!buyer.equals(lot.bidder)))continue;
            var other=PrintedCollectible.read(decode(lot.stack,server));
            if(other==null)continue;
            if(print.sameSubjectEdition(other)||++held>=CollectorMarketPolicy.MAX_COLLECTION)return false;
        }
        return true;
    }

    /** Explicit conservative recipe allowlist. Higher-tier equipment and mod-specific
     * crafting remain with their own progression and native workstation owners. */
    private record SmithRecipe(String id,Item output,List<String> pattern){
        int width(){return pattern.getFirst().length();}
        int iron(){return (int)pattern.stream().flatMapToInt(String::chars).filter(c->c=='I').count();}
        int sticks(){return (int)pattern.stream().flatMapToInt(String::chars).filter(c->c=='S').count();}
        CraftingInput grid(){
            var stacks=new ArrayList<ItemStack>();
            for(String row:pattern)for(char cell:row.toCharArray())stacks.add(switch(cell){
                case 'I'->new ItemStack(Items.IRON_INGOT);case 'S'->new ItemStack(Items.STICK);default->ItemStack.EMPTY;
            });
            return CraftingInput.of(width(),pattern.size(),stacks);
        }
    }
    private static final List<SmithRecipe> SMITH_RECIPES=List.of(
            new SmithRecipe("iron_sword",Items.IRON_SWORD,List.of("I","I","S")),
            new SmithRecipe("iron_pickaxe",Items.IRON_PICKAXE,List.of("III",".S.",".S.")),
            new SmithRecipe("iron_axe",Items.IRON_AXE,List.of("II","IS",".S")),
            new SmithRecipe("iron_shovel",Items.IRON_SHOVEL,List.of("I","S","S")),
            new SmithRecipe("iron_hoe",Items.IRON_HOE,List.of("II",".S",".S")),
            new SmithRecipe("iron_helmet",Items.IRON_HELMET,List.of("III","I.I")),
            new SmithRecipe("iron_chestplate",Items.IRON_CHESTPLATE,List.of("I.I","III","III")),
            new SmithRecipe("iron_leggings",Items.IRON_LEGGINGS,List.of("III","I.I","I.I")),
            new SmithRecipe("iron_boots",Items.IRON_BOOTS,List.of("I.I","I.I")));
    private record SmithProduct(SmithRecipe recipe,ItemStack result){}
    private static boolean workshopProduct(ItemStack stack){
        return SMITH_RECIPES.stream().anyMatch(recipe->stack.is(recipe.output()));
    }
    private static boolean ordinaryWorkshopProduct(ItemStack stack){
        return !stack.isEmpty()&&stack.getCount()==1&&workshopProduct(stack)
                &&ItemStack.isSameItemSameComponents(stack,new ItemStack(stack.getItem()));
    }
    private static SmithProduct smithProduct(MinecraftServer server,SocietyHunterProfile smith,SmithRecipe plan){
        var holder=server.getRecipeManager().byKey(ResourceLocation.withDefaultNamespace(plan.id()));
        if(holder.isEmpty()||!(holder.get().value() instanceof ShapedRecipe recipe)||recipe.isSpecial()
                ||recipe.getWidth()!=plan.width()||recipe.getHeight()!=plan.pattern().size())return null;
        var grid=plan.grid();
        if(!recipe.matches(grid,server.overworld()))return null;
        var result=recipe.assemble(grid,server.registryAccess());
        if(!result.is(plan.output())||result.getCount()!=1||!listingEligible(result,true)
                ||!professionAllows(server,smith,result)||smith.professionalReputation<result.getRarity().ordinal()*15
                ||recipe.getRemainingItems(grid).stream().anyMatch(s->!s.isEmpty()))return null;
        return new SmithProduct(plan,result);
    }
    private record SupplyUse(Lot lot,ItemStack exact,int count){}
    private static int storedSupply(MinecraftServer server,CommerceState state,Owner owner,Item item){
        int total=0,country=RegionalFreightService.residence(server,owner);
        for(var lot:state.lots.values()){
            if(!OrdinaryWorkshopStock.available(lot,owner,country))continue;
            ItemStack stack=decode(lot.stack,server);
            if(productionSupply(stack)&&stack.is(item))total+=stack.getCount();
        }
        return total;
    }
    private static void selectSupply(MinecraftServer server,CommerceState state,Owner owner,Item item,int needed,List<SupplyUse> out){
        int country=RegionalFreightService.residence(server,owner);
        for(var lot:state.lots.values()){
            if(needed==0)return;
            if(!OrdinaryWorkshopStock.available(lot,owner,country))continue;
            var stack=decode(lot.stack,server);
            if(!productionSupply(stack)||!stack.is(item))continue;
            int take=Math.min(needed,stack.getCount());
            out.add(new SupplyUse(lot,stack,take));needed-=take;
        }
        if(needed!=0)throw new IllegalStateException("Supply changed on the native server thread");
    }
    private static CraftingInput woodGrid(Item input){
        return CraftingInput.of(1,input==Items.OAK_PLANKS?2:1,input==Items.OAK_PLANKS
                ?List.of(new ItemStack(input),new ItemStack(input)):List.of(new ItemStack(input)));
    }
    /** The current datapack remains authoritative both before a wood purchase
     * and when consuming the exact owned originals. */
    private static ItemStack workshopWoodProduct(MinecraftServer server,Item input,CraftingInput grid){
        if(input!=Items.OAK_LOG&&input!=Items.OAK_PLANKS)return ItemStack.EMPTY;
        var holder=server.getRecipeManager().byKey(ResourceLocation.withDefaultNamespace(input==Items.OAK_PLANKS?"stick":"oak_planks"));
        if(holder.isEmpty()||!(holder.get().value() instanceof net.minecraft.world.item.crafting.CraftingRecipe recipe)
                ||recipe.isSpecial()||!recipe.matches(grid,server.overworld()))return ItemStack.EMPTY;
        var result=recipe.assemble(grid,server.registryAccess());
        var expected=new ItemStack(input==Items.OAK_PLANKS?Items.STICK:Items.OAK_PLANKS,4);
        return ItemStack.matches(result,expected)&&recipe.getRemainingItems(grid).stream().allMatch(ItemStack::isEmpty)
                ?result:ItemStack.EMPTY;
    }
    private static boolean suppliesWorkshopSticks(MinecraftServer server,Item input){
        if(input==Items.STICK)return true;
        if(input!=Items.OAK_LOG&&input!=Items.OAK_PLANKS)return false;
        return !workshopWoodProduct(server,Items.OAK_PLANKS,woodGrid(Items.OAK_PLANKS)).isEmpty()
                &&(input!=Items.OAK_LOG||!workshopWoodProduct(server,Items.OAK_LOG,woodGrid(Items.OAK_LOG)).isEmpty());
    }
    /** One exact ordinary crafting step using the existing owned warehouse.
     * Native recipes must match and return the expected plain output with no remainders. */
    private static boolean processWorkshopWood(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                               Owner owner,long cycle){
        boolean planks=storedSupply(server,state,owner,Items.OAK_PLANKS)>=2;
        Item input=planks?Items.OAK_PLANKS:Items.OAK_LOG;
        int needed=planks?2:1;
        if(storedSupply(server,state,owner,input)<needed||!suppliesWorkshopSticks(server,input))return false;
        var uses=new ArrayList<SupplyUse>();
        selectSupply(server,state,owner,input,needed,uses);
        var gridItems=new ArrayList<ItemStack>();
        for(var use:uses)for(int i=0;i<use.count();i++)gridItems.add(use.exact().copyWithCount(1));
        var grid=CraftingInput.of(1,needed,gridItems);
        var result=workshopWoodProduct(server,input,grid);
        if(result.isEmpty())return false;
        var remainders=new ArrayList<CompoundTag>();
        for(var use:uses){
            var rest=use.exact().copy();rest.shrink(use.count());
            remainders.add(rest.isEmpty()?new CompoundTag():encode(rest,server));
        }
        if(state.lots.size()>=CommerceState.MAX_LOTS)prune(state);
        if(state.lots.size()>=CommerceState.MAX_LOTS)return false;
        var product=new Lot(UUID.randomUUID(),owner,encode(result,server),name(result),cycle);
        if(state.lots.containsKey(product.id))return false;
        product.stockCountry=RegionalFreightService.residence(server,owner);product.lastActionCycle=cycle;
        for(int i=0;i<uses.size();i++){
            var source=uses.get(i).lot();source.stack=remainders.get(i);
            if(source.stack.isEmpty())source.status=LotStatus.CLAIMED;
            source.lastActionCycle=cycle;
        }
        state.lots.put(product.id,product);state.changed();data.setDirty();
        return true;
    }
    /** Do not buy a second batch of a needed input while the first funded
     * original is already travelling through the existing freight owner. */
    private static boolean incomingWorkshopSupply(MinecraftServer server,CommerceState state,Owner owner,Item needed){
        for(var lot:state.lots.values())if(lot.owner.equals(owner)&&lot.status==LotStatus.IN_TRANSIT){
            var item=decode(lot.stack,server);
            if(productionSupply(item)&&(item.is(needed)||needed==Items.STICK
                    &&(item.is(Items.OAK_LOG)||item.is(Items.OAK_PLANKS))))return true;
        }
        return false;
    }
    /** One bounded procurement or completed work decision per committed NPC queue entry.
     * No material creation, separate wallet, simulated player or fabricated modded recipe. */
    private static void autonomousBlacksmith(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                             SocietyHunterProfile smith,long cycle){
        if(!canWork(server,smith)||!"BLACKSMITH".equals(profession(server,smith))
                ||cycle!=data.getSimulationCycle()||cycle<0||cycle>Long.MAX_VALUE-3
                ||activeOrders(state,smith.hunterId)>0||NpcRefining.working(state,smith.hunterId)
                ||WorkshopReservations.working(state,smith.hunterId))return;
        Owner owner=Owner.hunter(smith.hunterId);
        // Bound unsold stock, including returned listings. Prefer an absent product,
        // keeping existing stock and the global warehouse capacity authoritative.
        int stock=0,active=0;
        var counts=new java.util.HashMap<Item,Integer>();
        for(var lot:state.lots.values())if(owner.equals(lot.owner)&&lot.status!=LotStatus.CLAIMED){
            if(lot.status==LotStatus.AUCTION||lot.status==LotStatus.FIXED_PRICE)active++;
            var existing=decode(lot.stack,server);
            if(!lot.equipped&&workshopProduct(existing)){stock++;counts.merge(existing.getItem(),1,Integer::sum);}
        }
        if(stock>=6||active>=8)return;
        SmithProduct selected=null;
        for(var plan:SMITH_RECIPES.stream().sorted(Comparator.comparingInt(p->counts.getOrDefault(p.output(),0))).toList()){
            if(counts.getOrDefault(plan.output(),0)>=2)continue;
            selected=smithProduct(server,smith,plan);
            if(selected!=null)break;
        }
        if(selected==null)return;
        var recipe=selected.recipe();var result=selected.result();
        long asking=nativeValue(result,data);
        int iron=storedSupply(server,state,owner,Items.IRON_INGOT),sticks=storedSupply(server,state,owner,Items.STICK);
        if(iron<recipe.iron()||sticks<recipe.sticks()){
            Item needed=iron<recipe.iron()?Items.IRON_INGOT:Items.STICK;
            int shortage=needed==Items.IRON_INGOT?recipe.iron()-iron:recipe.sticks()-sticks;
            // Use owned original wood before buying another batch. Each native
            // conversion is one decision; no free logs, sticks or work credit.
            if(needed==Items.STICK){
                Item ownedWood=storedSupply(server,state,owner,Items.OAK_PLANKS)>=2?Items.OAK_PLANKS:Items.OAK_LOG;
                if(storedSupply(server,state,owner,ownedWood)>=(ownedWood==Items.OAK_PLANKS?2:1)
                        &&suppliesWorkshopSticks(server,ownedWood)){
                    // A full warehouse blocks conversion; it does not justify
                    // buying duplicate wood while the first owned batch waits.
                    processWorkshopWood(server,data,state,owner,cycle);return;
                }
            }
            if(incomingWorkshopSupply(server,state,owner,needed))return;
            // Prefer direct stock, then a paid plain wooden intermediate.
            var alternatives=needed==Items.STICK?List.of(Items.STICK,Items.OAK_PLANKS,Items.OAK_LOG):List.of(needed);
            for(Item alternative:alternatives){
                if(needed==Items.STICK&&!suppliesWorkshopSticks(server,alternative))continue;
                for(var lot:state.lots.values()){
                    if(lot.status!=LotStatus.FIXED_PRICE||lot.owner.equals(owner)||lot.equipped
                            ||lot.reserve<1||cycle<lot.openedCycle||cycle>=lot.endsCycle
                            ||lot.workshopFor!=null||lot.refining!=null||lot.refiningFor!=null||lot.freight!=null||lot.regionalBid)continue;
                    var material=decode(lot.stack,server);
                    if(!material.is(alternative)||!productionSupply(material))continue;
                    // A single plank cannot complete the reviewed stick recipe.
                    if(alternative==Items.OAK_PLANKS&&storedSupply(server,state,owner,Items.OAK_PLANKS)+material.getCount()<2)continue;
                    long limit=CommerceRules.npcBidLimit(smith.marketGold,nativeValue(material,data),smith.greed);
                    if(lot.reserve>limit)continue;
                    if(placeFixedPurchase(server,data,state,lot,owner,lot.reserve,cycle,null).ok())return;
                }
            }
            // Funded municipal supplier shipments are an existing city simulation
            // abstraction. Transfer finite registered workshop stock, not free items.
            if(state.lots.size()>=CommerceState.MAX_LOTS)prune(state);
            if(state.lots.size()>=CommerceState.MAX_LOTS)return;
            int count=Math.min(8,shortage);
            var material=new ItemStack(needed,count);
            Lot shipment=new Lot(UUID.randomUUID(),owner,encode(material,server),name(material),cycle);
            if(state.lots.containsKey(shipment.id))return;
            var services=SocietyServices.state(server);
            if(services!=null&&services.commerce()==state&&CityLifeService.purchaseWorkshopSupply(server,smith.hunterId,
                    needed==Items.IRON_INGOT?CityLifeState.Good.IRON_INGOT:CityLifeState.Good.STICK,count)){
                shipment.stockCountry=RegionalFreightService.residence(server,owner);
                shipment.lastActionCycle=cycle;state.lots.put(shipment.id,shipment);state.changed();data.setDirty();
            }
            return;
        }
        if(state.lots.size()>=CommerceState.MAX_LOTS)prune(state);
        if(state.lots.size()>=CommerceState.MAX_LOTS)return;
        // Construct the complete output and all exact remaining input stacks before consuming anything.
        var uses=new ArrayList<SupplyUse>();
        if(recipe.iron()>0)selectSupply(server,state,owner,Items.IRON_INGOT,recipe.iron(),uses);
        if(recipe.sticks()>0)selectSupply(server,state,owner,Items.STICK,recipe.sticks(),uses);
        var remainders=new ArrayList<CompoundTag>();
        for(var use:uses){
            var rest=use.exact().copy();rest.shrink(use.count());
            remainders.add(rest.isEmpty()?new CompoundTag():encode(rest,server));
        }
        CompoundTag output=encode(result,server);
        if(output.toString().length()>65_536)return;
        Lot finished=new Lot(UUID.randomUUID(),owner,output,name(result),cycle);
        if(state.lots.containsKey(finished.id))return;
        finished.stockCountry=RegionalFreightService.residence(server,owner);
        startAuction(finished,asking,3,cycle);finished.status=LotStatus.FIXED_PRICE;finished.lastActionCycle=cycle;
        for(int i=0;i<uses.size();i++){
            var input=uses.get(i).lot();input.stack=remainders.get(i);
            if(input.stack.isEmpty())input.status=LotStatus.CLAIMED;
            input.lastActionCycle=cycle;
        }
        state.lots.put(finished.id,finished);state.changed();data.setDirty();
        var services=SocietyServices.state(server);
        if(services!=null)services.life().recordProfessionalWork(smith.hunterId,cycle);
        smith.professionalReputation=Math.min(100,smith.professionalReputation+1);
        smith.addCareerEvent("Crafted and listed "+trim(finished.title,80)+" from purchased workshop materials.");
        ForgePresentation.begin(server,data,smith);
    }

    // Retain the controlled actor fixture entry point; production uses a shared book.
    private static void autonomousBid(MinecraftServer server,HunterSocietySavedData data,CommerceState state,SocietyHunterProfile hunter,long cycle){
        autonomousBid(server,data,state,hunter,cycle,RegionalAuctionMarket.capture(server,state,cycle));
    }
    private static void autonomousBid(MinecraftServer server, HunterSocietySavedData data, CommerceState state, SocietyHunterProfile hunter, long cycle,RegionalAuctionMarket market) {
        if (!canWork(server, hunter) || hunter.marketGold < 4) return;
        Owner owner = Owner.hunter(hunter.hunterId);
        // Do not reserve several equipment purchases while an earlier bid is unsettled.
        if(state.lots.values().stream().anyMatch(l->l.status==LotStatus.AUCTION&&owner.equals(l.bidder)
                ||l.status==LotStatus.IN_TRANSIT&&owner.equals(l.owner)))return;
        Lot equipped=equippedLot(state,owner,null);
        for (Lot lot : state.lots.values()) {
            if ((lot.status != LotStatus.AUCTION&&lot.status!=LotStatus.FIXED_PRICE) || cycle >= lot.endsCycle || lot.owner.equals(owner) || owner.equals(lot.bidder)) continue;
            ItemStack item = decode(lot.stack, server);
            if(item.isEmpty())continue;
            if(lot.status!=LotStatus.AUCTION&&(lot.dungeonMaterialSource!=null||lot.dutyArmament||PrintedCollectible.read(item)!=null))continue;
            if(lot.dungeonMaterialSource!=null){
                long next=CommerceRules.nextBid(lot.reserve,lot.bid);
                if(next>0&&eligibleIndustrialBid(server,data,state,lot,owner,next,cycle)
                        &&placeBid(server,data,state,lot,owner,next,cycle).ok())return;
                continue;
            }
            if(lot.dutyArmament){
                long next=CommerceRules.nextBid(lot.reserve,lot.bid);
                if(next>0&&DutyArmamentService.eligibleBid(server,data,state,lot,owner,next,cycle)
                        &&placeBid(server,data,state,lot,owner,next,cycle).ok())return;
                continue;
            }
            var print=PrintedCollectible.read(item);
            if(print!=null){
                if(!CollectorMarketPolicy.interested(hunter.hunterId))continue;
                long next=CommerceRules.nextBid(lot.reserve,lot.bid);
                if(next<1||next>CollectorMarketPolicy.bidLimit(hunter.marketGold,print.edition()))continue;
                // placeBid repeats all collection and current-clock checks
                // before native wallet debit. A rejected lot does not block other purchases.
                if(placeBid(server,data,state,lot,owner,next,cycle).ok())return;
                continue;
            }
            if(lot.uniqueAegis){
                if(lot.status!=LotStatus.AUCTION)continue;
                // The explicit asking price is a willingness-to-pay signal,
                // not a fabricated appraisal of a world-unique item.
                if(!NpcAegisEscrow.wantsPurchase(server,data,state,hunter,lot))continue;
                long next=CommerceRules.nextBid(lot.reserve,lot.bid);
                if(next>0&&next<=CommerceRules.npcBidLimit(hunter.marketGold,lot.reserve,hunter.greed)
                        &&placeBid(server,data,state,lot,owner,next,cycle).ok())return;
                continue;
            }
            boolean refiningCandidate=NpcRefining.isInput(item);
            boolean armorCandidate=item.getItem() instanceof ArmorItem;
            boolean artifactCandidate=EquipmentMarketValue.profile(item)
                .filter(p->p.kind()==com.huntersandgates.equipment.EquipmentPriceRules.Kind.ARTIFACT).isPresent();
            if(refiningCandidate){
                if(!NpcRefining.wantsPurchase(server,data,state,hunter,item))continue;
            }else if(armorCandidate){
                if(!OwnedArmor.wantsPurchase(server,data,state,hunter,item))continue;
            }else if(artifactCandidate){
                if(!NpcArtifactUse.wantsPurchase(server,data,state,hunter,item))continue;
            }else if(!weapon(item)||!roleCompatible(hunter,item))continue;
            long next = lot.status==LotStatus.FIXED_PRICE?lot.reserve:CommerceRules.nextBid(lot.reserve, lot.bid);
            long appraisal=marketValue(item,data);
            if(appraisal<=0)continue;
            // Phase 3.16 pressure composes once with the reviewed Phase 6 base appraisal.
            long maximum=CommerceRules.npcBidLimit(hunter.marketGold,market.quote(owner,item,appraisal),hunter.greed);
            if (next < 0 || next > maximum || next < 1) continue;
            if(!armorCandidate&&!artifactCandidate&&!refiningCandidate){
                if(equipped!=null&&!prefersSword(item,decode(equipped.stack,server)))continue;
                // Wait for an already owned compatible weapon to be evaluated.
                if(state.lots.values().stream().anyMatch(own->own.owner.equals(owner)&&own.status==LotStatus.STORED
                        &&!own.equipped&&roleCompatible(hunter,decode(own.stack,server))
                        &&weapon(decode(own.stack,server))&&marketValue(decode(own.stack,server),data)>0
                        &&(equipped==null||prefersSword(decode(own.stack,server),decode(equipped.stack,server)))))continue;
            }
            // One offer per native identity and committed cycle, in the persisted queue.
            if(lot.status==LotStatus.FIXED_PRICE){
                if(Math.max(cycle,data.getSimulationCycle())>=lot.endsCycle)continue;
                if(placeFixedPurchase(server,data,state,lot,owner,next,data.getSimulationCycle(),null).ok())return;
            }else if(placeBid(server,data,state,lot,owner,next,cycle).ok())return;
        }
        CityPressService.buyForHunter(server,data,state,hunter,cycle);
    }

    private static boolean eligibleIndustrialBid(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                                Lot lot,Owner buyer,long amount,long cycle){
        if(buyer.kind()!=Kind.HUNTER||lot.dungeonMaterialSource==null||lot.materialProcessed
                ||lot.owner.kind()!=Kind.GUILD||amount<=0)return false;
        var profile=data.getHunterProfile(buyer.id());
        if(profile==null||amount>IndustrialMaterialWork.budget(profile.marketGold))return false;
        if(state.lots.values().stream().anyMatch(other->other!=lot&&other.dungeonMaterialSource!=null
                &&other.status!=LotStatus.CLAIMED&&(buyer.equals(other.owner)||buyer.equals(other.bidder))))return false;
        ItemStack original=decode(lot.stack,server);
        if(NpcRefining.isRecoveredRaw(original)){
            int country=RegionalFreightService.residence(server,buyer);
            return country>=0&&lot.stockCountry>=0&&cycle==data.getSimulationCycle()
                &&NpcRefining.wantsRecoveredRaw(server,data,state,profile,original);
        }
        if(!IndustrialMaterialWork.available(server,data,profile,cycle))return false;
        return !IndustrialMaterialWork.plan(server,original).isEmpty();
    }

    /** After real auction settlement, one work receipt transforms the original source lot in place.
     * An unavailable worker or changed native recipe does not consume the original materials. */
    private static void maintainIndustrialMaterial(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Lot lot,
                                                    SocietyHunterProfile hunter,long cycle){
        if(hunter==null||cycle!=data.getSimulationCycle()||cycle<0||cycle>Long.MAX_VALUE-3
                ||cycle<=lot.endsCycle||!canWork(server,hunter))return;
        ItemStack original=decode(lot.stack,server);
        if(original.isEmpty())return;
        if(!lot.materialProcessed){
            if(NpcRefining.isRecoveredRaw(original)){
                int country=RegionalFreightService.residence(server,lot.owner);
                if(country>=0&&NpcRefining.wantsRecoveredRaw(server,data,state,hunter,original)
                        &&state.handoffRecoveredOre(lot,country,cycle)){
                    data.setDirty();return;
                }
                // If specialist, route or recipe changed after purchase, preserve the
                // original lot; ordinary player resale remains possible after holding.
            }else if(IndustrialMaterialWork.available(server,data,hunter,cycle)){
                ItemStack output=IndustrialMaterialWork.plan(server,original);
                if(!output.isEmpty()){
                    CompoundTag exact=encode(output,server);
                    if(exact.isEmpty()||exact.toString().length()>65_536)return;
                    var services=SocietyServices.state(server);
                    if(services==null||!services.life().recordProfessionalWork(hunter.hunterId,cycle))return;
                    lot.stack=exact;lot.title=name(output);lot.materialProcessed=true;lot.endsCycle=cycle;
                    state.changed();return;
                }
            }
            // If a recipe, career or workplace becomes unavailable, preserve the original
            // purchased stack and permit ordinary player resale after a bounded holding period.
            if(cycle-lot.endsCycle<7)return;
        }else if(cycle-lot.endsCycle<2)return;
        startAuction(lot,nativeValue(original,data),3,cycle);state.changed();
    }

    /** The original recovered material is the sale. No supplier stock or treasury gold is minted.
     * An unsold lot returns to storage with a short cooldown before its next listing. */
    private static void maintainGuildMaterial(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Lot lot,long cycle){
        if(lot.dungeonMaterialSource==null||cycle!=data.getSimulationCycle()||cycle<0
                ||cycle>Long.MAX_VALUE-3||lot.equipped||lot.dutyArmament||!lot.pressShop.isEmpty())return;
        lot.lastActionCycle=cycle;state.changed();
        var guild=GuildSavedData.get(server.overworld()).getGuild(lot.owner.id());
        if(!com.huntersandgates.immersion.NativeMiningWork.autonomousGuild(server,data,guild))return;
        if(cycle<lot.createdCycle||cycle-lot.createdCycle<1
                ||lot.endsCycle>0&&(cycle<lot.endsCycle||cycle-lot.endsCycle<2))return;
        ItemStack stack=decode(lot.stack,server);
        if(!com.huntersandgates.immersion.NativeDungeonMaterialWork.material(stack))return;
        long reserve=NpcRefining.isRecoveredRaw(stack)?marketValue(stack,data):nativeValue(stack,data);
        if(reserve<1)return;
        startAuction(lot,reserve,3,cycle);state.changed();
    }

    private static void maintainOwnedLot(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Lot lot, long cycle,RegionalAuctionMarket market) {
        SocietyHunterProfile hunter = data.getHunterProfile(lot.owner.id());
        lot.lastActionCycle = cycle; state.changed();
        if(lot.dungeonMaterialSource!=null){
            maintainIndustrialMaterial(server,data,state,lot,hunter,cycle);return;
        }
        if(lot.dutyArmament||!lot.pressShop.isEmpty())return; // separate exact duty view or physical counter
        if (hunter == null) return; // retain lost identity's exact property for recovery; never invent a new owner
        if(state.activatingArtifacts.contains(hunter.hunterId))return;
        if(hunter.status==HunterLifeStatus.DEAD){
            // Logical accessories have no physical view to recover.
            NpcArtifactUse.releaseSelection(lot);
            // Unknown physical equipment is retained, never automatically released
            // from an unresolved unloaded presence by a calendar-only death.
            if(!lot.equipped)inheritStoredLot(server,data,state,lot,hunter,cycle);
            return;
        }
        if(hunter.status==HunterLifeStatus.RETIRED){NpcArtifactUse.releaseSelection(lot);return;}
        if(lot.uniqueAegis){
            if(NpcAegisEscrow.shouldRelist(server,data,state,hunter,lot,cycle)
                    &&NpcAegisEscrow.rotateLot(server,data,state,lot,lot.owner)){
                startAuction(lot,NpcAegisEscrow.resaleReserve(lot),3,cycle);state.changed();data.setDirty();
            }
            return;
        }
        if(!lot.accessorySlot.isEmpty())return; // Selected original cannot be relisted.
        ItemStack item = decode(lot.stack, server);
        if (item.isEmpty()) return;
        var print=PrintedCollectible.read(item);
        if(print!=null){
            // Decorative property is never equipped as combat gear. Retain it
            // after purchase, then offer the exact stored copy at the existing auction.
            if(lot.equipped)lot.equipped=false;
            if(canWork(server,hunter)&&CollectorMarketPolicy.mayResell(lot.endsCycle,cycle))
                startAuction(lot,print.edition().resale,3,cycle);
            return;
        }
        // Never auto-equip or relist an unauthenticated unique or malformed
        // reviewed item through this ordinary ownership path.
        long appraisal=marketValue(item,data);
        if (appraisal<=0) return;
        if(NpcWorkshopSupply.retainReserve(server,state,hunter,lot,item))return;
        boolean smith="BLACKSMITH".equals(profession(server,hunter));
        if(smith&&productionSupply(item)&&!lot.equipped)return; // reserved native warehouse supply
        // Workshop inventory is not automatically worn or relisted as an auction.
        if(smith&&workshopProduct(item)&&!lot.equipped){
            if(canWork(server,hunter)&&cycle>=lot.createdCycle&&(lot.endsCycle==0||cycle>lot.endsCycle))
                openHunterFixedPrice(server,data,state,hunter,lot,cycle);
            return;
        }
        if(!lot.armorSlot.isEmpty()){
            if(canWork(server,hunter))OwnedArmor.maintain(server,data,state,hunter,lot,cycle);
            return;
        }
        if(!lot.equipped&&item.getItem() instanceof ArmorItem&&canWork(server,hunter)
                &&OwnedArmor.maintain(server,data,state,hunter,lot,cycle))return;
        if (lot.equipped && !BuiltInRegistries.ITEM.getKey(item.getItem()).toString().equals(hunter.mainWeaponId)) lot.equipped = false;
        if (canWork(server, hunter) && weapon(item) && roleCompatible(hunter, item) && !lot.equipped) {
            Lot previous=equippedLot(state,lot.owner,lot);
            boolean upgrade=previous!=null&&prefersSword(item,decode(previous.stack,server));
            if(upgrade&&!prepareOwnedUpgrade(server,data,state,hunter,previous,item))return;
            if(previous==null||upgrade) {
                lot.precedingWeapon = previous==null?(hunter.mainWeaponId == null ? "" : hunter.mainWeaponId):previous.precedingWeapon;
                if(previous!=null){previous.equipped=false;previous.lastActionCycle=cycle;}
                hunter.mainWeaponId = BuiltInRegistries.ITEM.getKey(item.getItem()).toString(); hunter.weaponLoadoutAssigned = true;
                lot.equipped = true;
                hunter.addCareerEvent((upgrade?"Upgraded to ":"Bought and equipped ") + trim(lot.title, 80) + " through a funded auction.");
                state.changed();data.setDirty();return;
            }
        }
        if(!lot.equipped&&NpcRefining.retainOrStart(server,data,state,hunter,lot,item,cycle))return;
        if(!lot.equipped&&NpcArtifactUse.retainReserve(server,data,state,hunter,lot))return;
        long heldSince=Math.max(lot.ownedSinceCycle,lot.endsCycle);
        if (!lot.equipped && canWork(server, hunter) && cycle>=heldSince && cycle-heldSince>=7 && cycle <= Long.MAX_VALUE - 3
                &&(lot.endsCycle==0||cycle>lot.endsCycle)) {
            int residence=RegionalFreightService.residence(server,lot.owner);
            if(lot.stockCountry>=0&&lot.stockCountry!=residence)return;
            lot.stockCountry=residence;
            if(hunter.greed<50||productionSupply(item)){
                openHunterFixedPrice(server,data,state,hunter,lot,cycle);
            }else{
                long reserve=market.quote(lot.owner,item,appraisal);
                startAuction(lot,reserve,3,cycle);state.changed();
            }
        }
    }

    /** Conservative single-heir settlement of exact ordinary gear in the existing warehouse.
     * No invented civilian wallet, no split stack, no unique relic transfer or XP inheritance. */
    private static void inheritStoredLot(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
            Lot lot,SocietyHunterProfile deceased,long cycle){
        if(lot.equipped||lot.status!=LotStatus.STORED||lot.bidder!=null
                ||!lot.owner.equals(Owner.hunter(deceased.hunterId))||deceased.status!=HunterLifeStatus.DEAD)return;
        // Do not transfer against a surviving or unresolved physical presence.
        if(deceased.presenceEntityId!=null){
            Entity presence=null;
            for(ServerLevel level:server.getAllLevels()){
                var found=level.getEntity(deceased.presenceEntityId);
                if(found!=null){presence=found;break;}
            }
            if(presence==null||presence.isAlive()||presence.getPersistentData().hasUUID(OWNED_VIEW)
                    ||presence instanceof HunterEntity h&&OwnedArmor.hasMarkedViews(h))return;
        }
        var services=SocietyServices.state(server);
        if(services==null||services.commerce()!=state)return;
        var life=services.life();
        var children=life.families().children(deceased.hunterId);
        // Hold ambiguous estates (siblings, living co-parent, unregistered
        // civilians or minors) until a broader estate policy exists.
        if(children.size()!=1)return;
        var child=children.getFirst();
        if(!child.hunterRegistered()||child.age(cycle)<18)return;
        UUID coParent=child.firstParent().equals(deceased.hunterId)?child.secondParent():child.firstParent();
        var other=data.getHunterProfile(coParent);
        if(other==null||other.status!=HunterLifeStatus.DEAD)return;
        var biography=life.person(deceased.hunterId);
        if(biography==null||biography.partner()!=null)return;
        var heir=data.getHunterProfile(child.id());
        if(heir==null||heir.status!=HunterLifeStatus.ACTIVE||life.person(heir.hunterId)==null)return;
        var item=decode(lot.stack,server);
        var reviewed=EquipmentMarketValue.profile(item).orElse(null);
        if(lot.uniqueAegis){
            if(!NpcAegisEscrow.rotateLot(server,data,state,lot,Owner.hunter(heir.hunterId)))return;
        }else if(reviewed==null||reviewed.unique()||!reviewed.finishedEquipment()||marketValue(item,data)<=0)return;
        lot.owner=Owner.hunter(heir.hunterId);
        lot.ownedSinceCycle=Math.max(lot.ownedSinceCycle,cycle);
        lot.precedingWeapon="";lot.lastActionCycle=cycle;
        if(lot.stockCountry>=0)RegionalFreightService.receive(server,lot,true,cycle);
        heir.addCareerEvent("Inherited "+trim(lot.title,80)+" from "+trim(safeName(deceased),48)+".");
        life.familyMemory(heir.hunterId,cycle,"INHERITANCE",deceased.hunterId,
                "Received an original equipment item from a deceased parent's estate.");
        state.changed();data.setDirty();
    }

    private static void workOrder(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Order order, long cycle) {
        if (order.status != OrderStatus.WORKING || cycle <= order.lastWorkCycle || state.payments.size() >= CommerceState.MAX_PAYMENTS - 2) return;
        if(order.publicity!=null){workPublicity(server,data,state,order,cycle);return;}
        if(order.assay!=null){
            var services=SocietyServices.state(server);
            if(services==null||services.commerce()!=state||SocietyServices.nativeData(server)!=data
                    ||!order.assay.validEscrow(order.status.name(),order.completedWork,order.requiredWork,
                        order.lastWorkCycle,order.inputs.size(),order.outputs.size()))return;
            if(order.completedWork+1>=order.requiredWork){
                var raw=decode(order.inputs.getFirst(),server);var fuel=decode(order.inputs.get(1),server);
                var output=decode(order.outputs.getFirst(),server);
                if(raw.getCount()!=1||fuel.getCount()!=1||output.getCount()!=1
                        ||NativeRefiningCommission.refine(server.overworld(),ResourceLocation.parse(order.assay.recipe()),raw,fuel)
                            .filter(nativeOutput->ItemStack.matches(nativeOutput,output)).isEmpty())return;
            }
        }
        SocietyHunterProfile provider = data.getHunterProfile(order.specialist);
        if (provider == null || provider.status == HunterLifeStatus.DEAD || provider.status == HunterLifeStatus.RETIRED) {
            payment(state, Owner.player(order.player), order.fee, "Cancelled commission labor refund");
            order.outputs.clear(); order.status = OrderStatus.CANCELLED; order.lastWorkCycle = cycle; state.changed(); return;
        }
        if (!canWork(server, provider) || !specialist(server, provider)||!order.profession.isEmpty()&&!order.profession.equals(profession(server,provider))) return;
        if(order.production!=null){
            if(!NativeIndustrialContext.sameWorkshopRegion(server,provider,order.production))return;
            if(order.completedWork+1>=order.requiredWork){
                // Observe only the actual reserved, paid native recipe result at completion.
                if(order.inputs.isEmpty()||order.outputs.isEmpty())return;
                var output=decode(order.outputs.getFirst(),server);
                var reviewed=EquipmentMarketValue.profile(output).orElse(null);
                if(reviewed==null||reviewed.unique()||reviewed.discoveryOnly()
                        ||!BuiltInRegistries.ITEM.getKey(output.getItem()).toString().equals(order.production.item())
                        ||!state.recordProduction(order.production,cycle))return;
            }
        }
        order.lastWorkCycle = cycle; order.completedWork++;
        boolean completed=order.completedWork>=order.requiredWork;
        if(completed){
            // Finalize the original order and labor escrow before calling
            // career/life observation code; a retry cannot count it again.
            order.inputs.clear();order.status=OrderStatus.READY;
            payment(state,Owner.hunter(provider.hunterId),order.fee,"Completed commission labor");
        }
        state.changed();data.setDirty();
        var services=SocietyServices.state(server);if(services!=null)services.life().recordProfessionalWork(provider.hunterId,cycle);
        if(completed){
            provider.professionalReputation=Math.min(100,provider.professionalReputation+1);
            provider.addCareerEvent("Completed paid commission: "+trim(order.description,80));
        }
    }

    /** Shared daily receipt prevents immediate and queued printing from double-crediting a reporter. */
    private static void workPublicity(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Order order,long cycle){
        var spec=order.publicity;
        if(!PublicityOrder.due(order.lastWorkCycle,cycle))return;
        var services=SocietyServices.state(server);
        if(services==null||services.commerce()!=state)return;
        var saved=CountryServer.data(server);
        if(!saved.healthy())return;
        var provider=data.getHunterProfile(order.specialist);
        var registration=services.civic().registration(order.specialist);
        var citizen=saved.state().citizen(order.specialist);
        var feature=HunterPublicityService.features(data,services.civic(),spec.country(),cycle).stream()
                .filter(f->f.subject().equals(spec.subject())).findFirst().orElse(null);
        if(provider==null||provider.status==HunterLifeStatus.DEAD||provider.status==HunterLifeStatus.RETIRED
                ||provider.retirementRequested||registration==null||registration.country()!=spec.country()
                ||citizen==null||!citizen.active()||citizen.residence()!=spec.country()
                ||ProfessionDutyService.publicDuty(services,order.specialist)!=ProfessionDutyService.Duty.PUBLIC_NEWS
                ||feature==null){
            payment(state,Owner.player(order.player),order.fee,"Cancelled print labor refund");
            order.outputs.clear();order.status=OrderStatus.CANCELLED;order.lastWorkCycle=cycle;
            state.changed();data.setDirty();return;
        }
        if(!canWork(server,provider)||provider.hasIndependentWorldActivity()
                ||provider.hasActivePublicContractReservation(server.overworld().getGameTime())
                ||securityReserved(provider.hunterId)
                ||!services.life().canRecordProfessionalWork(provider.hunterId,cycle))return;
        if(!PublicityOrder.validEscrow(order.status.name(),order.completedWork,order.requiredWork,
                order.inputs.size(),order.outputs.size()))return;
        var material=spec.edition()==PublicityOrder.Edition.MAGAZINE?Items.BOOK:Items.PAPER;
        if(!ItemStack.matches(decode(order.inputs.get(0),server),new ItemStack(material))
                ||!ItemStack.matches(decode(order.inputs.get(1),server),new ItemStack(Items.INK_SAC)))return;
        CompoundTag output=encode(HunterPublicityService.createCommissionEdition(feature,cycle,spec.edition()),server);
        if(output.isEmpty()||!services.life().recordProfessionalWork(provider.hunterId,cycle))return;
        order.inputs.clear();order.outputs.add(output);order.completedWork=PublicityOrder.WORK_DAYS;
        order.lastWorkCycle=cycle;order.status=OrderStatus.READY;
        payment(state,Owner.hunter(provider.hunterId),order.fee,"Completed print commission");
        state.changed();data.setDirty();
    }

    private static void workContract(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Contract contract, long cycle) {
        if (contract.status != ContractStatus.ACTIVE || cycle <= contract.lastWorkCycle || state.payments.size() >= CommerceState.MAX_PAYMENTS - 3) return;
        SocietyHunterProfile provider = contract.specialist == null ? null : data.getHunterProfile(contract.specialist);
        boolean unavailable = provider == null || provider.status == HunterLifeStatus.DEAD || provider.status == HunterLifeStatus.RETIRED;
        if (contract.kind == ContractKind.SPONSORSHIP) {
            var player = data.getPlayerProfile(contract.customer.id());
            long clears = player == null ? contract.checkpoint : player.soloGateClears + player.partyGateClears;
            if (clears > contract.checkpoint && cycle <= contract.endsCycle) {
                payment(state, contract.customer, contract.escrow, "Earned sponsorship campaign"); contract.escrow = 0; contract.status = ContractStatus.COMPLETED;
            } else if (cycle >= contract.endsCycle) {
                payment(state, contract.sponsorGuild==null?Owner.hunter(contract.specialist):Owner.guild(contract.sponsorGuild), contract.escrow, "Unused sponsorship reserve"); contract.escrow = 0; contract.status = ContractStatus.EXPIRED;
            }
        } else if (contract.kind == ContractKind.MANAGER) {
            if (!unavailable && canWork(server, provider) && contract.escrow > 0 && cycle <= contract.endsCycle) {
                ServerPlayer player = loadedPlayer(server,contract.customer.id());
                if (player != null) {
                    boolean collected=claimProceeds(player, data, state).ok();
                    long ready = state.orders.values().stream().filter(o -> o.player.equals(player.getUUID()) && (o.status == OrderStatus.READY || o.status == OrderStatus.CANCELLED)).count();
                    boolean reported=ready>0&&ready!=contract.checkpoint;
                    if(reported)player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Manager: " + ready + " commission(s) are ready to collect."));
                    contract.checkpoint=ready;
                    if(collected||reported){
                        long earned=Math.min(contract.rate,contract.escrow);payment(state,Owner.hunter(provider.hunterId),earned,"Completed account management work");contract.escrow-=earned;
                        var services=SocietyServices.state(server);if(services!=null)services.life().recordProfessionalWork(provider.hunterId,cycle);
                    }
                }
            }
            if (unavailable || cycle >= contract.endsCycle || contract.escrow == 0) {
                if (contract.escrow > 0) payment(state, contract.customer, contract.escrow, "Unused manager retainer");
                contract.escrow = 0; contract.status = unavailable ? ContractStatus.EXPIRED : ContractStatus.COMPLETED;
            }
        } else if(contract.kind==ContractKind.SECURITY) {
            boolean onDuty=!unavailable&&provider.injuryDaysRemaining<=0&&provider.operationalState==HunterOperationalState.SUPPORTING;
            if(onDuty&&contract.checkpoint>=100&&cycle<=contract.endsCycle&&contract.escrow>0) {
                long earned=Math.min(contract.escrow,contract.rate);payment(state,Owner.hunter(contract.specialist),earned,"Completed local security duty");
                contract.escrow-=earned;
            }
            contract.checkpoint=0;
            if(unavailable||cycle>=contract.endsCycle||contract.escrow==0) {
                if(contract.escrow>0)payment(state,contract.customer,contract.escrow,"Unused security retainer");
                contract.escrow=0;contract.status=unavailable?ContractStatus.EXPIRED:ContractStatus.COMPLETED;releaseGuard(server,data,contract);
            }
        } else if(contract.kind==ContractKind.INSURANCE) {
            if(contract.customer.kind()==Kind.HUNTER) {
                var insured=data.getHunterProfile(contract.customer.id());
                if(insured!=null&&insured.totalInjuries>contract.checkpoint&&cycle<=contract.endsCycle)contract.claimObserved=true;
            }
            if(contract.claimObserved&&state.insuranceReserve>0) {
                long paid=Math.min(contract.rate,state.insuranceReserve);payment(state,contract.customer,paid,"Verified insurance claim");
                state.insuranceReserve-=paid;contract.status=ContractStatus.COMPLETED;
            } else if(cycle>=contract.endsCycle)contract.status=ContractStatus.EXPIRED;
        }
        contract.lastWorkCycle = cycle; state.changed();
    }

    private static void startAuction(Lot lot, long reserve, int days, long cycle) {
        lot.status = LotStatus.AUCTION; lot.reserve = reserve; lot.openedCycle = cycle; lot.endsCycle = cycle + days;
        lot.bid = 0; lot.bidder = null; lot.bids = 0; lot.equipped = false;
        NpcArtifactUse.releaseSelection(lot);
        lot.regionalBid=false;lot.freight=null;
    }
    private static HunterEntity nearbyGuard(ServerPlayer player,SocietyHunterProfile profile) {
        if(profile==null||profile.presenceEntityId==null)return null;
        Entity entity=player.serverLevel().getEntity(profile.presenceEntityId);
        if(!(entity instanceof HunterEntity hunter)||!hunter.isAlive()||hunter.distanceToSqr(player)>16*16)return null;
        var data=HunterSocietySavedData.get(player.server.overworld());
        return HunterPresenceManager.profileFor(data,hunter)==profile?hunter:null;
    }
    private static void releaseGuard(MinecraftServer server,HunterSocietySavedData data,Contract contract) {
        var profile=data.getHunterProfile(contract.specialist);
        if(profile!=null&&profile.operationalState==HunterOperationalState.SUPPORTING)profile.releaseToIdleIfNotInjured();
        ServerPlayer customer=loadedPlayer(server,contract.customer.id());
        if(customer!=null&&profile!=null&&profile.presenceEntityId!=null) {
            Entity entity=customer.serverLevel().getEntity(profile.presenceEntityId);
            if(entity instanceof HunterEntity hunter&&contract.addedAlliance&&HunterCombatRelationManager.isGameplayAlly(customer,hunter))
                HunterCombatRelationManager.toggleTemporaryAlly(customer,hunter);
        }
        contract.addedAlliance=false;
    }
    private static ServerPlayer loadedPlayer(MinecraftServer server,UUID id) {
        ServerPlayer player=server.getPlayerList().getPlayer(id);
        if(player!=null)return player;
        // A player can already be in a level during a connection/level handoff.
        // Query the loaded player lists only; this never resolves or loads chunks.
        for(ServerLevel level:server.getAllLevels())
            if(level.getPlayerByUUID(id) instanceof ServerPlayer loaded&&!loaded.isRemoved())return loaded;
        return null;
    }
    private static boolean spend(MinecraftServer server, HunterSocietySavedData data, Owner owner, long amount) {
        if (amount <= 0 || amount > CommerceState.MAX_PRICE) return false;
        if (owner.kind() == Kind.PLAYER) {
            ServerPlayer player = server.getPlayerList().getPlayer(owner.id());
            return player != null && PlayerGuildFunds.balance(player) <= MAX_WALLET && PlayerGuildFunds.spend(player, amount);
        }
        if(owner.kind()==Kind.CIVILIAN)return com.huntersandgates.citylife.CityLifeService.spendCivilian(server,owner.id(),amount);
        if(owner.kind()==Kind.GUILD){var guild=GuildSavedData.get(server.overworld()).getGuild(owner.id());return guild!=null&&GuildTreasuryManager.spend(guild,amount,data,GuildTreasuryManager.FlowKind.OPERATIONS);}
        SocietyHunterProfile hunter = data.getHunterProfile(owner.id());
        if (hunter == null || hunter.status != HunterLifeStatus.ACTIVE || hunter.marketGold < amount) return false;
        hunter.marketGold -= amount; return true;
    }
    private static boolean deliver(MinecraftServer server, HunterSocietySavedData data, Payment payment) {
        if (payment.owner.kind() == Kind.PLAYER) {
            ServerPlayer player = server.getPlayerList().getPlayer(payment.owner.id());
            return player != null && deliverPlayer(player,payment);
        }
        if(payment.owner.kind()==Kind.CIVILIAN)return com.huntersandgates.citylife.CityLifeService.creditCivilian(server,payment.owner.id(),payment.amount);
        if(payment.owner.kind()==Kind.GUILD){
            var guild=GuildSavedData.get(server.overworld()).getGuild(payment.owner.id());
            return guild!=null&&GuildTreasuryManager.balance(guild,data)<=Long.MAX_VALUE-payment.amount
                    &&GuildTreasuryManager.credit(guild,payment.amount,data,GuildTreasuryManager.FlowKind.OTHER);
        }
        SocietyHunterProfile hunter = data.getHunterProfile(payment.owner.id());
        if (hunter == null || hunter.marketGold < 0 || hunter.marketGold > Long.MAX_VALUE - payment.amount) return false;
        hunter.marketGold += payment.amount; return true;
    }
    private static boolean deliverPlayer(ServerPlayer player,Payment payment) {
        return payment.owner.equals(Owner.player(player.getUUID()))&&PlayerGuildFunds.balance(player)<=MAX_WALLET-payment.amount
                &&PlayerGuildFunds.add(player,payment.amount);
    }
    private static void payment(CommerceState state, Owner owner, long amount, String reason) {
        if (amount <= 0) return;
        if (state.payments.size() >= CommerceState.MAX_PAYMENTS) throw new IllegalStateException("Payment escrow capacity must be checked before mutation");
        Payment payment = new Payment(UUID.randomUUID(), owner, amount, reason); state.payments.put(payment.id, payment); state.changed();
    }
    private static long cappedAdd(long before, long amount) { return before > Long.MAX_VALUE - amount ? Long.MAX_VALUE : before + amount; }
    private static void prune(CommerceState state) {
        boolean changed = state.pruneClaimedLots();
        changed |= state.orders.values().removeIf(o -> o.status == OrderStatus.CLAIMED);
        // Retain recent sponsor history; completed contracts can only be pruned after their cooldown window.
        if (state.pendingCycle >= 60) changed |= state.contracts.values().removeIf(c -> c.status != ContractStatus.ACTIVE && state.pendingCycle - c.createdCycle > 60);
        if (changed) state.changed();
    }
    static int activeOrders(CommerceState state, UUID specialist) { return (int) state.orders.values().stream().filter(o -> o.specialist.equals(specialist) && o.status == OrderStatus.WORKING).count(); }
    static boolean canWork(MinecraftServer server, SocietyHunterProfile profile) { return profile != null && profile.status == HunterLifeStatus.ACTIVE && !profile.retirementRequested && profile.injuryDaysRemaining <= 0 && profile.isOperationallyIdle(); }
    private static String profession(MinecraftServer server, SocietyHunterProfile profile) {
        var services = SocietyServices.state(server);
        if (services != null) {
            var person = services.life().person(profile.hunterId);
            if (person != null) return person.career().name();
        }
        return profile.staffRole == null ? "HUNTER" : profile.staffRole.toUpperCase(Locale.ROOT);
    }
    private static boolean specialist(MinecraftServer server, SocietyHunterProfile profile) { return List.of("BLACKSMITH", "ENCHANTER", "ALCHEMIST", "ENGINEER", "RESEARCHER").contains(profession(server,profile)); }
    static boolean canRepair(MinecraftServer server, SocietyHunterProfile profile) { return List.of("BLACKSMITH", "ENGINEER").contains(profession(server,profile)); }
    private static boolean canManage(MinecraftServer server, SocietyHunterProfile profile) { return List.of("ASSOCIATION", "CIVILIAN", "RESEARCHER").contains(profession(server,profile)); }
    private static boolean professionAllows(MinecraftServer server, SocietyHunterProfile specialist, ItemStack output) {
        String career = profession(server,specialist);
        boolean equipment = weapon(output) || output.getItem() instanceof ArmorItem || output.getItem() instanceof ShieldItem || output.getItem() instanceof DiggerItem;
        if (career.equals("BLACKSMITH")) return equipment;
        if (career.equals("ENGINEER")) return !equipment;
        if (career.equals("ALCHEMIST")) return output.getItem() instanceof net.minecraft.world.item.PotionItem || output.has(net.minecraft.core.component.DataComponents.FOOD);
        if (career.equals("ENCHANTER")) return output.isEnchanted() || output.is(net.minecraft.world.item.Items.BOOK) || output.is(net.minecraft.world.item.Items.ENCHANTED_BOOK);
        return career.equals("RESEARCHER") && !equipment;
    }
    private static boolean roleCompatible(SocietyHunterProfile hunter, ItemStack stack) {
        // Our autonomous auction bids and equip choices must not promote an
        // unverified new weapon family. This is not a grade or ownership cap.
        if(NativeMeleeLoadouts.expandedMelee(stack))return NativeMeleeLoadouts.allows(hunter, stack);
        if(com.huntersandgates.equipment.RangedWeaponContent.isRangedWeapon(stack))return false;
        String role = hunter.hunterClass == null ? "" : hunter.hunterClass.toLowerCase(Locale.ROOT);
        if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) return role.contains("archer") || role.contains("ranger");
        return !role.contains("healer") && !role.contains("mage");
    }
    private static boolean weapon(ItemStack stack) { return recognizedMarketWeapon(stack); }
    /** Exact first-party type check; manufacturing intermediates are not combat loadouts. */
    public static boolean recognizedMarketWeapon(ItemStack stack) {
        if(stack==null||stack.isEmpty())return false;
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        String key=id.toString();
        if(com.nexshey.huntersociety.equipment.HunterEquipmentManager.isNaturallyBlocked(key)
                ||com.nexshey.huntersociety.equipment.HunterEquipmentManager.isRenderUnsafe(key))return false;
        if(id.getNamespace().equals("huntersgates"))return GearProfiles.find(stack).filter(GearProfiles.Profile::weapon).isPresent();
        if (stack.getItem() instanceof SwordItem || stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) return true;
        String path = id.getPath();
        return path.contains("sword") || path.contains("dagger") || path.contains("spear") || path.contains("katana");
    }
    /**
     * Read-only selection from actual paid stored lots for an authenticated loaded NPC.
     * No bid, physical equip, replacement of native armor, or lot mutation occurs here.
     */
    public static java.util.Optional<UUID> preferredStoredArmor(HunterEntity hunter,EquipmentSlot slot){
        if(hunter==null||!hunter.isAlive()||!(hunter.level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||!HunterPresenceManager.isSocietyCombatant(hunter)
                ||!com.huntersandgates.equipment.NpcArmorPreference.supportedSlot(slot))return java.util.Optional.empty();
        var services=SocietyServices.state(level.getServer());
        if(services==null)return java.util.Optional.empty();
        var data=HunterSocietySavedData.get(level.getServer().overworld());
        var profile=HunterPresenceManager.profileFor(data,hunter);
        if(!canWork(level.getServer(),profile))return java.util.Optional.empty();
        ItemStack current=hunter.getItemBySlot(slot);
        Owner owner=Owner.hunter(profile.hunterId);
        Lot preferred=null;double best=0;
        for(Lot lot:services.commerce().lots.values()){
            if(lot.equipped||lot.armorViewEntity!=null||lot.status!=LotStatus.STORED||!lot.owner.equals(owner))continue;
            ItemStack candidate=decode(lot.stack,level.getServer());
            if(!com.huntersandgates.equipment.NpcArmorPreference.prefers(candidate,current,slot))continue;
            var id=BuiltInRegistries.ITEM.getKey(candidate.getItem()).toString();
            if(com.nexshey.huntersociety.equipment.HunterEquipmentManager.isRenderUnsafe(id)
                    ||marketValue(candidate,data)<=0)continue;
            double score=com.huntersandgates.equipment.NpcArmorPreference.score(candidate,slot);
            if(preferred==null||score>best||score==best&&lot.id.compareTo(preferred.id)<0){
                preferred=lot;best=score;
            }
        }
        return preferred==null?java.util.Optional.empty():java.util.Optional.of(preferred.id);
    }

    private static Lot equippedLot(CommerceState state,Owner owner,Lot except){
        for(Lot lot:state.lots.values())
            if(lot!=except&&lot.equipped&&lot.armorSlot.isEmpty()&&lot.status==LotStatus.STORED&&lot.owner.equals(owner))return lot;
        return null;
    }
    /** Restrict the new preference rule to known native swords, not unverified weapon families. */
    private static boolean comparableSword(ItemStack stack){
        if(stack.isEmpty()||stack.getCount()!=1||!stack.isDamageableItem()||!(stack.getItem() instanceof SwordItem))return false;
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("minecraft")||GearProfiles.find(stack).filter(GearProfiles.Profile::weapon).isPresent();
    }
    private static double mainHandAttribute(ItemStack stack,Holder<Attribute> attribute,double base){
        double value=base,baseScale=0,totalScale=1;
        for(var entry:stack.getAttributeModifiers().modifiers()){
            if(!entry.attribute().equals(attribute)||!entry.slot().test(EquipmentSlot.MAINHAND))continue;
            double amount=entry.modifier().amount();
            if(!Double.isFinite(amount))return 0;
            switch(entry.modifier().operation()){
                case ADD_VALUE -> value+=amount;
                case ADD_MULTIPLIED_BASE -> baseScale+=amount;
                case ADD_MULTIPLIED_TOTAL -> totalScale*=1+amount;
            }
        }
        double result=value*(1+baseScale)*totalScale;
        return Double.isFinite(result)?Math.clamp(result,0,1024):0;
    }
    /** Preference heuristic only: native melee attributes and wear, not a second combat engine. */
    private static double swordPreference(ItemStack stack){
        if(!comparableSword(stack))return 0;
        double damage=mainHandAttribute(stack,Attributes.ATTACK_DAMAGE,1);
        double speed=mainHandAttribute(stack,Attributes.ATTACK_SPEED,4);
        double condition=Math.clamp(1D-(double)stack.getDamageValue()/stack.getMaxDamage(),0,1);
        if(condition<=0)return 0;
        return damage*Math.sqrt(speed)*(.5+.5*condition);
    }
    private static boolean prefersSword(ItemStack candidate,ItemStack current){
        if(!comparableSword(candidate)||!comparableSword(current))return false;
        // Unknown contextual enchantment advantages are not discarded for a guessed upgrade.
        if(current.isEnchanted()&&!net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentsForCrafting(current)
                .equals(net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentsForCrafting(candidate)))return false;
        double offered=swordPreference(candidate),owned=swordPreference(current);
        return offered>owned*1.05&&offered>0;
    }
    /** Save the sole old lot and detach its loaded physical view before selecting another.
     * An unloaded prior presence is intentionally deferred rather than duplicated on rejoin. */
    private static boolean prepareOwnedUpgrade(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
            SocietyHunterProfile profile,Lot previous,ItemStack candidate){
        if(profile.presenceEntityId==null)return true;
        HunterEntity hunter=null;
        for(ServerLevel level:server.getAllLevels()){
            Entity found=level.getEntity(profile.presenceEntityId);
            if(found instanceof HunterEntity actual){hunter=actual;break;}
        }
        if(hunter==null||!hunter.isAlive()||!HunterPresenceManager.isSocietyCombatant(hunter)
                ||HunterPresenceManager.profileFor(data,hunter)!=profile)return false;
        var persistent=hunter.getPersistentData();
        if(!persistent.hasUUID(OWNED_VIEW)&&!hunter.getMainHandItem().isEmpty()){
            // The native manager may have drawn its default view before our tick.
            applyOwnedEquipment(hunter);
            if(!persistent.hasUUID(OWNED_VIEW))return false;
        }
        if(persistent.hasUUID(OWNED_VIEW)){
            if(!previous.id.equals(persistent.getUUID(OWNED_VIEW)))return false;
            captureOwnedEquipment(hunter,false);
            if(previous.status!=LotStatus.STORED||!previous.equipped||!persistent.hasUUID(OWNED_VIEW)
                    ||!prefersSword(candidate,decode(previous.stack,server)))return false;
            captureOwnedEquipment(hunter,true);
            hunter.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        }
        return previous.equipped&&previous.status==LotStatus.STORED;
    }

    /** Positive base appraisal only; regional pressure cannot revive a forbidden quote. */
    public static long regionalMarketValue(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                           Owner actor,ItemStack stack,long cycle){
        long base=marketValue(stack,data);
        return base<=0?0:RegionalAuctionMarket.capture(server,state,cycle).quote(actor,stack,base);
    }
    /** Read-only ordinary market appraisal; no stock, currency, or ownership mutation. */
    public static long marketValue(ItemStack stack,HunterSocietySavedData data){
        if(stack==null||stack.isEmpty()||data==null||OwnedArmor.hasViewToken(stack))return 0;
        var reviewed=EquipmentMarketValue.appraisal(stack,anchor->HunterMarketManager.resaleValue(anchor,data.hunterMarketState()));
        return reviewed.isPresent()?reviewed.getAsLong():nativeValue(stack,data);
    }
    private static boolean sameItem(Lot lot, ItemStack stack, MinecraftServer server) { return decode(lot.stack,server).is(stack.getItem()); }
    private static long nativeValue(ItemStack stack, HunterSocietySavedData data) { return Math.clamp(HunterMarketManager.resaleValue(stack, data.hunterMarketState()), 1, CommerceState.MAX_PRICE); }
    private static CompoundTag encode(ItemStack stack, MinecraftServer server) { return (CompoundTag) stack.save(server.registryAccess()); }
    private static ItemStack decode(CompoundTag tag, MinecraftServer server) { return tag.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(server.registryAccess(), tag); }
    private static String name(ItemStack stack) { return trim(stack.getHoverName().getString(), 160); }
    private static String safeName(SocietyHunterProfile profile) { return trim(profile.name == null ? "Hunter" : profile.name, 160); }
    private static String trim(String value, int length) { return value.substring(0, Math.min(value.length(), length)); }
    private static int emptySlot(ServerPlayer player) { var slots = emptySlots(player); return slots.isEmpty() ? -1 : slots.getFirst(); }
    private static List<Integer> emptySlots(ServerPlayer player) { var slots = new ArrayList<Integer>(); for(int i=0;i<player.getInventory().items.size();i++) if(player.getInventory().getItem(i).isEmpty()) slots.add(i); return slots; }
    private static void thread(MinecraftServer server) { if (server == null || !server.isSameThread()) throw new IllegalStateException("Commerce requires the authoritative server thread"); }
    private static Result fail(String text) { return new Result(false,text,null); }
    private static Result ok(String text, UUID id) { return new Result(true,text,id); }
}
