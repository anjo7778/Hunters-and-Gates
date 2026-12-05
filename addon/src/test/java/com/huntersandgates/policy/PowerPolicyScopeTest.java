package com.huntersandgates.policy;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Original owner mutations and serialization, not synthetic gameplay or earned-certificate evidence. */
final class PowerPolicyScopeTest {
    private static final PowerHolder NPC = PowerHolder.nativeHunter(new UUID(41, 1));
    private static final PowerHolder OTHER = PowerHolder.nativeHunter(new UUID(41, 2));
    private static final PowerHolder BODY = PowerHolder.entityHunter(new UUID(41, 3));

    private static PowerPolicySavedData owner() {
        var value = new PowerPolicySavedData(PowerPolicy.defaults(), false);
        value.observe(NPC, "divine_energy"); return value;
    }
    private static PowerPolicy changed(PowerPolicy before) {
        var mode = before.npcMastery().mode() == PowerPolicy.MasteryMode.UNRESTRICTED
                ? PowerPolicy.MasteryMode.RESTRICTED : PowerPolicy.MasteryMode.UNRESTRICTED;
        return new PowerPolicy(before.families(), before.playerPools(), before.npcPools(),
                new PowerPolicy.MasteryRule(mode, PowerMastery.BEGINNER), before.playerStart());
    }
    private static byte[] bytes(CompoundTag tag) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) { NbtIo.write(tag, out); }
        return bytes.toByteArray();
    }

    @Test void unrelatedEnrollmentAndAuthorityTransactionsPreserveOnlyTheCapturedScope() {
        var saved = owner(); var scope = new PowerPolicyServer.Scope(saved, NPC);
        long before = saved.revision(); var settings = saved.settingsIdentity();
        assertTrue(saved.observe(OTHER, "lightning"));
        saved.authorityChanged();
        assertEquals(before + 2, saved.revision()); assertSame(settings, saved.settingsIdentity());
        assertTrue(scope.current(saved));
        assertEquals(java.util.Set.of("divine_energy"), saved.ownership().families(NPC));
    }

    @Test void realSettingsAThenBThenANeverRestoresAnEarlierSessionIdentity() {
        var saved = owner(); var scope = new PowerPolicyServer.Scope(saved, NPC);
        var before = saved.policy(); var token = saved.settingsIdentity(); long revision = saved.revision();
        saved.changePolicy(changed(before));
        assertFalse(scope.current(saved)); assertNotSame(token, saved.settingsIdentity());
        saved.changePolicy(before);
        assertEquals(before, saved.policy()); assertEquals(revision + 2, saved.revision());
        assertFalse(scope.current(saved)); assertNotSame(token, saved.settingsIdentity());
        assertTrue(new PowerPolicyServer.Scope(saved, NPC).current(saved));
    }

    @Test void sameHolderFamilyRestorationDoesNotRestoreItsOriginalHoldingIdentity() {
        var saved = owner(); var scope = new PowerPolicyServer.Scope(saved, NPC);
        var settings = saved.settingsIdentity(); var original = saved.ownership().identity(NPC);
        assertTrue(saved.replace(NPC, "lightning")); assertFalse(scope.current(saved));
        assertTrue(saved.replace(NPC, "divine_energy"));
        assertSame(settings, saved.settingsIdentity()); assertNotSame(original, saved.ownership().identity(NPC));
        assertEquals(java.util.Set.of("divine_energy"), saved.ownership().families(NPC)); assertFalse(scope.current(saved));
    }

    @Test void noOpsKeepIdentitiesRevisionAndExactSavedBytes() throws Exception {
        var saved = owner(); var scope = new PowerPolicyServer.Scope(saved, NPC);
        var settings = saved.settingsIdentity(); var holding = saved.ownership().identity(NPC);
        var original = saved.save(new CompoundTag(), null); long revision = saved.revision();
        saved.changePolicy(saved.policy()); saved.reconcileCatalog();
        assertFalse(saved.observe(NPC, "divine_energy")); assertFalse(saved.replace(NPC, "divine_energy"));
        assertFalse(saved.transfer(BODY, NPC, "divine_energy"));
        assertEquals(revision, saved.revision()); assertSame(settings, saved.settingsIdentity());
        assertSame(holding, saved.ownership().identity(NPC)); assertTrue(scope.current(saved));
        assertArrayEquals(bytes(original), bytes(saved.save(new CompoundTag(), null)));
    }

    @Test void presenceTransferRetiresOnlyChangedClaimsAndRetainsAnUnchangedNativeHolding() {
        var saved = owner(); saved.observe(BODY, "divine_energy"); saved.observe(OTHER, "lightning");
        var nativeScope = new PowerPolicyServer.Scope(saved, NPC);
        var bodyScope = new PowerPolicyServer.Scope(saved, BODY); var otherScope = new PowerPolicyServer.Scope(saved, OTHER);
        assertTrue(saved.transfer(BODY, NPC, "divine_energy"));
        assertNull(saved.ownership().identity(BODY)); assertFalse(bodyScope.current(saved));
        assertTrue(nativeScope.current(saved)); assertTrue(otherScope.current(saved));
        saved.observe(BODY, "lightning");
        assertTrue(saved.transfer(BODY, NPC, "lightning"));
        assertFalse(nativeScope.current(saved)); assertTrue(otherScope.current(saved));
        assertEquals(java.util.Set.of("divine_energy", "lightning"), saved.ownership().families(NPC));
    }

    @Test void ownerReloadChangesEphemeralIdentityWithoutChangingEitherNativeSchemaOrAnySavedByte() throws Exception {
        for (boolean authority : new boolean[]{false, true}) {
            var saved = owner();
            if (authority) {
                saved.authorities().discover(new AuthorityLedger.Key(NPC, "divine_energy"),
                        new AuthorityLedger.Source(new UUID(41, 4), "test:room", "test:marker", 10), new UUID(41, 5)).orElseThrow();
                saved.authorityChanged();
            }
            var scope = new PowerPolicyServer.Scope(saved, NPC); var original = saved.save(new CompoundTag(), null);
            assertEquals(authority ? 2 : 1, original.getInt("schema"));
            var loaded = PowerPolicySavedData.load(original, null);
            assertTrue(loaded.healthy()); assertFalse(scope.current(loaded));
            assertNotSame(saved.settingsIdentity(), loaded.settingsIdentity());
            assertNotSame(saved.ownership().identity(NPC), loaded.ownership().identity(NPC));
            assertTrue(new PowerPolicyServer.Scope(loaded, NPC).current(loaded));
            assertEquals(saved.ownership().snapshot(), loaded.ownership().snapshot());
            assertArrayEquals(bytes(original), bytes(loaded.save(new CompoundTag(), null)));
        }
    }

    @Test void actualCatalogueReconciliationChangesSettingsButANoOpReconciliationDoesNot() {
        var base = PowerPolicy.defaults();
        var saved = new PowerPolicySavedData(new PowerPolicy(Map.of("divine_energy", base.family("divine_energy")),
                base.playerPools(), base.npcPools(), base.npcMastery(), base.playerStart()), false);
        saved.observe(NPC, "divine_energy"); var scope = new PowerPolicyServer.Scope(saved, NPC);
        saved.reconcileCatalog(); assertFalse(scope.current(saved));
        var reconciled = new PowerPolicyServer.Scope(saved, NPC); long revision = saved.revision();
        saved.reconcileCatalog(); assertEquals(revision, saved.revision()); assertTrue(reconciled.current(saved));
    }

    @Test void absentAndQuarantinedOwnersCannotProduceALiveScopeOrEraseUnknownBytes() throws Exception {
        var saved = owner(); var scope = new PowerPolicyServer.Scope(saved, NPC);
        assertThrows(IllegalArgumentException.class, () -> new PowerPolicyServer.Scope(saved, OTHER));
        var future = saved.save(new CompoundTag(), null); future.putInt("schema", 92); future.putString("future_field", "opaque");
        var loaded = PowerPolicySavedData.load(future, null);
        assertFalse(loaded.healthy()); assertFalse(scope.current(loaded));
        assertThrows(IllegalArgumentException.class, () -> new PowerPolicyServer.Scope(loaded, NPC));
        var preserved = loaded.save(new CompoundTag(), null);
        assertEquals(future, preserved);
        // CompoundTag.copy may reorder compound keys; every original typed value remains exact.
        assertArrayEquals(bytes(future.copy()), bytes(preserved.copy()));
    }
}
