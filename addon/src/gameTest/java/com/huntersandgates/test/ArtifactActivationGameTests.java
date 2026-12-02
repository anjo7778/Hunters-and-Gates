package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ArtifactActivationGameTests {
    @GameTest(template="empty",batch="equipment_artifacts",timeoutTicks=60)
    public static void failedSlotPaymentCannotGrantFreeArtifactEffect(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            var pendant=new ItemStack(ArtifactContent.GUARDIAN_PENDANT.get());
            var access=new ArtifactActivation.Access(){
                public ItemStack read(){return pendant.copy();}
                public boolean replace(ItemStack before,ItemStack after){return false;}
            };
            var result=ArtifactActivation.activate(player,ArtifactActivation.Kind.GUARDIAN,access);
            helper.assertTrue(result==ArtifactActivation.Result.SLOT_CHANGED
                &&!player.hasEffect(MobEffects.ABSORPTION)&&pendant.getDamageValue()==0
                &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.GUARDIAN_PENDANT)==0,"Failed debit gives no effect and no phantom cooldown");
            if(!ModList.get().isLoaded("curios")){
                helper.assertTrue(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.GUARDIAN)==ArtifactActivation.Result.UNAVAILABLE
                    &&CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.REGENERATION)==ArtifactActivation.Result.UNAVAILABLE,
                    "Absent optional Curios fails closed without touching hand artifacts");
            }
        }
        helper.succeed();
    }
}
