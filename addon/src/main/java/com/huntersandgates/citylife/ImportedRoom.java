package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.ImportedPremises.Site;
import java.util.function.BiPredicate;

/** One reviewed rectangular dwelling, excluding its outer walls, floor and ceiling.
 * The private threshold is distinct from the public building entrance. */
public record ImportedRoom(Position min, Position max, Position door, Position foot, Position head) {
    public enum Part { FLOOR, WALL, CEILING, LOWER_DOOR, UPPER_DOOR, BED_FOOT, BED_HEAD }

    public ImportedRoom {
        if (min.y() < -63 || max.y() > 318 || max.y() - min.y() < 1 || max.y() - min.y() > 7
                || max.x() - min.x() < 1 || max.x() - min.x() >= 16
                || max.z() - min.z() < 1 || max.z() - min.z() >= 16
                || min.x() <= -2_000_000 || min.z() <= -2_000_000
                || max.x() >= 2_000_000 || max.z() >= 2_000_000)
            throw new IllegalArgumentException("Unbounded dwelling");
        if (door.y() != min.y() || !((door.x() == min.x()-1 || door.x() == max.x()+1)
                && door.z() >= min.z() && door.z() <= max.z()
                || (door.z() == min.z()-1 || door.z() == max.z()+1)
                && door.x() >= min.x() && door.x() <= max.x()))
            throw new IllegalArgumentException("Door must be on one face");
        if (!inside(min,max,foot) || !inside(min,max,head) || foot.y() != min.y()
                || !adjacent(foot,head)) throw new IllegalArgumentException("Incomplete bed");
    }

    private static boolean inside(Position min, Position max, Position p) {
        return p.x() >= min.x() && p.x() <= max.x() && p.z() >= min.z() && p.z() <= max.z()
                && p.y() >= min.y() && p.y() <= max.y();
    }

    static boolean adjacent(Position a, Position b) {
        return a.y() == b.y() && Math.abs(a.x()-b.x()) + Math.abs(a.z()-b.z()) == 1;
    }

    boolean interior(Position p) {
        return inside(min,max,p);
    }

    public boolean protects(Position p) {
        return interior(p) || p.x() == door.x() && p.z() == door.z()
                && (p.y() == door.y() || p.y() == door.y()+1);
    }

    boolean intersectsColumn(Position p) {
        if (p.y()-1 > max.y() || p.y()+1 < min.y()) return false;
        return p.x() >= min.x() && p.x() <= max.x() && p.z() >= min.z() && p.z() <= max.z()
                || p.x() == door.x() && p.z() == door.z() && p.y()-1 <= door.y()+1;
    }

    boolean overlaps(ImportedRoom other) {
        // Two private interiors need at least one wall, floor or ceiling between them.
        boolean separate = max.x()+1 < other.min.x() || other.max.x()+1 < min.x()
                || max.y()+1 < other.min.y() || other.max.y()+1 < min.y()
                || max.z()+1 < other.min.z() || other.max.z()+1 < min.z();
        return !separate || intersectsColumn(other.door) || other.intersectsColumn(door);
    }

    /** No entry by an alternate wall, public corridor through the room, or distant bed. */
    public boolean fits(Site site) {
        int threshold = site.route().indexOf(door);
        if (!site.kind().residential() || threshold < site.route().indexOf(site.entrance())
                || threshold == site.route().size()-1
                || !(adjacent(site.destination(),foot) || adjacent(site.destination(),head))) return false;
        for (int i=0; i<site.route().size(); i++) {
            var p = site.route().get(i);
            if (i < threshold && protects(p) || i > threshold && !inside(min,max,p)
                    || p.equals(foot) || p.equals(head)) return false;
        }
        return true;
    }

    /** Check the entire envelope, including corners, rather than sampling four walls. */
    public boolean intact(BiPredicate<Position,Part> check) {
        if (!check.test(foot,Part.BED_FOOT) || !check.test(head,Part.BED_HEAD)) return false;
        for (int x=min.x()-1; x<=max.x()+1; x++) for (int z=min.z()-1; z<=max.z()+1; z++) {
            if (!check.test(new Position(x,min.y()-1,z),Part.FLOOR)
                    || !check.test(new Position(x,max.y()+1,z),Part.CEILING)) return false;
            if (x >= min.x() && x <= max.x() && z >= min.z() && z <= max.z()) continue;
            for (int y=min.y(); y<=max.y(); y++) {
                Position p = new Position(x,y,z);
                Part part = p.equals(door) ? Part.LOWER_DOOR : protects(p) ? Part.UPPER_DOOR : Part.WALL;
                if (!check.test(p,part)) return false;
            }
        }
        return true;
    }
}
