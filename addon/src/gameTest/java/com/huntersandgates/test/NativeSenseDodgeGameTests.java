package com.huntersandgates.test;

import com.huntersandgates.power.PowerCombat;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.procedures.SenseEffectProcedure;

/** Component-only supplied perception and incoming event for the original
 * donor handler. Neither control changes the original First Job journey or
 * claims naturally earned perception, survival, or native quest completion. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSenseDodgeGameTests {
    private static final List<Vec3> CARDINAL = List.of(
            new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1));
    private NativeSenseDodgeGameTests() {}

    @GameTest(template = "formation_arena", timeoutTicks = 40, batch = "native_sense_dodge_blocked")
    public static void nativeRareDodgeRejectsEveryBlockedDestinationWithoutChangingItsCancellation(GameTestHelper helper) {
        exercise(helper, true);
    }

    @GameTest(template = "formation_arena", timeoutTicks = 40, batch = "native_sense_dodge_clear")
    public static void nativeRareDodgeKeepsItsOriginalClearAirborneCardinalMovement(GameTestHelper helper) {
        exercise(helper, false);
    }

    private static void exercise(GameTestHelper helper, boolean blocked) {
        // All four possible native choices have the same geometry, so the
        // original direction draw remains random without making either control flaky.
        for (int x = 2; x <= 6; x++) for (int y = 2; y <= 6; y++) for (int z = 2; z <= 6; z++)
            helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        var center = new BlockPos(4, 4, 4);
        if (blocked) for (var direction : CARDINAL) for (int y = 0; y < 2; y++)
            helper.setBlock(center.offset((int) direction.x, y, (int) direction.z), Blocks.DEEPSLATE_BRICKS);

        try (var fixture = TestHunters.unawakened(helper)) {
            var player = fixture.player;
            var origin = Vec3.atBottomCenterOf(helper.absolutePos(center));
            player.setPos(origin);
            helper.getLevel().addNewPlayer(player);
            helper.assertTrue(helper.getLevel().getEntity(player.getUUID()) == player,
                    "The controlled event uses the actual native player body and listener");
            fixture.state().perception = 2000; // Component input: original chance succeeds without replacing either random draw.
            var nativeBefore = fixture.state().serializeNBT(player.registryAccess()).copy();
            float health = player.getHealth();
            double mana = HunterMana.current(player);
            helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(player.serverLevel(), player, player.getBoundingBox())
                            && !PowerCombat.hasLoadedBlockSupport(player.serverLevel(), player),
                    "The supplied component starts clear and airborne, without a support or gravity override");
            for (var direction : CARDINAL) helper.assertTrue(
                    PowerCombat.isLoadedAndUnobstructed(player.serverLevel(), player, player.getBoundingBox().move(direction)) != blocked,
                    "Every possible native cardinal destination has the intended actual geometry");

            var event = new LivingIncomingDamageEvent(player, new DamageContainer(player.damageSources().magic(), 1F));
            var feedback = fixture.observeNativeCastFeedback(() -> {
                SenseEffectProcedure.onEntityAttacked(event);
                return event.isCanceled();
            });
            helper.assertTrue(feedback.nativeReturned() && event.isCanceled() && !feedback.truncated()
                            && feedback.messages().stream().anyMatch(message -> message.contains("Rare Dodge!")),
                    "The original native handler retains its successful chance, cancellation and feedback");
            var movement = player.position().subtract(origin);
            helper.assertTrue(blocked ? movement.lengthSqr() == 0 : CARDINAL.contains(movement),
                    "Unsafe choices leave the original body in place; clear choices retain exactly one native cardinal block: " + movement);
            helper.assertTrue(PowerCombat.isLoadedAndUnobstructed(player.serverLevel(), player, player.getBoundingBox())
                            && !PowerCombat.hasLoadedBlockSupport(player.serverLevel(), player),
                    "Neither native writer embeds the body or requires ground beneath a valid dodge");
            helper.assertTrue(player.getHealth() == health && HunterMana.current(player) == mana
                            && fixture.state().serializeNBT(player.registryAccess()).equals(nativeBefore)
                            && !player.isNoGravity() && !player.noPhysics && !player.isInvulnerable()
                            && !player.getAbilities().instabuild && !player.getAbilities().invulnerable,
                    "Component observation preserves original native resources, stats, gravity, collision and survival flags");
        }
        helper.succeed();
    }
}
