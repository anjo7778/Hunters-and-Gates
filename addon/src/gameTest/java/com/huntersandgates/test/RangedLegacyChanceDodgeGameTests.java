package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.RangedLegacyChanceDodge;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.procedures.SenseEffectProcedure;

/** Controlled original legacy procedure component ONLY, not an actual paid
 * actor/earned progression/adopted-client proof. Never changes world policy. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedLegacyChanceDodgeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void legacyWorldRetainsItsOriginalNativeChanceCancellationAndTeleport(GameTestHelper h){
        try(var fixture=TestHunters.opposing(h)){
            fixture.observeNativePresences();var player=fixture.player;PowerProfiles.assignForTest(player,PowerFamily.SANS);
            h.assertTrue(player.server.getPlayerList().getPlayer(player.getUUID())==player&&player.serverLevel().getEntity(player.getUUID())==player,
                    "Legacy policy preservation must use an actually registered native player, not fail only because its body is unregistered");
            h.assertTrue(PowerPolicyServer.healthy(player.server)&&PowerPolicyServer.sansRangedVersion(player.server)==0,"Original native component world remains unadopted");
            // Temporary native component state makes the ORIGINAL probability
            // certain. No random override, production save, learned skill,
            // native level, point, paid source or earned certificate is used.
            fixture.state().perception=2000;
            var enemy=EntityType.HUSK.create(h.getLevel());h.assertTrue(enemy!=null,"Original native damage-source type required");
            var event=new LivingIncomingDamageEvent(player,new DamageContainer(player.damageSources().mobAttack(enemy),2));
            var origin=player.position();double mana=fixture.state().MP;float health=player.getHealth();
            h.assertTrue(!RangedLegacyChanceDodge.retireNative(player)&&RangedLegacyChanceDodge.observedNativeRetirements(player)==0,"Unadopted/caller entry cannot retire the original native effect");
            SenseEffectProcedure.onEntityAttacked(event);
            h.assertTrue(event.isCanceled()&&Math.abs(player.position().distanceToSqr(origin)-1)<1e-8,"Original legacy native probability still cancels its event and moves exactly one native block");
            h.assertTrue(fixture.state().MP==mana&&player.getHealth()==health,"Original legacy procedure remains free and does not directly edit native HP");
        }
        h.succeed();
    }
}
