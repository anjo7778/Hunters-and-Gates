package com.huntersandgates.society.commerce;

import com.huntersandgates.citylife.InstalledInstitutions;
import com.huntersandgates.citylife.WorkshopFreight;
import com.huntersandgates.citylife.WorkshopFreight.Endpoint;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

import static com.huntersandgates.society.commerce.CommerceState.*;

/** A comparison value on one paid lot. Never a second stock, payment or travel owner. */
public record WorkshopShipment(UUID lotId, Owner seller, Owner buyer, long dispatched, WorkshopFreight route) {
    /** Trusted server adapter only. Read current records without loading chunks or changing custody.
     * Transit rights and confirmed arrival must refer to this exact lot, owner, dispatch and route.
     * Missing or unloaded evidence returns null/false. Never substitute residence or a capital. */
    public interface Authority {
        InstalledInstitutions installed();
        String consignorOffice(UUID lotId, Owner seller);
        String assignedWorkshop(Owner buyer);
        boolean permitsDispatch(WorkshopShipment shipment);
        boolean confirmedArrival(WorkshopShipment shipment);
    }

    public WorkshopShipment {
        Objects.requireNonNull(lotId);
        Objects.requireNonNull(route);
        if (seller == null || buyer == null || buyer.kind() != Kind.HUNTER || buyer.equals(seller)
                || seller.kind() != Kind.HUNTER && seller.kind() != Kind.PLAYER || dispatched < 0)
            throw new IllegalArgumentException("Invalid workshop shipment");
    }

    static WorkshopShipment prepare(Lot lot, Owner buyer, long cycle, Authority authority) {
        if (lot.status != LotStatus.FIXED_PRICE || lot.workshopShipment != null || lot.freight != null
                || lot.regionalBid || cycle < lot.ownedSinceCycle || authority == null || lot.stack.isEmpty()
                || lot.authorityFragment != null || lot.authorityReceipt != null
                || lot.owner.kind() != Kind.HUNTER && lot.owner.kind() != Kind.PLAYER) return null;
        var installed = authority.installed();
        if (installed == null) return null;
        var route = installed.workshopRoute(authority.consignorOffice(lot.id, lot.owner),
                authority.assignedWorkshop(buyer)).orElse(null);
        if (route == null || !atSource(lot, route.source())) return null;
        var order = new WorkshopShipment(lot.id, lot.owner, buyer, cycle, route);
        return authority.permitsDispatch(order) ? order : null;
    }

    // The installed route already revalidates the current office and deed version.
    private static boolean atSource(Lot lot, Endpoint source) {
        return lot.stockCountry == source.countryId() && lot.matchesWorkshopSource(
                source.countryId(), source.infrastructure(), source.office(), source.deedVersion());
    }

    boolean dispatchable(Lot lot, Owner customer, long cycle, Authority authority) {
        if (authority == null || !lotId.equals(lot.id) || !seller.equals(lot.owner) || !buyer.equals(customer)
                || dispatched != cycle || lot.status != LotStatus.FIXED_PRICE || !atSource(lot, route.source())
                || lot.workshopShipment != null || lot.freight != null || lot.regionalBid
                || !route.source().office().equals(authority.consignorOffice(lotId, seller))
                || !route.destination().office().equals(authority.assignedWorkshop(buyer))
                || !authority.permitsDispatch(this)) return false;
        var installed = authority.installed();
        return installed != null && installed.currentWorkshopRoute(route);
    }

    /** Called in the existing fixed purchase commit after its sole debit and ownership transfer. */
    void dispatchedTo(Lot lot) {
        lot.workshopShipment = this;
        lot.status = LotStatus.IN_TRANSIT;
        lot.lastActionCycle = dispatched;
    }

    boolean matches(Lot lot) {
        return lot.id.equals(lotId) && buyer.equals(lot.owner) && lot.status == LotStatus.IN_TRANSIT
                && lot.stockCountry == route.source().countryId() && lot.lastActionCycle == dispatched
                && lot.ownedSinceCycle == dispatched && lot.openedCycle <= dispatched && dispatched < lot.endsCycle
                && lot.freight == null && !lot.regionalBid && lot.bidder == null && lot.bids == 0 && lot.bid == 0
                && !lot.equipped && !lot.stack.isEmpty() && lot.reserve > 0 && lot.workshopFor == null
                && lot.refining == null && lot.refiningFor == null && !lot.uniqueAegis && !lot.dutyArmament
                && lot.dungeonMaterialSource == null && lot.authorityFragment == null && lot.authorityReceipt == null
                && lot.accessorySlot.isEmpty() && lot.armorSlot.isEmpty() && lot.armorViewEntity == null
                && lot.pressShop.isEmpty();
    }

    boolean deliver(CommerceState state, Lot lot, long cycle, Authority authority) {
        if (authority == null || state.lot(lotId) != lot || lot.workshopShipment != this || !matches(lot)
                || cycle < dispatched || !route.destination().office().equals(authority.assignedWorkshop(buyer))
                || !authority.confirmedArrival(this)) return false;
        var installed = authority.installed();
        if (installed == null || !installed.currentWorkshopRoute(route)
                || state.lot(lotId) != lot || lot.workshopShipment != this || !matches(lot)) return false;
        lot.stockCountry = route.destination().countryId();
        lot.ownedSinceCycle = cycle;
        lot.lastActionCycle = cycle;
        lot.workshopShipment = null;
        lot.status = LotStatus.STORED;
        state.changed();
        return true;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putUUID("lot", lotId);
        tag.putUUID("seller", seller.id());
        tag.putString("kind", seller.kind().name());
        tag.putUUID("buyer", buyer.id());
        tag.putLong("dispatched", dispatched);
        tag.put("source", write(route.source()));
        tag.put("destination", write(route.destination()));
        return tag;
    }

    private static CompoundTag write(Endpoint e) {
        var tag = new CompoundTag();
        tag.putString("infrastructure", e.infrastructure());
        tag.putString("key", e.cityKey());
        tag.putInt("country", e.countryId());
        tag.putInt("city", e.cityId());
        tag.putString("site", e.site());
        tag.putString("office", e.office());
        tag.putString("physical", e.physicalDigest());
        tag.putLong("deed", e.deedVersion());
        return tag;
    }

    private static Endpoint read(CompoundTag tag) {
        return new Endpoint(tag.getString("infrastructure"), tag.getString("key"), tag.getInt("country"),
                tag.getInt("city"), tag.getString("site"), tag.getString("office"), tag.getString("physical"),
                tag.getLong("deed"));
    }

    static WorkshopShipment load(CompoundTag tag, Lot lot) {
        if (!tag.hasUUID("lot") || !tag.hasUUID("seller") || !tag.hasUUID("buyer"))
            throw new IllegalArgumentException("Missing shipment identity");
        var saved = new WorkshopShipment(tag.getUUID("lot"), new Owner(Kind.valueOf(tag.getString("kind")),
                tag.getUUID("seller")), Owner.hunter(tag.getUUID("buyer")), tag.getLong("dispatched"),
                new WorkshopFreight(read(tag.getCompound("source")), read(tag.getCompound("destination"))));
        if (!saved.save().equals(tag) || !saved.matches(lot))
            throw new IllegalArgumentException("Inconsistent workshop shipment");
        return saved;
    }
}
