package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.currency.WorldCredits;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** The saved public currency authority pays existing commerce escrow; private System Gold stays separate. */
public final class PhoneBankService {
    private PhoneBankService() {}
    private static PhoneBank.Quote quote(ServerPlayer viewer, SocietyServicesState services) {
        var id = viewer.getUUID();
        return PhoneBank.quote(id, WorldCredits.balance(viewer), services.commerce().payments().stream()
                .filter(p -> p.owner.equals(CommerceState.Owner.player(id)))
                .map(p -> new PhoneBank.Receipt(id, p.id, p.amount, p.reason)).toList());
    }
    static PhoneBank.View refreshed(ServerPlayer viewer,SocietyServicesState services,String message){
        if (services == null || !WorldCredits.available(viewer)) return PhoneCredits.snapshot(viewer);
        return PhoneBank.view(quote(viewer,services),null,message);
    }
    public static PhoneBank.View open(ServerPlayer viewer, SocietyServicesState services) {
        CountryServer.requireThread(viewer.getServer());
        if (services == null || !WorldCredits.available(viewer)) return PhoneCredits.snapshot(viewer);
        var quote = quote(viewer, services);
        return PhoneBank.view(quote, PhoneBankSessions.issue(viewer, quote),
                WorldCredits.unitLabel(viewer) + " account. Pending proceeds remain in existing escrow until collected.");
    }
    public static PhoneBank.View collect(ServerPlayer viewer, UUID token) {
        CountryServer.requireThread(viewer.getServer());
        var lease = PhoneBankSessions.consume(viewer, token);
        if (lease == null) return PhoneBank.unavailable("Collection request expired or already used. Reopen your phone.");
        if (!viewer.isAlive() || viewer.isSpectator() || viewer.isRemoved()
                || !(SmartphoneItem.ownedBy(viewer.getMainHandItem(), viewer)
                || SmartphoneItem.ownedBy(viewer.getOffhandItem(), viewer)))
            return PhoneBank.unavailable("Hold your own smartphone and return to active play.");
        if (!WorldCredits.available(viewer)) return PhoneCredits.snapshot(viewer);
        var services = SocietyServices.state(viewer.getServer());
        if (services == null) return PhoneBank.unavailable("Native payment records are unavailable.");
        var current = quote(viewer, services);
        if (!lease.permits(viewer.getUUID(), token, viewer.server.overworld().getGameTime(), current))
            return PhoneBank.view(current, null, "Balance or proceeds changed, or quote expired. Reopen your phone to review.");
        var result = CommerceService.claimProceeds(viewer, SocietyServices.nativeData(viewer.getServer()), services.commerce());
        return PhoneBank.view(quote(viewer, services), null, result.message());
    }
}
