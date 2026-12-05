package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.society.NativeDivineEvolutionRuntime;
import com.huntersandgates.society.NativeDivineEvolutionState;
import com.huntersandgates.society.NativeDivineEvolutionStorage;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeNpcAuthorityBridge;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.huntersandgates.society.SocietyPowerAccess;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/** Four fresh, sequential original admissions. Controlled earlier Authority is disclosed, never an earned-route claim. */
final class NativeDivineScopeControls {
    private static final String FAMILY = NativeDivineEvolutionState.FAMILY;
    enum Control {
        OUTSIDER("unrelated"), SETTINGS("settings"), HOLDER("holder"), GATE("gate");
        final String key;
        Control(String key) { this.key = key; }
        String identity() { return "huntersgates:npc_divine_scope_" + key; }
        Path evidence() { return Path.of("npc-divine-scope-" + key + "-evidence.json"); }
    }

    static final class Fixture extends NativeSocietyDivineReachabilityGameTests.Fixture {
        final Control control;
        final boolean priorDivine;
        final PowerPolicy priorPolicy;
        final Map<UUID, CompoundTag> priorDeposits;
        final Map<String, String> priorHashes;
        Object originalAttempt, originalParty;
        NativeDivineEvolutionState.Admission originalAdmission;
        UUID secondPayment;
        long secondAt = -1, disconnectAt = -1, changeAt = -1, revisionBefore = -1, revisionAfter = -1;
        boolean observedScopeOutcome;
        SocietyHunterProfile unrelatedProfile;
        HunterEntity unrelatedBody;
        String acquiredFamily;

        Fixture(GameTestHelper helper, Control control) throws Exception {
            super(helper, "absolute"); this.control = control;
            priorDivine = EvolutionPolicyServer.npcDivineEvolutionEnabled(server);
            priorPolicy = PowerPolicyServer.policy(server);
            priorDeposits = deposits(); priorHashes = hashes(priorDeposits);
            helper.assertTrue(priorDeposits.size() == control.ordinal() + 1,
                    "The preceding independent native fixture finished before this fresh admission: " + control);
            NativeDivineEntryObservation.begin(this);
        }
        @Override boolean ordinaryEntryCombat() { return true; }
        @Override String runProperty() { return NativeDivineEntryGameTests.PROPERTY; }
        @Override String runDirectory() { return "gametest-npc-divine-entry"; }
        @Override Path evidenceFile() { return control.evidence(); }
        @Override int expectedPriorDepositReceipts() { return priorDeposits.size(); }
        @Override void beforeEntry() { super.beforeEntry(); flag(EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, true); }
        @Override void verifyInstanceDeposits(UUID identity) {
            super.verifyInstanceDeposits(identity);
            try { verifyPriorDeposits(identity); }
            catch (Exception failure) { throw new IllegalStateException("Original native ore receipts changed", failure); }
        }

        @Override boolean tick() throws Exception {
            if (disconnectAt < 0) return super.tick();
            helper.assertTrue(home.getGameTime() - disconnectAt < 100, "Original interrupted-session cleanup stays bounded");
            if (hunter.player.getPersistentData().hasUUID("hs_active_gate") || !raidBody.isRemoved()) return false;
            helper.assertTrue(observedScopeOutcome && !connection.isConnected() && attempt() == null
                            && profiles.stream().noneMatch(p -> p.operationalState == HunterOperationalState.RAIDING)
                            && profiles.stream().allMatch(p -> NativeDivineEvolutionStorage.state(p) == null)
                            && boss.isAlive() && boss.getHealth() == initialBossHealth && !instance.completed()
                            && realDeaths == 0 && realDrops == 0 && altarStrikes == 0,
                    "The original abandoned party earns no clear, Divine certificate or retrospective payment");
            verifyPriorDeposits(instance.id());
            var row = new LinkedHashMap<String, Object>();
            row.put("schema", 1); row.put("test", control.identity()); row.put("status", "pass");
            row.put("scope", "native_entry_scoped_owner_and_abandon_only"); row.put("control", control.key);
            row.put("fresh_world_run", runId.toString()); row.put("controlled_prior_authority", true);
            row.put("earned_divine_certificate", false); row.put("actual_native_disconnect_abandoned", true);
            row.put("hunter", finderProfile.hunterId.toString()); row.put("body", raidBody.getStringUUID());
            row.put("gate", gate.getStringUUID()); row.put("instance", instance.id().toString()); row.put("boss", boss.getStringUUID());
            row.put("admission_revision", originalAdmission.powerPolicyRevision());
            row.put("native_entry_combat", nativeEntryCombatEvidence());
            row.put("paid_casts", paid.values().stream().map(NativeDivineAuthorityTrials::receipt).toList());
            row.put("native_closed_window_refused", closedBeamDenied); row.put("actual_first_paid_hit_observed", true);
            row.put("scope_outcome_observed", observedScopeOutcome);
            row.put("prior_ore_receipts", priorHashes); row.put("prior_ore_receipts_unchanged", true);
            row.put("own_ore_receipt", hashes(deposits()).get(instance.id().toString()));
            row.put("native_transit", nativeTransitEvidence());
            row.put("native_elapsed_ticks", home.getGameTime() - startedTick);
            if (control == Control.GATE) {
                row.put("original_gate_removal", "DISCARDED"); row.put("same_id_new_object", true);
                row.put("original_party_fields_unchanged", true); row.put("captured_gate_not_rebound", true);
                row.put("actual_gate_leave_retired", true);
            } else {
                row.put("revision_before", revisionBefore); row.put("revision_after", revisionAfter); row.put("change_tick", changeAt);
                row.put("actual_second_paid_hit_observed", true); row.put("current_actor_eligibility_preserved", true);
                row.put("scope_survived", control == Control.OUTSIDER);
                row.put("settings_restored", PowerPolicyServer.policy(server).equals(priorPolicy));
                row.put("own_family_restored", PowerPolicyServer.ownedFamilies(server, PowerHolder.nativeHunter(finderProfile.hunterId)).equals(Set.of(FAMILY)));
                if (control == Control.OUTSIDER) {
                    row.put("unrelated_hunter", unrelatedProfile.hunterId.toString()); row.put("unrelated_body", unrelatedBody.getStringUUID());
                    row.put("actual_original_acquired_family", acquiredFamily); row.put("original_enrollment_producer", "NativePowerStorage.ensure");
                }
            }
            Files.writeString(evidenceFile(), new GsonBuilder().setPrettyPrinting().create().toJson(row) + "\n");
            LogUtils.getLogger().info("HG_DIVINE_NATIVE_SCOPE_PASS {}", new GsonBuilder().create().toJson(row));
            return true;
        }

        @Override void fight(long now) throws Exception {
            if (!closedBeamDenied) { super.fight(now); return; }
            if (originalAttempt == null) {
                originalAttempt = attempt();
                helper.assertTrue(originalAttempt != null && field(originalAttempt, "boss") == boss
                                && field(originalAttempt, "admission") instanceof NativeDivineEvolutionState.Admission
                                && NativeDivineEntryObservation.observedPayment(closedBeam),
                        "A fresh original helper admission and actual paid closed-window beam create this control's own witness");
                originalAdmission = (NativeDivineEvolutionState.Admission) field(originalAttempt, "admission");
                originalParty = field(originalAttempt, "party");
                helper.assertTrue(currentActor() && scopeCurrent() && paid.size() == 1,
                        "The measured attempt begins with its exact eligible original actor and policy scope");
            }
            if (control == Control.GATE) { replaceGate(now); return; }
            if (secondPayment != null) {
                helper.assertTrue(now - secondAt < 100, "The second actual paid beam reaches the unchanged closed God window");
                if (!NativeDivineEntryObservation.observedPayment(secondPayment)) return;
                helper.assertTrue(currentActor() && boss.getHealth() == initialBossHealth && positiveBeams.isEmpty(),
                        "All native source/Authority/closed-window guards remain intact after the controlled owner change");
                if (control == Control.OUTSIDER) {
                    helper.assertTrue(attempt() == originalAttempt && scopeCurrent(), "An unrelated actual enrollment preserves the original captured capability");
                    var observed = (Map<?, ?>) field(originalAttempt, "paid");
                    helper.assertTrue(observed.get(closedBeam) == paid.get(closedBeam) && observed.get(secondPayment) == paid.get(secondPayment)
                                    && paid.get(secondPayment).policyRevision() >= revisionAfter
                                    && paid.get(secondPayment).policyRevision() > paid.get(closedBeam).policyRevision(),
                            "Both exact original paid objects and their different actual global revisions remain unchanged");
                } else helper.assertTrue(attempt() == null && !scopeCurrent(),
                        "Restoring settings or the same holder within one call cannot revive an earlier paid attempt");
                observedScopeOutcome = true; abandon(now); return;
            }
            if (control == Control.OUTSIDER && changeAt < 0) enrollUnrelated(now);
            if (now < realNativeDecisionReady || !NativePowerStorage.state(raidBody).orElseThrow().ready("divine_energy_1", now)
                    || !beamApproach()) return;
            if (control == Control.SETTINGS) restoreSettings(now);
            if (control == Control.HOLDER) restoreHolder(now);
            helper.assertTrue(currentActor(), "The canonical actor, family, Complete Authority and cast session still match before the next real payment");
            secondPayment = requestPaidBeam(now); secondAt = now;
            helper.assertTrue(secondPayment != null && paid.size() == 2,
                    "This independent control pays through the unchanged native fatigue/cooldown owner exactly twice");
        }

        private void enrollUnrelated(long now) throws Exception {
            revisionBefore = PowerPolicyServer.revision(server); changeAt = now;
            unrelatedProfile = new SocietyHunterProfile(UUID.randomUUID(), null, "Unrelated native enrollment control", "E", "Fighter");
            // The original constructor is an unfinished shell: it leaves both
            // level and mastery potential at zero. Disclose this ordinary,
            // native-valid prerequisite before the measured enrollment.
            unrelatedProfile.level = 1; unrelatedProfile.potential = 50;
            unrelatedProfile.markIndependent(); HunterReputationManager.ensureNpcDossier(unrelatedProfile);
            HunterProgressionRules.ensureAwakeningPowerModel(unrelatedProfile); HunterProgressionRules.recalculatePower(unrelatedProfile);
            helper.assertTrue(unrelatedProfile.level == 1 && unrelatedProfile.potential == 50
                            && unrelatedProfile.awakeningPower > 0 && unrelatedProfile.powerCeiling >= unrelatedProfile.awakeningPower
                            && unrelatedProfile.xp == 0 && unrelatedProfile.trainingSessions == 0
                            && unrelatedProfile.raids == 0 && unrelatedProfile.wins == 0,
                    "The unrelated prerequisite is a complete ordinary native baseline with no earned backlog: level="
                            + unrelatedProfile.level + ", potential=" + unrelatedProfile.potential
                            + ", innate=" + unrelatedProfile.awakeningPower + ", ceiling=" + unrelatedProfile.powerCeiling);
            civic.data.putHunterProfile(unrelatedProfile);
            var position = civic.fixtureOrigin.offset(3, 0, 3);
            civic.countries.enroll(unrelatedProfile.hunterId, false, "", position.getX(), position.getZ(), true, null, civic.data.getSimulationCycle());
            unrelatedBody = (HunterEntity) SololevelingModEntities.HUNTER.get().create(home);
            helper.assertTrue(unrelatedBody != null, "The pinned original Hunter factory supplies the unrelated native body");
            unrelatedBody.setPos(position.getX() + .5, position.getY(), position.getZ() + .5);
            HunterPresenceManager.syncIdentity(unrelatedProfile, unrelatedBody, home.getGameTime());
            unrelatedProfile.presenceEntityId = unrelatedBody.getUUID();
            helper.assertTrue(home.addFreshEntity(unrelatedBody) && home.getEntity(unrelatedBody.getUUID()) == unrelatedBody
                            && HunterPresenceManager.profileFor(civic.data, unrelatedBody) == unrelatedProfile,
                    "The unrelated controlled prerequisite has one original current profile and one original native presence");
            NativeSocietyGrowthBridge.enroll(unrelatedProfile);
            var nativeGrowth = (NativeGrowthCarrier) (Object) unrelatedProfile;
            helper.assertTrue(nativeGrowth.hg$getQuarantinedGrowth() == null && nativeGrowth.hg$getGrowth() != null
                            && nativeGrowth.hg$getGrowth().hunterId().equals(unrelatedProfile.hunterId)
                            && nativeGrowth.hg$getGrowth().nativeMasteryPotential() == unrelatedProfile.potential
                            && nativeGrowth.hg$getGrowth().baseAwakeningPower() == unrelatedProfile.awakeningPower
                            && nativeGrowth.hg$getGrowth().basePowerCeiling() == unrelatedProfile.powerCeiling,
                    "The actual enrollment imports this exact initialized native baseline without quarantine or fabricated rewards");
            SocietyPowerAccess.ensure(unrelatedBody);
            var acquired = NativePowerStorage.state(unrelatedBody).orElseThrow(); acquiredFamily = acquired.familyId();
            revisionAfter = PowerPolicyServer.revision(server);
            helper.assertTrue(NativeSocietyPowerBridge.eligible(unrelatedBody) && acquired.hunterId().equals(unrelatedProfile.hunterId)
                            && PowerPolicyServer.ownedFamilies(server, PowerHolder.nativeHunter(unrelatedProfile.hunterId)).contains(acquiredFamily)
                            && revisionAfter > revisionBefore && scopeCurrent() && attempt() == originalAttempt,
                    "The original native enrollment producer indexes its own real acquisition without changing the measured actor's scope");
            civic.data.setDirty();
        }

        private void restoreSettings(long now) {
            revisionBefore = PowerPolicyServer.revision(server); changeAt = now;
            var before = PowerPolicyServer.policy(server); var pools = new EnumMap<PowerPolicy.Rarity, Integer>(PowerPolicy.Rarity.class);
            pools.putAll(before.playerPools()); int old = pools.get(PowerPolicy.Rarity.COMMON);
            pools.put(PowerPolicy.Rarity.COMMON, old == PowerPolicy.MAX_WEIGHT ? old - 1 : old + 1);
            var other = new PowerPolicy(before.families(), pools, before.npcPools(), before.npcMastery(), before.playerStart());
            try { helper.assertTrue(PowerPolicyServer.update(server, revisionBefore, other).status().equals("applied"), "The original settings owner commits the real edit"); }
            finally { helper.assertTrue(PowerPolicyServer.update(server, PowerPolicyServer.revision(server), before).status().equals("applied"), "The original settings owner restores its exact prior settings"); }
            revisionAfter = PowerPolicyServer.revision(server);
            helper.assertTrue(PowerPolicyServer.policy(server).equals(before) && revisionAfter == revisionBefore + 2,
                    "Two actual committed settings edits keep their distinct original transaction revisions");
        }

        private void restoreHolder(long now) {
            revisionBefore = PowerPolicyServer.revision(server); changeAt = now;
            var holder = PowerHolder.nativeHunter(finderProfile.hunterId);
            helper.assertTrue(PowerPolicyServer.ownedFamilies(server, holder).equals(Set.of(FAMILY)), "The controlled actor has its one original measured family");
            try { helper.assertTrue(PowerPolicyServer.tryReplace(server, holder, "lightning").isEmpty(), "The actual native ownership owner commits a permitted replacement"); }
            finally { helper.assertTrue(PowerPolicyServer.tryReplace(server, holder, FAMILY).isEmpty(), "The actual native ownership owner restores the original family"); }
            revisionAfter = PowerPolicyServer.revision(server);
            helper.assertTrue(PowerPolicyServer.ownedFamilies(server, holder).equals(Set.of(FAMILY)) && revisionAfter == revisionBefore + 2,
                    "The original holder returns to equal values through two actual ownership transactions");
        }

        private void replaceGate(long now) throws Exception {
            helper.assertTrue(home.getEntity(gate.getUUID()) == gate && !gate.isRemoved(), "The captured original source gate is still the actual loaded native object");
            var valid = originalParty.getClass().getDeclaredMethod("valid", boolean.class); valid.setAccessible(true);
            helper.assertTrue(Boolean.TRUE.equals(valid.invoke(originalParty, false)), "Every original party guard passes before the actual gate removal");
            var playerTags = hunter.player.getPersistentData().copy(); var bodyTags = raidBody.getPersistentData().copy();
            var profileTags = profiles.stream().map(SocietyHunterProfile::save).toList();
            var original = new CompoundTag(); helper.assertTrue(gate.save(original), "The actual original gate saves its own native entity record");
            gate.discard();
            var replacement = (DatapackGateEntity) gate.getType().create(home);
            helper.assertTrue(replacement != null, "The original native gate factory can read its own entity format");
            replacement.load(original); civic.gates.add(replacement);
            helper.assertTrue(home.addFreshEntity(replacement) && replacement != gate && replacement.getUUID().equals(gate.getUUID())
                            && home.getEntity(gate.getUUID()) == replacement && gate.getRemovalReason() == Entity.RemovalReason.DISCARDED,
                    "The negative control presents a real different loaded object under the discarded original gate identity");
            helper.assertTrue(playerTags.equals(hunter.player.getPersistentData()) && bodyTags.equals(raidBody.getPersistentData())
                            && profileTags.equals(profiles.stream().map(SocietyHunterProfile::save).toList())
                            && replacement.getPersistentData().equals(gate.getPersistentData())
                            && DatapackDungeonGateHandler.isGenerated(replacement) && currentActor(),
                    "The same-call gate replacement changes no captured native actor, profile, roster or gate marker fields");
            helper.assertTrue(attempt() == null && Boolean.FALSE.equals(valid.invoke(originalParty, false))
                            && field(originalParty, "gate") == gate,
                    "Actual gate removal retires the paid attempt, and its original witness refuses to adopt a same-ID replacement");
            observedScopeOutcome = true; abandon(now);
        }

        private boolean currentActor() {
            return NativeSocietyPowerBridge.eligible(raidBody)
                    && NativeNpcAuthorityBridge.activeStage(raidBody, FAMILY) == AuthorityLedger.Stage.COMPLETE
                    && civic.data.getHunterProfile(finderProfile.hunterId) == finderProfile
                    && HunterPresenceManager.profileFor(civic.data, raidBody) == finderProfile
                    && dungeon.getEntity(raidBody.getUUID()) == raidBody
                    && PowerCombat.isCurrentSession(raidBody, originalAdmission.castSession());
        }
        private boolean scopeCurrent() throws Exception {
            return PowerPolicyServer.currentScope(server, (PowerPolicyServer.Scope) field(originalAttempt, "policyScope"));
        }
        private Object attempt() throws Exception {
            var read = NativeDivineEvolutionRuntime.class.getDeclaredMethod("forBody", LivingEntity.class); read.setAccessible(true);
            return read.invoke(null, raidBody);
        }
        private static Object field(Object owner, String name) throws Exception {
            var field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner);
        }
        private void abandon(long now) {
            disconnectAt = now; hunter.player.connection.disconnect(Component.literal("Completed native Divine scope control " + control.key));
        }
        private Map<UUID, CompoundTag> deposits() {
            var rows = GateDepositLedger.get(server).save(new CompoundTag(), server.registryAccess()).getList("receipts", Tag.TAG_COMPOUND);
            var result = new LinkedHashMap<UUID, CompoundTag>();
            helper.assertTrue(rows.size() <= 5, "Only the fixed sequential denial controls can have prior native ore allocations");
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.getCompound(i);
                helper.assertTrue(row.hasUUID("instance") && result.putIfAbsent(row.getUUID("instance"), row.copy()) == null,
                        "Each original ore allocation retains one exact native instance identity");
            }
            return Map.copyOf(result);
        }
        private void verifyPriorDeposits(UUID own) throws Exception {
            var current = deposits(); var expected = new java.util.HashSet<>(priorDeposits.keySet()); expected.add(own);
            helper.assertTrue(!priorDeposits.containsKey(own) && current.keySet().equals(expected)
                            && priorDeposits.entrySet().stream().allMatch(entry -> entry.getValue().equals(current.get(entry.getKey())))
                            && priorHashes.entrySet().stream().allMatch(entry -> {
                                try { return entry.getValue().equals(hash(current.get(UUID.fromString(entry.getKey())))); }
                                catch (Exception failure) { throw new IllegalStateException(failure); }
                            }),
                    "Every preceding native receipt is byte-identical, with exactly this new original instance allocation added");
        }
        private static Map<String, String> hashes(Map<UUID, CompoundTag> rows) throws Exception {
            var result = new java.util.TreeMap<String, String>();
            for (var entry : rows.entrySet()) result.put(entry.getKey().toString(), hash(entry.getValue()));
            return Map.copyOf(result);
        }
        private static String hash(CompoundTag tag) throws Exception {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) { NbtIo.write(tag, out); }
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()));
        }
        @Override public void close() {
            if (closed) return;
            try {
                if (!PowerPolicyServer.policy(server).equals(priorPolicy))
                    helper.assertTrue(PowerPolicyServer.update(server, PowerPolicyServer.revision(server), priorPolicy).status().equals("applied"),
                            "The controlled policy is restored after this independent native fixture");
                flag(EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION, priorDivine);
                if (unrelatedBody != null && !unrelatedBody.isRemoved()) unrelatedBody.discard();
                if (unrelatedProfile != null) { HunterPresenceManager.clearProfile(server, unrelatedProfile); civic.data.allHunterProfiles().remove(unrelatedProfile); }
            } finally {
                try { super.close(); } finally { NativeDivineEntryObservation.end(this); }
            }
        }
    }
    static String nativeDepositHash(net.minecraft.server.MinecraftServer server, UUID instance) throws Exception {
        var rows = GateDepositLedger.get(server).save(new CompoundTag(), server.registryAccess()).getList("receipts", Tag.TAG_COMPOUND);
        CompoundTag found = null;
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.getCompound(i);
            if (row.hasUUID("instance") && row.getUUID("instance").equals(instance)) {
                if (found != null) throw new IllegalStateException("Duplicate original ore allocation");
                found = row.copy();
            }
        }
        if (found == null) throw new IllegalStateException("Missing original ore allocation");
        return Fixture.hash(found);
    }
    private NativeDivineScopeControls() {}
}
