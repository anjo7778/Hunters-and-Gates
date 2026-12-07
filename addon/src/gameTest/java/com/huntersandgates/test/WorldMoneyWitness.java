package com.huntersandgates.test;

import com.huntersandgates.currency.WorldCredits;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.gametest.framework.GameTestHelper;
import net.solocraft.network.SololevelingModVariables;

/** Test-only funding of public accounts with an independent private System Gold witness. */
final class WorldMoneyWitness implements AutoCloseable {
    private static final double PRIVATE_GOLD = 7_319;
    private final GameTestHelper helper;
    private final Map<SololevelingModVariables.PlayerVariables, Double> privateBalances = new IdentityHashMap<>();

    WorldMoneyWitness(GameTestHelper helper) { this.helper = helper; }

    void preserve(TestHunters fixture) {
        var state = fixture.state();
        if (!privateBalances.containsKey(state)) {
            state.golds = PRIVATE_GOLD;
            privateBalances.put(state, PRIVATE_GOLD);
        }
    }

    void fund(TestHunters fixture, long credits) {
        preserve(fixture);
        helper.assertTrue(WorldCredits.available(fixture.player), "The public Credits backend must be available in this native fixture");
        long before = WorldCredits.balance(fixture.player);
        helper.assertTrue(credits >= 0, "Fixture Credits cannot be negative");
        boolean funded = before == credits || (before < credits
                ? WorldCredits.add(fixture.player, credits - before)
                : WorldCredits.spend(fixture.player, before - credits));
        helper.assertTrue(funded,
                "Explicit fixture funding changes only its public Credits account");
        helper.assertTrue(WorldCredits.balance(fixture.player) == credits,
                "The public account must contain the exact requested test Credits");
        verify();
    }

    void verify() {
        privateBalances.forEach((state, amount) -> helper.assertTrue(state.golds == amount,
                "World commerce, payroll, guild, gate and tournament operations must preserve private System Gold"));
    }

    @Override public void close() { verify(); }
}
