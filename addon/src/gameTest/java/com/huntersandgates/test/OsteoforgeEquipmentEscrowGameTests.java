package com.huntersandgates.test;

import com.huntersandgates.families.sans.OsteoforgeEquipmentEscrow;
import com.huntersandgates.families.sans.OsteoforgeNativeForms;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.*;
import static com.huntersandgates.families.sans.OsteoforgeEquipmentEscrow.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OsteoforgeEquipmentEscrowGameTests {
    // Recovery fixtures are deliberately persisted-journal simulations, not
    // evidence of a paid weapon cast or a crash/relogin.
    private static ItemStack original(){
        var stack=new ItemStack(Items.DIAMOND_SWORD);
        stack.setDamageValue(73);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("Original equipped blade"));
        var data=new CompoundTag();data.putString("fixture_component","retain_exactly");
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        return stack;
    }
    private static ItemStack temporary(ServerPlayer p,UUID source){
        var stack=new ItemStack(OsteoforgeNativeForms.resolve(OsteoforgeNativeForms.Form.SPEAR).orElseThrow());
        var data=new CompoundTag();var mark=new CompoundTag();
        mark.putUUID("owner",p.getUUID());mark.putUUID("source",source);
        data.put(MARKER,mark);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        return stack;
    }
    private static CompoundTag journal(ServerPlayer p,UUID source,int home,int returning,String phase,ItemStack original){
        var data=new CompoundTag();data.putInt("schema",1);data.putUUID("owner",p.getUUID());data.putUUID("source",source);
        data.putInt("original_slot",home);data.putInt("return_slot",returning);data.putString("phase",phase);
        data.put("original",original.saveOptional(p.registryAccess()));return data;
    }
    private static int copies(ServerPlayer player,ItemStack item){
        int count=0;var inv=player.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(ItemStack.matches(inv.getItem(i),item))count++;
        return count;
    }
    private static int markedCopies(ServerPlayer player){
        int count=0;var inv=player.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(marked(inv.getItem(i)))count++;
        return count;
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_osteoforgeequipmentescrowgametests_149b379f2999")
    public static void exactNativeItemRecoveryAndMarkedTransferGuards(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var p=f.player;var inv=p.getInventory();UUID source=UUID.randomUUID();
            try{
                inv.clearContent();
                var old=original();var projected=temporary(p,source);
                p.setData(STATE,journal(p,source,0,-1,"HELD",old));
                inv.setItem(0,projected);inv.setItem(10,projected.copy());inv.setItem(40,projected.copy());
                h.assertTrue(p.inventoryMenu.getSlot(36).getItem()==inv.getItem(0),"Fixture must exercise the actual native hotbar menu");
                p.inventoryMenu.clicked(36,0,ClickType.PICKUP,p);
                h.assertTrue(p.inventoryMenu.getCarried().isEmpty()&&marked(inv.getItem(0)),"Native pickup cannot move a marked weapon");
                p.inventoryMenu.clicked(37,0,ClickType.SWAP,p);
                h.assertTrue(inv.getItem(1).isEmpty()&&marked(inv.getItem(0)),"Native hotbar swap cannot relocate the marker");
                var drop=new ItemEntity(h.getLevel(),p.getX(),p.getY()+1,p.getZ(),projected.copy());
                h.assertTrue(!h.getLevel().addFreshEntity(drop),"A marked temporary weapon must not become a dropped entity");
                drop.discard();
                h.assertTrue(recover(p)==Recovery.RETURNED&&ItemStack.matches(old,inv.getItem(0)),
                        "Restore the exact native stack including all components");
                h.assertTrue(!p.hasData(STATE)&&copies(p,old)==1&&markedCopies(p)==0,
                        "Only the original is returned; all marked duplicates are retired");
                h.assertTrue(recover(p)==Recovery.NONE&&copies(p,old)==1,"Repeated recovery cannot create another original");
            }finally{p.removeData(STATE);inv.clearContent();PowerCombat.clear(p);}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_osteoforgeequipmentescrowgametests_758e38b8e994")
    public static void fullInventoryRetainsEscrowAndDoesNotEraseIdenticalRealEquipment(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var p=f.player;var inv=p.getInventory();UUID source=UUID.randomUUID();
            try{
                inv.clearContent();
                for(int slot=0;slot<36;slot++)inv.setItem(slot,new ItemStack(Items.COBBLESTONE,64));
                var old=original();inv.setItem(0,old.copy()); // distinct, identical ordinary equipment
                var owed=journal(p,source,0,-1,"HELD",old);
                p.setData(STATE,owed.copy());
                h.assertTrue(recover(p)==Recovery.WAIT_FOR_SPACE&&p.getData(STATE).equals(owed)&&copies(p,old)==1,
                        "A full inventory retains the displaced stack; an identical real item is not a completion witness");
                inv.setItem(14,ItemStack.EMPTY);
                h.assertTrue(recover(p)==Recovery.RETURNED&&copies(p,old)==2&&ItemStack.matches(inv.getItem(14),old)
                                &&ItemStack.matches(inv.getItem(0),old)&&!p.hasData(STATE),
                        "The first available ordinary slot receives exactly the separately owed original");
                h.assertTrue(recover(p)==Recovery.NONE&&copies(p,old)==2,"No repeated return after journal completion");
            }finally{p.removeData(STATE);inv.clearContent();PowerCombat.clear(p);}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_osteoforgeequipmentescrowgametests_1de9d90fcb7d")
    public static void interruptedJournalRecognizesCompletedWritesAndPreservesUnknownData(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var p=f.player;var inv=p.getInventory();UUID source=UUID.randomUUID();
            try{
                inv.clearContent();var old=original();inv.setItem(2,old.copy());
                p.setData(STATE,journal(p,source,2,-1,"PREPARED",old));
                h.assertTrue(recover(p)==Recovery.RETURNED&&copies(p,old)==1,"A preparation without substitution does not duplicate the still-held original");
                inv.setItem(2,ItemStack.EMPTY);inv.setItem(15,old.copy());
                p.setData(STATE,journal(p,source,2,15,"RETURNING",old));
                h.assertTrue(recover(p)==Recovery.RETURNED&&copies(p,old)==1&&!p.hasData(STATE),
                        "An already journaled completed return is not repeated");
                inv.clearContent();
                var unknown=journal(p,source,2,-1,"HELD",old);unknown.putInt("schema",99);
                p.setData(STATE,unknown.copy());
                h.assertTrue(recover(p)==Recovery.QUARANTINED&&p.getData(STATE).equals(unknown)&&copies(p,old)==0,
                        "Unknown version is preserved and cannot mint an item");
                var wrong=journal(p,source,2,-1,"HELD",old);wrong.putUUID("owner",UUID.randomUUID());
                p.setData(STATE,wrong.copy());
                h.assertTrue(recover(p)==Recovery.QUARANTINED&&p.getData(STATE).equals(wrong)&&copies(p,old)==0,
                        "Foreign escrow data cannot grant equipment");
                var broken=journal(p,source,2,-1,"HELD",old);
                var badItem=new CompoundTag();badItem.putString("invalid","unparseable");
                broken.put("original",badItem);p.setData(STATE,broken.copy());
                h.assertTrue(recover(p)==Recovery.QUARANTINED&&p.getData(STATE).equals(broken),
                        "Unparseable original item data is retained, not silently treated as empty");
            }finally{p.removeData(STATE);inv.clearContent();PowerCombat.clear(p);}
        }
        h.succeed();
    }
}
