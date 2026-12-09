package com.huntersandgates.test;

import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.io.ByteArrayInputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.neoforged.neoforge.gametest.*;

/** An unchanged 1,832-byte typed profile extracted from the original failed
 * f9d38265 whole-owner comparison, index 1190. Only marketValue differed in
 * that original comparison (6700 -> 6600). No fields are normalized here. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeGrowthProfileReadOnlyGameTests {
    @GameTest(template="empty",batch="huntersgates_native_profile_read",timeoutTicks=100)
    public static void detachedNativeProfileReadPreservesItsOriginalValuationAndAllSavedFields(GameTestHelper h)throws Exception{
        byte[] bytes;
        try(var input=NativeGrowthProfileReadOnlyGameTests.class.getResourceAsStream("/data/huntersgates/fixtures/retained-native-market-cache.nbt.gz")){
            h.assertTrue(input!=null,"The bounded original failed-save profile is an explicit versioned fixture");bytes=input.readAllBytes();
        }
        h.assertTrue(bytes.length==1832&&HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
                .equals("0ba89796d1dd7db50ce7cd4d3fef717c4cbb4ad4cf860d35dd2b6554fde2b19e"),
                "The reproduction keeps the exact derived original typed profile, without a field or valuation rewrite");
        var original=NbtIo.readCompressed(new ByteArrayInputStream(bytes),NbtAccounter.create(64*1024));
        var loaded=SocietyHunterProfile.load(original.copy());var saved=loaded.save();
        com.mojang.logging.LogUtils.getLogger().info("HG_RETAINED_NATIVE_PROFILE_READ original_value={} loaded_value={} changed_fields={}",
                original.getLong("marketValue"),loaded.marketValue,original.getAllKeys().stream().filter(k->!java.util.Objects.equals(original.get(k),saved.get(k))).sorted().toList());
        h.assertTrue(original.equals(saved),"Reading a detached original native profile restores every original field without refreshing its live economy or simulating another owner");
        h.succeed();
    }
}
