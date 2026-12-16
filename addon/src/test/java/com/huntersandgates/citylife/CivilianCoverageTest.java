package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.transport.service.TransportCodec;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.citylife.CivilianDispatchTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic hospital, seven measured days after a warm-up day. Each minute is a half-open interval. */
class CivilianCoverageTest {
    private static final int DAY = 1440, WEEK = DAY * 7;
    private record Gap(int from, int until) {
        int length() { return until - from; }
    }
    private record Result(List<Gap> gaps, int uncovered, int longest, int reserved, int paid, int peakFatigue,
                          String savedCity, net.minecraft.nbt.CompoundTag savedTransport) {}

    @Test void limitedStaffWeekIsIdenticalAcrossDailyAndMidCommuteCheckpoints() throws IOException {
        for (int staff : new int[]{1, 3, 6}) {
            Result direct = run(staff, false, false);
            assertEquals(direct, run(staff, true, false));
            assertEquals(5 * staff, direct.paid);
            // Minute offsets from the first measured midnight in this fixture. Adjacent intervals merge.
            var expected = switch (staff) {
                case 1 -> List.of(new Gap(0, 385), new Gap(879, 1839), new Gap(2333, 3270),
                        new Gap(3764, 4696), new Gap(5190, 9034), new Gap(9528, WEEK));
                case 3 -> List.of(new Gap(1366, 1839), new Gap(2333, 3270), new Gap(3764, 4229),
                        new Gap(6161, 6624), new Gap(7598, 8078));
                case 6 -> List.of(new Gap(1366, 1823), new Gap(2333, 3266), new Gap(6161, 6163));
                default -> throw new AssertionError();
            };
            assertEquals(expected, direct.gaps);
            print(staff, direct);
        }
    }

    @Test void urgentReservationsAreNotSimultaneousPostCoverage() throws IOException {
        Result calls = run(1, false, true);
        assertEquals(calls, run(1, true, true));
        Result control = run(1, false, false);
        assertEquals(5 * 120, calls.reserved);
        assertEquals(control.uncovered + calls.reserved, calls.uncovered);
        assertEquals(control.paid, calls.paid);
        assertEquals(11, calls.gaps.size());
        assertEquals(3844, calls.longest);
        assertTrue(calls.peakFatigue > control.peakFatigue);
        print(1, calls);
    }

    private static void print(int staff, Result r) {
        System.out.printf("WEEK staff=%d reserved=%d uncovered=%d longest=%d paid=%d peakTenths=%d gaps=%s%n",
                staff, r.reserved, r.uncovered, r.longest, r.paid, r.peakFatigue, r.gaps);
    }

    private static Result run(int staff, boolean restart, boolean medicalCalls) throws IOException {
        var city = fixture();
        var transit = new TransportState();
        var roster = new ArrayList<UUID>();
        for (int i = 0; i < staff; i++) roster.add(employ(city, i % 3));
        transit.register(route("in", HOME, POST));
        transit.register(route("out", POST, HOME));
        var gaps = new ArrayList<Gap>();
        int open = -1, reserved = 0, wages = 0, peak = 0;
        boolean midTrip = false;
        for (int t = -DAY; t < WEEK; t++) {
            int absolute = 7 * DAY + t;
            var clock = new CivilianShifts(absolute / DAY, absolute % DAY);
            long seconds = absolute * 15L / 2; // 180 real minutes per game day in this fixture
            long nativeCycle = absolute / 160;
            boolean covered = false;
            for (UUID id : roster) {
                Civilian person = city.civilian(id);
                // Controlled two-hour reservation of the only clinician on each staffed day.
                boolean dispatched = medicalCalls && clock.minute() >= 720 && clock.minute() < 840
                        && CivilianDuty.atPost(person);
                CivilianDuty.observe(person, clock, dispatched);
                if (t >= 0) peak = Math.max(peak, person.fatigue.tenths());
                if (dispatched) {
                    if (t >= 0) reserved++;
                    continue;
                }
                if (person.trip != null) {
                    transit.advanceOffscreen(person.trip, seconds);
                    CivilianEmployment.reconcile(city, person, transit.trip(person.trip));
                }
                clock.reviewAttendance(person);
                if (person.trip != null) continue;
                if (clock.working(person, 0)) {
                    if (person.routine != Routine.WORKING) clock.beginCommute(person);
                    if (person.location.equals(HOME)) book(city, transit, person, seconds, "in");
                    if (clock.settle(city, person, nativeCycle, false) && t >= 0) wages++;
                } else if (!CivilianDuty.holdForRelief(city, person, clock, c -> false)) {
                    person.routine = Routine.HOME;
                    if (person.location.equals(POST)) book(city, transit, person, seconds, "out");
                }
                covered |= CivilianDuty.atPost(person);
            }
            if (t < 0) continue;
            if (!covered && open < 0) open = t;
            if (covered && open >= 0) {
                gaps.add(new Gap(open, t));
                open = -1;
            }
            if (restart) {
                boolean travelling = false;
                if (!midTrip) for (var id : roster) travelling |= city.civilian(id).trip != null;
                if (travelling || clock.minute() == 0 || clock.minute() == 750) {
                    city = CityLifeCodec.decode(CityLifeCodec.encode(city));
                    transit = roundTrip(transit);
                    midTrip |= travelling;
                }
            }
        }
        if (open >= 0) gaps.add(new Gap(open, WEEK));
        if (restart) assertTrue(midTrip);
        long escrow = transit.trips().stream().mapToLong(Trip::refundable).sum();
        assertEquals(city.initialCapital(), city.totalGold() + transit.revenue(0) + escrow);
        return new Result(gaps, gaps.stream().mapToInt(Gap::length).sum(),
                gaps.stream().mapToInt(Gap::length).max().orElse(0), reserved, wages, peak,
                CityLifeCodec.encode(city), TransportCodec.encode(transit));
    }

    private static Route route(String id, String from, String to) {
        return new Route(id, from, to, Mode.BUS, 0, 256, 2, 120, 1, ServiceStatus.READY, "fixture", List.of());
    }

    private static void book(CityLifeState city, TransportState transit, Civilian person, long now, String route) {
        var actor = new Actor(ActorKind.CIVILIAN, person.id);
        var id = CityLifeState.identity("week/" + person.id + "/" + now);
        var ticket = transit.book(id, actor, Purpose.COMMUTE, List.of(transit.route(route)), now, "");
        assertTrue(city.spendCivilian(person.id, ticket.paid()));
        person.destination = ticket.destination();
        person.trip = ticket.id();
    }
}
