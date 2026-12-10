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

    public static void release(HunterEntity hunter) {
        var server = hunter.getServer();
        if (server == null || !server.isSameThread()) return;
        var profile = HunterPresenceManager.profileFor(HunterSocietySavedData.get(server.overworld()), hunter);
        if (profile != null) VesselClaimSavedData.get(server.overworld()).release(profile.hunterId);
    }
}
