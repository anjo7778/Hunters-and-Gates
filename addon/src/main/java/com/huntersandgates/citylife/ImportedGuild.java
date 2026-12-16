package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Step;
import com.huntersandgates.citylife.ImportedPremises.Survey;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** A single native guild at an approved headquarters. The optional second door
 * separates the public approach from the members' portion of the same route. */
public final class ImportedGuild extends ImportedInstitution {
    private final UUID guild;
    private final int threshold;

    ImportedGuild(ServerLevel level, ImportedPremises index, Survey survey, String importedId,
                  String facility, PremisesProof proof, String approvedDigest, UUID guild, Position membersFrom) {
        super(level,index,survey,importedId,facility,proof,approvedDigest,FacilityKind.GUILD_HQ);
        this.guild = Objects.requireNonNull(guild);
        var route = site.route();
        threshold = membersFrom == null ? route.size() : route.indexOf(membersFrom);
        if (threshold <= route.indexOf(site.entrance()) || threshold == route.size()-1)
            throw new IllegalArgumentException("Expected a separate members' door before the desk");
    }

    public UUID guild() { return guild; }
    public boolean privateDesk() { return threshold < site.route().size(); }

    public boolean boundaryIntact() {
        return !privateDesk() || survey.step(site.route().get(threshold)) == Step.DOOR;
    }

    /** Only a reviewed lower half can be considered for handle operation.
     * The desk, containers and all unreviewed blocks stay outside this grant. */
    public boolean handle(Position target) {
        return target != null && (target.equals(site.entrance())
                || privateDesk() && target.equals(site.route().get(threshold)))
                && survey.step(target) == Step.DOOR;
    }

    /** Full approach and assignment must already have passed. Require somewhere
     * to stand beyond the public door before the first restricted step. Publish
     * only the sidewalk through the exterior door, even for a member. */
    java.util.Optional<java.util.List<Position>> publicEntrance() {
        return publicEntrance(site,threshold,survey);
    }

    static java.util.Optional<java.util.List<Position>> publicEntrance(
            ImportedPremises.Site site, int threshold, Survey survey) {
        var route = site.route();
        int door = route.indexOf(site.entrance());
        if (site.kind() != FacilityKind.GUILD_HQ || threshold <= door+1 || threshold > route.size()
                || survey.step(site.entrance()) != Step.DOOR
                || threshold < route.size() && survey.step(route.get(threshold)) != Step.DOOR)
            return java.util.Optional.empty();
        for (int i=door+1; i<threshold; i++) {
            var step = survey.step(route.get(i));
            if (step == Step.FLOOR || step == Step.LOWER_FLOOR)
                return java.util.Optional.of(site.entranceRoute());
            if (step == null || step == Step.DOOR || step == Step.BLOCKED) break;
        }
        return java.util.Optional.empty();
    }

    public enum Passage { DENY, EXIT_ONLY, RECEPTION, MEMBERS }

    /** Geometry only. Use CityInstitutionService.guildPassage for permission. Check
     * one consecutive step against current loaded supports and the native swept
     * volume. Damage behind an occupant must not disable the remaining way out. */
    public Passage classify(ServerPlayer player, Position to, BiPredicate<Position,Position> safeStep) {
        if (to == null || safeStep == null || !present(player)) return Passage.DENY;
        var p = player.blockPosition();
        var route = site.route();
        var from = route.stream().filter(cell -> same(cell,p)).findFirst().orElse(null);
        if (from == null) return Passage.DENY;
        int i = route.indexOf(from), j = route.indexOf(to);
        if (i < 0 || j < 0 || Math.abs(i-j) != 1) return Passage.DENY;
        Step a = survey.step(from), b = survey.step(to);
        if (!intact(i,a) || !intact(j,b) || !a.connects(from,b,to) || !safeStep.test(from,to))
            return Passage.DENY;
        if (j < i) return Passage.EXIT_ONLY;
        return j >= threshold ? Passage.MEMBERS : Passage.RECEPTION;
    }

    private boolean intact(int i, Step step) {
        if (step == null || step == Step.BLOCKED) return false;
        if (i == 0) return step == Step.SIDEWALK || step == Step.LOWER_SIDEWALK;
        if (i == threshold || site.route().get(i).equals(site.entrance())) return step == Step.DOOR;
        return i != site.route().size()-1 || step == Step.FLOOR;
    }
}
