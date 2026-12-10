package com.huntersandgates.test;

import com.huntersandgates.families.sans.OsteoforgeNativeForms;
import com.huntersandgates.families.sans.OsteoforgeNativeSnapshot;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import java.util.HashSet;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A disposable fixture exercises ordinary native held-item changes, not Osteoforge grants or restoration. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OsteoforgeNativeSnapshotGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_osteoforgenativesnapshotgametests_f39605d543fc")
    public static void originalNativeHeldFormsExposeInitializedSkillsAndCodecSnapshots(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED);
        var player=f.player;
        try{
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
            var wrong=OsteoforgeNativeSnapshot.inspect(player,OsteoforgeNativeForms.Form.SPEAR);
            h.assertTrue(wrong.readout().isEmpty()&&wrong.reason().equals("held form mismatch"),
                    "Ordinary equipment cannot be read as an Osteoforge native form: "+wrong.reason());
            inspect(h,f,0,new HashSet<ResourceLocation>());
        }catch(RuntimeException|Error failure){close(f);throw failure;}
    }
    private static void inspect(GameTestHelper h,TestHunters f,int index,HashSet<ResourceLocation> innates){
        if(index==OsteoforgeNativeForms.Form.values().length){
            h.assertTrue(innates.size()==3,"The three original forms expose distinct native innate skills");
            close(f);h.succeed();return;
        }
        var form=OsteoforgeNativeForms.Form.values()[index];
        var player=f.player;
        var item=OsteoforgeNativeForms.resolve(form).orElseThrow();
        // Test fixture only. The production ability does not grant or equip items.
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));
        // A mock transport does not drive the normal connection-owned player
        // update. Run the actual player update rather than assigning skills
        // directly or calling the weapon's initializer ourselves.
        player.doTick();
        h.runAfterDelay(8,()->{
            try{
                var before=player.getMainHandItem().copy();
                var inspection=OsteoforgeNativeSnapshot.inspect(player,form);
                h.assertTrue(inspection.readout().isPresent(),
                        "Missing initialized original capability and codec snapshot for "+form.itemId()+": "+inspection.reason());
                var read=inspection.readout().orElseThrow();
                h.assertTrue(read.innate().getNamespace().equals("wom")&&read.comboCount()>0&&innates.add(read.innate()),
                        "Actual original WoM skill and nonempty combo must exist for "+form.itemId());
                h.assertTrue(ItemStack.matches(before,player.getMainHandItem()),"Read-only snapshot must preserve held equipment/components");
                var repeat=OsteoforgeNativeSnapshot.capture(player,form).orElseThrow();
                h.assertTrue(read.snapshot().equals(repeat.snapshot()),"Two reads in one native tick must preserve exactly the same state");
                byte[] copy=read.snapshot().payload();byte original=copy[0];copy[0]=(byte)(original+1);
                h.assertTrue(read.snapshot().payload()[0]==original,"Captured bytes must not alias a caller's copy");
                if(form==OsteoforgeNativeForms.Form.ECLIPSE)
                    h.assertTrue(read.passive().isPresent()&&!read.passiveKeys().isEmpty(),
                            "Moonless has actual initialized passive data; registry identity alone is insufficient");
                h.assertTrue(OsteoforgeNativeSnapshot.capture(player,form.next()).isEmpty(),
                        "A snapshot belongs only to the actual held original form");
                inspect(h,f,index+1,innates);
            }catch(RuntimeException|Error failure){close(f);throw failure;}
        });
    }
    private static void close(TestHunters f){PowerCombat.clear(f.player);f.close();}
}
