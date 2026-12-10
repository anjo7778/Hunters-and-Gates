package com.huntersandgates.test;

import com.huntersandgates.monarch.*;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;

/** Explicit earned-identity fixtures exercise privacy, not autonomous Authority progression. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchDisclosureGameTests {
    @GameTest(template="empty",batch="huntersgates_monarch_disclosure_names",timeoutTicks=40)
    public static void loadedLegacyMonarchNameplateIsScrubbedBeforePublicTracking(GameTestHelper helper){
        var hunter=(net.solocraft.entity.HunterEntity)net.solocraft.init.SololevelingModEntities.HUNTER.get().create(helper.getLevel());
        helper.assertTrue(hunter!=null,"Native Hunter exists");
        hunter.setPos(helper.absolutePos(new net.minecraft.core.BlockPos(2,2,2)).getCenter());
        hunter.setCustomName(net.minecraft.network.chat.Component.literal("[S] Legacy Hunter • Monarch Lv. 42 • [Example]"));
        hunter.getPersistentData().putString(com.nexshey.huntersociety.presence.HunterPresenceManager.TAG_DISPLAY_NAME,
                "[S] Legacy Hunter • Monarch Lv. 42 • [Example]");
        NativeSocietyPresentationBridge.hideUnverifiedMonarchLabel(hunter);
        helper.assertTrue(hunter.getCustomName().getString().equals("[S] Legacy Hunter • [Example]"),"Privacy projection itself preserves the ordinary name, rank and guild");
        hunter.setCustomName(net.minecraft.network.chat.Component.literal("[S] Legacy Hunter • Monarch Lv. 42 • [Example]"));
        hunter.getPersistentData().putString(com.nexshey.huntersociety.presence.HunterPresenceManager.TAG_DISPLAY_NAME,
                "[S] Legacy Hunter • Monarch Lv. 42 • [Example]");
        helper.getLevel().addFreshEntity(hunter);
        try{
            helper.assertTrue(hunter.getCustomName()==null||!hunter.getCustomName().getString().contains("Monarch"),"Actual native appearance and join never publish the saved secret title");
            helper.assertTrue(!hunter.getPersistentData().getString(com.nexshey.huntersociety.presence.HunterPresenceManager.TAG_DISPLAY_NAME).contains("Monarch"),"Saved display cache cannot restore the stale secret");
            helper.assertTrue(MonarchDisclosure.identity(hunter).isEmpty(),"A copied label never grants identity or disclosure");
        }finally{hunter.discard();}
        helper.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_monarch_disclosure",timeoutTicks=80)
    public static void everyNpcMonarchCanChooseDisclosureWithoutChangingItsEarnedPower(GameTestHelper helper){
        var server=helper.getLevel().getServer();
        var policy=com.huntersandgates.policy.PowerPolicyServer.policy(server);
        try{
        var families=new java.util.LinkedHashMap<>(policy.families());
        for(var definition:MonarchRoster.definitions()){
            var rule=families.get(definition.npcFamilyId());
            families.put(definition.npcFamilyId(),new com.huntersandgates.policy.PowerPolicy.FamilyRule(
                    com.huntersandgates.policy.PowerPolicy.Availability.SHARED,rule.rarity(),rule.playerWeight(),rule.npcWeight(),true,false,
                    new com.huntersandgates.policy.PowerPolicy.MasteryRule(com.huntersandgates.policy.PowerPolicy.MasteryMode.UNRESTRICTED,
                        com.huntersandgates.policy.PowerMastery.TRANSCENDENT)));
        }
        // Explicit test-only NPC availability prerequisites; production world permissions are unchanged.
        com.huntersandgates.policy.PowerPolicyServer.update(server,com.huntersandgates.policy.PowerPolicyServer.revision(server),
                new com.huntersandgates.policy.PowerPolicy(families,policy.playerPools(),policy.npcPools(),policy.npcMastery(),policy.playerStart(),
                        new MonarchRules(MonarchRules.Mode.LIVING_WORLD,false,1_000_000)));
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
                var profile=(com.nexshey.huntersociety.data.SocietyHunterProfile)fixture.profile;
                int ambition=profile.ambition,discipline=profile.discipline;
                float health=fixture.hunter.getHealth();
                try{
                    profile.ambition=90;profile.discipline=10;fixture.hunter.setTarget(fixture.target);
                    fixture.hunter.setHealth(fixture.hunter.getMaxHealth()*.4f);
                    NativeSocietyMonarchAccess.considerDisclosure(fixture.hunter);
                    helper.assertTrue(!MonarchDisclosure.displayed(server,owner,definition.id()),"A manual conceal choice overrides autonomous display");
                    MonarchDisclosure.choose(fixture.hunter,false,false);
                    NativeSocietyMonarchAccess.considerDisclosure(fixture.hunter);
                    helper.assertTrue(MonarchDisclosure.displayed(server,owner,definition.id()),"An ambitious NPC can voluntarily reveal under an actual hostile threat");
                    fixture.hunter.setHealth(fixture.hunter.getMaxHealth());NativeSocietyMonarchAccess.considerDisclosure(fixture.hunter);
                    helper.assertTrue(!MonarchDisclosure.displayed(server,owner,definition.id()),"An autonomous NPC can suppress display again after the immediate pressure ends");
                }finally{profile.ambition=ambition;profile.discipline=discipline;fixture.hunter.setHealth(health);}
                NativeSocietyMonarchFixtures.release(fixture.hunter);
            }
        }
        }finally{com.huntersandgates.policy.PowerPolicyServer.update(server,com.huntersandgates.policy.PowerPolicyServer.revision(server),policy);}
        helper.succeed();
    }
}
