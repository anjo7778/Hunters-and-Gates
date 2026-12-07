package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchSovereignResistance;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.SocietyPowerAccess;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real Society identity, native fatigue admission and original profile serialization; the learned certificate is explicit benefit setup. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyMonarchSovereignResistanceGameTests {
    @GameTest(template = "formation_arena", batch = "monarch_sovereign_resistance_native_registration", timeoutTicks = 50)
    public static void nativeFatigueAdmitsOneOriginalAllowanceAndSourceCleanupRetainsOnlyItsSavedCertificate(GameTestHelper helper) {
        var scene = new Scene(helper);
        scene.guard(() -> {
            scene.setup();
            var hunter = scene.fixture.hunter;
            var form = MonarchSovereignResistanceGameTests.ability(MonarchTechniques.IRON_MANIFESTATION);
            int fatigue = scene.fixture.fatigue();
            helper.assertTrue(PowerEngine.execute(hunter, form), "The native compatibility path supplies an explicitly unpaid comparison form");
            var unpaid = MonarchSovereignResistanceGameTests.formLease(hunter);
            helper.assertTrue(!NativeCastCommits.paidLease(hunter, unpaid) && !PowerRuntime.hasPaidMonarchManifestationSource(hunter, form.id())
                            && PowerRuntime.sovereignResponsesRemaining(hunter) == 0 && scene.fixture.fatigue() == fatigue,
                    "An unpaid NPC form cannot manufacture a native fatigue proof or resistance allowance");
            PowerRuntime.clear(hunter);
            var receipts = new ArrayList<NativeCastCommits.Receipt>();
            try (var watch = NativeCastCommits.observe(hunter, 1, receipts::add).orElseThrow()) {
                helper.assertTrue(PowerEngine.castNpc(hunter, form), "The original managed cast commits through native fatigue and cooldown owners");
            }
            var lease = MonarchSovereignResistanceGameTests.formLease(hunter);
            helper.assertTrue(scene.fixture.fatigue() > fatigue && scene.fixture.cooldown(form.id())
                            && receipts.size() == 1 && receipts.getFirst().paymentKind() == NativeCastCommits.PaymentKind.MANAGED_FATIGUE
                            && receipts.getFirst().paidAmount() > 0 && !receipts.getFirst().borrowed()
                            && receipts.getFirst().eventId().equals(lease.nativeCastIdentity())
                            && NativeCastCommits.paidLease(hunter, lease)
                            && PowerRuntime.hasPaidMonarchManifestationSource(hunter, form.id())
                            && PowerRuntime.sovereignResponsesRemaining(hunter) == 3,
                    "Exactly one original managed payment admits the source-local three-response allowance");
            helper.assertTrue(!NativeCastCommits.paidLease(scene.fixture.target, lease)
                            && !NativeCastCommits.paidLease(hunter, unpaid)
                            && MonarchSovereignResistance.create(scene.fixture.target, lease) == null,
                    "Neither a different actor nor the earlier unpaid source can inherit this native receipt");
            var duplicate = MonarchSovereignResistance.create(hunter, lease);
            helper.assertTrue(duplicate != null && !PowerRuntime.ownsSovereignResistance(hunter, lease, duplicate),
                    "Constructing another helper around the observed lease cannot duplicate a paid NPC allowance");
            helper.runAfterDelay(5, () -> scene.guard(() -> {
                helper.assertTrue(NativeCastCommits.paidLease(hunter, lease), "A delayed native operation can read its own still-live completed fatigue proof");
                var saved = ((SocietyHunterProfile) scene.fixture.profile).save();
                var restored = (NativeGrowthCarrier) (Object) SocietyHunterProfile.load(saved);
                helper.assertTrue(restored.hg$getPowers().portfolio().equals(((NativeGrowthCarrier) scene.fixture.profile).hg$getPowers().portfolio())
                                && restored.hg$getPowers().portfolio().families().get("super_strength").completed()
                                    .contains(MonarchSovereignResistance.certificate("iron_body")),
                        "The original Society profile serializer retains the learned individual certificate exactly");
                PowerCombat.clear(hunter);
                helper.assertTrue(!NativeCastCommits.paidLease(hunter, lease)
                                && !PowerRuntime.hasPaidMonarchManifestationSource(hunter, form.id())
                                && PowerRuntime.sovereignResponsesRemaining(hunter) == 0 && MonarchSovereignResistance.has(hunter),
                        "Session/source retirement invalidates the live receipt and allowance without erasing the earned saved certificate");
                scene.finish();
            }));
        });
    }

    private static final class Scene implements AutoCloseable {
        final GameTestHelper helper;
        final PowerPolicy original;
        ManagedFamilyFixture fixture;
        PvpBatchFixture.Registration registration;
        boolean closed;
        Scene(GameTestHelper helper) { this.helper = helper; original = PowerPolicyServer.policy(helper.getLevel().getServer()); }
        void setup() {
            registration = PvpBatchFixture.observe(helper, false, this::close);
            var families = new LinkedHashMap<>(original.families()); var strength = families.get("super_strength");
            families.put("super_strength", new PowerPolicy.FamilyRule(PowerPolicy.Availability.SHARED, strength.rarity(), strength.playerWeight(),
                    strength.npcWeight(), true, false, new PowerPolicy.MasteryRule(PowerPolicy.MasteryMode.UNRESTRICTED, PowerMastery.TRANSCENDENT)));
            update(new PowerPolicy(families, original.playerPools(), original.npcPools(), original.npcMastery(), original.playerStart(), MonarchRules.legacy()));
            fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("super_strength").orElseThrow());
            helper.assertTrue(fixture.prepareForAbility(MonarchSovereignResistanceGameTests.ability(MonarchTechniques.IRON_MANIFESTATION)),
                    "The actual saved native Hunter completes its genuine shared Monarch claim qualification");
            update(PowerPolicyServer.policy(helper.getLevel().getServer()).withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
            var before = PowerProgression.get(fixture.hunter).orElseThrow(); var progress = before.families().get("super_strength");
            var completed = new HashSet<>(progress.completed()); completed.add(MonarchSovereignResistance.certificate("iron_body"));
            helper.assertTrue(SocietyPowerAccess.updatePortfolio(fixture.hunter, before.revision(), before.progress("super_strength",
                            new FamilyProgress(progress.earned(), completed, progress.evidence(), progress.legacyAbilities(), progress.lastOutcomeTick())))
                            && MonarchSovereignResistance.has(fixture.hunter),
                    "Explicit learned-benefit setup uses the existing native individual portfolio, not a second progression owner");
        }
        void update(PowerPolicy policy) {
            var server = helper.getLevel().getServer(); PowerPolicyServer.update(server, PowerPolicyServer.revision(server), policy);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(policy), "The disposable policy changes through its original server owner");
        }
        void guard(Runnable work) { if (closed) return; try { work.run(); } catch (RuntimeException | Error failure) { close(); throw failure; } }
        void finish() { close(); helper.succeed(); }
        @Override public void close() {
            if (closed) return; closed = true;
            try { if (fixture != null) fixture.close(); }
            finally { try { update(original); } finally { if (registration != null) registration.close(); } }
        }
    }
}
