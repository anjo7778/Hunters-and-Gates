package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.PowerCombat;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;

/** Native negative controls only. No synthetic Job/Authority completion is
 * accepted as earned positive-source or campaign evidence. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedManifestationNativeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_manifestation_prejobandforgedsourcecannotcontribute")
    public static void preJobAndForgedSourceCannotContribute(GameTestHelper h){
        try(var fixture=TestHunters.unawakened(h)){
            fixture.observeNativePresences();h.assertTrue(HunterClassRegistry.assign(fixture.player,HunterClassRegistry.FIGHTER),"Original ordinary native class fixture");
            var player=fixture.player;var original=PowerCatalog.get().abilities().get(RangedManifestationRules.ROOT);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.getAbilities().instabuild=false;player.getAbilities().invulnerable=false;
            double before=HunterMana.current(player);var session=PowerCombat.castSession(player);
            h.assertTrue(!RangedJobTrial.completedNativeJob(player)&&!RangedManifestationEligibility.available(player,original),
                    "A native ordinary class without completed Judgment Job cannot use Low Manifestation");
            var forged=new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                    original.cost(),original.cooldown(),original.tier(),List.of(RangedExecutionDefinitions.MANIFESTATION),original.requiredMastery());
            h.assertTrue(!PowerEngine.execute(player,forged),"Caller-supplied private shape cannot manufacture a native paid root");
            var body=new RangedManifestationController(RangedManifestationRegistration.TYPE.get(),h.getLevel());body.setPos(player.position());
            h.assertTrue(h.getLevel().addFreshEntity(body),"Original unbound native body joins only as a negative fixture");
            body.tick();
            h.assertTrue(body.isRemoved()&&!body.fundedActive()&&RangedManifestationController.observe(player).isEmpty(),
                    "An unbound or reconstructed body has no native funding and immediately retires");
            h.assertTrue(PowerCombat.manifestationBoost(player,100).isEmpty()&&!RangedManifestationController.dismiss(player),
                    "Neither a forged body nor a caller amount grants another actor a bonus or source");
            h.assertTrue(HunterMana.current(player)==before&&PowerCombat.isCurrentSession(player,session),
                    "Rejected preparation/body creates no native debit, regeneration or session reset");
        }
        h.succeed();
    }
}
