package com.huntersandgates.test;

import com.huntersandgates.endgame.PrivateSystemVault;
import com.huntersandgates.equipment.CatalogArtifactContent;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.immersion.FirstAidPolicy;
import com.huntersandgates.immersion.ProfessionDutyService;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeNpcSystemActor;
import com.huntersandgates.society.NativeNpcSystemCarrier;
import com.huntersandgates.society.NativeNpcSystemCodec;
import com.huntersandgates.society.NativeNpcSystemState;
import com.huntersandgates.society.NativeNpcSystemStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.NativeNpcSystemInventory;
import com.huntersandgates.society.commerce.NpcArtifactUse;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/**
 * Controlled prerequisites: real native world bootstrap, selected original UUIDs
 * inside/outside the fixed rare cohort, registered medical careers, finite native
 * wallets, a saved continued-growth baseline where stated, real survival logins,
 * and a real hostile of specified damage. Only actual Mob.doHurtTarget, quiet
 * player ticks and ProfessionDutyService.interact produce successful sources.
 * Native nextSimulationCycle controls the next available work/auction day; it
 * fabricates no work, training, raid or encounter outcome. The item fixture gives
 * the seller actual registered finite artifacts, then uses funded original
 * auctions. Reload assertions exercise the whole native codec, not a claimed
 * process restart. Deliberately malformed tags occur only in negative controls.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyNpcSystemGameTests {
    private static final String QUEST = "huntersgates_npc_system_quest";
    private static final String POLICY = "huntersgates_npc_system_policy";
    private static final String INVENTORY = "huntersgates_npc_system_inventory";
    private static final int QUIET = FirstAidPolicy.COMBAT_QUIET_TICKS + 5;
    private static final Set<Fixture> ACTIVE = new LinkedHashSet<>();

    @BeforeBatch(batch = QUEST) public static void prepareQuest(ServerLevel level) { prepare(level); }
    @BeforeBatch(batch = POLICY) public static void preparePolicy(ServerLevel level) { prepare(level); }
    @BeforeBatch(batch = INVENTORY) public static void prepareInventory(ServerLevel level) { prepare(level); }
    @AfterBatch(batch = QUEST) public static void closeQuest(ServerLevel level) { cleanup(level); }
    @AfterBatch(batch = POLICY) public static void closePolicy(ServerLevel level) { cleanup(level); }
    @AfterBatch(batch = INVENTORY) public static void closeInventory(ServerLevel level) { cleanup(level); }
    private static void prepare(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    private static void cleanup(ServerLevel level) {
        for (var fixture : List.copyOf(ACTIVE)) fixture.closeUnchecked();
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }

    @GameTest(template = "empty", batch = QUEST, timeoutTicks = 12_000)
    public static void prospectiveClinicalQuestPaysCanonicalXpAndSurvivesNativeReloadOnce(GameTestHelper helper) {
        open(helper, fixture -> {
            var medic = fixture.medic(true, true);
            var outside = fixture.medic(true, false);
            later(fixture, 80, () -> {
                fixture.hit(0); int hitTick = fixture.patients.getFirst().player.tickCount;
                helper.assertTrue(!fixture.treat(medic, 0).ok() && NativeNpcSystemStorage.absent(fixture.profile(medic)),
                        "Recent combat cannot acquire an NPC System before the original care admission");
                later(fixture, QUIET, () -> {
                    helper.assertTrue(fixture.patients.getFirst().player.tickCount - hitTick >= FirstAidPolicy.COMBAT_QUIET_TICKS,
                            "Actual native ticks complete the original medical quiet period");
                    var before = growth(fixture.profile(medic));
                    fixture.fullTreatment(medic, 0);
                    var acquired = system(fixture.profile(medic));
                    var first = growth(fixture.profile(medic));
                    helper.assertTrue(acquired != null && acquired.active() && acquired.completion() == null
                                    && acquired.acquisition().patient().equals(fixture.patients.getFirst().player.getUUID())
                                    && acquired.acquisition().equals(first.evolution().medicalSupport())
                                    && first.evolution().progress().equals(before.evolution().progress().award(7, before.evolution().efficiencyPermille())),
                            "Actual committed treatment acquires a prospective rare System; only the independent medical seven raw XP is paid");
                    fixture.fullTreatment(outside, 0);
                    helper.assertTrue(NativeNpcSystemStorage.absent(fixture.profile(outside))
                                    && growth(fixture.profile(outside)).evolution().medicalSupport() != null,
                            "The same genuine full-health medical source outside the fixed rare cohort grants no System");
                    var saved = fixture.profile(medic).save();
                    helper.assertTrue(!fixture.treat(medic, 0).ok() && saved.equals(fixture.profile(medic).save()),
                            "The acquisition work day cannot replay or complete its own new objective");
                    fixture.reload();
                    helper.assertTrue(acquired.equals(system(fixture.profile(medic))), "Native save/load preserves the exact prospective objective");
                    fixture.nextDay(); fixture.hit(1);
                    later(fixture, QUIET, () -> {
                        var previous = growth(fixture.profile(medic));
                        long training = fixture.profile(medic).trainingSessions, raids = fixture.profile(medic).raids, wins = fixture.profile(medic).wins;
                        fixture.fullTreatment(medic, 1);
                        var paid = growth(fixture.profile(medic)); var terminal = system(fixture.profile(medic));
                        var expected = previous.evolution().progress().award(7, previous.evolution().efficiencyPermille())
                                .award(NativeNpcSystemState.QUEST_RAW_XP, previous.evolution().efficiencyPermille());
                        helper.assertTrue(terminal.settlement() == NativeNpcSystemState.Settlement.REWARDED
                                        && terminal.completion().patient().equals(fixture.patients.get(1).player.getUUID())
                                        && terminal.completion().cycle() > terminal.acquisition().cycle()
                                        && !terminal.completion().patient().equals(terminal.acquisition().patient())
                                        && paid.evolution().progress().equals(expected)
                                        && paid.growth().equals(previous.growth()) && paid.sequence() == previous.sequence()
                                        && fixture.profile(medic).trainingSessions == training && fixture.profile(medic).raids == raids
                                        && fixture.profile(medic).wins == wins,
                                "A later distinct patient's actual work pays exactly seven support plus twenty-eight quest raw XP in the sole canonical owner without synthetic counters");
                        fixture.reload();
                        helper.assertTrue(terminal.equals(system(fixture.profile(medic))) && paid.equals(growth(fixture.profile(medic)))
                                        && !fixture.treat(medic, 1).ok(),
                                "Native reload retains both terminal settlement and canonical XP; the original producer rejects replay");
                        fixture.log("continued", medic); fixture.finish();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", batch = POLICY, timeoutTicks = 12_000)
    public static void disabledAndUnadoptedObjectivesUseTheirOriginalOwnersWithoutBanking(GameTestHelper helper) {
        open(helper, fixture -> {
            fixture.flag(EvolutionPolicy.Feature.NPC_GROWTH, false);
            var offAtAcquisition = fixture.medic(false, true);
            var disabled = fixture.medic(true, true);
            var nativeOnly = fixture.medic(false, true);
            var quarantined = fixture.medic(true, true);
            fixture.flag(EvolutionPolicy.Feature.NPC_SYSTEMS, false);
            later(fixture, 80, () -> {
                fixture.hit(0);
                later(fixture, QUIET, () -> {
                    fixture.fullTreatment(offAtAcquisition, 0);
                    helper.assertTrue(NativeNpcSystemStorage.absent(fixture.profile(offAtAcquisition)),
                            "A real full treatment while the independent System option is off creates no private record");
                    fixture.flag(EvolutionPolicy.Feature.NPC_SYSTEMS, true);
                    for (var medic : List.of(disabled, nativeOnly, quarantined)) fixture.fullTreatment(medic, 0);
                    for (var medic : List.of(disabled, nativeOnly, quarantined))
                        helper.assertTrue(system(fixture.profile(medic)) != null && system(fixture.profile(medic)).active(),
                                "Explicit enabled prospective work acquires the same first template regardless of continuation adoption");
                    helper.assertTrue(!fixture.treat(offAtAcquisition, 0).ok() && NativeNpcSystemStorage.absent(fixture.profile(offAtAcquisition)),
                            "Enabling the option does not scan or replay an already consumed professional day");
                    var invalid = fixture.profile(quarantined).save();
                    var raw = new CompoundTag(); raw.putInt("schema", 999); raw.putString("original", "retain growth quarantine");
                    invalid.put(NativeGrowthCodec.TAG_KEY, raw);
                    NativeSocietyGrowthBridge.readProfile(fixture.profile(quarantined), invalid);
                    var canonicalBefore = growth(fixture.profile(disabled));
                    fixture.nextDay(); fixture.hit(1);
                    later(fixture, QUIET, () -> {
                        fixture.flag(EvolutionPolicy.Feature.NPC_SYSTEMS, false);
                        fixture.fullTreatment(disabled, 1);
                        helper.assertTrue(system(fixture.profile(disabled)).settlement() == NativeNpcSystemState.Settlement.DISABLED
                                        && growth(fixture.profile(disabled)).evolution().progress().equals(canonicalBefore.evolution().progress()),
                                "Disabled completion is terminal and consumes original work without banking quest or support XP");
                        fixture.flag(EvolutionPolicy.Feature.NPC_SYSTEMS, true);
                        fixture.flag(EvolutionPolicy.Feature.NPC_GROWTH, true);
                        long xp = fixture.profile(nativeOnly).xp;
                        helper.assertTrue(growth(fixture.profile(nativeOnly)) == null || growth(fixture.profile(nativeOnly)).evolution() == null,
                                "The original recipient is still unadopted immediately before its actual quest award with continuation enabled");
                        fixture.fullTreatment(nativeOnly, 1);
                        helper.assertTrue(system(fixture.profile(nativeOnly)).settlement() == NativeNpcSystemState.Settlement.NATIVE_SETTLED
                                        && (growth(fixture.profile(nativeOnly)) == null || growth(fixture.profile(nativeOnly)).evolution() == null)
                                        && fixture.profile(nativeOnly).level == 1 && fixture.profile(nativeOnly).xp == xp + 29,
                                "Unadopted native level-one potential-fifty actor uses original awardXp(28) scaling (29 XP) and the quest cannot trigger continuation adoption even when enabled");
                        fixture.flag(EvolutionPolicy.Feature.NPC_GROWTH, false);
                        fixture.fullTreatment(quarantined, 1);
                        helper.assertTrue(system(fixture.profile(quarantined)).settlement() == NativeNpcSystemState.Settlement.QUARANTINED
                                        && raw.equals(fixture.profile(quarantined).save().get(NativeGrowthCodec.TAG_KEY))
                                        && growth(fixture.profile(quarantined)) == null,
                                "Independent growth quarantine prevents rewards and remains byte-exact while the quest source is consumed");
                        fixture.fullTreatment(offAtAcquisition, 1);
                        helper.assertTrue(system(fixture.profile(offAtAcquisition)).active()
                                        && system(fixture.profile(offAtAcquisition)).acquisition().patient().equals(fixture.patients.get(1).player.getUUID()),
                                "A fresh real opportunity after enabling can acquire; the earlier disabled work is never resurrected");
                        fixture.reload(); fixture.flag(EvolutionPolicy.Feature.NPC_GROWTH, true);
                        helper.assertTrue(system(fixture.profile(disabled)).settlement() == NativeNpcSystemState.Settlement.DISABLED
                                        && !fixture.treat(disabled, 1).ok()
                                        && raw.equals(fixture.profile(quarantined).save().get(NativeGrowthCodec.TAG_KEY)),
                                "Reload and re-enable do not reopen disabled settlement or overwrite the original growth quarantine");
                        fixture.log("disabled", disabled); fixture.log("native", nativeOnly); fixture.log("quarantined", quarantined);
                        fixture.finish();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", batch = INVENTORY, timeoutTicks = 12_000)
    public static void acquiredSystemStoresAndUsesFundedOriginalLotsWithSafeDisableAndEstateRelease(GameTestHelper helper) {
        open(helper, fixture -> {
            var medic = fixture.medic(true, true);
            later(fixture, 80, () -> {
                fixture.hit(0);
                later(fixture, QUIET, () -> {
                    fixture.fullTreatment(medic, 0);
                    var actor = NativeNpcSystemActor.resolve(medic.body()).orElseThrow();
                    var mercy = CatalogArtifactContent.find("mercy_pendant").orElseThrow();
                    var ward = CatalogArtifactContent.find("ember_ward").orElseThrow();
                    var recovery = new ItemStack(mercy.item());
                    CustomData.update(DataComponents.CUSTOM_DATA, recovery, tag -> tag.putString("serial", "one-paid-system-original"));
                    var healLot = fixture.purchase(medic, recovery); var wardLot = fixture.purchase(medic, new ItemStack(ward.item()));
                    var exact = healLot.stack.copy(); var wardExact = wardLot.stack.copy();
                    long balance = fixture.profile(medic).marketGold;
                    helper.assertTrue(NativeNpcSystemInventory.store(actor, healLot.id) && NativeNpcSystemInventory.store(actor, wardLot.id)
                                    && !NativeNpcSystemInventory.store(actor, healLot.id)
                                    && healLot.status == CommerceState.LotStatus.SYSTEM_STORED && healLot.stack.equals(exact)
                                    && wardLot.stack.equals(wardExact) && NativeNpcSystemInventory.inspect(actor).orElseThrow().size() == 2,
                            "The authenticated acquired NPC stores two already purchased originals; duplicate deposit creates no stack or balance");
                    var market = CommerceService.snapshot(fixture.patients.getFirst().player, fixture.base.data, fixture.commerce());
                    helper.assertTrue(market.auctions().stream().noneMatch(row -> row.id().equals(healLot.id) || row.id().equals(wardLot.id))
                                    && market.lots().stream().noneMatch(row -> row.id().equals(healLot.id) || row.id().equals(wardLot.id))
                                    && !CommerceService.claimLot(fixture.patients.getFirst().player, fixture.base.data, fixture.commerce(), healLot.id).ok(),
                            "NPC private custody exposes neither a public listing nor a player warehouse claim");
                    var impostor = fixture.body(fixture.profile(medic), false);
                    helper.assertTrue(NativeNpcSystemActor.resolve(impostor).isEmpty(),
                            "Another real body carrying the same profile tag is not the canonical presence and cannot authenticate");
                    impostor.discard();
                    fixture.reload();
                    helper.assertTrue(!NativeNpcSystemInventory.withdraw(actor, healLot.id), "A pre-reload actor capability cannot mutate replacement owner records");
                    actor = NativeNpcSystemActor.resolve(medic.body()).orElseThrow();
                    var currentHeal = fixture.commerce().lot(healLot.id); var currentWard = fixture.commerce().lot(wardLot.id);
                    helper.assertTrue(currentHeal.stack.equals(exact) && currentWard.stack.equals(wardExact)
                                    && NativeNpcSystemInventory.inspect(actor).orElseThrow().size() == 2,
                            "Whole native codec reload retains exact sole item stacks and acquisition custody");
                    var healthy = fixture.commerce().toTag();
                    helper.assertTrue(!NpcArtifactUse.tick(medic.body()) && healthy.equals(fixture.commerce().toTag()),
                            "Full health gives no native urgency: storage alone spends no charge or cooldown");
                    medic.body().setHealth(Math.max(1, Math.min(medic.body().getMaxHealth() - 8, medic.body().getMaxHealth() * .75F)));
                    float health = medic.body().getHealth(); int charges = mercy.remaining(ItemStack.parseOptional(fixture.base.server.registryAccess(), currentHeal.stack));
                    long now = fixture.base.server.overworld().getGameTime();
                    helper.assertTrue(NpcArtifactUse.tick(medic.body()) && medic.body().getHealth() > health
                                    && mercy.remaining(ItemStack.parseOptional(fixture.base.server.registryAccess(), currentHeal.stack)) == charges - 1
                                    && currentHeal.status == CommerceState.LotStatus.STORED
                                    && fixture.commerce().npcArtifactReadyAt(medic.id(), mercy.key()) == now + mercy.cooldown()
                                    && currentWard.status == CommerceState.LotStatus.SYSTEM_STORED && currentWard.stack.equals(wardExact)
                                    && fixture.profile(medic).marketGold == balance,
                            "Actual native recovery urgency withdraws only the chosen original, debits its finite charge and shared deadline, and applies the real effect");
                    var paid = fixture.commerce().toTag();
                    helper.assertTrue(!NpcArtifactUse.tick(medic.body()) && paid.equals(fixture.commerce().toTag()),
                            "A second artifact decision cannot evade the original paid family cooldown");
                    fixture.flag(EvolutionPolicy.Feature.NPC_SYSTEMS, false);
                    helper.assertTrue(NativeNpcSystemInventory.withdraw(actor, currentWard.id)
                                    && currentWard.status == CommerceState.LotStatus.STORED && currentWard.stack.equals(wardExact)
                                    && !NativeNpcSystemInventory.store(actor, currentWard.id),
                            "Disable prevents new custody but still returns the actual owned item without loss or duplication");
                    fixture.flag(EvolutionPolicy.Feature.NPC_SYSTEMS, true);
                    medic.body().setHealth(medic.body().getMaxHealth());
                    helper.assertTrue(NativeNpcSystemInventory.store(actor, currentWard.id), "The same unselected finite original can be stored after explicit re-enable");
                    var beforeQuarantine = fixture.profile(medic).save();
                    var damaged = beforeQuarantine.copy(); var unknown = new CompoundTag(); unknown.putInt("schema", 99);
                    unknown.putString("original", "retain independent System"); damaged.put(NativeNpcSystemCodec.KEY, unknown);
                    NativeNpcSystemStorage.readProfile(fixture.profile(medic), damaged);
                    helper.assertTrue(NativeNpcSystemActor.resolve(medic.body()).isEmpty()
                                    && !NativeNpcSystemInventory.withdraw(actor, currentWard.id)
                                    && unknown.equals(fixture.profile(medic).save().get(NativeNpcSystemCodec.KEY))
                                    && Objects.equals(beforeQuarantine.get(NativeGrowthCodec.TAG_KEY), fixture.profile(medic).save().get(NativeGrowthCodec.TAG_KEY))
                                    && currentWard.stack.equals(wardExact),
                            "A malformed System is quarantined independently; no stale capability releases or overwrites its original item or growth");
                    NativeNpcSystemStorage.readProfile(fixture.profile(medic), beforeQuarantine); // controlled negative-case restoration
                    fixture.profile(medic).status = HunterLifeStatus.RETIRED; // controlled original terminal owner, no invented death
                    fixture.nextDay();
                    for (int i = 0; i < 64 && currentWard.status == CommerceState.LotStatus.SYSTEM_STORED; i++)
                        CommerceService.advance(fixture.base.server, fixture.base.data, fixture.commerce(), fixture.base.cycle(), 8);
                    helper.assertTrue(currentWard.status == CommerceState.LotStatus.STORED && currentWard.stack.equals(wardExact)
                                    && currentWard.owner.equals(CommerceState.Owner.hunter(medic.id()))
                                    && NativeNpcSystemActor.resolve(medic.body()).isEmpty(),
                            "The original terminal-owner maintenance releases private custody into the ordinary estate path without manufacturing a body or changing item identity");
                    fixture.reload(); fixture.log("inventory", medic); fixture.finish();
                });
            });
        });
    }

    @FunctionalInterface private interface Action { void run() throws Exception; }
    @FunctionalInterface private interface Start { void run(Fixture fixture) throws Exception; }
    private static void later(Fixture fixture, int ticks, Action action) {
        fixture.base.helper.runAfterDelay(ticks, () -> {
            try { action.run(); } catch (Throwable failure) { fixture.closeUnchecked(); rethrow(failure); }
        });
    }
    private static void rethrow(Throwable failure) {
        if (failure instanceof Error error) throw error;
        if (failure instanceof RuntimeException error) throw error;
        throw new IllegalStateException("Native NPC System fixture failed", failure);
    }
    private static void open(GameTestHelper helper, Start action) {
        var city = new com.huntersandgates.country.CountryState(56,
                new com.huntersandgates.country.CountryConfig(1, 65_536, 0)).country(0).cities().getFirst();
        var center = new ChunkPos(new BlockPos(city.x(), 80, city.z())); boolean ready = true;
        for (int x = center.x - 1; x <= center.x + 1; x++) for (int z = center.z - 1; z <= center.z + 1; z++) {
            var chunk = new ChunkPos(x, z);
            ready &= helper.getLevel().areEntitiesLoaded(chunk.toLong()) && helper.getLevel().isPositionEntityTicking(chunk.getMiddleBlockPosition(80));
        }
        if (!ready) {
            helper.assertTrue(helper.getTick() < 9_000, "The original capital becomes entity-ticking before clinical actors are created");
            helper.runAfterDelay(1, () -> open(helper, action)); return;
        }
        Fixture fixture = null;
        try {
            var data = HunterSocietySavedData.get(helper.getLevel().getServer().overworld());
            NpcGuildBootstrap.ensureNpcGuildsNow(helper.getLevel().getServer());
            for (int i = 0; i < 366 && !data.isWorldAgeInitialized(); i++) HunterSocietySimulation.tick(helper.getLevel().getServer());
            helper.assertTrue(data.isWorldAgeInitialized(), "The original native bootstrap finishes before measured System opportunities");
            fixture = new Fixture(helper); ACTIVE.add(fixture); action.run(fixture);
        } catch (Throwable failure) { if (fixture != null) fixture.closeUnchecked(); rethrow(failure); }
    }

    private record Medic(UUID id, HunterEntity body) {}
    private static NativeGrowthState growth(SocietyHunterProfile profile) { return ((NativeGrowthCarrier) (Object) profile).hg$getGrowth(); }
    private static NativeNpcSystemState system(SocietyHunterProfile profile) { return NativeNpcSystemStorage.state(profile); }
    private static final class Fixture implements AutoCloseable {
        final NativeSocietyGateRightsGameTests.Fixture base;
        final List<TestHunters> patients = new ArrayList<>();
        final List<Medic> medics = new ArrayList<>();
        final List<HunterEntity> bodies = new ArrayList<>();
        final boolean previousGrowth, previousSystems;
        boolean closed;
        Fixture(GameTestHelper helper) throws Exception {
            base = new NativeSocietyGateRightsGameTests.Fixture(helper);
            previousGrowth = EvolutionPolicyServer.npcGrowthEnabled(base.server); previousSystems = EvolutionPolicyServer.npcSystemsEnabled(base.server);
            flag(EvolutionPolicy.Feature.NPC_GROWTH, true); flag(EvolutionPolicy.Feature.NPC_SYSTEMS, true);
            patients.add(base.player(false));
            var other = TestHunters.opposing(helper); base.players.add(other); patients.add(other);
            for (var patient : patients) {
                patient.observeNativePresences(); patient.player.setGameMode(GameType.SURVIVAL);
                patient.player.getAbilities().instabuild = false; patient.player.getAbilities().invulnerable = false;
                patient.player.setNoGravity(true);
                // A real login has a pending position acknowledgement. A raw
                // setPos here is undone when the mock client accepts that older
                // teleport, especially for the second patient born at the test
                // structure. Move through the native listener and accept only
                // its emitted packets; never clear damage-protection flags.
                patient.player.connection.teleport(base.fixtureOrigin.getX() + .5, base.fixtureOrigin.getY(),
                        base.fixtureOrigin.getZ() + .5, patient.player.getYRot(), patient.player.getXRot());
                patient.player.getFoodData().setFoodLevel(10); patient.player.getFoodData().setSaturation(0);
                patient.state().HunterRank = 1; patient.state().ranking = "E"; patient.state().Level = 1;
                base.data.getOrCreatePlayerProfile(patient.player.getUUID());
                base.countries.enroll(patient.player.getUUID(), true, "", patient.player.getX(), patient.player.getZ(), true, null, base.cycle());
                CivicService.registerPlayer(patient.player); patient.acknowledgeNativeTeleports();
                helper.assertTrue(base.server.getPlayerList().getPlayer(patient.player.getUUID()) == patient.player
                                && patient.player.distanceToSqr(base.fixtureOrigin.getX() + .5, base.fixtureOrigin.getY(),
                                    base.fixtureOrigin.getZ() + .5) < .0001,
                        "Each distinct real survival login acknowledges the actual native teleport to the clinical fixture: " + patient.player.position());
            }
        }
        LifeState life() { return SocietyServices.state(base.server).life(); }
        CommerceState commerce() { return SocietyServices.state(base.server).commerce(); }
        SocietyHunterProfile profile(Medic medic) { return base.data.getHunterProfile(medic.id()); }
        Medic medic(boolean adopted, boolean cohort) {
            UUID id;
            do { id = UUID.randomUUID(); } while (NativeNpcSystemState.cohort(base.server.overworld().getSeed(), id) != cohort);
            var profile = new SocietyHunterProfile(id, null, "Clinical System " + medics.size(), "E", "Healer");
            profile.level = adopted ? 100 : 1; profile.potential = 50; profile.ambition = 50; profile.greed = 50;
            profile.awakeningPower = 100; profile.powerCeiling = 200; profile.power = 100;
            profile.marketGold = 500; profile.markIndependent(); base.data.putHunterProfile(profile);
            life().enroll(profile.hunterId, LifeState.Career.MEDICAL_WORKER, LifeState.Specialty.MEDIC,
                    "Treat actual patients", false, 25, false, base.cycle(), 0, 0);
            base.countries.enroll(profile.hunterId, false, "", base.fixtureOrigin.getX(), base.fixtureOrigin.getZ(), true, null, base.cycle());
            SocietyServices.state(base.server).civic().observe(profile.hunterId, false, profile.name, 0, "E", CivicState.LicenseStatus.ACTIVE, base.cycle());
            if (adopted) {
                NativeSocietyGrowthBridge.enroll(profile);
                var initial = growth(profile);
                base.helper.assertTrue(initial != null, "Native identity is enrollable before the disclosed continued-save prerequisite");
                var save = profile.save(); save.put(NativeGrowthCodec.TAG_KEY,
                        NativeGrowthCodec.write(initial.enableEvolution(profile.level, profile.xp, profile.power, profile.trainingSessions, profile.raids, profile.wins)));
                NativeSocietyGrowthBridge.readProfile(profile, save);
            }
            var body = body(profile, true); var medic = new Medic(profile.hunterId, body); medics.add(medic); return medic;
        }
        HunterEntity body(SocietyHunterProfile profile, boolean canonical) {
            var body = (HunterEntity) SololevelingModEntities.HUNTER.get().create(base.helper.getLevel());
            base.helper.assertTrue(body != null, "The original native Hunter factory is available");
            double angle = bodies.size() * .6;
            body.setPos(patients.getFirst().player.getX() + Math.cos(angle) * 2, patients.getFirst().player.getY(),
                    patients.getFirst().player.getZ() + Math.sin(angle) * 2);
            body.setNoGravity(true); body.setNoAi(true); HunterPresenceManager.syncIdentity(profile, body, base.helper.getLevel().getGameTime());
            base.helper.assertTrue(base.helper.getLevel().addFreshEntity(body), "A real original Hunter body enters the native entity lookup");
            if (canonical) {
                profile.presenceEntityId = body.getUUID(); profile.presenceAnchored = true;
                profile.presenceX = body.getX(); profile.presenceY = body.getY(); profile.presenceZ = body.getZ();
                profile.presenceLastSeenTick = base.helper.getLevel().getGameTime();
            }
            bodies.add(body); return body;
        }
        ProfessionDutyService.Result treat(Medic medic, int patient) { return ProfessionDutyService.interact(patients.get(patient).player, medic.id()); }
        void fullTreatment(Medic medic, int index) {
            var patient = patients.get(index); var profile = profile(medic);
            var nativePlayer = patient.state().writeNBT(base.server.registryAccess()).copy();
            var playerInventory = patient.player.getInventory().save(new ListTag());
            boolean vault = patient.player.hasData(PrivateSystemVault.DATA);
            Tag privateItems = vault ? patient.player.getData(PrivateSystemVault.DATA).copy() : null;
            float before = patient.player.getHealth(); long gold = profile.marketGold;
            long training = profile.trainingSessions, raids = profile.raids, wins = profile.wins;
            int work = life().person(medic.id()).workDays();
            var result = treat(medic, index);
            String admission = result.ok() ? "" : admissionDetails(medic, index);
            base.helper.assertTrue(result.ok() && patient.player.getHealth() == before + 2
                            && life().person(medic.id()).workDays() == work + 1,
                    "The original professional appointment commits actual two-HP care and one finite work day: " + result.message() + admission);
            base.helper.assertTrue(profile.marketGold == gold && profile.trainingSessions == training && profile.raids == raids && profile.wins == wins,
                    "Medical/System opportunities do not fabricate a wallet debit, native training or raid history");
            base.helper.assertTrue(nativePlayer.equals(patient.state().writeNBT(base.server.registryAccess()))
                            && playerInventory.equals(patient.player.getInventory().save(new ListTag()))
                            && vault == patient.player.hasData(PrivateSystemVault.DATA)
                            && (!vault || privateItems.equals(patient.player.getData(PrivateSystemVault.DATA))),
                    "The patient's original System capability, native personal progression, inventory and private vault remain exact");
        }
        String admissionDetails(Medic medic, int index) {
            var profile = profile(medic); var body = medic.body(); var patient = patients.get(index).player;
            var registration = SocietyServices.state(base.server).civic().registration(medic.id());
            int country = registration == null ? -1 : registration.country();
            Object resolved;
            try {
                var method = ProfessionDutyService.class.getDeclaredMethod("availableBody", net.minecraft.server.MinecraftServer.class,
                        HunterSocietySavedData.class, SocietyHunterProfile.class, int.class);
                method.setAccessible(true); resolved = method.invoke(null, base.server, base.data, profile, country);
            } catch (ReflectiveOperationException changed) { throw new AssertionError("Pinned clinical admission diagnostic changed", changed); }
            String details = " [patient=" + index + ", availableBody=" + (resolved == body)
                    + ", nativeOwner=" + (base.data == HunterSocietySavedData.get(base.server.overworld()))
                    + ", currentBody=" + (base.server.overworld().getEntity(body.getUUID()) == body)
                    + ", currentIdentity=" + (HunterPresenceManager.profileFor(base.data, body) == profile)
                    + ", canonical=" + body.getUUID().equals(profile.presenceEntityId)
                    + ", status=" + profile.status + ", retiring=" + profile.retirementRequested
                    + ", injury=" + profile.injuryDaysRemaining + ", operation=" + profile.operationalState
                    + ", idle=" + profile.isOperationallyIdle() + ", independent=" + profile.hasIndependentWorldActivity()
                    + ", reserved=" + profile.hasActivePublicContractReservation(base.server.overworld().getGameTime())
                    + ", alive=" + body.isAlive() + ", removed=" + body.isRemoved() + ", target=" + body.getTarget()
                    + ", bodyPos=" + body.position() + ", patientPos=" + patient.position()
                    + ", distanceSquared=" + body.distanceToSqr(patient) + ", sight=" + patient.hasLineOfSight(body)
                    + ", sameLevel=" + (body.level() == patient.level()) + ", country=" + country + "]";
            com.mojang.logging.LogUtils.getLogger().error("HG_NPC_SYSTEM_ADMISSION {}", details);
            return details;
        }
        void hit(int index) {
            var patient = patients.get(index).player; patients.get(index).acknowledgeNativeTeleports();
            var hostile = EntityType.ZOMBIE.create(base.helper.getLevel());
            base.helper.assertTrue(hostile != null, "The native hostile factory exists");
            hostile.setNoAi(true); hostile.setNoGravity(true); hostile.setPos(patient.getX() + 1, patient.getY(), patient.getZ());
            hostile.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12); hostile.setTarget(patient);
            base.helper.assertTrue(base.helper.getLevel().addFreshEntity(hostile), "The hostile is an actual server entity");
            try {
                float before = patient.getHealth();
                base.helper.assertTrue(hostile.doHurtTarget(patient) && before - patient.getHealth() >= 8 && patient.isAlive(),
                        "Actual Mob.doHurtTarget leaves at least the bounded eight-HP hostile wound budget and a living patient");
            } finally { hostile.discard(); }
        }
        CommerceState.Lot purchase(Medic medic, ItemStack original) {
            var seller = patients.getFirst(); var profile = profile(medic); long before = profile.marketGold;
            seller.player.setItemSlot(EquipmentSlot.MAINHAND, original.copy());
            var opened = CommerceService.openAuction(seller.player, base.data, commerce(), 20, 1);
            base.helper.assertTrue(opened.ok() && seller.player.getMainHandItem().isEmpty()
                            && CommerceService.bidHunter(base.server, base.data, commerce(), medic.id(), opened.id(), 20).ok()
                            && profile.marketGold == before - 20,
                    "The actual seller item enters original escrow and a funded native NPC bid pays twenty gold");
            var lot = commerce().lot(opened.id()); nextDay();
            for (int i = 0; i < 64 && (lot.status == CommerceState.LotStatus.AUCTION || lot.lastActionCycle < base.cycle()); i++)
                CommerceService.advance(base.server, base.data, commerce(), base.cycle(), 8);
            base.helper.assertTrue(lot.status == CommerceState.LotStatus.STORED && lot.owner.equals(CommerceState.Owner.hunter(medic.id()))
                            && ItemStack.matches(original, ItemStack.parseOptional(base.server.registryAccess(), lot.stack)),
                    "Original native auction settlement transfers the exact component-bearing finite item");
            return lot;
        }
        long nextDay() { return base.data.nextSimulationCycle(); }
        void flag(EvolutionPolicy.Feature feature, boolean enabled) {
            var snapshot = EvolutionPolicyServer.snapshot(base.server);
            if (snapshot.policy().enabled(feature) != enabled)
                EvolutionPolicyServer.edit(base.server.createCommandSourceStack().withPermission(4), snapshot.policy().revision(), feature, enabled);
        }
        void reload() throws Exception {
            var saved = base.data.save(new CompoundTag(), base.server.registryAccess());
            var load = HunterSocietySavedData.class.getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class); load.setAccessible(true);
            var restored = (HunterSocietySavedData) load.invoke(null, saved, base.server.registryAccess());
            var restoredServices = ((SocietyServicesCarrier) (Object) restored).hg$getServices();
            base.helper.assertTrue(restoredServices != null
                            && commerce().toTag().equals(restoredServices.commerce().toTag())
                            && life().toJson().equals(restoredServices.life().toJson()),
                    "The original full Society codec retains exact commerce custody and professional receipts");
            for (var medic : medics) {
                var before = profile(medic); var loaded = restored.getHunterProfile(medic.id());
                base.helper.assertTrue(loaded != null && Objects.equals(system(before), system(loaded))
                                && Objects.equals(growth(before), growth(loaded))
                                && Objects.equals(before.save().get(NativeNpcSystemCodec.KEY), loaded.save().get(NativeNpcSystemCodec.KEY))
                                && Objects.equals(before.save().get(NativeGrowthCodec.TAG_KEY), loaded.save().get(NativeGrowthCodec.TAG_KEY)),
                        "Native profile load independently proves exact System, canonical progression and both quarantine domains before owner rebinding");
                base.data.putHunterProfile(loaded);
            }
            base.carrier.hg$setServices(restoredServices); base.data.setDirty();
        }
        void log(String mode, Medic medic) {
            var profile = profile(medic); var state = system(profile); var growth = growth(profile);
            com.mojang.logging.LogUtils.getLogger().info("HG_NPC_SYSTEM mode={} hunter={} template={} acquisition={} completion={} settlement={} nativeLevel={} nativeXp={} canonicalXp={} nativeTraining={} nativeRaids={} nativeWins={} commerceSchema={}",
                    mode, medic.id(), NativeNpcSystemState.TEMPLATE, state == null ? "absent" : state.acquisition().event(),
                    state == null || state.completion() == null ? "absent" : state.completion().event(), state == null ? "absent" : state.settlement(),
                    profile.level, profile.xp, growth == null || growth.evolution() == null ? "absent" : growth.evolution().progress().xp(),
                    profile.trainingSessions, profile.raids, profile.wins, commerce().toTag().getInt("schema"));
        }
        void finish() { closeUnchecked(); base.helper.succeed(); }
        void closeUnchecked() { try { close(); } catch (Exception failure) { throw new IllegalStateException("NPC System fixture cleanup failed", failure); } }
        @Override public void close() throws Exception {
            if (closed) return; closed = true; ACTIVE.remove(this);
            try {
                for (var body : bodies) body.discard();
                for (var medic : medics) base.data.allHunterProfiles().removeIf(profile -> profile.hunterId.equals(medic.id()));
                base.close();
            } finally { flag(EvolutionPolicy.Feature.NPC_SYSTEMS, previousSystems); flag(EvolutionPolicy.Feature.NPC_GROWTH, previousGrowth); }
        }
    }
    private NativeSocietyNpcSystemGameTests() {}
}
