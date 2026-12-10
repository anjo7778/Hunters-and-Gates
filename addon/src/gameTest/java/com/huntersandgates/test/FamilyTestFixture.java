package com.huntersandgates.test;

import com.huntersandgates.policy.PowerMastery;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.network.SololevelingModVariables;

/** Public test-only boundary for independently packaged mechanic GameTests.
 * Retains the existing survival player/SLR capability/transport owner. Preparation
 * is fixture setup; normal casts still use the actual native registry and costs.
 * Positive formation fixtures use an actual guarded Soul Warden selection and
 * native world claim, with explicitly synthetic quest history. Beginner fixtures
 * remain ordinary native Fighters and cannot cast the later job's techniques.
 * The owned native job/claim/capability scope is restored even after test failure.
 */
public final class FamilyTestFixture implements AutoCloseable {
    private final TestHunters fixture;
    public final ServerPlayer player;
    private FamilyTestFixture(TestHunters fixture){this.fixture=fixture;this.player=fixture.player;}
    public static FamilyTestFixture awakened(GameTestHelper helper){return new FamilyTestFixture(TestHunters.awakened(helper));}
    /** Unique-name native Survival login fixture; call observeNativePresences and wait real startup grace before casts. */
    public static FamilyTestFixture opposing(GameTestHelper helper){return new FamilyTestFixture(TestHunters.opposing(helper));}
    public static FamilyTestFixture unawakened(GameTestHelper helper){return new FamilyTestFixture(TestHunters.unawakened(helper));}
    public static FamilyTestFixture formationArena(GameTestHelper helper,PowerMastery mastery){return new FamilyTestFixture(FormationGameTests.prepare(helper,mastery));}
    public static LivingEntity enemy(GameTestHelper helper){return FormationGameTests.enemy(helper);}
    public SololevelingModVariables.PlayerVariables state(){return fixture.state();}
    /** Actual guarded selector/claim with test-only quest history; scope restores on close or failure. */
    public void qualifyNativeJob(GameTestHelper helper,String signature){fixture.qualifyJob(helper,signature);}
    /** Native player Shadow qualification never authorizes its NPC-only addon signatures. */
    public void qualifyNativeJobIdentity(GameTestHelper helper,String identity){fixture.qualifyJobIdentity(helper,identity);}
    /** Historical empty research checkpoint for an already genuinely selected disposable native job; never an acquisition claim. */
    public void loadEmptyArchivedJobResearch(GameTestHelper helper){fixture.loadEmptyArchivedJobResearch(helper);}
    public void observeNativePresences(){fixture.observeNativePresences();}
    public void acknowledgeNativeTeleports(){fixture.acknowledgeNativeTeleports();}
    @Override public void close(){fixture.close();}
}
