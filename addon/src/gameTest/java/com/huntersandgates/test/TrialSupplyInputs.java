package com.huntersandgates.test;

import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.compat.NativeFoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.function.BooleanSupplier;
import com.huntersandgates.monarch.MonarchTrialSupplies;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

/** Test pilot of normal shop and inventory inputs. No actor restoration,
 * new cooldowns, direct slot writes, payment mutation or forced item finish. */
final class TrialSupplyInputs {
    private final GameTestHelper h;
    private final ServerPlayer p;
    private final BooleanSupplier beforeAdmission;
    private int selected=-1, beforeFood, beforeUnits;
    private ItemStack using=ItemStack.EMPTY;
    private InteractionHand hand;
    private float beforeHealth;
    private boolean attempted;
    private String shop="not_needed";

    TrialSupplyInputs(GameTestHelper helper,ServerPlayer player,BooleanSupplier beforeAdmission){
        h=helper;p=player;this.beforeAdmission=beforeAdmission;
    }

    private boolean ready(){
        return p.isAlive() && !p.isRemoved() && !p.isCreative() && !p.isSpectator()
                && p.server.isSameThread() && p.server.getPlayerList().getPlayer(p.getUUID())==p
                && p.serverLevel()==p.server.overworld() && !p.isChangingDimension()
                && p.serverLevel().getEntity(p.getUUID())==p && PowerPolicyServer.authorityHealthy(p.server)
                && beforeAdmission.getAsBoolean() && p.containerMenu==p.inventoryMenu
                && p.inventoryMenu.getCarried().isEmpty() && !p.isUsingItem();
    }
    String shop(){return shop;}

    // Called before any health cutoff or admission, even for an offhand drink.
    boolean settled(int elapsed){
        if(p.isUsingItem()){
            h.assertTrue(elapsed<=640,"Preparation use must finish inside the original bounded window");
            return false;
        }
        if(!using.isEmpty()){
            var after=p.getItemInHand(hand);
            boolean spent=p.getInventory().countItem(using.getItem())==beforeUnits-1 && (using.getCount()==1 ? !ItemStack.isSameItemSameComponents(after,using)
                    : ItemStack.isSameItemSameComponents(after,using)&&after.getCount()==using.getCount()-1);
            System.out.println("HG_ALPHA2_SHARED_MONARCH_USE actor="+p.getUUID()+" item="+using.getItem()
                    +" hand="+hand+" stack_change="+spent+" food="+beforeFood+"->"+p.getFoodData().getFoodLevel()
                    +" hp="+beforeHealth+"->"+p.getHealth());
            using=ItemStack.EMPTY;
        }
        if(selected>=0){
            p.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(selected));
            h.assertTrue(p.getInventory().selected==selected,"Restore the pilot's previous hotbar selection");
            selected=-1;
        }
        return true;
    }
    private int find(Predicate<ItemStack> accepts){
        if(accepts.test(p.getOffhandItem()))return 40;
        for(int slot=0;slot<36;slot++)if(accepts.test(p.getInventory().getItem(slot)))return slot;
        return -1;
    }
    private boolean injured(){
        return com.huntersandgates.monarch.MonarchTrialPreparationRules.injured(p.getHealth(),p.getMaxHealth());
    }
    boolean fieldDue(int elapsed,int sinceInput){
        return TrialSupplyRules.fieldInputDue(elapsed,sinceInput,injured(),p.getFoodData().getFoodLevel(),p.isUsingItem());
    }
    boolean hasInput(int food){
        return (food<18 && find(MonarchTrialSupplies::staple)>=0) || injured() && find(MonarchTrialSupplies::medicine)>=0;
    }
    void tryInput(int food){
        if(!ready() || food!=p.getFoodData().getFoodLevel() || food<0 || food>20)return;
        int slot=food<18 ? find(MonarchTrialSupplies::staple) : -1;
        if(slot<0 && injured())slot=find(MonarchTrialSupplies::medicine);
        if(slot<0 && food<18 && !attempted){
            // A failed, unavailable or declined quote is final for this stage.
            shop=tryPurchase(food);
            attempted=true;
            if(!ready() || p.getFoodData().getFoodLevel()!=food)return;
            slot=find(MonarchTrialSupplies::staple);
        }
        if(slot<0)return;
        hand=slot==40?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND;
        if(hand==InteractionHand.MAIN_HAND){
            var inv=p.getInventory();
            if(slot>=9){
                int free=inv.getFreeSlot();
                if(free<0 || free>=9)return;
                var source=p.inventoryMenu.getSlot(slot);
                var owned=inv.getItem(slot).copy();
                if(source.getItem()!=inv.getItem(slot)||!source.mayPickup(p)||!inv.getItem(free).isEmpty())return;
                // Player inventory slots 9..35 map directly to the native inventory menu.
                p.inventoryMenu.clicked(slot,free,ClickType.SWAP,p);
                p.inventoryMenu.broadcastChanges();
                h.assertTrue(inv.getItem(slot).isEmpty() && ItemStack.matches(owned,inv.getItem(free))
                        && p.inventoryMenu.getCarried().isEmpty(),"Only a whole owned stack enters an empty hotbar slot");
                slot=free;
            }
            selected=inv.selected;
            p.connection.handleSetCarriedItem(new ServerboundSetCarriedItemPacket(slot));
            if(inv.selected!=slot)return;
        }
        var stack=p.getItemInHand(hand);
        if(!ready() || food!=p.getFoodData().getFoodLevel()
                || !(injured() && MonarchTrialSupplies.medicine(stack)
                || p.getFoodData().getFoodLevel()<18 && MonarchTrialSupplies.staple(stack)))return;
        beforeFood=p.getFoodData().getFoodLevel();beforeHealth=p.getHealth();
        beforeUnits=p.getInventory().countItem(stack.getItem());
        using=stack.copy();
        p.gameMode.useItem(p,p.serverLevel(),stack,hand);
    }

    private String tryPurchase(int food){
        if(!FoodRuntime.enabled(p.server))return "food_shops_disabled";
        var saved=FoodRuntime.existingData(p.server);
        if(saved==null || saved.settings().hunger()==FoodSettings.Hunger.DISABLED)return "hunger_or_store_unavailable";
        if(!WorldCredits.available(p))return "wallet_unavailable";
        long wallet=WorldCredits.balance(p);
        int free=p.getInventory().getFreeSlot();
        if(!TrialSupplyRules.mayShop(food,find(MonarchTrialSupplies::staple)>=0,free>=0&&free<9,attempted,wallet))
            return wallet<=0?"no_public_funds":"stock_or_space_guard";
        var menu=FoodRuntime.openNearbyMenu(p).orElse(null);
        if(menu==null || menu.wallet()!=wallet)return "no_local_quote";
        TrialSupplyRules.Offer best=null;
        for(int index=0;index<menu.rows().size();index++){
            var row=menu.rows().get(index);
            var stack=NativeFoodCatalog.canonicalStack(row.item());
            if(!MonarchTrialSupplies.staple(stack)||p.getInventory().countItem(stack.getItem())!=0)continue;
            var offer=new TrialSupplyRules.Offer(index,row.price(),row.stock(),stack.get(DataComponents.FOOD).nutrition());
            if(offer.prefer(best,food,wallet))best=offer;
        }
        if(best==null)return "no_affordable_staple";
        var row=menu.rows().get(best.row());
        var economy=saved.economy();
        var quote=economy.quote(p.getUUID(),menu.business(),row.item(),1,false);
        // Recheck the same need that authorized the request. A full-health
        // buyer may still be below the field hunger requirement.
        if(!ready() || !TrialSupplyRules.mayShop(p.getFoodData().getFoodLevel(),
                find(MonarchTrialSupplies::staple)>=0,free>=0&&free<9,attempted,WorldCredits.balance(p))
                || !quote.available() || quote.cost()!=best.price() || quote.stock()!=best.stock()
                || p.getFoodData().getFoodLevel()!=food || p.getInventory().getFreeSlot()!=free
                || WorldCredits.balance(p)!=wallet)return "stale_or_unavailable";
        var before=snapshot(economy,menu.business(),row.item());
        FoodRuntime.purchase(p,menu.token(),best.row());
        var after=snapshot(economy,menu.business(),row.item());
        if(before.equals(after))return "native_purchase_declined";
        h.assertTrue(before.settled(after,best),"Exactly one serving, matching wallet debit, seller credit and stock reduction");
        return "paid:"+row.item()+":"+row.price();
    }
    private TrialSupplyRules.Snapshot snapshot(FoodEconomy book,String market,String item){
        var seller=book.business(market);
        return new TrialSupplyRules.Snapshot(WorldCredits.balance(p),seller.balance(),seller.stock().getOrDefault(item,0),
                p.getInventory().countItem(NativeFoodCatalog.canonicalStack(item).getItem()));
    }
}
