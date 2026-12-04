package com.huntersandgates.story.recovery.mixin;

import com.huntersandgates.story.recovery.NativeOfferView;
import java.util.Map;
import java.util.UUID;
import net.solocraft.util.CartenonProgressSavedData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Does not expose the mutable map or call native progress(), which allocates records. */
@Mixin(value = CartenonProgressSavedData.class, remap = false)
public abstract class CartenonProgressReadMixin implements NativeOfferView {
    @Shadow @Final private Map<UUID, ?> players;

    @Override public boolean huntersgates$hasInitialOffer(UUID player) {
        Object existing = players.get(player);
        return existing instanceof CartenonPlayerProgressAccess receipt && receipt.huntersgates$gateOffered();
    }
}
