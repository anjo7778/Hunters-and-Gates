package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.CreationMaterialAccess;
import com.huntersandgates.test.monarch.MonarchMaterialFixture;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/** Original native stock custody; actual paid workshop/guardian effects have separate lifecycle tests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCreationMaterialGameTests {
    private static final String BATCH = "monarch_creation_material_custody";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void creationOriginalStockRejectsReservationsRemoteCustodyAndStaleQuotes(GameTestHelper helper) {
        try (var fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("creation").orElseThrow());
             var supplier = TestHunters.awakened(helper)) {
            fixture.qualifyMonarch(PowerCatalog.get().abilities().get(MonarchTechniques.CREATION_WORKSHOP));
            var hunter = fixture.hunter;
            var geography = geography(helper, hunter);
            var originalPosition = hunter.position();
            try (var stock = new StockSet(helper, hunter, supplier, 1)) {
                var lot = stock.lots.getFirst();
                var originalStack = lot.stack.copy();
                long changes = stock.state.changes();
                hunter.setPos(geography.localPosition());
                lot.stockCountry = geography.localCountry();

                lot.pressShop = "hg_test_reserved_press_stock";
                helper.assertTrue(CreationMaterialAccess.quote(hunter, 1).isEmpty(),
                        "A STORED original lot reserved by a press shop is unavailable to Creation");
                lot.pressShop = "";
                lot.regionalBid = true;
                helper.assertTrue(CreationMaterialAccess.quote(hunter, 1).isEmpty(),
                        "A regional reservation is unavailable even before its stock status changes");
                lot.regionalBid = false;
                lot.stockCountry = geography.remoteCountry();
                helper.assertTrue(CreationMaterialAccess.quote(hunter, 1).isEmpty(),
                        "Original owned stock held in a different country is not field material");

                lot.stockCountry = geography.localCountry();
                var pressQuote = CreationMaterialAccess.quote(hunter, 1).orElseThrow();
                helper.assertTrue(pressQuote.ready(), "An unreserved original local lot can be quoted");
                lot.pressShop = "hg_test_reservation_after_quote";
                helper.assertTrue(!pressQuote.ready() && !pressQuote.spend(),
                        "A new press reservation invalidates the exact quote before debit");
                lot.pressShop = "";

                var regionalQuote = CreationMaterialAccess.quote(hunter, 1).orElseThrow();
                lot.regionalBid = true;
                helper.assertTrue(!regionalQuote.ready() && !regionalQuote.spend(),
                        "A new regional reservation invalidates a previously ready quote");
                lot.regionalBid = false;

                var stockMovedQuote = CreationMaterialAccess.quote(hunter, 1).orElseThrow();
                lot.stockCountry = geography.remoteCountry();
                helper.assertTrue(!stockMovedQuote.ready() && !stockMovedQuote.spend(),
                        "Moving the original stock into another country's custody invalidates the quote");
                lot.stockCountry = geography.localCountry();

                var actorMovedQuote = CreationMaterialAccess.quote(hunter, 1).orElseThrow();
                hunter.setPos(geography.remotePosition());
                helper.assertTrue(!actorMovedQuote.ready() && !actorMovedQuote.spend(),
                        "The live Hunter's movement to another country is rechecked at debit");
                helper.assertTrue(lot.stack.equals(originalStack) && count(hunter, lot) == 3
                                && lot.status == CommerceState.LotStatus.STORED && stock.state.changes() == changes,
                        "All denied and stale quotes preserve every original ingot and the native commerce revision");
                helper.assertTrue(PowerRuntime.activeCount(hunter) == 0,
                        "These custody probes grant neither a combat effect nor a native payment receipt");
            } finally { hunter.setPos(originalPosition); }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 80)
    public static void creationConsumesOnlyOriginalLocalOrCarriedStockOnceAndPreservesOtherLots(GameTestHelper helper) {
        try (var fixture = new ManagedFamilyFixture(helper, PowerFamily.fromId("creation").orElseThrow());
             var supplier = TestHunters.awakened(helper)) {
            fixture.qualifyMonarch(PowerCatalog.get().abilities().get(MonarchTechniques.CREATION_WORKSHOP));
            var hunter = fixture.hunter;
            var geography = geography(helper, hunter);
            var originalPosition = hunter.position();
            try (var stock = new StockSet(helper, hunter, supplier, 6)) {
                var local = stock.lots.get(0);
                var carried = stock.lots.get(1);
                var remote = stock.lots.get(2);
                var press = stock.lots.get(3);
                var regional = stock.lots.get(4);
                var foreign = stock.lots.get(5);
                hunter.setPos(geography.localPosition());
                local.stockCountry = geography.localCountry();
                carried.stockCountry = -1;
                remote.stockCountry = geography.remoteCountry();
                press.stockCountry = geography.localCountry(); press.pressShop = "hg_test_other_original_stock";
                regional.stockCountry = geography.localCountry(); regional.regionalBid = true;
                foreign.stockCountry = geography.localCountry(); foreign.owner = CommerceState.Owner.hunter(UUID.randomUUID());
                var protectedLots = List.of(remote, press, regional, foreign);
                var protectedStacks = protectedLots.stream().map(lot -> lot.stack.copy()).toList();
                var carriedOriginal = carried.stack.copy();
                long changes = stock.state.changes();

                helper.assertTrue(CreationMaterialAccess.quote(hunter, 0).isEmpty()
                                && CreationMaterialAccess.quote(hunter, 3).isEmpty(),
                        "Material quotes retain their authored one-or-two-ingot bound");
                var first = CreationMaterialAccess.quote(hunter, 2).orElseThrow();
                helper.assertTrue(first.ready() && first.spend() && !first.ready() && !first.spend(),
                        "One quote consumes exactly once even when its caller repeats both checks");
                helper.assertTrue(count(hunter, local) == 1 && carried.stack.equals(carriedOriginal)
                                && stock.state.changes() == changes + 1,
                        "The native owner debits two from the first exact local lot and leaves the next lot unchanged");

                var finalLocal = CreationMaterialAccess.quote(hunter, 1).orElseThrow();
                helper.assertTrue(finalLocal.spend() && !finalLocal.spend() && local.stack.isEmpty()
                                && local.status == CommerceState.LotStatus.CLAIMED,
                        "Consuming the final local ingot uses the existing empty-claimed lot representation");
                var carriedPayment = CreationMaterialAccess.quote(hunter, 2).orElseThrow();
                helper.assertTrue(carriedPayment.spend() && !carriedPayment.spend() && count(hunter, carried) == 1
                                && carried.status == CommerceState.LotStatus.STORED && stock.state.changes() == changes + 3,
                        "Unlocated legacy stock is treated as carried material and also receives only one exact debit");

                for (int i = 0; i < protectedLots.size(); i++) {
                    var lot = protectedLots.get(i);
                    helper.assertTrue(stock.state.lot(lot.id) == lot && protectedStacks.get(i).equals(lot.stack)
                                    && count(hunter, lot) == 3 && lot.status == CommerceState.LotStatus.STORED,
                            "Remote, shop-reserved, regionally reserved and foreign-owned originals remain intact");
                }
                helper.assertTrue(remote.stockCountry == geography.remoteCountry() && !press.pressShop.isEmpty()
                                && regional.regionalBid && !foreign.owner.equals(local.owner),
                        "Material debit preserves the original custody and reservation owners");
            } finally { hunter.setPos(originalPosition); }
        }
        helper.succeed();
    }

    private record Geography(int localCountry, int remoteCountry, Vec3 localPosition, Vec3 remotePosition) {}

    private static Geography geography(GameTestHelper helper, HunterEntity hunter) {
        var saved = CountryServer.data(hunter.getServer());
        helper.assertTrue(saved.healthy() && saved.state().countries().size() >= 2,
                "The actual saved country owner supplies two distinct custody locations");
        var local = saved.state().countries().get(0);
        var remote = saved.state().countries().get(1);
        var a = local.bounds(); var b = remote.bounds();
        var localPosition = new Vec3(((double) a.minX() + a.maxX()) / 2, hunter.getY(), ((double) a.minZ() + a.maxZ()) / 2);
        var remotePosition = new Vec3(((double) b.minX() + b.maxX()) / 2, hunter.getY(), ((double) b.minZ() + b.maxZ()) / 2);
        helper.assertTrue(saved.state().countryAt(localPosition.x, localPosition.z) == local.id()
                        && saved.state().countryAt(remotePosition.x, remotePosition.z) == remote.id(),
                "Both custody probes use real points inside their unchanged native geography");
        return new Geography(local.id(), remote.id(), localPosition, remotePosition);
    }

    private static int count(HunterEntity hunter, CommerceState.Lot lot) {
        var stack = ItemStack.parseOptional(hunter.getServer().registryAccess(), lot.stack);
        return stack.is(Items.IRON_INGOT) ? stack.getCount() : 0;
    }

    /** Explicit finite initial material transfer; never add stock after a quote or an active cast. */
    private static final class StockSet implements AutoCloseable {
        final GameTestHelper helper;
        final CommerceState state;
        final List<CommerceState.Lot> lots = new ArrayList<>();
        final List<MonarchMaterialFixture.Scope> scopes = new ArrayList<>();
        final Set<UUID> originals;

        StockSet(GameTestHelper helper, HunterEntity hunter, TestHunters supplier, int count) {
            this.helper = helper;
            var data = HunterSocietySavedData.get(hunter.getServer().overworld());
            var profile = HunterPresenceManager.profileFor(data, hunter);
            var services = SocietyServices.state(hunter.getServer());
            helper.assertTrue(profile != null && data.getHunterProfile(profile.hunterId) == profile && services != null
                            && PowerRuntime.activeCount(hunter) == 0,
                    "Finite fixture materials precede all effects and belong to the original saved Hunter");
            state = services.commerce();
            originals = new HashSet<>();
            state.lots().forEach(lot -> originals.add(lot.id));
            helper.assertTrue(originals.size() + count <= CommerceState.MAX_LOTS,
                    "Disposable initial stock fits the original bounded commerce owner");
            try {
                for (int i = 0; i < count; i++) {
                    var before = new HashSet<UUID>();
                    state.lots().forEach(lot -> before.add(lot.id));
                    scopes.add(MonarchMaterialFixture.prepare(hunter, supplier.player, MonarchTechniques.CREATION_WORKSHOP));
                    var added = state.lots().stream().filter(lot -> !before.contains(lot.id)).toList();
                    helper.assertTrue(added.size() == 1 && added.getFirst().owner.equals(CommerceState.Owner.hunter(profile.hunterId))
                                    && count(hunter, added.getFirst()) == 3,
                            "Exactly one finite original inventory stack transfers into one native owned lot");
                    lots.add(added.getFirst());
                }
            } catch (Throwable failure) { close(); throw failure; }
        }

        @Override public void close() {
            for (int i = scopes.size() - 1; i >= 0; i--) scopes.get(i).close();
            var remaining = new HashSet<UUID>(); state.lots().forEach(lot -> remaining.add(lot.id));
            helper.assertTrue(remaining.equals(originals), "Cleanup removes only exact disposable stock lots and preserves the live commerce owner");
        }
    }
}
