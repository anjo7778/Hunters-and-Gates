package com.huntersandgates.test;

import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.StringTag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Completed native retirement, initial funds and ordinary item ownership are controlled prerequisites.
 * Original nextSimulationCycle selects finite work days; this is no claim of elapsed calendar time.
 * All measured contracts, sales, payments, refunds and original file writes use their native owners.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRetiredManagementGameTests {
    private static final String BATCH = "huntersgates_retired_management";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 120)
    public static void retiredManagerEarnsActualProceedsAndReopenedOriginalContractRefundsWithoutReplay(GameTestHelper helper) throws Exception {
        try (var f = new NativeSocietyLifeGameTests.Fixture(helper); var customer = TestHunters.unawakened(helper)) {
            customer.observeNativePresences(); customer.player.setGameMode(GameType.SURVIVAL); customer.state().golds = 10_000;
            f.life.settings(false, false); var services = f.carrier.hg$getServices(); var state = services.commerce();
            var manager = manager(helper, f, "Retired account manager", LifeState.Career.RESEARCHER);
            Object growth = ((NativeGrowthCarrier) (Object) manager).hg$getGrowth();
            denied(helper, f, customer, state, manager, () -> CommerceService.hireManager(customer.player, f.data, state, manager.hunterId, 3).ok(),
                    "Retired account work starts disabled and takes no retainer");
            helper.assertTrue(f.life.retiredManagement(true), "Explicit adoption enables future retired account work");
            var quote = CommerceService.quoteManager(f.server, f.data, manager.hunterId, 3);
            helper.assertTrue(quote.available() && quote.fee() == 30 && quote.days() == 3, "The original salary-derived finite quote is retained");
            var hire = CommerceService.hireManager(customer.player, f.data, state, manager.hunterId, 3);
            helper.assertTrue(hire.ok() && PlayerGuildFunds.balance(customer.player) == 9_970, "The actual native wallet funds the original contract");
            var contract = contract(state, hire.id());
            helper.assertTrue(contract.escrow == 30 && contract.rate == 10 && contract.endsCycle == f.cycle + 3,
                    "Only the original manager contract owns its retainer, rate and end cycle");
            var view = CommerceService.snapshot(customer.player, f.data, state).specialists().stream()
                    .filter(row -> row.id().equals(manager.hunterId)).findFirst().orElseThrow();
            helper.assertTrue(view.canManage() && !view.canCraft() && !view.canRepair() && !view.canSponsor() && !view.canGuard(),
                    "The real service card exposes management without reactivating retired combat, crafting or sponsorship");
            disk(helper, f.data, "funded");
            long idleCycle = f.data.nextSimulationCycle();
            settle(helper, f.data, state, contract, idleCycle);
            helper.assertTrue(manager.marketGold == 40 && contract.escrow == 30 && f.life.person(manager.hunterId).workDays() == 0,
                    "An idle original work day pays no salary and records no invented work");

            var buyer = f.hunter("Retired manager original buyer", 1, 1_000); initialize(buyer);
            customer.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            var sale = CommerceService.openAuction(customer.player, f.data, state, 20, 1);
            helper.assertTrue(sale.ok() && customer.player.getMainHandItem().isEmpty()
                            && CommerceService.bidHunter(f.server, f.data, state, buyer.hunterId, sale.id(), 20).ok(),
                    "A funded original item auction creates the actual work source; no payment receipt is injected");
            long paidCycle = f.data.nextSimulationCycle(); settle(helper, f.data, state, contract, paidCycle);
            helper.assertTrue(PlayerGuildFunds.balance(customer.player) == 9_990 && buyer.marketGold == 980
                            && manager.marketGold == 50 && contract.escrow == 20,
                    "One real collection credits twenty gold to the customer and ten from the prepaid retainer to this retired manager");
            helper.assertTrue(state.lot(sale.id()).owner.equals(CommerceState.Owner.hunter(buyer.hunterId))
                            && state.lot(sale.id()).status == CommerceState.LotStatus.STORED,
                    "The original paid item remains in its buyer's original custody");
            helper.assertTrue(f.life.person(manager.hunterId).workDays() == 1
                            && f.life.person(manager.hunterId).lastWorkCycle() == paidCycle
                            && manager.status == HunterLifeStatus.RETIRED && !manager.isAvailable()
                            && !manager.isAvailableForPublicContract(f.server.overworld().getGameTime())
                            && !f.life.person(manager.hunterId).active() && manager.trainingSessions == 0 && manager.xp == 0
                            && Objects.equals(growth, ((NativeGrowthCarrier) (Object) manager).hg$getGrowth()),
                    "Actual account work advances one existing work checkpoint without XP or retirement reversal");

            var reopened = disk(helper, f.data, "paid");
            var loadedServices = ((SocietyServicesCarrier) (Object) reopened).hg$getServices();
            helper.assertTrue(loadedServices.life().toJson().equals(f.life.toJson()) && loadedServices.commerce().toTag().equals(state.toTag()),
                    "The original file/factory preserves complete life, custody, pending work and funded manager state");
            sameProfile(helper, manager, reopened.getHunterProfile(manager.hunterId));
            sameProfile(helper, buyer, reopened.getHunterProfile(buyer.hunterId));
            helper.assertTrue(!CommerceService.quoteManager(f.server, reopened, manager.hunterId, 3).available(),
                    "A separately read owner is not the current native world owner");

            // The original storage installs its own freshly read file; no source receipt or profile is synthesized.
            f.server.overworld().getDataStorage().set("hunter_society", reopened);
            try {
                var loadedState = loadedServices.commerce(); var loadedContract = contract(loadedState, hire.id());
                var loadedManager = reopened.getHunterProfile(manager.hunterId);
                helper.assertTrue(HunterSocietySavedData.get(f.server.overworld()) == reopened
                                && CommerceService.quoteManager(f.server, reopened, manager.hunterId, 3).available(),
                        "The reopened original owner becomes canonical through native storage installation");
                var beforeReplay = contractTag(loadedState, hire.id()); String lifeBeforeReplay = loadedServices.life().toJson();
                settle(helper, reopened, loadedState, loadedContract, paidCycle);
                helper.assertTrue(loadedContract.escrow == 20 && loadedManager.marketGold == 50
                                && beforeReplay.equals(contractTag(loadedState, hire.id())) && lifeBeforeReplay.equals(loadedServices.life().toJson()),
                        "Original same-cycle checkpoints prevent replay after actual disk reopen");
                loadedServices.life().retiredManagement(false);
                long pausedCycle = reopened.nextSimulationCycle(); settle(helper, reopened, loadedState, loadedContract, pausedCycle);
                helper.assertTrue(loadedContract.status == CommerceState.ContractStatus.EXPIRED && loadedContract.escrow == 0
                                && loadedManager.marketGold == 50 && loadedServices.life().person(manager.hunterId).workDays() == 1,
                        "Pausing expires the unavailable retired contract and preserves already completed work");
                helper.assertTrue(CommerceService.claimProceeds(customer.player, reopened, loadedState).ok()
                                && PlayerGuildFunds.balance(customer.player) == 10_010
                                && loadedManager.marketGold + reopened.getHunterProfile(buyer.hunterId).marketGold + PlayerGuildFunds.balance(customer.player) == 11_040,
                        "The original unused-retainer refund conserves every gold unit across all three actual wallets");
                loadedServices.life().retiredManagement(true);
                long laterCycle = reopened.nextSimulationCycle(); settle(helper, reopened, loadedState, loadedContract, laterCycle);
                helper.assertTrue(loadedContract.status == CommerceState.ContractStatus.EXPIRED && loadedManager.marketGold == 50
                                && loadedServices.life().person(manager.hunterId).workDays() == 1
                                && !CommerceService.claimProceeds(customer.player, reopened, loadedState).ok(),
                        "Re-enabling never revives or repays a completed original contract");
                disk(helper, reopened, "refunded");
                com.mojang.logging.LogUtils.getLogger().info("HG_RETIRED_MANAGEMENT_PAID manager={} customer={} contract={} paidCycle={} sale={} fee=30 work=10 refunded=20 totalGold=11040 nativeRetired=true",
                        manager.hunterId, customer.player.getUUID(), hire.id(), paidCycle, sale.id());
            } finally { f.server.overworld().getDataStorage().set("hunter_society", f.data); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 100)
    public static void retiredManagementAdmissionKeepsNativeCommitmentsOwnersAndOtherServicesSeparate(GameTestHelper helper) {
        try (var f = new NativeSocietyLifeGameTests.Fixture(helper); var customer = TestHunters.unawakened(helper)) {
            customer.state().golds = 10_000; f.life.settings(false, false);
            var services = f.carrier.hg$getServices(); var state = services.commerce();
            var manager = manager(helper, f, "Retired guarded manager", LifeState.Career.RESEARCHER);
            f.life.retiredManagement(true);
            helper.assertTrue(CommerceService.quoteManager(f.server, f.data, manager.hunterId, 3).available(), "Current retired manager is eligible");
            manager.status = HunterLifeStatus.ACTIVE; manager.retirementRequested = true;
            unavailable(helper, f, customer, state, manager, "Pending retirement cannot substitute for completed retirement");
            manager.status = HunterLifeStatus.RETIRED; manager.retirementRequested = false;
            manager.injuryDaysRemaining = 1;
            unavailable(helper, f, customer, state, manager, "Native injury blocks new retired contracts"); manager.injuryDaysRemaining = 0;
            manager.operationalState = HunterOperationalState.RAIDING;
            unavailable(helper, f, customer, state, manager, "Native operational work remains exclusive"); manager.operationalState = HunterOperationalState.IDLE;
            manager.independentActivityGroupId = UUID.randomUUID();
            unavailable(helper, f, customer, state, manager, "Original independent activity remains exclusive"); manager.clearIndependentWorldActivity();
            manager.reservePublicContract(UUID.randomUUID(), UUID.randomUUID(), f.server.overworld().getGameTime() + 100);
            unavailable(helper, f, customer, state, manager, "Original public reservation remains exclusive"); manager.clearPublicContractReservation();
            manager.status = HunterLifeStatus.DEAD;
            unavailable(helper, f, customer, state, manager, "A stale living biography cannot revive native death"); manager.status = HunterLifeStatus.RETIRED;
            services.civic().observe(manager.hunterId, false, manager.name, 0, manager.rank, CivicState.LicenseStatus.RETIRED, f.cycle);
            services.civic().conceal(manager.hunterId, true);
            unavailable(helper, f, customer, state, manager, "Concealed native registration does not publish retired services");
            helper.assertTrue(CommerceService.snapshot(customer.player, f.data, state).specialists().stream().noneMatch(row -> row.id().equals(manager.hunterId)),
                    "The same concealed record stays absent from the original service card");
            services.civic().conceal(manager.hunterId, false);
            var foreign = new CommerceState();
            denied(helper, f, customer, state, manager, () -> CommerceService.hireManager(customer.player, f.data, foreign, manager.hunterId, 3).ok(),
                    "A foreign commerce state cannot receive the native wallet's retainer");
            helper.assertTrue(foreign.contracts().isEmpty(), "Rejected foreign state stays empty");
            var quarantine = StringTag.valueOf("unreadable original services"); f.carrier.hg$setQuarantinedServices(quarantine);
            unavailable(helper, f, customer, state, manager, "Unreadable current services cannot authorize retired work");
            helper.assertTrue(f.carrier.hg$getQuarantinedServices() == quarantine, "Unknown original services remain untouched");
            f.carrier.hg$setQuarantinedServices(null);
            var instructor = manager(helper, f, "Retired nonmanager", LifeState.Career.INSTRUCTOR);
            unavailable(helper, f, customer, state, instructor, "A retired instructor does not gain a new management career");
            helper.assertTrue(!CommerceService.requestSponsorship(customer.player, f.data, state, manager.hunterId).ok()
                            && !CommerceService.quoteRepair(customer.player, f.data, state, manager.hunterId).available()
                            && !CommerceService.quoteSecurity(customer.player, f.data, manager.hunterId, 3).available(),
                    "Management adoption never enables original retired sponsorship, repairs or combat security");
            helper.assertTrue(CommerceService.hireManager(customer.player, f.data, state, manager.hunterId, 3).ok()
                            && PlayerGuildFunds.balance(customer.player) == 9_970,
                    "Restoring current native eligibility admits one ordinary finite paid contract");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void retiredManagementOwnerPhoneBindsIndependentChoiceToTheCurrentPolicyRevision(GameTestHelper helper) {
        try (var f = new NativeSocietyLifeGameTests.Fixture(helper); var owner = TestHunters.unawakened(helper);
             var visitor = TestHunters.unawakened(helper)) {
            var oldOwner = f.server.getSingleplayerProfile(); f.server.setSingleplayerProfile(owner.player.getGameProfile());
            try {
                var state = f.carrier.hg$getServices(); String before = f.life.toJson();
                var shown = SocietyPortal.handle(owner.player, new SocietyNetwork.Request(1, 0, SocietyView.Page.SETTINGS, 0, "browse", "simulation", "retired management"));
                var row = shown.rows().stream().filter(value -> value.id().startsWith("retired-managers:")).findFirst().orElseThrow();
                helper.assertTrue(!f.life.retiredManagementEnabled() && before.equals(f.life.toJson())
                                && row.actions().stream().anyMatch(action -> action.verb().equals("retired_management_toggle")),
                        "Ordinary owner inspection exposes the independent default without adopting it");
                helper.assertTrue(SocietyPortal.handle(visitor.player, request(shown.revision(), row.id(), "")).status().equals("denied")
                                && before.equals(f.life.toJson()), "A visitor cannot change the retired-management policy");
                helper.assertTrue(SocietyPortal.handle(owner.player, request(shown.revision(), row.id(), "unexpected")).status().equals("denied")
                                && before.equals(f.life.toJson()), "An unrelated value cannot authorize a current row");
                helper.assertTrue(SocietyPortal.handle(owner.player, request(shown.revision(), "retired-managers:-1", "")).status().equals("denied")
                                && before.equals(f.life.toJson()), "The policy row requires its actual native revision");
                long prior = state.policyRevision(); var applied = SocietyPortal.handle(owner.player, request(shown.revision(), row.id(), ""));
                helper.assertTrue(applied.status().equals("applied") && f.life.retiredManagementEnabled()
                                && !f.life.retiredTeachingEnabled() && state.policyRevision() == prior + 1,
                        "One original owner request changes only the management choice");
                String adopted = f.life.toJson();
                helper.assertTrue(SocietyPortal.handle(owner.player, request(shown.revision(), row.id(), "")).status().equals("conflict")
                                && adopted.equals(f.life.toJson()), "Replayed requests cannot toggle the current saved choice");
                var paused = SocietyPortal.handle(owner.player, request(applied.revision(), "retired-managers:" + state.policyRevision(), ""));
                helper.assertTrue(paused.status().equals("applied") && !f.life.retiredManagementEnabled()
                                && f.life.toJson().contains("\"retiredManagement\":false"), "Pause retains explicit adoption and the original owner");
            } finally { f.server.setSingleplayerProfile(oldOwner); }
        }
        helper.succeed();
    }

    private static SocietyHunterProfile manager(GameTestHelper helper, NativeSocietyLifeGameTests.Fixture f, String name, LifeState.Career career) {
        var profile = f.hunter(name, 1, 40); initialize(profile); profile.dailySalary = 100;
        helper.assertTrue(LifeService.changeCareer(f.server, profile.hunterId, career), "The original active worker first chooses its existing compatible career");
        profile.status = HunterLifeStatus.RETIRED; profile.retirementRequested = false; profile.operationalState = HunterOperationalState.IDLE;
        f.life.observe(profile.hunterId, f.cycle, profile.trainingSessions, profile.raids, false, false, 0, LifeState.Routine.RETIRED);
        return profile;
    }
    private static void initialize(SocietyHunterProfile profile) { profile.ambition = 1; HunterReputationManager.ensureNpcDossier(profile); }
    private static CommerceState.Contract contract(CommerceState state, UUID id) {
        return state.contracts().stream().filter(row -> row.id.equals(id)).findFirst().orElseThrow();
    }
    private static net.minecraft.nbt.CompoundTag contractTag(CommerceState state, UUID id) {
        var rows = state.toTag().getList("contracts", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int index = 0; index < rows.size(); index++) if (rows.getCompound(index).getUUID("id").equals(id)) return rows.getCompound(index).copy();
        throw new AssertionError("Missing original serialized contract " + id);
    }
    private static void settle(GameTestHelper helper, HunterSocietySavedData owner, CommerceState state, CommerceState.Contract contract, long cycle) {
        for (int attempt = 0; attempt < 64; attempt++) {
            CommerceService.advance(helper.getLevel().getServer(), owner, state, cycle, 8);
            if (contract.status != CommerceState.ContractStatus.ACTIVE || contract.lastWorkCycle == cycle) break;
        }
        helper.assertTrue(contract.status != CommerceState.ContractStatus.ACTIVE || contract.lastWorkCycle == cycle, "The bounded original commerce scheduler observed the selected native owner cycle");
    }
    private static void unavailable(GameTestHelper helper, NativeSocietyLifeGameTests.Fixture f, TestHunters customer,
                                    CommerceState state, SocietyHunterProfile manager, String reason) {
        denied(helper, f, customer, state, manager, () -> CommerceService.hireManager(customer.player, f.data, state, manager.hunterId, 3).ok(), reason);
        helper.assertTrue(!CommerceService.quoteManager(f.server, f.data, manager.hunterId, 3).available(), reason + "; quote also denies");
    }
    private static void denied(GameTestHelper helper, NativeSocietyLifeGameTests.Fixture f, TestHunters customer,
                               CommerceState state, SocietyHunterProfile manager, BooleanSupplier action, String reason) {
        long gold = PlayerGuildFunds.balance(customer.player); var profile = manager.save(); var commerce = state.toTag(); String life = f.life.toJson();
        helper.assertTrue(!action.getAsBoolean() && gold == PlayerGuildFunds.balance(customer.player)
                        && profile.equals(manager.save()) && commerce.equals(state.toTag()) && life.equals(f.life.toJson()), reason);
    }
    private static SocietyNetwork.Request request(long revision, String target, String value) {
        return new SocietyNetwork.Request(2, revision, SocietyView.Page.SETTINGS, 0, "retired_management_toggle", target, value);
    }
    private static void sameProfile(GameTestHelper helper, SocietyHunterProfile before, SocietyHunterProfile after) {
        var a = before.save(); var b = after.save(); var keys = new java.util.TreeSet<>(a.getAllKeys()); keys.addAll(b.getAllKeys());
        var changed = keys.stream().filter(key -> !Objects.equals(a.get(key), b.get(key))).toList();
        for (String key : changed) com.mojang.logging.LogUtils.getLogger().info("HG_RETIRED_MANAGER_REOPEN_DIFFERENCE hunter={} field={} before={} after={}", before.hunterId, key, a.get(key), b.get(key));
        helper.assertTrue(changed.isEmpty(), "Every original profile field survives native storage; changed=" + changed);
    }
    @SuppressWarnings("unchecked") private static HunterSocietySavedData disk(GameTestHelper helper, HunterSocietySavedData owner, String phase) throws Exception {
        Path directory = Path.of("retired-management-evidence", phase + "-" + UUID.randomUUID()).toAbsolutePath(); Files.createDirectories(directory);
        var registries = helper.getLevel().registryAccess(); var writer = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries);
        owner.setDirty(); writer.set("hunter_society", owner); writer.save(); IOUtilities.waitUntilIOWorkerComplete();
        var member = HunterSocietySavedData.class.getDeclaredField("FACTORY"); member.setAccessible(true);
        var factory = (SavedData.Factory<HunterSocietySavedData>) member.get(null);
        var reader = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), registries); var reopened = reader.get(factory, "hunter_society");
        helper.assertTrue(Files.isRegularFile(directory.resolve("hunter_society.dat")) && reopened != null
                        && reopened.getSimulationCycle() == owner.getSimulationCycle(), "The original native file and factory reopen at the same native cycle");
        com.mojang.logging.LogUtils.getLogger().info("HG_RETIRED_MANAGEMENT_NATIVE_FILE phase={} path={}", phase, directory);
        return reopened;
    }
    private NativeSocietyRetiredManagementGameTests() {}
}
