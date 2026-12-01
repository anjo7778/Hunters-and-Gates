package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeCountryOperationCarrier;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.GuildOperationRecord", remap = false)
public abstract class HunterCountryOperationMixin implements NativeCountryOperationCarrier {
    @Unique private int hg$origin = -1;
    @Unique private int hg$responder = -1;
    @Unique private CompoundTag hg$rawMetadata;
    @Override public int hg$originCountry() { return hg$origin; }
    @Override public int hg$responderCountry() { return hg$responder; }
    @Override public void hg$setCountries(int origin, int responder) {
        if (origin < 0 || origin > 31 || responder < 0 || responder > 31) throw new IllegalArgumentException("Invalid country attribution");
        hg$origin = origin; hg$responder = responder; hg$rawMetadata = null;
    }
    @Override public void hg$preserveCountryMetadata(CompoundTag raw) {
        hg$rawMetadata = raw == null || raw.isEmpty() ? null : raw.copy();
    }
    @Inject(method = "save", at = @At("RETURN"))
    private void hg$save(CallbackInfoReturnable<CompoundTag> callback) {
        if (hg$rawMetadata != null) {
            for (String key : hg$rawMetadata.getAllKeys()) callback.getReturnValue().put(key, hg$rawMetadata.get(key).copy());
        } else if (hg$origin >= 0 && hg$responder >= 0) {
            callback.getReturnValue().putInt("hg_country_schema", 1);
            callback.getReturnValue().putInt("hg_country_origin", hg$origin);
            callback.getReturnValue().putInt("hg_country_responder", hg$responder);
        }
    }
    @Inject(method = "load", at = @At("RETURN"))
    private static void hg$load(CompoundTag tag, CallbackInfoReturnable<GuildOperationRecord> callback) {
        NativeCountryOperationCarrier carrier = (NativeCountryOperationCarrier) (Object) callback.getReturnValue();
        CompoundTag raw = new CompoundTag();
        for (String key : tag.getAllKeys()) if (key.startsWith("hg_country_")) raw.put(key, tag.get(key).copy());
        boolean schema = !tag.contains("hg_country_schema")
                || tag.contains("hg_country_schema", Tag.TAG_INT) && tag.getInt("hg_country_schema") == 1;
        if (schema && tag.contains("hg_country_origin", Tag.TAG_INT) && tag.contains("hg_country_responder", Tag.TAG_INT)) {
            int origin = tag.getInt("hg_country_origin"), responder = tag.getInt("hg_country_responder");
            if (origin >= 0 && origin <= 31 && responder >= 0 && responder <= 31)
                carrier.hg$setCountries(origin, responder);
        }
        // Valid legacy fields and unrecognized/future metadata both survive exactly.
        // Invalid attribution stays inactive instead of being assigned a new country.
        carrier.hg$preserveCountryMetadata(raw);
    }
}
