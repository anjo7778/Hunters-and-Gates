package com.huntersandgates.test;

import com.huntersandgates.integration.hunterlife.HunterLifeAvailability;
import com.huntersandgates.integration.hunterlife.HunterLifeDutyBridge;
import com.huntersandgates.integration.hunterlife.HunterLifePins;
import com.huntersandgates.integration.hunterlife.HunterLifeMemoryAccess;
import com.huntersandgates.integration.revive.McaCrimeReviveBridge;
import com.huntersandgates.phone.PhoneItems;
import com.huntersandgates.phone.SmartphoneItem;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.mojang.serialization.Codec;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/**
 * Native action and lifecycle tests, registered in both optional and absent profiles.
 * Positive relationship cases explicitly start with a prepared existing relationship;
 * they do not claim a survival-earned friendship. Damage, gift consumption, orders,
 * contracts, downing, rescue and terminal death use the original owners and real ticks.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class HunterLifeGameplayGameTests {
    private HunterLifeGameplayGameTests() {}

    @GameTest(template = "empty", batch = "hunterlife_pins", timeoutTicks = 80)
    public static void reviewedHunterLifeGateRejectsChangedBytesAndAbsentProvider(GameTestHelper h) throws Exception {
        h.assertTrue(!HunterLifePins.reviewed("unknown", "", null), "Unknown integration is unavailable");
        for (String id : HunterLifePins.IDS) {
            if (!ModList.get().isLoaded(id)) {
                h.assertTrue(!HunterLifePins.reviewed(id, "", null), "Absent provider cannot enable a transformation");
                continue;
            }
            String version = ModList.get().getModContainerById(id).orElseThrow().getModInfo().getVersion().toString();
            var original = ModList.get().getModFileById(id).getFile().getFilePath();
            h.assertTrue(HunterLifePins.reviewed(id, version, original), "Loaded provider matches exact reviewed bytes");
            h.assertTrue(!HunterLifePins.reviewed(id, "unreviewed", original), "Different metadata remains unsupported");
            var directory = Files.createTempDirectory("hg-hunterlife-pin-");
            var changed = directory.resolve(original.getFileName());
            try {
                byte[] bytes = Files.readAllBytes(original);
                bytes[bytes.length - 1] ^= 1;
                Files.write(changed, bytes);
                h.assertTrue(!HunterLifePins.reviewed(id, version, changed),
                        "Same name, length and version with changed bytes cannot enable the optional hooks");
            } finally {
                Files.deleteIfExists(changed);
                Files.deleteIfExists(directory);
            }
        }
        h.assertTrue(HunterLifeAvailability.supported() == ModList.get().isLoaded("hunterbond"),
                "Only the exact optional HunterLife profile reports the bridge available");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "hunterlife_phone", timeoutTicks = 100)
    public static void boundPhoneKeepsNativeDeviceAndFreshRelationshipLocks(GameTestHelper h) throws Exception {
        if (absent(h)) return;
        try (var f = new Fixture(h); var foreign = TestHunters.unawakened(h)) {
            h.assertTrue(!f.hasPhone(), "An empty survival inventory has no native phone");
            ItemStack phone = new ItemStack(PhoneItems.SMARTPHONE.get());
            f.player().setItemSlot(EquipmentSlot.MAINHAND, phone);
            h.assertTrue(!f.hasPhone(), "An unbound HG device supplies no HunterLife hardware credential");
            phone.getItem().use(f.player().level(), f.player(), InteractionHand.MAIN_HAND);
            h.assertTrue(SmartphoneItem.ownedBy(phone, f.player()) && f.hasPhone(),
                    "Actual held-item use binds the HG handset and the native device query accepts its owner");
            foreign.player.setItemSlot(EquipmentSlot.MAINHAND, phone.copy());
            h.assertTrue(!nativeHasPhone(foreign.player), "A copied foreign device grants no native phone access");

            f.action("contact", "");
            f.action("party", "");
            h.assertTrue(!f.contact() && field(f.data(), "party") == null,
                    "Fresh native affinity still blocks contact registration and companion recruitment");
            f.player().setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.APPLE, 2));
            f.action("gift", "");
            h.assertTrue(f.player().getMainHandItem().getCount() == 2,
                    "A locked gift consumes no item and the hardware bridge grants no relationship unlock");

            f.preexistingRelationship();
            f.player().setItemSlot(EquipmentSlot.MAINHAND, phone);
            f.action("contact", "");
            h.assertTrue(f.contact(), "Native contact action accepts the prepared eligible relationship and bound HG device");
            f.actor.drainOutboundPackets();
            call("com.hunterbond.HelpManager", "sendList", new Class<?>[]{ServerPlayer.class}, f.player());
            Object payload = f.actor.drainOutboundPackets().stream()
                    .filter(p -> p instanceof ClientboundCustomPayloadPacket)
                    .map(p -> ((ClientboundCustomPayloadPacket) p).payload())
                    .filter(p -> p.getClass().getName().equals("com.hunterbond.net.HelpListPayload"))
                    .findFirst().orElseThrow(() -> new AssertionError("Native contact list payload was not sent"));
            var entries = (List<?>) payload.getClass().getMethod("entries").invoke(payload);
            h.assertTrue(entries.size() == 1, "The original native payload contains exactly this fixture's registered contact");
            f.player().getInventory().clearContent();
            Object nativePhone = ((Supplier<?>) Class.forName("com.hunterbond.ModItems").getField("SMARTPHONE").get(null)).get();
            f.player().setItemSlot(EquipmentSlot.MAINHAND, new ItemStack((net.minecraft.world.item.Item) nativePhone));
            h.assertTrue(f.hasPhone(), "HunterLife's own ordinary phone remains accepted without HG binding");
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "hunterlife_contract", timeoutTicks = 100)
    public static void nativeGiftAndCompanionActionsRespectActualFundedSecurityContract(GameTestHelper h) throws Exception {
        if (absent(h)) return;
        try (var f = new Fixture(h)) {
            f.preexistingRelationship();
            f.player().setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.APPLE, 3));
            f.action("gift", "");
            h.assertTrue(f.player().getMainHandItem().getCount() == 2, "Native gift consumes exactly one actual survival item");
            int affinity = (Integer) field(f.bond(), "affinity");
            f.action("gift", "");
            h.assertTrue(f.player().getMainHandItem().getCount() == 2 && (Integer) field(f.bond(), "affinity") == affinity,
                    "Immediate replay obeys native gift cooldown and cannot consume or reward twice");
            f.action("order", "follow");
            h.assertTrue(field(f.data(), "order").equals("follow") && f.player().getUUID().equals(field(f.data(), "owner")),
                    "An available hunter accepts the native eligible companion order");
            f.action("party", "");
            h.assertTrue(field(f.data(), "party") != null && f.player().getUUID().equals(field(f.data(), "recruiter")),
                    "The original party action recruits the eligible hunter");
            f.action("close", "");
            Object goal = Class.forName("com.hunterbond.ai.HunterOrderGoal").getConstructor(Mob.class).newInstance(f.body);
            h.assertTrue((Boolean) fieldMethod(goal, "canUse"), "The actual native follow goal is eligible before paid duty");
            f.action("hb309_retreat", "");
            var target = EntityType.HUSK.create(h.getLevel());
            h.assertTrue(target != null, "The native squad control creates a real hostile target entity");
            target.setNoAi(true);
            target.setPos(f.player().position().add(2, 0, 0));
            h.assertTrue(h.getLevel().addFreshEntity(target), "The native squad control admits its real nearby target entity");
            f.cleanup.add(target::discard);
            f.body.setTarget(target);
            h.assertTrue(f.body.getTarget() == target,
                    "The original Society threat rules admit the real hostile target before the available squad tick");
            call("com.hunterbond.HunterBondSquad309", "tick", new Class<?>[]{Object.class, Object.class}, f.body, f.data());
            h.assertTrue(field(f.data(), "order").equals("retreat") && f.body.getTarget() == null,
                    "Before duty, the real native squad tick executes its retreat target-release behavior");
            f.actor.state().golds = 10_000;
            long funded = PlayerGuildFunds.balance(f.player());
            var hired = CommerceService.hireSecurity(f.player(), f.society, f.services.commerce(), f.profile.hunterId, 1);
            h.assertTrue(hired.ok() && PlayerGuildFunds.balance(f.player()) < funded && HunterLifeDutyBridge.committed(f.body),
                    "The actual security service spends a disclosed fixture wallet and owns the hunter's duty");
            var contract = f.services.commerce().contracts().stream().filter(c -> c.id.equals(hired.id())).findFirst().orElseThrow();
            long escrow = contract.escrow;
            long wallet = PlayerGuildFunds.balance(f.player());
            Vec3 position = f.body.position();
            f.body.setTarget(target);
            h.assertTrue(f.body.getTarget() == target,
                    "The original Society threat rules admit the same hostile target before the funded squad tick");
            h.assertTrue(!(Boolean) fieldMethod(goal, "canUse") && !(Boolean) fieldMethod(goal, "canContinueToUse"),
                    "The same original native goal cannot start or continue over a funded security assignment");
            call("com.hunterbond.HunterBondSquad309", "tick", new Class<?>[]{Object.class, Object.class}, f.body, f.data());
            h.assertTrue(f.body.getTarget() == target, "While duty owns the hunter, the actual native squad tick cannot clear its combat target");
            f.body.setTarget(null);
            f.action("order", "follow");
            f.action("hb309_guard", "");
            boolean teleported = (Boolean) call("com.hunterbond.HunterBondSafety309", "safeTeleport",
                    new Class<?>[]{Mob.class, ServerPlayer.class}, f.body, f.player());
            h.assertTrue(!teleported && f.body.position().equals(position) && field(f.data(), "order").equals("retreat"),
                    "Native companion order, squad movement and arrival cannot take a working guard away");
            h.assertTrue(contract.status == CommerceState.ContractStatus.ACTIVE && contract.escrow == escrow
                            && PlayerGuildFunds.balance(f.player()) == wallet,
                    "A denied companion request does not cancel, pay or refund the existing contract");
            f.action("party", "");
            h.assertTrue(field(f.data(), "party") == null && field(f.data(), "recruiter") == null,
                    "Voluntary companion dismissal remains possible while the security owner retains duty");
            h.assertTrue(CommerceService.cancelContract(f.player(), f.society, f.services.commerce(), hired.id()).ok(),
                    "Only the actual contract service ends the existing security duty");
            f.action("order", "follow");
            f.action("close", "");
            h.assertTrue(field(f.data(), "order").equals("follow") && !HunterLifeDutyBridge.committed(f.body),
                    "Native companion commands resume after the original duty owner releases the hunter");
            h.assertTrue((Boolean) fieldMethod(goal, "canUse"), "The original native goal becomes eligible again after duty release");
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "hunterlife_memory", timeoutTicks = 100)
    public static void nativeDematerializationAndEntitySaveKeepOneCompleteCompanionState(GameTestHelper h) throws Exception {
        if (absent(h)) return;
        try (var f = new Fixture(h)) {
            f.preexistingRelationship();
            f.action("order", "stay");
            f.action("party", "");
            ItemStack original = new ItemStack(Items.GOLDEN_APPLE, 3);
            original.set(DataComponents.CUSTOM_NAME, Component.literal("Original companion supplies"));
            f.player().setItemSlot(EquipmentSlot.MAINHAND, original.copy());
            f.action("equip", "");
            h.assertTrue(f.player().getMainHandItem().isEmpty() && f.supplyCount() == 3,
                    "The native equipment action transfers the three original component-bearing supplies once");
            Tag expected = f.serializedData();
            HunterEntity first = f.body;
            h.assertTrue(HunterPresenceManager.clearProfile(f.player().server, f.profile) && first.isRemoved(),
                    "The actual Society owner discards its original physical body");
            Object memory = f.memory();
            CompoundTag persisted = (CompoundTag) memory.getClass().getMethod("save", CompoundTag.class, HolderLookup.Provider.class)
                    .invoke(memory, new CompoundTag(), f.player().registryAccess());
            Object loaded = call("com.hunterbond.HunterMemory", "load",
                    new Class<?>[]{CompoundTag.class, HolderLookup.Provider.class}, persisted.copy(), f.player().registryAccess());
            Object recalled = loaded.getClass().getMethod("recall", MinecraftServer.class, UUID.class)
                    .invoke(loaded, f.player().server, f.profile.hunterId);
            h.assertTrue(expected.equals(f.serialize(recalled)), "The actual native saved-data codec contains the full latest companion state");
            f.materialize();
            h.assertTrue(!f.body.getUUID().equals(first.getUUID()) && expected.equals(f.serializedData()) && f.supplyCount() == 3,
                    "Canonical reconstruction restores orders, party, bonds and original supplies before native join restoration");
            h.assertTrue(f.canonicalBodyCount() == 1 && f.player().getMainHandItem().isEmpty(),
                    "Reconstruction leaves one physical item custodian and does not repay the player's transferred supplies");

            CompoundTag entityNbt = new CompoundTag();
            h.assertTrue(f.body.save(entityNbt), "The real physical entity serializes its native attachment");
            UUID sameBody = f.body.getUUID();
            f.body.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            Entity restored = EntityType.loadEntityRecursive(entityNbt, h.getLevel(), e -> e);
            h.assertTrue(restored instanceof HunterEntity && restored.getUUID().equals(sameBody),
                    "Ordinary unload reconstruction uses the entity's own NBT and identity");
            f.body = (HunterEntity) restored;
            h.assertTrue(h.getLevel().addFreshEntity(f.body), "The serialized original body rejoins the level once");
            h.assertTrue(expected.equals(f.serializedData()) && f.supplyCount() == 3 && f.canonicalBodyCount() == 1,
                    "Native entity-NBT load retains its attachment without a second memory grant");
            HunterPresenceManager.syncIdentity(f.profile, f.body, h.getLevel().getGameTime());
            h.assertTrue(expected.equals(f.serializedData()) && f.supplyCount() == 3,
                    "Repeated native identity synchronization does not replace or add to existing entity state");
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "hunterlife_player_default", timeoutTicks = 100)
    public static void ordinarySingleplayerDefaultKeepsActualTerminalPlayerDeath(GameTestHelper h) throws Exception {
        if (absent(h)) return;
        Fixture f = new Fixture(h);
        try {
            f.cleanup.add(new ReviveConfig(false));
            h.assertTrue(!f.player().server.isPublished(), "The native GameTest server models the unpublished singleplayer gate");
            f.afterRegisteredTicks(65, () -> {
                f.actor.acknowledgeNativeTeleports();
                boolean hurt = f.player().hurt(f.player().damageSources().generic(), 100_000.0F);
                h.assertTrue(hurt && !f.player().isAlive() && f.playerDeaths == 1,
                        "Actual lethal damage is terminal with the donor's default singleplayer revival setting");
                h.assertTrue(!McaCrimeReviveBridge.readExistingDowned(f.player()).orElse(false),
                        "The optional crime adapter does not invent a downed state after a default terminal death");
                return () -> true;
            });
        } catch (Throwable error) {
            f.close();
            throw error;
        }
    }

    @GameTest(template = "empty", batch = "hunterlife_player_rescue", timeoutTicks = 260)
    public static void actualLethalPlayerDamageIsRescuedByNativeCompanionTicks(GameTestHelper h) throws Exception {
        if (absent(h)) return;
        Fixture f = new Fixture(h);
        try {
            f.cleanup.add(new ReviveConfig(true));
            f.preexistingRelationship();
            f.action("order", "follow");
            f.body.setPos(f.player().position().add(1.5, 0, 0));
            f.action("close", "");
            f.afterRegisteredTicks(65, () -> {
                f.actor.acknowledgeNativeTeleports();
                h.assertTrue(f.player().isAlive() && !nativeBleeding(f.player()) && !f.player().isInWall(),
                        "The actual player begins the lethal control alive and outside collision: " + f.playerContext());
                h.assertTrue(f.player().hurt(f.player().damageSources().generic(), 100_000.0F), "The real survival player receives lethal damage");
                h.assertTrue(f.player().isAlive() && nativeBleeding(f.player()) && f.playerDeaths == 0,
                        "PlayerRevive cancels terminal death and owns the actual bleeding transition");
                h.assertTrue(McaCrimeReviveBridge.readExistingDowned(f.player()).orElseThrow(),
                        "The MCA Crime bridge reads the bleeding state produced by lethal damage");
                long started = h.getLevel().getGameTime();
                return () -> {
                    if (h.getLevel().getGameTime() - started < 115) return false;
                    h.assertTrue(f.player().isAlive() && !nativeBleeding(f.player()) && f.playerDeaths == 0,
                            "The native companion's uninterrupted rescue ticks call the original PlayerRevive revival owner: " + f.playerContext());
                    h.assertTrue(f.downedPlayerTicks > 0,
                            "The registered native connection drives real player ticks while PlayerRevive owns the bleeding state");
                    h.assertTrue(!McaCrimeReviveBridge.readExistingDowned(f.player()).orElseThrow(),
                            "Native revival clears optional crime downed detection without changing custody or progression");
                    h.assertTrue(f.actor.state().ranking.equals(f.rank) && f.actor.state().Level == f.hunterLevel,
                            "The bridge awards no hunter rank or progression during rescue");
                    return true;
                };
            });
        } catch (Throwable error) {
            f.close();
            throw error;
        }
    }

    @GameTest(template = "empty", batch = "hunterlife_custody", timeoutTicks = 260)
    public static void actualDownedPlayerRestraintKeepsNativeCustodyAcrossCompanionRevival(GameTestHelper h) throws Exception {
        if (absent(h)) return;
        Fixture f = new Fixture(h);
        try {
            // A disclosed donor configuration case makes downed health higher than the
            // crime low-health fallback. Only PlayerRevive itself sets the resulting health.
            f.cleanup.add(new ReviveConfig(true, (int) Math.ceil(f.player().getMaxHealth())));
            var captor = TestHunters.unawakened(h);
            f.cleanup.add(captor);
            captor.observeNativePresences();
            captor.player.setGameMode(GameType.SURVIVAL);
            Vec3 captorPosition = f.player().position().add(-1.5, 0, 0);
            captor.player.connection.teleport(captorPosition.x, captorPosition.y, captorPosition.z,
                    captor.player.getYRot(), captor.player.getXRot());
            captor.acknowledgeNativeTeleports();
            f.preexistingRelationship();
            f.action("order", "follow");
            f.body.setPos(f.player().position().add(1.5, 0, 0));
            f.action("close", "");
            ItemStack cuffs = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mcacrime:restraint_locked_cuffs")), 2);
            cuffs.set(DataComponents.CUSTOM_NAME, Component.literal("Original native restraint fixture"));
            h.assertTrue(!cuffs.isEmpty(), "The exact pinned native restraint item is registered");
            captor.player.setItemSlot(EquipmentSlot.MAINHAND, cuffs);
            Class<?> slotType = Class.forName("dev.otectus.mcacrime.restraint.RestraintSlot");
            Class<?> contextType = Class.forName("dev.otectus.mcacrime.restraint.AppliedRestraint$ApplicationContext");
            Object arms = enumValue(slotType, "ARMS"), unlawful = enumValue(contextType, "UNLAWFUL");
            f.afterRegisteredTicks(65, () -> {
            h.assertTrue(f.player().isAlive() && !nativeBleeding(f.player()) && !f.player().isInWall(),
                    "The actual subject begins the native custody control healthy and outside collision: " + f.playerContext());
            Object common = Class.forName("dev.otectus.mcacrime.McaCrimeConfig").getField("COMMON").get(null);
            Object gates = field(common, "vulnerabilityGates");
            List<?> originalGates = List.copyOf((List<?>) fieldMethod(gates, "get"));
            h.assertTrue(originalGates.isEmpty(), "The isolated native parity defaults impose no vulnerability requirement");
            Object parity = call("dev.otectus.mcacrime.restraint.RestraintService", "evaluate",
                    new Class<?>[]{ServerPlayer.class, LivingEntity.class, ItemStack.class, slotType}, captor.player, f.player(), cuffs, arms);
            h.assertTrue(parity.toString().equals("NONE"), "The unchanged native parity default accepts the healthy subject");
            // Disclosed native configuration case: this gate includes the donor's
            // downed reader. High downed health keeps its health fallback closed.
            Method setGates = gates.getClass().getMethod("set", Object.class);
            f.cleanup.add(() -> setGates.invoke(gates, originalGates));
            setGates.invoke(gates, List.of("low_health"));
            Object refused = call("dev.otectus.mcacrime.restraint.RestraintService", "evaluate",
                    new Class<?>[]{ServerPlayer.class, LivingEntity.class, ItemStack.class, slotType}, captor.player, f.player(), cuffs, arms);
            h.assertTrue(refused.toString().equals("NOT_VULNERABLE"),
                    "Healthy unrelated players cannot be restrained through the ordinary native gate: " + refused
                            + "; captor=" + captor.player.position() + "; subject=" + f.playerContext());
            f.actor.acknowledgeNativeTeleports();
            h.assertTrue(f.player().hurt(f.player().damageSources().generic(), 100_000.0F) && f.player().isAlive() && nativeBleeding(f.player()),
                    "Actual lethal damage enters PlayerRevive's configured high-health downed state");
            Object threshold = field(common, "lowHealthFraction");
            double fraction = ((Number) threshold.getClass().getMethod("get").invoke(threshold)).doubleValue();
            h.assertTrue(f.player().getHealth() > f.player().getMaxHealth() * fraction,
                    "Low health cannot mask a broken downed adapter in this native lethal-damage fixture");
            Class<?> worldDataType = Class.forName("dev.otectus.mcacrime.state.world.CrimeWorldData");
            Object crime = call(worldDataType.getName(), "get", new Class<?>[]{MinecraftServer.class}, f.player().server);
            Method custody = worldDataType.getMethod("getCustody", UUID.class);
            Method physical = worldDataType.getMethod("physicalRestraint", UUID.class);
            f.cleanup.add(() -> releaseCustody(f.player(), "ADMIN"));
            Object result = call("dev.otectus.mcacrime.restraint.RestraintService", "apply",
                    new Class<?>[]{ServerPlayer.class, LivingEntity.class, InteractionHand.class, slotType, contextType},
                    captor.player, f.player(), InteractionHand.MAIN_HAND, arms, unlawful);
            h.assertTrue((Boolean) fieldMethod(result, "applied") && cuffs.getCount() == 1,
                    "The unchanged native application consumer spends exactly one original restraint for the actual downed player");
            Object record = custody.invoke(crime, f.player().getUUID());
            h.assertTrue(record != null && physical.invoke(crime, f.player().getUUID()) != null,
                    "Only MCA Crime creates the actual physical restraint and linked custody record");
            Object custodyId = fieldMethod(record, "getCustodyId");
            Object owner = fieldMethod(record, "getOwner");
            Object replay = call("dev.otectus.mcacrime.restraint.RestraintService", "apply",
                    new Class<?>[]{ServerPlayer.class, LivingEntity.class, InteractionHand.class, slotType, contextType},
                    captor.player, f.player(), InteractionHand.MAIN_HAND, arms, unlawful);
            h.assertTrue(!(Boolean) fieldMethod(replay, "applied") && cuffs.getCount() == 1,
                    "Replaying the occupied-slot application cannot consume a second item or create a second custody");
            CompoundTag saved = (CompoundTag) worldDataType.getMethod("save", CompoundTag.class, HolderLookup.Provider.class)
                    .invoke(crime, new CompoundTag(), f.player().registryAccess());
            Object recovered = call(worldDataType.getName(), "load", new Class<?>[]{CompoundTag.class, HolderLookup.Provider.class},
                    saved, f.player().registryAccess());
            Object recoveredRecord = custody.invoke(recovered, f.player().getUUID());
            h.assertTrue(recoveredRecord != null && custodyId.equals(fieldMethod(recoveredRecord, "getCustodyId"))
                            && fieldMethod(physical.invoke(crime, f.player().getUUID()), "save")
                            .equals(fieldMethod(physical.invoke(recovered, f.player().getUUID()), "save")),
                    "Native CrimeWorldData serialization preserves the original custody identity and physical item snapshot");
            long started = h.getLevel().getGameTime();
            return () -> {
                captor.acknowledgeNativeKeepAlives();
                if (h.getLevel().getGameTime() - started < 115) return false;
                h.assertTrue(f.player().isAlive() && !nativeBleeding(f.player()) && f.playerDeaths == 0,
                        "The real companion rescue completes through PlayerRevive while the player is in native custody: " + f.playerContext());
                h.assertTrue(f.downedPlayerTicks > 0,
                        "Native player ticks continue during actual bleeding and custody before companion revival");
                Object after = custody.invoke(crime, f.player().getUUID());
                h.assertTrue(after != null && custodyId.equals(fieldMethod(after, "getCustodyId"))
                                && owner.equals(fieldMethod(after, "getOwner")) && physical.invoke(crime, f.player().getUUID()) != null,
                        "Revival does not release or replace MCA Crime's independent custody and restraint owner");
                releaseCustody(f.player(), "RESCUED");
                h.assertTrue(custody.invoke(crime, f.player().getUUID()) == null,
                        "Only the explicit native custody release ends the saved custody");
                Object state = physical.invoke(crime, f.player().getUUID());
                h.assertTrue(state == null || !(Boolean) fieldMethod(state, "restrained"),
                        "The native release removes the custody-linked physical restraint");
                int retained = captor.player.getInventory().countItem(cuffs.getItem());
                releaseCustody(f.player(), "RESCUED");
                h.assertTrue(captor.player.getInventory().countItem(cuffs.getItem()) == retained,
                        "Replaying native custody release cannot return a second restraint item");
                return true;
            };
            });
        } catch (Throwable error) {
            f.close();
            throw error;
        }
    }

    @GameTest(template = "empty", batch = "hunterlife_npc_rescue", timeoutTicks = 260)
    public static void actualNpcDowningHeldRescueAndDeathCannotReconstructStaleMemory(GameTestHelper h) throws Exception {
        if (absent(h)) return;
        Fixture f = new Fixture(h);
        try {
            f.preexistingRelationship();
            f.action("order", "stay");
            f.player().setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_APPLE, 2));
            f.action("equip", "");
            h.assertTrue(f.supplyCount() == 2 && f.player().getMainHandItem().isEmpty(), "Native action transfers the real fixture supplies");
            HunterPresenceManager.clearProfile(f.player().server, f.profile);
            f.materialize();
            h.assertTrue(f.memory().getClass().getMethod("recall", MinecraftServer.class, UUID.class)
                    .invoke(f.memory(), f.player().server, f.profile.hunterId) != null, "An older native memory snapshot exists before the death control");
            f.player().setPos(f.body.position().add(1.7, 0, 0));
            f.aimAtDowned();
            f.body.hurt(f.body.damageSources().generic(), 100_000.0F);
            h.assertTrue(f.body.isAlive() && f.downed() && f.npcDeaths == 0,
                    "Actual lethal NPC damage enters native HunterLife downing without a terminal Society death");
            long started = h.getLevel().getGameTime();
            long[] rescuedAt = {-1};
            boolean[] rebuiltDowned = {false};
            f.everyTick(() -> {
                long elapsed = h.getLevel().getGameTime() - started;
                if (f.downed()) {
                    f.aimAtDowned();
                    if (elapsed % 4 == 0) f.holdRescue();
                    if (elapsed >= 40 && !rebuiltDowned[0]) {
                        rebuiltDowned[0] = true;
                        f.reconstructDownedWithFailureControls();
                    }
                    h.assertTrue(elapsed < 180, "The genuine native held-rescue requests complete within their bounded tick window");
                    return false;
                }
                h.assertTrue(elapsed >= 95 && f.body.isAlive() && f.body.getHealth() > 1 && f.npcDeaths == 0,
                        "Native held requests and actual entity ticks complete rescue rather than a test recovery setter");
                if (rescuedAt[0] < 0) {
                    h.assertTrue(rebuiltDowned[0], "The actual rescue continued across the canonical downed reconstruction");
                    rescuedAt[0] = h.getLevel().getGameTime();
                    UUID original = f.body.getUUID();
                    long cooldown = f.body.getPersistentData().getLong("hunterbond_downed293_cooldown");
                    float health = f.body.getHealth();
                    h.assertTrue(cooldown > rescuedAt[0], "Native rescue establishes its original absolute terminal-death cooldown");
                    HunterPresenceManager.clearProfile(f.player().server, f.profile);
                    f.materialize();
                    h.assertTrue(f.body.getUUID().equals(original) && !f.downed()
                                    && f.body.getHealth() == health && f.body.getPersistentData().getLong("hunterbond_downed293_cooldown") == cooldown,
                            "Canonical reconstruction within cooldown preserves identity, health and the unchanged native deadline");
                    h.assertTrue(!f.memorySnapshot().contains("huntersgates_rescue_handoff"),
                            "Only successful native admission consumes the cooldown handoff");
                }
                if (h.getLevel().getGameTime() - rescuedAt[0] < 25) return false;
                f.body.hurt(f.body.damageSources().generic(), 100_000.0F);
                h.assertTrue(!f.body.isAlive() && f.npcDeaths == 1 && f.profile.status == HunterLifeStatus.DEAD,
                        "A second lethal hit during native rescue cooldown is terminal and the original Society owner marks the profile dead");
                var result = HunterPresenceManager.materializeNearPlayer(f.player(), f.profile);
                h.assertTrue(!result.success() && f.canonicalLivingBodyCount() == 0,
                        "The original native lifecycle refuses to rebuild a dead profile despite its stale saved companion memory");
                h.assertTrue(f.player().getMainHandItem().isEmpty(), "Terminal death does not repay the earlier companion supply transfer");
                return true;
            });
        } catch (Throwable error) {
            f.close();
            throw error;
        }
    }

    private static boolean absent(GameTestHelper h) {
        if (ModList.get().isLoaded("hunterbond")) {
            h.assertTrue(HunterLifeAvailability.supported(), "The loaded optional integration must match both exact reviewed archives");
            return false;
        }
        h.assertTrue(!HunterLifeAvailability.supported(), "The same registered test preserves optional absence without native class linkage");
        h.succeed();
        return true;
    }

    private static Object call(String owner, String name, Class<?>[] parameters, Object... arguments) throws Exception {
        return Class.forName(owner).getMethod(name, parameters).invoke(null, arguments);
    }
    private static Object field(Object owner, String name) throws Exception { return owner.getClass().getField(name).get(owner); }
    private static boolean nativeHasPhone(ServerPlayer player) throws Exception {
        return (Boolean) call("com.hunterbond.HelpManager", "hasDevice", new Class<?>[]{ServerPlayer.class}, player);
    }
    private static boolean nativeBleeding(Player player) throws Exception {
        return (Boolean) call("team.creative.playerrevive.server.PlayerReviveServer", "isBleeding", new Class<?>[]{Player.class}, player);
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object enumValue(Class<?> type, String value) { return Enum.valueOf((Class) type, value); }
    private static void releaseCustody(ServerPlayer player, String reason) throws Exception {
        Class<?> reasonType = Class.forName("dev.otectus.mcacrime.captivity.CustodyReleaseReason");
        call("dev.otectus.mcacrime.captivity.CustodyService", "release",
                new Class<?>[]{MinecraftServer.class, UUID.class, reasonType}, player.server, player.getUUID(), enumValue(reasonType, reason));
    }
    @FunctionalInterface private interface Check { boolean run() throws Exception; }
    @FunctionalInterface private interface Begin { Check begin() throws Exception; }

    /** A scoped test override for the donor's documented singleplayer revive option only. */
    private static final class ReviveConfig implements AutoCloseable {
        final Object config;
        final boolean original;
        final Object bleeding;
        final int originalHealth;
        ReviveConfig(boolean enabled) throws Exception { this(enabled, null); }
        ReviveConfig(boolean enabled, Integer health) throws Exception {
            config = Class.forName("team.creative.playerrevive.PlayerRevive").getField("CONFIG").get(null);
            original = (Boolean) field(config, "bleedInSingleplayer");
            bleeding = field(config, "bleeding");
            originalHealth = (Integer) field(bleeding, "bleedingHealth");
            config.getClass().getField("bleedInSingleplayer").setBoolean(config, enabled);
            if (health != null) bleeding.getClass().getField("bleedingHealth").setInt(bleeding, health);
        }
        public void close() throws Exception {
            try { config.getClass().getField("bleedInSingleplayer").setBoolean(config, original); }
            finally { bleeding.getClass().getField("bleedingHealth").setInt(bleeding, originalHealth); }
        }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;
        final TestHunters actor;
        final HunterSocietySavedData society;
        final SocietyServicesCarrier carrier;
        final SocietyServicesState previous, services = new SocietyServicesState();
        final Tag quarantine;
        final SocietyHunterProfile profile;
        final AttachmentType<Object> type;
        final List<AutoCloseable> cleanup = new ArrayList<>();
        final Map<BlockPos, BlockState> floor = new LinkedHashMap<>();
        final Consumer<LivingDeathEvent> deaths;
        final Consumer<PlayerTickEvent.Pre> playerTickObserver;
        final Consumer<LivingIncomingDamageEvent> playerDamageObserver;
        final List<String> playerDamage = new ArrayList<>();
        final String rank;
        final double hunterLevel;
        HunterEntity body;
        int playerDeaths, npcDeaths, downedPlayerTicks;
        boolean closed;

        @SuppressWarnings("unchecked")
        Fixture(GameTestHelper h) throws Exception {
            this.h = h;
            actor = TestHunters.unawakened(h);
            society = SocietyServices.nativeData(h.getLevel().getServer());
            carrier = (SocietyServicesCarrier) (Object) society;
            previous = carrier.hg$getServices();
            quarantine = carrier.hg$getQuarantinedServices();
            carrier.hg$setServices(services);
            carrier.hg$setQuarantinedServices(null);
            type = (AttachmentType<Object>) ((Supplier<?>) Class.forName("com.hunterbond.ModAttachments").getField("HUNTER_DATA").get(null)).get();
            profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HunterLife lifecycle fixture", "E", "Fighter");
            profile.markIndependent();
            society.putHunterProfile(profile);
            deaths = event -> {
                if (event.getEntity() == player()) playerDeaths++;
                if (event.getEntity() == body) npcDeaths++;
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, deaths);
            playerTickObserver = event -> {
                if (event.getEntity() == player() && McaCrimeReviveBridge.readExistingDowned(player()).orElse(false))
                    downedPlayerTicks++;
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerTickEvent.Pre.class, playerTickObserver);
            playerDamageObserver = event -> {
                if (event.getEntity() == player() && playerDamage.size() < 12)
                    playerDamage.add(event.getSource().getMsgId() + "@" + player().tickCount
                            + ":health=" + player().getHealth() + ",position=" + player().position()
                            + ",eye=" + player().getEyePosition() + ",inWall=" + player().isInWall()
                            + ",eyeBlock=" + player().level().getBlockState(BlockPos.containing(player().getEyePosition())));
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingIncomingDamageEvent.class, playerDamageObserver);
            h.testInfo.addListener(new GameTestListener() {
                public void testStructureLoaded(GameTestInfo info) {}
                public void testPassed(GameTestInfo info, GameTestRunner runner) { close(); }
                public void testFailed(GameTestInfo info, GameTestRunner runner) { close(); }
                public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close(); }
            });
            try {
                actor.observeNativePresences();
                var connection = player().connection.getConnection();
                h.assertTrue(connection.isConnected() && connection.getPacketListener() == player().connection
                                && connection.channel().pipeline().get("decoder") instanceof net.minecraft.network.PacketDecoder<?>,
                        "The original login configured the actual native game-protocol listener and inbound decoder");
                var connections = player().server.getConnection().getConnections();
                h.assertTrue(!connections.contains(connection), "Only this fixture registers its own native connection");
                // PlayerList registers the player in its level; the separate
                // server connection loop owns doTick and PlayerTickEvent.Pre.
                connections.add(connection);
                cleanup.add(() -> connections.remove(connection));
                player().setGameMode(GameType.SURVIVAL);
                // absolutePos measures from the structure block; the template's
                // floor starts at y=1, so a real standing player needs feet at y=2.
                Vec3 feet = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 2, 1)));
                player().connection.teleport(feet.x, feet.y, feet.z, player().getYRot(), player().getXRot());
                actor.acknowledgeNativeTeleports();
                rank = actor.state().ranking;
                hunterLevel = actor.state().Level;
                BlockPos center = player().blockPosition();
                for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
                    BlockPos pos = center.offset(x, -1, z);
                    floor.put(pos, h.getLevel().getBlockState(pos));
                    h.getLevel().setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                }
                h.assertTrue(h.getLevel().noCollision(player(), player().getBoundingBox()),
                        "The registered player stands above the original template floor with its entire native body clear");
                materialize();
                call("com.hunterbond.HunterService", "openMenu", new Class<?>[]{ServerPlayer.class, Entity.class}, player(), body);
                h.assertTrue((Boolean) fieldMethod(data(), "isInitialized"), "Native interaction initializes the genuine hunter's own companion attachment");
            } catch (Throwable error) {
                close();
                throw error;
            }
        }
        ServerPlayer player() { return actor.player; }
        String playerContext() {
            return "position=" + player().position() + ",health=" + player().getHealth()
                    + ",inWall=" + player().isInWall() + ",deaths=" + playerDeaths
                    + ",bleeding=" + McaCrimeReviveBridge.readExistingDowned(player())
                    + ",downedTicks=" + downedPlayerTicks + ",damage=" + playerDamage
                    + ",companion=" + (body == null ? "absent" : body.position() + "/alive=" + body.isAlive()
                    + "/removed=" + body.isRemoved() + "/noAI=" + body.isNoAi());
        }
        Object data() { return body.getData(type); }
        Object bond() throws Exception { return data().getClass().getMethod("bond", UUID.class).invoke(data(), player().getUUID()); }
        void preexistingRelationship() throws Exception {
            // Explicit starting fixture: no claim that this affinity was earned in the test.
            bond().getClass().getField("affinity").setInt(bond(), 300);
        }
        void action(String action, String argument) throws Exception {
            Class<?> payload = Class.forName("com.hunterbond.net.HunterActionPayload");
            Object request = payload.getConstructor(int.class, String.class, String.class).newInstance(body.getId(), action, argument);
            call("com.hunterbond.HunterService", "handleAction", new Class<?>[]{ServerPlayer.class, payload}, player(), request);
        }
        void materialize() {
            var result = HunterPresenceManager.materializeNearPlayer(player(), profile);
            h.assertTrue(result.success(), "The original Society owner must materialize the disposable independent profile: " + result.message());
            body = (HunterEntity) h.getLevel().getEntity(profile.presenceEntityId);
            h.assertTrue(body != null && HunterPresenceManager.isManagedPresence(body), "The fixture body has native canonical identity");
            body.setNoAi(true);
            body.setTarget(null);
        }
        boolean contact() throws Exception { return (Boolean) call("com.hunterbond.HelpManager", "hasContact", new Class<?>[]{ServerPlayer.class, UUID.class}, player(), body.getUUID()); }
        boolean hasPhone() throws Exception { return nativeHasPhone(player()); }
        @SuppressWarnings("unchecked") int supplyCount() throws Exception { return ((List<ItemStack>) field(data(), "supplies")).stream().mapToInt(ItemStack::getCount).sum(); }
        Object memory() throws Exception { return call("com.hunterbond.HunterMemory", "get", new Class<?>[]{MinecraftServer.class}, player().server); }
        CompoundTag memorySnapshot() throws Exception { return (CompoundTag) ((HunterLifeMemoryAccess) memory()).hg$nativeSnapshots().get(profile.hunterId); }
        Object rescueLedger() throws Exception { return call("com.hunterbond.rescue.RescueLedger", "get", new Class<?>[]{MinecraftServer.class}, player().server); }
        void reconstructDownedWithFailureControls() throws Exception {
            UUID original = body.getUUID();
            long until = body.getPersistentData().getLong("hunterbond_downed293_until");
            int progress = body.getPersistentData().getInt("hb410.progress");
            float health = body.getHealth();
            boolean miracle = body.getPersistentData().getBoolean("hb410.miracle");
            h.assertTrue(progress > 0 && progress < 100, "Real held rescue has measurable unfinished progress before reconstruction");
            HunterPresenceManager.clearProfile(player().server, profile);
            h.assertTrue(body.isRemoved() && memorySnapshot().contains("huntersgates_rescue_handoff"),
                    "Only retirement of the live canonical body records its pending original rescue identity");
            CompoundTag pending = memorySnapshot().getCompound("huntersgates_rescue_handoff").copy();
            var blocker = EntityType.PIG.create(h.getLevel());
            h.assertTrue(blocker != null, "The UUID-conflict control has a real ordinary entity");
            blocker.setUUID(original);
            blocker.setPos(player().position().add(-3, 0, 0));
            try {
                h.assertTrue(h.getLevel().addFreshEntity(blocker), "A different actual entity occupies the pending UUID in the negative control");
                var refused = HunterPresenceManager.materializeNearPlayer(player(), profile);
                h.assertTrue(!refused.success() && h.getLevel().getEntity(original) == blocker && profile.presenceEntityId == null
                                && memorySnapshot().getCompound("huntersgates_rescue_handoff").equals(pending),
                        "UUID conflict rejects the entire native materialization and retains the pending original state for retry");
            } finally { blocker.discard(); }
            for (String missing : List.of("hb410.miracle", "hb410.x")) {
                CompoundTag invalid = pending.copy();
                invalid.getCompound("native").remove(missing);
                memorySnapshot().put("huntersgates_rescue_handoff", invalid);
                try {
                    h.assertTrue(!HunterPresenceManager.materializeNearPlayer(player(), profile).success()
                                    && h.getLevel().getEntity(original) == null && profile.presenceEntityId == null
                                    && memorySnapshot().getCompound("huntersgates_rescue_handoff").equals(invalid),
                            "An incomplete original downed snapshot rejects admission without defaulting a decision/position or consuming the pending state");
                } finally { memorySnapshot().put("huntersgates_rescue_handoff", pending.copy()); }
            }
            Consumer<EntityJoinLevelEvent> veto = event -> {
                if (event.getEntity() instanceof HunterEntity candidate && HunterPresenceManager.profileFor(society, candidate) == profile)
                    event.setCanceled(true);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, veto);
            try {
                h.assertTrue(!HunterPresenceManager.materializeNearPlayer(player(), profile).success()
                                && h.getLevel().getEntity(original) == null && profile.presenceEntityId == null
                                && memorySnapshot().getCompound("huntersgates_rescue_handoff").equals(pending),
                        "A real canceled addFreshEntity does not consume the original rescue handoff");
            } finally { NeoForge.EVENT_BUS.unregister(veto); }
            CompoundTag beforeAdmission = memorySnapshot().copy();
            HunterEntity[] altered = {null};
            boolean[] left = {false};
            Consumer<EntityJoinLevelEvent> alterAfterNativeRescueJoin = event -> {
                if (event.getEntity() instanceof HunterEntity candidate && HunterPresenceManager.profileFor(society, candidate) == profile) {
                    altered[0] = candidate;
                    candidate.getPersistentData().putInt("hb410.progress", progress + 1);
                }
            };
            Consumer<net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent> rejectedLeave = event -> {
                if (event.getEntity() == altered[0]) left[0] = true;
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, EntityJoinLevelEvent.class, alterAfterNativeRescueJoin);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false,
                    net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent.class, rejectedLeave);
            try {
                h.assertTrue(!HunterPresenceManager.materializeNearPlayer(player(), profile).success()
                                && altered[0] != null && altered[0].isRemoved() && left[0]
                                && h.getLevel().getEntity(original) == null && profile.presenceEntityId == null
                                && memorySnapshot().equals(beforeAdmission),
                        "Post-join rescue-state mismatch removes only its admitted candidate and retains the exact native memory snapshot through actual leave");
            } finally {
                NeoForge.EVENT_BUS.unregister(alterAfterNativeRescueJoin);
                NeoForge.EVENT_BUS.unregister(rejectedLeave);
                if (altered[0] != null && !altered[0].isRemoved()) altered[0].discard();
            }
            Object owner = memory();
            CompoundTag saved = (CompoundTag) owner.getClass().getMethod("save", CompoundTag.class, HolderLookup.Provider.class)
                    .invoke(owner, new CompoundTag(), player().registryAccess());
            Object reloaded = call("com.hunterbond.HunterMemory", "load", new Class<?>[]{CompoundTag.class, HolderLookup.Provider.class}, saved, player().registryAccess());
            CompoundTag loaded = (CompoundTag) ((HunterLifeMemoryAccess) reloaded).hg$nativeSnapshots().get(profile.hunterId);
            h.assertTrue(loaded.getCompound("huntersgates_rescue_handoff").equals(pending),
                    "Unconsumed rescue metadata survives HunterMemory's unchanged native save/load after failed admission");
            materialize();
            h.assertTrue(original.equals(body.getUUID()) && downed() && body.getHealth() == health
                            && body.getPersistentData().getLong("hunterbond_downed293_until") == until
                            && body.getPersistentData().getInt("hb410.progress") == progress
                            && body.getPersistentData().getBoolean("hb410.miracle") == miracle,
                    "Successful reconstruction retains the original UUID, health, absolute deadline, held progress and native miracle decision"
                            + "; expected uuid=" + original + ", downed=true, health=" + health + ", until=" + until
                            + ", progress=" + progress + ", miracle=" + miracle
                            + "; actual uuid=" + body.getUUID() + ", downed=" + downed() + ", health=" + body.getHealth()
                            + ", maximum=" + body.getMaxHealth() + ", until=" + body.getPersistentData().getLong("hunterbond_downed293_until")
                            + ", progress=" + body.getPersistentData().getInt("hb410.progress")
                            + ", miracle=" + body.getPersistentData().getBoolean("hb410.miracle"));
            CompoundTag fallen = (CompoundTag) field(rescueLedger(), "fallen");
            long matching = fallen.getAllKeys().stream().filter(id -> profile.hunterId.toString().equals(fallen.getCompound(id).getString("profile"))).count();
            h.assertTrue(matching == 1 && fallen.contains(original.toString())
                            && fallen.getCompound(original.toString()).getUUID("entity").equals(original)
                            && !memorySnapshot().contains("huntersgates_rescue_handoff"),
                    "Native join retains exactly one original rescue ledger row and successful admission consumes only the pending handoff");
        }
        @SuppressWarnings("unchecked") Tag serialize(Object nativeData) throws Exception {
            Codec<Object> codec = (Codec<Object>) Class.forName("com.hunterbond.HunterData").getField("CODEC").get(null);
            return codec.encodeStart(player().registryAccess().createSerializationContext(NbtOps.INSTANCE), nativeData).getOrThrow().copy();
        }
        Tag serializedData() throws Exception { return serialize(data()); }
        long canonicalBodyCount() { return h.getLevel().getEntitiesOfClass(HunterEntity.class, body.getBoundingBox().inflate(32), e -> HunterPresenceManager.profileFor(society, e) == profile).size(); }
        long canonicalLivingBodyCount() { return h.getLevel().getEntitiesOfClass(HunterEntity.class, body.getBoundingBox().inflate(32), e -> e.isAlive() && HunterPresenceManager.profileFor(society, e) == profile).size(); }
        boolean downed() throws Exception { return (Boolean) call("com.hunterbond.rescue.RescueSystem", "down", new Class<?>[]{Entity.class}, body); }
        void aimAtDowned() {
            Vec3 direction = body.position().add(0, .3, 0).subtract(player().getEyePosition());
            player().setYRot((float) Math.toDegrees(Math.atan2(-direction.x, direction.z)));
            player().setXRot((float) -Math.toDegrees(Math.atan2(direction.y, Math.sqrt(direction.x * direction.x + direction.z * direction.z))));
        }
        void holdRescue() throws Exception {
            Class<?> request = Class.forName("com.hunterbond.rescue.RescuePayloads$Help");
            call("com.hunterbond.rescue.RescueSystem", "hold", new Class<?>[]{ServerPlayer.class, request},
                    player(), request.getConstructor(UUID.class, boolean.class).newInstance(body.getUUID(), true));
        }
        void everyTick(Check action) {
            h.onEachTick(() -> {
                if (closed) return;
                try {
                    if (action.run()) { close(); h.succeed(); }
                } catch (Throwable error) {
                    try { close(); } catch (Throwable cleanupError) { error.addSuppressed(cleanupError); }
                    if (error instanceof RuntimeException runtime) throw runtime;
                    if (error instanceof Error fatal) throw fatal;
                    throw new IllegalStateException("Native HunterLife lifecycle failed", error);
                }
            });
        }
        void afterRegisteredTicks(int ticks, Begin begin) {
            int registeredAt = player().tickCount;
            Check[] running = {null};
            // One callback for the whole lifecycle; do not append callbacks while
            // GameTest is iterating them. Vanilla's original spawn grace expires
            // through the registered player's real ticks, never a field write.
            everyTick(() -> {
                actor.acknowledgeNativeKeepAlives();
                if (running[0] == null) {
                    if (player().tickCount - registeredAt < ticks) return false;
                    running[0] = begin.begin();
                }
                return running[0].run();
            });
        }
        public void close() {
            if (closed) return;
            closed = true;
            NeoForge.EVENT_BUS.unregister(deaths);
            NeoForge.EVENT_BUS.unregister(playerTickObserver);
            NeoForge.EVENT_BUS.unregister(playerDamageObserver);
            Throwable failure = null;
            for (int i = cleanup.size() - 1; i >= 0; i--) try { cleanup.get(i).close(); } catch (Throwable error) { failure = error; }
            try {
                if (body != null && !body.isRemoved()) body.discard();
                society.allHunterProfiles().removeIf(p -> p.hunterId.equals(profile.hunterId));
                actor.close();
            } finally {
                carrier.hg$setServices(previous);
                carrier.hg$setQuarantinedServices(quarantine);
                floor.forEach((position, state) -> h.getLevel().setBlock(position, state, 3));
                society.setDirty();
            }
            if (failure != null) throw new IllegalStateException("Failed to restore native test configuration", failure);
        }
    }
    private static Object fieldMethod(Object object, String method) throws Exception { return object.getClass().getMethod(method).invoke(object); }
}
