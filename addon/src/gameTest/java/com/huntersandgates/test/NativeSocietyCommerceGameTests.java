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
    public static void markedPrintAuctionUsesNativeFundsAndRetainsExactHistoricalCopy(GameTestHelper helper) {
        try(Fixture f=new Fixture(helper);var seller=TestHunters.unawakened(helper)){
            seller.state().golds=1000;
            var raw=UUID.randomUUID();
            var id=new UUID(raw.getMostSignificantBits(),raw.getLeastSignificantBits()^Math.floorMod(raw.hashCode(),4));
            var collector=f.hunter(id,"Print collector",1000);
            var feature=new com.huntersandgates.immersion.HunterPublicityService.Feature(
                    UUID.randomUUID(),"Recorded subject","E",
                    new com.huntersandgates.immersion.PublicityRules.Counts(5,0,0,0),f.cycle);
            // A controlled produced-item fixture, not a simulated native raid or publication.
            var original=com.huntersandgates.immersion.HunterPublicityService.createCommissionEdition(
                    feature,f.cycle,com.huntersandgates.immersion.PublicityOrder.Edition.MAGAZINE);
            helper.assertTrue(com.huntersandgates.immersion.PrintedCollectible.read(original)!=null
                            &&com.huntersandgates.immersion.PrintedCollectible.read(new ItemStack(Items.PAPER))==null,
                    "Only a classified historical print enters the collectible path");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var opened=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
            helper.assertTrue(opened.ok()&&seller.player.getMainHandItem().isEmpty(),"Escrow takes the actual print");
            helper.assertTrue(!CommerceService.bidHunter(f.server,f.data,f.state,collector.hunterId,opened.id(),31).ok()
                            &&collector.marketGold==1000,"A collectible above the provisional ceiling cannot debit an NPC");
            helper.assertTrue(CommerceService.bidHunter(f.server,f.data,f.state,collector.hunterId,opened.id(),20).ok()
                            &&collector.marketGold==980,"The same real native bid path funds a collectible");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+1,8);
            var lot=f.state.lot(opened.id());
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(collector.hunterId))
                            &&lot.status==CommerceState.LotStatus.STORED&&!lot.equipped
                            &&ItemStack.matches(original,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                    "Settlement transfers one exact print without equipping it");
            helper.assertTrue(CommerceService.claimProceeds(seller.player,f.data,f.state).ok()
                            &&PlayerGuildFunds.balance(seller.player)==1020,
                    "The seller receives the original funded payment");
            seller.player.setItemSlot(EquipmentSlot.MAINHAND,original.copy());
            var duplicate=CommerceService.openAuction(seller.player,f.data,f.state,20,1);
            helper.assertTrue(duplicate.ok()&&!CommerceService.bidHunter(f.server,f.data,f.state,
                            collector.hunterId,duplicate.id(),20).ok()&&collector.marketGold==980,
                    "A collector declines a duplicate subject and edition");
            helper.assertTrue(CommerceService.cancelAuction(seller.player,f.data,f.state,duplicate.id()).ok(),
                    "Fixture removes the competing duplicate listing");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+14,8);
            helper.assertTrue(lot.status==CommerceState.LotStatus.STORED,"Print remains in the collection during its retention interval");
            CommerceService.advance(f.server,f.data,f.state,f.cycle+15,8);
            helper.assertTrue(lot.status==CommerceState.LotStatus.AUCTION&&lot.reserve==15
                            &&ItemStack.matches(original,ItemStack.parseOptional(f.server.registryAccess(),lot.stack)),
                    "Later resale lists the same stored historical copy, not newly printed stock");
            var restored=CommerceState.fromTag(f.state.toTag()).lot(lot.id);
            helper.assertTrue(restored!=null&&restored.stack.equals(lot.stack)&&restored.owner.equals(lot.owner),
                    "Existing save preserves the exact collectible and ownership");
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

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void industrialMaterialUsesOnlyExactRegisteredNativeRecipes(GameTestHelper helper){
        var server=helper.getLevel().getServer();
        ItemStack raw=new ItemStack(Items.STRING,8);
        var output=com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,raw);
        helper.assertTrue(output.is(Items.WHITE_WOOL)&&output.getCount()==2&&raw.getCount()==8,
                "Eight actual string items satisfy two registered native wool batches; preview does not consume the original");
        var slime=com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,new ItemStack(Items.SLIME_BALL,18));
        helper.assertTrue(slime.is(Items.SLIME_BLOCK)&&slime.getCount()==2,"Actual slime recipe uses all eighteen original inputs");
        helper.assertTrue(com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,new ItemStack(Items.STRING,7)).isEmpty(),
                "A partial batch cannot silently destroy leftover stock");
        var bone=com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,new ItemStack(Items.BONE,10));
        helper.assertTrue(bone.is(Items.BONE_MEAL)&&bone.getCount()==30,"Native bone meal recipe preserves the expected three-item output per original bone");
        helper.assertTrue(com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,new ItemStack(Items.BONE,22)).isEmpty(),
                "A native recipe that exceeds the single output stack bound must preserve the unprocessed original");
        var hide=com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,new ItemStack(Items.RABBIT_HIDE,12));
        var shard=com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,new ItemStack(Items.PRISMARINE_SHARD,12));
        var cream=com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,new ItemStack(Items.MAGMA_CREAM,12));
        helper.assertTrue(hide.is(Items.LEATHER)&&hide.getCount()==3
                &&shard.is(Items.PRISMARINE)&&shard.getCount()==3
                &&cream.is(Items.MAGMA_BLOCK)&&cream.getCount()==3,"Registered native construction and leather recipes use exact complete batches");
        raw.set(DataComponents.CUSTOM_NAME,Component.literal("Original marked materials"));
        helper.assertTrue(com.huntersandgates.immersion.IndustrialMaterialWork.plan(server,raw).isEmpty()&&raw.getCount()==8,
                "An exact named input cannot silently lose its components");
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void industrialSourceLotsCannotBypassTheirMarketThroughPrivateSales(GameTestHelper helper){
        try(Fixture f=new Fixture(helper)){
            var seller=f.hunter("Material owner",1000);var buyer=f.hunter("Private bidder",1000);
            UUID source=UUID.randomUUID(),id=CommerceState.materialLotId(source);
            var root=f.state.toTag();var tag=new CompoundTag();
            tag.putUUID("id",id);tag.putUUID("dungeon_material_source",source);
            var owner=new CompoundTag();owner.putUUID("id",seller.hunterId);owner.putString("kind","HUNTER");
            tag.put("owner",owner);tag.put("stack",new ItemStack(Items.STRING,8).save(f.server.registryAccess()));
            tag.putString("title","Recovered material fixture");tag.putString("status","STORED");
            tag.putLong("created",f.cycle);tag.putLong("opened",0);tag.putLong("ends",0);
            tag.putLong("reserve",0);tag.putLong("bid",0);tag.putInt("bids",0);
            tag.putBoolean("equipped",false);tag.putString("previous_weapon","");tag.putLong("last_action",-1);
            ((net.minecraft.nbt.ListTag)root.get("lots")).add(tag);
            var restored=CommerceState.fromTag(root);
            var services=SocietyServices.state(f.server);
            f.carrier.hg$setServices(new SocietyServicesState(services.life(),restored,services.civic(),
                    services.policyRevision(),services.cityLife(),services.transport()));
            var original=restored.toTag();
            var denied=CommerceService.purchasePrivateLot(f.server,f.data,restored,buyer.hunterId,seller.hunterId,id,500);
            helper.assertTrue(!denied.ok()&&buyer.marketGold==1000&&seller.marketGold==1000
                    &&restored.payments().isEmpty()&&original.equals(restored.toTag()),
                    "Private broker cannot bypass workshop and source-lot sale checks or debit either native wallet");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void materialEscrowRecoveryReceiptsSurviveNativeNbtPruning(GameTestHelper helper){
        com.huntersandgates.society.commerce.MaterialEscrowChecks.claimedMaterialRetainsSourceAfterWarehousePruneAndSave(helper);
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void materialEscrowRecoveryCapacityNeverEvictsOriginalSources(GameTestHelper helper){
        com.huntersandgates.society.commerce.MaterialEscrowChecks.recoveryHistoryNeverEvictsReceiptsAtCapacity(helper);
        helper.succeed();
    }
    @GameTest(template="empty",batch=BATCH,timeoutTicks=60)
    public static void materialEscrowNativeNbtRequiresExactSourceBoundOwnership(GameTestHelper helper){
        com.huntersandgates.society.commerce.MaterialEscrowChecks.onlySourceBoundMaterialLotsMayHaveGuildOwnership(helper);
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
        SocietyHunterProfile hunter(String name,long gold) {
            return hunter(UUID.randomUUID(),name,gold);
        }
        SocietyHunterProfile hunter(UUID id,String name,long gold) {
            var hunter=new SocietyHunterProfile(id,null,name,"E","Fighter");hunter.level=1;hunter.potential=50;
            hunter.awakeningPower=100;hunter.powerCeiling=500;hunter.marketGold=gold;hunter.markIndependent();HunterProgressionRules.recalculatePower(hunter);
            data.putHunterProfile(hunter);profiles.add(hunter);
            var life=SocietyServices.state(server).life();life.enroll(hunter.hunterId,LifeState.Career.HUNTER,LifeState.Specialty.FRONTLINE,"Learn",false,25,false,cycle,0,0);
            life.observe(hunter.hunterId,cycle,0,0,true,false,0,LifeState.Routine.AVAILABLE);return hunter;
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
