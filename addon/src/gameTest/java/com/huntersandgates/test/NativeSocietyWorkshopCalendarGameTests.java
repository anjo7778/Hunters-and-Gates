package com.huntersandgates.test;

import com.huntersandgates.evolution.time.CalendarLocalTime;
import com.huntersandgates.evolution.time.CalendarPreferences;
import com.huntersandgates.evolution.time.CalendarPreferencesSavedData;
import com.huntersandgates.evolution.time.CalendarPreferencesServer;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Original paid stock and native machinery; only prospective admissions follow local hours. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyWorkshopCalendarGameTests {
    @GameTest(template = "empty", batch = "equipment_workshop_calendar", timeoutTicks = 2400)
    public static void actualWorkshopHoursDeferNewWorkButPreserveAcceptedNativeCustodyThroughClosing(GameTestHelper helper) throws Exception {
        helper.assertTrue(ModList.get().isLoaded("slrforge") && ModList.get().isLoaded("hunter_society"),
                "The actual pinned Society and Forgeworks providers are required");
        var run = new Run(helper);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { run.close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { run.close(); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { run.close(); }
        });
        helper.onEachTick(() -> {
            if (run.closed) return;
            try { run.observe(); }
            catch (Exception | Error failure) {
                run.close();
                if (failure instanceof RuntimeException runtime) throw runtime;
                if (failure instanceof Error error) throw error;
                throw new IllegalStateException("Native workshop calendar observation failed", failure);
            }
        });
    }

    private static final class Run implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyWorkshopSchedulerGameTests.Fixture f;
        NativeSocietyCalendarGameTests.OwnerPolicy policy;
        int phase;
        boolean closed;

        Run(GameTestHelper helper) throws Exception {
            this.helper = helper;
            // The calendar checks the real world seed, so this controlled city
            // fixture uses that seed instead of the older fixture's fixed 606.
            f = new NativeSocietyWorkshopSchedulerGameTests.Fixture(helper, helper.getLevel().getSeed());
            try {
                policy = new NativeSocietyCalendarGameTests.OwnerPolicy(f.seller.player);
                policy.offset(0, 0);
                setHours(false);
                phoneAndNativeReopen();
            } catch (Exception | Error failure) { close(); throw failure; }
        }

        void setHours(boolean open) {
            int minute = CalendarLocalTime.at(LivingTimeServer.status(f.server).position(), 0).minute();
            var window = new CalendarPreferences.OpeningWindow(127,
                    open ? minute : (minute + 600) % 1440, (minute + (open ? 300 : 660)) % 1440);
            var clock = LivingTimeServer.status(f.server);
            policy.hours(0, CalendarPreferences.Service.WORKSHOPS, window);
            helper.assertTrue(clock.equals(LivingTimeServer.status(f.server)),
                    "A new workshop shift changes no native clock field or elapsed time");
            helper.assertTrue(CalendarPreferencesServer.opening(f.server, 0, CalendarPreferences.Service.WORKSHOPS).open() == open,
                    "The original local calendar admits exactly the selected workshop start window");
        }

        void observe() throws Exception {
            f.observe();
            if (f.closed) { close(); return; }
            if (closed) return;
            long elapsed = f.level.getGameTime() - f.started;
            if (phase == 0) {
                var stock = f.commerce.toTag();
                helper.assertTrue(!CalendarPreferencesServer.opening(f.server, 0, CalendarPreferences.Service.WORKSHOPS).open()
                                && f.level.getBlockState(f.station).isAir() && f.level.getBlockState(f.pylon).isAir()
                                && List.of("workshop_jobs", "workshop_transfers", "workshop_captures", "workshop_closed", "workshop_fuel")
                                        .stream().noneMatch(stock::contains)
                                && f.commerce.productionEvidence(f.production).isEmpty()
                                && f.smith.marketGold == f.walletAfterPurchase && PlayerGuildFunds.balance(f.seller.player) == 503,
                        "Closed hours let ordinary native ticks run without furnishing, refueling, reservation, machining or duplicate payments");
                for (var original : f.originals) {
                    var current = f.commerce.lot(original.id);
                    helper.assertTrue(current == original && current.status == CommerceState.LotStatus.STORED
                                    && current.owner.equals(CommerceState.Owner.hunter(f.smith.hunterId))
                                    && ItemStack.matches(ItemStack.parseOptional(f.level.registryAccess(), current.stack),
                                            f.originalStacks.get(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(
                                                    ItemStack.parseOptional(f.level.registryAccess(), current.stack).getItem()).toString())),
                            "Every paid original unit remains with its exact native warehouse owner throughout closing time");
                }
                if (elapsed >= 260) {
                    helper.assertTrue(f.enabled, "The production scheduler has genuinely run while the selected calendar window is closed");
                    setHours(true); phase = 1;
                }
            } else if (phase == 1 && f.job != null) {
                // This original reservation now owns its exact stock. Closing
                // the start window cannot withdraw its permission to settle.
                setHours(false); phase = 2;
                phoneAndNativeReopen();
                System.out.println("HG_WORKSHOP_CALENDAR_ACCEPTED job=" + f.job + " worker=" + f.smith.hunterId
                        + " body=" + f.actor.getUUID() + " gameTime=" + f.level.getGameTime() + " newStartsClosed=true");
            } else if (phase == 2) {
                helper.assertTrue(!CalendarPreferencesServer.opening(f.server, 0, CalendarPreferences.Service.WORKSHOPS).open(),
                        "Original accepted machinery, capture and settlement continue while new workshop operations remain closed");
            }
        }

        void phoneAndNativeReopen() throws Exception {
            var settings = SocietyPortal.handle(f.seller.player, new SocietyNetwork.Request(1, 0, SocietyView.Page.SETTINGS, 0,
                    "browse", "calendar_settings", ""));
            var row = settings.rows().stream().filter(item -> item.id().startsWith("workshops:") && item.id().endsWith(":0"))
                    .findFirst().orElseThrow();
            helper.assertTrue(row.lines().size() <= 5 && row.actions().stream().anyMatch(action -> action.verb().equals("calendar_workshops")),
                    "The original bounded owner phone exposes the precise workshop shift action");
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), f.level.registryAccess());
            try {
                var packet = new SocietyNetwork.Reply(1, settings); SocietyNetwork.Reply.CODEC.encode(buffer, packet);
                helper.assertTrue(packet.equals(SocietyNetwork.Reply.CODEC.decode(buffer)), "The complete original phone packet retains the new bounded workshop row");
            } finally { buffer.release(); }
            var expected = CalendarPreferencesServer.status(f.server).preferences();
            f.level.getDataStorage().save();
            IOUtilities.waitUntilIOWorkerComplete();
            var file = ((WorkshopDataStorageAccessor) (Object) f.level.getDataStorage()).huntersgates$dataFile(CalendarPreferencesSavedData.NAME);
            var actual = NbtIo.readCompressed(file.toPath(), NbtAccounter.create(4 * 1024 * 1024)).getCompound("data");
            var reopened = CalendarPreferencesSavedData.load(actual, f.level.registryAccess());
            helper.assertTrue(actual.getInt("schema") == 2 && reopened.healthy(f.level.getSeed()) && expected.equals(reopened.state()),
                    "The actual native calendar file reopens with the same local shift and country identity");
        }

        @Override public void close() {
            if (closed) return; closed = true;
            try { if (policy != null) policy.close(); }
            finally { f.close(); }
        }
    }
    private NativeSocietyWorkshopCalendarGameTests() {}
}
