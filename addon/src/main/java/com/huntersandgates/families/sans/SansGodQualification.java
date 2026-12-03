package com.huntersandgates.families.sans;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.MasteryEvidence;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.solocraft.api.HunterMana;

/**
 * Native-compatible, separately earned God qualification contributed by this
 * addon. SLR has no built-in God-ascension grant API. The existing world-power
 * owner stores this quest; native jobs, ranks, resources and stats are untouched.
 */
public final class SansGodQualification {
    private record Loaded(String encoded, SansGodQualificationQuest quest) {}
    private static final Map<ServerPlayer, Loaded> CACHE = new WeakHashMap<>();
    private SansGodQualification() {}

    private static boolean serverPlayer(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread()
                && player.isAlive() && !player.isRemoved() && !player.isSpectator();
    }
    private static boolean survival(ServerPlayer player) {
        return serverPlayer(player) && player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && !HunterMana.isFree(player);
    }
    /** Never call stage()/trueAuthority() here: stage itself queries this qualification. */
    private static boolean prerequisites(ServerPlayer player) {
        if (!serverPlayer(player) || !PowerPolicyServer.healthy(player.getServer())
                || !PowerCombat.eligible(player, PowerFamily.SANS) || !NativeHunterAccess.isSystemPlayer(player)
                || !SansQualification.newTranscendent(player)) return false;
        var nativeJob = JudgmentNativeAccess.view(player);
        return nativeJob.filter(v -> v.system() && v.soulWarden() && v.nativeFinished()).isPresent()
                && JudgmentTrialStore.read(player).filter(s -> s.certified(JudgmentTrialProgress.Trial.AUTHORITY)).isPresent()
                && SansAuthorityProgression.hasClaimedAuthority(player);
    }
    private static Optional<Loaded> read(ServerPlayer player) {
        if (!serverPlayer(player)) return Optional.empty();
        var encoded = SansAuthorityProgression.godQuest(player);
        if (encoded.isEmpty()) return Optional.empty();
        var old = CACHE.get(player);
        if (old != null && old.encoded().equals(encoded.get())) return Optional.of(old);
        var decoded = SansGodQualificationQuest.decode(player.getUUID(), encoded.get());
        if (decoded.isEmpty()) { CACHE.remove(player); return Optional.empty(); }
        var next = new Loaded(encoded.get(), decoded.get()); CACHE.put(player, next); return Optional.of(next);
    }
    private static boolean write(ServerPlayer player, Loaded old, SansGodQualificationQuest next) {
        if (!prerequisites(player)) return false;
        String encoded = next.encode();
        if (!SansGodQualificationQuest.validTransition(player.getUUID(), old.encoded(), encoded)
                || !SansAuthorityProgression.compareAndSetGodQuest(player, old.encoded(), encoded)) return false;
        CACHE.put(player, new Loaded(encoded, next)); return true;
    }
    public static boolean qualified(ServerPlayer player) {
        return prerequisites(player) && read(player).map(Loaded::quest).filter(q -> q.claimed() && q.complete()).isPresent();
    }
    public static String lockReason(ServerPlayer player) {
        if (!prerequisites(player)) return "Requires the real finished Soul Warden lineage, native System, new Transcendent qualification and claimed True Authority.";
        var saved = read(player);
        if (saved.isEmpty()) return "God-qualification journal is unavailable; the original saved data is preserved.";
        if (saved.get().quest().claimed()) return "";
        if (!saved.get().quest().started()) return "Start the separate earned God-qualification quest with /hunterjudgment god start.";
        if (saved.get().quest().complete()) return "All new God-quest evidence is complete. Use /hunterjudgment god claim before entering Ascension.";
        return "Complete the post-Authority God quest: " + saved.get().quest().completedGoals() + "/" + SansGodQualificationQuest.goals().size() + " objectives.";
    }
    public static String start(ServerPlayer player) {
        if (!survival(player)) return "Start the God-qualification quest as the living survival player using ordinary native resources.";
        if (!prerequisites(player)) return lockReason(player);
        var saved = read(player);
        if (saved.isEmpty()) return lockReason(player);
        if (saved.get().quest().started()) return saved.get().quest().claimed() ? "God qualification is already earned; Ascension has its own admission and trial." : "The God-qualification quest is already active. Its fresh evidence is preserved.";
        var next = saved.get().quest().start(UUID.randomUUID(), clock(player));
        if (next.isEmpty() || !write(player, saved.get(), next.get())) return "The God quest could not start because its prerequisites or saved journal changed.";
        return "God-qualification quest started. Earn three useful outcomes in separate real encounters for each of the six branches, hit with each paid native arsenal form and perform one real native defense. Only new outcomes count; /hunterjudgment god status shows your evidence.";
    }
    public static String claim(ServerPlayer player) {
        if (!survival(player) || !prerequisites(player)) return lockReason(player).isEmpty() ? "Claim God qualification in survival with ordinary native resources." : lockReason(player);
        var saved = read(player); if (saved.isEmpty()) return lockReason(player);
        if (saved.get().quest().claimed()) return "God qualification was already claimed. Ascension completion remains separately required.";
        var claimed = saved.get().quest().claim(clock(player));
        if (claimed.isEmpty()) return lockReason(player);
        if (!write(player, saved.get(), claimed.get())) return "God qualification could not be claimed because its prerequisites or saved journal changed.";
        return "God qualification earned from the completed quest. The separate Ascension trial is now eligible; Gaster Armageddon still requires that trial. Native rank, job, stats and resources were preserved.";
    }

    /** Called only by the shared final server-outcome path after native/farm filtering. */
    public static void observe(ServerPlayer player, MasteryEvidence event) {
        if (!survival(player) || event == null || event.tick() != clock(player) || event.temporary() || event.training()) return;
        var saved = read(player);
        if (saved.isEmpty() || !saved.get().quest().started() || saved.get().quest().claimed() || !prerequisites(player)) return;
        var ability = PowerCatalog.get().abilities().get(event.abilityId());
        if (ability == null || !ability.family().equals("sans") || !NativeHunterAccess.hasLearned(player, ability.name())) return;
        var next = saved.get().quest().observe(event);
        if (next == saved.get().quest() || !write(player, saved.get(), next)) return;
        if (next.complete() && !saved.get().quest().complete())
            player.sendSystemMessage(Component.literal("God-qualification quest objectives complete. /hunterjudgment god claim records your earned qualification; Ascension remains a separate trial."));
    }
    private static long clock(ServerPlayer player) { return player.getServer().overworld().getGameTime(); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { CACHE.clear(); }
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hunterjudgment").then(Commands.literal("god")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("status").executes(c -> status(c.getSource())))
                .then(Commands.literal("start").executes(c -> message(c.getSource(), start(c.getSource().getPlayerOrException()))))
                .then(Commands.literal("claim").executes(c -> message(c.getSource(), claim(c.getSource().getPlayerOrException()))))));
    }
    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException(); var saved = read(player);
        message(source, lockReason(player).isEmpty() ? "God qualification is earned. Ascension is a separate trial." : lockReason(player));
        if (saved.isEmpty()) return 0;
        var quest = saved.get().quest();
        for (var goal : SansGodQualificationQuest.goals()) {
            var progress = quest.evidence().getOrDefault(goal.challenge().id(), ChallengeProgress.EMPTY);
            message(source, goal.label() + ": " + progress.outcomes() + "/" + goal.challenge().outcomes()
                    + " outcomes, " + progress.encounters().size() + "/" + goal.challenge().distinctEncounters() + " encounters.");
        }
        message(source, "One credit per branch per encounter; all outcomes require real hostile pressure. Old certificates, neutral targets, temporary summons, free casts and client claims do not count.");
        return 1;
    }
    private static int message(CommandSourceStack source, String text) { source.sendSuccess(() -> Component.literal(text), false); return 1; }
}
