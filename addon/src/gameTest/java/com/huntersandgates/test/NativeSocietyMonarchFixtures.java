package com.huntersandgates.test;

import com.huntersandgates.society.NativeSocietyMonarchAccess;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import net.minecraft.gametest.framework.GameTestHelper;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.VesselClaimSavedData;

/**
 * Optional native fixture helper. The generic matrix supplies its existing earned-mastery
 * precondition; this helper must still complete actual candidate observation and acquire the
 * shared native claim. It never writes a Sovereign state or bypasses native claim limits.
 */
public final class NativeSocietyMonarchFixtures {
    private NativeSocietyMonarchFixtures() {}

    public static void qualify(GameTestHelper helper, HunterEntity hunter, String monarch) {
        com.huntersandgates.test.monarch.NativeSocietyMonarchQualificationFixture.qualify(hunter, monarch);
        helper.assertTrue(NativeSocietyMonarchAccess.identity(hunter).filter(monarch::equals).isPresent(),
                "Shared native fixture qualification commits the actual saved identity and claim");
    }

    /** Explicit positive-mechanics setup only. Opt the requested later job into
     * this disposable world while preserving every native candidate/career/claim
     * requirement. Restore settings before combat; never replace a reservation. */
    public static void qualifyWithExplicitNpcOptIn(GameTestHelper helper,HunterEntity hunter,String monarch){
        var server=hunter.getServer();var original=com.huntersandgates.policy.PowerPolicyServer.policy(server);
        String family=com.huntersandgates.monarch.MonarchRoster.byId(monarch).orElseThrow().npcFamilyId();
        var old=original.family(family);helper.assertTrue(!old.reservePlayer(),"Positive fixture must not replace a player reservation");
        var rules=new java.util.LinkedHashMap<>(original.families());
        rules.put(family,new com.huntersandgates.policy.PowerPolicy.FamilyRule(
                com.huntersandgates.policy.PowerPolicy.Availability.SHARED,old.rarity(),old.playerWeight(),old.npcWeight(),true,false,
                new com.huntersandgates.policy.PowerPolicy.MasteryRule(com.huntersandgates.policy.PowerPolicy.MasteryMode.UNRESTRICTED,com.huntersandgates.policy.PowerMastery.MASTER)));
        var temporary=new com.huntersandgates.policy.PowerPolicy(rules,original.playerPools(),original.npcPools(),original.npcMastery(),original.playerStart(),original.monarchs());
        try{
            com.huntersandgates.policy.PowerPolicyServer.update(server,com.huntersandgates.policy.PowerPolicyServer.revision(server),temporary);
            helper.assertTrue(com.huntersandgates.policy.PowerPolicyServer.policy(server).equals(temporary),"Explicit NPC job choice commits through the existing world owner");
            qualify(helper,hunter,monarch);
        }finally{
            com.huntersandgates.policy.PowerPolicyServer.update(server,com.huntersandgates.policy.PowerPolicyServer.revision(server),original);
            helper.assertTrue(com.huntersandgates.policy.PowerPolicyServer.policy(server).equals(original),"The original NPC job settings are restored exactly before combat");
        }
    }

    public static void release(HunterEntity hunter) {
        var server = hunter.getServer();
        if (server == null || !server.isSameThread()) return;
        var profile = HunterPresenceManager.profileFor(HunterSocietySavedData.get(server.overworld()), hunter);
        if (profile != null) VesselClaimSavedData.get(server.overworld()).release(profile.hunterId);
    }
}
