package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.RangedPlayerSessions;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real registered player: legacy worlds cannot be silently migrated. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedActorModeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_legacyworldcannotcreateactormigrationorpauseitsnativesanssession")
    public static void legacyWorldCannotCreateActorMigrationOrPauseItsNativeSansSession(GameTestHelper h){
        try(var f=TestHunters.opposing(h)){
            f.observeNativePresences();var p=f.player;p.setGameMode(GameType.SURVIVAL);
            GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());p.onUpdateAbilities();
            f.qualifyJobIdentity(h,"judgment");
            h.assertTrue(PowerPolicyServer.healthy(p.server)&&PowerPolicyServer.sansRangedVersion(p.server)==0,
                    "Original fresh native world starts in explicit legacy mode");
            var session=PowerCombat.castSession(p);var before=p.saveWithoutId(new CompoundTag());
            h.assertTrue(RangedPlayerSessions.ready(p).isEmpty()&&before.equals(p.saveWithoutId(new CompoundTag()))
                            &&PowerCombat.familyAdmissionOpen(p,PowerFamily.SANS)&&PowerCombat.isCurrentSession(p,session),
                    "A native readiness request cannot adopt, archive, mutate or pause a legacy actor");
        }
        h.succeed();
    }
}
