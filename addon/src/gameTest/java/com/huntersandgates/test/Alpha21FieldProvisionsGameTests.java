package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchTrialPreparationRules;
import com.huntersandgates.monarch.MonarchTrialSupplies;
import com.huntersandgates.release.Alpha1Profile;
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

/** Controlled food and inventory only. Exercise the original native item use
 * and countdown without calling finishUsingItem, changing ticks or buying. */
@GameTestHolder("huntersgates")
public final class Alpha21FieldProvisionsGameTests {
    @GameTestGenerator
    public static Collection<TestFunction> food() {
        if (!Boolean.getBoolean(Alpha2ConfiguredMonarchAdmissionGameTests.PROPERTY)) return List.of();
        return List.of(test(17),test(18));
    }

    private static TestFunction test(int food) {
        String id = "alpha21_field_provisions_" + food;
        return new TestFunction(id, "huntersgates:" + id, "huntersgates:formation_arena", 150, 4,
                true, h -> run(h, food));
    }

    private static void run(GameTestHelper h, int food) {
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
