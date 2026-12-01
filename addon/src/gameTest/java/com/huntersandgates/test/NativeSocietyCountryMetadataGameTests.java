package com.huntersandgates.test;

import com.huntersandgates.society.NativeCountryOperationCarrier;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCountryMetadataGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeOperationCountryAttributionPreservesFutureAndMalformedFields(GameTestHelper helper) {
        var original = new GuildOperationRecord(); original.type = "EMERGENCY"; original.cycle = 1;
        ((NativeCountryOperationCarrier) (Object) original).hg$setCountries(1, 2);
        CompoundTag valid = original.save();
        var restored = GuildOperationRecord.load(valid);
        var carrier = (NativeCountryOperationCarrier) (Object) restored;
        helper.assertTrue(carrier.hg$originCountry() == 1 && carrier.hg$responderCountry() == 2
                        && restored.save().equals(valid),
                "Native operation identity and country attribution survive their real save/load path");
        var future = valid.copy(); future.putInt("hg_country_schema", 2);
        future.putString("hg_country_future", "must survive unchanged");
        assertPreservedInactive(helper, future);
        var malformed = valid.copy(); malformed.putString("hg_country_origin", "1");
        assertPreservedInactive(helper, malformed);
        var unknown = valid.copy(); unknown.putInt("hg_country_origin", 32);
        assertPreservedInactive(helper, unknown);
        helper.succeed();
    }
    private static void assertPreservedInactive(GameTestHelper helper, CompoundTag source) {
        var loaded = GuildOperationRecord.load(source);
        var carrier = (NativeCountryOperationCarrier) (Object) loaded;
        helper.assertTrue(carrier.hg$originCountry() == -1 && carrier.hg$responderCountry() == -1
                        && loaded.save().equals(source),
                "Invalid/future attribution is inactive and round-trips exactly without modifying the native operation");
    }
}
