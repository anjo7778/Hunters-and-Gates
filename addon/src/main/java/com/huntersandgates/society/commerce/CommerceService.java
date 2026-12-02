package com.huntersandgates.society.commerce;

import com.huntersandgates.society.SocietyServices;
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
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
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
                              long endsCycle, boolean ownSeller, boolean mayBid) {}
    public record LotView(UUID id, String title, String status, boolean mayClaim, boolean equipped) {}
    public record OrderView(UUID id, String title, String status, int completedWork, int requiredWork, boolean mayClaim) {}
    public record ContractView(UUID id,String title,String status,long endsCycle,long unusedRetainer,boolean mayCancel) {}
    public record Quote(boolean available,String message,long fee,int days) {}
    public record SpecialistView(UUID id, String name, String profession, boolean canRepair, boolean canCraft,
                                 boolean canManage, boolean canSponsor, boolean canGuard) {}
    public record Snapshot(List<AuctionView> auctions, List<LotView> lots, List<OrderView> orders,
                           List<SpecialistView> specialists, List<String> contracts, long pendingProceeds, int backlog,
                           List<ContractView> contractRows) {}
    private record PreparedCraft(Quote quote,String title,List<CompoundTag> inputs,List<CompoundTag> outputs,int[] used,MasterworkDesigns.Key study) {}
    private record PreparedHands(Quote quote,String title,List<CompoundTag> inputs,List<CompoundTag> outputs,int fuelSlot) {}
    private static final long MAX_WALLET = 1_000_000_000_000_000L;
    private static final String OWNED_VIEW = "huntersgates:commerce_owned_view";
    private CommerceService() {}

    public static Result openAuction(ServerPlayer player, HunterSocietySavedData data, CommerceState state,
                                     long reserve, int days) {
        thread(player.server); prune(state);
        if (reserve < 1 || reserve > CommerceState.MAX_PRICE || days < 1 || days > 7) return fail("Choose a reserve of at least 1 gold and a duration of 1–7 society days.");
        if (state.lots.size() >= CommerceState.MAX_LOTS) return fail("The auction warehouse is full. Claim completed lots first.");
        if (state.lots.values().stream().filter(l -> l.owner.equals(Owner.player(player.getUUID())) && l.status == LotStatus.AUCTION).count() >= 8)
            return fail("You already have eight open auctions.");
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty() || !HunterMarketManager.isPersonalMarketSellable(held)&&!(state.autonomousWorkshops()&&(repairSupply(held)||craftSupply(held)||bowSupply(held)||arrowMaterialId(held)!=null||ordinaryArrowStock(held)||ordinaryArmorStock(held)))) return fail("Hold an item eligible for the native Hunter market or an enabled ordinary workshop supply.");
        ItemStack stack = held.copy();
        CompoundTag encoded = encode(stack, player.server);
        if (encoded.toString().length() > 65_536) return fail("This item's data is too large for the auction warehouse.");
        long cycle = data.getSimulationCycle();
        if (cycle > Long.MAX_VALUE - days) return fail("The society clock cannot schedule this auction.");
        Lot lot = new Lot(UUID.randomUUID(), Owner.player(player.getUUID()), encoded, name(stack), cycle);
        lot.stockCountry = RegionalFreightService.residence(player.server, lot.owner);
        startAuction(lot, reserve, days, cycle);
        state.lots.put(lot.id, lot); held.shrink(stack.getCount()); state.changed(); data.setDirty();
        return ok("Auction opened. The exact held item is in escrow; your native gold wallet is unchanged.", lot.id);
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
        lot.status = LotStatus.STORED; lot.endsCycle = data.getSimulationCycle();lot.markAvailable(lot.endsCycle); state.changed(); data.setDirty();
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
        player.getInventory().setItem(empty, stack);
        lot.stack = new CompoundTag(); lot.status = LotStatus.CLAIMED; state.changed(); data.setDirty();
        return ok("Item claimed with its original components and condition.", id);
    }

    public static Result claimOrder(ServerPlayer player, HunterSocietySavedData data, CommerceState state, UUID id) {
        thread(player.server); Order order = state.orders.get(id);
        if (order == null || !order.customer.equals(Owner.player(player.getUUID()))) return fail("That commission does not belong to you.");
        if (order.status != OrderStatus.READY && order.status != OrderStatus.CANCELLED) return fail("This commission is not ready to claim.");
        List<CompoundTag> source = order.status == OrderStatus.READY ? order.outputs : order.inputs;
        List<ItemStack> stacks = new ArrayList<>();
        for (CompoundTag tag : source) {
            ItemStack item = decode(tag, player.server); if (item.isEmpty()) return fail("A required item registry is unavailable; the saved commission remains preserved.");
            stacks.add(item);
        }
        List<Integer> slots = emptySlots(player);
        if (slots.size() < stacks.size()) return fail("Keep " + stacks.size() + " inventory slots empty to collect the commission.");
        for (int i = 0; i < stacks.size(); i++) player.getInventory().setItem(slots.get(i), stacks.get(i));
        order.inputs.clear(); order.outputs.clear(); order.status = OrderStatus.CLAIMED;
        state.changed(); data.setDirty(); return ok("Commission collected.", id);
    }

    public static Result cancelOrder(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID id) {
        thread(player.server);Order order=state.orders.get(id);
        if(order==null||!order.customer.equals(Owner.player(player.getUUID()))||order.status!=OrderStatus.WORKING)return fail("That working commission does not belong to you.");
        if(state.payments.size()>=CommerceState.MAX_PAYMENTS-3)return fail("Collect existing payments first.");
        long earned=order.fee*order.completedWork/order.requiredWork;
        payment(state,Owner.hunter(order.specialist),earned,"Completed commission work before cancellation");
        payment(state,Owner.player(order.player),order.fee-earned,"Unused commission labor refund");
        order.outputs.clear();order.designStudy=null;order.status=OrderStatus.CANCELLED;state.changed();data.setDirty();
        return ok("Commission cancelled. Original materials and unused labor are ready to collect; completed work has been paid.",id);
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
        return commissionCraft(player,data,state,specialistId,recipeId,false,false);
    }

    /** Optional exceptional craftsmanship; the same native recipe escrow and work transaction own it. */
    public static Result commissionMasterwork(ServerPlayer player,HunterSocietySavedData data,CommerceState state,
                                              UUID specialistId,ResourceLocation recipeId) {
        return commissionCraft(player,data,state,specialistId,recipeId,true,false);
    }

    public static Result commissionSignature(ServerPlayer player,HunterSocietySavedData data,CommerceState state,
                                             UUID specialistId,ResourceLocation recipeId) {
        return commissionCraft(player,data,state,specialistId,recipeId,true,true);
    }

    private static Result commissionCraft(ServerPlayer player,HunterSocietySavedData data,CommerceState state,
                                          UUID specialistId,ResourceLocation recipeId,boolean masterwork,boolean signature) {
        thread(player.server);prune(state);PreparedCraft prepared=prepareCraft(player,data,state,specialistId,recipeId,masterwork,signature);
        if(!prepared.quote.available())return fail(prepared.quote.message());
        long fee=prepared.quote.fee();int days=prepared.quote.days();
        Order order=new Order(UUID.randomUUID(),player.getUUID(),specialistId,prepared.title,prepared.inputs,prepared.outputs,fee,days,data.getSimulationCycle());
        order.profession=profession(player.server,data.getHunterProfile(specialistId));
        order.designStudy=prepared.study();
        if(!PlayerGuildFunds.spend(player,fee))return fail("This commission costs "+fee+" gold in labor, plus its ingredients.");
        for(int slot=0;slot<prepared.used.length;slot++)if(prepared.used[slot]>0)player.getInventory().getItem(slot).shrink(prepared.used[slot]);
        state.orders.put(order.id,order);state.changed();data.setDirty();
        return ok("Commission accepted: "+fee+" gold, "+days+" completed work days. Materials and fee are in escrow.",order.id);
    }

    public static Quote quoteRecipe(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialistId,ResourceLocation recipeId) {
        thread(player.server);return prepareCraft(player,data,state,specialistId,recipeId,false,false).quote;
    }

    public static Quote quoteMasterwork(ServerPlayer player,HunterSocietySavedData data,CommerceState state,
                                        UUID specialistId,ResourceLocation recipeId) {
        thread(player.server);return prepareCraft(player,data,state,specialistId,recipeId,true,false).quote;
    }

    public static Quote quoteSignature(ServerPlayer player,HunterSocietySavedData data,CommerceState state,
                                       UUID specialistId,ResourceLocation recipeId) {
        thread(player.server);return prepareCraft(player,data,state,specialistId,recipeId,true,true).quote;
    }

    public static boolean masterworkQualified(MinecraftServer server,SocietyHunterProfile specialist) {
        if(!canWork(server,specialist))return false;
        var services=SocietyServices.state(server);
        if(services==null)return false;
        var person=services.life().person(specialist.hunterId);
        var registration=services.civic().registration(specialist.hunterId);
        return person!=null&&person.active()&&person.career()==com.huntersandgates.society.life.LifeState.Career.BLACKSMITH
                &&(registration==null||!registration.concealed())
                &&MasterworkRules.qualified(person.workDays(),specialist.professionalReputation);
    }

    private static PreparedCraft prepareCraft(ServerPlayer player,HunterSocietySavedData data,CommerceState state,
                                               UUID specialistId,ResourceLocation recipeId,boolean masterwork,boolean signature) {
        SocietyHunterProfile specialist=data.getHunterProfile(specialistId);
        if (!canWork(player.server, specialist) || !specialist(player.server, specialist)) return craftFailure("Choose an available specialist.");
        if(masterwork&&(!masterworkQualified(player.server,specialist)||recipeId==null
                ||!"minecraft".equals(recipeId.getNamespace())))
            return craftFailure("Masterwork requires an available master blacksmith and a supported ordinary Minecraft equipment recipe.");
        if (state.orders.size() >= CommerceState.MAX_ORDERS || activeOrders(state, specialistId) >= 3) return craftFailure("This workshop's commission queue is full.");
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
        if (!professionAllows(player.server, specialist, result)) return craftFailure("That recipe belongs to another specialist profession.");
        int rarity = result.getRarity().ordinal();
        if (rarity > 0 && specialist.professionalReputation < rarity * 15) return craftFailure("This specialist needs more earned professional reputation for that item.");
        int days = CommerceRules.workDays(specialist.professionalReputation, rarity);
        long value = nativeValue(result,data);
        String detail="Labor plus the selected native recipe's real ingredients.";
        MasterworkDesigns.Key study=null;
        if(masterwork){
            // Deliberately restrict this first technique to unmodified vanilla equipment.
            // Custom Phase 6 equipment tiers, rarity, attack, protection and enchantments are not rewritten.
            var item=result.getItem();
            int improved=MasterworkRules.improvedDurability(result.getMaxDamage());
            if(!"minecraft".equals(BuiltInRegistries.ITEM.getKey(item).getNamespace())
                    ||!(item instanceof SwordItem||item instanceof DiggerItem||item instanceof ArmorItem||item instanceof ShieldItem)
                    ||result.getCount()!=1||result.isDamaged()||!result.isDamageableItem()||improved==0
                    ||!ItemStack.isSameItemSameComponents(result,new ItemStack(item)))
                return craftFailure("This recipe does not produce supported, ordinary unmodified equipment for masterwork.");
            String recipeKey=recipeId.toString(),itemKey=BuiltInRegistries.ITEM.getKey(item).toString();
            if(MasterworkDesigns.validId(recipeKey)&&MasterworkDesigns.validId(itemKey))
                study=new MasterworkDesigns.Key(specialistId,recipeKey,itemKey);
            if(signature&&(study==null||!state.designs.unlocked(study)))
                return craftFailure("This blacksmith has not discovered a signature design for this exact recipe and item.");
            if(signature)improved=MasterworkDesigns.signatureDurability(result.getMaxDamage());
            int extras=signature?MasterworkDesigns.SIGNATURE_MATERIALS:MasterworkRules.EXTRA_MATERIALS;
            for(int extra=0;extra<extras;extra++){
                int found=-1;
                for(int slot=0;slot<used.length;slot++){
                    ItemStack candidate=player.getInventory().getItem(slot);
                    if(candidate.getCount()>used[slot]&&!candidate.hasCraftingRemainingItem()
                            &&"minecraft".equals(BuiltInRegistries.ITEM.getKey(candidate.getItem()).getNamespace())
                            &&ItemStack.isSameItemSameComponents(candidate,new ItemStack(candidate.getItem()))
                            &&item.isValidRepairItem(result,candidate)){found=slot;break;}
                }
                if(found<0)return craftFailure("Bring "+extras+" additional ordinary native repair materials beyond the recipe ingredients.");
                used[found]++;
                inputs.add(encode(player.getInventory().getItem(found).copyWithCount(1),player.server));
            }
            result.set(net.minecraft.core.component.DataComponents.MAX_DAMAGE,improved);
            result.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal(signature?"Signature Masterwork ":"Masterwork ").append(result.getHoverName()));
            if(signature){
                days+=MasterworkDesigns.SIGNATURE_WORK_DAYS;
                detail="Signature design: actual recipe ingredients, four extra native repair materials, four extra work days, and 25% additional maximum durability (rounded down).";
                study=null; // Signature products do not research further automatic upgrades.
            }else{
                days=MasterworkRules.workDays(days);
                detail="Masterwork: actual recipe ingredients, two extra native repair materials, two extra work days, and 15% additional maximum durability (rounded down).";
            }
        }
        List<CompoundTag> outputs = new ArrayList<>(); outputs.add(encode(result, player.server));
        for (ItemStack remainder : recipe.getRemainingItems(input)) if (!remainder.isEmpty()) outputs.add(encode(remainder, player.server));
        long fee = CommerceRules.workFee(value, days);
        return new PreparedCraft(new Quote(true,detail,fee,days),name(result),inputs,outputs,used,study);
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
        if(state.orders.size()>=CommerceState.MAX_ORDERS||activeOrders(state,specialistId)>=3)return handsFailure("This workshop's commission queue is full.");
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
        if(state.orders.size()>=CommerceState.MAX_ORDERS||activeOrders(state,specialistId)>=3)return handsFailure("This workshop's commission queue is full.");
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

    public static Quote quoteRepair(ServerPlayer player,HunterSocietySavedData data,CommerceState state,UUID specialistId) {
        thread(player.server);var provider=data.getHunterProfile(specialistId);
        if(!canWork(player.server,provider)||!canRepair(player.server,provider))return new Quote(false,"Choose an available blacksmith or engineer.",0,0);
        ItemStack item=player.getMainHandItem(),material=player.getOffhandItem();
        if(item.isEmpty()||!item.isDamaged()||item.getCount()!=1||material.isEmpty()||!item.getItem().isValidRepairItem(item,material))
            return new Quote(false,"Hold a damaged item and its native repair material in the other hand.",0,0);
        if(state.orders.size()>=CommerceState.MAX_ORDERS||activeOrders(state,specialistId)>=3)return new Quote(false,"Workshop queue full.",0,0);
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
        if (state.orders.size() >= CommerceState.MAX_ORDERS || activeOrders(state, specialistId) >= 3) return fail("This workshop's commission queue is full.");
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
            captureOwnedEquipment(hunter,false);
            if(hunter.getPersistentData().hasUUID(OWNED_VIEW)) {
                // Escrow retains the original estate item. Remove the physical view
                // before vanilla/native equipment drops can create another copy.
                hunter.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);hunter.getPersistentData().remove(OWNED_VIEW);
            }
            var profile=HunterPresenceManager.profileFor(data,hunter);if(profile!=null)victim=Owner.hunter(profile.hunterId);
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
        if(lot==null||lot.status!=LotStatus.STORED||lot.equipped||!lot.owner.equals(Owner.hunter(seller))||buyer.equals(seller))
            return fail("This private lot is not available from that seller.");
        int buyerCountry=RegionalFreightService.residence(server,Owner.hunter(buyer));
        int sellerCountry=RegionalFreightService.residence(server,Owner.hunter(seller));
        if(buyerCountry>=0&&sellerCountry>=0&&buyerCountry!=sellerCountry)
            return fail("A local private purchase requires both Hunters in the same region.");
        ItemStack item=decode(lot.stack,server); if(item.isEmpty())return fail("The lot's native item is unavailable.");
        if(amount<Math.max(1,nativeValue(item,data)/2)||amount>CommerceState.MAX_PRICE||state.payments.size()>=CommerceState.MAX_PAYMENTS-2)
            return fail("The private sale does not meet its reserve or payment capacity.");
        if(!spend(server,data,Owner.hunter(buyer),amount))return fail("The buyer cannot fund the private purchase.");
        payment(state,lot.owner,amount,"Private lot sale");lot.owner=Owner.hunter(buyer);lot.lastActionCycle=-1;
        lot.markAvailable(data.getSimulationCycle());
        lot.stockCountry=buyerCountry;
        SocietyHunterProfile buyerProfile=data.getHunterProfile(buyer),sellerProfile=data.getHunterProfile(seller);
        if(buyerProfile!=null)buyerProfile.marketPurchases++;if(sellerProfile!=null)sellerProfile.marketSales++;
        state.changed();data.setDirty();return ok("The original item and real payment changed owners.",lotId);
    }

    /** Bounded native-cycle decisions; no wall-clock catch-up, chunk loading or second salary/XP owner. */
    public static void advance(MinecraftServer server, HunterSocietySavedData data, CommerceState state, long cycle, int budget) {
        thread(server); if (cycle < 0 || budget <= 0) return;
        long before = state.changes(); long deadline = System.nanoTime() + 1_000_000L;
        int limit = Math.min(32, budget);
        if (state.hunterCursor >= state.pendingHunters.size() && cycle > state.pendingCycle) {
            prune(state);
            state.pendingHunters.clear();
            data.allHunterProfiles().stream().map(p -> p.hunterId).filter(Objects::nonNull).sorted()
                    .limit(CommerceState.MAX_ACTORS).forEach(state.pendingHunters::add);
            state.hunterCursor = 0; state.pendingCycle = cycle; state.changed();
        }
        List<Lot> lots = List.copyOf(state.lots.values()); List<Order> orders = List.copyOf(state.orders.values());
        List<Contract> contracts = List.copyOf(state.contracts.values());
        var market = RegionalAuctionMarket.capture(server, state, cycle);
        for (int work = 0; work < limit && (work == 0 || System.nanoTime() < deadline); work++) {
            if (!lots.isEmpty()) {
                Lot lot = lots.get(state.lotCursor++ % lots.size());
                if (state.lotCursor >= lots.size()) state.lotCursor = 0;
                if (lot.status == LotStatus.AUCTION && cycle >= lot.endsCycle) settle(server, data, state, lot, cycle);
                else if (lot.status == LotStatus.IN_TRANSIT) RegionalFreightService.advance(server, state, lot, cycle);
                else if (lot.owner.kind() == Kind.HUNTER && lot.status == LotStatus.STORED && lot.lastActionCycle < cycle) maintainOwnedLot(server, data, state, lot, cycle, market);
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
                // A saved actor backlog is not permission to bid on a listing that has since expired.
                if (hunter != null) autonomousBid(server, data, state, hunter, cycle, market);
                state.changed();
            }
        }
        // Player proceeds have an explicit collection path; they must not exhaust the
        // bounded NPC/guild delivery budget. Rotate unavailable non-player accounts
        // behind other pending deliveries so a missing owner cannot starve the queue.
        int attempted = 0;
        for (Payment payment : List.copyOf(state.payments.values())) {
            if(payment.owner.kind()==Kind.PLAYER)continue;
            if(attempted++>=limit)break;
            if(deliver(server,data,payment)){state.payments.remove(payment.id);state.changed();}
            else {
                state.payments.remove(payment.id);state.payments.put(payment.id,payment);state.changed();
            }
        }
        if (state.changes() != before) data.setDirty();
    }

    public static Snapshot snapshot(ServerPlayer player, HunterSocietySavedData data, CommerceState state) {
        Owner viewer = Owner.player(player.getUUID()); long cycle = data.getSimulationCycle();
        List<AuctionView> auctions = new ArrayList<>(); List<LotView> lots = new ArrayList<>(); List<OrderView> orders = new ArrayList<>();
        for (Lot lot : state.lots.values()) {
            if (lot.status == LotStatus.AUCTION) auctions.add(new AuctionView(lot.id, lot.title, "AUCTION", lot.bid, lot.reserve, lot.endsCycle,
                    lot.owner.equals(viewer), !lot.owner.equals(viewer) && cycle < lot.endsCycle));
            if (lot.owner.equals(viewer) && lot.status != LotStatus.CLAIMED) lots.add(new LotView(lot.id, lot.title, lot.status.name(), lot.status == LotStatus.STORED, lot.equipped));
        }
        for (Order order : state.orders.values()) if (order.customer.equals(Owner.player(player.getUUID())) && order.status != OrderStatus.CLAIMED)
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
        if(hunter.getPersistentData().hasUUID(OWNED_VIEW)) { captureOwnedEquipment(hunter,false); return; }
        for (Lot lot : services.commerce().lots.values()) {
            if (!lot.equipped || lot.status != LotStatus.STORED || !lot.owner.equals(Owner.hunter(profile.hunterId))) continue;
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
            if(!lot.equipped||lot.status!=LotStatus.STORED||!lot.owner.equals(Owner.hunter(profile.hunterId)))continue;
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
        long required = CommerceRules.nextBid(lot.reserve, lot.bid);
        if (required < 0 || amount < required || amount > CommerceState.MAX_PRICE) return fail("The next bid must be at least " + (required < 0 ? "the market limit" : required) + " gold.");
        if (lot.bids >= 1_000_000 || state.payments.size() >= CommerceState.MAX_PAYMENTS - 2) return fail("The auction needs to settle existing payments first.");
        var freightCheck = RegionalFreightService.checkBid(server, lot, bidder);
        if (!freightCheck.allowed()) return fail("No lawful regional freight route is available for this purchase.");
        long debit = bidder.equals(lot.bidder) ? amount - lot.bid : amount;
        boolean funded=presentPlayer!=null&&bidder.equals(Owner.player(presentPlayer.getUUID()))
                ? PlayerGuildFunds.balance(presentPlayer)<=MAX_WALLET&&PlayerGuildFunds.spend(presentPlayer,debit):spend(server,data,bidder,debit);
        if (!funded) return fail("Insufficient available native funds for that bid.");
        if (lot.bidder != null && !bidder.equals(lot.bidder)) payment(state, lot.bidder, lot.bid, "Auction outbid refund");
        lot.bidder = bidder; lot.bid = amount; lot.bids++; lot.regionalBid = freightCheck.regional();
        state.changed(); data.setDirty();
        return ok("Bid funded and held in escrow.", lot.id);
    }

    private static void settle(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Lot lot, long cycle) {
        if (lot.status != LotStatus.AUCTION || state.payments.size() >= CommerceState.MAX_PAYMENTS - 2) return;
        if (lot.bidder != null) {
            payment(state, lot.owner, lot.bid, "Auction sale: " + trim(lot.title, 72));
            if (lot.owner.kind() == Kind.HUNTER) { var seller = data.getHunterProfile(lot.owner.id()); if (seller != null) seller.marketSales++; }
            else { var seller = data.getOrCreatePlayerProfile(lot.owner.id()); seller.marketSales++; seller.marketEarnings = cappedAdd(seller.marketEarnings, lot.bid); }
            lot.owner = lot.bidder;
            if (lot.owner.kind() == Kind.HUNTER) { var buyer = data.getHunterProfile(lot.owner.id()); if (buyer != null) buyer.marketPurchases++; }
            lot.bidder = null; lot.bid = 0;
            RegionalFreightService.receive(server, lot, lot.regionalBid, cycle);
        } else {
            lot.status = LotStatus.STORED; lot.lastActionCycle = -1;lot.markAvailable(cycle);
        }
        state.changed(); data.setDirty();
    }

    private static void autonomousBid(MinecraftServer server, HunterSocietySavedData data, CommerceState state, SocietyHunterProfile hunter, long cycle,
                                      RegionalAuctionMarket market) {
        if (!canWork(server, hunter) || hunter.marketGold < 4 || hasRepairOrder(state,Owner.hunter(hunter.hunterId))) return;
        if(state.autonomousWorkshops()&&NpcBowRules.rangedRole(hunter.hunterClass)){
            if(tryAutonomousArrows(server,data,state,hunter,cycle,market))return;
            if(tryAutonomousBow(server,data,state,hunter,cycle,market))return;
        }else if(tryStarterProcurement(server,data,state,hunter,cycle,market))return;
        if(tryAutonomousArmor(server,data,state,hunter,cycle,market))return;
        for (Lot lot : state.lots.values()) {
            Owner owner = Owner.hunter(hunter.hunterId);
            if (lot.status != LotStatus.AUCTION || cycle >= lot.endsCycle || lot.owner.equals(owner) || owner.equals(lot.bidder)) continue;
            ItemStack item = decode(lot.stack, server);
            if (item.isEmpty() || !weapon(item) || !roleCompatible(hunter, item)) continue;
            long next = CommerceRules.nextBid(lot.reserve, lot.bid);
            long regionalValue = market.quote(owner, item, nativeValue(item, data));
            long maximum = CommerceRules.npcBidLimit(hunter.marketGold, regionalValue, hunter.greed);
            if (next < 0 || next > maximum || next < 1) continue;
            if (state.lots.values().stream().anyMatch(own -> own.owner.equals(owner) && own.status == LotStatus.STORED && own.equipped && sameItem(own, item, server))) continue;
            // One offer per native identity and committed cycle, in the persisted queue.
            placeBid(server, data, state, lot, owner, next, cycle); break;
        }
    }

    private static void maintainOwnedLot(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Lot lot, long cycle,
                                        RegionalAuctionMarket market) {
        SocietyHunterProfile hunter = data.getHunterProfile(lot.owner.id());
        lot.lastActionCycle = cycle; state.changed();
        if (hunter == null) return; // retain lost identity's exact property for recovery; never invent a new owner
        if (hunter.status == HunterLifeStatus.DEAD || hunter.status == HunterLifeStatus.RETIRED) { lot.equipped = false; return; }
        ItemStack item = decode(lot.stack, server);
        if (item.isEmpty()) return;
        if (lot.equipped && !BuiltInRegistries.ITEM.getKey(item.getItem()).toString().equals(hunter.mainWeaponId)) lot.equipped = false;
        if(!lot.equipped&&tryAutonomousRepair(server,data,state,hunter,lot,item,cycle,market))return;
        if(state.autonomousWorkshops()&&!lot.equipped&&repairSupply(item)&&neededRepairSupply(server,state,hunter,lot,item))return;
        if(!lot.equipped&&state.autonomousWorkshops()&&NpcArrowRules.eligible(hunter.hunterClass,hunter.mainWeaponId)){
            if(item.is(net.minecraft.world.item.Items.ARROW))return;
            if(arrowMaterialId(item)!=null&&workshopStock(lot,lot.owner,RegionalFreightService.residence(server,lot.owner))
                    &&NpcArrowRules.needsBatch(ownedArrowCount(server,state,lot.owner)))return;
        }
        if(!lot.equipped&&state.autonomousWorkshops()&&NpcBowRules.rangedRole(hunter.hunterClass)){
            // Keep locally owned ordinary bow ingredients for the native actor's next procurement decision.
            if(bowSupply(item)&&workshopStock(lot,lot.owner,RegionalFreightService.residence(server,lot.owner))
                    &&wantsBow(server,state,hunter))return;
        }else if(!lot.equipped&&craftSupply(item)&&tryAutonomousCraft(server,data,state,hunter,lot,cycle,market))return;
        if(state.autonomousWorkshops()&&!lot.equipped&&armorReserveCustomer(server,hunter)){
            if(keepArmorReserve(server,data,state,lot,item))return;
            if(armorMaterial(item)&&workshopStock(lot,lot.owner,RegionalFreightService.residence(server,lot.owner))){
                var reserve=ownedArmorReserve(server,state,lot.owner);
                var tier=armorMaterialTier(item);
                if(reserve!=null&&(reserve.occupied()!=NpcArmorRules.ALL_SLOTS
                        ||tier==NpcArmorRules.Tier.DIAMOND&&reserve.plainIron()!=0))return;
            }
        }
        if (canWork(server, hunter) && weapon(item) && roleCompatible(hunter, item) && !lot.equipped) {
            boolean alreadyEquipped = state.lots.values().stream().anyMatch(other -> other != lot && other.equipped && other.owner.equals(lot.owner));
            if (!alreadyEquipped) {
                lot.precedingWeapon = hunter.mainWeaponId == null ? "" : hunter.mainWeaponId;
                hunter.mainWeaponId = BuiltInRegistries.ITEM.getKey(item.getItem()).toString(); hunter.weaponLoadoutAssigned = true;
                lot.equipped = true; hunter.addCareerEvent("Equipped owned equipment: " + trim(lot.title, 80)); return;
            }
        }
        // An existing funded upgrade relies on its current ordinary iron reserve
        // until successful delivery or cancellation, including when new bookings pause.
        if(!lot.equipped&&neededPendingArmorUpgrade(state,lot,item))return;
        if (!lot.equipped && canWork(server, hunter) && CommerceRules.mayRelist(cycle,lot.availableSinceCycle) && cycle <= Long.MAX_VALUE - 3) {
            long reserve = market.quote(lot.owner, item, nativeValue(item, data));
            lot.stockCountry = RegionalFreightService.residence(server, lot.owner);
            startAuction(lot, reserve, 3, cycle); state.changed();
        }
    }

    /** Begin a reviewed ordinary recipe from no owned ingredient stock.
     * Quote both real local offers and labor before placing just the primary-material bid.
     * The auction owner remains authoritative; the second offer is not reserved or guaranteed. */
    private static boolean tryStarterProcurement(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                                SocietyHunterProfile customer,long cycle,RegionalAuctionMarket market){
        if(!state.autonomousWorkshops()||cycle<0||customer.marketGold<12
                ||state.orders.size()>=CommerceState.MAX_ORDERS||!repairCustomer(server,data,customer)
                ||hasRepairOrder(state,Owner.hunter(customer.hunterId)))return false;
        var owner=Owner.hunter(customer.hunterId);
        int country=RegionalFreightService.residence(server,owner);
        if(country<0)return false;
        var recipes=NpcCraftRules.Recipe.values();
        boolean[] eligible=new boolean[recipes.length];
        boolean any=false;
        for(var recipe:recipes){
            eligible[recipe.ordinal()]=recipe.upgrades(customer.mainWeaponId)&&roleCompatible(customer,recipeSword(recipe));
            any|=eligible[recipe.ordinal()];
        }
        if(!any)return false;

        // Pending funded supply is already an actual commitment. Do not start a second
        // procurement or a competing weapon purchase while waiting for its settlement.
        boolean ownedStock=false,pendingSupply=false;
        for(var lot:state.lots.values()){
            if(lot.status==LotStatus.CLAIMED||!owner.equals(lot.owner)&&!owner.equals(lot.bidder))continue;
            var stack=decode(lot.stack,server);
            if(stack.isEmpty())return false; // unreadable property: no speculative order
            if(weapon(stack)&&roleCompatible(customer,stack))return false;
            if(craftSupply(stack)){
                if(owner.equals(lot.bidder)&&lot.status==LotStatus.AUCTION)pendingSupply=true;
                if(owner.equals(lot.owner)){
                    if(lot.status==LotStatus.IN_TRANSIT)pendingSupply=true;
                    else ownedStock=true;
                }
            }
        }
        if(pendingSupply)return true;
        if(ownedStock)return false; // existing lot cursor owns partial/complete stock

        NpcProcurementRules.Offer sticks=null;
        var materials=new NpcProcurementRules.Offer[recipes.length];
        for(var lot:state.lots.values()){
            if(lot.status!=LotStatus.AUCTION||lot.stockCountry!=country||cycle>=lot.endsCycle
                    ||owner.equals(lot.owner)||owner.equals(lot.bidder))continue;
            var stack=decode(lot.stack,server);
            if(!craftSupply(stack))continue;
            String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            long next=CommerceRules.nextBid(lot.reserve,lot.bid);
            if(next<1||!RegionalFreightService.checkBid(server,lot,owner).allowed())continue;
            long limit=CommerceRules.npcBidLimit(customer.marketGold,
                    market.quote(owner,stack,nativeValue(stack,data)),customer.greed);
            if(next>limit)continue;
            var offer=new NpcProcurementRules.Offer(lot.id,next);
            if(NpcCraftRules.STICK.equals(id)&&stack.getCount()>=NpcCraftRules.STICK_UNITS)
                sticks=NpcProcurementRules.cheaper(sticks,offer);
            for(var recipe:recipes){
                int r=recipe.ordinal();
                if(eligible[r]&&recipe.material.equals(id)&&stack.getCount()>=NpcCraftRules.IRON_UNITS)
                    materials[r]=NpcProcurementRules.cheaper(materials[r],offer);
            }
        }
        if(sticks==null||java.util.Arrays.stream(materials).allMatch(Objects::isNull))return false;

        // Same bounded provider snapshot as the existing workshop chooser.
        var providers=new ArrayList<SocietyHunterProfile>();int size=state.pendingHunters.size();
        if(size>0){
            int offset=(int)Math.floorMod((long)customer.hunterId.hashCode()+Math.floorMod(cycle,size)*64L,size);
            for(int i=0;i<Math.min(size,64);i++){
                var p=data.getHunterProfile(state.pendingHunters.get((offset+i)%size));
                if(p!=null&&p!=customer&&workshopActor(server,data,p)&&"BLACKSMITH".equals(profession(server,p))
                        &&activeOrders(state,p.hunterId)<3&&RegionalFreightService.residence(server,Owner.hunter(p.hunterId))==country)
                    providers.add(p);
            }
        }
        if(providers.isEmpty())return false;
        var quotes=new ArrayList<NpcProcurementRules.Plan>();
        for(var recipe:recipes){
            var material=materials[recipe.ordinal()];
            if(material==null)continue;
            var expected=assembleNpcSword(server,recipeMaterial(recipe,2),new ItemStack(net.minecraft.world.item.Items.STICK),recipe);
            if(expected.isEmpty())continue;
            long value=nativeValue(expected,data),fee=Long.MAX_VALUE;
            for(var p:providers)
                fee=Math.min(fee,CommerceRules.workFee(value,CommerceRules.workDays(p.professionalReputation,expected.getRarity().ordinal())));
            quotes.add(new NpcProcurementRules.Plan(recipe,material,sticks,fee));
        }
        var chosen=NpcProcurementRules.choose(customer.marketGold,quotes);
        if(chosen==null)return false;
        var lot=state.lots.get(chosen.material().lot());
        return lot!=null&&placeBid(server,data,state,lot,owner,chosen.material().price(),cycle).ok();
    }

    private static NpcArmorRules.Tier armorMaterialTier(ItemStack item){
        if(item.isEmpty()||item.getCount()>NpcCraftRules.MAX_STACK
                ||!ItemStack.isSameItemSameComponents(item,new ItemStack(item.getItem())))return null;
        return NpcArmorRules.Tier.fromMaterial(BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
    }

    private static boolean armorMaterial(ItemStack item){return armorMaterialTier(item)!=null;}

    private static boolean neededPendingArmorUpgrade(CommerceState state,Lot lot,ItemStack item){
        var piece=knownArmor(item);
        if(piece==null||!ordinaryArmorStock(item)||!piece.id.equals(BuiltInRegistries.ITEM.getKey(item.getItem()).toString()))return false;
        for(var order:state.orders.values()){
            if(order.status!=OrderStatus.WORKING||!order.customer.equals(lot.owner)||order.npcArmor==null)continue;
            var armor=order.npcArmor;var spec=armor.plan().spec();
            if(spec.tier()==NpcArmorRules.Tier.DIAMOND&&spec.piece()==piece&&lot.stockCountry==armor.country())return true;
        }
        return false;
    }

    private static ItemStack armorSample(NpcArmorRules.Tier tier){
        return new ItemStack(tier==NpcArmorRules.Tier.IRON?net.minecraft.world.item.Items.IRON_INGOT:net.minecraft.world.item.Items.DIAMOND);
    }

    private static boolean armorReserveCustomer(MinecraftServer server,SocietyHunterProfile customer){
        return customer!=null&&customer.status==HunterLifeStatus.ACTIVE&&!customer.canonical&&!customer.retirementRequested
                &&customer.isIndependent()&&customer.slrGuildId==null&&"HUNTER".equals(profession(server,customer));
    }

    private static NpcArmorRules.Piece knownArmor(ItemStack item){
        return item.getItem() instanceof ArmorItem
                ?NpcArmorRules.Piece.knownArmor(BuiltInRegistries.ITEM.getKey(item.getItem()).toString()):null;
    }

    private static boolean ordinaryArmorStock(ItemStack item){
        return item.getCount()==1&&knownArmor(item)!=null
                &&ItemStack.isSameItemSameComponents(item,new ItemStack(item.getItem()));
    }

    /** This is actual stored/funded property, not the native entity's worn armor. */
    private static NpcArmorRules.Reserve ownedArmorReserve(MinecraftServer server,CommerceState state,Owner owner){
        int occupied=0,plainIron=0,blocked=0;
        int country=RegionalFreightService.residence(server,owner);
        try{
            for(var lot:state.lots.values()){
                if(lot.status==LotStatus.CLAIMED||!owner.equals(lot.owner)&&!owner.equals(lot.bidder))continue;
                var item=decode(lot.stack,server);
                if(item.isEmpty())return null;
                if(item.getItem() instanceof ArmorItem){
                    var slot=knownArmor(item);
                    if(slot==null||item.getCount()!=1)return null;
                    int bit=slot.bit();occupied|=bit;
                    if(workshopStock(lot,owner,country)
                            &&slot.id.equals(BuiltInRegistries.ITEM.getKey(item.getItem()).toString())
                            &&ItemStack.isSameItemSameComponents(item,new ItemStack(item.getItem())))plainIron|=bit;
                    else blocked|=bit;
                }
            }
            return new NpcArmorRules.Reserve(occupied,plainIron&~blocked);
        }catch(RuntimeException unavailable){return null;}
    }

    /** Retain custom/unknown armor. Ordinary iron may become surplus only after real diamond delivery. */
    private static boolean keepArmorReserve(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Lot lot,ItemStack item){
        if(!(item.getItem() instanceof ArmorItem))return false;
        int country=RegionalFreightService.residence(server,lot.owner);
        if(!workshopStock(lot,lot.owner,country))return false;
        var slot=knownArmor(item);
        if(slot==null||item.getCount()!=1||!ItemStack.isSameItemSameComponents(item,new ItemStack(item.getItem())))return true;
        String itemId=BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
        long value=nativeValue(item,data);
        for(var other:state.lots.values()){
            if(other==lot||!workshopStock(other,lot.owner,country))continue;
            var exact=decode(other.stack,server);
            if(exact.getCount()!=1||knownArmor(exact)!=slot)continue;
            String otherId=BuiltInRegistries.ITEM.getKey(exact.getItem()).toString();
            String diamondId="minecraft:diamond_"+slot.suffix;
            if(itemId.equals(slot.id)&&otherId.equals(diamondId))return false;
            if(itemId.equals(diamondId)&&otherId.equals(slot.id))continue;
            long otherValue=nativeValue(exact,data);
            if(otherValue>value||otherValue==value&&other.id.compareTo(lot.id)<0)return false;
        }
        return true;
    }

    private static ItemStack assembleNpcArmor(MinecraftServer server,NpcArmorRules.Spec spec,ItemStack material){
        if(armorMaterialTier(material)!=spec.tier())return ItemStack.EMPTY;
        var piece=spec.piece();
        try{
            var holder=server.getRecipeManager().byKey(ResourceLocation.parse(spec.id()));
            if(holder.isEmpty()||!(holder.get().value() instanceof CraftingRecipe recipe)||recipe.isSpecial())return ItemStack.EMPTY;
            var grid=new ArrayList<ItemStack>();
            for(String row:piece.grid)for(int col=0;col<row.length();col++)
                grid.add(row.charAt(col)=='I'?material.copyWithCount(1):ItemStack.EMPTY);
            var input=CraftingInput.of(piece.width,piece.height,grid);
            if(!recipe.matches(input,server.overworld())||recipe.getRemainingItems(input).stream().anyMatch(s->!s.isEmpty()))
                return ItemStack.EMPTY;
            var output=recipe.assemble(input,server.registryAccess());
            return output.getCount()==1&&knownArmor(output)==piece
                    &&spec.id().equals(BuiltInRegistries.ITEM.getKey(output.getItem()).toString())
                    &&ItemStack.isSameItemSameComponents(output,new ItemStack(output.getItem()))?output:ItemStack.EMPTY;
        }catch(RuntimeException unavailable){return ItemStack.EMPTY;}
    }

    private static MasterworkDesigns.Key armorDesign(UUID smith,NpcArmorRules.Spec spec){
        return new MasterworkDesigns.Key(smith,spec.id(),spec.id());
    }

    private static NpcArmorRules.Quote armorQuote(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                                SocietyHunterProfile customer,SocietyHunterProfile smith,ItemStack output,
                                                ItemStack material,NpcArmorRules.Plan plan){
        boolean master=masterworkQualified(server,smith)&&output.getItem().isValidRepairItem(output,material);
        boolean learned=master&&state.designs.unlocked(armorDesign(smith.hunterId,plan.spec()));
        int days=CommerceRules.workDays(smith.professionalReputation,output.getRarity().ordinal());
        return NpcArmorRules.quote(plan,master,learned,output.getMaxDamage(),days,nativeValue(output,data),customer.marketGold);
    }

    private static boolean applyArmorQuality(ItemStack output,ItemStack material,NpcArmor armor){
        var quality=armor.plan().spec().quality();
        if(quality==NpcCraftRules.Quality.ORDINARY)return true;
        int durability=quality.durability(armor.baseDurability());
        if(durability==0||output.getMaxDamage()!=armor.baseDurability()
                ||!output.getItem().isValidRepairItem(output,material))return false;
        output.set(net.minecraft.core.component.DataComponents.MAX_DAMAGE,durability);
        output.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal(quality==NpcCraftRules.Quality.SIGNATURE
                        ?"Signature Masterwork ":"Masterwork ").append(output.getHoverName()));
        return true;
    }

    /** Fill missing reserve slots first; upgrade only known ordinary iron with actually owned diamond. */
    private static boolean tryAutonomousArmor(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                               SocietyHunterProfile customer,long cycle,RegionalAuctionMarket market){
        if(!state.autonomousWorkshops()||cycle<0||!repairCustomer(server,data,customer)
                ||state.orders.size()>=CommerceState.MAX_ORDERS)return false;
        var owner=Owner.hunter(customer.hunterId);int country=RegionalFreightService.residence(server,owner);
        var reserve=ownedArmorReserve(server,state,owner);
        if(country<0||reserve==null||reserve.occupied()==NpcArmorRules.ALL_SLOTS&&reserve.plainIron()==0
                ||hasRepairOrder(state,owner))return false;
        var tiers=NpcArmorRules.Tier.values();var qualities=NpcCraftRules.Quality.values();
        var stocks=new java.util.EnumMap<NpcArmorRules.Tier,List<NpcMaterialAllocation.Stock>>(NpcArmorRules.Tier.class);
        int ownedIron=0;
        for(var tier:tiers)stocks.put(tier,new ArrayList<>());
        for(var lot:state.lots.values()){
            if(lot.status==LotStatus.CLAIMED||!owner.equals(lot.owner)&&!owner.equals(lot.bidder))continue;
            var item=decode(lot.stack,server);var tier=armorMaterialTier(item);
            if(tier==null)continue;
            if(owner.equals(lot.bidder)&&lot.status==LotStatus.AUCTION||owner.equals(lot.owner)&&lot.status==LotStatus.IN_TRANSIT)return true;
            if(workshopStock(lot,owner,country)){
                stocks.get(tier).add(new NpcMaterialAllocation.Stock(lot.id,item.getCount()));
                if(tier==NpcArmorRules.Tier.IRON)ownedIron+=item.getCount();
            }
        }

        var providers=new ArrayList<SocietyHunterProfile>();int size=state.pendingHunters.size();
        if(size>0){
            int offset=(int)Math.floorMod((long)customer.hunterId.hashCode()+Math.floorMod(cycle,size)*64L,size);
            for(int i=0;i<Math.min(size,64);i++){
                var p=data.getHunterProfile(state.pendingHunters.get((offset+i)%size));
                if(p!=null&&p!=customer&&workshopActor(server,data,p)&&"BLACKSMITH".equals(profession(server,p))
                        &&activeOrders(state,p.hunterId)<3&&RegionalFreightService.residence(server,Owner.hunter(p.hunterId))==country)
                    providers.add(p);
            }
        }
        if(providers.isEmpty())return false;
        boolean upgrading=reserve.occupied()==NpcArmorRules.ALL_SLOTS;
        for(var piece:NpcArmorRules.Piece.values()){
            if(!upgrading&&!NpcArmorRules.needs(piece,reserve.occupied()))continue;
            for(int t=tiers.length-1;t>=0;t--){
                var tier=tiers[t];var material=armorSample(tier);
                var ordinary=new NpcArmorRules.Spec(piece,tier,NpcCraftRules.Quality.ORDINARY);
                if(!reserve.permits(ordinary)||stocks.get(tier).isEmpty())continue;
                var output=assembleNpcArmor(server,ordinary,material);
                if(output.isEmpty())continue;
                NpcArmorRules.Quote best=null;SocietyHunterProfile smith=null;
                for(int q=qualities.length-1;q>=0;q--){
                    var spec=new NpcArmorRules.Spec(piece,tier,qualities[q]);
                    var plan=NpcArmorRules.select(spec,stocks.get(tier),state.lots.size(),CommerceState.MAX_LOTS,reserve);
                    if(plan==null)continue;
                    for(var p:providers){
                        var quote=armorQuote(server,data,state,customer,p,output,material,plan);
                        if(quote!=null&&(best==null||quote.fee()<best.fee())){best=quote;smith=p;}
                    }
                    if(best!=null)break;
                }
                if(best!=null)return commissionNpcArmor(server,data,state,customer.hunterId,smith.hunterId,best.plan().spec(),
                        best.plan().takes().stream().map(NpcArmorRules.Take::id).toList(),cycle).ok();
            }
        }
        // Buy only ordinary iron for missing slots. Never buy speculative diamond upgrades.
        if(upgrading)return false;
        NpcProcurementRules.Offer bestBid=null;long bestCost=Long.MAX_VALUE;
        for(var piece:NpcArmorRules.Piece.values()){
            if(!NpcArmorRules.needs(piece,reserve.occupied()))continue;
            var spec=new NpcArmorRules.Spec(piece,NpcArmorRules.Tier.IRON,NpcCraftRules.Quality.ORDINARY);
            var preview=assembleNpcArmor(server,spec,armorSample(spec.tier()));
            if(preview.isEmpty())continue;
            long value=nativeValue(preview,data),fee=Long.MAX_VALUE;
            for(var p:providers)fee=Math.min(fee,CommerceRules.workFee(value,CommerceRules.workDays(p.professionalReputation,preview.getRarity().ordinal())));
            int missing=piece.units-ownedIron;
            if(missing<=0||!NpcRepairRules.affordable(customer.marketGold,fee))continue;
            for(var lot:state.lots.values()){
                if(lot.status!=LotStatus.AUCTION||lot.stockCountry!=country||cycle>=lot.endsCycle
                        ||owner.equals(lot.owner)||owner.equals(lot.bidder))continue;
                var item=decode(lot.stack,server);
                if(armorMaterialTier(item)!=NpcArmorRules.Tier.IRON||item.getCount()<missing)continue;
                long next=CommerceRules.nextBid(lot.reserve,lot.bid);
                if(next<1||!RegionalFreightService.checkBid(server,lot,owner).allowed()
                        ||next>CommerceRules.npcBidLimit(customer.marketGold,market.quote(owner,item,nativeValue(item,data)),customer.greed)
                        ||!NpcArmorRules.affordable(customer.marketGold,next,fee))continue;
                long cost=next+fee;
                if(cost<bestCost||cost==bestCost&&bestBid!=null&&lot.id.compareTo(bestBid.lot())<0){
                    bestBid=new NpcProcurementRules.Offer(lot.id,next);bestCost=cost;
                }
            }
        }
        return bestBid!=null&&placeBid(server,data,state,state.lots.get(bestBid.lot()),owner,bestBid.price(),cycle).ok();
    }

    public static Result commissionNpcArmor(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                            UUID customerId,UUID providerId,NpcArmorRules.Piece piece,List<UUID> materialIds,long cycle){
        if(piece==null)return fail("NPC armor workshop is unavailable.");
        return commissionNpcArmor(server,data,state,customerId,providerId,
                new NpcArmorRules.Spec(piece,NpcArmorRules.Tier.IRON,NpcCraftRules.Quality.ORDINARY),materialIds,cycle);
    }

    public static Result commissionNpcArmor(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                            UUID customerId,UUID providerId,NpcArmorRules.Spec spec,List<UUID> materialIds,long cycle){
        thread(server);var services=SocietyServices.state(server);
        if(services==null||services.commerce()!=state||data!=HunterSocietySavedData.get(server.overworld())
                ||!state.autonomousWorkshops()||cycle<0||customerId==null||providerId==null||customerId.equals(providerId)
                ||spec==null||materialIds==null||materialIds.isEmpty()||materialIds.size()>spec.units())
            return fail("NPC armor workshop is unavailable.");
        var customer=data.getHunterProfile(customerId);var provider=data.getHunterProfile(providerId);
        var owner=Owner.hunter(customerId);int country=RegionalFreightService.residence(server,owner);
        if(!repairCustomer(server,data,customer)||!workshopActor(server,data,provider)||!"BLACKSMITH".equals(profession(server,provider))
                ||country<0||RegionalFreightService.residence(server,Owner.hunter(providerId))!=country
                ||hasRepairOrder(state,owner)||state.orders.size()>=CommerceState.MAX_ORDERS||activeOrders(state,providerId)>=3)
            return fail("A local Hunter or blacksmith does not qualify.");
        var stocks=new ArrayList<NpcMaterialAllocation.Stock>();var seen=new java.util.HashSet<UUID>();ItemStack sample=ItemStack.EMPTY;
        for(var id:materialIds){
            if(id==null||!seen.add(id))return fail("Duplicate or invalid armor material lot.");
            var lot=state.lots.get(id);
            if(!workshopStock(lot,owner,country))return fail("Every armor material lot must be locally owned.");
            var stack=decode(lot.stack,server);
            if(armorMaterialTier(stack)!=spec.tier())return fail("The exact ordinary native armor material is required.");
            stocks.add(new NpcMaterialAllocation.Stock(id,stack.getCount()));sample=stack;
        }
        var plan=NpcArmorRules.select(spec,stocks,state.lots.size(),CommerceState.MAX_LOTS,ownedArmorReserve(server,state,owner));
        if(plan==null)return fail("Owned armor slot, insufficient materials or warehouse capacity prevents a new reserve piece.");
        var output=assembleNpcArmor(server,spec,sample);
        if(output.isEmpty())return fail("The registered ordinary armor recipe is unavailable.");
        var quote=armorQuote(server,data,state,customer,provider,output,sample,plan);
        if(quote==null)return fail("The requested armor quality lacks qualification, learned design or native budget.");
        long fee=quote.fee();
        var order=new Order(UUID.randomUUID(),owner,providerId,trim("NPC "+spec.quality().name().toLowerCase(Locale.ROOT)+" armor reserve "+name(output),160),
                List.of(),List.of(),fee,quote.days(),cycle);
        order.profession="BLACKSMITH";order.npcArmor=new NpcArmor(country,plan,
                spec.quality()==NpcCraftRules.Quality.ORDINARY?0:output.getMaxDamage());
        if(!spend(server,data,owner,fee))return fail("Native armor fee could not be reserved.");
        for(var take:plan.takes()){
            var lot=state.lots.get(take.id());lot.status=LotStatus.IN_WORKSHOP;lot.lastActionCycle=cycle;
        }
        state.orders.put(order.id,order);state.changed();data.setDirty();
        return ok("NPC armor reserve funded with actual owned material lots.",order.id);
    }

    private static void workNpcArmor(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Order order,long cycle){
        var armor=order.npcArmor;if(armor==null)return;
        var plan=armor.plan();var lots=new ArrayList<Lot>();
        for(var take:plan.takes()){
            var lot=state.lots.get(take.id());
            if(!reservedFor(lot,order,armor.country()))return;
            lots.add(lot);
        }
        var customer=data.getHunterProfile(order.customer.id());var provider=data.getHunterProfile(order.specialist);
        int customerCountry=RegionalFreightService.residence(server,order.customer);
        int providerCountry=RegionalFreightService.residence(server,Owner.hunter(order.specialist));
        boolean cancel=gone(customer)||gone(provider)||!"BLACKSMITH".equals(profession(server,provider))
                ||customerCountry>=0&&customerCountry!=armor.country()||providerCountry>=0&&providerCountry!=armor.country()
                ||!customer.isIndependent()||!provider.isIndependent()||customer.slrGuildId!=null||provider.slrGuildId!=null
                ||!"HUNTER".equals(profession(server,customer));
        if(!cancel&&(customerCountry<0||providerCountry<0))return;
        if(!cancel){
            var reserve=ownedArmorReserve(server,state,order.customer);
            if(reserve==null)return;
            cancel=!reserve.permits(plan.spec());
        }
        if(cancel){
            payment(state,order.customer,order.fee,"Cancelled NPC armor refund");
            for(var lot:lots)releaseRepairLot(server,lot,cycle);
            order.npcArmor=null;order.lastWorkCycle=cycle;order.status=OrderStatus.CLAIMED;state.changed();return;
        }
        if(!repairCustomer(server,data,customer)||!workshopActor(server,data,provider))return;
        var stacks=new ArrayList<ItemStack>();
        try{
            for(int i=0;i<lots.size();i++){
                var item=decode(lots.get(i).stack,server);
                if(armorMaterialTier(item)!=plan.spec().tier()||item.getCount()!=plan.takes().get(i).count())return;
                stacks.add(item);
            }
        }catch(RuntimeException unavailable){return;}
        if(state.lots.size()-plan.freed()>=CommerceState.MAX_LOTS)return;
        var output=assembleNpcArmor(server,plan.spec(),stacks.getFirst());
        if(output.isEmpty()||plan.spec().quality()==NpcCraftRules.Quality.SIGNATURE
                &&!state.designs.unlocked(armorDesign(order.specialist,plan.spec()))
                ||!applyArmorQuality(output,stacks.getFirst(),armor))return;
        if(order.completedWork+1<order.requiredWork){
            order.completedWork++;order.lastWorkCycle=cycle;state.changed();
            var services=SocietyServices.state(server);if(services!=null)services.life().recordProfessionalWork(provider.hunterId,cycle);
            return;
        }
        var productId=UUID.randomUUID();if(state.lots.containsKey(productId))return;
        var product=new Lot(productId,order.customer,encode(output,server),name(output),cycle);
        product.stockCountry=armor.country();product.lastActionCycle=cycle;
        var leftovers=new ArrayList<CompoundTag>();
        for(int i=0;i<lots.size();i++){
            int left=plan.takes().get(i).left();
            leftovers.add(left==0?new CompoundTag():encode(stacks.get(i).copyWithCount(left),server));
        }
        payment(state,Owner.hunter(provider.hunterId),order.fee,"Completed NPC armor labor");
        for(int i=0;i<lots.size();i++)finishCraftInput(server,state,lots.get(i),leftovers.get(i),cycle);
        state.lots.put(product.id,product);order.completedWork=order.requiredWork;order.npcArmor=null;
        order.lastWorkCycle=cycle;order.status=OrderStatus.CLAIMED;
        var services=SocietyServices.state(server);if(services!=null)services.life().recordProfessionalWork(provider.hunterId,cycle);
        provider.professionalReputation=Math.min(100,provider.professionalReputation+1);
        provider.addCareerEvent("Completed a funded NPC armor reserve commission.");
        if(plan.spec().quality()==NpcCraftRules.Quality.MASTERWORK)
            recordCompletedDesign(state,armorDesign(provider.hunterId,plan.spec()),order.id,provider,cycle,output);
        state.changed();
    }

    private static boolean ordinaryArrowStock(ItemStack item){
        return item.is(net.minecraft.world.item.Items.ARROW)&&item.getCount()>0&&item.getCount()<=NpcCraftRules.MAX_STACK
                &&ItemStack.isSameItemSameComponents(item,new ItemStack(item.getItem()));
    }

    private static NpcArrowRules.Material arrowMaterialId(ItemStack item){
        if(item.isEmpty()||item.getCount()>NpcCraftRules.MAX_STACK
                ||!ItemStack.isSameItemSameComponents(item,new ItemStack(item.getItem())))return null;
        return NpcArrowRules.Material.byId(BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
    }

    /** Count actual ordinary-arrow item IDs in owned and funded commerce custody, including transit.
     * This is not a claim about a native combat inventory or a shot-consumption mechanism. */
    private static int ownedArrowCount(MinecraftServer server,CommerceState state,Owner owner){
        int count=0;
        try{
            for(var lot:state.lots.values()){
                if(lot.status==LotStatus.CLAIMED||!owner.equals(lot.owner)&&!owner.equals(lot.bidder))continue;
                var item=decode(lot.stack,server);
                if(item.isEmpty())return -1;
                if(item.is(net.minecraft.world.item.Items.ARROW)){
                    if(item.getCount()>NpcCraftRules.MAX_STACK)return -1;
                    count+=item.getCount();
                }
            }
        }catch(RuntimeException unavailable){return -1;}
        return count;
    }

    private static ItemStack assembleNpcArrows(MinecraftServer server,java.util.Map<NpcArrowRules.Material,ItemStack> samples){
        for(var m:NpcArrowRules.Material.values())if(samples.get(m)==null||arrowMaterialId(samples.get(m))!=m)return ItemStack.EMPTY;
        try{
            var holder=server.getRecipeManager().byKey(ResourceLocation.withDefaultNamespace("arrow"));
            if(holder.isEmpty()||!(holder.get().value() instanceof CraftingRecipe recipe)||recipe.isSpecial())return ItemStack.EMPTY;
            var input=CraftingInput.of(1,3,List.of(samples.get(NpcArrowRules.Material.FLINT).copyWithCount(1),
                    samples.get(NpcArrowRules.Material.STICK).copyWithCount(1),
                    samples.get(NpcArrowRules.Material.FEATHER).copyWithCount(1)));
            if(!recipe.matches(input,server.overworld())||recipe.getRemainingItems(input).stream().anyMatch(s->!s.isEmpty()))
                return ItemStack.EMPTY;
            var output=recipe.assemble(input,server.registryAccess());
            var expected=new ItemStack(net.minecraft.world.item.Items.ARROW,NpcArrowRules.BATCH);
            return ItemStack.matches(output,expected)?output:ItemStack.EMPTY;
        }catch(RuntimeException unavailable){return ItemStack.EMPTY;}
    }

    private static ItemStack previewArrows(MinecraftServer server){
        return assembleNpcArrows(server,java.util.Map.of(NpcArrowRules.Material.FLINT,new ItemStack(net.minecraft.world.item.Items.FLINT),
                NpcArrowRules.Material.STICK,new ItemStack(net.minecraft.world.item.Items.STICK),
                NpcArrowRules.Material.FEATHER,new ItemStack(net.minecraft.world.item.Items.FEATHER)));
    }

    private static boolean tryAutonomousArrows(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                               SocietyHunterProfile customer,long cycle,RegionalAuctionMarket market){
        if(!state.autonomousWorkshops()||cycle<0||!repairCustomer(server,data,customer)
                ||!NpcArrowRules.eligible(customer.hunterClass,customer.mainWeaponId)
                ||state.orders.size()>=CommerceState.MAX_ORDERS)return false;
        var owner=Owner.hunter(customer.hunterId);int country=RegionalFreightService.residence(server,owner);
        int owned=ownedArrowCount(server,state,owner);
        if(country<0||hasRepairOrder(state,owner)||!NpcArrowRules.needsBatch(owned))return false;
        var stocks=new java.util.EnumMap<NpcArrowRules.Material,List<NpcMaterialAllocation.Stock>>(NpcArrowRules.Material.class);
        for(var m:NpcArrowRules.Material.values())stocks.put(m,new ArrayList<>());
        for(var lot:state.lots.values()){
            if(lot.status==LotStatus.CLAIMED||!owner.equals(lot.owner)&&!owner.equals(lot.bidder))continue;
            var item=decode(lot.stack,server);var m=arrowMaterialId(item);
            if(m==null)continue;
            if(owner.equals(lot.bidder)&&lot.status==LotStatus.AUCTION||owner.equals(lot.owner)&&lot.status==LotStatus.IN_TRANSIT)return true;
            if(workshopStock(lot,owner,country))stocks.get(m).add(new NpcMaterialAllocation.Stock(lot.id,item.getCount()));
        }
        var output=previewArrows(server);if(output.isEmpty())return false;
        SocietyHunterProfile provider=null;long fee=Long.MAX_VALUE;int size=state.pendingHunters.size();
        long value=nativeValue(output,data);
        if(size>0){
            int offset=(int)Math.floorMod((long)customer.hunterId.hashCode()+Math.floorMod(cycle,size)*64L,size);
            for(int i=0;i<Math.min(size,64);i++){
                var p=data.getHunterProfile(state.pendingHunters.get((offset+i)%size));
                if(p==null||p==customer||!workshopActor(server,data,p)||!"BLACKSMITH".equals(profession(server,p))
                        ||activeOrders(state,p.hunterId)>=3||RegionalFreightService.residence(server,Owner.hunter(p.hunterId))!=country)continue;
                long price=CommerceRules.workFee(value,CommerceRules.workDays(p.professionalReputation,output.getRarity().ordinal()));
                if(price<fee){provider=p;fee=price;}
            }
        }
        if(provider==null||!NpcRepairRules.affordable(customer.marketGold,fee))return false;
        var plan=NpcArrowRules.select(stocks,state.lots.size(),CommerceState.MAX_LOTS,owned);
        if(plan!=null)return commissionNpcArrows(server,data,state,customer.hunterId,provider.hunterId,
                plan.flint().id(),plan.stick().id(),plan.feather().id(),cycle).ok();
        var missing=java.util.EnumSet.noneOf(NpcArrowRules.Material.class);
        for(var m:NpcArrowRules.Material.values())if(stocks.get(m).isEmpty())missing.add(m);
        if(missing.isEmpty())return false;
        var offers=new java.util.EnumMap<NpcArrowRules.Material,NpcProcurementRules.Offer>(NpcArrowRules.Material.class);
        for(var lot:state.lots.values()){
            if(lot.status!=LotStatus.AUCTION||lot.stockCountry!=country||cycle>=lot.endsCycle||owner.equals(lot.owner)||owner.equals(lot.bidder))continue;
            var item=decode(lot.stack,server);var m=arrowMaterialId(item);
            if(m==null||!missing.contains(m))continue;
            long next=CommerceRules.nextBid(lot.reserve,lot.bid);
            if(next<1||!RegionalFreightService.checkBid(server,lot,owner).allowed()
                    ||next>CommerceRules.npcBidLimit(customer.marketGold,market.quote(owner,item,nativeValue(item,data)),customer.greed))continue;
            offers.put(m,NpcProcurementRules.cheaper(offers.get(m),new NpcProcurementRules.Offer(lot.id,next)));
        }
        if(offers.size()!=missing.size()||!NpcArrowRules.affordable(customer.marketGold,
                offers.values().stream().map(NpcProcurementRules.Offer::price).toList(),fee))return false;
        // Fund one actual lot; the other current listings are not guaranteed.
        var chosen=offers.values().iterator().next();
        return placeBid(server,data,state,state.lots.get(chosen.lot()),owner,chosen.price(),cycle).ok();
    }

    public static Result commissionNpcArrows(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                              UUID customerId,UUID providerId,UUID flintId,UUID stickId,UUID featherId,long cycle){
        thread(server);var services=SocietyServices.state(server);
        if(services==null||services.commerce()!=state||data!=HunterSocietySavedData.get(server.overworld())
                ||!state.autonomousWorkshops()||cycle<0||customerId==null||providerId==null||customerId.equals(providerId)
                ||flintId==null||stickId==null||featherId==null||flintId.equals(stickId)||flintId.equals(featherId)||stickId.equals(featherId))
            return fail("NPC arrow workshop is unavailable.");
        var customer=data.getHunterProfile(customerId);var provider=data.getHunterProfile(providerId);
        var owner=Owner.hunter(customerId);int country=RegionalFreightService.residence(server,owner);
        if(!repairCustomer(server,data,customer)||!workshopActor(server,data,provider)||!"BLACKSMITH".equals(profession(server,provider))
                ||country<0||RegionalFreightService.residence(server,Owner.hunter(providerId))!=country
                ||hasRepairOrder(state,owner)||state.orders.size()>=CommerceState.MAX_ORDERS||activeOrders(state,providerId)>=3
                ||!NpcArrowRules.eligible(customer.hunterClass,customer.mainWeaponId))
            return fail("A local ranged customer or blacksmith does not qualify.");
        var ids=List.of(flintId,stickId,featherId);
        var stocks=new java.util.EnumMap<NpcArrowRules.Material,List<NpcMaterialAllocation.Stock>>(NpcArrowRules.Material.class);
        var samples=new java.util.EnumMap<NpcArrowRules.Material,ItemStack>(NpcArrowRules.Material.class);
        for(var m:NpcArrowRules.Material.values()){
            var id=ids.get(m.ordinal());var lot=state.lots.get(id);
            if(!workshopStock(lot,owner,country))return fail("Every arrow ingredient must be locally owned.");
            var item=decode(lot.stack,server);
            if(arrowMaterialId(item)!=m)return fail("The exact ordinary arrow ingredient is required.");
            stocks.put(m,List.of(new NpcMaterialAllocation.Stock(id,item.getCount())));samples.put(m,item);
        }
        var plan=NpcArrowRules.select(stocks,state.lots.size(),CommerceState.MAX_LOTS,ownedArrowCount(server,state,owner));
        if(plan==null)return fail("Arrow stock target or warehouse capacity prevents a new batch.");
        var output=assembleNpcArrows(server,samples);
        if(output.isEmpty())return fail("The registered ordinary arrow recipe is unavailable.");
        int days=CommerceRules.workDays(provider.professionalReputation,output.getRarity().ordinal());
        long fee=CommerceRules.workFee(nativeValue(output,data),days);
        if(!NpcRepairRules.affordable(customer.marketGold,fee))return fail("Native arrow labor budget is insufficient.");
        var order=new Order(UUID.randomUUID(),owner,providerId,"NPC arrow batch commission",List.of(),List.of(),fee,days,cycle);
        order.profession="BLACKSMITH";order.npcArrows=new NpcArrows(country,plan);
        if(!spend(server,data,owner,fee))return fail("Native arrow fee could not be reserved.");
        for(var take:plan.all()){
            var lot=state.lots.get(take.id());lot.status=LotStatus.IN_WORKSHOP;lot.lastActionCycle=cycle;
        }
        state.orders.put(order.id,order);state.changed();data.setDirty();
        return ok("NPC arrow batch funded with actual owned ingredients.",order.id);
    }

    private static boolean bowSupply(ItemStack item){
        return !item.isEmpty()&&NpcBowRules.ingredient(BuiltInRegistries.ITEM.getKey(item.getItem()).toString())
                &&item.getCount()<=NpcCraftRules.MAX_STACK
                &&ItemStack.isSameItemSameComponents(item,new ItemStack(item.getItem()));
    }

    private static boolean wantsBow(MinecraftServer server,CommerceState state,SocietyHunterProfile customer){
        if(!NpcBowRules.eligible(customer.hunterClass,customer.mainWeaponId))return false;
        var owner=Owner.hunter(customer.hunterId);
        for(var lot:state.lots.values()){
            if(lot.status==LotStatus.CLAIMED||!owner.equals(lot.owner)&&!owner.equals(lot.bidder))continue;
            var stack=decode(lot.stack,server);
            if(stack.isEmpty()||weapon(stack)&&roleCompatible(customer,stack))return false;
        }
        return true;
    }

    private static ItemStack rangedMaterial(NpcBowRules.Material material){
        return switch(material){
            case STICKS -> new ItemStack(net.minecraft.world.item.Items.STICK);
            case STRING_UNITS -> new ItemStack(net.minecraft.world.item.Items.STRING);
            case IRON -> new ItemStack(net.minecraft.world.item.Items.IRON_INGOT);
            case HOOK -> new ItemStack(net.minecraft.world.item.Items.TRIPWIRE_HOOK);
        };
    }

    private static NpcBowRules.Material rangedMaterialId(ItemStack stack){
        return bowSupply(stack)?NpcBowRules.Material.byId(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()):null;
    }

    private static ItemStack previewRanged(MinecraftServer server,NpcBowRules.Recipe recipe){
        var samples=new java.util.EnumMap<NpcBowRules.Material,ItemStack>(NpcBowRules.Material.class);
        for(var m:NpcBowRules.Material.values())if(recipe.units(m)>0)samples.put(m,rangedMaterial(m));
        return assembleNpcRanged(server,recipe,samples);
    }

    /** Exact reviewed native 3x3 grids; no equipment-specific attribute or ammunition behavior is changed. */
    private static ItemStack assembleNpcRanged(MinecraftServer server,NpcBowRules.Recipe specification,
                                                java.util.Map<NpcBowRules.Material,ItemStack> samples){
        for(var m:NpcBowRules.Material.values())if(specification.units(m)>0){
            var item=samples.get(m);
            if(item==null||rangedMaterialId(item)!=m)return ItemStack.EMPTY;
        }
        try{
            var holder=server.getRecipeManager().byKey(ResourceLocation.parse(specification.id));
            if(holder.isEmpty()||!(holder.get().value() instanceof CraftingRecipe recipe)||recipe.isSpecial())return ItemStack.EMPTY;
            var wood=samples.get(NpcBowRules.Material.STICKS);
            var thread=samples.get(NpcBowRules.Material.STRING_UNITS);
            List<ItemStack> grid;
            if(specification==NpcBowRules.Recipe.BOW){
                grid=List.of(ItemStack.EMPTY,wood.copyWithCount(1),thread.copyWithCount(1),
                        wood.copyWithCount(1),ItemStack.EMPTY,thread.copyWithCount(1),
                        ItemStack.EMPTY,wood.copyWithCount(1),thread.copyWithCount(1));
            }else{
                var iron=samples.get(NpcBowRules.Material.IRON);
                var hook=samples.get(NpcBowRules.Material.HOOK);
                grid=List.of(wood.copyWithCount(1),iron.copyWithCount(1),wood.copyWithCount(1),
                        thread.copyWithCount(1),hook.copyWithCount(1),thread.copyWithCount(1),
                        ItemStack.EMPTY,wood.copyWithCount(1),ItemStack.EMPTY);
            }
            var input=CraftingInput.of(3,3,grid);
            if(!recipe.matches(input,server.overworld())||recipe.getRemainingItems(input).stream().anyMatch(s->!s.isEmpty()))
                return ItemStack.EMPTY;
            var output=recipe.assemble(input,server.registryAccess());
            var expected=new ItemStack(specification==NpcBowRules.Recipe.BOW?
                    net.minecraft.world.item.Items.BOW:net.minecraft.world.item.Items.CROSSBOW);
            return output.getCount()==1&&ItemStack.isSameItemSameComponents(output,expected)&&weapon(output)?output:ItemStack.EMPTY;
        }catch(RuntimeException unavailable){return ItemStack.EMPTY;}
    }

    /** One actor decision funds one actual missing ingredient or books one reviewed ranged item. */
    private static boolean tryAutonomousBow(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                            SocietyHunterProfile customer,long cycle,RegionalAuctionMarket market){
        if(!state.autonomousWorkshops()||cycle<0||!repairCustomer(server,data,customer)
                ||state.orders.size()>=CommerceState.MAX_ORDERS||!wantsBow(server,state,customer))return false;
        var owner=Owner.hunter(customer.hunterId);int country=RegionalFreightService.residence(server,owner);
        if(country<0||hasRepairOrder(state,owner))return false;
        var materials=NpcBowRules.Material.values();
        var stocks=new java.util.EnumMap<NpcBowRules.Material,List<NpcMaterialAllocation.Stock>>(NpcBowRules.Material.class);
        for(var m:materials)stocks.put(m,new ArrayList<>());
        int[] counts=new int[materials.length];boolean pending=false;
        for(var lot:state.lots.values()){
            if(lot.status==LotStatus.CLAIMED||!owner.equals(lot.owner)&&!owner.equals(lot.bidder))continue;
            var item=decode(lot.stack,server);var material=rangedMaterialId(item);
            if(material==null)continue;
            if(owner.equals(lot.bidder)&&lot.status==LotStatus.AUCTION||owner.equals(lot.owner)&&lot.status==LotStatus.IN_TRANSIT){
                pending=true;continue;
            }
            if(!workshopStock(lot,owner,country))continue;
            stocks.get(material).add(new NpcMaterialAllocation.Stock(lot.id,item.getCount()));
            counts[material.ordinal()]+=item.getCount();
        }
        if(pending)return true;

        var providers=new ArrayList<SocietyHunterProfile>();int size=state.pendingHunters.size();
        if(size>0){
            int offset=(int)Math.floorMod((long)customer.hunterId.hashCode()+Math.floorMod(cycle,size)*64L,size);
            for(int i=0;i<Math.min(size,64);i++){
                var p=data.getHunterProfile(state.pendingHunters.get((offset+i)%size));
                if(p!=null&&p!=customer&&workshopActor(server,data,p)&&"BLACKSMITH".equals(profession(server,p))
                        &&activeOrders(state,p.hunterId)<3&&RegionalFreightService.residence(server,Owner.hunter(p.hunterId))==country)
                    providers.add(p);
            }
        }
        if(providers.isEmpty())return false;

        // Bow and crossbow are alternatives, not a rarity or power ranking.
        // Prefer already complete owned stock, then the lowest current total cost.
        NpcBowRules.Plan best=null;SocietyHunterProfile bestProvider=null;long bestLabor=Long.MAX_VALUE;
        NpcProcurementRules.Offer bestBid=null;long bestTotal=Long.MAX_VALUE;
        for(var specification:NpcBowRules.Recipe.values()){
            var output=previewRanged(server,specification);
            if(output.isEmpty()||!roleCompatible(customer,output))continue;
            long value=nativeValue(output,data),fee=Long.MAX_VALUE;SocietyHunterProfile provider=null;
            for(var p:providers){
                long price=CommerceRules.workFee(value,CommerceRules.workDays(p.professionalReputation,output.getRarity().ordinal()));
                if(price<fee){provider=p;fee=price;}
            }
            if(provider==null||!NpcRepairRules.affordable(customer.marketGold,fee))continue;
            var plan=NpcBowRules.select(specification,stocks,state.lots.size(),CommerceState.MAX_LOTS);
            if(plan!=null){
                if(fee<bestLabor){best=plan;bestProvider=provider;bestLabor=fee;}
                continue;
            }
            int[] missing=new int[materials.length];boolean any=false;
            for(var m:materials){
                missing[m.ordinal()]=NpcBowRules.missing(specification,m,counts[m.ordinal()]);
                any|=missing[m.ordinal()]>0;
            }
            if(!any)continue; // warehouse full; do not buy unnecessary stock
            var offers=new NpcProcurementRules.Offer[materials.length];
            for(var lot:state.lots.values()){
                if(lot.status!=LotStatus.AUCTION||lot.stockCountry!=country||cycle>=lot.endsCycle
                        ||owner.equals(lot.owner)||owner.equals(lot.bidder))continue;
                var item=decode(lot.stack,server);var material=rangedMaterialId(item);
                if(material==null||missing[material.ordinal()]==0||item.getCount()<missing[material.ordinal()])continue;
                long next=CommerceRules.nextBid(lot.reserve,lot.bid);
                if(next<1||!RegionalFreightService.checkBid(server,lot,owner).allowed()
                        ||next>CommerceRules.npcBidLimit(customer.marketGold,market.quote(owner,item,nativeValue(item,data)),customer.greed))continue;
                int index=material.ordinal();
                offers[index]=NpcProcurementRules.cheaper(offers[index],new NpcProcurementRules.Offer(lot.id,next));
            }
            var prices=new ArrayList<Long>();boolean complete=true;long total=fee;
            for(var m:materials)if(missing[m.ordinal()]>0){
                var offer=offers[m.ordinal()];
                if(offer==null){complete=false;break;}
                prices.add(offer.price());total+=offer.price();
            }
            if(!complete||!NpcBowRules.affordable(customer.marketGold,prices,fee)||total>=bestTotal)continue;
            // Preserve the ordinary bow path's string-first purchase and prefer missing
            // specialty components before generic wood when only one bid can be funded.
            for(var m:List.of(NpcBowRules.Material.STRING_UNITS,NpcBowRules.Material.HOOK,
                    NpcBowRules.Material.IRON,NpcBowRules.Material.STICKS)){
                if(offers[m.ordinal()]!=null){bestBid=offers[m.ordinal()];bestTotal=total;break;}
            }
        }
        if(best!=null){
            var ids=new java.util.EnumMap<NpcBowRules.Material,List<UUID>>(NpcBowRules.Material.class);
            for(var m:materials)ids.put(m,best.group(m).stream().map(NpcMaterialAllocation.Take::id).toList());
            return commissionNpcRanged(server,data,state,customer.hunterId,bestProvider.hunterId,best.recipe(),ids,cycle).ok();
        }
        return bestBid!=null&&placeBid(server,data,state,state.lots.get(bestBid.lot()),owner,bestBid.price(),cycle).ok();
    }

    /** Existing bow API remains an ordinary bow request. */
    public static Result commissionNpcBow(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                         UUID customerId,UUID providerId,List<UUID> stickIds,List<UUID> stringIds,long cycle){
        if(stickIds==null||stringIds==null)return fail("NPC bow workshop is unavailable.");
        return commissionNpcRanged(server,data,state,customerId,providerId,NpcBowRules.Recipe.BOW,
                java.util.Map.of(NpcBowRules.Material.STICKS,stickIds,NpcBowRules.Material.STRING_UNITS,stringIds),cycle);
    }

    /** Real material lots and native gold stay under the original commerce owner. */
    public static Result commissionNpcRanged(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                              UUID customerId,UUID providerId,NpcBowRules.Recipe specification,
                                              java.util.Map<NpcBowRules.Material,List<UUID>> materialIds,long cycle){
        thread(server);var services=SocietyServices.state(server);
        if(services==null||services.commerce()!=state||data!=HunterSocietySavedData.get(server.overworld())
                ||!state.autonomousWorkshops()||cycle<0||customerId==null||providerId==null||customerId.equals(providerId)
                ||specification==null||materialIds==null||materialIds.size()>NpcBowRules.Material.values().length)
            return fail("NPC ranged workshop is unavailable.");
        var customer=data.getHunterProfile(customerId);var provider=data.getHunterProfile(providerId);
        var owner=Owner.hunter(customerId);int country=RegionalFreightService.residence(server,owner);
        if(!repairCustomer(server,data,customer)||!workshopActor(server,data,provider)||!"BLACKSMITH".equals(profession(server,provider))
                ||country<0||RegionalFreightService.residence(server,Owner.hunter(providerId))!=country
                ||hasRepairOrder(state,owner)||state.orders.size()>=CommerceState.MAX_ORDERS||activeOrders(state,providerId)>=3
                ||!wantsBow(server,state,customer))return fail("A local ranged customer or blacksmith does not qualify.");
        var stocks=new java.util.EnumMap<NpcBowRules.Material,List<NpcMaterialAllocation.Stock>>(NpcBowRules.Material.class);
        var samples=new java.util.EnumMap<NpcBowRules.Material,ItemStack>(NpcBowRules.Material.class);
        var seen=new java.util.HashSet<UUID>();
        for(var m:NpcBowRules.Material.values()){
            int need=specification.units(m);var ids=materialIds.getOrDefault(m,List.of());
            if(ids==null||ids.size()>need||need>0&&ids.isEmpty())return fail("Invalid ranged material groups.");
            var group=new ArrayList<NpcMaterialAllocation.Stock>();stocks.put(m,group);
            for(UUID id:ids){
                if(id==null||!seen.add(id))return fail("Duplicate or invalid ranged material lot.");
                var lot=state.lots.get(id);
                if(!workshopStock(lot,owner,country))return fail("Each material must be locally owned.");
                var item=decode(lot.stack,server);
                if(rangedMaterialId(item)!=m)return fail("The exact ordinary recipe ingredient is required.");
                group.add(new NpcMaterialAllocation.Stock(id,item.getCount()));samples.put(m,item);
            }
        }
        var plan=NpcBowRules.select(specification,stocks,state.lots.size(),CommerceState.MAX_LOTS);
        if(plan==null)return fail("Insufficient real ingredients or warehouse capacity.");
        var output=assembleNpcRanged(server,specification,samples);
        if(output.isEmpty()||!roleCompatible(customer,output))return fail("The registered native ranged recipe is unavailable.");
        int days=CommerceRules.workDays(provider.professionalReputation,output.getRarity().ordinal());
        long fee=CommerceRules.workFee(nativeValue(output,data),days);
        if(!NpcRepairRules.affordable(customer.marketGold,fee))return fail("Native crafting budget is insufficient.");
        var order=new Order(UUID.randomUUID(),owner,providerId,trim("NPC commission "+name(output),160),
                List.of(),List.of(),fee,days,cycle);
        order.profession="BLACKSMITH";order.npcBow=new NpcBow(country,plan);
        if(!spend(server,data,owner,fee))return fail("Native crafting fee could not be reserved.");
        for(var take:plan.all()){
            var lot=state.lots.get(take.id());lot.status=LotStatus.IN_WORKSHOP;lot.lastActionCycle=cycle;
        }
        state.orders.put(order.id,order);state.changed();data.setDirty();
        return ok("NPC ranged commission funded with actual owned ingredient lots.",order.id);
    }

    private static void workNpcBow(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Order order,long cycle){
        var bow=order.npcBow;var arrows=order.npcArrows;
        if((bow==null)==(arrows==null))return;
        int country=bow!=null?bow.country():arrows.country();
        var takes=bow!=null?bow.plan().all():arrows.plan().all();
        var lots=new ArrayList<Lot>();
        for(var take:takes){
            var lot=state.lots.get(take.id());
            if(!reservedFor(lot,order,country))return;
            lots.add(lot);
        }
        var customer=data.getHunterProfile(order.customer.id());var provider=data.getHunterProfile(order.specialist);
        int customerCountry=RegionalFreightService.residence(server,order.customer);
        int providerCountry=RegionalFreightService.residence(server,Owner.hunter(order.specialist));
        boolean cancel=gone(customer)||gone(provider)||!"BLACKSMITH".equals(profession(server,provider))
                ||customerCountry>=0&&customerCountry!=country||providerCountry>=0&&providerCountry!=country
                ||!customer.isIndependent()||!provider.isIndependent()||customer.slrGuildId!=null||provider.slrGuildId!=null
                ||!"HUNTER".equals(profession(server,customer))||(bow!=null
                    ?!NpcBowRules.eligible(customer.hunterClass,customer.mainWeaponId)
                    :!NpcArrowRules.eligible(customer.hunterClass,customer.mainWeaponId));
        if(!cancel&&(customerCountry<0||providerCountry<0))return;
        if(!cancel&&arrows!=null){
            int owned=ownedArrowCount(server,state,order.customer);
            if(owned<0)return;
            cancel=!NpcArrowRules.needsBatch(owned);
        }
        if(cancel){
            payment(state,order.customer,order.fee,"Cancelled NPC ranged refund");
            for(var lot:lots)releaseRepairLot(server,lot,cycle);
            order.npcBow=null;order.npcArrows=null;order.lastWorkCycle=cycle;order.status=OrderStatus.CLAIMED;state.changed();return;
        }
        if(!repairCustomer(server,data,customer)||!workshopActor(server,data,provider))return;
        var stacks=new ArrayList<ItemStack>();
        var samples=new java.util.EnumMap<NpcBowRules.Material,ItemStack>(NpcBowRules.Material.class);
        var arrowSamples=new java.util.EnumMap<NpcArrowRules.Material,ItemStack>(NpcArrowRules.Material.class);
        try{
            if(bow!=null){
                for(var m:NpcBowRules.Material.values())for(var take:bow.plan().group(m)){
                    var item=decode(lots.get(stacks.size()).stack,server);
                    if(rangedMaterialId(item)!=m||item.getCount()!=take.count())return;
                    stacks.add(item);samples.put(m,item);
                }
            }else{
                for(var m:NpcArrowRules.Material.values()){
                    var take=arrows.plan().group(m);var item=decode(lots.get(stacks.size()).stack,server);
                    if(arrowMaterialId(item)!=m||item.getCount()!=take.count())return;
                    stacks.add(item);arrowSamples.put(m,item);
                }
            }
        }catch(RuntimeException unavailable){return;}
        int freed=bow!=null?bow.plan().freed():arrows.plan().freed();
        if(state.lots.size()-freed>=CommerceState.MAX_LOTS)return;
        var output=bow!=null?assembleNpcRanged(server,bow.plan().recipe(),samples):assembleNpcArrows(server,arrowSamples);
        if(output.isEmpty()||bow!=null&&!roleCompatible(customer,output))return;
        if(order.completedWork+1<order.requiredWork){
            order.completedWork++;order.lastWorkCycle=cycle;state.changed();
            var services=SocietyServices.state(server);if(services!=null)services.life().recordProfessionalWork(provider.hunterId,cycle);
            return;
        }
        var productId=UUID.randomUUID();if(state.lots.containsKey(productId))return;
        var product=new Lot(productId,order.customer,encode(output,server),name(output),cycle);
        product.stockCountry=country;product.lastActionCycle=cycle;
        var leftovers=new ArrayList<CompoundTag>();
        for(int i=0;i<lots.size();i++){
            int left=takes.get(i).left();
            leftovers.add(left==0?new CompoundTag():encode(stacks.get(i).copyWithCount(left),server));
        }
        payment(state,Owner.hunter(provider.hunterId),order.fee,"Completed NPC ranged labor");
        for(int i=0;i<lots.size();i++)finishCraftInput(server,state,lots.get(i),leftovers.get(i),cycle);
        state.lots.put(product.id,product);order.completedWork=order.requiredWork;order.npcBow=null;order.npcArrows=null;
        order.lastWorkCycle=cycle;order.status=OrderStatus.CLAIMED;
        var services=SocietyServices.state(server);if(services!=null)services.life().recordProfessionalWork(provider.hunterId,cycle);
        provider.professionalReputation=Math.min(100,provider.professionalReputation+1);
        provider.addCareerEvent(arrows!=null?"Completed a funded NPC arrow batch.":"Completed a funded NPC ranged commission.");state.changed();
    }

    private static boolean craftSupply(ItemStack item){
        return !item.isEmpty()&&NpcCraftRules.ingredient(BuiltInRegistries.ITEM.getKey(item.getItem()).toString())
                &&item.getCount()<=NpcCraftRules.MAX_STACK
                &&ItemStack.isSameItemSameComponents(item,new ItemStack(item.getItem()));
    }

    private static boolean wantsCraftedWeapon(MinecraftServer server,CommerceState state,SocietyHunterProfile customer,NpcCraftRules.Recipe recipe){
        if(!recipe.upgrades(customer.mainWeaponId))return false;
        var owner=Owner.hunter(customer.hunterId);
        for(var lot:state.lots.values()){
            if(lot.status==LotStatus.CLAIMED||!owner.equals(lot.owner)&&!owner.equals(lot.bidder))continue;
            var stack=decode(lot.stack,server);
            if(stack.isEmpty())return false; // Unknown owned or funded property: defer.
            if(weapon(stack)&&roleCompatible(customer,stack))return false;
        }
        return true;
    }

    /** Each reviewed sword uses the actual registered recipe and ordinary expected output. */
    private static ItemStack assembleNpcSword(MinecraftServer server,ItemStack iron,ItemStack sticks,NpcCraftRules.Recipe specification){
        if(!craftSupply(iron)||!craftSupply(sticks)
                ||!specification.material.equals(BuiltInRegistries.ITEM.getKey(iron.getItem()).toString())
                ||!sticks.is(net.minecraft.world.item.Items.STICK)
                ||!NpcCraftRules.validStock(iron.getCount(),sticks.getCount()))return ItemStack.EMPTY;
        try{
            var holder=server.getRecipeManager().byKey(ResourceLocation.parse(specification.id));
            if(holder.isEmpty()||!(holder.get().value() instanceof CraftingRecipe recipe)||recipe.isSpecial())return ItemStack.EMPTY;
            var input=CraftingInput.of(1,3,List.of(iron.copyWithCount(1),iron.copyWithCount(1),sticks.copyWithCount(1)));
            if(!recipe.matches(input,server.overworld())||recipe.getRemainingItems(input).stream().anyMatch(s->!s.isEmpty()))
                return ItemStack.EMPTY;
            ItemStack output=recipe.assemble(input,server.registryAccess());
            if(output.getCount()!=1||!specification.id.equals(BuiltInRegistries.ITEM.getKey(output.getItem()).toString())
                    ||!ItemStack.isSameItemSameComponents(output,new ItemStack(output.getItem()))
                    ||!weapon(output))return ItemStack.EMPTY;
            return output;
        }catch(RuntimeException unavailable){return ItemStack.EMPTY;}
    }

    private static MasterworkDesigns.Key npcSwordDesign(UUID smith,NpcCraftRules.Recipe recipe){
        return new MasterworkDesigns.Key(smith,recipe.id,recipe.id);
    }

    private static ItemStack recipeMaterial(NpcCraftRules.Recipe recipe,int count){
        return switch(recipe){
            case STONE -> new ItemStack(net.minecraft.world.item.Items.COBBLESTONE,count);
            case IRON_SWORD -> new ItemStack(net.minecraft.world.item.Items.IRON_INGOT,count);
            case DIAMOND -> new ItemStack(net.minecraft.world.item.Items.DIAMOND,count);
        };
    }

    private static ItemStack recipeSword(NpcCraftRules.Recipe recipe){
        return switch(recipe){
            case STONE -> new ItemStack(net.minecraft.world.item.Items.STONE_SWORD);
            case IRON_SWORD -> new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
            case DIAMOND -> new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
        };
    }

    private static NpcMaterialAllocation.Quote npcCraftQuote(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                                   SocietyHunterProfile customer,SocietyHunterProfile smith,ItemStack output,
                                                   ItemStack metal,NpcMaterialAllocation.Plan plan,NpcCraftRules.Quality requested,NpcCraftRules.Recipe recipe){
        boolean master=masterworkQualified(server,smith)&&output.getItem().isValidRepairItem(output,metal);
        boolean learned=master&&state.designs.unlocked(npcSwordDesign(smith.hunterId,recipe));
        int days=CommerceRules.workDays(smith.professionalReputation,output.getRarity().ordinal());
        long value=nativeValue(output,data);
        return NpcMaterialAllocation.quote(requested,master,learned,output.getMaxDamage(),plan,days,value,customer.marketGold);
    }

    /** Apply the exact shared masterwork component policy, not a higher rarity or invented equipment ID. */
    private static boolean applyNpcCraftQuality(ItemStack output,ItemStack metal,NpcCraft craft){
        if(craft.quality()==NpcCraftRules.Quality.ORDINARY)return true;
        int durability=craft.quality().durability(craft.baseDurability());
        if(durability==0||output.getMaxDamage()!=craft.baseDurability()
                ||!output.getItem().isValidRepairItem(output,metal))return false;
        output.set(net.minecraft.core.component.DataComponents.MAX_DAMAGE,durability);
        output.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal(craft.quality()==NpcCraftRules.Quality.SIGNATURE
                        ?"Signature Masterwork ":"Masterwork ").append(output.getHoverName()));
        return true;
    }

    private static boolean tryAutonomousCraft(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                              SocietyHunterProfile customer,Lot trigger,long cycle,RegionalAuctionMarket market){
        if(!state.autonomousWorkshops()||!repairCustomer(server,data,customer)||cycle<0
                ||state.orders.size()>=CommerceState.MAX_ORDERS)return false;
        var owner=Owner.hunter(customer.hunterId);
        int country=RegionalFreightService.residence(server,owner);
        if(!workshopStock(trigger,owner,country)||hasRepairOrder(state,owner))return false;
        var recipes=NpcCraftRules.Recipe.values();var qualities=NpcCraftRules.Quality.values();
        var metals=new ArrayList<List<NpcMaterialAllocation.Stock>>();
        int[] counts=new int[recipes.length];
        for(var ignored:recipes)metals.add(new ArrayList<>());
        Lot sticks=null;int stickCount=0;
        for(var lot:state.lots.values()){
            if(!workshopStock(lot,owner,country))continue;
            var stack=decode(lot.stack,server);
            if(!craftSupply(stack))continue;
            int count=stack.getCount();
            if(stack.is(net.minecraft.world.item.Items.STICK)){
                if(sticks==null||count<stickCount||count==stickCount&&lot.id.compareTo(sticks.id)<0){sticks=lot;stickCount=count;}
                continue;
            }
            String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            for(var recipe:recipes)if(recipe.material.equals(id)){
                int r=recipe.ordinal();
                metals.get(r).add(new NpcMaterialAllocation.Stock(lot.id,count));counts[r]+=count;
            }
        }
        // One bounded provider sample shared by all reviewed recipes.
        var providers=new ArrayList<SocietyHunterProfile>();int size=state.pendingHunters.size();
        if(size>0){
            int offset=(int)Math.floorMod((long)customer.hunterId.hashCode()+Math.floorMod(cycle,size)*64L,size);
            for(int i=0;i<Math.min(size,64);i++){
                var p=data.getHunterProfile(state.pendingHunters.get((offset+i)%size));
                if(p!=null&&p!=customer&&workshopActor(server,data,p)&&"BLACKSMITH".equals(profession(server,p))
                        &&activeOrders(state,p.hunterId)<3&&RegionalFreightService.residence(server,Owner.hunter(p.hunterId))==country)
                    providers.add(p);
            }
        }
        if(providers.isEmpty())return false;
        // Prefer a higher material tier among complete affordable stock, then quality and price.
        if(sticks!=null)for(int r=recipes.length-1;r>=0;r--){
            var recipe=recipes[r];
            if(counts[r]<NpcCraftRules.IRON_UNITS||!wantsCraftedWeapon(server,state,customer,recipe)
                    ||!roleCompatible(customer,recipeSword(recipe)))continue;
            var wood=decode(sticks.stack,server);
            // All stock entries have the exact reviewed material and default native components.
            var sample=decode(state.lots.get(metals.get(r).getFirst().id()).stack,server).copyWithCount(NpcCraftRules.IRON_UNITS);
            var expected=assembleNpcSword(server,sample,wood,recipe);
            if(expected.isEmpty())continue;
            var plans=new NpcMaterialAllocation.Plan[qualities.length];
            for(var quality:qualities)
                plans[quality.ordinal()]=NpcMaterialAllocation.select(metals.get(r),stickCount,state.lots.size(),CommerceState.MAX_LOTS,quality);
            NpcMaterialAllocation.Quote best=null;SocietyHunterProfile smith=null;
            for(var p:providers){
                for(int q=qualities.length-1;q>=0;q--){
                    var quote=npcCraftQuote(server,data,state,customer,p,expected,sample,plans[q],qualities[q],recipe);
                    if(quote==null)continue;
                    if(best==null||quote.quality().ordinal()>best.quality().ordinal()
                            ||quote.quality()==best.quality()&&quote.fee()<best.fee()){
                        best=quote;smith=p;
                    }
                    break;
                }
            }
            if(best!=null)return commissionNpcCraft(server,data,state,customer.hunterId,smith.hunterId,
                    best.plan().primary().stream().map(NpcMaterialAllocation.Take::id).toList(),sticks.id,cycle,best.quality(),recipe).ok();
        }
        // With partial owned stock, buy only a missing ordinary ingredient for an eligible recipe.
        // Prefer an already-owned sufficient primary material; sticks alone use the iron baseline,
        // or diamond for a known iron loadout. No premium stock is purchased speculatively.
        NpcCraftRules.Recipe target=null;
        if(sticks==null){
            for(int r=recipes.length-1;r>=0;r--)
                if(counts[r]>=NpcCraftRules.IRON_UNITS&&wantsCraftedWeapon(server,state,customer,recipes[r])
                        &&roleCompatible(customer,recipeSword(recipes[r]))){target=recipes[r];break;}
        }else{
            for(var recipe:List.of(NpcCraftRules.Recipe.IRON_SWORD,NpcCraftRules.Recipe.DIAMOND,NpcCraftRules.Recipe.STONE))
                if(counts[recipe.ordinal()]<NpcCraftRules.IRON_UNITS&&wantsCraftedWeapon(server,state,customer,recipe)
                        &&roleCompatible(customer,recipeSword(recipe))){target=recipe;break;}
        }
        if(target==null)return false;
        var expected=assembleNpcSword(server,recipeMaterial(target,2),new ItemStack(net.minecraft.world.item.Items.STICK),target);
        if(expected.isEmpty())return false;
        String missing=sticks==null?NpcCraftRules.STICK:target.material;
        int units=sticks==null?NpcCraftRules.STICK_UNITS:NpcCraftRules.IRON_UNITS-counts[target.ordinal()];
        long fee=Long.MAX_VALUE;
        for(var p:providers)fee=Math.min(fee,CommerceRules.workFee(nativeValue(expected,data),
                CommerceRules.workDays(p.professionalReputation,expected.getRarity().ordinal())));
        if(!NpcRepairRules.affordable(customer.marketGold,fee))return false;
        for(var lot:state.lots.values()){
            if(lot.status!=LotStatus.AUCTION||!owner.equals(lot.bidder))continue;
            var stack=decode(lot.stack,server);
            if(craftSupply(stack))return lot.stockCountry==country
                    &&missing.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())&&stack.getCount()>=units;
        }
        for(var lot:state.lots.values()){
            if(lot.status!=LotStatus.AUCTION||lot.stockCountry!=country||cycle>=lot.endsCycle||owner.equals(lot.owner))continue;
            var stack=decode(lot.stack,server);
            if(!craftSupply(stack)||!missing.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())||stack.getCount()<units)continue;
            long next=CommerceRules.nextBid(lot.reserve,lot.bid);
            long maximum=CommerceRules.npcBidLimit(customer.marketGold,market.quote(owner,stack,nativeValue(stack,data)),customer.greed);
            if(next<1||next>maximum||next>customer.marketGold-fee||!NpcRepairRules.affordable(customer.marketGold,next+fee))continue;
            return placeBid(server,data,state,lot,owner,next,cycle).ok();
        }
        return false;
    }

    /** Legacy callers retain ordinary quality; the autonomous chooser may request a reviewed higher quality. */
    public static Result commissionNpcCraft(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                            UUID customerId,UUID providerId,UUID ironId,UUID stickId,long cycle){
        return commissionNpcCraft(server,data,state,customerId,providerId,ironId,stickId,cycle,NpcCraftRules.Quality.ORDINARY);
    }

    public static Result commissionNpcCraft(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                            UUID customerId,UUID providerId,UUID ironId,UUID stickId,long cycle,
                                            NpcCraftRules.Quality quality){
        return commissionNpcCraft(server,data,state,customerId,providerId,ironId,stickId,cycle,quality,NpcCraftRules.Recipe.IRON_SWORD);
    }

    public static Result commissionNpcCraft(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                            UUID customerId,UUID providerId,UUID ironId,UUID stickId,long cycle,
                                            NpcCraftRules.Quality quality,NpcCraftRules.Recipe recipe){
        if(ironId==null)return fail("NPC workshop is unavailable.");
        return commissionNpcCraft(server,data,state,customerId,providerId,List.of(ironId),stickId,cycle,quality,recipe);
    }

    public static Result commissionNpcCraft(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                            UUID customerId,UUID providerId,List<UUID> materialIds,UUID stickId,long cycle,
                                            NpcCraftRules.Quality quality,NpcCraftRules.Recipe recipe){
        thread(server);var services=SocietyServices.state(server);
        if(services==null||services.commerce()!=state||data!=HunterSocietySavedData.get(server.overworld())
                ||!state.autonomousWorkshops()||cycle<0||customerId==null||providerId==null||customerId.equals(providerId)
                ||materialIds==null||materialIds.isEmpty()||materialIds.size()>NpcMaterialAllocation.MAX_RESERVED_LOTS
                ||stickId==null||quality==null||recipe==null)return fail("NPC workshop is unavailable.");
        var customer=data.getHunterProfile(customerId);var provider=data.getHunterProfile(providerId);
        var owner=Owner.hunter(customerId);int country=RegionalFreightService.residence(server,owner);
        if(!repairCustomer(server,data,customer)||!workshopActor(server,data,provider)||!"BLACKSMITH".equals(profession(server,provider))
                ||country<0||RegionalFreightService.residence(server,Owner.hunter(providerId))!=country
                ||hasRepairOrder(state,owner)||state.orders.size()>=CommerceState.MAX_ORDERS||activeOrders(state,providerId)>=3
                ||!wantsCraftedWeapon(server,state,customer,recipe))return fail("A local customer or blacksmith does not qualify.");
        var sticks=state.lots.get(stickId);
        if(!workshopStock(sticks,owner,country))return fail("The stick lot must belong to the local customer.");
        var wood=decode(sticks.stack,server);
        if(!craftSupply(wood)||!wood.is(net.minecraft.world.item.Items.STICK))return fail("Ordinary stick stock is required.");
        var stocks=new ArrayList<NpcMaterialAllocation.Stock>();var seen=new java.util.HashSet<UUID>();ItemStack sample=ItemStack.EMPTY;
        for(UUID id:materialIds){
            if(id==null||id.equals(stickId)||!seen.add(id))return fail("Duplicate or invalid material lot.");
            var lot=state.lots.get(id);
            if(!workshopStock(lot,owner,country))return fail("Every material lot must belong to the local customer.");
            var stack=decode(lot.stack,server);
            if(!craftSupply(stack)||!recipe.material.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()))
                return fail("The exact ordinary recipe material is required.");
            stocks.add(new NpcMaterialAllocation.Stock(id,stack.getCount()));sample=stack;
        }
        var plan=NpcMaterialAllocation.select(stocks,wood.getCount(),state.lots.size(),CommerceState.MAX_LOTS,quality);
        if(plan==null)return fail("Insufficient compatible stock or warehouse capacity.");
        // These are transient recipe-grid copies, not additional owned material.
        var metal=sample.copyWithCount(NpcCraftRules.IRON_UNITS);
        var output=assembleNpcSword(server,metal,wood,recipe);
        if(output.isEmpty()||!roleCompatible(customer,output))return fail("The selected supported native sword recipe is unavailable.");
        var quote=npcCraftQuote(server,data,state,customer,provider,output,metal,plan,quality,recipe);
        if(quote==null)return fail("The requested quality lacks earned skill, a learned design or native budget.");
        long fee=quote.fee();
        var order=new Order(UUID.randomUUID(),owner,providerId,trim("NPC "+quality.name().toLowerCase(Locale.ROOT)+" commission "+name(output),160),
                List.of(),List.of(),fee,quote.days(),cycle);
        order.profession="BLACKSMITH";
        var first=plan.primary().getFirst();
        order.npcCraft=new NpcCraft(first.id(),stickId,country,first.count(),wood.getCount(),quality,
                quality==NpcCraftRules.Quality.ORDINARY?0:output.getMaxDamage(),recipe,plan.primary());
        if(!spend(server,data,owner,fee))return fail("Native crafting fee could not be reserved.");
        for(var take:plan.primary()){
            var lot=state.lots.get(take.id());lot.status=LotStatus.IN_WORKSHOP;lot.lastActionCycle=cycle;
        }
        sticks.status=LotStatus.IN_WORKSHOP;sticks.lastActionCycle=cycle;
        state.orders.put(order.id,order);state.changed();data.setDirty();
        return ok("NPC crafting funded with actual owned ingredient lots.",order.id);
    }

    private static void finishCraftInput(MinecraftServer server,CommerceState state,Lot lot,CompoundTag remaining,long cycle){
        lot.stack=remaining;
        if(remaining.isEmpty()){
            // Release exhausted slots only after making their old references unclaimable.
            lot.status=LotStatus.CLAIMED;lot.lastActionCycle=cycle;
            state.lots.remove(lot.id);
        }else releaseRepairLot(server,lot,cycle);
    }

    private static void workNpcCraft(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Order order,long cycle){
        var craft=order.npcCraft;if(craft==null)return;
        var sticks=state.lots.get(craft.sticks());
        if(!reservedFor(sticks,order,craft.country()))return;
        var primary=new ArrayList<Lot>();
        for(var take:craft.primaryLots()){
            var lot=state.lots.get(take.id());
            if(!reservedFor(lot,order,craft.country()))return;
            primary.add(lot);
        }
        var customer=data.getHunterProfile(order.customer.id());var provider=data.getHunterProfile(order.specialist);
        int customerCountry=RegionalFreightService.residence(server,order.customer);
        int providerCountry=RegionalFreightService.residence(server,Owner.hunter(order.specialist));
        boolean cancel=gone(customer)||gone(provider)||!"BLACKSMITH".equals(profession(server,provider))
                ||customerCountry>=0&&customerCountry!=craft.country()||providerCountry>=0&&providerCountry!=craft.country()
                ||!customer.isIndependent()||!provider.isIndependent()||customer.slrGuildId!=null||provider.slrGuildId!=null
                ||!"HUNTER".equals(profession(server,customer));
        if(!cancel&&(customerCountry<0||providerCountry<0))return;
        if(cancel){
            payment(state,order.customer,order.fee,"Cancelled NPC crafting refund");
            for(var lot:primary)releaseRepairLot(server,lot,cycle);
            releaseRepairLot(server,sticks,cycle);
            order.npcCraft=null;order.lastWorkCycle=cycle;order.status=OrderStatus.CLAIMED;
            state.changed();return;
        }
        if(!repairCustomer(server,data,customer)||!workshopActor(server,data,provider))return;
        ItemStack wood;var stacks=new ArrayList<ItemStack>();
        int freed=0;
        try{
            wood=decode(sticks.stack,server);
            if(!craftSupply(wood)||!wood.is(net.minecraft.world.item.Items.STICK)||wood.getCount()!=craft.stickCount())return;
            if(wood.getCount()==1)freed++;
            for(int i=0;i<primary.size();i++){
                var stack=decode(primary.get(i).stack,server);var take=craft.primaryLots().get(i);
                if(!craftSupply(stack)||!craft.recipe().material.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
                        ||stack.getCount()!=take.count())return;
                stacks.add(stack);if(take.left()==0)freed++;
            }
        }catch(RuntimeException unavailable){return;}
        if(state.lots.size()-freed>=CommerceState.MAX_LOTS)return;
        var metal=stacks.getFirst().copyWithCount(NpcCraftRules.IRON_UNITS);
        var output=assembleNpcSword(server,metal,wood,craft.recipe());
        if(output.isEmpty()||craft.quality()==NpcCraftRules.Quality.SIGNATURE
                &&!state.designs.unlocked(npcSwordDesign(order.specialist,craft.recipe()))||!applyNpcCraftQuality(output,metal,craft))return;
        if(order.completedWork+1<order.requiredWork){
            order.completedWork++;order.lastWorkCycle=cycle;state.changed();
            var services=SocietyServices.state(server);if(services!=null)services.life().recordProfessionalWork(provider.hunterId,cycle);
            return;
        }
        var productId=UUID.randomUUID();
        if(state.lots.containsKey(productId))return;
        var product=new Lot(productId,order.customer,encode(output,server),name(output),cycle);
        product.stockCountry=craft.country();product.lastActionCycle=cycle;
        var leftovers=new ArrayList<CompoundTag>();
        for(int i=0;i<primary.size();i++){
            int left=craft.primaryLots().get(i).left();
            leftovers.add(left==0?new CompoundTag():encode(stacks.get(i).copyWithCount(left),server));
        }
        var leftSticks=wood.getCount()==1?new CompoundTag():encode(wood.copyWithCount(wood.getCount()-1),server);
        // Precompute every stack and ensure output capacity before consuming any actual stock.
        payment(state,Owner.hunter(provider.hunterId),order.fee,"Completed NPC crafting labor");
        for(int i=0;i<primary.size();i++)finishCraftInput(server,state,primary.get(i),leftovers.get(i),cycle);
        finishCraftInput(server,state,sticks,leftSticks,cycle);
        state.lots.put(product.id,product);
        order.completedWork=order.requiredWork;order.npcCraft=null;order.lastWorkCycle=cycle;order.status=OrderStatus.CLAIMED;
        var services=SocietyServices.state(server);if(services!=null)services.life().recordProfessionalWork(provider.hunterId,cycle);
        provider.professionalReputation=Math.min(100,provider.professionalReputation+1);
        provider.addCareerEvent("Completed a funded NPC equipment commission.");
        if(craft.quality()==NpcCraftRules.Quality.MASTERWORK)
            recordCompletedDesign(state,npcSwordDesign(provider.hunterId,craft.recipe()),order.id,provider,cycle,output);
        state.changed();
    }

    private static boolean repairSupply(ItemStack item){
        return !item.isEmpty()&&NpcRepairRules.supply(BuiltInRegistries.ITEM.getKey(item.getItem()).toString())
                &&ItemStack.isSameItemSameComponents(item,new ItemStack(item.getItem()));
    }

    /** Material stock stays available for an actual worn spare instead of being relisted before its turn. */
    private static boolean neededRepairSupply(MinecraftServer server,CommerceState state,SocietyHunterProfile customer,Lot material,ItemStack supply){
        int country=RegionalFreightService.residence(server,material.owner);
        if(!workshopStock(material,material.owner,country))return false;
        for(var lot:state.lots.values()){
            if(lot==material||!workshopStock(lot,material.owner,country))continue;
            var item=decode(lot.stack,server);
            if(!item.isEmpty()&&item.getCount()==1&&weapon(item)&&roleCompatible(customer,item)
                    &&NpcRepairRules.needsRepair(item.getMaxDamage(),item.getDamageValue())
                    &&item.getItem().isValidRepairItem(item,supply))return true;
        }
        return false;
    }

    private static boolean repairCustomer(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile p){
        return workshopActor(server,data,p)&&"HUNTER".equals(profession(server,p));
    }

    private static boolean workshopActor(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile p){
        if(!canWork(server,p)||p.canonical||!p.isIndependent()||p.slrGuildId!=null
                ||p.hasIndependentWorldActivity()||p.hasActivePublicContractReservation(server.overworld().getGameTime())
                ||p.operatorAffiliationOverride||p.careerAffiliationOverride
                ||data.getHunterProfile(p.hunterId)!=p||data.getPlayerProfile(p.hunterId)!=null)return false;
        // An offscreen workshop must not modify a physically present participant's current equipment.
        if(p.presenceEntityId!=null)for(var level:server.getAllLevels())
            if(level.getEntity(p.presenceEntityId)!=null)return false;
        var services=SocietyServices.state(server);
        var life=services==null?null:services.life().person(p.hunterId);
        return life!=null&&life.active();
    }

    private static boolean workshopStock(Lot lot,Owner owner,int country){
        return lot!=null&&country>=0&&lot.stockCountry==country&&lot.status==LotStatus.STORED
                &&lot.owner.equals(owner)&&!lot.equipped&&lot.bidder==null&&lot.freight==null&&!lot.regionalBid;
    }

    private static boolean hasRepairOrder(CommerceState state,Owner owner){
        return state.orders.values().stream().anyMatch(o->o.customer.equals(owner)&&o.status==OrderStatus.WORKING);
    }

    /** Called by the real lot cursor. Search only existing stock and a bounded window of native identities. */
    private static boolean tryAutonomousRepair(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                               SocietyHunterProfile customer,Lot equipment,ItemStack item,long cycle,
                                               RegionalAuctionMarket market){
        if(!state.autonomousWorkshops()||!repairCustomer(server,data,customer)||cycle<0
                ||!weapon(item)||!roleCompatible(customer,item)||item.getCount()!=1
                ||!NpcRepairRules.needsRepair(item.getMaxDamage(),item.getDamageValue())
                ||state.orders.size()>=CommerceState.MAX_ORDERS)return false;
        var owner=Owner.hunter(customer.hunterId);
        int country=RegionalFreightService.residence(server,owner);
        if(!workshopStock(equipment,owner,country)||hasRepairOrder(state,owner))return false;
        long fee=CommerceRules.workFee(nativeValue(item,data),1);
        if(!NpcRepairRules.affordable(customer.marketGold,fee))return false;
        // Work with the existing bounded actor snapshot; rotate the sampled window by native day.
        SocietyHunterProfile provider=null;int size=state.pendingHunters.size();
        if(size>0){
            int start=(int)Math.floorMod((long)equipment.id.hashCode()+Math.floorMod(cycle,size)*64L,size);
            for(int i=0;i<Math.min(size,64);i++){
                var p=data.getHunterProfile(state.pendingHunters.get((start+i)%size));
                if(p==null||p==customer||!workshopActor(server,data,p)||!canRepair(server,p)
                        ||activeOrders(state,p.hunterId)>=3||RegionalFreightService.residence(server,Owner.hunter(p.hunterId))!=country)continue;
                provider=p;break;
            }
        }
        if(provider==null)return false;
        for(var material:state.lots.values()){
            if(material==equipment||!workshopStock(material,owner,country))continue;
            ItemStack supply=decode(material.stack,server);
            if(repairSupply(supply)&&item.getItem().isValidRepairItem(item,supply))
                return commissionNpcRepair(server,data,state,customer.hunterId,provider.hunterId,equipment.id,material.id,cycle).ok();
        }
        // A real funded local supply bid reserves money through the existing auction owner.
        // Do not equip/resell this worn spare while a compatible local bid is outstanding.
        for(var lot:state.lots.values()){
            if(lot.status!=LotStatus.AUCTION||!owner.equals(lot.bidder))continue;
            ItemStack supply=decode(lot.stack,server);
            if(repairSupply(supply))return lot.stockCountry==country&&item.getItem().isValidRepairItem(item,supply);
        }
        for(var lot:state.lots.values()){
            if(lot.status!=LotStatus.AUCTION||lot.stockCountry!=country||cycle>=lot.endsCycle||owner.equals(lot.owner))continue;
            ItemStack supply=decode(lot.stack,server);
            if(!repairSupply(supply)||!item.getItem().isValidRepairItem(item,supply))continue;
            long next=CommerceRules.nextBid(lot.reserve,lot.bid);
            long maximum=CommerceRules.npcBidLimit(customer.marketGold,market.quote(owner,supply,nativeValue(supply,data)),customer.greed);
            if(next<1||next>maximum||next>customer.marketGold-fee||!NpcRepairRules.affordable(customer.marketGold,next+fee))continue;
            return placeBid(server,data,state,lot,owner,next,cycle).ok();
        }
        return false;
    }

    /** Reserve two real owned lots without copying them into a new inventory. Server-internal only. */
    public static Result commissionNpcRepair(MinecraftServer server,HunterSocietySavedData data,CommerceState state,
                                             UUID customerId,UUID providerId,UUID equipmentId,UUID materialId,long cycle){
        thread(server);var services=SocietyServices.state(server);
        if(services==null||services.commerce()!=state||data!=HunterSocietySavedData.get(server.overworld())
                ||!state.autonomousWorkshops()||cycle<0||customerId==null||providerId==null||customerId.equals(providerId)
                ||equipmentId==null||materialId==null||equipmentId.equals(materialId))return fail("NPC workshop is unavailable.");
        var customer=data.getHunterProfile(customerId);var provider=data.getHunterProfile(providerId);
        var owner=Owner.hunter(customerId);
        int country=RegionalFreightService.residence(server,owner);
        if(!repairCustomer(server,data,customer)||!workshopActor(server,data,provider)||!canRepair(server,provider)
                ||country<0||RegionalFreightService.residence(server,Owner.hunter(providerId))!=country
                ||hasRepairOrder(state,owner)||state.orders.size()>=CommerceState.MAX_ORDERS||activeOrders(state,providerId)>=3)
            return fail("A local independent customer or workshop is not available.");
        var equipment=state.lots.get(equipmentId);var material=state.lots.get(materialId);
        if(!workshopStock(equipment,owner,country)||!workshopStock(material,owner,country))
            return fail("Both exact unequipped lots must already belong to the customer in this region.");
        ItemStack item=decode(equipment.stack,server),supply=decode(material.stack,server);
        if(item.isEmpty()||item.getCount()!=1||!weapon(item)||!roleCompatible(customer,item)||!repairSupply(supply)
                ||!item.getItem().isValidRepairItem(item,supply))return fail("Unsupported equipment or native repair material.");
        var plan=NpcRepairRules.plan(item.getMaxDamage(),item.getDamageValue(),supply.getCount());
        if(plan==null)return fail("This equipment does not need an affordable material repair.");
        long fee=CommerceRules.workFee(nativeValue(item,data),1);
        if(!NpcRepairRules.affordable(customer.marketGold,fee))return fail("Native repair budget is insufficient.");
        var repair=new NpcRepair(equipmentId,materialId,country,item.getMaxDamage(),item.getDamageValue(),plan.damageAfter(),plan.units());
        var order=new Order(UUID.randomUUID(),owner,providerId,trim("NPC repair "+name(item),160),List.of(),List.of(),fee,1,cycle);
        order.profession=profession(server,provider);order.npcRepair=repair;
        if(!spend(server,data,owner,fee))return fail("Native repair fee could not be reserved.");
        equipment.status=LotStatus.IN_WORKSHOP;material.status=LotStatus.IN_WORKSHOP;
        equipment.lastActionCycle=cycle;material.lastActionCycle=cycle;
        state.orders.put(order.id,order);state.changed();data.setDirty();
        return ok("NPC repair funded with exact owned material and equipment lots.",order.id);
    }

    private static boolean reservedFor(Lot lot,Order order,int country){
        return lot!=null&&lot.status==LotStatus.IN_WORKSHOP&&lot.owner.equals(order.customer)&&!lot.equipped
                &&lot.stockCountry==country&&lot.bidder==null&&lot.freight==null&&!lot.regionalBid;
    }

    private static boolean gone(SocietyHunterProfile p){
        return p==null||p.status==HunterLifeStatus.DEAD||p.status==HunterLifeStatus.RETIRED||p.retirementRequested;
    }

    private static void releaseRepairLot(MinecraftServer server,Lot lot,long cycle){
        RegionalFreightService.receive(server,lot,true,cycle);
    }

    private static void workNpcRepair(MinecraftServer server,HunterSocietySavedData data,CommerceState state,Order order,long cycle){
        var repair=order.npcRepair;if(repair==null)return;
        var equipment=state.lots.get(repair.equipment());var material=state.lots.get(repair.material());
        if(!reservedFor(equipment,order,repair.country())||!reservedFor(material,order,repair.country()))return;
        var customer=data.getHunterProfile(order.customer.id());var provider=data.getHunterProfile(order.specialist);
        // An unreadable/missing regional record is not evidence of migration.
        int customerCountry=RegionalFreightService.residence(server,order.customer);
        int providerCountry=RegionalFreightService.residence(server,Owner.hunter(order.specialist));
        boolean cancel=gone(customer)||gone(provider)||!order.profession.equals(profession(server,provider))
                ||customerCountry>=0&&customerCountry!=repair.country()
                ||providerCountry>=0&&providerCountry!=repair.country()
                ||!customer.isIndependent()||!provider.isIndependent()||customer.slrGuildId!=null||provider.slrGuildId!=null
                ||!"HUNTER".equals(profession(server,customer));
        if(!cancel&&(customerCountry<0||providerCountry<0))return;
        if(cancel){
            payment(state,order.customer,order.fee,"Cancelled NPC workshop refund");
            releaseRepairLot(server,equipment,cycle);releaseRepairLot(server,material,cycle);
            order.npcRepair=null;order.lastWorkCycle=cycle;order.status=OrderStatus.CLAIMED;
            state.changed();return;
        }
        if(!repairCustomer(server,data,customer)||!workshopActor(server,data,provider)||!canRepair(server,provider))return;
        // Validate current registry/components and exact reservation before doing any work.
        ItemStack item,supply;
        try{item=decode(equipment.stack,server);supply=decode(material.stack,server);}
        catch(RuntimeException unreadable){return;} // Preserve the actual reserved item and fee.
        if(item.isEmpty()||item.getCount()!=1||!weapon(item)||!repairSupply(supply)
                ||!item.getItem().isValidRepairItem(item,supply)||supply.getCount()<repair.units()
                ||item.getMaxDamage()!=repair.maxDamage()||item.getDamageValue()!=repair.fromDamage())return;
        var plan=NpcRepairRules.plan(item.getMaxDamage(),item.getDamageValue(),repair.units());
        if(plan==null||plan.units()!=repair.units()||plan.damageAfter()!=repair.toDamage())return;
        var repaired=item.copy();repaired.setDamageValue(plan.damageAfter());
        var remainder=supply.copy();remainder.shrink(plan.units());
        CompoundTag exact=encode(repaired,server),left=remainder.isEmpty()?new CompoundTag():encode(remainder,server);
        payment(state,Owner.hunter(provider.hunterId),order.fee,"Completed NPC repair labor");
        equipment.stack=exact;material.stack=left;
        releaseRepairLot(server,equipment,cycle);
        if(remainder.isEmpty()){material.status=LotStatus.CLAIMED;material.lastActionCycle=cycle;}
        else releaseRepairLot(server,material,cycle);
        order.npcRepair=null;order.completedWork=1;order.lastWorkCycle=cycle;order.status=OrderStatus.CLAIMED;
        var services=SocietyServices.state(server);if(services!=null)services.life().recordProfessionalWork(provider.hunterId,cycle);
        provider.professionalReputation=Math.min(100,provider.professionalReputation+1);
        provider.addCareerEvent("Completed a funded NPC equipment repair.");
        state.changed();
    }

    private static void workOrder(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Order order, long cycle) {
        if (order.status != OrderStatus.WORKING || cycle <= order.lastWorkCycle || state.payments.size() >= CommerceState.MAX_PAYMENTS - 2) return;
        if(order.customer.kind()==Kind.HUNTER){
            if(order.npcArmor!=null)workNpcArmor(server,data,state,order,cycle);
            else if(order.npcBow!=null||order.npcArrows!=null)workNpcBow(server,data,state,order,cycle);
            else if(order.npcCraft!=null)workNpcCraft(server,data,state,order,cycle);
            else workNpcRepair(server,data,state,order,cycle);
            return;
        }
        SocietyHunterProfile provider = data.getHunterProfile(order.specialist);
        if (provider == null || provider.status == HunterLifeStatus.DEAD || provider.status == HunterLifeStatus.RETIRED) {
            payment(state, order.customer, order.fee, "Cancelled commission labor refund");
            order.outputs.clear(); order.designStudy=null; order.status = OrderStatus.CANCELLED; order.lastWorkCycle = cycle; state.changed(); return;
        }
        if (!canWork(server, provider) || !specialist(server, provider)||!order.profession.isEmpty()&&!order.profession.equals(profession(server,provider))) return;
        order.lastWorkCycle = cycle; order.completedWork++;
        var services=SocietyServices.state(server);if(services!=null)services.life().recordProfessionalWork(provider.hunterId,cycle);
        if (order.completedWork >= order.requiredWork) {
            order.inputs.clear(); order.status = OrderStatus.READY;
            payment(state, Owner.hunter(provider.hunterId), order.fee, "Completed commission labor");
            provider.professionalReputation=Math.min(100,provider.professionalReputation+1);
            provider.addCareerEvent("Completed paid commission: " + trim(order.description, 80));
            recordDesignCompletion(server,state,order,provider,cycle);
        }
        state.changed();
    }

    /** Only the existing successful order transition may produce a study receipt. */
    private static void recordDesignCompletion(MinecraftServer server,CommerceState state,Order order,SocietyHunterProfile provider,long cycle){
        var key=order.designStudy;order.designStudy=null;
        if(key==null||!key.smith().equals(provider.hunterId)||!"BLACKSMITH".equals(order.profession)
                ||order.status!=OrderStatus.READY||order.completedWork!=order.requiredWork||order.outputs.isEmpty())return;
        try{recordCompletedDesign(state,key,order.id,provider,cycle,decode(order.outputs.getFirst(),server));}
        catch(RuntimeException unreadable){/* An optional discovery must never interrupt a paid order. */}
    }

    /** Shared study receipt path, invoked only after the corresponding actual order has settled. */
    private static void recordCompletedDesign(CommerceState state,MasterworkDesigns.Key key,UUID order,
                                              SocietyHunterProfile provider,long cycle,ItemStack result){
        try{
            if(result.isEmpty()||result.getCount()!=1||result.isDamaged()||!key.smith().equals(provider.hunterId)
                    ||!key.item().equals(BuiltInRegistries.ITEM.getKey(result.getItem()).toString()))return;
            var expected=new ItemStack(result.getItem());
            int durability=MasterworkRules.improvedDurability(expected.getMaxDamage());
            if(durability==0||result.getMaxDamage()!=durability)return;
            expected.set(net.minecraft.core.component.DataComponents.MAX_DAMAGE,durability);
            expected.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("Masterwork ").append(expected.getHoverName()));
            if(!ItemStack.isSameItemSameComponents(expected,result))return;
            if(state.designs.completed(key,order,cycle)==MasterworkDesigns.Result.DISCOVERED)
                provider.addCareerEvent("Discovered a signature masterwork design: "+trim(key.recipe(),72));
        }catch(RuntimeException unreadable){
            // Retain the actual completed item and payment if the optional study cannot be recorded.
        }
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
        lot.regionalBid = false; lot.freight = null;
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
        boolean changed = state.lots.values().removeIf(l -> l.status == LotStatus.CLAIMED);
        changed |= state.orders.values().removeIf(o -> o.status == OrderStatus.CLAIMED);
        // Retain recent sponsor history; completed contracts can only be pruned after their cooldown window.
        if (state.pendingCycle >= 60) changed |= state.contracts.values().removeIf(c -> c.status != ContractStatus.ACTIVE && state.pendingCycle - c.createdCycle > 60);
        if (changed) state.changed();
    }
    private static int activeOrders(CommerceState state, UUID specialist) { return (int) state.orders.values().stream().filter(o -> o.specialist.equals(specialist) && o.status == OrderStatus.WORKING).count(); }
    private static boolean canWork(MinecraftServer server, SocietyHunterProfile profile) { return profile != null && profile.status == HunterLifeStatus.ACTIVE && !profile.retirementRequested && profile.injuryDaysRemaining <= 0 && profile.isOperationallyIdle(); }
    private static String profession(MinecraftServer server, SocietyHunterProfile profile) {
        var services = SocietyServices.state(server);
        if (services != null) {
            var person = services.life().person(profile.hunterId);
            if (person != null) return person.career().name();
        }
        return profile.staffRole == null ? "HUNTER" : profile.staffRole.toUpperCase(Locale.ROOT);
    }
    private static boolean specialist(MinecraftServer server, SocietyHunterProfile profile) { return List.of("BLACKSMITH", "ENCHANTER", "ALCHEMIST", "ENGINEER", "RESEARCHER").contains(profession(server,profile)); }
    private static boolean canRepair(MinecraftServer server, SocietyHunterProfile profile) { return List.of("BLACKSMITH", "ENGINEER").contains(profession(server,profile)); }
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
        String role = hunter.hunterClass == null ? "" : hunter.hunterClass.toLowerCase(Locale.ROOT);
        if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) return role.contains("archer") || role.contains("ranger");
        return !role.contains("healer") && !role.contains("mage");
    }
    private static boolean weapon(ItemStack stack) {
        String key=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if(com.nexshey.huntersociety.equipment.HunterEquipmentManager.isNaturallyBlocked(key)
                ||com.nexshey.huntersociety.equipment.HunterEquipmentManager.isRenderUnsafe(key))return false;
        if (stack.getItem() instanceof SwordItem || stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("sword") || path.contains("dagger") || path.contains("spear") || path.contains("katana");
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
