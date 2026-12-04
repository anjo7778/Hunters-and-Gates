package com.huntersandgates.immersion;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Called on the owning server thread only when Hunter Society is present. */
public final class HunterLicenseService {
    public record Result(boolean ok, String message) {}
    private HunterLicenseService() {}

    private static CivicState civic(ServerPlayer player) {
        var server = player.getServer();
        if (server == null || !server.isSameThread() || server.overworld() == null) return null;
        var data = HunterSocietySavedData.get(server.overworld());
        if (!((Object) data instanceof SocietyServicesCarrier carrier)
                || carrier.hg$getQuarantinedServices() != null
                || carrier.hg$getServices() == null) return null;
        return carrier.hg$getServices().civic();
    }

    public static Result issue(ServerPlayer player) {
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || !NativeHunterAccess.isAwakened(player))
            return new Result(false, "An active awakened Hunter is required.");
        var state = civic(player);
        var record = state == null ? null : state.registration(player.getUUID());
        if (record == null || !record.player() || record.status() != CivicState.LicenseStatus.ACTIVE)
            return new Result(false, "Complete registration and resolve any license restrictions first.");
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++)
            if (player.getUUID().equals(HunterLicenseCard.holder(inventory.getItem(i))))
                return new Result(false, "You already carry your Hunter license.");
        for (int i = 0; i < inventory.items.size(); i++) {
            if (inventory.getItem(i).isEmpty()) {
                inventory.setItem(i, HunterLicenseCard.issueTo(player.getUUID()));
                inventory.setChanged();
                if (com.huntersandgates.society.civic.EraInstitutionAvailability.forCountry(player.getServer(),record.country()).provisional())
                    return new Result(true, "Provisional Hunter credential issued. Native rank and entry rules still apply; the regional Association is developing.");
                return new Result(true, "Physical Hunter license issued. Right-click it to check your current registration.");
            }
        }
        return new Result(false, "Free one inventory slot to collect your license.");
    }

    /** Consults current saved records every use; cannot read a third party's private information. */
    public static String inspect(ServerPlayer player, ItemStack stack) {
        if (!player.getUUID().equals(HunterLicenseCard.holder(stack)))
            return "This card is not issued to you.";
        var state = civic(player);
        var record = state == null ? null : state.registration(player.getUUID());
        if (record == null || !record.player()) return "Association registration could not be verified.";
        if (record.status() != CivicState.LicenseStatus.ACTIVE)
            return "Hunter license: " + record.status().name();
        if (!NativeHunterAccess.isAwakened(player)) return "Native awakening could not be verified.";
        if (com.huntersandgates.society.civic.EraInstitutionAvailability.forCountry(player.getServer(),record.country()).provisional())
            return "Provisional Hunter credential • " + record.name() + " • Assessed " + record.rank()
                    + " • Region " + (record.country() + 1) + " • Native Gate eligibility remains in force";
        return "Hunter license • " + record.name() + " • Registered " + record.rank()
                + " • Association region " + (record.country() + 1) + " • ACTIVE";
    }
}
