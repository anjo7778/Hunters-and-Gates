package com.huntersandgates.test;

import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView.*;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Public protocol also loads when the optional Hunter Society dependency is absent. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SocietyWireGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void boundedSocietyPagesPreserveFullActionExplanations(GameTestHelper helper) {
        var rows = new ArrayList<Row>();
        for (int i = 0; i < 20; i++) rows.add(new Row("r" + i, "N".repeat(192),
                List.of("P".repeat(256), "C".repeat(256), "R".repeat(256), "L".repeat(256), "H".repeat(256)),
                List.of(new Action("commission", "Commission item", "E".repeat(256)),
                        new Action("repair", "Repair held item", "Q".repeat(256)),
                        new Action("manager", "Hire manager", "F".repeat(256)),
                        new Action("sponsor", "Request sponsor", "S".repeat(256)))));
        var expected = new SocietyNetwork.Reply(17, new Snapshot(Page.SERVICES, 20, 41, 19, 77,
                true, false, "loaded", "Public records", rows));
        var b = buffer(helper);
        try {
            SocietyNetwork.Reply.CODEC.encode(b, expected);
            helper.assertTrue(b.writerIndex() < 1_048_576, "Maximum public page fits the native clientbound payload limit");
            helper.assertTrue(expected.equals(SocietyNetwork.Reply.CODEC.decode(b)) && b.readableBytes() == 0,
                    "Complete fees, explanations, paging and revision survive the actual wire codec");
        } finally { b.release(); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void malformedSocietyChoicesFailBeforeServerMutation(GameTestHelper helper) {
        var page = buffer(helper);
        try {
            page.writeVarLong(1); page.writeVarLong(0); page.writeByte(255);
            rejects(helper, () -> SocietyNetwork.Request.CODEC.decode(page), "Unknown pages must fail during decode");
        } finally { page.release(); }
        var negative = buffer(helper);
        try {
            negative.writeVarLong(1); negative.writeVarLong(-1);
            rejects(helper, () -> SocietyNetwork.Request.CODEC.decode(negative), "Negative revisions cannot authorize edits");
        } finally { negative.release(); }
        var huge = buffer(helper);
        try {
            huge.writeVarLong(1); huge.writeVarLong(0); huge.writeByte(0); huge.writeVarInt(1_000_001);
            rejects(helper, () -> SocietyNetwork.Request.CODEC.decode(huge), "Oversized paging is rejected before allocation");
        } finally { huge.release(); }
        var excessive = buffer(helper);
        try {
            excessive.writeVarLong(1); excessive.writeByte(0); excessive.writeVarInt(0); excessive.writeVarInt(21);
            excessive.writeVarLong(0); excessive.writeVarLong(0); excessive.writeBoolean(true); excessive.writeBoolean(false);
            excessive.writeUtf("loaded"); excessive.writeUtf(""); excessive.writeVarInt(21);
            rejects(helper, () -> SocietyNetwork.Reply.CODEC.decode(excessive), "Oversized reply rows are rejected before allocation");
        } finally { excessive.release(); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void missingNativeSocietyProducesSafeReadOnlyPortal(GameTestHelper helper) {
        if (!ModList.get().isLoaded("hunter_society")) try (var actor = TestHunters.unawakened(helper)) {
            for (Page page : Page.values()) {
                var reply = SocietyPortal.handle(actor.player, new SocietyNetwork.Request(1, 0, page, 0, "read", "", ""));
                helper.assertTrue(!reply.healthy() && !reply.canEdit() && reply.rows().isEmpty()
                        && reply.status().equals("unavailable"), "Every absent-dependency page fails closed without loading native APIs");
            }
        }
        helper.succeed();
    }

    private static RegistryFriendlyByteBuf buffer(GameTestHelper helper) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
    }
    private static void rejects(GameTestHelper helper, Runnable action, String reason) {
        boolean rejected = false;
        try { action.run(); } catch (DecoderException expected) { rejected = true; }
        helper.assertTrue(rejected, reason);
    }
}
