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
    @GameTest(template="empty",batch="huntersgates_alpha21_mana_field",timeoutTicks=40)
    public static void nearerInvisibleBodiesCannotMaskVisibleMana(GameTestHelper helper) {
        try(var awakened=TestHunters.awakened(helper)){
            var p=awakened.player;
            var level=helper.getLevel();
            var present=new java.util.ArrayList<net.minecraft.world.entity.LivingEntity>();
            try {
                var goblin=SololevelingModEntities.GOBLIN_CLUB.get().create(level);
                goblin.setPos(p.getX()+3,p.getY(),p.getZ());
                helper.assertTrue(level.addFreshEntity(goblin),"Native visible beast enters the level");
                present.add(goblin);
                for(int i=0;i<32;i++){
                    var hidden=SololevelingModEntities.GOBLIN_CLUB.get().create(level);
                    hidden.setPos(p.getX()-1-.3*(i%4),p.getY(),p.getZ()+.4*(i/4-3));
                    hidden.setInvisible(true);
                    helper.assertTrue(level.addFreshEntity(hidden),"Invisible control enters the level");
                    present.add(hidden);
                    helper.assertTrue(p.distanceToSqr(hidden)<p.distanceToSqr(goblin)
                            &&ManaPerceptionService.inspect(p,hidden)==ManaPerceptionPolicy.Signal.NONE,
                            "Each nearer living control is unreadable");
                }
                helper.assertTrue(ManaPerceptionService.inspect(p,goblin)==ManaPerceptionPolicy.Signal.MAGICAL_BEAST,
                        "Actual visible Goblin remains readable alone");
                var sensed=ManaPerceptionService.sense(p);
                System.out.println("HG_FIELD_SENSE hidden=32 readable=1 message="+sensed.message());
                helper.assertTrue(sensed.ok()&&sensed.message().contains("1 magical beast")
                                &&!sensed.message().contains(goblin.getStringUUID()),
                        "Only the original visible beast should register, observed "+sensed.message());
                helper.assertTrue(!ManaPerceptionService.sense(p).ok(),"Native recovery still applies");
            } finally {present.forEach(net.minecraft.world.entity.Entity::discard);}
        }
        helper.succeed();
    }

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
