package com.huntersandgates.society.civic;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.generation.EraFoundingPolicy;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/**
 * A read-only projection of the saved founding policy and the existing committed
 * world-history receipts. This is not an era selector or another progress ledger.
 * Absent policy means an existing world keeps all of its previous service rules.
 */
public final class EraInstitutionAvailability {
    public record Availability(boolean governed, boolean licensing, boolean academy,
            boolean advancedServices, boolean associationObserved, boolean fieldObserved,
            boolean industryObserved) {
        public boolean provisional() { return governed && !licensing; }

        public String academyNotice() {
            if (academy) return "The regional Hunter academy may operate with an available qualified instructor.";
            if (!associationObserved && !fieldObserved)
                return "Hunter teaching is not organized here yet. A qualified Association worker and a verified local field success are required. Provisional registration and eligible native Gates remain available.";
            if (!associationObserved)
                return "A qualified Association worker has not yet organized Hunter teaching in this region. Provisional registration and eligible native Gates remain available.";
            return "The regional Hunter academy awaits a verified local field success. Provisional registration and eligible native Gates remain available.";
        }

        public String advancedNotice() {
            if (!licensing)
                return "Advanced Hunter equipment services await a staffed regional Association and verified field experience. Basic equipment, raw materials and ordinary trade remain available.";
            return "Advanced Hunter equipment services await the first completed regional Hunter-material or equipment sale, or a paid Hunter crafting commission. Basic equipment and ordinary trade remain available.";
        }
    }

    private static final Availability LEGACY = new Availability(false, true, true, true, false, false, false);
    private EraInstitutionAvailability() {}

    /** Pure policy rule; backstory and client claims are never supplied as evidence. */
    public static Availability project(EraFoundingPolicy policy, boolean staffedAssociation,
            boolean actualFieldSuccess, boolean committedHunterIndustry) {
        if (policy == null) return LEGACY;
        boolean organized = staffedAssociation && actualFieldSuccess;
        boolean licensing = policy.licensingAvailable() || organized;
        return new Availability(true, licensing, policy.academyAvailable() || organized,
                policy.advancedServicesAvailable() || licensing && committedHunterIndustry,
                staffedAssociation, actualFieldSuccess, committedHunterIndustry);
    }

    /** Only existing source-event receipts can develop a new-policy region after founding. */
    public static Availability forCountry(MinecraftServer server, int country) {
        var policy = EraFoundingPolicy.configured(server).orElse(null);
        if (policy == null) return LEGACY;
        var history = NativeChronicleRuntime.configured(server).orElse(null);
        return project(policy, history, country);
    }

    public static Availability project(EraFoundingPolicy policy, WorldChronicle history, int country) {
        if (policy == null) return LEGACY;
        if (history == null || country < 0) return project(policy, false, false, false);
        UUID region = CivicChronicleSource.countryRegion(history.seed(), country);
        if (!history.containsRegion(region)) return project(policy, false, false, false);
        return project(policy,
                history.hasMilestone(region, WorldChronicle.Kind.ASSOCIATION_STAFFED_OBSERVED),
                history.hasMilestone(region, WorldChronicle.Kind.HUNTER_RAID_CLEAR)
                        || history.hasMilestone(region, WorldChronicle.Kind.HUNTER_RESCUE),
                history.hasMilestone(region, WorldChronicle.Kind.HUNTER_INDUSTRY_OBSERVED));
    }

    public static Availability forActor(MinecraftServer server, UUID actor) {
        if (EraFoundingPolicy.configured(server).isEmpty()) return LEGACY;
        var countries = CountryServer.data(server);
        var citizen = !countries.healthy() || actor == null ? null : countries.state().citizen(actor);
        return forCountry(server, citizen == null ? -1 : citizen.residence());
    }

    /** A deterministic initial age only; callers must prove a new original founder first. */
    public static int founderAge(EraFoundingPolicy policy, UUID id) {
        if (policy == null || id == null) throw new IllegalArgumentException("A saved original founding policy and identity are required");
        long mixed = id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 23);
        return policy.founderMinimumAge() + Math.floorMod(mixed,
                policy.founderMaximumAge() - policy.founderMinimumAge() + 1);
    }
}
