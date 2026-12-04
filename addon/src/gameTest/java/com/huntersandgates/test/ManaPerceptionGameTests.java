package com.huntersandgates.test;

import com.huntersandgates.immersion.ManaPerceptionPolicy;
import com.huntersandgates.immersion.ManaPerceptionService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.init.SololevelingModEntities;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ManaPerceptionGameTests {
    @GameTest(template="empty",batch="huntersgates_manhwa_immersion",timeoutTicks=40)
    public static void nativeAwakeningAndRealVisibleBeastGateLocalSensing(GameTestHelper helper) {
        try(var normal=TestHunters.unawakened(helper);var awakened=TestHunters.awakened(helper)) {
            var observer=awakened.player;
            var goblin=SololevelingModEntities.GOBLIN_CLUB.get().create(helper.getLevel());
            var pig=EntityType.PIG.create(helper.getLevel());
            try {
                goblin.setPos(observer.getX()+2,observer.getY(),observer.getZ());
                pig.setPos(observer.getX(),observer.getY(),observer.getZ()+2);
                helper.assertTrue(!ManaPerceptionService.sense(normal.player).ok(),"An ordinary unawakened player cannot invoke mana sense");
                helper.assertTrue(ManaPerceptionService.inspect(observer,goblin)==ManaPerceptionPolicy.Signal.MAGICAL_BEAST,
                        "Visible classified native magical beast emits a broad signal");
                helper.assertTrue(ManaPerceptionService.inspect(observer,pig)==ManaPerceptionPolicy.Signal.NONE,
                        "Ordinary animal is not a mana-bearing magical beast");
                goblin.setPos(observer.getX()+25,observer.getY(),observer.getZ());
                helper.assertTrue(ManaPerceptionService.inspect(observer,goblin)==ManaPerceptionPolicy.Signal.NONE,
                        "Even a powerful observer cannot sense beyond the range cap");
                helper.assertTrue(ManaPerceptionService.sense(observer).ok()&&!ManaPerceptionService.sense(observer).ok(),
                        "A repeated sense request is bounded by native game time");
            } finally {goblin.discard();pig.discard();}
        }
        helper.succeed();
    }
}
