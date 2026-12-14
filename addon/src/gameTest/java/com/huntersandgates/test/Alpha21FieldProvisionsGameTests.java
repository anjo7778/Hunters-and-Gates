package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchTrialPreparationRules;
import com.huntersandgates.monarch.MonarchTrialSupplies;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.food.FoodRuntime;
import java.util.Collection;
import java.util.List;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Controlled provisions and a separate counter exchange. Stock and ingredients
 * are fixture inputs. Ordinary item use and the public ledger own settlement. */
@GameTestHolder("huntersgates")
public final class Alpha21FieldProvisionsGameTests {
    @GameTestGenerator
    public static Collection<TestFunction> food() {
        if (!Boolean.getBoolean(Alpha2ConfiguredMonarchAdmissionGameTests.PROPERTY)) return List.of();
        return List.of(test(17),test(18),new TestFunction("alpha21_field_restock",
                "huntersgates:alpha21_field_restock","huntersgates:food_site",150,4,true,
                Alpha21FieldProvisionsGameTests::restock));
    }

    private static TestFunction test(int food) {
        String id = "alpha21_field_provisions_" + food;
        return new TestFunction(id, "huntersgates:" + id, "huntersgates:formation_arena", 150, 4,
                true, h -> run(h, food));
    }

    private static TestHunters connected(GameTestHelper h) {
        h.assertTrue(Alpha1Profile.monarchsDevelopment() && Alpha1Profile.newMonarchsWorld(), "Alpha 2 fixture only");
        var f = TestHunters.awakened(h);
        h.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo test) {}
            @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { f.close(); }
            @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { f.close(); }
            @Override public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo next, GameTestRunner runner) { f.close(); }
        });
        f.observeNativePresences();
        var p = f.player;
        p.setGameMode(GameType.SURVIVAL);
        GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());
        p.onUpdateAbilities();
        f.enableNativeConnectionTicking();
        return f;
    }

    // Only the shop, raw ingredients and starting hunger are controlled.
    // The buyer must settle each sale through the ordinary public account.
    private static void restock(GameTestHelper h) {
        h.assertTrue(Alpha1Profile.monarchsDevelopment() && Alpha1Profile.newMonarchsWorld(), "Alpha 2 fixture only");
        var f = connected(h);
        var p = f.player;
        var inv = p.getInventory();
        var inputs = new TrialSupplyInputs(h,p,()->true);
        int selected = inv.selected;
        double gold = f.state().golds;
        boolean credits = WorldCredits.usesCredits(p);
        h.assertTrue(gold==0,"No prior Gold in this controlled buyer");
        h.assertTrue(p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty()
                && inv.countItem(Items.BREAD)==0 && inv.countItem(Items.BEEF)==0
                && WorldCredits.available(p) && WorldCredits.balance(p)==0, "Empty hands and no public funds");
        inv.setItem(selected,new ItemStack(Items.BEEF,5));
        p.getFoodData().setFoodLevel(17);
        int[] using = {0};
        long[] remaining = {-1};
        try {
            FoodCounterFixture.withVisitor(h, p, (counter, saved, shop) -> {
                p.teleportTo(counter.getX()+.5, counter.getY(), counter.getZ()-.5);
                f.acknowledgeNativeTeleports();
                var economy = saved.economy();
                long initial = economy.business(shop).balance();
                var held = p.getMainHandItem().copyWithCount(1);
                for(int i=1;i<=4;i++){
                    String notice=FoodRuntime.sellHeld(p);
                    h.assertTrue(WorldCredits.balance(p)==5L*i && economy.business(shop).balance()==initial-5L*i
                            && WorldCredits.usesCredits(p)==credits && f.state().golds==(credits?gold:5L*i)
                            && inv.countItem(Items.BEEF)==5-i && economy.business(shop).stock().getOrDefault("minecraft:beef",0)==i,
                            "Actual sale "+i+" failed: "+notice);
                }
                var menu = FoodRuntime.openNearbyMenu(p).orElseThrow();
                var price = menu.rows().stream().filter(x->x.item().equals("minecraft:bread")).findFirst().orElseThrow().price();
                h.assertTrue(menu.business().equals(shop) && menu.wallet()==20 && price>0 && price<=16
                        && ItemStack.matches(held,p.getMainHandItem()) && inputs.fieldDue(0,100)
                        && !MonarchTrialPreparationRules.injured(p.getHealth(),p.getMaxHealth()), "Healthy buyer with an earned quote");
                inputs.tryInput(17);
                remaining[0]=20-price;
                h.assertTrue(inputs.shop().equals("paid:minecraft:bread:"+price) && economy.business(shop).balance()==initial-20+price
                        && economy.business(shop).stock().get("minecraft:bread")==2 && WorldCredits.balance(p)==remaining[0]
                        && inv.countItem(Items.BREAD)==1 && p.getUseItem().is(Items.BREAD)
                        && p.getFoodData().getFoodLevel()==17, "Expected one paid loaf before use, got "+inputs.shop());
                inputs.tryInput(17);
                h.assertTrue(WorldCredits.balance(p)==remaining[0] && economy.business(shop).stock().get("minecraft:bread")==2,
                        "No second sale during native use");
            });
        } catch(Exception failure) {
            throw new IllegalStateException("Physical shop exercise failed",failure);
        }
        int start=p.tickCount;
        h.onEachTick(()->{
            f.acknowledgeNativeTeleports();
            f.acknowledgeNativeKeepAlives();
            int elapsed=p.tickCount-start;
            h.assertTrue(f.ownsNativeConnectionTicking() && p.isAlive() && !p.isCreative()
                    && WorldCredits.available(p) && WorldCredits.usesCredits(p)==credits
                    && WorldCredits.balance(p)==remaining[0] && f.state().golds==(credits?gold:remaining[0]),
                    "Same native wallet throughout use. Credits="+credits+" expected="+remaining[0]
                            +" wallet="+WorldCredits.balance(p)+" gold="+f.state().golds+" elapsed="+elapsed);
            if(!inputs.settled(elapsed)){
                h.assertTrue(p.getUseItem().is(Items.BREAD), "Only the purchased loaf");
                using[0]++;
                return;
            }
            if(elapsed<50)return;
            h.assertTrue(using[0]>=30 && using[0]<=40 && p.getFoodData().getFoodLevel()==20
                    && inv.countItem(Items.BREAD)==0 && inv.selected==selected && p.getMainHandItem().is(Items.BEEF)
                    && inv.countItem(Items.BEEF)==1 && p.inventoryMenu.getCarried().isEmpty()
                    && !inputs.fieldDue(elapsed,100), "Paid loaf consumed and original hand restored");
            System.out.println("HG_RESTOCK owner="+p.getUUID()+" sales=4 earned=20 "+inputs.shop()
                    +" wallet="+remaining[0]+" ticks="+using[0]+" food=20 restored=true"
                    +" credits="+credits+" gold="+f.state().golds);
            f.close();
            h.succeed();
        });
    }

    private static void run(GameTestHelper h, int food) {
        var f = connected(h);
        var p = f.player;
        var inv = p.getInventory();
        int selected = inv.selected;
        int bread = (selected+1)%9, medicine = (selected+2)%9;
        var held = p.getMainHandItem().copy();
        h.assertTrue(inv.getItem(bread).isEmpty() && inv.getItem(medicine).isEmpty()
                && p.getOffhandItem().isEmpty() && inv.countItem(Items.BREAD)==0, "Fresh comparison inventory");
        var potion = PotionContents.createItemStack(Items.POTION,Potions.HEALING);
        inv.setItem(bread,new ItemStack(Items.BREAD,2));
        inv.setItem(medicine,potion.copy());
        p.getFoodData().setFoodLevel(food);
        h.assertTrue(MonarchTrialSupplies.staple(inv.getItem(bread)) && MonarchTrialSupplies.medicine(potion),
                "Original supplies are both recognized");
        var inputs = new TrialSupplyInputs(h,p,()->true);
        int start = p.tickCount;
        int[] using = {0};
        h.onEachTick(() -> {
            f.acknowledgeNativeTeleports();
            f.acknowledgeNativeKeepAlives();
            int elapsed = p.tickCount-start;
            if (elapsed < 8) return;
            h.assertTrue(f.ownsNativeConnectionTicking() && !p.isCreative() && p.isAlive()
                    && !MonarchTrialPreparationRules.injured(p.getHealth(),p.getMaxHealth())
                    && ItemStack.matches(inv.getItem(medicine),potion), "Healthy player retains the original medicine");
            if (elapsed == 8) {
                h.assertTrue(p.getFoodData().getFoodLevel()==food && !p.isUsingItem(), "Exact starting hunger");
                h.assertTrue(inputs.fieldDue(elapsed,100)==(food<18), "Hunger alone needs an available staple");
                if (inputs.fieldDue(elapsed,100)) inputs.tryInput(food);
                h.assertTrue(p.isUsingItem()==(food<18) && inv.countItem(Items.BREAD)==2, "No instant refill");
            }
            if (!inputs.settled(elapsed)) {
                h.assertTrue(p.getUseItem().is(Items.BREAD) && !inputs.fieldDue(elapsed,100), "One active food use");
                using[0]++;
                return;
            }
            if (elapsed < 50) return;
            h.assertTrue((food<18 ? using[0]>=30 : using[0]==0) && inv.countItem(Items.BREAD)==(food<18?1:2)
                    && p.getFoodData().getFoodLevel()==(food<18?20:18) && inv.selected==selected
                    && ItemStack.matches(p.getMainHandItem(),held) && p.inventoryMenu.getCarried().isEmpty()
                    && inputs.shop().equals("not_needed") && !inputs.fieldDue(elapsed,100),
                    "Native consumption, original hand, no shop, no second serving");
            System.out.println("HG_FIELD_FOOD owner="+p.getUUID()+" initial="+food+" final="+p.getFoodData().getFoodLevel()
                    +" bread="+inv.countItem(Items.BREAD)+" ticks="+using[0]+" medicine=1 restored=true");
            f.close();
            h.succeed();
        });
    }
}
