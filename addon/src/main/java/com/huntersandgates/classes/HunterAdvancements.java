package com.huntersandgates.classes;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.*;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;

/** Adapts an earned native job to class techniques. Never assigns a job, class, claim or resource. */
public final class HunterAdvancements {
    private HunterAdvancements() {}

    /** Release discovery never unregisters a Vessel or changes its native saved identity. */
    public static boolean permitsNewVessel(Vessel vessel) {
        if (!com.huntersandgates.release.Alpha1Profile.scopedAcquisitions()) return true;
        return vessel != null && MonarchRoster.byVesselId(vessel.id().toString())
                .filter(job -> com.huntersandgates.release.Alpha1Profile.permitsNewAdvancement(job.id())).isPresent();
    }

    /** Native login/respawn reconciliation may restore the same earned job and its claim.
     * New acquisitions still pass through the native quest/claim owner after this scope check. */
    public static boolean permitsAssignment(Entity actor, Vessel vessel) {
        if (!com.huntersandgates.release.Alpha1Profile.scopedAcquisitions()) return true;
        if (actor == null || vessel == null) return false;
        return VesselRegistry.of(actor).filter(existing -> existing.id().equals(vessel.id())).isPresent()
                || permitsNewVessel(vessel);
    }

    /** Synced native identity is sufficient for client presentation, never for cast admission. */
    public static Optional<MonarchRoster.Definition> presentationDefinition(LivingEntity actor){
        if(actor==null)return Optional.empty();
        if(!actor.level().isClientSide())return definition(actor);
        return net.solocraft.api.vessel.VesselRegistry.of(actor)
                .flatMap(v->MonarchRoster.byVesselId(v.id().toString()));
    }

    public static Optional<MonarchRoster.Definition> definition(LivingEntity actor) {
        if (actor == null || actor.getServer() == null || !actor.getServer().isSameThread()) return Optional.empty();
        var earned = MonarchNativeAccess.definition(actor);
        if (actor instanceof ServerPlayer player) {
            // The fresh Association path is identity-bound. Do not ask
            // awakened() here, because its ownership check calls definition().
            if (earned.filter(job->job.id().equals("judgment")).isPresent()
                    && com.huntersandgates.families.sans.ranged.JudgmentAwakening.registered(player))
                return NativeHunterAccess.isAwakened(player) && HunterClassAccess.role(player).isPresent()
                        ? earned : Optional.empty();
            // Ashborn is earned through SLR's configurable first Job Change. Its
            // native claim is the authority; a second fixed level 100 requirement
            // would hide a legitimate level 40 completion (or a preserved save).
            int minimum = earned.map(d -> switch (d.id()) {
                case "shadow" -> 0;
                case "judgment" -> 40;
                default -> 100;
            }).orElse(100);
            if (!NativeHunterAccess.isSystemPlayer(player) || NativeHunterAccess.level(player) < minimum
                    || HunterClassAccess.role(player).isEmpty()) return Optional.empty();
            return earned.filter(d -> MonarchNativeAccess.claimKey(d)
                    .filter(key -> MonarchNativeAccess.holdsClaim(player.server, player.getUUID(), key)).isPresent());
        }
        // The Society adapter already verifies saved career, stable identity and the native claim.
        return earned;
    }

    public static boolean supports(MonarchRoster.Definition job, PowerCatalog.Ability ability) {
        if (job == null || ability == null || PowerCatalog.get().abilities().get(ability.id()) != ability) return false;
        // This native-owned route requires Ashborn Shadow Exchange. Its stable
        // legacy sans identifier cannot grant Soul Warden a second native job.
        if(com.huntersandgates.families.sans.SansDimensionalRoutes.ID.equals(ability.id()))return job.id().equals("shadow");
        var exactJob = MonarchTechniques.requiredIdentity(ability.id());
        return exactJob.isPresent() ? exactJob.get().equals(job.id()) : job.supportedFamilies().contains(ability.family());
    }

    public static boolean isAdvancementSkill(String id) {
        var ability=PowerCatalog.get().abilities().get(id);
        return MonarchRoster.definitions().stream().anyMatch(job->supports(job,ability));
    }

    public static boolean permits(LivingEntity actor, PowerCatalog.Ability ability) {
        return ability!=null&&!(actor instanceof ServerPlayer && MonarchTechniques.npcOnly(ability.id()))
                && definition(actor).filter(d -> supports(d, ability)).isPresent()
                &&(!(actor instanceof ServerPlayer player)||portfolio(player).isPresent());
    }

    /** An authenticated earned job certifies the advanced class baseline.
     * Existing research/outcome witnesses survive; Transcendent still requires its original milestones. */
    public static PowerPortfolio certify(PowerPortfolio previous, MonarchRoster.Definition job) {
        return certify(previous,job,PowerMastery.MASTER);
    }

    private static PowerPortfolio certify(PowerPortfolio previous, MonarchRoster.Definition job,PowerMastery baseline) {
        var next = previous;
        for (String family : new java.util.TreeSet<>(job.supportedFamilies())) {
            if (!next.owns(family)) next = next.acquire(family);
            var progress = next.families().get(family);
            if (progress.earned().ordinal() < baseline.ordinal())
                next = next.progress(family, progress.preserveLegacy(baseline, Set.of()));
        }
        return next;
    }

    /** Read only an existing checkpoint belonging to the actor's actual native
     * Vessel and claim. Historical research remains displayable below today's
     * cast-level threshold; this never initializes, certifies or writes progress.
     * Admission and progression writers still require definition(player). */
    public static Optional<PowerPortfolio> savedPortfolio(ServerPlayer player) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread()
                || !NativeHunterAccess.isSystemPlayer(player) || HunterClassAccess.role(player).isEmpty()
                || !player.hasData(PowerProfiles.CLASS_ADVANCEMENTS)) return Optional.empty();
        var job = MonarchNativeAccess.definition(player).filter(definition -> MonarchNativeAccess.claimKey(definition)
                .filter(key -> MonarchNativeAccess.holdsClaim(player.server, player.getUUID(), key)).isPresent()).orElse(null);
        if (job == null) return Optional.empty();
        var saved = player.getData(PowerProfiles.CLASS_ADVANCEMENTS);
        if (!valid(saved)) return Optional.empty();
        var jobs = saved.getCompound("jobs");
        if (!jobs.contains(job.nativeVesselId(), Tag.TAG_COMPOUND)) return Optional.empty();
        try {
            var value = PowerPortfolioNbt.read(jobs.getCompound(job.nativeVesselId()));
            return value.families().keySet().equals(job.supportedFamilies()) ? Optional.of(value) : Optional.empty();
        } catch (RuntimeException unknown) { return Optional.empty(); }
    }

    /** Separate versioned checkpoint: legacy family/progression attachments are never rewritten. */
    public static Optional<PowerPortfolio> portfolio(ServerPlayer player) {
        var job = definition(player).orElse(null);
        if (job == null) return Optional.empty();
        var saved = player.getData(PowerProfiles.CLASS_ADVANCEMENTS);
        if (!valid(saved)) return Optional.empty();
        var jobs = saved.getCompound("jobs");
        String key = job.nativeVesselId();
        try {
            if (jobs.contains(key)) {
                if (!jobs.contains(key, Tag.TAG_COMPOUND)) return Optional.empty();
                var value = PowerPortfolioNbt.read(jobs.getCompound(key));
                return value.families().keySet().equals(job.supportedFamilies()) ? Optional.of(value) : Optional.empty();
            }
            var next = PowerPortfolio.EMPTY;
            if (job.id().equals("judgment")
                    && com.huntersandgates.families.sans.ranged.JudgmentAwakening.registered(player)) {
                next=next.acquire("sans");
                return write(player,next) ? Optional.of(next) : Optional.empty();
            }
            if (player.hasData(PowerProfiles.PROGRESSION)) {
                try {
                    var legacy = PowerPortfolioNbt.read(player.getData(PowerProfiles.PROGRESSION));
                    if(player.hasData(PowerProfiles.FAMILY)&&player.getData(PowerProfiles.FAMILY).equals("1:"+legacy.primary()))
                        for (String family : new java.util.TreeSet<>(job.supportedFamilies()))
                            if (legacy.owns(family)) next = next.acquire(family).progress(family, legacy.families().get(family));
                } catch (RuntimeException unknownLegacy) { /* Original remains untouched. */ }
            }
            // A native trial winner keeps the historical baseline. An independent
            // choice only enrolls its families. Previously earned progress above
            // Beginner is retained by certify, and existing portfolios return above.
            var baseline=com.huntersandgates.monarch.NaturalMonarchChoice.independent(player)
                    ?PowerMastery.BEGINNER
                    :PowerMastery.min(PowerMastery.MASTER,PowerMastery.fromNativeLevel(NativeHunterAccess.level(player)));
            next = certify(next, job,baseline);
            return write(player, next) ? Optional.of(next) : Optional.empty();
        } catch (RuntimeException unknown) { return Optional.empty(); }
    }

    public static boolean write(ServerPlayer player, PowerPortfolio next) {
        var job = definition(player).orElse(null);
        if (job == null || !next.families().keySet().equals(job.supportedFamilies())) return false;
        var saved = player.getData(PowerProfiles.CLASS_ADVANCEMENTS).copy();
        if (!valid(saved)) return false;
        var jobs = saved.getCompound("jobs").copy();
        String key = job.nativeVesselId();
        try {
            if (jobs.contains(key) && (!jobs.contains(key, Tag.TAG_COMPOUND)
                    || !next.preserves(PowerPortfolioNbt.read(jobs.getCompound(key))))) return false;
            jobs.put(key, PowerPortfolioNbt.write(next));
            if (jobs.size() > MonarchRoster.definitions().size()) return false;
            saved.putInt("schema", 1); saved.put("jobs", jobs);
            player.setData(PowerProfiles.CLASS_ADVANCEMENTS, saved);
            return true;
        } catch (RuntimeException invalid) { return false; }
    }

    private static boolean valid(CompoundTag saved) {
        return saved.isEmpty() || saved.getAllKeys().equals(Set.of("schema", "jobs"))
                && saved.contains("schema", Tag.TAG_INT) && saved.getInt("schema") == 1
                && saved.contains("jobs", Tag.TAG_COMPOUND)
                && saved.getCompound("jobs").size() <= MonarchRoster.definitions().size();
    }
}
