package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Site;
import com.huntersandgates.citylife.ImportedPremises.Survey;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;

/** One installed route to an existing office. Service handlers retain payment and permission checks. */
public abstract sealed class ImportedInstitution permits ImportedAssociation, ImportedGuild, ImportedWorkshop, ImportedDealership {
    private final ServerLevel level;
    private final ImportedPremises index;
    final Survey survey;
    final Site site;
    private final String facility;
    private final UUID installation = UUID.randomUUID();

    ImportedInstitution(ServerLevel level, ImportedPremises index, Survey survey, String importedId,
                        String facility, PremisesProof proof, String approvedDigest, FacilityKind kind) {
        this.level = Objects.requireNonNull(level);
        this.index = Objects.requireNonNull(index);
        this.survey = Objects.requireNonNull(survey);
        proof.verify(approvedDigest);
        site = index.sites().get(importedId);
        if (site == null || site.kind() != kind || !survey.accepts(index)
                || !proof.identifies(index,site,survey.counter(site))
                || facility == null || facility.isBlank() || facility.length() > 96)
            throw new IllegalArgumentException("Invalid institution installation");
        this.facility = facility;
    }

    public final String facility() { return facility; }

    /** Session identity only. Never retain a menu across reinstall or world reload. */
    public final UUID installation() { return installation; }

    final boolean present(ServerPlayer player) {
        CountryServer.requireThread(player.server);
        return player.serverLevel() == level && level == player.server.overworld() && !player.isPassenger()
                && player.server.getPlayerList().getPlayer(player.getUUID()) == player
                && player.isAlive() && !player.isRemoved() && !player.isSpectator();
    }

    /** Structural checks only. No property, assignment or membership grant. */
    public final boolean approach(ServerPlayer player, InfrastructurePlan plan, InfrastructurePlan.Facility office) {
        return present(player) && index.infrastructure().equals(plan.fingerprint())
                && facility.equals(office.id()) && approaches(office.entrance())
                && same(survey.counter(site),office.terminal())
                && index.institutionApproach(site,survey,office.kind(),office.countryId(),office.cityId());
    }

    /** Query only the currently installed desk. Join at the sidewalk and stop at the
     * surveyed public door, even when the original plan ends at an earlier forecourt.
     * This opens no menu and reserves neither an employee nor a consignment. */
    public final Optional<List<Position>> entranceRoute(ServerPlayer player) {
        if (player == null || !(this instanceof ImportedAssociation || this instanceof ImportedWorkshop
                || this instanceof ImportedGuild || this instanceof ImportedDealership)
                || !present(player) || !ModList.get().isLoaded("hunter_society")
                || !ModernWorldServer.enabled(level)) return Optional.empty();
        var plan = InfrastructureServer.planFor(level).orElse(null);
        var office = plan == null ? null : plan.facility(facility).orElse(null);
        if (office == null || !approach(player,plan,office) || !level.hasChunkAt(office.terminal())
                || !InfrastructureServer.isReady(level,facility)
                || !level.getBlockState(office.terminal()).is(Blocks.LECTERN)) return Optional.empty();
        var services = SocietyServices.state(player.server);
        if (services == null) return Optional.empty();
        var city = services.cityLife();
        var deed = city.property(facility);
        long cycle = CityLifeService.cycle(player.server);
        if (deed == null || deed.locked() || cycle < 0 || !office.address().equals(deed.address()))
            return Optional.empty();
        if (this instanceof ImportedGuild guild) {
            if (!com.huntersandgates.city.ui.CityInstitutionService.publicGuildReception(player,guild,plan,office))
                return Optional.empty();
            return guild.publicEntrance();
        }
        if (this instanceof ImportedAssociation) {
            if (!CountryServer.data(player.server).healthy()
                    || InstitutionVisit.current(city,plan.fingerprint(),facility,office.kind(),office.countryId(),
                            office.cityId(),player.getUUID(),cycle) == null) return Optional.empty();
        } else if (this instanceof ImportedDealership dealer) {
            if (!dealer.showroomOpen(player,plan,office,city,cycle)) return Optional.empty();
        } else if (!CityEquipmentCounter.staffedApproach(level,plan,office,city)) return Optional.empty();
        return Optional.of(site.entranceRoute());
    }

    /** Pass the original server-observed click on every request. */
    public final boolean matches(ServerPlayer player, Position clicked, InfrastructurePlan plan,
                                 InfrastructurePlan.Facility office) {
        return approach(player,plan,office) && same(clicked,office.terminal())
                && ImportedRoom.adjacent(site.destination(),clicked)
                && same(site.destination(),player.blockPosition());
    }

    // A planned forecourt can precede the actual door. Both must be on the
    // approved route, with the forecourt no farther in than the door.
    private boolean approaches(BlockPos forecourt) {
        for (Position cell : site.route()) {
            if (same(cell,forecourt)) return true;
            if (cell.equals(site.entrance())) break;
        }
        return false;
    }

    static boolean same(Position cell, BlockPos block) {
        return cell != null && block != null && cell.x() == block.getX()
                && cell.y() == block.getY() && cell.z() == block.getZ();
    }
}
