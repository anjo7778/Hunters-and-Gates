package com.huntersandgates.test;

import com.huntersandgates.policy.PowerMastery;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.network.SololevelingModVariables;

/** Public test-only boundary for independently packaged family GameTests.
 * Retains the existing survival player/SLR capability/transport owner. Preparation
 * is fixture setup; normal casts still use the actual native registry and costs.
 * The formation arena retains its historical Sans foundation for cross-power
 * tests; a family then acquires its own fixture power through the normal helper.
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
    public void observeNativePresences(){fixture.observeNativePresences();}
    public void acknowledgeNativeTeleports(){fixture.acknowledgeNativeTeleports();}
    public void acknowledgeNativeKeepAlives(){fixture.acknowledgeNativeKeepAlives();}
    @Override public void close(){fixture.close();}
}
