package com.huntersandgates.phone;

import com.huntersandgates.currency.WorldCredits;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Ordinary banking is available even when no Hunter Society service records exist. */
final class PhoneCredits {
    private PhoneCredits() {}

    static PhoneBank.View snapshot(ServerPlayer viewer) {
        if (!WorldCredits.available(viewer))
            return PhoneBank.unavailable("Your Credits account is unavailable. Its saved balance is preserved.");
        return PhoneBank.view(PhoneBank.quote(viewer.getUUID(), WorldCredits.balance(viewer), List.of()),
                null, "Credits account. System Gold is separate.");
    }
}
