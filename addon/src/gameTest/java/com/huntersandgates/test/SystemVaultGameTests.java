package com.huntersandgates.test;

import com.huntersandgates.endgame.PrivateSystemVault;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SystemVaultGameTests {
    @GameTest(template="empty",batch="private_system_vault",timeoutTicks=80)
    public static void nativeSystemVaultTransfersExactItemsAndPreservesExpansion(GameTestHelper helper){
        try(var first=TestHunters.awakened(helper);var second=TestHunters.awakened(helper)){
            var owner=first.player;var stranger=second.player;
            first.state().Player=false;
            helper.assertTrue(!PrivateSystemVault.open(owner)&&!owner.hasData(PrivateSystemVault.DATA),
                "Locked native System cannot create a vault");
            first.state().Player=true;first.state().Level=20;
            owner.getInventory().setItem(0,new ItemStack(Items.DIAMOND,7));
            helper.assertTrue(PrivateSystemVault.open(owner)&&owner.containerMenu instanceof ChestMenu,
                "Native generic inventory menu opens for the actual System player");
            var menu=(ChestMenu)owner.containerMenu;
            helper.assertTrue(menu.slots.size()==27+36&&menu.getSlot(0).getItem().isEmpty(),
                "Initial real vault has 27 empty storage slots");
            // Invoke the existing native shift-click transfer, not a custom grant.
            helper.assertTrue(!menu.quickMoveStack(owner,menu.slots.size()-9).isEmpty()
                    &&owner.getInventory().getItem(0).isEmpty()
                    &&ItemStack.matches(menu.getSlot(0).getItem(),new ItemStack(Items.DIAMOND,7)),
                "Actual native inventory debit and exact vault stack");
            owner.closeContainer();
            var saved=owner.getData(PrivateSystemVault.DATA).copy();
            helper.assertTrue(saved.getInt("size")==27&&saved.getList("items",Tag.TAG_COMPOUND).size()==1,
                "Actual player attachment contains one exact original stack");
            first.state().Level=100;
            helper.assertTrue(PrivateSystemVault.open(owner)&&owner.containerMenu.slots.size()==54+36
                    &&ItemStack.matches(owner.containerMenu.getSlot(0).getItem(),new ItemStack(Items.DIAMOND,7)),
                "Earned native level expands the existing vault without recreating the stored items");
            owner.closeContainer();first.state().Level=20;
            helper.assertTrue(PrivateSystemVault.open(owner)&&owner.containerMenu.slots.size()==54+36,
                "Previously unlocked capacity does not shrink");
            second.state().Player=true;
            helper.assertTrue(PrivateSystemVault.open(stranger)&&stranger.containerMenu.getSlot(0).getItem().isEmpty(),
                "A separate System player sees only their own empty vault");
            stranger.closeContainer();
            var expanded=(ChestMenu)owner.containerMenu;
            helper.assertTrue(!expanded.quickMoveStack(owner,0).isEmpty()&&expanded.getSlot(0).getItem().isEmpty()
                    &&owner.getInventory().items.stream().filter(s->s.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum()==7,
                "Actual native withdrawal returns exactly seven diamonds, with no duplicate");
            owner.closeContainer();
            var current=owner.getData(PrivateSystemVault.DATA).copy();
            helper.assertTrue(current.getInt("size")==54&&current.getList("items",Tag.TAG_COMPOUND).isEmpty(),
                "Withdrawal persists an empty expanded vault");
            var corrupted=saved.copy();
            var rows=corrupted.getList("items",Tag.TAG_COMPOUND);rows.add(rows.getCompound(0).copy());
            owner.setData(PrivateSystemVault.DATA,corrupted);
            helper.assertTrue(!PrivateSystemVault.open(owner)&&owner.getData(PrivateSystemVault.DATA).equals(corrupted),
                "Corrupted duplicate slot data is denied and preserved");
        }
        helper.succeed();
    }
}
