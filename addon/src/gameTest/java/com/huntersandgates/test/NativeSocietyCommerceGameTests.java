package com.huntersandgates.test;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.combat.HunterCombatRelationManager;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Native wallets, actual items, transformed native draw/sheath and the real society save owner. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCommerceGameTests {
    private static final String BATCH="huntersgates_society_commerce";

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void fundedBidsConserveNativeGoldAndExactItemAcrossSave(GameTestHelper helper)throws Exception {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)) {
            seller.state().golds=10_000;
            ItemStack original=markedSword();seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,2);
            helper.assertTrue(opened.ok()&&seller.player.getMainHandItem().isEmpty(),"Auction consumes the actual original held stack into escrow");
            var first=f.hunter("First funded bidder",1000);var second=f.hunter("Second funded bidder",1000);
            helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,first.hunterId,opened.id(),20).ok()&&first.marketGold==980,
                    "First real NPC bid deducts exactly its price from the native wallet");
            helper.assertTrue(!CommerceService.bidHunter(f.server,f.data,f.state,second.hunterId,opened.id(),20).ok()&&second.marketGold==1000,
                    "An underbid neither moves the lot nor charges the bidder");
            helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,second.hunterId,opened.id(),30).ok()&&second.marketGold==970,
                    "The next valid NPC bid has real funds in escrow");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            var lot=f.state.lot(opened.id());
            helper.assertTrue(first.marketGold==1000&&second.marketGold==970&&lot.owner.equals(CommerceState.Owner.hunter(second.hunterId))
                            &&lot.status==CommerceState.LotStatus.STORED&&lot.bid==0&&lot.bidder==null,
                    "Settlement refunds the displaced bidder once and transfers the sole exact lot to the winner");
            helper.assertTrue(ItemStack.matches(original,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                    "Auction transfer retains custom components and original damage, not just the item registry ID");
            helper.assertTrue(CommerceService.claimProceeds(seller.player,f.data,f.state).ok()&&PlayerGuildFunds.balance(seller.player)==10_030,
                    "The seller receives the funded price in the original native player wallet");
            helper.assertTrue(!CommerceService.claimProceeds(seller.player,f.data,f.state).ok()&&!CommerceService.bidHunter(f.server,f.data,f.state,first.hunterId,opened.id(),50).ok(),
                    "Neither claiming proceeds twice nor bidding on a settled auction replays payment");
            helper.assertTrue(PlayerGuildFunds.balance(seller.player)+first.marketGold+second.marketGold==12_000&&f.state.payments().isEmpty(),
                    "Total money is exactly conserved after both escrow deliveries");
            var tag=f.data.save(new CompoundTag(),helper.getLevel().registryAccess());
            HunterSocietySavedData restored=load(tag,helper.getLevel().registryAccess());
            var recovered=((SocietyServicesCarrier)(Object)restored).hg$getServices().commerce();
            helper.assertTrue(restored.getHunterProfile(second.hunterId).marketGold==970&&recovered.lot(opened.id()).owner.equals(lot.owner)
                            &&recovered.lot(opened.id()).stack.equals(lot.stack)&&recovered.payments().isEmpty(),
                    "Native balances, the original owned item and replay state survive one actual native save/load together");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    @SuppressWarnings("unchecked")
    public static void fundedRegionalAuctionCargoWaitsForLawfulTravelAndSurvivesReload(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var a=countries.country(0).cities().getFirst();var b=countries.country(1).cities().getFirst();
                var buyer=f.hunter("Regional cargo buyer",1000);
                countries.enroll(seller.player.getUUID(),true,"",a.x(),a.z(),true,null,f.cycle);
                countries.enroll(buyer.hunterId,false,"Test",b.x(),b.z(),true,null,f.cycle);
                var exact=markedSword();seller.player.setItemSlot(EquipmentSlot.MAINHAND,exact.copy());
                var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                helper.assertTrue(opened.ok(),"Actual lot is placed in regional custody");
                var lot=f.state.lot(opened.id());
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.CLOSED);
                helper.assertTrue(lot.stockCountry==0&&!CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,lot.id,20).ok()
                        &&buyer.marketGold==1000,"Closed route cannot fund a new NPC purchase");
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.COOPERATIVE);
                helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,lot.id,20).ok()
                        &&buyer.marketGold==980,"Existing native bid funds the lawful purchase");
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.CLOSED);
                CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
                helper.assertTrue(lot.status==CommerceState.LotStatus.IN_TRANSIT&&lot.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                        &&!lot.equipped&&lot.stockCountry==0&&lot.bid==0&&lot.freight==null
                        &&ItemStack.matches(exact,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                        "Existing funded sale settles once but the closed route retains the sole exact cargo");
                CommerceService.advance(f.server,f.data,f.state,f.cycle+5,8);
                helper.assertTrue(lot.status==CommerceState.LotStatus.IN_TRANSIT&&lot.freight==null&&lot.stockCountry==0,
                        "A closed border and elapsed days do not teleport the cargo");
                countries.diplomacy(0,1,com.huntersandgates.country.CountryModel.Relation.COOPERATIVE);
                CommerceService.advance(f.server,f.data,f.state,f.cycle+6,8);
                helper.assertTrue(lot.freight!=null&&lot.freight.workedDays()==1&&lot.status==CommerceState.LotStatus.IN_TRANSIT,
                        "One actual observed travel day advances the long route without equipping cargo");
                CompoundTag saved=f.state.toTag();
                var restored=CommerceState.fromTag(saved);
                helper.assertTrue(restored.lot(lot.id).freight.equals(lot.freight)&&saved.equals(restored.toTag()),
                        "The same cargo and exact partially completed leg survive serialization");
                var checkpoint=lot.freight;
                CommerceService.advance(f.server,f.data,f.state,f.cycle+6,8);
                helper.assertTrue(checkpoint.equals(lot.freight),"Repeating the native day cannot advance transit twice");
                for(long cycle=f.cycle+7;cycle<=f.cycle+12&&lot.status==CommerceState.LotStatus.IN_TRANSIT;cycle++)
                    CommerceService.advance(f.server,f.data,f.state,cycle,8);
                helper.assertTrue(lot.status==CommerceState.LotStatus.STORED&&lot.stockCountry==1&&lot.freight==null
                        &&buyer.marketGold==980&&ItemStack.matches(exact,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                        "Lawful arrival releases the purchased stack without charging or creating another item");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void regionalMarketUsesOnlyRealActiveFundedAuctionLots(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)) {
            var countries = com.huntersandgates.country.CountryServer.data(f.server).state();
            var citizen = countries.enroll(seller.player.getUUID(), true, "", seller.player.getX(), seller.player.getZ(),
                    true, null, f.cycle);
            int region = citizen.residence();
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, markedSword());
            var opened = CommerceService.openAuction(seller.player, f.data, f.state, 20, 2);
            helper.assertTrue(opened.ok(), "Actual item enters native escrow");
            var book = com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server, f.state, f.cycle);
            var entry = book.entries(region, 12).getFirst();
            helper.assertTrue(entry.units()==1 && entry.pressure().listedLots()==1 && entry.pressure().fundedLots()==0
                    && entry.pressure().percent()==100, "Real unbid lot supplies one item without invented demand");
            var bidder=f.hunter("Regional funded bidder",1000);
            helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,bidder.hunterId,opened.id(),20).ok(),
                    "Actual native money funds the bid");
            var funded=com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,f.cycle)
                    .entries(region,12).getFirst();
            helper.assertTrue(funded.pressure().fundedLots()==1 && funded.pressure().percent()==130 && bidder.marketGold==980,
                    "Only a funded native bid raises observed pressure");
            helper.assertTrue(com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,f.cycle+2)
                    .entries(region,12).isEmpty(), "Expired offers are not counted as available supply");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void auctionCancellationAndClaimCannotDuplicateOriginal(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper);var stranger=TestHunters.unawakened(helper)) {
            ItemStack original=markedSword();seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var opened=CommerceService.openAuction(seller.player,f.data,f.state,100,3);
            helper.assertTrue(opened.ok()&&!CommerceService.cancelAuction(stranger.player,f.data,f.state,opened.id()).ok()
                            &&!CommerceService.claimLot(stranger.player,f.data,f.state,opened.id()).ok(),
                    "Another real player cannot cancel or collect a seller's item");
            helper.assertTrue(CommerceService.cancelAuction(seller.player,f.data,f.state,opened.id()).ok()
                            &&CommerceService.claimLot(seller.player,f.data,f.state,opened.id()).ok(),
                    "An unbid auction returns the exact owned item to one inventory slot");
            helper.assertTrue(ItemStack.matches(original,seller.player.getMainHandItem())
                            &&!CommerceService.claimLot(seller.player,f.data,f.state,opened.id()).ok()
                            &&f.state.lot(opened.id()).stack.isEmpty(),
                    "Original components survive cancellation and the warehouse no longer has a redeemable copy");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void realNativeDrawSheathRetainsWearAndCannotRegrowBrokenItem(GameTestHelper helper)throws Exception {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)) {
            var buyer=f.hunter("Equipment bidder",1000);var lot=f.sellToNpc(seller,buyer,markedSword());
            var hunter=f.materialize(buyer);
            HunterEquipmentManager.setRaidReady(hunter,buyer);
            helper.assertTrue(ItemStack.matches(ItemStack.parseOptional(f.server.registryAccess(),lot.stack),hunter.getMainHandItem()),
                    "The transformed real native equipment drawer renders the exact acquired stack");
            hunter.getMainHandItem().setDamageValue(121);
            CompoundTag charged=new CompoundTag();charged.putString("serial","one-original");charged.putInt("remaining_charge",3);
            hunter.getMainHandItem().set(DataComponents.CUSTOM_DATA,CustomData.of(charged));
            CommerceService.applyOwnedEquipment(hunter);
            helper.assertTrue(hunter.getMainHandItem().getDamageValue()==121
                            &&ItemStack.parseOptional(f.server.registryAccess(),lot.stack).getDamageValue()==121,
                    "Post-tick sync captures actual wear instead of repairing it from an old saved snapshot");
            HunterEquipmentManager.clearHands(hunter);
            helper.assertTrue(hunter.getMainHandItem().isEmpty(),"The actual native sheath removes only the physical view");
            HunterEquipmentManager.setRaidReady(hunter,buyer);
            ItemStack exact=ItemStack.parseOptional(f.server.registryAccess(),lot.stack);
            helper.assertTrue(ItemStack.matches(exact,hunter.getMainHandItem())&&exact.getDamageValue()==121
                            &&exact.get(DataComponents.CUSTOM_DATA).copyTag().getInt("remaining_charge")==3,
                    "A real native redraw retains damage, consumed charges and custom ownership components");
            var decoded=CommerceState.fromTag(f.state.toTag());
            helper.assertTrue(decoded.lot(lot.id).stack.equals(lot.stack),"The mutable owned item survives a commerce checkpoint");
            buyer.mainWeaponId="minecraft:iron_sword";HunterEquipmentManager.setRaidReady(hunter,buyer);CommerceService.applyOwnedEquipment(hunter);
            helper.assertTrue(!lot.equipped&&lot.status==CommerceState.LotStatus.STORED&&ItemStack.matches(exact,ItemStack.parseOptional(f.server.registryAccess(),lot.stack))
                            &&hunter.getMainHandItem().is(Items.IRON_SWORD),
                    "A native loadout replacement stores the intact owned item instead of consuming it as a disarm");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);HunterEquipmentManager.setRaidReady(hunter,buyer);
            helper.assertTrue(lot.equipped&&ItemStack.matches(exact,hunter.getMainHandItem()),"The owned item remains usable after its native loadout replacement");
            hunter.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            HunterEquipmentManager.clearHands(hunter);
            helper.assertTrue(lot.status==CommerceState.LotStatus.CLAIMED&&lot.stack.isEmpty(),
                    "An item lost before the real native clearHands call is consumed before the view marker is removed");
            HunterEquipmentManager.setRaidReady(hunter,buyer);
            helper.assertTrue(lot.status==CommerceState.LotStatus.CLAIMED&&lot.stack.isEmpty()&&hunter.getMainHandItem().isEmpty(),
                    "A genuinely broken/consumed owned item is tombstoned instead of recreated by native draw");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void actualHunterDeathRetainsOneEstateItemAndNoPhysicalDuplicate(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)) {
            var buyer=f.hunter("Estate bidder",1000);var lot=f.sellToNpc(seller,buyer,markedSword());
            var hunter=f.materialize(buyer);HunterEquipmentManager.setRaidReady(hunter,buyer);
            hunter.getMainHandItem().setDamageValue(141);var box=hunter.getBoundingBox().inflate(6);
            hunter.setInvulnerable(false);hunter.invulnerableTime=0;
            hunter.hurt(hunter.damageSources().genericKill(),Float.MAX_VALUE);
            helper.assertTrue(!hunter.isAlive(),"The actual loaded native hunter dies in the fixture");
            helper.assertTrue(ItemStack.parseOptional(f.server.registryAccess(),lot.stack).getDamageValue()==141
                            &&helper.getLevel().getEntitiesOfClass(ItemEntity.class,box,item->item.getItem().has(DataComponents.CUSTOM_DATA)
                            &&"one-original".equals(item.getItem().get(DataComponents.CUSTOM_DATA).copyTag().getString("serial"))).isEmpty(),
                    "Death captures final wear and removes the equipment view before loot, retaining one estate-owned original");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void repairUsesNativeMaterialRealLaborAndPreservesComponents(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            customer.state().golds=10_000;var smith=f.hunter("Paid smith",100);
            helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Native identity adopts specialist career");
            ItemStack original=markedSword();customer.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            customer.player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.DIAMOND,1));
            var ordered=CommerceService.commissionRepair(customer.player,f.data,f.state,smith.hunterId);
            helper.assertTrue(ordered.ok()&&customer.player.getMainHandItem().isEmpty()&&customer.player.getOffhandItem().isEmpty(),
                    "Repair removes the real damaged sword and its actual native diamond repair material");
            var order=f.state.order(ordered.id());long cost=order.fee;
            helper.assertTrue(PlayerGuildFunds.balance(customer.player)==10_000-cost&&smith.marketGold==100,
                    "Labor fee is reserved, not minted or paid before work");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            helper.assertTrue(order.status==CommerceState.OrderStatus.READY&&order.inputs.isEmpty()&&smith.marketGold==100+cost,
                    "A finite completed work day consumes escrowed material and pays the real specialist once");
            long total=smith.marketGold+PlayerGuildFunds.balance(customer.player);
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            helper.assertTrue(smith.marketGold+PlayerGuildFunds.balance(customer.player)==total
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,ordered.id()).ok(),
                    "Repeating the same day cannot replay fee payment, and the owner collects the result");
            ItemStack repaired=customer.player.getMainHandItem();
            helper.assertTrue(repaired.getDamageValue()==0&&repaired.get(DataComponents.CUSTOM_DATA).equals(original.get(DataComponents.CUSTOM_DATA))
                            &&!CommerceService.claimOrder(customer.player,f.data,f.state,ordered.id()).ok(),
                    "Repair changes damage only, preserves original custom components and yields exactly one collectable item");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void nativeCraftingCommissionConsumesIngredientsAndPaysOnlyAfterWork(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            customer.state().golds=10_000;var smith=f.hunter("Recipe smith",50);
            LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH);
            customer.player.getInventory().setItem(0,new ItemStack(Items.IRON_INGOT,2));
            customer.player.getInventory().setItem(1,new ItemStack(Items.STICK,1));
            var result=CommerceService.commissionRecipe(customer.player,f.data,f.state,smith.hunterId,ResourceLocation.withDefaultNamespace("iron_sword"));
            helper.assertTrue(result.ok()&&customer.player.getInventory().getItem(0).isEmpty()&&customer.player.getInventory().getItem(1).isEmpty(),
                    "The actual native recipe matches and consumes two iron ingots plus one stick into escrow");
            var order=f.state.order(result.id());
            for(int day=1;day<=order.requiredWork;day++)CommerceService.advance(f.server,f.data,f.state,f.cycle+day,8);
            helper.assertTrue(order.status==CommerceState.OrderStatus.READY&&smith.marketGold==50+order.fee
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,result.id()).ok()
                            &&customer.player.getMainHandItem().is(Items.IRON_SWORD),
                    "The registered recipe's result appears only after its materials and finite paid work are consumed");
            helper.assertTrue(smith.xp==0,"Professional work does not mint combat XP through a second progression owner");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void masterworkRequiresExtraRealMaterialsAndCompletesOnlyOnce(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            customer.state().golds=10_000;
            var smith=f.hunter("Masterwork smith",50);
            LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH);
            var life=SocietyServices.state(f.server).life();
            smith.professionalReputation=85;
            var recipe=ResourceLocation.withDefaultNamespace("iron_sword");
            var inventory=customer.player.getInventory();
            inventory.setItem(0,new ItemStack(Items.IRON_INGOT,4));
            inventory.setItem(1,new ItemStack(Items.STICK));
            helper.assertTrue(!CommerceService.quoteMasterwork(customer.player,f.data,f.state,smith.hunterId,recipe).available(),
                    "Native reputation without recorded professional work does not unlock masterwork");
            // Controlled historical work-day fixture: not a gameplay award or world-clock advance.
            for(int day=0;day<60;day++)
                helper.assertTrue(life.recordProfessionalWork(smith.hunterId,f.cycle+day),"Distinct fixture work-day evidence");
            inventory.setItem(0,new ItemStack(Items.IRON_INGOT,3));
            helper.assertTrue(!CommerceService.commissionMasterwork(customer.player,f.data,f.state,smith.hunterId,recipe).ok()
                            &&inventory.getItem(0).getCount()==3&&inventory.getItem(1).getCount()==1
                            &&PlayerGuildFunds.balance(customer.player)==10_000&&f.state.orders().isEmpty(),
                    "Missing extra repair material leaves actual inventory and native payment unchanged");
            inventory.setItem(0,new ItemStack(Items.IRON_INGOT,4));
            var ordinary=CommerceService.quoteRecipe(customer.player,f.data,f.state,smith.hunterId,recipe);
            var quote=CommerceService.quoteMasterwork(customer.player,f.data,f.state,smith.hunterId,recipe);
            helper.assertTrue(ordinary.available()&&quote.available()&&quote.days()==ordinary.days()+2
                            &&quote.fee()>ordinary.fee(),"Masterwork quotes actual extra labor, not a free equipment bonus");
            var accepted=CommerceService.commissionMasterwork(customer.player,f.data,f.state,smith.hunterId,recipe);
            helper.assertTrue(accepted.ok()&&inventory.getItem(0).isEmpty()&&inventory.getItem(1).isEmpty()
                            &&PlayerGuildFunds.balance(customer.player)==10_000-quote.fee(),
                    "Four iron ingots, one stick and quoted native gold enter real escrow");
            var order=f.state.order(accepted.id());
            helper.assertTrue(order.inputs.size()==5&&order.outputs.size()==1
                            &&!CommerceService.claimOrder(customer.player,f.data,f.state,accepted.id()).ok(),
                    "Unfinished masterwork remains in the existing commission escrow");
            var restored=CommerceState.fromTag(f.state.toTag()).order(order.id);
            var preview=ItemStack.parseOptional(f.server.registryAccess(),restored.outputs.getFirst());
            int base=new ItemStack(Items.IRON_SWORD).getMaxDamage();
            helper.assertTrue(preview.is(Items.IRON_SWORD)&&preview.getMaxDamage()==base+base*15/100
                            &&preview.getDamageValue()==0&&!preview.isEnchanted()
                            &&preview.getHoverName().getString().contains("Masterwork"),
                    "Saved ordinary equipment carries the bounded durability improvement and visible technique label");
            helper.assertTrue(CommerceService.cancelOrder(customer.player,f.data,f.state,accepted.id()).ok()
                            &&CommerceService.claimProceeds(customer.player,f.data,f.state).ok()
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,accepted.id()).ok()
                            &&PlayerGuildFunds.balance(customer.player)==10_000,
                    "Cancellation restores all original material and unused labor escrow, not the improved output");
            int iron=inventory.items.stream().filter(i->i.is(Items.IRON_INGOT)).mapToInt(ItemStack::getCount).sum();
            int sticks=inventory.items.stream().filter(i->i.is(Items.STICK)).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(iron==4&&sticks==1&&inventory.items.stream().noneMatch(i->i.is(Items.IRON_SWORD)),
                    "Cancellation conserves the exact original ingredient counts without producing equipment");
            var second=CommerceService.commissionMasterwork(customer.player,f.data,f.state,smith.hunterId,recipe);
            helper.assertTrue(second.ok(),"Recovered ingredients can fund a new independent commission");
            var working=f.state.order(second.id());
            for(int day=1;day<=working.requiredWork;day++)
                CommerceService.advance(f.server,f.data,f.state,f.cycle+day,8);
            helper.assertTrue(working.status==CommerceState.OrderStatus.READY&&smith.marketGold==50+working.fee
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,second.id()).ok()
                            &&!CommerceService.claimOrder(customer.player,f.data,f.state,second.id()).ok(),
                    "Finite work pays once and produces one claimable equipment stack");
            var finished=customer.player.getMainHandItem();
            helper.assertTrue(finished.is(Items.IRON_SWORD)&&finished.getMaxDamage()==base+base*15/100
                            &&inventory.items.stream().filter(i->i.is(Items.IRON_SWORD)).mapToInt(ItemStack::getCount).sum()==1
                            &&smith.xp==0,
                    "Exactly one improved sword is delivered with no extra combat progression");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void signatureDesignRequiresDistinctCompletedMasterworks(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            customer.state().golds=100_000;
            var smith=f.hunter("Signature smith",50);
            LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH);
            smith.professionalReputation=85;
            var life=SocietyServices.state(f.server).life();
            for(int day=0;day<60;day++)
                helper.assertTrue(life.recordProfessionalWork(smith.hunterId,f.cycle+day),"Seed distinct fixture work-day evidence");
            var recipe=ResourceLocation.withDefaultNamespace("iron_sword");
            var inv=customer.player.getInventory();
            inv.setItem(0,new ItemStack(Items.IRON_INGOT,8));
            inv.setItem(1,new ItemStack(Items.STICK,2));
            helper.assertTrue(!CommerceService.quoteSignature(customer.player,f.data,f.state,smith.hunterId,recipe).available(),
                    "A qualified master cannot sell an undiscovered design");
            var first=CommerceService.commissionMasterwork(customer.player,f.data,f.state,smith.hunterId,recipe);
            var sameDay=CommerceService.commissionMasterwork(customer.player,f.data,f.state,smith.hunterId,recipe);
            helper.assertTrue(first.ok()&&sameDay.ok(),"Two distinct paid orders reserve real ingredients");
            var saved=f.state.toTag();
            helper.assertTrue(saved.equals(CommerceState.fromTag(saved).toTag()),
                    "Pending studies round-trip with their exact recipe and item identities");
            long day=f.cycle+60;
            var a=f.state.order(first.id());var b=f.state.order(sameDay.id());
            for(int work=0;work<a.requiredWork;work++){
                for(int pass=0;pass<2;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                day++;
            }
            helper.assertTrue(a.status==CommerceState.OrderStatus.READY&&b.status==CommerceState.OrderStatus.READY
                            &&a.lastWorkCycle==b.lastWorkCycle&&f.state.learnedDesigns(smith.hunterId).isEmpty(),
                    "Parallel completed orders on one day cannot unlock a signature");
            var key=new com.huntersandgates.society.commerce.MasterworkDesigns.Key(smith.hunterId,recipe.toString(),"minecraft:iron_sword");
            var ledger=com.huntersandgates.society.commerce.MasterworkDesigns.load(f.state.toTag().getByteArray("masterwork_designs"));
            helper.assertTrue(ledger.evidence(key).completions()==1,"Only one completion on the same day is counted");
            for(int expected=2;expected<=3;expected++){
                inv.setItem(0,new ItemStack(Items.IRON_INGOT,4));inv.setItem(1,new ItemStack(Items.STICK));
                var paid=CommerceService.commissionMasterwork(customer.player,f.data,f.state,smith.hunterId,recipe);
                helper.assertTrue(paid.ok(),"Further research consumes full ordinary masterwork escrow");
                var order=f.state.order(paid.id());
                for(int work=0;work<order.requiredWork;work++){
                    for(int pass=0;pass<f.state.orders().size();pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                    day++;
                }
                helper.assertTrue(order.status==CommerceState.OrderStatus.READY,"Actual paid labor finished");
                var checkpoint=f.state.toTag();
                var book=com.huntersandgates.society.commerce.MasterworkDesigns.load(checkpoint.getByteArray("masterwork_designs"));
                helper.assertTrue(book.evidence(key).completions()==expected&&book.unlocked(key)==(expected==3)
                                &&checkpoint.equals(CommerceState.fromTag(checkpoint).toTag()),
                        "Distinct completion receipts and unlock state survive save/reload");
            }
            inv.setItem(0,new ItemStack(Items.IRON_INGOT,6));inv.setItem(1,new ItemStack(Items.STICK));
            var quote=CommerceService.quoteSignature(customer.player,f.data,f.state,smith.hunterId,recipe);
            var normal=CommerceService.quoteRecipe(customer.player,f.data,f.state,smith.hunterId,recipe);
            helper.assertTrue(quote.available()&&normal.available()&&quote.days()==normal.days()+4,
                    "A learned design is a separately funded four-extra-day commission");
            var signature=CommerceService.commissionSignature(customer.player,f.data,f.state,smith.hunterId,recipe);
            helper.assertTrue(signature.ok()&&inv.getItem(0).isEmpty()&&inv.getItem(1).isEmpty(),
                    "Signature consumes six iron ingots and one stick into native escrow");
            var order=f.state.order(signature.id());
            for(int work=0;work<order.requiredWork;work++){
                for(int pass=0;pass<f.state.orders().size();pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                day++;
            }
            helper.assertTrue(order.status==CommerceState.OrderStatus.READY
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,signature.id()).ok()
                            &&!CommerceService.claimOrder(customer.player,f.data,f.state,signature.id()).ok(),
                    "Signature delivery is a single existing escrow claim");
            var result=customer.player.getMainHandItem();int base=new ItemStack(Items.IRON_SWORD).getMaxDamage();
            helper.assertTrue(result.is(Items.IRON_SWORD)&&result.getMaxDamage()==base+base/4
                            &&result.getHoverName().getString().contains("Signature Masterwork")
                            &&smith.xp==0&&f.state.learnedDesigns(smith.hunterId).size()==1,
                    "The learned technique improves durability once without a new rarity or XP award");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    @SuppressWarnings("unchecked")
    public static void npcWorkshopPreservesActualAuctionStockWalletAndItemIdentity(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var buyer=f.hunter("Independent workshop customer",10_000_000);
                var smith=f.hunter("Local repair blacksmith",50);
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Real workshop career");
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                countries.enroll(buyer.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                countries.enroll(smith.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                f.state.autonomousWorkshops(true);
                var original=markedSword();original.setDamageValue(original.getMaxDamage()*3/5);
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
                var a=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.DIAMOND,5));
                var b=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                helper.assertTrue(a.ok()&&b.ok()&&seller.player.getMainHandItem().isEmpty(),"Exact worn equipment and ordinary supply enter native escrow");
                helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,a.id(),20).ok()
                                &&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,b.id(),20).ok(),
                        "Real buyer gold funds both lots");
                long day=f.cycle+1;
                for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                var equipment=f.state.lot(a.id());var material=f.state.lot(b.id());
                helper.assertTrue(equipment.status==CommerceState.LotStatus.STORED&&material.status==CommerceState.LotStatus.STORED
                                &&equipment.stockCountry==0&&material.stockCountry==0&&buyer.marketGold==9_999_960,
                        "Funded regional purchase delivers the two original lots without another debit");
                f.state.autonomousWorkshops(false);
                helper.assertTrue(!CommerceService.commissionNpcRepair(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,a.id(),b.id(),day).ok(),
                        "Default-off policy rejects new NPC workshop work");
                f.state.autonomousWorkshops(true);
                var orderResult=CommerceService.commissionNpcRepair(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,a.id(),b.id(),day);
                helper.assertTrue(orderResult.ok(),"The exact local owned lots qualify for a funded repair");
                var order=f.state.order(orderResult.id());var repair=order.npcRepair();long funded=buyer.marketGold;
                helper.assertTrue(order.customer.equals(CommerceState.Owner.hunter(buyer.hunterId))
                                &&order.inputs.isEmpty()&&order.outputs.isEmpty()
                                &&equipment.status==CommerceState.LotStatus.IN_WORKSHOP&&material.status==CommerceState.LotStatus.IN_WORKSHOP
                                &&funded==9_999_960-order.fee&&!CommerceService.claimOrder(seller.player,f.data,f.state,order.id).ok(),
                        "One native fee and two exclusive lot reservations; no copied inventory or player claim");
                helper.assertTrue(!CommerceService.commissionNpcRepair(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,a.id(),b.id(),day).ok()
                                &&buyer.marketGold==funded,"Repeated booking cannot spend the same stock or fee twice");
                var saved=f.state.toTag();
                helper.assertTrue(saved.equals(CommerceState.fromTag(saved).toTag()),"Funded NPC repair persists exact custody and typed customer");
                var broken=saved.copy();broken.put("orders",new net.minecraft.nbt.ListTag());
                boolean rejected=false;try{CommerceState.fromTag(broken);}catch(IllegalArgumentException expected){rejected=true;}
                helper.assertTrue(rejected,"An orphaned workshop reservation is rejected instead of releasing property twice");
                f.state.autonomousWorkshops(false);
                for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(order.status==CommerceState.OrderStatus.WORKING&&smith.marketGold==50,"Booking day is not a completed work day");
                for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day+1,8);
                var expected=original.copy();expected.setDamageValue(repair.toDamage());
                helper.assertTrue(equipment.status==CommerceState.LotStatus.STORED&&material.status==CommerceState.LotStatus.STORED
                                &&ItemStack.matches(expected,ItemStack.parseOptional(f.server.registryAccess(),equipment.stack))
                                &&ItemStack.parseOptional(f.server.registryAccess(),material.stack).getCount()==5-repair.units()
                                &&buyer.marketGold==funded&&smith.marketGold==50+order.fee
                                &&order.status==CommerceState.OrderStatus.CLAIMED&&smith.xp==0,
                        "Existing funded work completes despite policy pause: exact item, finite consumed materials and one paid fee");
                var settled=f.state.toTag();
                for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day+1,8);
                helper.assertTrue(ItemStack.matches(expected,ItemStack.parseOptional(f.server.registryAccess(),equipment.stack))
                                &&smith.marketGold==50+order.fee&&buyer.marketGold==funded
                                &&CommerceState.fromTag(settled).lot(a.id()).stack.equals(equipment.stack),
                        "Replaying the work day or reading the saved item cannot pay or repair again");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    @SuppressWarnings("unchecked")
    public static void npcCraftConsumesRealRecipeInputsAndDeliversOneOwnedProduct(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var buyer=f.hunter("Independent crafting customer",10_000_000);
                buyer.mainWeaponId="minecraft:wooden_sword";buyer.weaponLoadoutAssigned=true;
                var smith=f.hunter("Crafting blacksmith",50);
                var replacement=f.hunter("Replacement crafting blacksmith",50);
                smith.professionalReputation=0;replacement.professionalReputation=0;
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH)
                                &&LifeService.changeCareer(f.server,replacement.hunterId,LifeState.Career.BLACKSMITH),
                        "Both real native providers have the required profession");
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                for(var p:List.of(buyer,smith,replacement))
                    countries.enroll(p.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                f.state.autonomousWorkshops(true);
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_INGOT,4));
                var a=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STICK,3));
                var b=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                helper.assertTrue(a.ok()&&b.ok()&&seller.player.getMainHandItem().isEmpty()
                                &&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,a.id(),20).ok()
                                &&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,b.id(),20).ok(),
                        "Two actual ingredient stacks enter regional custody through funded auctions");
                f.state.autonomousWorkshops(false);
                long day=f.cycle+1;
                for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                var metal=f.state.lot(a.id());var wood=f.state.lot(b.id());
                helper.assertTrue(metal.status==CommerceState.LotStatus.STORED&&wood.status==CommerceState.LotStatus.STORED
                                &&metal.stockCountry==0&&wood.stockCountry==0&&buyer.marketGold==9_999_960,
                        "The buyer owns the exact local supplies without any new stock source");
                f.state.autonomousWorkshops(true);
                var beforeMetal=metal.stack.copy();var beforeWood=wood.stack.copy();
                var first=CommerceService.commissionNpcCraft(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,metal.id,wood.id,day);
                helper.assertTrue(first.ok(),"Actual registered ordinary iron-sword recipe is accepted");
                var canceled=f.state.order(first.id());
                helper.assertTrue(canceled.npcCraft()!=null&&metal.status==CommerceState.LotStatus.IN_WORKSHOP
                                &&wood.status==CommerceState.LotStatus.IN_WORKSHOP&&canceled.inputs.isEmpty()&&canceled.outputs.isEmpty()
                                &&buyer.marketGold==9_999_960-canceled.fee,
                        "One paid order reserves both original lots without creating a speculative item");
                var checkpoint=f.state.toTag();
                helper.assertTrue(checkpoint.equals(CommerceState.fromTag(checkpoint).toTag()),
                        "The actual native stock, typed owner and crafting reservation round-trip");
                helper.assertTrue(!CommerceService.commissionNpcCraft(f.server,f.data,f.state,buyer.hunterId,replacement.hunterId,metal.id,wood.id,day).ok()
                                &&!CommerceService.claimOrder(seller.player,f.data,f.state,canceled.id).ok(),
                        "Neither a competing booking nor a player claim can consume reserved NPC stock");
                // Controlled retirement fixture, not an earned live retirement event.
                smith.status=HunterLifeStatus.RETIRED;
                f.state.autonomousWorkshops(false);
                day++;
                for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(canceled.status==CommerceState.OrderStatus.CLAIMED&&buyer.marketGold==9_999_960
                                &&smith.marketGold==50&&metal.status==CommerceState.LotStatus.STORED
                                &&wood.status==CommerceState.LotStatus.STORED&&metal.stack.equals(beforeMetal)&&wood.stack.equals(beforeWood),
                        "Closed workshop refunds the fee and returns exact unconsumed materials");
                f.state.autonomousWorkshops(true);
                var second=CommerceService.commissionNpcCraft(f.server,f.data,f.state,buyer.hunterId,replacement.hunterId,metal.id,wood.id,day);
                helper.assertTrue(second.ok(),"Returned property can fund a distinct lawful commission");
                var order=f.state.order(second.id());long funded=buyer.marketGold;
                f.state.autonomousWorkshops(false);
                for(int work=1;work<=order.requiredWork;work++){
                    for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                    if(work<order.requiredWork)helper.assertTrue(order.status==CommerceState.OrderStatus.WORKING
                                    &&metal.stack.equals(beforeMetal)&&wood.stack.equals(beforeWood),
                            "Intermediate labor cannot consume materials or release the product");
                }
                var products=f.state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                        &&l.status==CommerceState.LotStatus.STORED&&!l.stack.isEmpty()
                        &&ItemStack.parseOptional(f.server.registryAccess(),l.stack).is(Items.IRON_SWORD)).toList();
                helper.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&products.size()==1
                                &&ItemStack.matches(new ItemStack(Items.IRON_SWORD),ItemStack.parseOptional(f.server.registryAccess(),products.getFirst().stack))
                                &&ItemStack.parseOptional(f.server.registryAccess(),metal.stack).getCount()==2
                                &&ItemStack.parseOptional(f.server.registryAccess(),wood.stack).getCount()==2
                                &&buyer.marketGold==funded&&replacement.marketGold==50+order.fee&&replacement.xp==0,
                        "Only two iron ingots and one stick are consumed, one ordinary item is delivered, and labor is paid once");
                for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day+order.requiredWork,8);
                helper.assertTrue(f.state.lot(products.getFirst().id)!=null&&replacement.marketGold==50+order.fee
                                &&buyer.marketGold==funded&&CommerceState.fromTag(f.state.toTag()).lot(products.getFirst().id)!=null,
                        "Same-day replay and reload retain one product and do not repeat settlement");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    @SuppressWarnings("unchecked")
    public static void npcMasterworkCommissionsCanEarnAndUseSignatureDesign(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var smith=f.hunter("NPC signature smith",50);
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Actual native workshop profession");
                var life=SocietyServices.state(f.server).life();
                smith.professionalReputation=85;
                for(int day=0;day<60;day++)
                    helper.assertTrue(life.recordProfessionalWork(smith.hunterId,f.cycle+day),"Controlled historical work-day evidence");
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                countries.enroll(smith.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                var key=new com.huntersandgates.society.commerce.MasterworkDesigns.Key(
                        smith.hunterId,"minecraft:iron_sword","minecraft:iron_sword");
                long day=f.cycle+60;
                long smithGold=smith.marketGold;
                for(int n=1;n<=4;n++){
                    var customer=f.hunter("NPC quality customer "+n,10_000_000);
                    customer.mainWeaponId="minecraft:wooden_sword";customer.weaponLoadoutAssigned=true;
                    countries.enroll(customer.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                    f.state.autonomousWorkshops(true);
                    seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_INGOT,6));
                    var metalSale=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                    seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STICK,2));
                    var woodSale=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                    helper.assertTrue(metalSale.ok()&&woodSale.ok()
                                    &&CommerceService.bidHunter(f.server,f.data,f.state,customer.hunterId,metalSale.id(),20).ok()
                                    &&CommerceService.bidHunter(f.server,f.data,f.state,customer.hunterId,woodSale.id(),20).ok(),
                            "Actual native gold purchases two finite material lots");
                    f.state.autonomousWorkshops(false);
                    for(int pass=0;pass<=f.state.lots().size();pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                    var metal=f.state.lot(metalSale.id());var wood=f.state.lot(woodSale.id());
                    helper.assertTrue(metal.status==CommerceState.LotStatus.STORED&&wood.status==CommerceState.LotStatus.STORED
                                    &&customer.marketGold==9_999_960,"Actual purchased stocks arrive in local custody");
                    f.state.autonomousWorkshops(true);
                    var master=com.huntersandgates.society.commerce.NpcCraftRules.Quality.MASTERWORK;
                    var signature=com.huntersandgates.society.commerce.NpcCraftRules.Quality.SIGNATURE;
                    if(n<4)helper.assertTrue(!CommerceService.commissionNpcCraft(f.server,f.data,f.state,customer.hunterId,
                                    smith.hunterId,metal.id,wood.id,day,signature).ok()
                                    &&customer.marketGold==9_999_960&&metal.status==CommerceState.LotStatus.STORED,
                            "Undiscovered signature cannot reserve funds or materials");
                    if(n==1){
                        smith.professionalReputation=84;
                        helper.assertTrue(!CommerceService.commissionNpcCraft(f.server,f.data,f.state,customer.hunterId,
                                        smith.hunterId,metal.id,wood.id,day,master).ok(),"Masterwork requires current earned qualification");
                        smith.professionalReputation=85;
                    }
                    var chosen=n==4?signature:master;
                    var placed=CommerceService.commissionNpcCraft(f.server,f.data,f.state,customer.hunterId,
                            smith.hunterId,metal.id,wood.id,day,chosen);
                    helper.assertTrue(placed.ok(),"Actual higher-quality commission reserves funded stock");
                    var order=f.state.order(placed.id());long funded=customer.marketGold;
                    helper.assertTrue(order.npcCraft().quality()==chosen&&order.requiredWork==1+chosen.extraDays
                                    &&funded==9_999_960-order.fee&&order.outputs.isEmpty(),
                            "Frozen quality and extra labor use the existing order rather than an owned preview");
                    var saved=f.state.toTag();
                    helper.assertTrue(saved.equals(CommerceState.fromTag(saved).toTag()),"Quality, design evidence and exact custody persist");
                    f.state.autonomousWorkshops(false);
                    for(int work=1;work<=order.requiredWork;work++){
                        for(int pass=0;pass<=f.state.orders().size();pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                        if(work<order.requiredWork)helper.assertTrue(order.status==CommerceState.OrderStatus.WORKING
                                        &&ItemStack.parseOptional(f.server.registryAccess(),metal.stack).getCount()==6
                                        &&ItemStack.parseOptional(f.server.registryAccess(),wood.stack).getCount()==2,
                                "Intermediate work cannot consume ingredients or deliver equipment");
                    }
                    day+=order.requiredWork;
                    var products=f.state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(customer.hunterId))
                            &&l.status==CommerceState.LotStatus.STORED&&!l.stack.isEmpty()
                            &&ItemStack.parseOptional(f.server.registryAccess(),l.stack).is(Items.IRON_SWORD)).toList();
                    int base=new ItemStack(Items.IRON_SWORD).getMaxDamage();
                    var product=ItemStack.parseOptional(f.server.registryAccess(),products.getFirst().stack);
                    int remaining=6-chosen.ironUnits();
                    smithGold+=order.fee;
                    helper.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&products.size()==1
                                    &&product.getMaxDamage()==chosen.durability(base)
                                    &&product.getHoverName().getString().contains(n==4?"Signature Masterwork":"Masterwork")
                                    &&(remaining==0?f.state.lot(metal.id)==null:
                                        ItemStack.parseOptional(f.server.registryAccess(),metal.stack).getCount()==remaining)
                                    &&ItemStack.parseOptional(f.server.registryAccess(),wood.stack).getCount()==1
                                    &&customer.marketGold==funded&&smith.marketGold==smithGold&&smith.xp==0,
                            "Only the agreed materials and labor produce one enhanced item and one payment: iteration="+n
                                    +", status="+order.status+", products="+products.size()+", durability="+product.getMaxDamage()
                                    +", remaining metal="+(f.state.lot(metal.id)==null?0:ItemStack.parseOptional(f.server.registryAccess(),metal.stack).getCount())
                                    +", customer="+customer.marketGold+"/"+funded+", smith="+smith.marketGold+"/"+smithGold+", XP="+smith.xp);
                    var book=com.huntersandgates.society.commerce.MasterworkDesigns.load(f.state.toTag().getByteArray("masterwork_designs"));
                    helper.assertTrue(book.evidence(key).completions()==Math.min(n,3)&&book.unlocked(key)==(n>=3),
                            "Actual NPC masterwork delivery advances the shared study once, never signature deliveries");
                    for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                    helper.assertTrue(smith.marketGold==smithGold&&f.state.lot(products.getFirst().id)!=null,
                            "Same-day replay cannot create another product or payment");
                    day++;
                }
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=150)
    @SuppressWarnings("unchecked")
    public static void npcDiamondAndStoneCraftingPreserveRecipeIdentityAndMaterialCustody(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var smith=f.hunter("Multi-recipe blacksmith",50);
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Actual native smith");
                var life=SocietyServices.state(f.server).life();
                smith.professionalReputation=85;
                for(int i=0;i<60;i++)helper.assertTrue(life.recordProfessionalWork(smith.hunterId,f.cycle+i),
                        "Controlled historical qualification evidence");
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                countries.enroll(smith.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                long day=f.cycle+60,smithGold=smith.marketGold;
                var recipes=List.of(com.huntersandgates.society.commerce.NpcCraftRules.Recipe.STONE,
                        com.huntersandgates.society.commerce.NpcCraftRules.Recipe.DIAMOND);
                var master=com.huntersandgates.society.commerce.NpcCraftRules.Quality.MASTERWORK;
                for(var recipe:recipes){
                    boolean diamond=recipe==com.huntersandgates.society.commerce.NpcCraftRules.Recipe.DIAMOND;
                    var buyer=f.hunter("Reviewed recipe customer "+recipe.name(),10_000_000);
                    buyer.mainWeaponId=diamond?"minecraft:iron_sword":"minecraft:wooden_sword";
                    buyer.weaponLoadoutAssigned=true;
                    countries.enroll(buyer.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                    f.state.autonomousWorkshops(true);
                    seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(diamond?Items.DIAMOND:Items.COBBLESTONE,5));
                    var materialSale=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                    seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STICK,2));
                    var stickSale=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                    helper.assertTrue(materialSale.ok()&&stickSale.ok()
                                    &&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,materialSale.id(),20).ok()
                                    &&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,stickSale.id(),20).ok(),
                            "Real material stacks and funded bids");
                    f.state.autonomousWorkshops(false);
                    for(int pass=0;pass<=f.state.lots().size();pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                    var primary=f.state.lot(materialSale.id());var wood=f.state.lot(stickSale.id());
                    helper.assertTrue(primary.status==CommerceState.LotStatus.STORED&&wood.status==CommerceState.LotStatus.STORED,
                            "Both actual lots arrive before booking");
                    f.state.autonomousWorkshops(true);
                    long wallet=buyer.marketGold;
                    helper.assertTrue(!CommerceService.commissionNpcCraft(f.server,f.data,f.state,buyer.hunterId,
                                    smith.hunterId,primary.id,wood.id,day,master,
                                    com.huntersandgates.society.commerce.NpcCraftRules.Recipe.IRON_SWORD).ok()
                                    &&buyer.marketGold==wallet&&primary.status==CommerceState.LotStatus.STORED,
                            "Wrong native material cannot fund or reserve a recipe");
                    var placed=CommerceService.commissionNpcCraft(f.server,f.data,f.state,buyer.hunterId,
                            smith.hunterId,primary.id,wood.id,day,master,recipe);
                    helper.assertTrue(placed.ok(),"Actual reviewed native recipe funds masterwork");
                    var order=f.state.order(placed.id());long funded=buyer.marketGold;
                    helper.assertTrue(order.npcCraft().recipe()==recipe&&funded==wallet-order.fee
                                    &&primary.status==CommerceState.LotStatus.IN_WORKSHOP&&wood.status==CommerceState.LotStatus.IN_WORKSHOP,
                            "Recipe identity and exclusive material reservations are authoritative");
                    var saved=f.state.toTag();
                    helper.assertTrue(saved.equals(CommerceState.fromTag(saved).toTag())
                                    &&CommerceState.fromTag(saved).order(order.id).npcCraft().recipe()==recipe,
                            "The exact recipe survives saved order decoding");
                    f.state.autonomousWorkshops(false);
                    for(int work=1;work<=order.requiredWork;work++)
                        for(int pass=0;pass<=f.state.orders().size();pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                    day+=order.requiredWork;
                    var products=f.state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                            &&l.status==CommerceState.LotStatus.STORED&&!l.stack.isEmpty()
                            &&ItemStack.parseOptional(f.server.registryAccess(),l.stack).is(diamond?Items.DIAMOND_SWORD:Items.STONE_SWORD)).toList();
                    helper.assertTrue(products.size()==1&&order.status==CommerceState.OrderStatus.CLAIMED
                                    &&buyer.marketGold==funded&&ItemStack.parseOptional(f.server.registryAccess(),primary.stack).getCount()==1
                                    &&ItemStack.parseOptional(f.server.registryAccess(),wood.stack).getCount()==1,
                            "Exactly four real primary materials and one stick produce one owned item");
                    var product=ItemStack.parseOptional(f.server.registryAccess(),products.getFirst().stack);
                    int base=new ItemStack(diamond?Items.DIAMOND_SWORD:Items.STONE_SWORD).getMaxDamage();
                    smithGold+=order.fee;
                    var book=com.huntersandgates.society.commerce.MasterworkDesigns.load(f.state.toTag().getByteArray("masterwork_designs"));
                    var key=new com.huntersandgates.society.commerce.MasterworkDesigns.Key(smith.hunterId,recipe.id,recipe.id);
                    helper.assertTrue(product.getMaxDamage()==master.durability(base)&&smith.marketGold==smithGold
                                    &&book.evidence(key).completions()==1
                                    &&book.evidence(new com.huntersandgates.society.commerce.MasterworkDesigns.Key(
                                        smith.hunterId,"minecraft:iron_sword","minecraft:iron_sword"))==null,
                            "Each exact recipe contributes its own paid design evidence, never an unrelated iron design");
                    day++;
                }
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=150)
    @SuppressWarnings("unchecked")
    public static void npcStarterProcurementUsesRealOffersFromEmptyInventory(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var buyer=f.hunter("Empty inventory crafting customer",1_000_000);
                buyer.mainWeaponId="minecraft:wooden_sword";buyer.weaponLoadoutAssigned=true;
                var smith=f.hunter("Starter procurement blacksmith",50);
                smith.professionalReputation=0;
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Real native workshop career");
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                countries.enroll(buyer.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                countries.enroll(smith.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                var starter=CommerceService.class.getDeclaredMethod("tryStarterProcurement",MinecraftServer.class,
                        HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,long.class,
                        com.huntersandgates.society.commerce.RegionalAuctionMarket.class);
                starter.setAccessible(true);
                var craft=CommerceService.class.getDeclaredMethod("tryAutonomousCraft",MinecraftServer.class,
                        HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,CommerceState.Lot.class,long.class,
                        com.huntersandgates.society.commerce.RegionalAuctionMarket.class);
                craft.setAccessible(true);
                f.state.autonomousWorkshops(true);
                f.controlledActors(buyer,smith);
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_INGOT,2));
                var metalOffer=CommerceService.openAuction(seller.player,f.data,f.state,1,1);
                helper.assertTrue(metalOffer.ok(),"Actual iron enters regional auction escrow");
                var metal=f.state.lot(metalOffer.id());
                long day=f.cycle;
                helper.assertTrue(!(Boolean)starter.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&metal.bidder==null&&buyer.marketGold==1_000_000,
                        "A missing second ingredient offer prevents speculative starter funding");
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STICK));
                var stickOffer=CommerceService.openAuction(seller.player,f.data,f.state,1,7);
                helper.assertTrue(stickOffer.ok(),"A real second ingredient offer now exists");
                var wood=f.state.lot(stickOffer.id());
                buyer.marketGold=12;
                helper.assertTrue(!(Boolean)starter.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&metal.bidder==null&&wood.bidder==null&&buyer.marketGold==12,
                        "The complete quote including labor must fit the budget before any bid");
                buyer.marketGold=1_000_000;
                helper.assertTrue((Boolean)starter.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&metal.bidder.equals(CommerceState.Owner.hunter(buyer.hunterId))&&wood.bidder==null
                                &&buyer.marketGold==999_999&&f.state.orders().isEmpty(),
                        "An empty-inventory buyer funds exactly one actual material auction, not a promised product");
                helper.assertTrue((Boolean)starter.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&buyer.marketGold==999_999&&wood.bidder==null,
                        "Existing funded supply prevents repeated starter purchases");
                var saved=f.state.toTag();
                helper.assertTrue(saved.equals(CommerceState.fromTag(saved).toTag()),"The existing funded bid survives save decoding");
                f.state.autonomousWorkshops(false);
                day++;
                for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(metal.status==CommerceState.LotStatus.STORED&&metal.owner.equals(CommerceState.Owner.hunter(buyer.hunterId)),
                        "Native auction settlement delivers the original material lot");
                f.state.autonomousWorkshops(true);
                f.controlledActors(buyer,smith);
                day++;
                helper.assertTrue((Boolean)craft.invoke(null,f.server,f.data,f.state,buyer,metal,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&wood.bidder.equals(CommerceState.Owner.hunter(buyer.hunterId))&&buyer.marketGold==999_998,
                        "The ordinary owned-stock path funds the second real ingredient after arrival");
                f.state.autonomousWorkshops(false);
                day=f.cycle+7;
                for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(wood.status==CommerceState.LotStatus.STORED&&wood.owner.equals(CommerceState.Owner.hunter(buyer.hunterId)),
                        "Second material arrives through its own native auction");
                f.state.autonomousWorkshops(true);
                f.controlledActors(buyer,smith);
                day++;
                helper.assertTrue((Boolean)craft.invoke(null,f.server,f.data,f.state,buyer,metal,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day)),
                        "Actual complete local stock permits the existing funded crafting order");
                var order=f.state.orders().stream().filter(o->o.customer.equals(CommerceState.Owner.hunter(buyer.hunterId))
                        &&o.status==CommerceState.OrderStatus.WORKING).findFirst().orElseThrow();
                long funded=buyer.marketGold;
                f.state.autonomousWorkshops(false);
                for(int work=1;work<=order.requiredWork;work++)
                    for(int pass=0;pass<4;pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                helper.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&buyer.marketGold==funded
                                &&smith.marketGold==50+order.fee&&f.state.lot(metal.id)==null&&f.state.lot(wood.id)==null
                                &&f.state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                                    &&l.status==CommerceState.LotStatus.STORED&&!l.stack.isEmpty()
                                    &&ItemStack.parseOptional(f.server.registryAccess(),l.stack).is(Items.IRON_SWORD)).count()==1,
                        "Only actual purchased ingredients and paid work produce one ordinary owned sword");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=150)
    @SuppressWarnings("unchecked")
    public static void npcSplitStockMasterworkConservesLotsAndRefunds(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var buyer=f.hunter("Split stock workshop customer",10_000_000);
                buyer.mainWeaponId="minecraft:wooden_sword";buyer.weaponLoadoutAssigned=true;
                var smith=f.hunter("Split stock blacksmith",50);
                var replacement=f.hunter("Replacement split stock blacksmith",50);
                var life=SocietyServices.state(f.server).life();
                for(var p:List.of(smith,replacement)){
                    helper.assertTrue(LifeService.changeCareer(f.server,p.hunterId,LifeState.Career.BLACKSMITH),"Native workshop career");
                    p.professionalReputation=85;
                    for(int i=0;i<60;i++)helper.assertTrue(life.recordProfessionalWork(p.hunterId,f.cycle+i),"Controlled historical qualification evidence");
                }
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                for(var p:List.of(buyer,smith,replacement))
                    countries.enroll(p.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                f.state.autonomousWorkshops(true);
                var ids=new ArrayList<UUID>();
                for(var stack:List.of(new ItemStack(Items.IRON_INGOT),new ItemStack(Items.IRON_INGOT,4),new ItemStack(Items.STICK,2))){
                    seller.player.setItemSlot(EquipmentSlot.MAINHAND,stack);
                    var offer=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                    helper.assertTrue(offer.ok()&&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,offer.id(),20).ok(),
                            "Actual local supply enters funded auction escrow");
                    ids.add(offer.id());
                }
                f.state.autonomousWorkshops(false);long day=f.cycle+60;
                for(int pass=0;pass<6;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                var small=f.state.lot(ids.get(0));var large=f.state.lot(ids.get(1));var sticks=f.state.lot(ids.get(2));
                var lots=List.of(small,large,sticks);
                var original=lots.stream().map(l->l.stack.copy()).toList();
                helper.assertTrue(lots.stream().allMatch(l->l.status==CommerceState.LotStatus.STORED
                                &&l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId)))&&buyer.marketGold==9_999_940,
                        "All three actual material lots belong to one customer");
                var master=com.huntersandgates.society.commerce.NpcCraftRules.Quality.MASTERWORK;
                var recipe=com.huntersandgates.society.commerce.NpcCraftRules.Recipe.IRON_SWORD;
                f.state.autonomousWorkshops(true);
                helper.assertTrue(!CommerceService.commissionNpcCraft(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,
                                List.of(small.id,small.id),sticks.id,day,master,recipe).ok()
                                &&buyer.marketGold==9_999_940,
                        "Duplicate material identities cannot manufacture stock or debit gold");
                var first=CommerceService.commissionNpcCraft(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,
                        List.of(large.id,small.id),sticks.id,day,master,recipe);
                helper.assertTrue(first.ok(),"Split material stock can fund one actual masterwork order");
                var order=f.state.order(first.id());var allocation=order.npcCraft().primaryLots();
                helper.assertTrue(allocation.size()==2&&allocation.getFirst().id().equals(small.id)
                                &&allocation.getFirst().units()==1&&allocation.getLast().units()==3
                                &&lots.stream().allMatch(l->l.status==CommerceState.LotStatus.IN_WORKSHOP),
                        "Freeze the exact original stock counts and consumption quantities");
                var saved=f.state.toTag();
                helper.assertTrue(saved.equals(CommerceState.fromTag(saved).toTag())
                                &&CommerceState.fromTag(saved).order(order.id).npcCraft().primaryLots().equals(allocation),
                        "The multi-lot reservation survives save decoding");
                var corrupt=saved.copy();var orders=corrupt.getList("orders",Tag.TAG_COMPOUND);
                for(Tag entry:orders){
                    var tag=(CompoundTag)entry;
                    if(tag.getUUID("id").equals(order.id)){
                        var parts=tag.getCompound("npc_craft").getList("primary_lots",Tag.TAG_COMPOUND);
                        parts.getCompound(1).putUUID("lot",small.id);
                    }
                }
                boolean rejected=false;
                try{CommerceState.fromTag(corrupt);}catch(IllegalArgumentException expected){rejected=true;}
                helper.assertTrue(rejected,"Duplicate reserved lot in a save is rejected");
                smith.status=HunterLifeStatus.RETIRED;f.state.autonomousWorkshops(false);day++;
                for(int pass=0;pass<6;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&buyer.marketGold==9_999_940
                                &&smith.marketGold==50&&lots.stream().allMatch(l->l.status==CommerceState.LotStatus.STORED)
                                &&lots.stream().map(l->l.stack).toList().equals(original),
                        "Provider retirement refunds the full fee and releases every original input");
                f.state.autonomousWorkshops(true);
                var placed=CommerceService.commissionNpcCraft(f.server,f.data,f.state,buyer.hunterId,replacement.hunterId,
                        List.of(small.id,large.id),sticks.id,day,master,recipe);
                helper.assertTrue(placed.ok(),"Refunded materials support a distinct real commission");
                var working=f.state.order(placed.id());long funded=buyer.marketGold;
                f.state.autonomousWorkshops(false);
                for(int work=1;work<=working.requiredWork;work++)
                    for(int pass=0;pass<6;pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                day+=working.requiredWork;
                var products=f.state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                        &&l.status==CommerceState.LotStatus.STORED&&!l.stack.isEmpty()
                        &&ItemStack.parseOptional(f.server.registryAccess(),l.stack).is(Items.IRON_SWORD)).toList();
                helper.assertTrue(working.status==CommerceState.OrderStatus.CLAIMED&&products.size()==1
                                &&f.state.lot(small.id)==null&&ItemStack.parseOptional(f.server.registryAccess(),large.stack).getCount()==1
                                &&ItemStack.parseOptional(f.server.registryAccess(),sticks.stack).getCount()==1
                                &&buyer.marketGold==funded&&replacement.marketGold==50+working.fee,
                        "Exactly four original iron units and one stick produce one item and one fee");
                for(int pass=0;pass<6;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(replacement.marketGold==50+working.fee&&f.state.lot(products.getFirst().id)!=null,
                        "Repeating the native work day cannot spend or deliver twice");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=150)
    @SuppressWarnings("unchecked")
    public static void npcBowUsesActualSplitIngredientsAndNativeWorkshopPayment(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var buyer=f.hunter("Ranged workshop customer",10_000_000,"Ranger");
                buyer.mainWeaponId="minecraft:wooden_sword";buyer.weaponLoadoutAssigned=true;
                var smith=f.hunter("Bow workshop blacksmith",50);
                var replacement=f.hunter("Replacement bow blacksmith",50);
                for(var p:List.of(smith,replacement)){
                    helper.assertTrue(LifeService.changeCareer(f.server,p.hunterId,LifeState.Career.BLACKSMITH),"Native workshop profession");
                    p.professionalReputation=0;
                }
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                for(var p:List.of(buyer,smith,replacement))
                    countries.enroll(p.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                f.state.autonomousWorkshops(true);
                var ids=new ArrayList<UUID>();
                for(var stack:List.of(new ItemStack(Items.STICK),new ItemStack(Items.STICK,4),
                        new ItemStack(Items.STRING,2),new ItemStack(Items.STRING,2))){
                    seller.player.setItemSlot(EquipmentSlot.MAINHAND,stack);
                    var offer=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                    helper.assertTrue(offer.ok()&&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,offer.id(),20).ok(),
                            "Actual ordinary bow supply enters funded local auction escrow");
                    ids.add(offer.id());
                }
                f.state.autonomousWorkshops(false);long day=f.cycle+1;
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                var lots=ids.stream().map(f.state::lot).toList();
                var original=lots.stream().map(l->l.stack.copy()).toList();
                helper.assertTrue(lots.stream().allMatch(l->l.status==CommerceState.LotStatus.STORED
                                &&l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId)))&&buyer.marketGold==9_999_920,
                        "Four real ingredient lots arrive with exact customer ownership");
                var sticks=ids.subList(0,2);var string=ids.subList(2,4);
                f.state.autonomousWorkshops(true);
                helper.assertTrue(!CommerceService.commissionNpcBow(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,
                                List.of(ids.getFirst()),string,day).ok()
                                &&!CommerceService.commissionNpcBow(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,
                                    sticks,sticks,day).ok()&&buyer.marketGold==9_999_920,
                        "Insufficient or wrongly shared ingredient lots cannot debit gold");
                var first=CommerceService.commissionNpcBow(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,sticks,string,day);
                helper.assertTrue(first.ok(),"Actual registered bow recipe accepts split stock");
                var cancelled=f.state.order(first.id());
                helper.assertTrue(cancelled.npcBow()!=null&&cancelled.npcBow().plan().all().size()==4
                                &&lots.stream().allMatch(l->l.status==CommerceState.LotStatus.IN_WORKSHOP)
                                &&cancelled.inputs.isEmpty()&&cancelled.outputs.isEmpty()
                                &&buyer.marketGold==9_999_920-cancelled.fee,
                        "One funded order reserves four exact lots without a speculative product");
                var saved=f.state.toTag();var restored=CommerceState.fromTag(saved);
                helper.assertTrue(saved.equals(restored.toTag())
                                &&restored.order(cancelled.id).npcBow().plan().equals(cancelled.npcBow().plan()),
                        "Native bow reservation and frozen material counts survive save decoding");
                smith.status=HunterLifeStatus.RETIRED;f.state.autonomousWorkshops(false);day++;
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(cancelled.status==CommerceState.OrderStatus.CLAIMED
                                &&buyer.marketGold==9_999_920&&smith.marketGold==50
                                &&lots.stream().allMatch(l->l.status==CommerceState.LotStatus.STORED)
                                &&lots.stream().map(l->l.stack).toList().equals(original),
                        "Retirement refunds native gold and preserves every exact original material stack");
                f.state.autonomousWorkshops(true);
                var placed=CommerceService.commissionNpcBow(f.server,f.data,f.state,buyer.hunterId,replacement.hunterId,sticks,string,day);
                helper.assertTrue(placed.ok(),"Actual returned stock supports another funded commission");
                var order=f.state.order(placed.id());long funded=buyer.marketGold;
                var takes=order.npcBow().plan().all();
                f.state.autonomousWorkshops(false);
                for(int work=1;work<=order.requiredWork;work++)
                    for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                day+=order.requiredWork;
                var bows=f.state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                        &&l.status==CommerceState.LotStatus.STORED&&!l.stack.isEmpty()
                        &&ItemStack.parseOptional(f.server.registryAccess(),l.stack).is(Items.BOW)).toList();
                helper.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&bows.size()==1
                                &&ItemStack.matches(new ItemStack(Items.BOW),ItemStack.parseOptional(f.server.registryAccess(),bows.getFirst().stack))
                                &&buyer.marketGold==funded&&replacement.marketGold==50+order.fee,
                        "The real ordinary native bow is delivered exactly once and labor is paid");
                for(var t:takes)helper.assertTrue(t.left()==0?f.state.lot(t.id())==null:
                        ItemStack.parseOptional(f.server.registryAccess(),f.state.lot(t.id()).stack).getCount()==t.left(),
                        "Each actual ingredient lot loses only its reserved quantity");
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(replacement.marketGold==50+order.fee&&f.state.lot(bows.getFirst().id)!=null,
                        "Same-day work replay cannot duplicate payment or product");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    @SuppressWarnings("unchecked")
    public static void npcBowStarterQuotesBothActualSuppliesBeforeFundingOne(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var buyer=f.hunter("Bow procurement ranger",1_000_000,"Ranger");
                buyer.mainWeaponId="minecraft:wooden_sword";buyer.weaponLoadoutAssigned=true;
                var smith=f.hunter("Bow procurement smith",50);
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Native smith");
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                for(var p:List.of(buyer,smith))
                    countries.enroll(p.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                f.controlledActors(buyer,smith);
                var decide=CommerceService.class.getDeclaredMethod("tryAutonomousBow",MinecraftServer.class,
                        HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,long.class,
                        com.huntersandgates.society.commerce.RegionalAuctionMarket.class);
                decide.setAccessible(true);
                f.state.autonomousWorkshops(true);
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STRING,3));
                var first=CommerceService.openAuction(seller.player,f.data,f.state,1,2);
                helper.assertTrue(first.ok(),"Actual string enters funded-market custody");
                var string=f.state.lot(first.id());long day=f.cycle;
                helper.assertTrue(!(Boolean)decide.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&string.bidder==null&&buyer.marketGold==1_000_000,
                        "A missing second ingredient prevents speculative spending");
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STICK,3));
                var second=CommerceService.openAuction(seller.player,f.data,f.state,1,7);
                helper.assertTrue(second.ok(),"Actual stick supply exists");
                var sticks=f.state.lot(second.id());
                buyer.marketGold=4;
                helper.assertTrue(!(Boolean)decide.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&string.bidder==null&&sticks.bidder==null&&buyer.marketGold==4,
                        "Materials plus native labor must fit the initial budget");
                buyer.marketGold=1_000_000;
                helper.assertTrue((Boolean)decide.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&string.bidder.equals(CommerceState.Owner.hunter(buyer.hunterId))
                                &&sticks.bidder==null&&buyer.marketGold==999_999&&f.state.orders().isEmpty(),
                        "The actual starter decision funds only the first real auction");
                helper.assertTrue((Boolean)decide.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&buyer.marketGold==999_999&&sticks.bidder==null,
                        "An outstanding funded supply defers another procurement");
                var saved=f.state.toTag();
                helper.assertTrue(saved.equals(CommerceState.fromTag(saved).toTag()),"Funded starter purchase survives existing save format");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=150)
    @SuppressWarnings("unchecked")
    public static void npcCrossbowUsesExactFourIngredientGroupsAndSavedOrder(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var buyer=f.hunter("Crossbow workshop ranger",10_000_000,"Ranger");
                buyer.mainWeaponId="minecraft:wooden_sword";buyer.weaponLoadoutAssigned=true;
                var smith=f.hunter("Crossbow workshop smith",50);
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Native blacksmith career");
                smith.professionalReputation=0;
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                for(var p:List.of(buyer,smith))
                    countries.enroll(p.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                f.state.autonomousWorkshops(true);
                var ids=new ArrayList<UUID>();
                for(var item:List.of(new ItemStack(Items.STICK),new ItemStack(Items.STICK,4),
                        new ItemStack(Items.STRING,2),new ItemStack(Items.IRON_INGOT,2),new ItemStack(Items.TRIPWIRE_HOOK))){
                    seller.player.setItemSlot(EquipmentSlot.MAINHAND,item);
                    var sale=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                    helper.assertTrue(sale.ok()&&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,sale.id(),20).ok(),
                            "Real ordinary crossbow ingredient enters funded local auction");
                    ids.add(sale.id());
                }
                f.state.autonomousWorkshops(false);long day=f.cycle+1;
                for(int pass=0;pass<10;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(ids.stream().map(f.state::lot).allMatch(l->l.status==CommerceState.LotStatus.STORED
                                &&l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId)))&&buyer.marketGold==9_999_900,
                        "Actual purchases arrive in the customer's local stock");
                var recipe=com.huntersandgates.society.commerce.NpcBowRules.Recipe.CROSSBOW;
                var materialIds=new java.util.EnumMap<com.huntersandgates.society.commerce.NpcBowRules.Material,List<UUID>>(
                        com.huntersandgates.society.commerce.NpcBowRules.Material.class);
                for(var m:com.huntersandgates.society.commerce.NpcBowRules.Material.values()){
                    var group=switch(m){
                        case STICKS -> ids.subList(0,2);
                        case STRING_UNITS -> List.of(ids.get(2));
                        case IRON -> List.of(ids.get(3));
                        case HOOK -> List.<UUID>of();
                    };
                    materialIds.put(m,group);
                }
                f.state.autonomousWorkshops(true);
                helper.assertTrue(!CommerceService.commissionNpcRanged(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,
                                recipe,materialIds,day).ok()&&buyer.marketGold==9_999_900&&f.state.orders().isEmpty(),
                        "No crossbow can be booked without a real reserved hook");
                f.controlledActors(buyer,smith);
                var choose=CommerceService.class.getDeclaredMethod("tryAutonomousBow",MinecraftServer.class,
                        HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,long.class,
                        com.huntersandgates.society.commerce.RegionalAuctionMarket.class);
                choose.setAccessible(true);
                helper.assertTrue((Boolean)choose.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day)),
                        "The native ranged chooser books the complete crossbow stock rather than an incomplete bow recipe");
                var order=f.state.orders().stream().filter(o->o.customer.equals(CommerceState.Owner.hunter(buyer.hunterId))
                        &&o.status==CommerceState.OrderStatus.WORKING).findFirst().orElseThrow();
                var plan=order.npcBow().plan();long funded=buyer.marketGold;
                helper.assertTrue(plan.recipe()==recipe&&plan.all().size()==5&&funded==9_999_900-order.fee
                                &&ids.stream().map(f.state::lot).allMatch(l->l.status==CommerceState.LotStatus.IN_WORKSHOP),
                        "One typed order reserves every material and one native fee");
                var saved=f.state.toTag();var restored=CommerceState.fromTag(saved);
                helper.assertTrue(saved.equals(restored.toTag())&&restored.order(order.id).npcBow().plan().equals(plan),
                        "Crossbow identity and all four exact groups round-trip through native commerce decoding");
                var corrupt=saved.copy();
                for(Tag part:corrupt.getList("orders",Tag.TAG_COMPOUND)){
                    var tag=(CompoundTag)part;if(tag.getUUID("id").equals(order.id))
                        tag.getCompound("npc_bow").remove("hook");
                }
                boolean rejected=false;
                try{CommerceState.fromTag(corrupt);}catch(IllegalArgumentException expected){rejected=true;}
                helper.assertTrue(rejected,"An incomplete saved crossbow reservation cannot be decoded");
                f.state.autonomousWorkshops(false);
                for(int work=1;work<=order.requiredWork;work++)
                    for(int pass=0;pass<10;pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                day+=order.requiredWork;
                var products=f.state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                        &&l.status==CommerceState.LotStatus.STORED&&!l.stack.isEmpty()
                        &&ItemStack.parseOptional(f.server.registryAccess(),l.stack).is(Items.CROSSBOW)).toList();
                helper.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&products.size()==1
                                &&ItemStack.matches(new ItemStack(Items.CROSSBOW),ItemStack.parseOptional(f.server.registryAccess(),products.getFirst().stack))
                                &&buyer.marketGold==funded&&smith.marketGold==50+order.fee&&smith.xp==0,
                        "Actual registered ordinary crossbow is delivered once after funded native work");
                for(var take:plan.all())helper.assertTrue(take.left()==0?f.state.lot(take.id())==null:
                        ItemStack.parseOptional(f.server.registryAccess(),f.state.lot(take.id()).stack).getCount()==take.left(),
                        "Each original material lot loses exactly its reserved units");
                for(int pass=0;pass<10;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(smith.marketGold==50+order.fee&&f.state.lot(products.getFirst().id)!=null,
                        "Replaying the work day cannot repeat material consumption or payment");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=150)
    @SuppressWarnings("unchecked")
    public static void npcArrowBatchConsumesRealStockAndRespectsOwnedReserve(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var buyer=f.hunter("Arrow workshop ranger",10_000_000,"Ranger");
                buyer.mainWeaponId="minecraft:bow";buyer.weaponLoadoutAssigned=true;
                var smith=f.hunter("Arrow workshop smith",50);
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Native blacksmith");
                smith.professionalReputation=0;
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                for(var p:List.of(buyer,smith))
                    countries.enroll(p.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                f.state.autonomousWorkshops(true);
                var ids=new ArrayList<UUID>();
                for(var item:List.of(new ItemStack(Items.FLINT,3),new ItemStack(Items.STICK,3),
                        new ItemStack(Items.FEATHER,3),new ItemStack(Items.ARROW,12))){
                    seller.player.setItemSlot(EquipmentSlot.MAINHAND,item);
                    var sale=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                    helper.assertTrue(sale.ok()&&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,sale.id(),20).ok(),
                            "Actual ordinary supplies and arrows enter funded auction custody");
                    ids.add(sale.id());
                }
                f.state.autonomousWorkshops(false);long day=f.cycle+1;
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(ids.stream().map(f.state::lot).allMatch(l->l.status==CommerceState.LotStatus.STORED
                                &&l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId)))&&buyer.marketGold==9_999_920,
                        "Actual supplies and twelve owned arrows settle before the order");
                f.state.autonomousWorkshops(true);
                helper.assertTrue(!CommerceService.commissionNpcArrows(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,
                                ids.get(0),ids.get(0),ids.get(2),day).ok()&&buyer.marketGold==9_999_920,
                        "A duplicated ingredient identity cannot debit the customer");
                f.controlledActors(buyer,smith);
                var decide=CommerceService.class.getDeclaredMethod("tryAutonomousArrows",MinecraftServer.class,
                        HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,long.class,
                        com.huntersandgates.society.commerce.RegionalAuctionMarket.class);
                decide.setAccessible(true);
                helper.assertTrue((Boolean)decide.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day)),
                        "A controlled native actor sample can book a four-arrow batch at twelve owned arrows");
                var order=f.state.orders().stream().filter(o->o.customer.equals(CommerceState.Owner.hunter(buyer.hunterId))
                        &&o.status==CommerceState.OrderStatus.WORKING).findFirst().orElseThrow();
                long funded=buyer.marketGold;
                helper.assertTrue(order.npcArrows()!=null&&order.npcArrows().plan().all().size()==3
                                &&funded==9_999_920-order.fee&&order.outputs.isEmpty()
                                &&ids.subList(0,3).stream().map(f.state::lot).allMatch(l->l.status==CommerceState.LotStatus.IN_WORKSHOP),
                        "The existing order reserves three exact owned lots and one native fee");
                var saved=f.state.toTag();var restored=CommerceState.fromTag(saved);
                helper.assertTrue(saved.equals(restored.toTag())&&restored.order(order.id).npcArrows().equals(order.npcArrows()),
                        "The arrow batch reservation survives save decoding");
                var corrupt=saved.copy();
                for(Tag part:corrupt.getList("orders",Tag.TAG_COMPOUND)){
                    var tag=(CompoundTag)part;if(tag.getUUID("id").equals(order.id))
                        tag.getCompound("npc_arrows").remove("feather");
                }
                boolean rejected=false;
                try{CommerceState.fromTag(corrupt);}catch(IllegalArgumentException expected){rejected=true;}
                helper.assertTrue(rejected,"Missing saved arrow stock reservation is rejected");
                f.state.autonomousWorkshops(false);
                for(int work=1;work<=order.requiredWork;work++)
                    for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                day+=order.requiredWork;
                var arrows=f.state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                        &&l.status==CommerceState.LotStatus.STORED&&!l.stack.isEmpty()
                        &&ItemStack.parseOptional(f.server.registryAccess(),l.stack).is(Items.ARROW)).toList();
                helper.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&arrows.size()==2
                                &&arrows.stream().mapToInt(l->ItemStack.parseOptional(f.server.registryAccess(),l.stack).getCount()).sum()==16
                                &&buyer.marketGold==funded&&smith.marketGold==50+order.fee&&smith.xp==0,
                        "The native recipe produces exactly four additional owned arrows after paid work");
                for(UUID id:ids.subList(0,3))
                    helper.assertTrue(ItemStack.parseOptional(f.server.registryAccess(),f.state.lot(id).stack).getCount()==2,
                            "Only one unit of each actual ingredient is consumed");
                f.state.autonomousWorkshops(true);
                helper.assertTrue(!CommerceService.commissionNpcArrows(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,
                                ids.get(0),ids.get(1),ids.get(2),day).ok()&&buyer.marketGold==funded,
                        "A full sixteen-arrow owned reserve prevents another funded batch");
                f.state.autonomousWorkshops(false);
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(smith.marketGold==50+order.fee&&arrows.stream().allMatch(l->f.state.lot(l.id)!=null),
                        "Replayed work day does not duplicate payment or arrow output");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=180)
    @SuppressWarnings("unchecked")
    public static void npcArmorReserveUsesAllFourNativeRecipesWithoutEquipping(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var buyer=f.hunter("Armor reserve customer",10_000_000);
                buyer.mainWeaponId="minecraft:iron_sword";buyer.weaponLoadoutAssigned=true;
                var smith=f.hunter("Armor workshop smith",50);
                var replacement=f.hunter("Armor workshop replacement",50);
                for(var p:List.of(smith,replacement)){
                    helper.assertTrue(LifeService.changeCareer(f.server,p.hunterId,LifeState.Career.BLACKSMITH),"Native workshop career");
                    p.professionalReputation=0;
                }
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                for(var p:List.of(buyer,smith,replacement))
                    countries.enroll(p.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                f.state.autonomousWorkshops(true);
                var ids=new ArrayList<UUID>();
                for(int amount:new int[]{3,26}){
                    seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_INGOT,amount));
                    var sale=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                    helper.assertTrue(sale.ok()&&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,sale.id(),20).ok(),
                            "Real local iron stock is acquired through native funded auctions");
                    ids.add(sale.id());
                }
                f.state.autonomousWorkshops(false);long day=f.cycle+1;
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                var materialLots=ids.stream().map(f.state::lot).toList();
                var initial=materialLots.stream().map(l->l.stack.copy()).toList();
                helper.assertTrue(materialLots.stream().allMatch(l->l.status==CommerceState.LotStatus.STORED
                                &&l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId)))&&buyer.marketGold==9_999_960,
                        "Actual original material stacks have one native owner");
                var chest=com.huntersandgates.society.commerce.NpcArmorRules.Piece.CHEST;
                f.state.autonomousWorkshops(true);
                helper.assertTrue(!CommerceService.commissionNpcArmor(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,
                                chest,List.of(ids.getFirst(),ids.getFirst()),day).ok()&&buyer.marketGold==9_999_960,
                        "Duplicated material identities cannot fund a reserve order");
                var booked=CommerceService.commissionNpcArmor(f.server,f.data,f.state,buyer.hunterId,smith.hunterId,chest,ids,day);
                helper.assertTrue(booked.ok(),"A native chestplate order reserves split owned material");
                var cancelled=f.state.order(booked.id());var saved=f.state.toTag();
                helper.assertTrue(cancelled.npcArmor().plan().takes().size()==2
                                &&cancelled.inputs.isEmpty()&&cancelled.outputs.isEmpty()
                                &&materialLots.stream().allMatch(l->l.status==CommerceState.LotStatus.IN_WORKSHOP)
                                &&saved.equals(CommerceState.fromTag(saved).toTag())
                                &&CommerceState.fromTag(saved).order(cancelled.id).npcArmor().equals(cancelled.npcArmor()),
                        "Exact split reservations and the original paid armor recipe survive save decoding");
                var corrupt=saved.copy();
                for(Tag part:corrupt.getList("orders",Tag.TAG_COMPOUND)){
                    var tag=(CompoundTag)part;if(tag.getUUID("id").equals(cancelled.id))
                        tag.getCompound("npc_armor").putString("recipe","minecraft:diamond_chestplate");
                }
                boolean rejected=false;
                try{CommerceState.fromTag(corrupt);}catch(IllegalArgumentException expected){rejected=true;}
                helper.assertTrue(rejected,"An unsupported saved armor recipe cannot reinterpret reserved iron");
                smith.status=HunterLifeStatus.RETIRED;f.state.autonomousWorkshops(false);day++;
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(cancelled.status==CommerceState.OrderStatus.CLAIMED
                                &&buyer.marketGold==9_999_960&&smith.marketGold==50
                                &&materialLots.stream().allMatch(l->l.status==CommerceState.LotStatus.STORED)
                                &&materialLots.stream().map(l->l.stack).toList().equals(initial),
                        "Retirement cancels and refunds the entire unconsumed reservation");

                int remaining=29;long earned=50;
                for(var piece:com.huntersandgates.society.commerce.NpcArmorRules.Piece.values()){
                    f.state.autonomousWorkshops(true);
                    var stock=ids.stream().filter(id->f.state.lot(id)!=null).toList();
                    var placed=CommerceService.commissionNpcArmor(f.server,f.data,f.state,buyer.hunterId,replacement.hunterId,piece,stock,day);
                    helper.assertTrue(placed.ok(),"Native registered iron armor recipe accepts actual owned iron: "+piece.id);
                    var order=f.state.order(placed.id());long funded=buyer.marketGold;
                    f.state.autonomousWorkshops(false);
                    for(int work=1;work<=order.requiredWork;work++)
                        for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                    day+=order.requiredWork;remaining-=piece.units;earned+=order.fee;
                    var expected=new ItemStack(switch(piece){
                        case CHEST -> Items.IRON_CHESTPLATE;case LEGS -> Items.IRON_LEGGINGS;
                        case HEAD -> Items.IRON_HELMET;case FEET -> Items.IRON_BOOTS;
                    });
                    var products=f.state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                            &&l.status==CommerceState.LotStatus.STORED&&!l.stack.isEmpty()
                            &&ItemStack.matches(ItemStack.parseOptional(f.server.registryAccess(),l.stack),expected)).toList();
                    helper.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&products.size()==1
                                    &&!products.getFirst().equipped&&buyer.mainWeaponId.equals("minecraft:iron_sword")
                                    &&buyer.marketGold==funded&&replacement.marketGold==earned,
                            "Exactly one ordinary armor reserve piece is delivered without changing native equipment");
                    helper.assertTrue(ids.stream().filter(id->f.state.lot(id)!=null)
                                    .mapToInt(id->ItemStack.parseOptional(f.server.registryAccess(),f.state.lot(id).stack).getCount()).sum()==remaining,
                            "Only the registered armor material quantity is consumed");
                    f.state.autonomousWorkshops(true);
                    helper.assertTrue(!CommerceService.commissionNpcArmor(f.server,f.data,f.state,buyer.hunterId,replacement.hunterId,
                                    piece,ids.stream().filter(id->f.state.lot(id)!=null).toList(),day).ok()
                                    &&buyer.marketGold==funded,
                            "Existing owned armor in the same slot refuses another reserve order");
                    f.state.autonomousWorkshops(false);
                }
                helper.assertTrue(remaining==5&&replacement.xp==0,"Complete ordinary iron reserve costs exactly 24 original ingots");
                var finalSave=f.state.toTag();
                helper.assertTrue(finalSave.equals(CommerceState.fromTag(finalSave).toTag()),"All owned finished armor survives the same commerce save");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=200)
    @SuppressWarnings("unchecked")
    public static void npcArmorMasterworksEarnExactDiamondSignatureDesign(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var smith=f.hunter("Armor design smith",50);
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Native blacksmith career");
                smith.professionalReputation=85;
                for(int i=0;i<60;i++)helper.assertTrue(SocietyServices.state(f.server).life()
                        .recordProfessionalWork(smith.hunterId,f.cycle+i),"Controlled historical qualification evidence");
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                countries.enroll(smith.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                var master=com.huntersandgates.society.commerce.NpcCraftRules.Quality.MASTERWORK;
                var signature=com.huntersandgates.society.commerce.NpcCraftRules.Quality.SIGNATURE;
                var feet=com.huntersandgates.society.commerce.NpcArmorRules.Piece.FEET;
                var diamond=com.huntersandgates.society.commerce.NpcArmorRules.Tier.DIAMOND;
                var key=new com.huntersandgates.society.commerce.MasterworkDesigns.Key(
                        smith.hunterId,"minecraft:diamond_boots","minecraft:diamond_boots");
                long day=f.cycle+60,earned=50;
                for(int n=1;n<=4;n++){
                    var customer=f.hunter("Armor quality customer "+n,10_000_000);
                    customer.mainWeaponId="minecraft:iron_sword";customer.weaponLoadoutAssigned=true;
                    countries.enroll(customer.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                    f.state.autonomousWorkshops(true);
                    var stockIds=new ArrayList<UUID>();
                    for(var item:List.of(new ItemStack(Items.DIAMOND,3),new ItemStack(Items.DIAMOND,6),
                            new ItemStack(Items.IRON_BOOTS))){
                        seller.player.setItemSlot(EquipmentSlot.MAINHAND,item);
                        var sale=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                        helper.assertTrue(sale.ok()&&CommerceService.bidHunter(f.server,f.data,f.state,customer.hunterId,sale.id(),20).ok(),
                                "Actual local armor and diamonds enter funded auction custody");
                        stockIds.add(sale.id());
                    }
                    f.state.autonomousWorkshops(false);
                    for(int pass=0;pass<=f.state.lots().size();pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                    var iron=f.state.lot(stockIds.getLast());var original=iron.stack.copy();
                    var ids=stockIds.subList(0,2);
                    var quality=n==4?signature:master;
                    var spec=new com.huntersandgates.society.commerce.NpcArmorRules.Spec(feet,diamond,quality);
                    f.state.autonomousWorkshops(true);
                    long wallet=customer.marketGold;
                    if(n<4){
                        var locked=new com.huntersandgates.society.commerce.NpcArmorRules.Spec(feet,diamond,signature);
                        helper.assertTrue(!CommerceService.commissionNpcArmor(f.server,f.data,f.state,customer.hunterId,
                                        smith.hunterId,locked,ids,day).ok()&&customer.marketGold==wallet,
                                "Unlearned exact armor signature cannot reserve funds");
                    }
                    if(n==1){
                        // Controlled existing named item fixture: protected custom gear blocks a replacement.
                        var protectedBoots=ItemStack.parseOptional(f.server.registryAccess(),iron.stack);
                        protectedBoots.set(DataComponents.CUSTOM_NAME,Component.literal("Protected old boots"));
                        iron.stack=(CompoundTag)protectedBoots.save(f.server.registryAccess());
                        helper.assertTrue(!CommerceService.commissionNpcArmor(f.server,f.data,f.state,customer.hunterId,
                                        smith.hunterId,spec,ids,day).ok()&&customer.marketGold==wallet,
                                "Custom owned armor is not automatically replaced by diamond");
                        iron.stack=original.copy();
                    }
                    var placed=CommerceService.commissionNpcArmor(f.server,f.data,f.state,customer.hunterId,
                            smith.hunterId,spec,ids,day);
                    helper.assertTrue(placed.ok(),"Plain local iron permits an actual funded diamond upgrade reserve");
                    var order=f.state.order(placed.id());long funded=customer.marketGold;
                    helper.assertTrue(order.npcArmor().plan().spec().equals(spec)&&order.npcArmor().plan().takes().size()==2
                                    &&funded==wallet-order.fee&&iron.stack.equals(original)&&!iron.equipped,
                            "Frozen enhanced recipe preserves existing armor and reserves only actual diamond inputs");
                    var saved=f.state.toTag();var restored=CommerceState.fromTag(saved);
                    helper.assertTrue(saved.equals(restored.toTag())&&restored.order(order.id).npcArmor().equals(order.npcArmor()),
                            "Exact upgraded quality, durability and material reservations survive save decoding");
                    f.state.autonomousWorkshops(false);
                    for(int work=1;work<=order.requiredWork;work++)
                        for(int pass=0;pass<=f.state.orders().size();pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                    day+=order.requiredWork;earned+=order.fee;
                    var products=f.state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.hunter(customer.hunterId))
                            &&l.status==CommerceState.LotStatus.STORED&&!l.stack.isEmpty()
                            &&ItemStack.parseOptional(f.server.registryAccess(),l.stack).is(Items.DIAMOND_BOOTS)).toList();
                    helper.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&products.size()==1,
                            "One finished reserve piece is delivered: iteration="+n+", status="+order.status
                                    +", progress="+order.completedWork+"/"+order.requiredWork+", products="+products.size()+", old armor="+iron.status);
                    var product=ItemStack.parseOptional(f.server.registryAccess(),products.getFirst().stack);
                    int base=new ItemStack(Items.DIAMOND_BOOTS).getMaxDamage();
                    helper.assertTrue(product.getMaxDamage()==quality.durability(base)
                                    &&product.getHoverName().getString().contains(n==4?"Signature Masterwork":"Masterwork")
                                    &&!products.getFirst().equipped&&iron.stack.equals(original)
                                    &&ids.stream().filter(id->f.state.lot(id)!=null)
                                        .mapToInt(id->ItemStack.parseOptional(f.server.registryAccess(),f.state.lot(id).stack).getCount()).sum()==9-spec.units()
                                    &&customer.marketGold==funded&&smith.marketGold==earned
                                    &&customer.mainWeaponId.equals("minecraft:iron_sword"),
                            "Actual materials and labor yield only the agreed durability, retaining original armor and native weapon");
                    var book=com.huntersandgates.society.commerce.MasterworkDesigns.load(f.state.toTag().getByteArray("masterwork_designs"));
                    helper.assertTrue(book.evidence(key).completions()==Math.min(n,3)&&book.unlocked(key)==(n>=3),
                            "Exact completed paid armor masterworks unlock their own signature only");
                    f.state.autonomousWorkshops(true);
                    helper.assertTrue(!CommerceService.commissionNpcArmor(f.server,f.data,f.state,customer.hunterId,
                                    smith.hunterId,spec,ids.stream().filter(id->f.state.lot(id)!=null).toList(),day).ok(),
                            "Existing diamond reserve blocks repeat production for the same slot");
                    f.state.autonomousWorkshops(false);day++;
                }
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=80)
    @SuppressWarnings("unchecked")
    public static void pendingPlayerAndUnavailableAccountsCannotStarveNpcPayments(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper)){
            var smith=f.hunter("Payment fairness recipient",50);
            var field=CommerceState.class.getDeclaredField("payments");field.setAccessible(true);
            var queue=(java.util.LinkedHashMap<UUID,CommerceState.Payment>)field.get(f.state);
            // Controlled escrow fixture: these are existing payables, not new native income.
            var player=new CommerceState.Payment(UUID.randomUUID(),CommerceState.Owner.player(UUID.randomUUID()),20,"Offline player proceeds");
            var missing=new CommerceState.Payment(UUID.randomUUID(),CommerceState.Owner.hunter(UUID.randomUUID()),30,"Missing native recipient");
            var labor=new CommerceState.Payment(UUID.randomUUID(),CommerceState.Owner.hunter(smith.hunterId),40,"Funded workshop labor");
            queue.put(player.id,player);queue.put(missing.id,missing);queue.put(labor.id,labor);
            helper.assertTrue(f.state.payments().size()==3&&smith.marketGold==50,"Three distinct existing payment owners");
            CommerceService.advance(f.server,f.data,f.state,f.cycle,1);
            helper.assertTrue(smith.marketGold==50&&f.state.payments().size()==3,
                    "One unavailable native attempt retains escrow and rotates behind payable native labor");
            CommerceService.advance(f.server,f.data,f.state,f.cycle,1);
            helper.assertTrue(smith.marketGold==90&&f.state.payments().size()==2
                            &&queue.containsKey(player.id)&&queue.containsKey(missing.id)&&!queue.containsKey(labor.id),
                    "Offline player proceeds and unavailable recipients do not starve a funded workshop");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            helper.assertTrue(smith.marketGold==90&&f.state.payments().size()==2
                            &&f.state.toTag().equals(CommerceState.fromTag(f.state.toTag()).toTag()),
                    "Failed recipients retain exact escrow and paid recipients cannot be credited twice");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    @SuppressWarnings("unchecked")
    public static void npcFragmentedSupplyAuctionsFundOneLotAtATimeAndCraft(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var buyer=f.hunter("Fragmented stock customer",1_000_000);
                buyer.mainWeaponId="minecraft:wooden_sword";buyer.weaponLoadoutAssigned=true;
                var smith=f.hunter("Fragmented stock smith",50);smith.professionalReputation=0;
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Native blacksmith");
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                for(var p:List.of(buyer,smith))
                    countries.enroll(p.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                var marketType=com.huntersandgates.society.commerce.RegionalAuctionMarket.class;
                var starter=CommerceService.class.getDeclaredMethod("tryStarterProcurement",MinecraftServer.class,
                        HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,long.class,marketType);
                var craft=CommerceService.class.getDeclaredMethod("tryAutonomousCraft",MinecraftServer.class,
                        HunterSocietySavedData.class,CommerceState.class,SocietyHunterProfile.class,CommerceState.Lot.class,long.class,marketType);
                starter.setAccessible(true);craft.setAccessible(true);
                f.controlledActors(buyer,smith);f.state.autonomousWorkshops(true);long day=f.cycle;
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_INGOT));
                var firstSale=CommerceService.openAuction(seller.player,f.data,f.state,1,1);
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.STICK));
                var woodSale=CommerceService.openAuction(seller.player,f.data,f.state,1,6);
                helper.assertTrue(firstSale.ok()&&woodSale.ok(),"Actual local partial stock listings");
                var firstOffer=f.state.lot(firstSale.id());var wood=f.state.lot(woodSale.id());
                helper.assertTrue(!(Boolean)starter.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&firstOffer.bidder==null&&wood.bidder==null&&buyer.marketGold==1_000_000,
                        "Insufficient combined material supply prevents speculative spending");
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_INGOT));
                var secondSale=CommerceService.openAuction(seller.player,f.data,f.state,1,1);
                helper.assertTrue(secondSale.ok(),"Second independent real one-ingot listing");
                var secondOffer=f.state.lot(secondSale.id());
                // Equal actual prices; stable lot identity chooses one whole listing.
                var owner=CommerceState.Owner.hunter(buyer.hunterId);
                var first=firstOffer.id.compareTo(secondOffer.id)<0?firstOffer:secondOffer;
                var unsold=first==firstOffer?secondOffer:firstOffer;
                helper.assertTrue((Boolean)starter.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&owner.equals(first.bidder)&&unsold.bidder==null&&wood.bidder==null
                                &&buyer.marketGold==999_999,
                        "Two fragmented primary lots and one stick support a complete current quote");
                helper.assertTrue((Boolean)starter.invoke(null,f.server,f.data,f.state,buyer,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&buyer.marketGold==999_999&&unsold.bidder==null&&wood.bidder==null,
                        "Funded material prevents another bid before settlement");
                f.state.autonomousWorkshops(false);day++;
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(first.status==CommerceState.LotStatus.STORED&&owner.equals(first.owner)
                                &&unsold.status==CommerceState.LotStatus.STORED&&unsold.owner.equals(CommerceState.Owner.player(seller.player.getUUID())),
                        "First funded lot arrives and the separate unsold item returns to its seller");
                helper.assertTrue(CommerceService.claimLot(seller.player,f.data,f.state,unsold.id).ok(),"Seller reclaims its original unsold ingot");
                var inventory=seller.player.getInventory();ItemStack returned=ItemStack.EMPTY;
                for(int slot=0;slot<36;slot++){
                    var item=inventory.getItem(slot);
                    if(item.is(Items.IRON_INGOT)&&item.getCount()==1){returned=item;inventory.setItem(slot,ItemStack.EMPTY);break;}
                }
                helper.assertTrue(!returned.isEmpty(),"The original reclaimed ingredient actually exists in the inventory");
                seller.player.setItemSlot(EquipmentSlot.MAINHAND,returned);
                f.state.autonomousWorkshops(true);
                var relisted=CommerceService.openAuction(seller.player,f.data,f.state,1,3);
                helper.assertTrue(relisted.ok(),"The reclaimed real item can be listed again for the remaining quote");
                var second=f.state.lot(relisted.id());
                f.controlledActors(buyer,smith);day++;
                helper.assertTrue((Boolean)craft.invoke(null,f.server,f.data,f.state,buyer,first,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&owner.equals(second.bidder)&&wood.bidder==null&&buyer.marketGold==999_998,
                        "Partial primary stock without sticks can quote both missing groups and fund the second real ingot");
                f.state.autonomousWorkshops(false);day++;
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(second.status==CommerceState.LotStatus.STORED&&owner.equals(second.owner),"Actual second lot arrives");
                f.controlledActors(buyer,smith);f.state.autonomousWorkshops(true);day++;
                helper.assertTrue((Boolean)craft.invoke(null,f.server,f.data,f.state,buyer,first,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day))
                                &&owner.equals(wood.bidder)&&buyer.marketGold==999_997,
                        "Complete primary stock now funds the last real ingredient");
                f.state.autonomousWorkshops(false);day=f.cycle+6;
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(wood.status==CommerceState.LotStatus.STORED&&owner.equals(wood.owner),"Actual stick arrives");
                f.controlledActors(buyer,smith);f.state.autonomousWorkshops(true);day++;
                helper.assertTrue((Boolean)craft.invoke(null,f.server,f.data,f.state,buyer,first,day,
                                com.huntersandgates.society.commerce.RegionalAuctionMarket.capture(f.server,f.state,day)),
                        "Complete actual split stock books one native sword commission");
                var order=f.state.orders().stream().filter(o->o.customer.equals(owner)&&o.status==CommerceState.OrderStatus.WORKING)
                        .findFirst().orElseThrow();
                long funded=buyer.marketGold;
                helper.assertTrue(order.npcCraft().primaryLots().size()==2&&funded==999_997-order.fee
                                &&first.status==CommerceState.LotStatus.IN_WORKSHOP&&second.status==CommerceState.LotStatus.IN_WORKSHOP
                                &&wood.status==CommerceState.LotStatus.IN_WORKSHOP,
                        "Native escrow freezes both distinct original ingots and the stick");
                f.state.autonomousWorkshops(false);
                for(int work=1;work<=order.requiredWork;work++)
                    for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day+work,8);
                helper.assertTrue(order.status==CommerceState.OrderStatus.CLAIMED&&buyer.marketGold==funded&&smith.marketGold==50+order.fee
                                &&f.state.lot(first.id)==null&&f.state.lot(second.id)==null&&f.state.lot(wood.id)==null
                                &&f.state.lots().stream().filter(l->l.owner.equals(owner)&&l.status==CommerceState.LotStatus.STORED
                                    &&ItemStack.matches(ItemStack.parseOptional(f.server.registryAccess(),l.stack),new ItemStack(Items.IRON_SWORD))).count()==1,
                        "Only the three real purchased units and paid labor produce exactly one native ordinary sword");
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=120)
    @SuppressWarnings("unchecked")
    public static void concurrentNpcOrdersShareOneNativeProfessionalDayWithPlayerPriority(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            var field=com.huntersandgates.country.CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var cache=(java.util.Map<MinecraftServer,com.huntersandgates.country.CountrySavedData>)field.get(null);
            var prior=com.huntersandgates.country.CountryServer.data(f.server);
            var countries=new com.huntersandgates.country.CountryState(316,new com.huntersandgates.country.CountryConfig(2,8192,1));
            cache.put(f.server,new com.huntersandgates.country.CountrySavedData(countries));
            try{
                var city=countries.country(0).cities().getFirst();
                var smith=f.hunter("Finite daily blacksmith",50);
                var first=f.hunter("First queued armor customer",10_000_000);
                var second=f.hunter("Second queued armor customer",10_000_000);
                helper.assertTrue(LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH),"Native workshop profession");
                smith.professionalReputation=60;
                for(var buyer:List.of(first,second)){
                    buyer.mainWeaponId="minecraft:iron_sword";buyer.weaponLoadoutAssigned=true;
                }
                countries.enroll(seller.player.getUUID(),true,"",city.x(),city.z(),true,null,f.cycle);
                for(var p:List.of(smith,first,second))
                    countries.enroll(p.hunterId,false,"Test",city.x(),city.z(),true,null,f.cycle);
                f.state.autonomousWorkshops(true);
                var ids=new ArrayList<UUID>();
                for(var buyer:List.of(first,second)){
                    seller.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_INGOT,5));
                    var sale=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
                    helper.assertTrue(sale.ok()&&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,sale.id(),20).ok(),
                            "Each customer purchases an independent real material lot");
                    ids.add(sale.id());
                }
                f.state.autonomousWorkshops(false);long day=f.cycle+1;
                for(int pass=0;pass<8;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(ids.stream().map(f.state::lot).allMatch(l->l.status==CommerceState.LotStatus.STORED),
                        "Both finite inputs arrive before booking");
                f.state.autonomousWorkshops(true);
                var boots=com.huntersandgates.society.commerce.NpcArmorRules.Piece.FEET;
                var a=CommerceService.commissionNpcArmor(f.server,f.data,f.state,first.hunterId,smith.hunterId,boots,List.of(ids.getFirst()),day);
                var b=CommerceService.commissionNpcArmor(f.server,f.data,f.state,second.hunterId,smith.hunterId,boots,List.of(ids.getLast()),day);
                helper.assertTrue(a.ok()&&b.ok(),"Two customers can fund distinct queued jobs");
                var x=f.state.order(a.id());var y=f.state.order(b.id());
                helper.assertTrue(x.requiredWork==1&&y.requiredWork==1,"Ordinary experienced-smith orders each need one real work day");
                long firstFunded=first.marketGold,secondFunded=second.marketGold;
                // The third native queue slot belongs to a real player order, with real inputs and fee.
                seller.state().golds=100_000;
                seller.player.getInventory().setItem(0,new ItemStack(Items.IRON_INGOT,2));
                seller.player.getInventory().setItem(1,new ItemStack(Items.STICK));
                var playerBooking=CommerceService.commissionRecipe(seller.player,f.data,f.state,smith.hunterId,
                        ResourceLocation.withDefaultNamespace("iron_sword"));
                helper.assertTrue(playerBooking.ok(),"Existing player commission uses the same native workshop");
                var playerOrder=f.state.order(playerBooking.id());
                helper.assertTrue(playerOrder.requiredWork==1,"The experienced smith's ordinary player job needs one work day");
                f.state.autonomousWorkshops(false);day++;
                var life=SocietyServices.state(f.server).life();
                int startingWork=life.person(smith.hunterId).workDays();
                for(int pass=0;pass<12;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(playerOrder.status==CommerceState.OrderStatus.READY
                                &&x.completedWork==0&&y.completedWork==0
                                &&smith.marketGold==50+playerOrder.fee
                                &&life.person(smith.hunterId).workDays()==startingWork+1,
                        "Funded player work takes priority and uses the actual professional day");
                helper.assertTrue(!LifeState.fromJson(life.toJson()).canRecordProfessionalWork(smith.hunterId,day),
                        "The existing saved life clock cannot reset the consumed work day");
                day++;
                for(int pass=0;pass<12;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                var done=x.status==CommerceState.OrderStatus.CLAIMED?x:y;
                var pending=done==x?y:x;
                helper.assertTrue(done.status==CommerceState.OrderStatus.CLAIMED
                                &&pending.status==CommerceState.OrderStatus.WORKING&&pending.completedWork==0
                                &&smith.marketGold==50+playerOrder.fee+done.fee
                                &&life.person(smith.hunterId).workDays()==startingWork+2,
                        "One native professional day advances exactly one NPC job even under repeated scheduler callbacks");
                var saved=f.state.toTag();
                helper.assertTrue(saved.equals(CommerceState.fromTag(saved).toTag())
                                &&!LifeState.fromJson(life.toJson()).canRecordProfessionalWork(smith.hunterId,day),
                        "Pending order custody and the consumed professional day both survive their existing codecs");
                day++;
                for(int pass=0;pass<12;pass++)CommerceService.advance(f.server,f.data,f.state,day,8);
                helper.assertTrue(x.status==CommerceState.OrderStatus.CLAIMED&&y.status==CommerceState.OrderStatus.CLAIMED
                                &&smith.marketGold==50+playerOrder.fee+x.fee+y.fee
                                &&life.person(smith.hunterId).workDays()==startingWork+3
                                &&first.marketGold==firstFunded&&second.marketGold==secondFunded,
                        "The other customer completes on a later actual work day without another debit");
                for(int i=0;i<2;i++){
                    var buyer=i==0?first:second;
                    var owner=CommerceState.Owner.hunter(buyer.hunterId);
                    helper.assertTrue(ItemStack.parseOptional(f.server.registryAccess(),f.state.lot(ids.get(i)).stack).getCount()==1
                                    &&f.state.lots().stream().filter(l->l.owner.equals(owner)&&l.status==CommerceState.LotStatus.STORED
                                        &&ItemStack.matches(ItemStack.parseOptional(f.server.registryAccess(),l.stack),new ItemStack(Items.IRON_BOOTS))).count()==1,
                            "Every actual customer receives only their own paid reserve piece and original material remainder");
                }
            }finally{cache.put(f.server,prior);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void escrowValidationPrecedesNativeDebitsAndPreservesLongNamedItems(GameTestHelper helper)throws Exception{
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            var smith=f.hunter("Validation smith",50);LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH);
            ItemStack original=markedSword();original.set(DataComponents.CUSTOM_NAME,Component.literal("L".repeat(160)));
            customer.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());customer.player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.DIAMOND));
            customer.state().golds=0;
            helper.assertTrue(!CommerceService.commissionRepair(customer.player,f.data,f.state,smith.hunterId).ok()
                            &&PlayerGuildFunds.balance(customer.player)==0&&ItemStack.matches(customer.player.getMainHandItem(),original)
                            &&customer.player.getOffhandItem().getCount()==1&&f.state.orders().isEmpty(),
                    "An unfunded commission leaves both actual input stacks and native gold untouched");
            customer.state().golds=10_000;var quote=CommerceService.quoteRepair(customer.player,f.data,f.state,smith.hunterId);
            var order=CommerceService.commissionRepair(customer.player,f.data,f.state,smith.hunterId);
            helper.assertTrue(order.ok()&&f.state.order(order.id()).description.length()==160
                            &&PlayerGuildFunds.balance(customer.player)==10_000-quote.fee()
                            &&ItemStack.matches(ItemStack.parseOptional(f.server.registryAccess(),f.state.order(order.id()).inputs.getFirst()),original),
                    "A long real item name cannot throw after payment: only its bounded display label is shortened, preserving exact escrow components");
            helper.assertTrue(CommerceService.cancelOrder(customer.player,f.data,f.state,order.id()).ok()
                            &&CommerceService.claimProceeds(customer.player,f.data,f.state).ok()
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,order.id()).ok()
                            &&PlayerGuildFunds.balance(customer.player)==10_000&&ItemStack.matches(customer.player.getMainHandItem(),original),
                    "Cancelled long-name escrow refunds the exact fee and original named item once");
            var clock=HunterSocietySavedData.class.getDeclaredField("simulationCycle");clock.setAccessible(true);long before=clock.getLong(f.data);
            boolean rejected=false;
            try{clock.setLong(f.data,Long.MAX_VALUE-1);CommerceService.buyInsurance(customer.player,f.data,f.state,7);}
            catch(IllegalArgumentException expected){rejected=true;}
            finally{clock.setLong(f.data,before);}
            helper.assertTrue(rejected&&PlayerGuildFunds.balance(customer.player)==10_000&&f.state.insuranceReserve()==0
                            &&f.state.contracts().isEmpty()&&ItemStack.matches(customer.player.getMainHandItem(),original),
                    "Invalid native deadline arithmetic is rejected before a premium debit, pool mutation or material mutation");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void enchanterConsumesActualBookAndPreservesEquipmentWearAndComponents(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            customer.state().golds=10_000;var enchanter=f.hunter("Working enchanter",50);enchanter.professionalReputation=40;
            LifeService.changeCareer(f.server,enchanter.hunterId,LifeState.Career.ENCHANTER);
            var sharpness=f.server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
            ItemStack book=new ItemStack(Items.ENCHANTED_BOOK);book.enchant(sharpness,2);ItemStack original=markedSword();
            customer.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());customer.player.setItemSlot(EquipmentSlot.OFFHAND,book);
            var quote=CommerceService.quoteEnchant(customer.player,f.data,f.state,enchanter.hunterId);
            var placed=CommerceService.commissionEnchant(customer.player,f.data,f.state,enchanter.hunterId);
            helper.assertTrue(quote.available()&&placed.ok()&&customer.player.getMainHandItem().isEmpty()&&customer.player.getOffhandItem().isEmpty()
                            &&PlayerGuildFunds.balance(customer.player)==10_000-quote.fee(),
                    "Exact quoted payment, real equipment and an actual enchanted book are reserved before work begins");
            var order=f.state.order(placed.id());for(int day=1;day<=order.requiredWork;day++)CommerceService.advance(f.server,f.data,f.state,f.cycle+day,8);
            helper.assertTrue(CommerceService.claimOrder(customer.player,f.data,f.state,placed.id()).ok(),"Funded finite enchantment work completes");
            ItemStack result=customer.player.getMainHandItem();
            helper.assertTrue(EnchantmentHelper.getEnchantmentsForCrafting(result).getLevel(sharpness)==2&&result.getDamageValue()==73
                            &&result.get(DataComponents.CUSTOM_DATA).equals(original.get(DataComponents.CUSTOM_DATA))
                            &&enchanter.marketGold==50+quote.fee()&&enchanter.xp==0,
                    "Only the real book's bounded native enchantment is applied; wear, custom components and native progression are preserved");
            var smite=f.server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SMITE);
            ItemStack incompatible=new ItemStack(Items.ENCHANTED_BOOK);incompatible.enchant(smite,1);customer.player.setItemSlot(EquipmentSlot.OFFHAND,incompatible);
            long balance=PlayerGuildFunds.balance(customer.player);
            helper.assertTrue(!CommerceService.commissionEnchant(customer.player,f.data,f.state,enchanter.hunterId).ok()
                            &&PlayerGuildFunds.balance(customer.player)==balance&&customer.player.getOffhandItem().is(Items.ENCHANTED_BOOK),
                    "Native enchantment incompatibility rejects the commission before consuming either money or book");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void alchemistUsesNativeBrewingRecipeWithActualReagentAndFuel(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            customer.state().golds=10_000;var alchemist=f.hunter("Working alchemist",50);alchemist.professionalReputation=40;
            LifeService.changeCareer(f.server,alchemist.hunterId,LifeState.Career.ALCHEMIST);
            customer.player.setItemSlot(EquipmentSlot.MAINHAND,PotionContents.createItemStack(Items.POTION,Potions.WATER));
            customer.player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.NETHER_WART));
            customer.player.getInventory().setItem(1,new ItemStack(Items.BLAZE_POWDER));
            var quote=CommerceService.quoteBrew(customer.player,f.data,f.state,alchemist.hunterId);
            var placed=CommerceService.commissionBrew(customer.player,f.data,f.state,alchemist.hunterId);
            helper.assertTrue(quote.available()&&placed.ok()&&customer.player.getMainHandItem().isEmpty()
                            &&customer.player.getOffhandItem().isEmpty()&&customer.player.getInventory().getItem(1).isEmpty(),
                    "Native brewing input, actual reagent and fuel all leave inventory into escrow before a potion can be produced");
            var order=f.state.order(placed.id());for(int day=1;day<=order.requiredWork;day++)CommerceService.advance(f.server,f.data,f.state,f.cycle+day,8);
            helper.assertTrue(CommerceService.claimOrder(customer.player,f.data,f.state,placed.id()).ok()
                            &&customer.player.getMainHandItem().getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY).potion().orElseThrow().equals(Potions.AWKWARD)
                            &&alchemist.marketGold==50+quote.fee()&&PlayerGuildFunds.balance(customer.player)==10_000-quote.fee(),
                    "The real brewing registry produces exactly its awkward potion and actual labor payment transfers to the alchemist");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void managerEarnsOnlyForActualCollectedProceedsAndRefundsIdleDays(GameTestHelper helper){
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)){
            customer.state().golds=10_000;helper.getLevel().addNewPlayer(customer.player);
            var manager=f.hunter("Account manager",40);manager.dailySalary=100;LifeService.changeCareer(f.server,manager.hunterId,LifeState.Career.RESEARCHER);
            var contract=CommerceService.hireManager(customer.player,f.data,f.state,manager.hunterId,3);
            helper.assertTrue(contract.ok()&&PlayerGuildFunds.balance(customer.player)==9970,"Manager retainer is prepaid from the real native wallet");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            helper.assertTrue(manager.marketGold==40,"An idle day with no account work cannot earn gold or professional experience");
            var buyer=f.hunter("Manager's auction buyer",1000);customer.player.setItemSlot(EquipmentSlot.MAINHAND,markedSword());
            var auction=CommerceService.openAuction(customer.player,f.data,f.state,20,1);
            helper.assertTrue(auction.ok()&&CommerceService.bidHunter(f.server,f.data,f.state,buyer.hunterId,auction.id(),20).ok(),"Real sale creates pending proceeds");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            helper.assertTrue(PlayerGuildFunds.balance(customer.player)==9990&&manager.marketGold==50&&buyer.marketGold==980,
                    "The manager actually deposits sale proceeds and earns one 10-gold work payment from the retainer");
            helper.assertTrue(CommerceService.cancelContract(customer.player,f.data,f.state,contract.id()).ok()
                            &&CommerceService.claimProceeds(customer.player,f.data,f.state).ok()&&PlayerGuildFunds.balance(customer.player)==10010
                            &&manager.marketGold+buyer.marketGold+PlayerGuildFunds.balance(customer.player)==11040,
                    "Unused work days refund exactly; all three native wallets conserve their combined original gold");
        }helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void unavailableWorkerRefundsActualMaterialsWithoutManufacturedProduct(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            customer.state().golds=10_000;var smith=f.hunter("Interrupted smith",50);
            LifeService.changeCareer(f.server,smith.hunterId,LifeState.Career.BLACKSMITH);
            customer.player.setItemSlot(EquipmentSlot.MAINHAND,markedSword());customer.player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.DIAMOND));
            var result=CommerceService.commissionRepair(customer.player,f.data,f.state,smith.hunterId);
            helper.assertTrue(result.ok(),"Interrupted commission begins with real resources");smith.status=HunterLifeStatus.DEAD;
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);var order=f.state.order(result.id());
            helper.assertTrue(order.status==CommerceState.OrderStatus.CANCELLED&&order.outputs.isEmpty()
                            &&CommerceService.claimProceeds(customer.player,f.data,f.state).ok()
                            &&CommerceService.claimOrder(customer.player,f.data,f.state,result.id()).ok()
                            &&PlayerGuildFunds.balance(customer.player)==10_000&&smith.marketGold==50,
                    "A deceased worker cannot produce goods: native fee and original material are refundable once");
            helper.assertTrue(customer.player.getMainHandItem().getDamageValue()==73
                            &&customer.player.getInventory().items.stream().filter(s->s.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum()==1,
                    "Cancellation returns the damaged original plus its unconsumed diamond, never a repaired duplicate");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void insurancePaysOneObservedDeathFromActualPremiumsOnly(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            customer.state().golds=1000;
            helper.assertTrue(CommerceService.buyInsurance(customer.player,f.data,f.state,7).ok()
                            &&PlayerGuildFunds.balance(customer.player)==650&&f.state.insuranceReserve()==350,
                    "A real native premium funds the entire insurer reserve");
            customer.player.setInvulnerable(false);customer.player.invulnerableTime=0;
            customer.player.hurt(customer.player.damageSources().genericKill(),Float.MAX_VALUE);
            helper.assertTrue(!customer.player.isAlive(),"The real player death event is observed");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            helper.assertTrue(CommerceService.claimProceeds(customer.player,f.data,f.state).ok()
                            &&PlayerGuildFunds.balance(customer.player)==1000&&f.state.insuranceReserve()==0,
                    "The claim can pay only 350 available gold, even though the advertised limit is higher");
            CommerceService.recordDeath(customer.player);CommerceService.advance(f.server,f.data,f.state,f.cycle+2,8);
            helper.assertTrue(!CommerceService.claimProceeds(customer.player,f.data,f.state).ok(),"A paid claim cannot be replayed from another death callback or simulation day");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void paidSecurityReservesRealHunterDefendsAndRefundsUnusedRetainer(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var customer=TestHunters.unawakened(helper)) {
            customer.state().golds=10_000;helper.getLevel().addNewPlayer(customer.player);
            var profile=f.hunter("Contract guard",100);profile.dailySalary=75;
            var guard=f.materialize(profile);guard.setPos(customer.player.getX()+2,customer.player.getY(),customer.player.getZ());
            var quote=CommerceService.quoteSecurity(customer.player,f.data,profile.hunterId,3);
            long providerBefore=profile.marketGold;long rate=quote.fee()/3;
            var hired=CommerceService.hireSecurity(customer.player,f.data,f.state,profile.hunterId,3);
            helper.assertTrue(quote.available()&&hired.ok()&&quote.fee()>0&&PlayerGuildFunds.balance(customer.player)==10_000-quote.fee(),
                    "Actual nearby security must charge its native displayed price; quote="+quote+", hire="+hired+", balance="+PlayerGuildFunds.balance(customer.player));
            helper.assertTrue(CommerceService.securityReserved(profile.hunterId)&&!profile.isOperationallyIdle()&&!profile.isAvailable()
                            &&!profile.isAvailableForPublicContract(helper.getLevel().getGameTime()),
                    "The same native hunter cannot accept guild, public-party or independent work during paid duty");
            helper.assertTrue(!HunterCombatRelationManager.isAllianceMode(customer.player)&&HunterCombatRelationManager.isGameplayAlly(customer.player,guard),
                    "The actual native ally resolver recognizes funded security without changing the player's ally-selection mode");
            var threat=EntityType.HUSK.create(helper.getLevel());
            try {
                threat.setPos(customer.player.getX()+4,customer.player.getY(),customer.player.getZ());
                threat.setNoAi(true);threat.setNoGravity(true);helper.getLevel().addFreshEntity(threat);threat.setTarget(customer.player);
                for(int observed=1;observed<=5;observed++){guard.tickCount=20*observed;CommerceService.entityTick(guard);}
                helper.assertTrue(guard.getTarget()==threat,"The loaded paid guard targets a real monster threatening its customer");
                CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
                helper.assertTrue(profile.marketGold==providerBefore+rate,"One observed day pays exactly the quoted native daily rate from escrow");
                CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
                helper.assertTrue(profile.marketGold==providerBefore+rate&&CommerceService.cancelContract(customer.player,f.data,f.state,hired.id()).ok()
                                &&CommerceService.claimProceeds(customer.player,f.data,f.state).ok()
                                &&PlayerGuildFunds.balance(customer.player)==10_000-rate,
                        "Repeated cycles do not pay twice, and cancellation refunds both unused days exactly once");
                helper.assertTrue(!CommerceService.securityReserved(profile.hunterId)&&profile.isOperationallyIdle()
                                &&!HunterCombatRelationManager.isGameplayAlly(customer.player,guard)&&!HunterCombatRelationManager.isAllianceMode(customer.player)
                                &&!CommerceService.claimProceeds(customer.player,f.data,f.state).ok(),
                        "Released security returns to native availability with no replayable refund");
            } finally {threat.discard();}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=40)
    public static void malformedEscrowIsRejectedRatherThanInventingMoney(GameTestHelper helper) {
        CommerceState state=new CommerceState();CompoundTag future=state.toTag();future.putInt("schema",2);
        boolean rejected=false;try{CommerceState.fromTag(future);}catch(IllegalArgumentException expected){rejected=true;}
        helper.assertTrue(rejected,"Unknown future commerce schema requires enclosing save quarantine");
        CompoundTag corrupt=state.toTag();corrupt.putLong("insurance_reserve",-1);
        rejected=false;try{CommerceState.fromTag(corrupt);}catch(IllegalArgumentException expected){rejected=true;}
        helper.assertTrue(rejected,"Negative insurer reserve cannot become a fresh default balance");
        helper.succeed();
    }

    private static ItemStack markedSword() {
        ItemStack item=new ItemStack(Items.DIAMOND_SWORD);item.setDamageValue(73);
        item.set(DataComponents.CUSTOM_NAME,Component.literal("Unique escrow test sword"));
        CompoundTag tag=new CompoundTag();tag.putString("serial","one-original");tag.putInt("remaining_charge",4);
        item.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return item;
    }
    private static HunterSocietySavedData load(CompoundTag tag,HolderLookup.Provider registries)throws Exception {
        var method=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);method.setAccessible(true);
        return (HunterSocietySavedData)method.invoke(null,tag,registries);
    }
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;final MinecraftServer server;final HunterSocietySavedData data;final SocietyServicesCarrier carrier;
        final SocietyServicesState previous;final Tag quarantine;final CommerceState state;final long cycle;
        final List<SocietyHunterProfile> profiles=new ArrayList<>();final List<HunterEntity> entities=new ArrayList<>();
        Fixture(GameTestHelper helper) {
            this.helper=helper;server=helper.getLevel().getServer();data=HunterSocietySavedData.get(server.overworld());
            carrier=(SocietyServicesCarrier)(Object)data;previous=carrier.hg$getServices();quarantine=carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(new SocietyServicesState());carrier.hg$setQuarantinedServices(null);state=SocietyServices.state(server).commerce();
            SocietyServices.state(server).life().settings(false,true);cycle=Math.max(0,data.getSimulationCycle());
        }
        SocietyHunterProfile hunter(String name,long gold) {return hunter(name,gold,"Fighter");}
        SocietyHunterProfile hunter(String name,long gold,String role) {
            var hunter=new SocietyHunterProfile(UUID.randomUUID(),null,name,"E",role);hunter.level=1;hunter.potential=50;
            hunter.awakeningPower=100;hunter.powerCeiling=500;hunter.marketGold=gold;hunter.markIndependent();HunterProgressionRules.recalculatePower(hunter);
            data.putHunterProfile(hunter);profiles.add(hunter);
            var life=SocietyServices.state(server).life();life.enroll(hunter.hunterId,LifeState.Career.HUNTER,role.equalsIgnoreCase("Ranger")?LifeState.Specialty.MARKSMAN:LifeState.Specialty.FRONTLINE,"Learn",false,25,false,cycle,0,0);
            life.observe(hunter.hunterId,cycle,0,0,true,false,0,LifeState.Routine.AVAILABLE);return hunter;
        }
        /** A controlled provider sample is a completed actor snapshot, not a partially rewritten cursor. */
        @SuppressWarnings("unchecked")
        void controlledActors(SocietyHunterProfile... selected)throws ReflectiveOperationException {
            var field=CommerceState.class.getDeclaredField("pendingHunters");field.setAccessible(true);
            var actors=(List<UUID>)field.get(state);actors.clear();
            for(var p:selected)actors.add(p.hunterId);
            var cursor=CommerceState.class.getDeclaredField("hunterCursor");cursor.setAccessible(true);
            cursor.setInt(state,actors.size());
        }
        CommerceState.Lot sellToNpc(TestHunters seller,SocietyHunterProfile buyer,ItemStack item) {
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,item.copy());var opened=CommerceService.openAuction(seller.player,data,state,20,1);
            helper.assertTrue(opened.ok()&&CommerceService.bidHunter(server,data,state,buyer.hunterId,opened.id(),20).ok(),"Fixture uses funded auction through production API");
            CommerceService.advance(server,data,state,cycle+1,8);CommerceService.advance(server,data,state,cycle+1,8);
            return state.lot(opened.id());
        }
        HunterEntity materialize(SocietyHunterProfile profile) {
            var hunter=(HunterEntity)SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            BlockPos position=helper.absolutePos(new BlockPos(1,2,1));hunter.setPos(position.getX()+0.5,position.getY(),position.getZ()+0.5);
            hunter.setNoGravity(true);hunter.setNoAi(true);HunterPresenceManager.syncIdentity(profile,hunter,helper.getLevel().getGameTime());
            helper.assertTrue(helper.getLevel().addFreshEntity(hunter),"Real native hunter materializes in the test level");
            profile.presenceEntityId=hunter.getUUID();entities.add(hunter);return hunter;
        }
        @Override public void close() {
            for(var entity:entities)entity.discard();for(var profile:profiles)data.allHunterProfiles().remove(profile);
            carrier.hg$setServices(previous);carrier.hg$setQuarantinedServices(quarantine);data.setDirty();
        }
    }
}
