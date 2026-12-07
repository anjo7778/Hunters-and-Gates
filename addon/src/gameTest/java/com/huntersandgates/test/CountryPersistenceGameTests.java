package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.mojang.authlib.GameProfile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Common persistence and authority contracts also run with Hunter Society absent. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class CountryPersistenceGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void compressedNativeSaveRestoresLargePopulationAndUnfinishedDay(GameTestHelper helper) throws Exception {
        CountryState state = new CountryState(875, new CountryConfig(4, 1024, 2, 468000, -148000));
        for (int i = 0; i < 320; i++) state.enroll(new UUID(75, i + 1), false, "Native identity remains unchanged",
                0, 0, false, null, 0);
        state.advance(0, 16, Long.MAX_VALUE); state.advance(1, 16, Long.MAX_VALUE);
        state.recordResponse(new UUID(75, 9999), 0, 1, 1, true);
        var saved = new CountrySavedData(state); var tag = saved.save(new CompoundTag(), helper.getLevel().registryAccess());
        helper.assertTrue(tag.getByteArray("state_json").length > 65_535,
                "Population checkpoint exceeds NBT's short UTF string length and uses a bounded byte array");
        var bytes = new ByteArrayOutputStream(); NbtIo.writeCompressed(tag, bytes);
        var decoded = NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
        var restored = CountrySavedData.load(decoded, helper.getLevel().registryAccess());
        helper.assertTrue(restored.healthy() && restored.state().save().equals(state.save()) && !restored.isDirty(),
                "Real compressed NBT preserves translated country geometry, all national records, processed work cursor and observed native response IDs");
        helper.assertTrue(!restored.state().recordResponse(new UUID(75, 9999), 0, 1, 1, true),
                "A replayed native operation cannot count international assistance twice");
        while (restored.state().completedCycle() < 1) restored.state().advance(1, 16, Long.MAX_VALUE);
        helper.assertTrue(restored.state().citizens().stream().allMatch(citizen -> citizen.lastCycle() == 1),
                "Every remaining offscreen citizen completes the interrupted day exactly once");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void futureMalformedAndUnreadableCountryDataArePreserved(GameTestHelper helper) {
        var valid = new CountrySavedData(new CountryState(8, CountryConfig.defaults())).save(new CompoundTag(), helper.getLevel().registryAccess());
        var future = valid.copy(); future.putInt("schema", 2); future.putString("future_field", "preserve");
        assertQuarantine(helper, future);
        var malformed = valid.copy(); malformed.putByteArray("state_json", new byte[]{(byte) 0xff, (byte) 0xfe});
        assertQuarantine(helper, malformed);
        var wrongType = valid.copy(); wrongType.putString("state_json", "{}"); assertQuarantine(helper, wrongType);
        var unreadable = CountrySavedData.unreadableFile(); boolean refused = false;
        try { unreadable.save(new CompoundTag(), helper.getLevel().registryAccess()); }
        catch (IllegalStateException expected) { refused = true; }
        helper.assertTrue(!unreadable.healthy() && !unreadable.isDirty() && refused,
                "An unreadable compressed file cannot be silently replaced by default countries");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40, batch = "huntersgates_country_authority")
    public static void publicReadDoesNotGrantPolicyAuthorityOrBypassMigrationRevision(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ServerPlayer visitor = new ServerPlayer(server, helper.getLevel(), new GameProfile(new UUID(8001, 88), "CountryVisitor"), ClientInformation.createDefault());
        var snapshot = CountryServer.snapshot(visitor); var country = snapshot.countries().getFirst();
        var original = CountryServer.data(server).state().country(country.id());
        helper.assertTrue(!CountryServer.canEdit(visitor) && !snapshot.canEdit(), "A dedicated-test visitor is not a singleplayer world owner");
        var denied = CountryServer.apply(visitor, snapshot.revision(), new CountryServer.Edit(country.id(), "Unauthorized", "Other Capital",
                CountryModel.BorderPolicy.RESIDENTS, false, false));
        helper.assertTrue(denied.status().equals("denied") && CountryServer.data(server).state().country(country.id()).equals(original),
                "Country data visibility does not authorize names, borders, migration laws or emergency policy edits");
        var diplomacy = CountryServer.diplomacy(visitor, snapshot.revision(), 0, 1, CountryModel.Relation.CLOSED);
        helper.assertTrue(diplomacy.status().equals("denied"), "Diplomatic changes also require the exact world owner's identity");
        var stale = CountryServer.migrate(visitor, snapshot.revision() + 1, country.id(), 0);
        helper.assertTrue(stale.status().equals("conflict"), "Residence requests cannot bypass a policy revision change");
        var own = snapshot.player();
        var allowed = CountryServer.migrate(visitor, snapshot.revision(), own.residence(), own.city());
        helper.assertTrue(allowed.status().equals("unchanged") && allowed.snapshot().player().nationality() == own.nationality(),
                "A player can manage their own residence without guild membership or country-policy editing rights");
        helper.succeed();
    }
    private static void assertQuarantine(GameTestHelper helper, CompoundTag original) {
        var restored = CountrySavedData.load(original, helper.getLevel().registryAccess());
        helper.assertTrue(!restored.healthy() && !restored.isDirty()
                        && original.equals(restored.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "An unknown or corrupt country checkpoint survives unchanged and disables regional writes");
    }
}
