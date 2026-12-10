package com.huntersandgates.test;

import com.huntersandgates.policy.network.PowerPolicyWire;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicy.*;
import com.huntersandgates.monarch.MonarchRules;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.LinkedHashMap;
import java.util.Locale;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native buffer contract, also run when the optional Society integration is absent. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class PowerPolicyWireGameTests {
    private PowerPolicyWireGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void monarchModesAndMaximumChanceRoundTripWithNoLostLegacyRules(GameTestHelper helper) {
        var legacy = PowerPolicy.defaults();
        for (var mode : MonarchRules.Mode.values()) {
            var expected = legacy.withMonarchs(new MonarchRules(mode, true, 1_000_000));
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                PowerPolicyWire.write(buffer, expected);
                var restored = PowerPolicyWire.read(buffer);
                helper.assertTrue(restored.equals(expected), "Monarch rules survive native transport for " + mode);
                helper.assertTrue(restored.families().equals(legacy.families()), "Monarch selection never rewrites family rules");
                helper.assertTrue(buffer.readableBytes() == 0, "Every Monarch field is consumed");
            } finally { buffer.release(); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void corruptMonarchWireRulesAreRejected(GameTestHelper helper) {
        for (int invalidField = 0; invalidField < 3; invalidField++) {
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                // Zero chance uses one byte, so the final mode/flag/chance are three bytes.
                PowerPolicyWire.write(buffer, PowerPolicy.defaults().withMonarchs(new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 0)));
                buffer.setByte(buffer.writerIndex() - 3 + invalidField, invalidField == 1 ? 2 : 127);
                if (invalidField == 2) {
                    buffer.writerIndex(buffer.writerIndex() - 1);
                    buffer.writeVarInt(-1);
                }
                expectDecoderFailure(helper, buffer, "Malformed Monarch mode, flag or chance is rejected");
            } finally { buffer.release(); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void completePolicyRoundTripsWithoutSendingCatalogDefinitions(GameTestHelper helper) {
        var defaults = PowerPolicy.defaults();
        var families = new LinkedHashMap<>(defaults.families());
        families.put("sans", new FamilyRule(Availability.UNIQUE, Rarity.RESTRICTED, 31, 7, true, true,
                new MasteryRule(MasteryMode.RESTRICTED, PowerMastery.EXPERT)));
        var expected = new PowerPolicy(families, defaults.playerPools(), defaults.npcPools(),
                new MasteryRule(MasteryMode.UNRESTRICTED, PowerMastery.MASTER),
                new PlayerStart(StartMode.FAMILY, Rarity.RARE, "sans"));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PowerPolicyWire.write(buffer, expected);
            helper.assertTrue(expected.equals(PowerPolicyWire.read(buffer)), "Every setting must survive the native binary codec");
            helper.assertTrue(buffer.readableBytes() == 0, "Policy decoding must consume the entire encoded record");
        } finally { buffer.release(); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void maximumPolicyFitsInsideServerboundPayloadLimit(GameTestHelper helper) {
        var families = new LinkedHashMap<String, FamilyRule>();
        for (int i = 0; i < PowerPolicy.MAX_FAMILIES; i++) {
            String id = "family_" + String.format(Locale.ROOT, "%03d", i) + "_".repeat(70);
            families.put(id, new FamilyRule(Availability.UNIQUE, Rarity.RESTRICTED,
                    PowerPolicy.MAX_WEIGHT, PowerPolicy.MAX_WEIGHT, true, true,
                    new MasteryRule(MasteryMode.RESTRICTED, PowerMastery.MASTER)));
        }
        var pools = PowerPolicy.pools(100000, 100000, 100000, 100000, 100000);
        var expected = new PowerPolicy(families, pools, pools,
                new MasteryRule(MasteryMode.BALANCED, PowerMastery.MASTER),
                new PlayerStart(StartMode.RANDOM, Rarity.COMMON, ""));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            // The apply envelope adds two varlongs and a bounded channel id.
            buffer.writeVarLong(Long.MAX_VALUE); buffer.writeVarLong(Long.MAX_VALUE);
            PowerPolicyWire.write(buffer, expected);
            helper.assertTrue(buffer.writerIndex() + 128 < 32767, "Full-capacity edits must fit one serverbound payload");
            buffer.readVarLong(); buffer.readVarLong();
            helper.assertTrue(expected.equals(PowerPolicyWire.read(buffer)), "The maximum policy must round-trip without truncation");
            helper.assertTrue(buffer.readableBytes() == 0, "The maximum policy must not leave trailing data");
        } finally { buffer.release(); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void excessRecordCountAndUnknownEnumsFailBeforeAllocation(GameTestHelper helper) {
        var count = new FriendlyByteBuf(Unpooled.buffer());
        try {
            count.writeVarInt(257);
            expectDecoderFailure(helper, count, "Oversized record count must be refused before allocating its entries");
        } finally { count.release(); }
        var mode = new FriendlyByteBuf(Unpooled.buffer());
        try {
            mode.writeVarInt(1); mode.writeUtf("sans", 80); mode.writeByte(255);
            expectDecoderFailure(helper, mode, "Unknown availability must be refused before decoding the remaining record");
        } finally { mode.release(); }
        helper.succeed();
    }

    private static void expectDecoderFailure(GameTestHelper helper, FriendlyByteBuf buffer, String message) {
        boolean rejected = false;
        try { PowerPolicyWire.read(buffer); }
        catch (DecoderException expected) { rejected = true; }
        helper.assertTrue(rejected, message);
    }
}
