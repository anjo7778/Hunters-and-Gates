package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.clienttest.mixin.JudgmentStoreClientTestAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.*;
import java.util.HashSet;
import com.huntersandgates.policy.AuthorityTransactions;
import com.huntersandgates.power.PowerProfiles;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import static com.huntersandgates.families.sans.JudgmentTrialProgress.Trial;
import static com.huntersandgates.families.sans.JudgmentTrialRules.Kind;

/**
 * Client-only prerequisites for paid rendering, not a Hall-combat acceptance test. Earlier
 * mastery, Job-trial certification and preceding trial rooms are explicitly
 * synthetic. The native job selection, final proof validation, world reward,
 * real item delivery/consumption and Authority/Ascension claims are production
 * transactions. No claimed flag or production qualification override is set.
 */
public final class SansAuthorityClientQualification {
    private SansAuthorityClientQualification() {}

    public static void qualifyAuthority(ServerPlayer player) {
        if (SansQualification.trueAuthority(player)) return;
        transcendentWithPendingFragment(player);

        String delivery = SansAuthorityProgression.deliver(player);
        ItemStack fragment = ItemStack.EMPTY;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            var item = player.getInventory().getItem(slot);
            if (SansAuthorityProgression.instance(item).isPresent()) {
                fragment = item;
                player.getInventory().setItem(slot, ItemStack.EMPTY);
                break;
            }
        }
        require(!fragment.isEmpty(), "Real fragment delivery failed: " + delivery);
        var held = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, fragment);
        try {
            String attunement = SansAuthorityProgression.attune(player, fragment);
            require(fragment.isEmpty() && SansAuthorityProgression.hasAttunement(player),
                    "Real held fragment was not atomically consumed and attuned: " + attunement);
            require(!SansQualification.trueAuthority(player),
                    "Attunement alone must leave True Authority locked before the separate trial claim");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
        }
        completeSyntheticLastRoom(player, Trial.AUTHORITY);
        require(SansQualification.trueAuthority(player) && SansAuthorityProgression.hasClaimedAuthority(player),
                "The actual final Authority checkpoint must commit both the certificate and world claim");
        PowerProfiles.ensureAwakening(player);
    }

    /** Stop before delivery/attunement so negative admission tests have real lineage. */
    public static void transcendentWithPendingFragment(ServerPlayer player) {
        nativeSoulWarden(player);
        transcendentTrialPrerequisites(player);
        completeSyntheticLastRoom(player, Trial.TRANSCENDENCE);
        require(SansQualification.newTranscendent(player) && AuthorityTransactions.reward(player).isPresent(),
                "The actual Transcendence checkpoint must commit its certificate and unique fragment reward");
    }

    /**
     * Finish only after the caller has started the real God quest and driven its
     * observed outcomes over ordinary server ticks. This synchronous helper does
     * not invent a completed journal, advance the world clock or skip the claim.
     */
    public static void qualifyGod(ServerPlayer player) {
        require(SansQualification.trueAuthority(player), "Earn the native Authority fixture first");
        String claim = SansGodQualification.claim(player);
        require(SansGodQualification.qualified(player), "Real God-quest claim rejected: " + claim);
        require(!SansQualification.godQualified(player),
                "The God quest alone must leave the separate Ascension qualification locked");
        completeSyntheticLastRoom(player, Trial.ASCENSION);
        require(SansQualification.godQualified(player) && SansAuthorityProgression.hasClaimedAscension(player),
                "The actual final Ascension checkpoint must commit both the certificate and world claim");
        PowerProfiles.ensureAwakening(player);
    }

    /** Explicit previous Master certificates only; the independent trial remains unfinished. */
    private static void transcendentTrialPrerequisites(ServerPlayer player) {
        var portfolio = PowerProgression.get(player).orElseThrow();
        var old = portfolio.families().get("sans");
        var completed = new HashSet<>(old.completed());
        for (var certificate : SansBranchMastery.certificates()) completed.add(certificate.challenge().id());
        var family = new FamilyProgress(PowerMastery.TRANSCENDENT, completed, old.evidence(), old.legacyAbilities(), old.lastOutcomeTick());
        var next = portfolio.progress("sans", family);
        require(next.equals(portfolio) || PowerProgression.updatePlayer(player, portfolio.revision(), next),
                "Client-only earlier mastery fixture rejected");
        PowerProfiles.ensureAwakening(player);
    }

    /** Native vessel capacity belongs to its own saved-data owner, even in tests. */
    public static void releaseNativeClaim(ServerPlayer player) {
        VesselClaimSavedData.get(player.serverLevel()).release(player.getUUID());
    }

    private static void nativeSoulWarden(ServerPlayer player) {
        var existing = JudgmentNativeAccess.view(player).orElseThrow();
        if (existing.soulWarden() && existing.nativeFinished()) return;
        require(existing.vacant(), "Fixture must not replace a pre-existing native job");
        var state = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
        state.Player = true;
        state.Level = Math.max(100, player.level().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
        state.prevLevel = state.Level;
        state.jobtimer = JobChangeQuestManager.STATE_SELECTION;
        state.jobadvpoint = JobChangeQuestManager.requiredPoints(player);
        state.syncPlayerVariables(player);
        player.setData(JudgmentStoreClientTestAccess.state().get(),
                new JudgmentTrialProgress(player.getUUID(), Trial.JOB_CHANGE.bit(), null, 0).encode());
        PowerProfiles.ensureAwakening(player);
        require(JudgmentTrialStore.canRequestNativeJob(player), "Explicit prior Job-trial certificate must permit normal native selection");
        var vessel = JudgmentNativeAccess.definition();
        JobChangeQuestManager.selectVessel(player, Vessel.Kind.MONARCH.legacyType(), JudgmentNativeAccess.SOUL_WARDEN.toString());
        require(VesselRegistry.of(player).orElse(null) == vessel && JobChangeQuestManager.isFinished(player),
                "Native selection must own the Soul Warden claim and Job Change completion");
    }

    /**
     * Reflection keeps this test source set out of the production mod's Java
     * package. It exercises package-private proof/checkpoint methods without
     * widening production APIs or seeding a completed certificate/claim.
     */
    private static void completeSyntheticLastRoom(ServerPlayer player, Trial trial) {
        var saved = JudgmentTrialStore.read(player).orElseThrow();
        require(!saved.certified(trial), "Fixture cannot replay an already certified " + trial);
        int checkpoint = JudgmentTrialRules.chamberCount(trial) - 1;
        var attempt = UUID.randomUUID();
        player.setData(JudgmentStoreClientTestAccess.state().get(), new JudgmentTrialProgress(player.getUUID(),
                saved.certificateMask(), trial, attempt, checkpoint).encode());
        try {
            var type = Class.forName(JudgmentTrialRules.class.getName() + "$Attempt");
            var witnessType = Class.forName(JudgmentTrialRules.class.getName() + "$Witness");
            Method resume = type.getDeclaredMethod("resume", UUID.class, UUID.class, Trial.class, int.class);
            Method accept = type.getDeclaredMethod("accept", witnessType);
            Method commit = JudgmentTrialStore.class.getDeclaredMethod("checkpoint", ServerPlayer.class, type);
            Constructor<?> witness = witnessType.getDeclaredConstructor(UUID.class, UUID.class,
                    JudgmentTrialRules.Chamber.class, Kind.class, UUID.class, long.class, String.class);
            resume.setAccessible(true); accept.setAccessible(true); commit.setAccessible(true); witness.setAccessible(true);
            Object proof = resume.invoke(null, player.getUUID(), attempt, trial, checkpoint);
            long tick = 0;
            int active = trial == Trial.TRANSCENDENCE ? 2400 : trial == Trial.ASCENSION ? 1200 : 0;
            for (int i = 0; i < active; i++)
                witness(player, attempt, proof, accept, witness, Kind.ACTIVE_TICK, attempt, tick++, "");
            if (trial == Trial.TRANSCENDENCE || trial == Trial.ASCENSION) {
                String[] roots = trial == Trial.TRANSCENDENCE
                        ? new String[]{"bone_barrage:bone", "gaster_blaster:blaster", "sans_blue_soul:soul", "shortcut:spatial"}
                        : new String[]{"bone_barrage:bone", "gaster_blaster:blaster", "sans_blue_soul:soul"};
                for (String root : roots) {
                    witness(player, attempt, proof, accept, witness,
                            trial == Trial.ASCENSION ? Kind.ATTEMPT_ROOT : Kind.ROOT_OUTCOME, UUID.randomUUID(), tick, root);
                    tick += 20;
                }
            }
            var boss = UUID.randomUUID();
            for (int phase = 1; phase <= 3; phase++)
                witness(player, attempt, proof, accept, witness, Kind.BOSS_PHASE, boss, tick++, "phase_" + phase);
            witness(player, attempt, proof, accept, witness, Kind.BOSS_DEFEAT, boss, tick, "");
            require(Boolean.TRUE.equals(commit.invoke(null, player, proof)),
                    "Actual final checkpoint rejected synthetic earlier-combat proof for " + trial);
            require(JudgmentTrialStore.read(player).filter(s -> s.certified(trial) && s.attempt() == null).isPresent(),
                    "Actual checkpoint did not persist completion and retire the " + trial + " attempt");
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Could not exercise the actual last-room checkpoint", failure);
        }
    }

    private static void witness(ServerPlayer player, UUID attempt, Object proof, Method accept,
            Constructor<?> constructor, Kind kind, UUID source, long tick, String detail) throws ReflectiveOperationException {
        Object event = constructor.newInstance(player.getUUID(), attempt, JudgmentTrialRules.Chamber.COLOSSUS,
                kind, source, tick, detail);
        require(Boolean.TRUE.equals(accept.invoke(proof, event)), "Synthetic prerequisite witness rejected: " + kind + " at " + tick);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
