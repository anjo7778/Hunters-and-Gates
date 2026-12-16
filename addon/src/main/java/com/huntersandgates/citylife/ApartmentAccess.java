package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.OwnerKind;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.CityLifeState.Property;
import com.huntersandgates.citylife.HotelStay.Movement;
import com.huntersandgates.citylife.ImportedPremises.Site;
import com.huntersandgates.citylife.ImportedPremises.Step;
import com.huntersandgates.citylife.ImportedPremises.Survey;
import java.lang.ref.WeakReference;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.server.level.ServerPlayer;

/** One approved apartment. Keep this binding on the server and discard it on
 * uninstall. The city deed remains the authority for entry and settlement. */
public final class ApartmentAccess {
    private final ImportedServiceAccess access;
    private final ImportedPremises district;
    private final Survey survey;
    private final String id;
    private final Site site;
    private final ImportedRoom room;

    ApartmentAccess(ImportedServiceAccess access, ImportedPremises district, Survey survey,
                    String id, Site site, ImportedRoom room) {
        this.access = access;
        this.district = district;
        this.survey = survey;
        this.id = id;
        this.site = site;
        this.room = room;
    }

    public record Listing(String id, String address, long version, long nightlyRent) {}

    boolean atThreshold(ServerPlayer player) {
        int door = site.route().indexOf(room.door());
        var hall = site.route().get(door-1);
        return !player.isPassenger() && ImportedRoom.adjacent(hall,room.door())
                && hall.equals(ImportedServiceAccess.feet(player));
    }

    /** Read the original rent terms at the server-observed lower door. Confirm
     * via ImportedServiceAccess.rent, which repeats the hall and vacancy checks. */
    public Optional<Listing> rental(ServerPlayer player, Position clicked) {
        if (!room.door().equals(clicked) || !access.present(player)) return Optional.empty();
        var state = CityLifeService.state(player.server);
        if (!access.housing(player,id,state)) return Optional.empty();
        var deed = state.property(id);
        long cycle = CityLifeService.cycle(player.server);
        if (cycle < 0 || deed.owner().kind() != OwnerKind.PUBLIC || deed.nightlyRent() < 1
                || deed.renter() != null && cycle < deed.rentalUntil()) return Optional.empty();
        return Optional.of(new Listing(id,deed.address(),deed.version(),deed.nightlyRent()));
    }

    /** Evaluate a single actual crossing. The owner checks loaded swept bounds,
     * collision, occupancy, hazards and protection. Never use this as a teleport. */
    public Movement step(ServerPlayer player, Position to, BiPredicate<Position,Position> safeStep) {
        if (!access.present(player) || player.isPassenger() || to == null || safeStep == null)
            return Movement.DENY;
        var from = ImportedServiceAccess.feet(player);
        if (from == null) return Movement.DENY;
        if (!room.protects(from) && !room.protects(to)) return Movement.OUTSIDE;
        var state = CityLifeService.state(player.server);
        long cycle = CityLifeService.cycle(player.server);
        boolean allowed = cycle >= 0 && district.ready(state,id,survey)
                && state.property(id).mayEnter(player.getUUID(),cycle);
        var move = HotelStay.crossing(site,room,from,to,allowed);
        if (move == Movement.DENY || !passable(from) || !passable(to) || !safeStep.test(from,to))
            return Movement.DENY;
        return move;
    }

    // Closure or damage elsewhere cannot strand a resident. A broken exit
    // itself requires native safe recovery. Side cells require the live sweep.
    private boolean passable(Position cell) {
        if (!site.route().contains(cell)) return true;
        Step step = survey.step(cell);
        return step != null && step != Step.BLOCKED && (!cell.equals(room.door()) || step == Step.DOOR);
    }

    /** A handle check only. Recheck movement after operating both door halves. */
    public boolean door(ServerPlayer player, Position lower, BiPredicate<Position,Position> operable) {
        if (!room.door().equals(lower)) return false;
        var movement = step(player,lower,operable);
        return movement == Movement.ALLOW || movement == Movement.EXIT_ONLY;
    }

    /** A menu is bound to one connection and one live deed incarnation. */
    public static final class Storage {
        private final ApartmentAccess apartment;
        private final WeakReference<ServerPlayer> connection;
        private final Property deed;
        private final long version;
        private final Position target;

        private Storage(ApartmentAccess apartment, ServerPlayer player, Property deed, Position target) {
            this.apartment = apartment;
            connection = new WeakReference<>(player);
            this.deed = deed;
            version = deed.version();
            this.target = target;
        }

        /** The native menu owner also closes this on disconnect or uninstall. */
        public void close() { connection.clear(); }
    }

    /** Supply the loaded inventory owner's stored identity for this exact component.
     * Keep native reach, claims and container identity checks on every operation. */
    public Optional<Storage> openStorage(ServerPlayer player, Position target, UUID storedOwner) {
        var deed = storageDeed(player,target,storedOwner);
        return deed == null ? Optional.empty() : Optional.of(new Storage(this,player,deed,target));
    }

    public boolean storageCurrent(Storage menu, ServerPlayer player, Position target, UUID storedOwner) {
        if (menu == null) return false;
        boolean current = menu.apartment == this && menu.connection.get() == player
                && menu.target.equals(target) && menu.deed.version() == menu.version
                && menu.deed == storageDeed(player,target,storedOwner);
        if (!current) menu.close();
        return current;
    }

    private Property storageDeed(ServerPlayer player, Position target, UUID storedOwner) {
        if (!access.present(player) || player.isPassenger() || !player.getUUID().equals(storedOwner)
                || target == null || !room.interior(target) || site.route().contains(target)
                || room.foot().equals(target) || room.head().equals(target)) return null;
        var feet = ImportedServiceAccess.feet(player);
        var state = CityLifeService.state(player.server);
        long cycle = CityLifeService.cycle(player.server);
        if (feet == null || !room.interior(feet) || cycle < 0 || !district.ready(state,id,survey)) return null;
        var deed = state.property(id);
        boolean tenant = deed.owner().kind() == OwnerKind.PUBLIC && storedOwner.equals(deed.renter())
                && cycle < deed.rentalUntil();
        return (tenant || deed.mayManage(storedOwner)) && deed.mayEnter(storedOwner,cycle) ? deed : null;
    }
}
