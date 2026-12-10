package com.huntersandgates.test;

import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.destruction.DestructionNetwork;
import com.huntersandgates.destruction.DestructionPolicy;
import com.huntersandgates.destruction.DestructionService.Snapshot;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The settings wire needs no optional city or Society classes and carries no block targets. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class DestructionWireGameTests {
    @GameTest(template = "empty", timeoutTicks = 40, batch = "huntersgates_destruction")
    public static void destructionPoliciesAndStatusFitOneSmallBoundedPayload(GameTestHelper helper) {
        for (DestructionPolicy.Mode mode : DestructionPolicy.Mode.values()) {
            var policy = new DestructionPolicy(mode, true, false, true, true, false,
                    DestructionPolicy.MAX_MUTATIONS, DestructionPolicy.MAX_INSPECTIONS, DestructionPolicy.MAX_REPAIR_DELAY);
            var edit = new DestructionNetwork.Apply(3, 17, policy); var mutation = buffer(helper);
            try {
                DestructionNetwork.Apply.CODEC.encode(mutation, edit);
                helper.assertTrue(mutation.writerIndex() < 64, "A destruction edit contains only bounded policy and revision fields");
                helper.assertTrue(edit.equals(DestructionNetwork.Apply.CODEC.decode(mutation)) && mutation.readableBytes() == 0,
                        "Every mode preserves independent actor/property/rebuilding settings");
            } finally { mutation.release(); }
            var snapshot = new Snapshot(18, true, false, policy, DestructionLedger.MAX_ENTRIES, 0, "界".repeat(2048));
            var expected = new DestructionNetwork.Reply(4, snapshot); var reply = buffer(helper);
            try {
                DestructionNetwork.Reply.CODEC.encode(reply, expected);
                helper.assertTrue(reply.writerIndex() < 8192, "Even the maximum multibyte notice fits an eight-kilobyte status payload");
                helper.assertTrue(expected.equals(DestructionNetwork.Reply.CODEC.decode(reply)) && reply.readableBytes() == 0,
                        "Read-only permissions and actual journal counts survive the native wire");
            } finally { reply.release(); }
        }
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40, batch = "huntersgates_destruction")
    public static void destructionWireRejectsInvalidRequestsModesFlagsAndWorkLimits(GameTestHelper helper) {
        var mode = buffer(helper);
        try { mode.writeByte(255); reject(helper, () -> DestructionNetwork.readPolicy(mode), "Unknown modes are rejected before mutation"); }
        finally { mode.release(); }
        var request = buffer(helper);
        try { request.writeVarLong(0); reject(helper, () -> DestructionNetwork.Read.CODEC.decode(request), "Zero request identities are rejected"); }
        finally { request.release(); }
        var revision = buffer(helper);
        try {
            revision.writeVarLong(1); revision.writeVarLong(-1);
            reject(helper, () -> DestructionNetwork.Apply.CODEC.decode(revision), "Negative revision requests are rejected");
        } finally { revision.release(); }
        var flag = buffer(helper);
        try {
            flag.writeByte(DestructionPolicy.Mode.REALISTIC.ordinal()); flag.writeByte(2);
            reject(helper, () -> DestructionNetwork.readPolicy(flag), "Noncanonical permission flags are rejected");
        } finally { flag.release(); }
        var budget = buffer(helper);
        try {
            budget.writeByte(DestructionPolicy.Mode.UNRESTRICTED.ordinal());
            for (int i = 0; i < 5; i++) budget.writeBoolean(true);
            budget.writeVarInt(DestructionPolicy.MAX_MUTATIONS + 1); budget.writeVarInt(DestructionPolicy.MAX_INSPECTIONS); budget.writeVarLong(0);
            reject(helper, () -> DestructionNetwork.readPolicy(budget), "Unrestricted cannot remove hard work limits");
        } finally { budget.release(); }
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40, batch = "huntersgates_destruction")
    public static void unavailableDestructionStateIsReadableAndOversizedTotalsAreRejected(GameTestHelper helper) {
        var expected = new Snapshot(0, false, false, DestructionPolicy.defaults(), 0, 0, "Saved damage is preserved; repairs are paused.");
        var unavailable = buffer(helper);
        try {
            DestructionNetwork.writeSnapshot(unavailable, expected);
            helper.assertTrue(expected.equals(DestructionNetwork.readSnapshot(unavailable)), "Quarantine can be shown without granting edit permission");
        } finally { unavailable.release(); }
        var impossible = buffer(helper);
        try {
            impossible.writeVarLong(0); impossible.writeBoolean(true); impossible.writeBoolean(false);
            DestructionNetwork.writePolicy(impossible, DestructionPolicy.defaults());
            impossible.writeVarInt(DestructionLedger.MAX_ENTRIES); impossible.writeVarInt(1);
            reject(helper, () -> DestructionNetwork.readSnapshot(impossible), "Combined damage/conflict counts cannot exceed the journal");
        } finally { impossible.release(); }
        var oversized = buffer(helper);
        try {
            oversized.writeVarLong(0); oversized.writeBoolean(true); oversized.writeBoolean(false);
            DestructionNetwork.writePolicy(oversized, DestructionPolicy.defaults()); oversized.writeVarInt(0); oversized.writeVarInt(0);
            oversized.writeUtf("N".repeat(2049), 2049);
            reject(helper, () -> DestructionNetwork.readSnapshot(oversized), "Status notices are bounded before display");
        } finally { oversized.release(); }
        helper.succeed();
    }
    private static RegistryFriendlyByteBuf buffer(GameTestHelper helper) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
    }
    private static void reject(GameTestHelper helper, Runnable operation, String reason) {
        boolean refused = false;
        try { operation.run(); } catch (DecoderException expected) { refused = true; }
        helper.assertTrue(refused, reason);
    }
}
