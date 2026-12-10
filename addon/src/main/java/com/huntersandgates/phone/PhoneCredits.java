package com.huntersandgates.phone;

import com.huntersandgates.currency.WorldCredits;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Ordinary banking is available even when no Hunter Society service records exist. */
final class PhoneCredits {
    private PhoneCredits() {}

    static PhoneBank.View snapshot(ServerPlayer viewer) {
        if (!WorldCredits.available(viewer))
            return PhoneBank.unavailable("Your public money account is unavailable. Its saved balance is preserved.");
        return PhoneBank.view(PhoneBank.quote(viewer.getUUID(), WorldCredits.balance(viewer), List.of()),
                null, WorldCredits.displaysCredits(viewer) ? "Credits account. System Gold is separate."
                        : "Native Gold wallet. Existing funds and pending payments are preserved.");
    }
}
