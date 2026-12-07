package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchRouteState;
import com.huntersandgates.monarch.MonarchResearch;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.monarch.VoidRoutes;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.test.monarch.MonarchQualificationFixture;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real native payments and timed effects after explicitly synthetic earned selection prerequisites. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MonarchResourceAndRouteGameTests {
    @GameTest(template = "formation_arena", batch = "monarch_creation_paid_lifecycle", timeoutTicks = 340)
    public static void creationConsumesOriginalMaterialsOnceAndStopsAtItsFiniteRepairReserve(GameTestHelper helper) {
        var scene = new Scene(helper, "creation", MonarchTechniques.CREATION_WORKSHOP);
        scene.guard(() -> {
            scene.setup();
            var player = scene.fixture.player;
            var sword = new ItemStack(Items.IRON_SWORD); sword.setDamageValue(100);
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);
            helper.assertTrue(scene.iron() == 0, "The disposable player begins without Creation material stock");
            scene.denied(MonarchTechniques.CREATION_WORKSHOP);
            scene.denied(MonarchTechniques.CREATION_CONSTRUCT);
            helper.assertTrue(PowerRuntime.activeCount(player) == 0 && sword.getDamageValue() == 100,
                    "Material denial creates neither a repair field nor a guardian");
            // One finite initial stock after the denial probes; never replenished during a paid source.
            int slot = player.getInventory().getFreeSlot();
            helper.assertTrue(slot >= 0, "Controlled stock has an original empty inventory slot");
            player.getInventory().setItem(slot, new ItemStack(Items.IRON_INGOT, 3));
            player.getInventory().setChanged();
            scene.paid(MonarchTechniques.CREATION_WORKSHOP);
            helper.assertTrue(scene.iron() == 2 && PowerRuntime.activeCount(player) == 1,
                    "The committed native workshop consumes exactly one original ingot");
            scene.later(10, () -> {
                scene.paid(MonarchTechniques.CREATION_CONSTRUCT);
                helper.assertTrue(scene.iron() == 0 && scene.guardians().size() == 1,
                        "The committed native guardian consumes the two remaining original ingots exactly once");
            });
            scene.later(45, () -> helper.assertTrue(sword.getDamageValue() < 100 && sword.getDamageValue() >= 76,
                    "Actual world ticks repair the equipped original item within the finite reserve"));
            scene.later(270, () -> {
                helper.assertTrue(sword.getDamageValue() == 76 && scene.iron() == 0,
                        "One unrefined workshop restores exactly 24 durability and never creates or refunds material");
                helper.assertTrue(PowerRuntime.activeCount(player) == 0 && scene.guardians().isEmpty(),
                        "Both actual paid effects expire through the existing runtime owner");
                PowerCombat.clear(player);
                helper.assertTrue(scene.iron() == 0 && sword.getDamageValue() == 76,
                        "Repeated cleanup cannot duplicate ingots or replay repairs");
                scene.finish();
            });
        });
    }

    @GameTest(template = "formation_arena", batch = "monarch_creation_maintenance_locked", timeoutTicks = 330)
    public static void guardianMaintenanceRequiresTheLearnedArtificerCertificate(GameTestHelper helper) {
        maintenanceScene(helper, false);
    }

    @GameTest(template = "formation_arena", batch = "monarch_creation_maintenance_learned", timeoutTicks = 330)
    public static void guardianMaintenanceSharesTheOriginalEquipmentRepairReserve(GameTestHelper helper) {
        maintenanceScene(helper, true);
    }

    private static void maintenanceScene(GameTestHelper helper, boolean learned) {
        var scene = new Scene(helper, "creation", MonarchTechniques.CREATION_WORKSHOP);
        scene.guard(() -> {
            scene.setup();
            var player = scene.fixture.player;
            var portfolio = PowerProgression.get(player).orElseThrow();
            var progress = portfolio.families().get(scene.family);
            var certificates = new HashSet<>(progress.completed());
            certificates.add(MonarchResearch.CREATION_BLUEPRINT);
            certificates.add(MonarchResearch.CREATION_WORKSHOP);
            if (learned) certificates.add(MonarchResearch.CREATION_ARTIFICER);
            helper.assertTrue(PowerProgression.updatePlayer(player, portfolio.revision(),
                    portfolio.progress(scene.family, new FamilyProgress(progress.earned(), certificates,
                            progress.evidence(), progress.legacyAbilities(), progress.lastOutcomeTick()))),
                    "Explicit synthetic certificates isolate the learned benefit, not a natural progression playthrough");
            helper.assertTrue(MonarchResearch.has(player, MonarchResearch.CREATION_ARTIFICER) == learned,
                    "The qualified player has exactly the expected Artificer access");
            for (var stack : player.getAllSlots()) if (stack.isDamageableItem()) stack.setDamageValue(0);
            helper.assertTrue(scene.iron() == 0, "The disposable player has no pre-existing iron");
            // The equipment under test replaces MAIN_HAND. Keep its material
            // stock in a separate backpack slot so equipping the sword cannot
            // replace the one remaining ingot before the native payment.
            int slot = -1;
            for (int i = 9; i < 36; i++) if (player.getInventory().getItem(i).isEmpty()) {
                slot = i; break;
            }
            helper.assertTrue(slot >= 0, "Original finite material stock fits a separate backpack slot");
            player.getInventory().setItem(slot, new ItemStack(Items.IRON_INGOT, 3));
            player.getInventory().setChanged();
            scene.paid(MonarchTechniques.CREATION_CONSTRUCT);
            var guardian = scene.guardians().stream().findFirst().orElseThrow();
            helper.assertTrue(guardian.getMaxHealth() == 64 && scene.iron() == 1
                            && PowerRuntime.livePaidCreationGuardians(player).equals(List.of(guardian)),
                    "One actual Blueprint guardian exists under its original paid material-funded source");
            var sword = new ItemStack(Items.IRON_SWORD);
            sword.setDamageValue(100);
            scene.later(10, () -> {
                scene.denied(MonarchTechniques.CREATION_WORKSHOP);
                helper.assertTrue(scene.iron() == 1, "A pristine guardian and equipment cannot charge for empty maintenance");
                // Controlled damage setup, not claimed as native hostile evidence.
                guardian.setHealth(58);
                if (!learned) {
                    scene.denied(MonarchTechniques.CREATION_WORKSHOP);
                    helper.assertTrue(scene.iron() == 1 && guardian.getHealth() == 58,
                            "The damaged guardian alone cannot admit an unlearned repair field");
                    player.setItemInHand(InteractionHand.MAIN_HAND, sword);
                    helper.assertTrue(scene.iron() == 1,
                            "Equipping damaged equipment preserves the original material needed to fund its repair");
                }
                scene.paid(MonarchTechniques.CREATION_WORKSHOP);
                helper.assertTrue(scene.iron() == 0 && PowerRuntime.hasPaidMonarchOutcomeSource(player, MonarchTechniques.CREATION_WORKSHOP),
                        "Exactly one original iron ingot funds the actual workshop and its paid source is registered");
            });
            scene.later(80, () -> {
                helper.assertTrue(guardian.getHealth() == (learned ? 64 : 58),
                        "Only learned maintenance restores its own live guardian health through finite paid pulses");
                if (learned) player.setItemInHand(InteractionHand.MAIN_HAND, sword);
            });
            scene.later(215, () -> {
                helper.assertTrue(guardian.isAlive() && guardian.getHealth() == (learned ? 64 : 58)
                                && sword.getDamageValue() == (learned ? 76 : 64) && scene.iron() == 0,
                        "Six restored guardian health costs twelve of the original thirty-six repair units; the remainder repairs equipment");
            });
            scene.later(280, () -> {
                helper.assertTrue(scene.guardians().isEmpty() && PowerRuntime.activeCount(player) == 0
                                && scene.iron() == 0 && sword.getDamageValue() == (learned ? 76 : 64),
                        "Both finite sources expire without material refunds, spare repairs or replacement bodies");
                scene.finish();
            });
        });
    }

    @GameTest(template = "formation_arena", batch = "monarch_void_paid_route", timeoutTicks = 760)
    public static void voidRoutesTravelAfterRealCooldownAndPreserveBlockedForeignAndFutureSaves(GameTestHelper helper) {
        var scene = new Scene(helper, "dimensional_manipulation", MonarchTechniques.VOID_ROUTE);
        scene.guard(() -> {
            scene.setup();
            var player = scene.fixture.player;
            var destination = player.position();
            scene.paid(MonarchTechniques.VOID_ROUTE);
            var recorded = player.getData(PowerProfiles.MONARCH_ROUTES).copy();
            var state = MonarchRouteState.decode(recorded);
            helper.assertTrue(state.owner().equals(player.getUUID()) && state.waypoints().size() == 1
                            && Math.abs(state.waypoints().getFirst().x() - destination.x) < .001,
                    "The real paid placement writes one owned visited location into the persisted attachment");
            helper.assertTrue(MonarchRouteState.decode(state.encode()).equals(state),
                    "The saved route survives its actual strict serializer round trip");
            var departure = scene.place(12, 3);
            scene.denied(MonarchTechniques.VOID_ROUTE); // Its original native clock is still active.
            helper.assertTrue(player.position().distanceToSqr(departure) < .001
                            && recorded.equals(player.getData(PowerProfiles.MONARCH_ROUTES)),
                    "Cooldown denial does not move the player or replace the stored endpoint");
            scene.later(300, () -> {
                helper.assertTrue(!AbilityCooldowns.isOnCooldown(player, "huntersgates", MonarchTechniques.VOID_ROUTE),
                        "The original route cooldown elapses through actual server ticks without a test reset");
                scene.paid(MonarchTechniques.VOID_ROUTE);
                scene.fixture.acknowledgeNativeTeleports();
                helper.assertTrue(player.position().distanceToSqr(destination) < .01
                                && recorded.equals(player.getData(PowerProfiles.MONARCH_ROUTES)),
                        "The second actual paid cast travels to the owned endpoint without modifying saved routes");
                scene.place(12, 3);
            });
            scene.later(610, () -> {
                helper.assertTrue(!AbilityCooldowns.isOnCooldown(player, "huntersgates", MonarchTechniques.VOID_ROUTE),
                        "Negative destination probes begin only after the second real cooldown expires");
                var feet = BlockPos.containing(destination);
                var originalBlock = helper.getLevel().getBlockState(feet);
                helper.getLevel().setBlockAndUpdate(feet, Blocks.STONE.defaultBlockState());
                scene.denied(MonarchTechniques.VOID_ROUTE);
                helper.getLevel().setBlockAndUpdate(feet, originalBlock);
                helper.assertTrue(recorded.equals(player.getData(PowerProfiles.MONARCH_ROUTES)),
                        "A blocked stored endpoint remains saved exactly and causes no charge");
                var occupied = EntityType.ARMOR_STAND.create(helper.getLevel());
                occupied.setPos(destination); occupied.setNoGravity(true); helper.getLevel().addFreshEntity(occupied);
                try { scene.denied(MonarchTechniques.VOID_ROUTE); } finally { occupied.discard(); }
                var foreign = new MonarchRouteState(UUID.randomUUID(), 0, state.revision(), state.waypoints()).encode();
                player.setData(PowerProfiles.MONARCH_ROUTES, foreign.copy());
                scene.denied(MonarchTechniques.VOID_ROUTE);
                helper.assertTrue(foreign.equals(player.getData(PowerProfiles.MONARCH_ROUTES)) && !VoidRoutes.select(player, 1),
                        "A foreign owner's saved locations are neither usable nor rewritten by selection");
                var future = recorded.copy(); future.putInt("schema", 999);
                player.setData(PowerProfiles.MONARCH_ROUTES, future.copy());
                scene.denied(MonarchTechniques.VOID_ROUTE);
                helper.assertTrue(future.equals(player.getData(PowerProfiles.MONARCH_ROUTES)) && !VoidRoutes.select(player, 1),
                        "An unreadable future save is preserved and never normalized into an empty usable route list");
                player.setData(PowerProfiles.MONARCH_ROUTES, recorded.copy());
                scene.fixture.state().JOB = 0; scene.fixture.state().vesselIdentity = ""; scene.fixture.state().vesselType = "";
                scene.denied(MonarchTechniques.VOID_ROUTE);
                helper.assertTrue(recorded.equals(player.getData(PowerProfiles.MONARCH_ROUTES)),
                        "Losing the native Void identity denies travel without deleting owned history");
                scene.finish();
            });
        });
    }

    @GameTest(template = "formation_arena", batch = "monarch_void_cross_dimension", timeoutTicks = 430)
    public static void ownedCrossDimensionRouteRequiresLearnedFoldAndUsesTheOriginalNativePayment(GameTestHelper helper) {
        var scene = new Scene(helper, "dimensional_manipulation", MonarchTechniques.VOID_ROUTE);
        scene.guard(() -> {
            scene.setup();
            var player = scene.fixture.player;
            var source = helper.getLevel();
            var destination = source.getServer().getLevel(Level.NETHER);
            helper.assertTrue(destination != null && destination != source, "The pinned native server exposes its actual secondary dimension");
            var departure = player.position();
            var feet = new BlockPos(player.blockPosition().getX() + 2048, 82, player.blockPosition().getZ() + 2048);
            var at = new Vec3(feet.getX() + .5, feet.getY(), feet.getZ() + .5);
            var chunk = new ChunkPos(feet);
            boolean alreadyForced = destination.getForcedChunks().contains(chunk.toLong());
            var blocks = new LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
            scene.extraCleanup.add(() -> {
                blocks.forEach((position, state) -> destination.setBlockAndUpdate(position, state));
                if (!alreadyForced) destination.setChunkForced(chunk.x, chunk.z, false);
            });
            // Explicit disposable destination setup loads the visited room. Production route checks never load it.
            destination.getChunk(chunk.x, chunk.z);
            if (!alreadyForced) destination.setChunkForced(chunk.x, chunk.z, true);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = -1; y <= 2; y++) {
                var position = feet.offset(x, y, z);
                blocks.put(position, destination.getBlockState(position));
                destination.setBlockAndUpdate(position, (y == -1 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
            }
            // These are explicit earned-state prerequisites, not a level-up or research playthrough.
            scene.fixture.state().Level = 150; scene.fixture.state().prevLevel = 150;
            player.teleportTo(destination, at.x, at.y, at.z, 0, 0);
            scene.fixture.acknowledgeNativeTeleports();
            scene.later(5, () -> {
                helper.assertTrue(player.serverLevel() == destination && player.position().distanceToSqr(at) < .01,
                        "The owner actually visits the destination before recording its paid route");
                scene.paid(MonarchTechniques.VOID_ROUTE);
                var record = player.getData(PowerProfiles.MONARCH_ROUTES).copy();
                helper.assertTrue(MonarchRouteState.decode(record).waypoints().getFirst().dimension().equals(destination.dimension().location().toString()),
                        "Paid placement saves the actual visited dimension");
                player.teleportTo(source, departure.x, departure.y, departure.z, 0, 0);
                scene.fixture.acknowledgeNativeTeleports();
                scene.later(305, () -> {
                    helper.assertTrue(!AbilityCooldowns.isOnCooldown(player, "huntersgates", MonarchTechniques.VOID_ROUTE),
                            "The actual first native cooldown elapses before the cross-dimension checks");
                    scene.denied(MonarchTechniques.VOID_ROUTE);
                    helper.assertTrue(player.serverLevel() == source && record.equals(player.getData(PowerProfiles.MONARCH_ROUTES)),
                            "Level 150 and an owned visited endpoint alone cannot replace learned Fold research");
                    var portfolio = PowerProgression.get(player).orElseThrow();
                    var progress = portfolio.families().get(scene.family);
                    var certificates = new HashSet<>(progress.completed()); certificates.add(MonarchResearch.VOID_FOLD);
                    var supplied = new FamilyProgress(progress.earned(), certificates, progress.evidence(), progress.legacyAbilities(), progress.lastOutcomeTick());
                    helper.assertTrue(PowerProgression.updatePlayer(player, portfolio.revision(), portfolio.progress(scene.family, supplied)),
                            "The effect fixture explicitly supplies the saved Fold certificate through its actual portfolio owner");
                    scene.paid(MonarchTechniques.VOID_ROUTE);
                    scene.fixture.acknowledgeNativeTeleports();
                    helper.assertTrue(player.serverLevel() == destination && player.position().distanceToSqr(at) < .01
                                    && record.equals(player.getData(PowerProfiles.MONARCH_ROUTES)),
                            "A real paid earned Fold crosses to its loaded safe owned endpoint and preserves the original routes");
                    scene.finish();
                });
            });
        });
    }

    private static final class Scene implements AutoCloseable {
        final GameTestHelper helper;
        final String family, qualificationAbility;
        final Set<ChunkPos> forced = new HashSet<>();
        final List<Runnable> extraCleanup = new ArrayList<>();
        TestHunters fixture;
        MonarchQualificationFixture.Scope qualification;
        PvpBatchFixture.Registration registration;
        boolean closed;
        Scene(GameTestHelper helper, String family, String ability) {
            this.helper = helper; this.family = family; qualificationAbility = ability;
        }
        void setup() {
            registration = PvpBatchFixture.observe(helper, false, this::close);
            fixture = TestHunters.awakened(helper);
            var player = fixture.player;
            helper.getLevel().addNewPlayer(player);
            for (int i = 0; i < 61; i++) player.tick();
            player.setNoGravity(true);
            fixture.state().Intelligence = 100;
            PowerProfiles.assignForTest(player, PowerFamily.fromId(family).orElseThrow());
            var before = PowerProgression.get(player).orElseThrow();
            var progress = before.families().get(family);
            var earned = before.progress(family, progress.preserveLegacy(PowerMastery.MASTER, progress.legacyAbilities()));
            helper.assertTrue(PowerProgression.updatePlayer(player, before.revision(), earned),
                    "The isolated fixture explicitly supplies earned mastery; it is not a natural progression playthrough");
            qualification = MonarchQualificationFixture.prepare(player, qualificationAbility);
            PowerProfiles.ensureAwakening(player);
            fixture.state().Mana = HunterMana.maximum(player); fixture.state().MP = fixture.state().Mana;
            place(3, 3);
            for (int x = 1; x <= 14; x++) for (int z = 1; z <= 8; z++)
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        Vec3 place(int x, int z) {
            var block = helper.absolutePos(new BlockPos(x, 2, z));
            var chunk = new ChunkPos(block);
            if (!helper.getLevel().getForcedChunks().contains(chunk.toLong())) {
                helper.getLevel().setChunkForced(chunk.x, chunk.z, true); forced.add(chunk);
            }
            var at = new Vec3(block.getX() + .5, block.getY(), block.getZ() + .5);
            fixture.player.setPos(at); fixture.player.setDeltaMovement(Vec3.ZERO);
            fixture.player.setYRot(0); fixture.player.setXRot(0);
            return at;
        }
        void paid(String ability) {
            var player = fixture.player;
            double before = HunterMana.current(player);
            var receipts = new ArrayList<NativeCastCommits.Receipt>();
            try (var observer = NativeCastCommits.observe(player, 1, receipts::add).orElseThrow()) {
                HunterAbilityRegistry.cast(player, PowerAbilities.byId(ability).name());
            }
            helper.assertTrue(HunterMana.current(player) < before
                            && AbilityCooldowns.isOnCooldown(player, "huntersgates", ability)
                            && receipts.size() == 1 && receipts.getFirst().abilityId().equals(ability)
                            && receipts.getFirst().paidAmount() > 0 && !receipts.getFirst().borrowed(),
                    "The real native registry commits one positive resource receipt and its original cooldown: " + ability);
        }
        void denied(String ability) {
            var player = fixture.player;
            double before = HunterMana.current(player);
            int clock = AbilityCooldowns.remainingTicks(player, "huntersgates", ability);
            var receipts = new ArrayList<NativeCastCommits.Receipt>();
            try (var observer = NativeCastCommits.observe(player, 1, receipts::add).orElseThrow()) {
                HunterAbilityRegistry.cast(player, PowerAbilities.byId(ability).name());
            }
            helper.assertTrue(HunterMana.current(player) == before && receipts.isEmpty()
                            && AbilityCooldowns.remainingTicks(player, "huntersgates", ability) == clock,
                    "Denied native execution spends no mana, writes no receipt and leaves the original clock unchanged: " + ability);
        }
        int iron() {
            int result = 0;
            for (int i = 0; i < fixture.player.getInventory().getContainerSize(); i++) {
                var stack = fixture.player.getInventory().getItem(i);
                if (stack.is(Items.IRON_INGOT)) result += stack.getCount();
            }
            return result;
        }
        List<IronGolem> guardians() {
            return helper.getLevel().getEntitiesOfClass(IronGolem.class, fixture.player.getBoundingBox().inflate(30),
                    body -> fixture.player.getUUID().toString().equals(body.getPersistentData().getString("huntersgates_summoner")));
        }
        void later(int delay, Runnable work) { helper.runAfterDelay(delay, () -> { if (!closed) guard(work); }); }
        void guard(Runnable work) { try { work.run(); } catch (RuntimeException | Error failure) { close(); throw failure; } }
        void finish() { close(); helper.succeed(); }
        @Override public void close() {
            if (closed) return;
            closed = true;
            try {
                PvpBatchFixture.cleanupAll(() -> { if (qualification != null) qualification.close(); },
                        () -> { if (fixture != null) fixture.close(); });
            } finally {
                for (var chunk : forced) helper.getLevel().setChunkForced(chunk.x, chunk.z, false);
                try { PvpBatchFixture.cleanupAll(extraCleanup.toArray(Runnable[]::new)); }
                finally { if (registration != null) registration.close(); }
            }
        }
    }
}
