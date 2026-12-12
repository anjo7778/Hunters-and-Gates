package com.huntersandgates.test;

import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.equipment.AuthorityFragmentItem;
import com.huntersandgates.monarch.AuthorityFragmentCustody;
import com.huntersandgates.monarch.AuthorityFragmentReceipt;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.AuthoritySettings;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.AuthorityFragmentCommerce;
import com.huntersandgates.society.mixin.GuildOffersAccessor;
import com.huntersandgates.test.equipment.AuthorityFragmentFixture;
import com.nexshey.huntersociety.data.GuildStrategy;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.economy.GuildTreasuryManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import static com.huntersandgates.policy.AuthorityLedger.*;

/** Native custody and payment regressions. Discovery/attunement prerequisites are explicitly synthetic setup. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyAuthorityFragmentCustodyGameTests {
    private static final String BATCH = "huntersgates_authority_custody";

    /** Profile observation and a native file round trip only. A legacy run cannot certify Alpha 2 activation. */
    @GameTest(template="empty",batch="huntersgates_authority_profile",timeoutTicks=100)
    public static void nativeAuthorityCheckpointPreservesObservedProfileMetadata(GameTestHelper helper) throws Exception {
        var server = helper.getLevel().getServer();
        helper.assertTrue(PowerPolicyServer.authorityHealthy(server), "The existing native world policy is readable");
        int shared = PowerPolicyServer.sharedProgressionVersion(server);
        int ranged = PowerPolicyServer.sansRangedVersion(server);
        boolean freshAlpha2 = com.huntersandgates.release.Alpha1Profile.newMonarchsWorld();
        boolean alpha2 = com.huntersandgates.release.Alpha1Profile.monarchsDevelopment();
        if (freshAlpha2) helper.assertTrue(alpha2 && shared == 1 && ranged == 1,
                "Only the authenticated fresh Alpha 2 preflight creates both numerical version markers");
        if (com.huntersandgates.release.Alpha1Profile.enabled()) helper.assertTrue(shared == 0 && ranged == 0,
                "The original Alpha 1 profile remains unadopted");
        var original = PowerPolicyServer.authorityLedger(server);
        long revision = PowerPolicyServer.revision(server);
        helper.assertTrue(PowerPolicyServer.checkpointAuthority(server), "The one original native policy owner completes its checkpoint");
        var path = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data")
                .resolve(com.huntersandgates.policy.PowerPolicySavedData.NAME + ".dat");
        var disk = net.minecraft.nbt.NbtIo.readCompressed(path, net.minecraft.nbt.NbtAccounter.create(512L * 1024 * 1024));
        helper.assertTrue(disk.contains("data", net.minecraft.nbt.Tag.TAG_COMPOUND), "Native SavedData retains its original payload envelope");
        var saved = disk.getCompound("data");
        var reopened = com.huntersandgates.policy.PowerPolicySavedData.load(saved, server.registryAccess());
        helper.assertTrue(reopened.healthy() && reopened.sharedProgressionVersion() == shared && reopened.sansRangedVersion() == ranged
                        && reopened.revision() == revision && saved.equals(reopened.save(new net.minecraft.nbt.CompoundTag(), server.registryAccess()))
                        && com.huntersandgates.policy.AuthorityLedgerCodec.write(original).equals(
                                com.huntersandgates.policy.AuthorityLedgerCodec.write(reopened.authority()))
                        && PowerPolicyServer.revision(server) == revision && PowerPolicyServer.authorityLedger(server) == original,
                "The observed profile versions and complete custody record survive native disk reload without advancement or conversion");
        com.mojang.logging.LogUtils.getLogger().info(
                "HG_AUTHORITY_PROFILE_OBSERVED alpha2={} fresh_alpha2={} shared={} ranged={} revision={}",
                alpha2, freshAlpha2, shared, ranged, revision);
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void inventedForeignAndDuplicatedFragmentsCannotEnterCommerce(GameTestHelper helper) {
        try (var commerce = new NativeSocietyCommerceGameTests.Fixture(helper);
             var owner = TestHunters.opposing(helper); var stranger = TestHunters.opposing(helper)) {
            owner.observeNativePresences(); stranger.observeNativePresences();
            var fake = AuthorityFragmentItem.marked(new AuthorityFragmentItem.Mark(UUID.randomUUID(), UUID.randomUUID(),
                    "judgment", 1, UUID.randomUUID(), UUID.randomUUID()));
            owner.player.setItemInHand(InteractionHand.MAIN_HAND, fake);
            long before = PowerPolicyServer.revision(commerce.server);
            helper.assertTrue(AuthorityFragmentCustody.ownedFragment(owner.player, "judgment").isEmpty()
                            && !CommerceService.openAuction(owner.player, commerce.data, commerce.state, 20, 1).ok()
                            && ItemStack.matches(fake, owner.player.getMainHandItem())
                            && PowerPolicyServer.revision(commerce.server) == before,
                    "An invented item tag cannot mint a world record, consume an item or enter native auction escrow");
            owner.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var fragment = AuthorityFragmentFixture.issue(helper, owner.player, "judgment");
            var original = owner.player.getMainHandItem().copy();
            stranger.player.setItemInHand(InteractionHand.MAIN_HAND, original.copy());
            helper.assertTrue(AuthorityFragmentCustody.ownedFragment(stranger.player, "judgment").isEmpty()
                            && !CommerceService.openAuction(stranger.player, commerce.data, commerce.state, 20, 1).ok(),
                    "A copied authentic mark in a different real player's inventory cannot inherit the original holder's custody");
            int extra = AuthorityFragmentCustody.emptySlot(owner.player);
            owner.player.getInventory().setItem(extra, original.copy());
            before = PowerPolicyServer.revision(commerce.server);
            helper.assertTrue(!AuthorityFragmentCustody.authentic(commerce.server, fragment, true)
                            && !CommerceService.openAuction(owner.player, commerce.data, commerce.state, 20, 1).ok()
                            && PowerPolicyServer.revision(commerce.server) == before,
                    "Two matching physical instances in the actual source inventory fail closed before any reservation or mutation");
            owner.player.getInventory().setItem(extra, ItemStack.EMPTY);
            helper.assertTrue(AuthorityFragmentCustody.authentic(commerce.server, fragment, true),
                    "Removing the explicit test duplicate leaves the one original, same native owner and unchanged earned record");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void preparedIssuanceOnlyReconcilesAnObservedNativeOriginal(GameTestHelper helper) {
        try (var commerce = new NativeSocietyCommerceGameTests.Fixture(helper); var owner = TestHunters.opposing(helper)) {
            owner.observeNativePresences();
            var id = UUID.randomUUID(); var transaction = UUID.randomUUID(); var event = UUID.randomUUID(); var receipt = UUID.randomUUID();
            var proof = new Provenance(event, "fixture_interrupted_issue", owner.player.level().dimension().location().toString(),
                    UUID.randomUUID(), commerce.server.overworld().getGameTime());
            update(helper, commerce.server, ledger -> ledger.prepareDiscovery(proof, id, "frost",
                    AuthorityFragmentCustody.inventory(owner.player.getUUID()), transaction));
            long revision = PowerPolicyServer.revision(commerce.server);
            helper.assertTrue(!AuthorityFragmentCustody.commitObserved(commerce.server, transaction)
                            && !AuthorityFragmentCustody.commitObserved(commerce.server, transaction)
                            && AuthorityFragmentCustody.physicalCopies(commerce.server, id, AuthorityFragmentCustody.inventory(owner.player.getUUID()), null) == 0
                            && !PowerPolicyServer.authorityLedger(commerce.server).fragment(id).orElseThrow().issued()
                            && PowerPolicyServer.revision(commerce.server) == revision,
                    "Repeated recovery of a prepared journal without a physical effect never creates or commits a replacement item");
            var stack = AuthorityFragmentItem.marked(new AuthorityFragmentItem.Mark(id, event, "frost", 1, transaction, receipt));
            var marker = new AuthorityFragmentReceipt(transaction, id, receipt, 1, AuthorityFragmentReceipt.Role.ISSUED);
            helper.assertTrue(AuthorityFragmentCustody.receivePlayerOriginal(owner.player, stack, marker)
                            && AuthorityFragmentCustody.commitObserved(commerce.server, transaction),
                    "The explicitly staged native insertion and actual player save receipt reconcile the original prepared transaction");
            revision = PowerPolicyServer.revision(commerce.server);
            helper.assertTrue(AuthorityFragmentCustody.commitObserved(commerce.server, transaction)
                            && !AuthorityFragmentCustody.receivePlayerOriginal(owner.player, stack, marker)
                            && PowerPolicyServer.revision(commerce.server) == revision
                            && AuthorityFragmentCustody.physicalCopies(commerce.server, id, AuthorityFragmentCustody.inventory(owner.player.getUUID()), null) == 1,
                    "A committed issuance cannot repeat native delivery, increment the ledger or produce a second original");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void actualConsumptionRejectsWrongOwnerAndCloneThenDebitsExactlyOnce(GameTestHelper helper) {
        try (var commerce = new NativeSocietyCommerceGameTests.Fixture(helper);
             var owner = TestHunters.opposing(helper); var stranger = TestHunters.opposing(helper)) {
            owner.observeNativePresences(); stranger.observeNativePresences();
            var fragment = AuthorityFragmentFixture.issue(helper, owner.player, "judgment");
            var original = owner.player.getMainHandItem().copy(); var attempt = UUID.randomUUID(); var consume = UUID.randomUUID();
            long now = commerce.server.overworld().getGameTime();
            // Custody-only fixture: this explicit synthetic fact is never claimed as an earned trial or completed Authority stage.
            update(helper, commerce.server, ledger -> ledger.beginAttempt(attempt, PowerHolder.player(owner.player.getUUID()),
                    "judgment", Stage.ATTUNED, fragment.id(), now));
            update(helper, commerce.server, ledger -> ledger.recordFact(attempt,
                    new Fact(UUID.randomUUID(), "fixture_custody_debit", UUID.randomUUID(), null, null, now)));
            update(helper, commerce.server, ledger -> ledger.prepareConsumption(consume, fragment.id(), fragment.revision(), attempt, now));
            helper.assertTrue(!AuthorityFragmentCustody.finishPreparedConsumption(stranger.player, consume)
                            && ItemStack.matches(original, owner.player.getMainHandItem()),
                    "The exact original typed source holder is required even when another player knows the prepared transaction UUID");
            int extra = AuthorityFragmentCustody.emptySlot(owner.player); owner.player.getInventory().setItem(extra, original.copy());
            helper.assertTrue(!AuthorityFragmentCustody.finishPreparedConsumption(owner.player, consume)
                            && AuthorityFragmentCustody.receipt(commerce.server, fragment.custody(), consume) == null,
                    "A source-side copied instance cannot be consumed or acquire a native debit marker");
            owner.player.getInventory().setItem(extra, ItemStack.EMPTY);
            helper.assertTrue(AuthorityFragmentCustody.finishPreparedConsumption(owner.player, consume),
                    "Only the single original is actually removed, saved and committed against the prepared consumption");
            var ledger = PowerPolicyServer.authorityLedger(commerce.server); var spent = ledger.fragment(fragment.id()).orElseThrow();
            helper.assertTrue(spent.consumed() && spent.revision() == 2 && owner.player.getMainHandItem().isEmpty()
                            && ledger.progress(PowerHolder.player(owner.player.getUUID()), "judgment").isEmpty(),
                    "Actual native consumption alone grants no Authority, and it increments the physical revision exactly once");
            owner.player.setItemInHand(InteractionHand.MAIN_HAND, original.copy());
            long revision = PowerPolicyServer.revision(commerce.server);
            helper.assertTrue(AuthorityFragmentCustody.finishPreparedConsumption(owner.player, consume)
                            && PowerPolicyServer.revision(commerce.server) == revision
                            && ItemStack.matches(original, owner.player.getMainHandItem())
                            && AuthorityFragmentCustody.ownedFragment(owner.player, "judgment").isEmpty()
                            && !CommerceService.openAuction(owner.player, commerce.data, commerce.state, 20, 1).ok(),
                    "Consumption replay neither debits another stack nor makes a stale copied artifact usable or tradeable");
            owner.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void cancelledAuctionReturnsTheSameOriginalThroughBothNativeSaveOwners(GameTestHelper helper) {
        try (var commerce = new NativeSocietyCommerceGameTests.Fixture(helper); var owner = TestHunters.opposing(helper)) {
            owner.observeNativePresences();
            var fragment = AuthorityFragmentFixture.issue(helper, owner.player, "creation");
            var title = Component.literal("Original custody regression fragment");
            owner.player.getMainHandItem().set(DataComponents.CUSTOM_NAME, title);
            var reserved = AuthorityFragmentCustody.prepareTransfer(commerce.server, fragment,
                    new Custody(CustodyKind.PLAYER_LOT, owner.player.getUUID(), UUID.randomUUID())).orElseThrow();
            helper.assertTrue(!AuthorityFragmentCustody.commitObserved(commerce.server, reserved.transaction().id())
                            && AuthorityFragmentCustody.cancelUnmovedTransfer(commerce.server, reserved.transaction().id()),
                    "A refusal before any native effect can cancel its exact prepared reservation without minting, refunding or moving the original");
            var opened = CommerceService.openAuction(owner.player, commerce.data, commerce.state, 20, 1);
            helper.assertTrue(opened.ok() && owner.player.getMainHandItem().isEmpty(),
                    "The actual held artifact enters one original native warehouse lot");
            var lot = commerce.state.lot(opened.id());
            var saved = CommerceState.fromTag(commerce.state.toTag()).lot(lot.id);
            helper.assertTrue(saved != null && saved.authorityFragment.equals(fragment.id()) && saved.stack.equals(lot.stack)
                            && PowerPolicyServer.authorityLedger(commerce.server).fragment(fragment.id()).orElseThrow().revision() == 2,
                    "The original Commerce save retains the exact physical artifact and the shared journal records inventory-to-lot custody once");
            helper.assertTrue(CommerceService.cancelAuction(owner.player, commerce.data, commerce.state, lot.id).ok()
                            && CommerceService.claimLot(owner.player, commerce.data, commerce.state, lot.id).ok()
                            && !CommerceService.claimLot(owner.player, commerce.data, commerce.state, lot.id).ok(),
                    "An unfunded auction can return its same original once through ordinary native cancellation and warehouse claim");
            var returned = PowerPolicyServer.authorityLedger(commerce.server).fragment(fragment.id()).orElseThrow();
            var item = AuthorityFragmentCustody.item(commerce.server, returned.custody(), fragment.id());
            helper.assertTrue(returned.revision() == 3 && returned.custody().equals(AuthorityFragmentCustody.inventory(owner.player.getUUID()))
                            && title.equals(item.get(DataComponents.CUSTOM_NAME)) && AuthorityFragmentCustody.authentic(commerce.server, returned, true)
                            && commerce.state.payments().isEmpty(),
                    "Inventory return preserves all original non-custody components without a duplicate, a payment or an Authority grant");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch=BATCH,timeoutTicks=100)
    public static void fundedNativeAuctionSettlesAfterProspectiveTradingIsDisabled(GameTestHelper helper) {
        var server = helper.getLevel().getServer(); var initial = PowerPolicyServer.authorityLedger(server).settings();
        try (var commerce = new NativeSocietyCommerceGameTests.Fixture(helper); var seller = TestHunters.opposing(helper)) {
            seller.observeNativePresences();
            var fragment = AuthorityFragmentFixture.issue(helper, seller.player, "evolution");
            var first = commerce.hunter("First funded Fragment bidder", 1000);
            var winner = commerce.hunter("Final funded Fragment bidder", 1000);
            long openingBalance = WorldCredits.balance(seller.player);
            var opened = CommerceService.openAuction(seller.player, commerce.data, commerce.state, 20, 1);
            helper.assertTrue(opened.ok() && CommerceService.bidHunter(server, commerce.data, commerce.state, first.hunterId, opened.id(), 20).ok()
                            && first.marketGold == 980 && CommerceService.bidHunter(server, commerce.data, commerce.state, winner.hunterId, opened.id(), 30).ok()
                            && winner.marketGold == 970 && !CommerceService.cancelAuction(seller.player, commerce.data, commerce.state, opened.id()).ok(),
                    "Both bids spend actual native wallets, preserve the displaced bidder's refund and prevent cancellation of funded escrow");
            update(helper, server, ledger -> ledger.withSettings(new AuthoritySettings(initial.npcFragmentOwnership(), false,
                    initial.npcPartial(), initial.npcComplete(), initial.discoveryChancePerMillion(), initial.npcAccess())));
            helper.assertTrue(!CommerceService.bidHunter(server, commerce.data, commerce.state, first.hunterId, opened.id(), 40).ok()
                            && first.marketGold == 980,
                    "The changed policy prospectively refuses new NPC funding without charging it");
            var lot = commerce.state.lot(opened.id());
            // Controlled native settlement boundary, as in the existing Commerce component fixtures; no global clock is changed.
            for (int step = 0; step < 64 && (lot.status == CommerceState.LotStatus.AUCTION || !commerce.state.payments().isEmpty()); step++)
                CommerceService.advance(server, commerce.data, commerce.state, commerce.cycle + 1, 8);
            helper.assertTrue(lot.owner.equals(CommerceState.Owner.hunter(winner.hunterId)) && lot.status == CommerceState.LotStatus.STORED
                            && lot.bidder == null && lot.bid == 0 && first.marketGold == 1000 && winner.marketGold == 970,
                    "Existing funded native escrow still settles to its exact winner after a prospective policy switch");
            helper.assertTrue(CommerceService.claimProceeds(seller.player, commerce.data, commerce.state).ok()
                            && !CommerceService.claimProceeds(seller.player, commerce.data, commerce.state).ok()
                            && WorldCredits.balance(seller.player) == openingBalance + 30 && commerce.state.payments().isEmpty(),
                    "The funded price reaches the original public wallet once; refund plus winner wallet plus seller payment conserves money");
            var owned = PowerPolicyServer.authorityLedger(server).fragment(fragment.id()).orElseThrow();
            helper.assertTrue(owned.custody().equals(new Custody(CustodyKind.HUNTER_LOT, winner.hunterId, lot.id))
                            && owned.revision() == 3 && AuthorityFragmentCustody.authentic(server, owned, true)
                            && CommerceState.fromTag(commerce.state.toTag()).lot(lot.id).stack.equals(lot.stack),
                    "Native ownership, component-bearing original, receipt history and exact custody survive the same Commerce save");
        } finally {
            if (!PowerPolicyServer.authorityLedger(server).settings().equals(initial))
                update(helper, server, ledger -> ledger.withSettings(initial));
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_authority_guild_custody",timeoutTicks=100)
    public static void autonomousGuildDonationMovesOnePaidOriginalPerNativeCycle(GameTestHelper helper) {
        var server = helper.getLevel().getServer(); var initial = PowerPolicyServer.authorityLedger(server).settings();
        var rules = new LinkedHashMap<>(initial.npcAccess()); var frost = rules.get("frost");
        rules.put("frost", new AuthoritySettings.NpcRule(true, true, frost.partial(), frost.complete()));
        var enabled = new AuthoritySettings(true, true, initial.npcPartial(), initial.npcComplete(),
                initial.discoveryChancePerMillion(), rules);
        try (var commerce = new NativeSocietyCommerceGameTests.Fixture(helper); var seller = TestHunters.opposing(helper)) {
            seller.observeNativePresences();
            if (!initial.equals(enabled)) update(helper, server, ledger -> ledger.withSettings(enabled));
            var donor = commerce.hunter("Loyal original Fragment donor", 1000);
            donor.loyalty = 90; donor.greed = 0;
            try (var guild = new DonationGuild(commerce, seller, donor)) {
                var lots = new ArrayList<CommerceState.Lot>(); var issued = new ArrayList<Fragment>();
                var titles = new LinkedHashMap<UUID, Component>(); long wallet = WorldCredits.balance(seller.player);
                for (int i = 0; i < 2; i++) {
                    var fragment = AuthorityFragmentFixture.issue(helper, seller.player, "frost"); issued.add(fragment);
                    var title = Component.literal("Original guild Fragment " + i); titles.put(fragment.id(), title);
                    seller.player.getMainHandItem().set(DataComponents.CUSTOM_NAME, title);
                    lots.add(commerce.sellToNpc(seller, donor, seller.player.getMainHandItem()));
                }
                helper.assertTrue(donor.marketGold == 960 && CommerceService.claimProceeds(seller.player, commerce.data, commerce.state).ok()
                                && WorldCredits.balance(seller.player) == wallet + 40 && commerce.state.payments().isEmpty(),
                        "Both original Fragments are bought through actual funded native auctions and the seller receives the exact paid proceeds");
                long treasury = GuildTreasuryManager.balance(guild.guild, commerce.data);
                helper.assertTrue(commerce.cycle < Long.MAX_VALUE - 12, "The fixture has bounded native calendar room");
                // Explicit component-fixture boundaries: advance the original native Society calendar, never item ages or the world clock.
                while (commerce.data.getSimulationCycle() < commerce.cycle + 7) commerce.data.nextSimulationCycle();
                maintainLots(helper, commerce, lots);
                assertDonorOwnsBoth(helper, commerce, donor, lots,
                        "A willing real guild member retains both paid originals until the existing seven-cycle holding period ends");

                update(helper, server, ledger -> ledger.withSettings(new AuthoritySettings(true, false,
                        enabled.npcPartial(), enabled.npcComplete(), enabled.discoveryChancePerMillion(), enabled.npcAccess())));
                commerce.data.nextSimulationCycle(); maintainLots(helper, commerce, lots);
                assertDonorOwnsBoth(helper, commerce, donor, lots,
                        "The global NPC trading switch blocks autonomous donation without a transfer, payment or fallback listing");
                var deniedRules = new LinkedHashMap<>(enabled.npcAccess());
                deniedRules.put("frost", new AuthoritySettings.NpcRule(true, false, frost.partial(), frost.complete()));
                update(helper, server, ledger -> ledger.withSettings(new AuthoritySettings(true, true,
                        enabled.npcPartial(), enabled.npcComplete(), enabled.discoveryChancePerMillion(), deniedRules)));
                commerce.data.nextSimulationCycle(); maintainLots(helper, commerce, lots);
                assertDonorOwnsBoth(helper, commerce, donor, lots,
                        "The exact Fragment identity's trading switch independently preserves the current original custody");

                update(helper, server, ledger -> ledger.withSettings(enabled));
                long firstGiftCycle = commerce.data.nextSimulationCycle(); maintainLots(helper, commerce, lots);
                helper.assertTrue(lots.stream().filter(lot -> lot.owner.equals(CommerceState.Owner.guild(guild.guild.id))).count() == 1
                                && lots.stream().filter(lot -> lot.owner.equals(CommerceState.Owner.hunter(donor.hunterId))).count() == 1,
                        "One eligible native member donates exactly one mismatched original lot during this native cycle");
                long revision = PowerPolicyServer.revision(server);
                for (int i = 0; i < 64; i++) CommerceService.advance(server, commerce.data, commerce.state, firstGiftCycle, 8);
                helper.assertTrue(PowerPolicyServer.revision(server) == revision
                                && lots.stream().filter(lot -> lot.owner.equals(CommerceState.Owner.guild(guild.guild.id))).count() == 1,
                        "Repeated native maintenance in the same cycle cannot repeat the transfer or donate the second original");
                commerce.data.nextSimulationCycle(); maintainLots(helper, commerce, lots);
                helper.assertTrue(lots.stream().allMatch(lot -> lot.owner.equals(CommerceState.Owner.guild(guild.guild.id)))
                                && lots.stream().map(lot -> lot.ownedSinceCycle).distinct().count() == 2,
                        "The second original can move only at a later native cycle, and each recipient holding period starts at the actual transfer");
                var saved = CommerceState.fromTag(commerce.state.toTag());
                for (int i = 0; i < lots.size(); i++) {
                    var lot = lots.get(i); var original = issued.get(i);
                    var fragment = PowerPolicyServer.authorityLedger(server).fragment(original.id()).orElseThrow();
                    var item = AuthorityFragmentCustody.item(server, fragment.custody(), fragment.id());
                    var mark = AuthorityFragmentItem.read(item).orElseThrow();
                    var tx = PowerPolicyServer.authorityLedger(server).transactions().get(mark.transaction());
                    helper.assertTrue(fragment.revision() == 4 && fragment.provenance().equals(original.provenance())
                                    && fragment.custody().equals(AuthorityFragmentCommerce.custody(lot))
                                    && lot.status == CommerceState.LotStatus.STORED && lot.bidder == null && lot.freight == null
                                    && tx.kind() == TxKind.TRANSFER && tx.state() == TxStatus.COMMITTED
                                    && tx.source().equals(new Custody(CustodyKind.HUNTER_LOT, donor.hunterId, lot.id))
                                    && tx.destination().equals(fragment.custody()) && tx.nativeReceipt().equals(mark.receipt())
                                    && AuthorityFragmentCustody.authentic(server, fragment, true)
                                    && AuthorityFragmentCustody.physicalCopies(server, fragment.id(), fragment.custody(), null) == 1
                                    && titles.get(fragment.id()).equals(item.get(DataComponents.CUSTOM_NAME))
                                    && saved.lot(lot.id).stack.equals(lot.stack),
                            "The same paid physical instance, original lot UUID, provenance and components survive the durable native guild transfer once");
                }
                helper.assertTrue(donor.marketGold == 960 && GuildTreasuryManager.balance(guild.guild, commerce.data) == treasury
                                && WorldCredits.balance(seller.player) == wallet + 40 && commerce.state.payments().isEmpty(),
                        "Donation creates no item, new auction payment, wallet debit or treasury credit");
            }
        } finally {
            if (!PowerPolicyServer.authorityLedger(server).settings().equals(initial))
                update(helper, server, ledger -> ledger.withSettings(initial));
        }
        helper.succeed();
    }

    /**
     * Actual native Society cursor, license checks, Commerce issuance and civic save/reload.
     * The discovery provenance is deliberately supplied by the custody fixture: this
     * is a reporting regression, not evidence of naturally earning a Fragment or Authority.
     */
    @GameTest(template="empty",batch="huntersgates_authority_disclosure",timeoutTicks=100)
    public static void nativeDiscoveryReportingUsesOriginalFindersAndPersistsPrivacyAndReplayBounds(GameTestHelper helper) {
        try (var commerce = new NativeSocietyCommerceGameTests.Fixture(helper); var player = TestHunters.opposing(helper)) {
            player.observeNativePresences();
            var npc = commerce.hunter("Original disclosure fixture", 1000);
            npc.morality = 90; npc.greed = 0; npc.publicReputation = 0; npc.loyalty = 90;
            try (var region = new DonationGuild(commerce, player, npc)) {
                var civic = com.huntersandgates.society.SocietyServices.state(commerce.server).civic();
                long cycle = commerce.data.getSimulationCycle();
                helper.assertTrue(cycle >= 0, "The original native Society calendar is available");
                civic.observe(player.player.getUUID(), true, "Disclosure fixture player", 0, "E",
                        com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE, cycle);
                civic.observe(npc.hunterId, false, npc.name, 0, "E",
                        com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE, cycle);
                var fragment = AuthorityFragmentFixture.issue(helper, player.player, "frost");
                UUID discovery = fragment.provenance().event();
                var service = com.huntersandgates.society.SocietyServices.state(commerce.server);
                long playerGold = WorldCredits.balance(player.player), npcGold = npc.marketGold;
                civic.conceal(player.player.getUUID(), true);
                helper.assertTrue(!com.huntersandgates.society.civic.CivicService.discloseAuthorityDiscovery(player.player, discovery).ok()
                                && civic.registration(player.player.getUUID()).discoveries() == 0,
                        "The native player service refuses disclosure while the actual civic identity is concealed");
                civic.conceal(player.player.getUUID(), false);
                helper.assertTrue(!com.huntersandgates.society.civic.CivicService.discloseAuthorityDiscovery(player.player, UUID.randomUUID()).ok(),
                        "An unowned discovery UUID is not native evidence");
                helper.assertTrue(com.huntersandgates.society.civic.CivicService.discloseAuthorityDiscovery(player.player, discovery).ok()
                                && !com.huntersandgates.society.civic.CivicService.discloseAuthorityDiscovery(player.player, discovery).ok(),
                        "The real player disclosure path accepts the original exactly once");
                var savedPlayer = com.huntersandgates.society.civic.CivicState.fromJson(civic.toJson());
                helper.assertTrue(savedPlayer.registration(player.player.getUUID()).discoveries() == 1
                                && civic.news().stream().filter(n -> n.topic() == com.huntersandgates.society.civic.CivicState.Topic.DISCOVERY).count() == 1
                                && !civic.toJson().contains(discovery.toString()),
                        "One generic public fact survives civic reload without exposing the original discovery identifier");
                helper.assertTrue(WorldCredits.balance(player.player) == playerGold && npc.marketGold == npcGold
                                && AuthorityFragmentCustody.authentic(commerce.server, fragment, true),
                        "Public reporting never pays a reward, changes an NPC wallet or consumes the original fragment");

                // Give the actual NPC one real committed Commerce lot with explicit synthetic provenance.
                // No trial history, native raid victory, or Authority stage is supplied or claimed.
                var destination = AuthorityFragmentCommerce.discoveryDestination(commerce.server, npc.hunterId);
                helper.assertTrue(destination != null, "The original NPC warehouse has space for the supplied discovery");
                UUID npcEvent = UUID.randomUUID(), npcFragment = UUID.randomUUID(), issuance = UUID.randomUUID(), receipt = UUID.randomUUID();
                var provenance = new Provenance(npcEvent, "fixture_fragment_custody", "minecraft:overworld",
                        UUID.randomUUID(), commerce.server.overworld().getGameTime());
                update(helper, commerce.server, ledger -> ledger.prepareDiscovery(provenance, npcFragment, "frost", destination, issuance));
                var marker = new AuthorityFragmentReceipt(issuance, npcFragment, receipt, 1, AuthorityFragmentReceipt.Role.ISSUED);
                var item = AuthorityFragmentItem.marked(new AuthorityFragmentItem.Mark(npcFragment, npcEvent, "frost", 1, issuance, receipt));
                helper.assertTrue(AuthorityFragmentCommerce.receiveDiscovery(commerce.server, destination, item, marker)
                                && AuthorityFragmentCustody.commitObserved(commerce.server, issuance),
                        "The actual Commerce owner checkpoints its one supplied original NPC fragment");
                helper.assertTrue(!com.huntersandgates.society.civic.CivicService.discloseAuthorityDiscovery(player.player, npcEvent).ok(),
                        "A different typed original finder cannot disclose the NPC's discovery through the player command path");

                civic.conceal(npc.hunterId, true);
                advanceDisclosureCycle(helper, commerce, civic, npc, cycle);
                helper.assertTrue(civic.registration(npc.hunterId).discoveries() == 0,
                        "The real bounded Society actor cursor respects NPC concealment");
                civic.conceal(npc.hunterId, false);
                long next = commerce.data.nextSimulationCycle();
                advanceDisclosureCycle(helper, commerce, civic, npc, next);
                helper.assertTrue(civic.registration(npc.hunterId).discoveries() == 1,
                        "The next ordinary Society day permits one report from the eligible original NPC");
                var original = PowerPolicyServer.authorityLedger(commerce.server).fragment(npcFragment).orElseThrow();
                helper.assertTrue(AuthorityFragmentCustody.authentic(commerce.server, original, true)
                                && npc.marketGold == npcGold && WorldCredits.balance(player.player) == playerGold
                                && civic.news().stream().filter(n -> n.topic() == com.huntersandgates.society.civic.CivicState.Topic.DISCOVERY).count() == 2,
                        "Both reports leave original inventory, NPC warehouse and balances unchanged");

                var restored = com.huntersandgates.society.civic.CivicState.fromJson(civic.toJson());
                commerce.carrier.hg$setServices(new com.huntersandgates.society.SocietyServicesState(
                        service.life(), service.commerce(), restored, service.policyRevision(), service.cityLife(), service.transport()));
                helper.assertTrue(!com.huntersandgates.society.civic.CivicService.discloseAuthorityDiscovery(player.player, discovery).ok(),
                        "Reload retains the original permanent player disclosure receipt");
                long later = commerce.data.nextSimulationCycle();
                advanceDisclosureCycle(helper, commerce, restored, npc, later);
                helper.assertTrue(restored.registration(npc.hunterId).discoveries() == 1
                                && restored.registration(player.player.getUUID()).discoveries() == 1
                                && restored.news().stream().filter(n -> n.topic() == com.huntersandgates.society.civic.CivicState.Topic.DISCOVERY).count() == 2
                                && !restored.toJson().contains(npcEvent.toString()),
                        "A later native cursor cannot repeat the original NPC report or expose its private discovery identifier");
            }
        }
        helper.succeed();
    }

    private static void advanceDisclosureCycle(GameTestHelper helper, NativeSocietyCommerceGameTests.Fixture commerce,
            com.huntersandgates.society.civic.CivicState civic, SocietyHunterProfile npc, long cycle) {
        helper.assertTrue(civic.beginCycle(cycle, List.of(npc.hunterId)),
                "The disposable civic pass schedules only its supplied original NPC profile");
        helper.assertTrue(com.huntersandgates.society.civic.CivicService.advance(commerce.server, commerce.data, civic, cycle, 1) == 1
                        && civic.completedCycle() == cycle,
                "The production bounded civic actor cursor completes the scheduled native cycle");
    }

    private static void maintainLots(GameTestHelper helper, NativeSocietyCommerceGameTests.Fixture commerce,
                                     List<CommerceState.Lot> lots) {
        long cycle = commerce.data.getSimulationCycle();
        for (int step = 0; step < 64 && lots.stream().anyMatch(lot -> lot.lastActionCycle < cycle); step++)
            CommerceService.advance(commerce.server, commerce.data, commerce.state, cycle, 8);
        helper.assertTrue(lots.stream().allMatch(lot -> lot.lastActionCycle == cycle),
                "The original bounded Commerce work queue evaluates both exact stored lots at this native calendar boundary");
    }

    private static void assertDonorOwnsBoth(GameTestHelper helper, NativeSocietyCommerceGameTests.Fixture commerce,
                                          SocietyHunterProfile donor, List<CommerceState.Lot> lots, String reason) {
        helper.assertTrue(lots.stream().allMatch(lot -> lot.owner.equals(CommerceState.Owner.hunter(donor.hunterId))
                        && lot.status == CommerceState.LotStatus.STORED
                        && PowerPolicyServer.authorityLedger(commerce.server).fragment(lot.authorityFragment).orElseThrow().revision() == 3), reason);
    }

    /** Disposable original guild/country prerequisites, isolated exactly as the native guild component fixtures. */
    private static final class DonationGuild implements AutoCloseable {
        final NativeSocietyCommerceGameTests.Fixture commerce;
        final Map<MinecraftServer, CountrySavedData> countries;
        final CountrySavedData previous;
        final GuildSavedData guilds;
        final GuildData guild;
        @SuppressWarnings("unchecked") DonationGuild(NativeSocietyCommerceGameTests.Fixture commerce,
                                                      TestHunters seller, SocietyHunterProfile donor) {
            this.commerce = commerce;
            try {
                var field = CountryServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
                countries = (Map<MinecraftServer, CountrySavedData>) field.get(null);
            } catch (ReflectiveOperationException exception) { throw new AssertionError(exception); }
            previous = CountryServer.data(commerce.server);
            var state = new CountryState(56, new CountryConfig(2, 4096, 1));
            countries.put(commerce.server, new CountrySavedData(state));
            guilds = GuildSavedData.get(commerce.server.overworld());
            guild = guilds.createGuild("Disposable Fragment guild " + UUID.randomUUID().toString().substring(0, 6),
                    UUID.randomUUID(), "Native Fragment custodian");
            var profile = new SocietyGuildProfile(guild.id, "hg_fragment_fixture_" + guild.id, GuildStrategy.BALANCED, 100, 90);
            profile.targetRosterSize = 1; commerce.data.putProfile(profile);
            donor.joinGuild(guild.id, commerce.cycle);
            guild.hunters.add(new GuildHunter(donor.hunterId, donor.name, donor.rank, donor.hunterClass));
            var capital = state.country(0).cities().getFirst();
            state.enroll(donor.hunterId, false, "Fixture member", capital.x(), capital.z(), true, guild.id, commerce.cycle);
            state.enroll(seller.player.getUUID(), true, "Fixture seller", capital.x(), capital.z(), true, null, commerce.cycle);
            state.registerGuild(guild.id, 0); commerce.data.setDirty(); guilds.markDirty();
        }
        @Override public void close() {
            ((GuildOffersAccessor) (Object) commerce.data).huntersgates$recruitmentOffers().values()
                    .removeIf(offer -> guild.id.equals(offer.guildId));
            commerce.data.removeGuildEconomyAccount(guild.id); commerce.data.removeProfile(guild.id); guilds.deleteGuild(guild.id);
            countries.put(commerce.server, previous); commerce.data.setDirty(); guilds.markDirty();
        }
    }

    private static void update(GameTestHelper helper, net.minecraft.server.MinecraftServer server, UnaryOperator<AuthorityLedger> change) {
        var previous = PowerPolicyServer.authorityLedger(server); long revision = PowerPolicyServer.revision(server);
        helper.assertTrue(PowerPolicyServer.updateAuthorityLedger(server, revision, previous, change.apply(previous)),
                "Exactly one explicit fixture journal transition is durably saved by the existing world-power owner");
    }
}
