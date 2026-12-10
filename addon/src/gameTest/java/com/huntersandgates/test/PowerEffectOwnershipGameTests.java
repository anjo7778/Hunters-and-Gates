package com.huntersandgates.test;

import com.google.gson.JsonPrimitive;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerRuntime;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Generic operation tests prove cleanup can remove only this runtime's potion contribution. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class PowerEffectOwnershipGameTests {
    private static final PowerCatalog.Step SLOW=new PowerCatalog.Step(PowerCatalog.Operator.DEBUFF,Map.of(
            "effect",new JsonPrimitive("minecraft:slowness"),"range",new JsonPrimitive(6),
            "amplifier",new JsonPrimitive(1),"duration_ticks",new JsonPrimitive(100)));

    @GameTest(template="empty",timeoutTicks=40)
    public static void cleanupRemovesAnUncontestedOwnedDebuff(GameTestHelper helper) {
        try(var fixture=player(helper)) {
            var target=helper.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4));
            target.setNoGravity(true);
            helper.assertTrue(PowerRuntime.activate(fixture.player,"owned_slow",SLOW)
                            &&target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Runtime owns a real applied potion");
            PowerRuntime.clear(fixture.player);
            helper.assertTrue(!target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Cancellation removes the owned potion immediately");
        }
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void cleanupPreservesStrongerExternalPotionWithoutRevivingOurHiddenEffect(GameTestHelper helper) {
        try(var fixture=player(helper)) {
            var target=helper.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4));
            target.setNoGravity(true);
            helper.assertTrue(PowerRuntime.activate(fixture.player,"owned_slow",SLOW),"Owned debuff begins");
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,10,3));
            PowerRuntime.clear(fixture.player);
            var replacement=target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            helper.assertTrue(replacement!=null&&replacement.getAmplifier()==3&&replacement.getDuration()==10,
                    "Removing our contribution preserves the external source's exact stronger potion");
            for(int tick=0;tick<12;tick++)target.tick();
            helper.assertTrue(!target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "The canceled lower effect cannot return from vanilla's hidden potion chain");
        }
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void cleanupPreservesLongerWeakerExternalPotionAndPreexistingSources(GameTestHelper helper) {
        try(var fixture=player(helper)) {
            var target=helper.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4));
            target.setNoGravity(true);
            helper.assertTrue(PowerRuntime.activate(fixture.player,"owned_slow",SLOW),"Owned debuff begins");
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,200,0));
            PowerRuntime.clear(fixture.player);
            var external=target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            helper.assertTrue(external!=null&&external.getAmplifier()==0&&external.getDuration()==200,
                    "Cleanup restores a weaker external contribution that vanilla had placed behind our effect");
            helper.assertTrue(!PowerRuntime.activate(fixture.player,"another_slow",SLOW)
                            &&target.getEffect(MobEffects.MOVEMENT_SLOWDOWN)==external,
                    "A new runtime debuff does not claim or overwrite an existing effect from another source");
        }
        helper.succeed();
    }

    private static TestHunters player(GameTestHelper helper) {
        var fixture=TestHunters.awakened(helper);
        var pos=helper.absolutePos(new BlockPos(3,2,2));
        fixture.player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        fixture.player.setNoGravity(true);
        helper.getLevel().addNewPlayer(fixture.player);
        com.huntersandgates.power.PowerProfiles.ensureAwakening(fixture.player);
        helper.assertTrue(!fixture.player.hasData(com.huntersandgates.power.PowerProfiles.FAMILY),
                "Generic owned-effect regression uses the actual native class without acquiring another family");
        return fixture;
    }
}
