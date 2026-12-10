package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.huntersandgates.society.NpcGrowthProfile;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.ranking.HunterWorldLeaderboard;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/**
 * Actual native discard/spawn and compressed SavedData codecs in one running server.
 * This is not an unloaded-chunk journey, disk-restart test, or cross-file crash-atomicity proof.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyPhase8ContinuityGameTests {
    private static final String SERIAL = "phase8-continuity-original";

    private NativeSocietyPhase8ContinuityGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_phase8_continuity", timeoutTicks = 80)
    public static void nativeDiscardRoundtripAndRematerializationPreserveOneHunterAndOwnedItem(
            GameTestHelper helper) throws Exception {
        try (var fixture = new Fixture(helper); var seller = TestHunters.unawakened(helper)) {
            seller.state().golds = 10_000;
            // Keep the real native spawn search in clear, already-loaded space above this fixture.
            BlockPos origin = helper.absolutePos(new BlockPos(1, 2, 1));
            seller.player.moveTo(origin.getX() + 0.5, origin.getY() + 4, origin.getZ() - 3.5, 0, 0);
            var profile = fixture.newHunter();
            UUID identity = profile.hunterId;
            var commerce = fixture.commerce();
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, markedSword());
            var opened = CommerceService.openAuction(seller.player, fixture.data, commerce, 20, 1);
            helper.assertTrue(opened.ok() && seller.player.getMainHandItem().isEmpty(),
                    "Opening the actual auction removes the sole original sword from its seller before any bid");
            helper.assertTrue(CommerceService.bidHunter(fixture.server, fixture.data, commerce, identity, opened.id(), 20).ok(),
                    "The fixture uses a funded native NPC auction bid for that escrowed original");
            long cycle = fixture.data.getSimulationCycle();
            CommerceService.advance(fixture.server, fixture.data, commerce, cycle + 1, 8);
            CommerceService.advance(fixture.server, fixture.data, commerce, cycle + 1, 8);
            helper.assertTrue(CommerceService.claimProceeds(seller.player, fixture.data, commerce).ok()
                            && commerce.lot(opened.id()).equipped && commerce.payments().isEmpty(),
                    "Native settlement transfers the sole item and pays the seller once before continuity testing");

            HunterEntity body = fixture.materialize(seller.player, profile);
            NativeSocietyCountryBridge.reconcile(fixture.server, fixture.countries.state(), profile, cycle);
            var firstCitizen = fixture.countries.state().citizen(identity);
            int residence = (firstCitizen.residence() + 1) % fixture.countries.state().config().countryCount();
            fixture.countries.state().migrate(identity, residence, 0, cycle);
            fixture.countries.state().advance(cycle, 16, Long.MAX_VALUE);
            var citizenship = fixture.countries.state().citizen(identity);
            var growth = carrier(profile).hg$getGrowth();
            var powers = carrier(profile).hg$getPowers();
            long gold = profile.marketGold;
            long playerGold = PlayerGuildFunds.balance(seller.player);
            long xp = profile.xp;
            long sessions = profile.trainingSessions;
            long raids = profile.raids;
            long wins = profile.wins;
            long time = fixture.server.overworld().getGameTime();

            for (int transition = 0; transition < 2; transition++) {
                UUID oldEntity = body.getUUID();
                int wear = 121 + transition * 17;
                int charges = 2 - transition;
                body.getMainHandItem().setDamageValue(wear);
                CompoundTag custom = body.getMainHandItem().get(DataComponents.CUSTOM_DATA).copyTag();
                custom.putInt("remaining_charge", charges);
                body.getMainHandItem().set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
                ItemStack expectedItem = body.getMainHandItem().copy();

                if (transition == 0) {
                    invokePresence("savePhysicalState",
                            new Class<?>[]{SocietyHunterProfile.class, HunterEntity.class, long.class},
                            profile, body, fixture.level.getGameTime());
                }
                // The second transition intentionally has no prior capture: discard itself must save wear.
                helper.assertTrue(HunterPresenceManager.clearProfile(fixture.server, profile)
                                && body.isRemoved() && profile.presenceEntityId == null,
                        "The actual native clear/discard path removes this incarnation and its active identity link");
                NativeSocietyCountryBridge.reconcile(fixture.server, fixture.countries.state(), profile, cycle);
                helper.assertTrue(ItemStack.matches(expectedItem,
                                ItemStack.parseOptional(fixture.server.registryAccess(), fixture.commerce().lot(opened.id()).stack)),
                        "Native save/discard captures the last worn item, including remaining custom charges");
                fixture.roundtrip();
                profile = fixture.data.getHunterProfile(identity);
                helper.assertTrue(profile != null && profile.presenceEntityId == null
                                && fixture.data.allHunterProfiles().size() == 1,
                        "The native compressed SavedData loader restores one offscreen character without a body");
                assertCitizenship(helper, citizenship, fixture.countries.state().citizen(identity));
                body = fixture.materialize(seller.player, profile);
                NativeSocietyCountryBridge.reconcile(fixture.server, fixture.countries.state(), profile, cycle);
                helper.assertTrue(!body.getUUID().equals(oldEntity) && fixture.level.getEntity(oldEntity) == null
                                && body.getUUID().equals(profile.presenceEntityId)
                                && HunterPresenceManager.profileFor(fixture.data, body) == profile,
                        "The real native spawn path creates a new body for the original sole Hunter identity");
                helper.assertTrue(ItemStack.matches(expectedItem, body.getMainHandItem())
                                && body.getMainHandItem().getDamageValue() == wear
                                && body.getMainHandItem().get(DataComponents.CUSTOM_DATA).copyTag().getInt("remaining_charge") == charges,
                        "Rematerialization draws the original acquired sword without repairing wear or refreshing charges");
                helper.assertTrue(powers.equals(NativePowerStorage.state(body).orElseThrow())
                                && growth.equals(carrier(profile).hg$getGrowth())
                                && profile.marketGold == gold && PlayerGuildFunds.balance(seller.player) == playerGold
                                && profile.xp == xp && profile.trainingSessions == sessions
                                && profile.raids == raids && profile.wins == wins,
                        "Native identity transitions preserve the saved power deadlines and growth without minting money or outcomes");
                assertCitizenship(helper, citizenship, fixture.countries.state().citizen(identity));
                fixture.assertSingleItemAndPresence(profile, opened.id(), expectedItem);
            }

            // Reissuing the public native request while loaded must replace, not duplicate, its own body.
            HunterEntity preceding = body;
            ItemStack finalItem = body.getMainHandItem().copy();
            body = fixture.materialize(seller.player, profile);
            helper.assertTrue(preceding.isRemoved() && !preceding.getUUID().equals(body.getUUID())
                            && ItemStack.matches(finalItem, body.getMainHandItem()),
                    "Repeated native materialization retains one body and the sole exact equipped item");
            fixture.assertSingleItemAndPresence(profile, opened.id(), finalItem);
            helper.assertTrue(fixture.server.overworld().getGameTime() == time
                            && fixture.data.getSimulationCycle() == cycle
                            && fixture.countries.state().completedCycle() == cycle
                            && !CommerceService.claimProceeds(seller.player, fixture.data, fixture.commerce()).ok(),
                    "In-process reload advances no world/native cycle and cannot replay the settled payment");
        }
        helper.succeed();
    }

    private static void assertCitizenship(GameTestHelper helper, CountryState.Citizen expected,
                                          CountryState.Citizen actual) {
        helper.assertTrue(actual != null && actual.id().equals(expected.id())
                        && actual.nationality() == expected.nationality() && actual.residence() == expected.residence()
                        && actual.city() == expected.city() && actual.origin().equals(expected.origin())
                        && actual.lastMigrationCycle() == expected.lastMigrationCycle(),
                "Native presence and save transitions preserve nationality, residence, city and migration history");
    }

    private static ItemStack markedSword() {
        ItemStack item = new ItemStack(Items.DIAMOND_SWORD);
        item.setDamageValue(73);
        CompoundTag custom = new CompoundTag();
        custom.putString("serial", SERIAL);
        custom.putInt("remaining_charge", 3);
        item.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
        return item;
    }

    private static boolean original(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.CUSTOM_DATA)
                && SERIAL.equals(stack.get(DataComponents.CUSTOM_DATA).copyTag().getString("serial"));
    }

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static void invokePresence(String method, Class<?>[] signature, Object... arguments) throws Exception {
        var target = HunterPresenceManager.class.getDeclaredMethod(method, signature);
        target.setAccessible(true);
        try { target.invoke(null, arguments); }
        catch (InvocationTargetException failure) { throw new AssertionError("Native presence method failed", failure.getCause()); }
    }

    private static CompoundTag compressedRoundtrip(CompoundTag tag) throws Exception {
        var bytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(tag, bytes);
        return NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
    }

    /** Every owner swap is synchronous; no native simulation tick observes the temporary fixture owner. */
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final MinecraftServer server;
        final ServerLevel level;
        final HunterSocietySavedData previousData;
        final CountrySavedData previousCountries;
        final Map<MinecraftServer, CountrySavedData> countryCache;
        final String nativeDataName;
        final List<HunterEntity> bodies = new ArrayList<>();
        final Set<UUID> fixtureIdentities = new HashSet<>();
        HunterSocietySavedData data;
        CountrySavedData countries;

        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper;
            level = helper.getLevel();
            server = level.getServer();
            helper.assertTrue(level == server.overworld(), "Native continuity uses the real overworld owner");
            previousData = HunterSocietySavedData.get(level);
            previousCountries = CountryServer.data(server);
            Field name = HunterSocietySavedData.class.getDeclaredField("DATA_NAME");
            name.setAccessible(true);
            nativeDataName = (String) name.get(null);
            Field active = CountryServer.class.getDeclaredField("ACTIVE");
            active.setAccessible(true);
            countryCache = (Map<MinecraftServer, CountrySavedData>) active.get(null);
            data = new HunterSocietySavedData();
            data.setDataVersion(HunterSocietySavedData.CURRENT_DATA_VERSION);
            data.completeWorldAgeInitialization(1, level.getGameTime());
            ((SocietyServicesCarrier) (Object) data).hg$setServices(new SocietyServicesState());
            countries = new CountrySavedData(new CountryState(level.getSeed(), new CountryConfig(2, 1024, 1)));
            try {
                level.getDataStorage().set(nativeDataName, data);
                countryCache.put(server, countries);
                level.getDataStorage().set(CountrySavedData.NAME, countries);
                HunterWorldLeaderboard.invalidatePhysicalRankCache();
            } catch (RuntimeException | Error failure) {
                // A failed constructor is never passed to try-with-resources.close().
                try { restoreOwners(); }
                catch (RuntimeException | Error restorationFailure) { failure.addSuppressed(restorationFailure); }
                throw failure;
            }
        }

        SocietyHunterProfile newHunter() {
            var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Phase 8 continuity Hunter", "E", "Fighter");
            profile.level = 1;
            profile.xp = 7;
            profile.potential = 50;
            profile.awakeningPower = 100;
            profile.powerCeiling = 500;
            profile.marketGold = 1000;
            profile.country = "Original native origin";
            profile.trainingSessions = 7;
            profile.raids = 3;
            profile.wins = 2;
            profile.markIndependent();
            HunterProgressionRules.recalculatePower(profile);
            carrier(profile).hg$setGrowth(NativeGrowthState.enroll(profile.hunterId, NpcGrowthProfile.HumanRank.E,
                    profile.awakeningPower, profile.powerCeiling, profile.potential,
                    profile.trainingSessions, profile.raids, profile.wins, data.getSimulationCycle()));
            carrier(profile).hg$setPowers(new NativePowerState(profile.hunterId, "lightning",
                    level.getGameTime() + 100, Map.of("chain_lightning", level.getGameTime() + 300)));
            fixtureIdentities.add(profile.hunterId);
            data.putHunterProfile(profile);
            var life = SocietyServices.state(server).life();
            life.settings(false, true);
            life.enroll(profile.hunterId, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE,
                    "Continuity fixture", false, 25, false, data.getSimulationCycle(), 0, 0);
            life.observe(profile.hunterId, data.getSimulationCycle(), 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
            return profile;
        }

        CommerceState commerce() { return SocietyServices.state(server).commerce(); }

        HunterEntity materialize(ServerPlayer observer, SocietyHunterProfile profile) {
            var result = HunterPresenceManager.materializeNearPlayer(observer, profile);
            helper.assertTrue(result.success(), "Actual native materialization succeeds: " + result.message());
            var entity = level.getEntity(profile.presenceEntityId);
            helper.assertTrue(entity instanceof HunterEntity, "Native materialization registers a real Hunter body");
            var hunter = (HunterEntity) entity;
            bodies.add(hunter);
            hunter.setNoAi(true);
            hunter.setNoGravity(true);
            HunterEquipmentManager.setRaidReady(hunter, profile);
            helper.assertTrue(original(hunter.getMainHandItem()), "Native equipment reconstruction uses the sole auction original");
            return hunter;
        }

        void roundtrip() throws Exception {
            CompoundTag expectedCountries = countries.save(new CompoundTag(), level.registryAccess());
            CompoundTag nativeTag = compressedRoundtrip(data.save(new CompoundTag(), level.registryAccess()));
            var loader = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
            loader.setAccessible(true);
            HunterSocietySavedData restored;
            try { restored = (HunterSocietySavedData) loader.invoke(null, nativeTag, level.registryAccess()); }
            catch (InvocationTargetException failure) { throw new AssertionError("Native SavedData load failed", failure.getCause()); }
            var restoredCountries = CountrySavedData.load(compressedRoundtrip(expectedCountries), level.registryAccess());
            helper.assertTrue(restoredCountries.healthy()
                            && restoredCountries.save(new CompoundTag(), level.registryAccess()).equals(expectedCountries),
                    "The separate compressed country checkpoint is preserved exactly by its actual loader");
            data = restored;
            countries = restoredCountries;
            level.getDataStorage().set(nativeDataName, data);
            level.getDataStorage().set(CountrySavedData.NAME, countries);
            countryCache.put(server, countries);
            HunterWorldLeaderboard.invalidatePhysicalRankCache();
            helper.assertTrue(HunterSocietySavedData.get(level) == restored && CountryServer.data(server) == restoredCountries,
                    "Subsequent native operations resolve the genuinely reloaded owners, not the pre-save objects");
        }

        void assertSingleItemAndPresence(SocietyHunterProfile profile, UUID lotId, ItemStack expectedItem) {
            var lot = commerce().lot(lotId);
            var liveBodies = loadedBodies(profile.hunterId);
            helper.assertTrue(liveBodies.size() == 1 && liveBodies.getFirst().getUUID().equals(profile.presenceEntityId)
                            && data.allHunterProfiles().size() == 1
                            && commerce().lots().size() == 1 && lot.status == CommerceState.LotStatus.STORED
                            && lot.equipped && lot.owner.equals(CommerceState.Owner.hunter(profile.hunterId))
                            && ItemStack.matches(expectedItem, ItemStack.parseOptional(server.registryAccess(), lot.stack))
                            && commerce().payments().isEmpty(),
                    "All loaded dimensions contain exactly one incarnation for the sole native character and equipped lot");
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class,
                            bodies.getLast().getBoundingBox().inflate(8), item -> original(item.getItem())).isEmpty(),
                    "Discard/reconstruction never creates a dropped second copy of the owned original");
        }

        /** Enumerates already tracked entities only; this never asks Minecraft to load a chunk. */
        private List<HunterEntity> loadedBodies(UUID identity) {
            List<HunterEntity> result = new ArrayList<>();
            String nativeId = identity.toString();
            for (ServerLevel loadedLevel : server.getAllLevels()) {
                for (var entity : loadedLevel.getAllEntities()) {
                    if (entity instanceof HunterEntity hunter && !hunter.isRemoved()
                            && nativeId.equals(hunter.getPersistentData().getString(HunterPresenceManager.TAG_PROFILE_ID))) {
                        result.add(hunter);
                    }
                }
            }
            return result;
        }

        /** Attempt every restoration even if another owner/cache restoration fails. */
        private void restoreOwners() {
            Throwable failure = null;
            for (Runnable restore : new Runnable[]{
                    () -> level.getDataStorage().set(nativeDataName, previousData),
                    () -> level.getDataStorage().set(CountrySavedData.NAME, previousCountries),
                    () -> countryCache.put(server, previousCountries),
                    HunterWorldLeaderboard::invalidatePhysicalRankCache}) {
                try { restore.run(); }
                catch (RuntimeException | Error problem) {
                    if (failure == null) failure = problem;
                    else failure.addSuppressed(problem);
                }
            }
            if (failure instanceof RuntimeException runtime) throw runtime;
            if (failure instanceof Error error) throw error;
        }

        @Override public void close() {
            try {
                Set<HunterEntity> cleanup = new LinkedHashSet<>(bodies);
                // Include a native-created duplicate even when a failure occurred before helper bookkeeping.
                for (UUID identity : fixtureIdentities) cleanup.addAll(loadedBodies(identity));
                for (HunterEntity body : cleanup) if (!body.isRemoved()) body.discard();
            } finally {
                restoreOwners();
            }
        }
    }
}
