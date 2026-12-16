package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import java.util.Objects;
import java.util.UUID;

/** Server-reviewed vacant reservation for one existing home template. A deed alone
 * never grants permission to clear a building or to develop open terrain. */
public record TemplatePlot(String deed, String address, int country, int city, String infrastructure,
                           String approval, FacilityKind kind, String template, Bounds plot,
                           Bounds building, Position entrance, Position approach) {
    public record Bounds(Position low, Position high) {
        public Bounds {
            if (low.x() > high.x() || low.y() > high.y() || low.z() > high.z())
                throw new IllegalArgumentException("Inverted reservation");
        }
        boolean contains(Position p) {
            return low.x() <= p.x() && p.x() <= high.x() && low.y() <= p.y() && p.y() <= high.y()
                    && low.z() <= p.z() && p.z() <= high.z();
        }
    }

    public TemplatePlot {
        CityLifeState.key(deed);
        CityLifeState.text(address,160);
        CityLifeState.geography(country,city);
        CityLifeState.key(template);
        Objects.requireNonNull(plot);
        Objects.requireNonNull(building);
        Objects.requireNonNull(entrance);
        Objects.requireNonNull(approach);
        if (!infrastructure.matches("[a-f0-9]{64}") || !approval.matches("[a-f0-9]{64}")
                || kind != FacilityKind.HOUSE && kind != FacilityKind.MANSION)
            throw new IllegalArgumentException("Unapproved residential template");
    }

    /** Both horizontal dimensions include the forecourt. Bounds include all AIR
     * writes, the four-block foundation and the template's entire roof envelope. */
    boolean fits() {
        var lo = building.low();
        var hi = building.high();
        int ground = entrance.y()-1;
        return plot.contains(lo) && plot.contains(hi)
                && hi.x()-lo.x()+1 == kind.width() && hi.z()-lo.z()+1 == kind.depth()
                && lo.y() == ground-4 && hi.y() == ground+Math.max(12,kind.floors()*5+8)
                && building.contains(entrance) && !building.contains(approach)
                && approach.y() == entrance.y()
                && Math.abs(entrance.x()-approach.x()) + Math.abs(entrance.z()-approach.z()) == 1;
    }

    enum Safety { SAFE, UNLOADED, UNSAFE }
    public enum Cell { VACANT, OWN_MARKER, PLAYER_EDIT, OCCUPIED, INFRASTRUCTURE, UNLOADED }

    /** Read only loaded cells. VACANT attests the reviewed baseline and no edit,
     * block entity, protected volume, utility or transit conflict, including below
     * ground. OWN_MARKER requires an unchanged temporary block of this exact job.
     * Access includes street connection, approach, forecourt, door and headroom. */
    public interface Survey {
        TemplatePlot reviewed(String deed);
        boolean loaded(TemplatePlot plot);
        boolean accessible(TemplatePlot plot);
        /** Check below-foundation rights of way, including deeper subway easements. */
        boolean undergroundClear(TemplatePlot plot);
        Cell cell(UUID project, int x, int y, int z);
    }

    boolean controlled(CityLifeState state, UUID actor, long version) {
        var p = state.property(deed);
        return infrastructure.equals(state.infrastructureFingerprint()) && p != null
                && p.mayManage(actor) && p.version() == version && !p.listed() && p.renter() == null
                && p.kind().equals(kind.name()) && p.country() == country && p.city() == city
                && p.address().equals(address) && state.repairs().stream()
                .noneMatch(job -> deed.equals(job.facility()) && !job.complete());
    }

    Safety inspect(Survey survey, UUID project, boolean staged) {
        if (!fits() || !equals(survey.reviewed(deed))) return Safety.UNSAFE;
        if (!survey.loaded(this)) return Safety.UNLOADED;
        if (!survey.accessible(this) || !survey.undergroundClear(this)) return Safety.UNSAFE;
        var lo = building.low();
        var hi = building.high();
        for (int x=lo.x(); x<=hi.x(); x++) {
            for (int z=lo.z(); z<=hi.z(); z++) {
                for (int y=lo.y(); y<=hi.y(); y++) {
                    var cell = survey.cell(project,x,y,z);
                    if (cell == Cell.UNLOADED) return Safety.UNLOADED;
                    if (cell != Cell.VACANT && !(staged && cell == Cell.OWN_MARKER)) return Safety.UNSAFE;
                }
            }
        }
        return Safety.SAFE;
    }
}
