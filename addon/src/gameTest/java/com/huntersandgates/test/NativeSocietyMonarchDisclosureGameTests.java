package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

/** Explicit earned-identity fixtures exercise privacy, not autonomous Authority progression. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchDisclosureGameTests {
    @GameTest(template="empty",batch="huntersgates_monarch_disclosure",timeoutTicks=80)
    public static void everyNpcMonarchCanChooseDisclosureWithoutChangingItsEarnedPower(GameTestHelper helper){
        for(var definition:MonarchRoster.definitions()){
            try(var fixture=new ManagedFamilyFixture(helper,PowerFamily.fromId(definition.npcFamilyId()).orElseThrow());
                    var witness=TestHunters.awakened(helper);var newcomer=TestHunters.awakened(helper)){
                NativeSocietyMonarchFixtures.qualify(helper,fixture.hunter,definition.id());
                witness.player.teleportTo(fixture.hunter.getX()+2,fixture.hunter.getY(),fixture.hunter.getZ());
                newcomer.player.teleportTo(fixture.hunter.getX()+100,fixture.hunter.getY(),fixture.hunter.getZ());
                var owner=MonarchDisclosure.holder(fixture.hunter);
                var nativePower=NativePowerStorage.state(fixture.hunter).orElseThrow();
                helper.assertTrue(!MonarchDisclosure.displayed(fixture.hunter.getServer(),owner,definition.id()),"NPC awakening defaults to concealed: "+definition.id());
                helper.assertTrue(MonarchDisclosure.inspect(witness.player,fixture.hunter).equals(MonarchDisclosure.UNDISCLOSED),"Candidacy and research stay private");
                helper.assertTrue(!NativeSocietyPresentationBridge.publicProgressionLabel(fixture.hunter.getServer(),owner.id()).contains("Monarch"),"Association lookup never receives a hidden Monarch label");
                helper.assertTrue(MonarchDisclosure.choose(fixture.hunter,true,true).isEmpty(),"Actual NPC holder may reveal");
                helper.assertTrue(MonarchDisclosure.inspect(witness.player,fixture.hunter).contains(definition.name()),"A local witness recognizes the correct NPC identity");
                helper.assertTrue(!NativeSocietyPresentationBridge.publicProgressionLabel(fixture.hunter.getServer(),owner.id()).contains("Monarch"),"Public display elsewhere does not notify remote Association records");
                helper.assertTrue(MonarchDisclosure.choose(fixture.hunter,false,true).isEmpty(),"Actual NPC holder may conceal again");
                helper.assertTrue(MonarchDisclosure.inspect(witness.player,fixture.hunter).contains("previously witnessed"),"Witness retains recognition after hiding");
                newcomer.player.teleportTo(fixture.hunter.getX()+3,fixture.hunter.getY(),fixture.hunter.getZ());
                helper.assertTrue(MonarchDisclosure.inspect(newcomer.player,fixture.hunter).equals(MonarchDisclosure.UNDISCLOSED),"Concealed NPC is unknown to a new observer");
                helper.assertTrue(NativePowerStorage.state(fixture.hunter).orElseThrow().equals(nativePower)
                        &&MonarchNativeAccess.identity(fixture.hunter).filter(definition.id()::equals).isPresent(),"Privacy never mutates powers, resources or real native identity");
                NativeSocietyMonarchFixtures.release(fixture.hunter);
            }
        }
        helper.succeed();
    }
}
