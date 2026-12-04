package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.time.CalendarLocalTime;
import com.huntersandgates.evolution.time.CalendarPreferences;
import com.huntersandgates.evolution.time.CalendarPreferencesServer;
import com.huntersandgates.evolution.time.CalendarPresets;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.society.SocietyPortal;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real authenticated phone commands and original native purchase owners; no production test setters. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCalendarGameTests {
    private static final String BATCH = "huntersgates_calendar_native";

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 120)
    public static void actualPhoneCalendarPreservesClockRejectsStaleEditsAndUsesOriginalOwnerCommands(GameTestHelper helper) throws Exception {
        try (var society = new NativeSocietyCityLifeGameTests.Fixture(helper, false);
             var owner = TestHunters.unawakened(helper); var visitor = TestHunters.unawakened(helper);
             var policy = new OwnerPolicy(owner.player)) {
            var server = owner.player.getServer(); var clock = LivingTimeServer.status(server);
            long gameTime = server.overworld().getGameTime(), dayTime = server.overworld().getDayTime();
            var settings = browse(owner.player, "calendar_settings");
            var row = settings.rows().stream().filter(r -> r.id().startsWith("country:")).findFirst().orElseThrow();
            int country = Integer.parseInt(row.id().split(":")[2]);
            var before = CalendarPreferencesServer.status(server).preferences();
            var forged = SocietyPortal.handle(visitor.player, new SocietyNetwork.Request(2, settings.revision(), SocietyView.Page.SETTINGS, 0,
                    "calendar_offset", row.id(), "120"));
            helper.assertTrue(forged.status().equals("denied") && CalendarPreferencesServer.status(server).preferences().equals(before),
                    "An ordinary connection cannot write a calendar offset even with the authentic visible country target");
            var edit = new SocietyNetwork.Request(3, settings.revision(), SocietyView.Page.SETTINGS, 0, "calendar_offset", row.id(), "120");
            helper.assertTrue(SocietyPortal.handle(owner.player, edit).status().equals("applied")
                    && CalendarPreferencesServer.status(server).preferences().offset(country) == 120, "The actual owner phone action saves the original country ID's offset");
            var edited = CalendarPreferencesServer.status(server).preferences();
            helper.assertTrue(!SocietyPortal.handle(owner.player, edit).status().equals("applied")
                    && CalendarPreferencesServer.status(server).preferences().equals(edited), "Replaying the old visible preference revision cannot rewrite the current policy");
            var after = LivingTimeServer.status(server);
            helper.assertTrue(clock.position().equals(after.position()) && clock.epoch().equals(after.epoch())
                    && clock.settingsRevision() == after.settingsRevision() && gameTime == server.overworld().getGameTime()
                    && dayTime == server.overworld().getDayTime(), "A local offset changes neither clock owner, native elapsed time nor solar progression");

            settings = browse(owner.player, "calendar_settings");
            var noticeTarget = settings.rows().stream().filter(r -> r.id().endsWith(":-1") && r.id().startsWith("notices:")).findFirst().orElseThrow();
            var notice = new SocietyNetwork.Request(4, settings.revision(), SocietyView.Page.SETTINGS, 0, "calendar_notice", noticeTarget.id(), "gathering 12-31 Year-end Gathering");
            helper.assertTrue(SocietyPortal.handle(owner.player, notice).status().equals("applied"), "Owner-authored annual date is accepted through the ordinary phone");
            var overview = SocietyPortal.handle(owner.player, new SocietyNetwork.Request(5, 0, SocietyView.Page.OVERVIEW, 0, "browse", "summary", ""));
            helper.assertTrue(overview.rows().getFirst().id().equals("calendar") && overview.rows().stream().anyMatch(r -> r.title().equals("Year-end Gathering")),
                    "The existing Overview projects the real saved clock and the newly authored worldwide notice");
            wire(helper, overview); wire(helper, browse(owner.player, "calendar_settings"));

            var clockRows = browse(owner.player, "clock");
            var preset = clockRows.rows().stream().filter(r -> r.id().startsWith("preset:") && r.id().endsWith(":20")).findFirst().orElseThrow();
            helper.assertTrue(SocietyPortal.handle(owner.player, new SocietyNetwork.Request(6, clockRows.revision(), SocietyView.Page.SETTINGS, 0,
                    "calendar_preset", preset.id(), "")).status().equals("applied"), "The exact reviewed 20-minute preset calls the original clock configuration path");
            var selected = LivingTimeServer.status(server);
            helper.assertTrue(selected.settings().equals(CalendarPresets.select(20).settings(true)) && selected.position().equals(clock.position())
                    && selected.epoch().equals(clock.epoch()), "Preset selection retains the epoch and exact current position");
            helper.assertTrue(server.getCommands().getDispatcher().execute("hunterclock calendar at " + country, owner.player.createCommandSourceStack()) == 1
                    && server.getCommands().getDispatcher().execute("hunterclock preset 105", owner.player.createCommandSourceStack()) == 1,
                    "Registered owner commands expose the same original saved calendar and exact 105-minute preset");
            wire(helper, browse(owner.player, "clock"));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 160)
    public static void closedCalendarCounterPreservesNativeWalletStockAndWagesBeforeOriginalPurchase(GameTestHelper helper) throws Exception {
        try (var city = new NativeSocietyCityLifeGameTests.Fixture(helper, true);
             var owner = TestHunters.unawakened(helper); var policy = new OwnerPolicy(owner.player)) {
            var server = owner.player.getServer(); owner.state().golds = 1_000;
            owner.player.setPos(Vec3.atCenterOf(city.shop.entrance()));
            policy.offset(0, 0);
            int minute = CalendarLocalTime.at(LivingTimeServer.status(server).position(), 0).minute();
            policy.hours(0, CalendarPreferences.Service.SHOPS, new CalendarPreferences.OpeningWindow(127, (minute + 1) % 1440, (minute + 2) % 1440));
            String unchanged = CityLifeCodec.encode(city.state); long money = PlayerGuildFunds.balance(owner.player);
            helper.assertTrue(CityLifeService.shopOffers(server, city.shop.id()).isEmpty(), "A closed physical counter does not issue a fresh stock offer");
            var rejected = CityLifeService.buyGoods(owner.player, city.shop.id(), "bread", 3);
            helper.assertTrue(!rejected.ok() && rejected.message().contains("closed") && PlayerGuildFunds.balance(owner.player) == money
                    && owner.player.getInventory().countItem(Items.BREAD) == 0 && CityLifeCodec.encode(city.state).equals(unchanged),
                    "Closed admission leaves every original stock, cash, wage, custody and buyer inventory field unchanged");
            policy.hours(0, CalendarPreferences.Service.SHOPS, new CalendarPreferences.OpeningWindow(127, minute, (minute + 1) % 1440));
            var localDate = CalendarLocalTime.at(LivingTimeServer.status(server).position(), 0).date().orElseThrow();
            policy.notice(new CalendarPreferences.AnnualNotice("fixture-holiday", 0, localDate.month().getValue(), localDate.dayOfMonth(), "Counter Holiday", 1));
            var holiday = CityLifeService.buyGoods(owner.player, city.shop.id(), "bread", 3);
            helper.assertTrue(!holiday.ok() && holiday.message().contains("Counter Holiday") && PlayerGuildFunds.balance(owner.player) == money
                    && CityLifeCodec.encode(city.state).equals(unchanged), "An explicit national holiday blocks only prospective purchases before any native settlement");
            policy.removeNotice(0, "fixture-holiday");
            int stock = city.state.business(city.shop.id()).stock().get(CityLifeState.Good.BREAD); long treasury = city.state.totalGold();
            helper.assertTrue(CityLifeService.buyGoods(owner.player, city.shop.id(), "bread", 3).ok()
                    && PlayerGuildFunds.balance(owner.player) == money - 12
                    && owner.player.getInventory().countItem(Items.BREAD) == 3
                    && city.state.business(city.shop.id()).stock().get(CityLifeState.Good.BREAD) == stock - 3
                    && city.state.totalGold() == treasury + 12,
                    "Inside the selected window the unchanged native purchase owner settles exactly three finite items and twelve gold");
        }
        helper.succeed();
    }

    private static SocietyView.Snapshot browse(ServerPlayer player, String section) {
        return SocietyPortal.handle(player, new SocietyNetwork.Request(1, 0, SocietyView.Page.SETTINGS, 0, "browse", section, ""));
    }
    private static void wire(GameTestHelper helper, SocietyView.Snapshot snapshot) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            var packet = new SocietyNetwork.Reply(1, snapshot); SocietyNetwork.Reply.CODEC.encode(buffer, packet);
            helper.assertTrue(packet.equals(SocietyNetwork.Reply.CODEC.decode(buffer)), "Actual phone calendar fields and actions fit the existing bounded wire protocol");
        } finally { buffer.release(); }
    }

    /** Uses ordinary owner operations for setup and restoration; no private clock/cache or preference setters. */
    private static final class OwnerPolicy implements AutoCloseable {
        private final ServerPlayer owner;
        private final MinecraftServer server;
        private final GameProfile previousOwner;
        private final LivingTimeSettings previousClock;
        private final CalendarPreferences previousPreferences;
        OwnerPolicy(ServerPlayer owner) {
            this.owner = owner; server = owner.getServer(); previousOwner = server.getSingleplayerProfile();
            var clock = LivingTimeServer.status(server); var preferences = CalendarPreferencesServer.status(server);
            if (!clock.healthy() || clock.paused() || !preferences.healthy()) throw new IllegalStateException("Calendar fixture requires healthy original owners");
            previousClock = clock.settings(); previousPreferences = preferences.preferences();
            server.setSingleplayerProfile(owner.getGameProfile());
            try { accepted(CalendarPreferencesServer.clockEnabled(owner.createCommandSourceStack(), clock.settingsRevision(), true)); }
            catch (RuntimeException failure) { server.setSingleplayerProfile(previousOwner); throw failure; }
        }
        void offset(int country, int minutes) {
            accepted(CalendarPreferencesServer.offset(owner.createCommandSourceStack(), current().revision(), country, minutes));
        }
        void hours(int country, CalendarPreferences.Service service, CalendarPreferences.OpeningWindow hours) {
            accepted(CalendarPreferencesServer.hours(owner.createCommandSourceStack(), current().revision(), country, service, hours));
        }
        void notice(CalendarPreferences.AnnualNotice notice) {
            accepted(CalendarPreferencesServer.notice(owner.createCommandSourceStack(), current().revision(), notice));
        }
        void removeNotice(int country, String id) {
            accepted(CalendarPreferencesServer.removeNotice(owner.createCommandSourceStack(), current().revision(), country, id));
        }
        private CalendarPreferences current() {
            var current = CalendarPreferencesServer.status(server);
            if (!current.healthy()) throw new IllegalStateException(current.notice());
            return current.preferences();
        }
        private static void accepted(CalendarPreferencesServer.Result result) {
            if (!result.accepted()) throw new IllegalStateException(result.message());
        }
        @Override public void close() {
            try {
                var clock = LivingTimeServer.status(server);
                accepted(CalendarPreferencesServer.clockEnabled(owner.createCommandSourceStack(), clock.settingsRevision(), true));
                for (var notice : current().notices())
                    accepted(CalendarPreferencesServer.removeNotice(owner.createCommandSourceStack(), current().revision(), notice.country(), notice.id()));
                for (var notice : previousPreferences.notices())
                    accepted(CalendarPreferencesServer.notice(owner.createCommandSourceStack(), current().revision(), notice));
                for (var country : CountryServer.data(server).state().countries()) {
                    offset(country.id(), previousPreferences.offset(country.id()));
                    for (var service : CalendarPreferences.Service.values()) hours(country.id(), service, previousPreferences.opening(country.id(), service));
                }
                var restored = LivingTimeServer.apply(owner, LivingTimeServer.status(server).settingsRevision(), previousClock);
                if (!restored.code().equals("applied") && !restored.code().equals("unchanged")) throw new IllegalStateException(restored.message());
            } finally { server.setSingleplayerProfile(previousOwner); }
        }
    }
}
