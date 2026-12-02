package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel.BorderPolicy;
import com.huntersandgates.country.CountryModel.Relation;
import com.huntersandgates.country.CountryServer.*;
import com.huntersandgates.country.network.CountryNetwork;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Bounded native payloads, including an optional-Society-free run. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CountryWireGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void fullCountrySnapshotFitsNativeWireAndPreservesInitialCheckpoints(GameTestHelper helper) {
        var countries = new ArrayList<CountryView>();
        var relations = new ArrayList<RelationView>();
        for (int id = 0; id < 32; id++) {
            var cities = new ArrayList<CityView>();
            for (int city = 0; city < 9; city++) cities.add(new CityView(city, "C".repeat(48), id * 65536 + 512 + city * 256,
                    512 + city * 256, 128, city == 0));
            var rankings = new ArrayList<RankView>();
            for (int rank = 0; rank < 10; rank++) rankings.add(new RankView("N".repeat(256), "SSS", "G".repeat(128)));
            countries.add(new CountryView(id, "N".repeat(48), "G".repeat(80), "A".repeat(80), id * 65536, 0,
                    (id + 1) * 65536, 65536, BorderPolicy.ALLIES, true, false, cities, 1000, 900, 20, 3,
                    Long.MAX_VALUE, 42, rankings));
            for (int other = id + 1; other < 32; other++) relations.add(new RelationView(id, other, Relation.COOPERATIVE));
        }
        var snapshot = new Snapshot(29, true, false, new CountryConfig(32, 65536, 8), countries, relations,
                new CitizenView(31, 2, 8, -1), -1, 128, "Planned city sites; native public registered ranks only.");
        var expected = new CountryNetwork.Reply(91, "loaded", "Countries loaded.", snapshot);
        var buffer = buffer(helper);
        try {
            CountryNetwork.Reply.CODEC.encode(buffer, expected);
            helper.assertTrue(buffer.writerIndex() < 1_048_576,
                    "The maximum country/city/ranking/relation snapshot fits one native clientbound payload");
            helper.assertTrue(expected.equals(CountryNetwork.Reply.CODEC.decode(buffer)) && buffer.readableBytes() == 0,
                    "All public fields and the valid initial -1 checkpoints round-trip without private NPC state");
        } finally { buffer.release(); }
        var unhealthy = new Snapshot(0, false, false, CountryConfig.defaults(), List.of(), List.of(), null, -1, 0, "Preserved read-only.");
        var unavailable = buffer(helper);
        try {
            CountryNetwork.writeSnapshot(unavailable, unhealthy);
            helper.assertTrue(unhealthy.equals(CountryNetwork.readSnapshot(unavailable)),
                    "A quarantined world can report unavailable countries without inventing a player citizenship record");
        } finally { unavailable.release(); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void legacyCountryRankingWireSlotIsDiscardedAndNeverPublishesNativeLevel(GameTestHelper helper) {
        var buffer=buffer(helper);
        try {
            // Exact existing v1 layout with one country and one rank row.
            buffer.writeVarLong(0);buffer.writeBoolean(true);buffer.writeBoolean(false);
            buffer.writeVarInt(1);buffer.writeVarInt(4096);buffer.writeVarInt(0);buffer.writeVarInt(1);
            buffer.writeVarInt(0);buffer.writeUtf("Country",48);buffer.writeUtf("Government",128);buffer.writeUtf("Association",128);
            buffer.writeInt(-2048);buffer.writeInt(-2048);buffer.writeInt(2048);buffer.writeInt(2048);
            buffer.writeByte(BorderPolicy.OPEN.ordinal());buffer.writeBoolean(true);buffer.writeBoolean(true);
            buffer.writeVarInt(0); // cities
            buffer.writeVarInt(1);buffer.writeVarInt(1);buffer.writeVarInt(0);buffer.writeVarInt(0);
            buffer.writeVarLong(0);buffer.writeVarLong(0);buffer.writeVarInt(1);
            buffer.writeUtf("Public Hunter",256);buffer.writeUtf("S",16);
            int obsoleteSlot=buffer.writerIndex();buffer.writeVarInt(83);buffer.writeUtf("Independent",128);
            buffer.writeVarInt(0);buffer.writeBoolean(true);buffer.writeVarInt(0);buffer.writeVarInt(0);buffer.writeVarInt(0);
            buffer.writeVarLong(-1);buffer.writeVarLong(0);buffer.writeVarInt(0);buffer.writeUtf("",2048);
            var snapshot=CountryNetwork.readSnapshot(buffer);
            helper.assertTrue(snapshot.countries().getFirst().rankings().equals(List.of(new RankView("Public Hunter","S","Independent")))
                    &&buffer.readableBytes()==0,"Legacy level is discarded without changing the remaining public fields");
            var encoded=buffer(helper);
            try {
                CountryNetwork.writeSnapshot(encoded,snapshot);
                helper.assertTrue(encoded.writerIndex()==buffer.writerIndex()&&encoded.getUnsignedByte(obsoleteSlot)==1,
                        "The unchanged v1 wire layout sends only a constant in the obsolete private-level slot");
                helper.assertTrue(snapshot.equals(CountryNetwork.readSnapshot(encoded)),
                        "New public view round-trips without an RPG level");
            }finally{encoded.release();}
        }finally{buffer.release();}
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void countryMutationPayloadsPreserveRevisionAndRejectUnboundedInput(GameTestHelper helper) {
        var apply = new CountryNetwork.Apply(3, 17, new Edit(31, "Eastern Union", "Amber Capital", BorderPolicy.RESIDENTS, false, true));
        var edit = buffer(helper);
        try {
            CountryNetwork.Apply.CODEC.encode(edit, apply);
            helper.assertTrue(apply.equals(CountryNetwork.Apply.CODEC.decode(edit)) && edit.readableBytes() == 0,
                    "Country edits retain the exact country, expected revision and requested policies");
        } finally { edit.release(); }
        var migrate = new CountryNetwork.Migrate(4, 17, 31, 8);
        var move = buffer(helper);
        try {
            CountryNetwork.Migrate.CODEC.encode(move, migrate);
            helper.assertTrue(migrate.equals(CountryNetwork.Migrate.CODEC.decode(move)) && move.readableBytes() == 0,
                    "Migration targets only a country/city; the authenticated handler supplies the player identity");
        } finally { move.release(); }
        var count = buffer(helper);
        try {
            count.writeVarLong(0); count.writeBoolean(true); count.writeBoolean(false);
            count.writeVarInt(8); count.writeVarInt(4096); count.writeVarInt(3); count.writeVarInt(33);
            expectFailure(helper, () -> CountryNetwork.readSnapshot(count), "Excess country counts fail before record allocation");
        } finally { count.release(); }
        var enumBuffer = buffer(helper);
        try {
            enumBuffer.writeVarLong(5); enumBuffer.writeVarLong(17); enumBuffer.writeVarInt(0);
            enumBuffer.writeUtf("Country", 48); enumBuffer.writeUtf("Capital", 48); enumBuffer.writeByte(255);
            expectFailure(helper, () -> CountryNetwork.Apply.CODEC.decode(enumBuffer), "Unknown policy enum values fail before server mutation");
        } finally { enumBuffer.release(); }
        var revision = buffer(helper);
        try {
            revision.writeVarLong(5); revision.writeVarLong(-1);
            expectFailure(helper, () -> CountryNetwork.Migrate.CODEC.decode(revision), "Negative policy revisions are not valid migration requests");
        } finally { revision.release(); }
        helper.succeed();
    }

    private static RegistryFriendlyByteBuf buffer(GameTestHelper helper) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
    }
    private static void expectFailure(GameTestHelper helper, Runnable action, String reason) {
        boolean refused = false;
        try { action.run(); } catch (DecoderException expected) { refused = true; }
        helper.assertTrue(refused, reason);
    }
}
