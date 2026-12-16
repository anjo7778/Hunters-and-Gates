package com.huntersandgates.citylife;

import com.google.gson.Gson;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.citylife.CityLifeState.Owner;
import com.huntersandgates.citylife.CityLifeState.Position;
import com.huntersandgates.citylife.TemplateCommission.*;
import com.huntersandgates.citylife.TemplatePlot.Bounds;
import com.huntersandgates.citylife.TemplatePlot.Cell;
import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.integration.WorldClockDomains.Calendar;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class TemplateCommissionTest implements Site, Orders {
    @TempDir Path work;
    final UUID buyer = UUID.randomUUID(), epoch = UUID.randomUUID();
    final String deed = "f/0/0/house/0", plan = "a".repeat(64);
    final Bounds box = new Bounds(new Position(0,66,0),new Position(15,83,15));
    final Position door = new Position(7,71,0), street = new Position(7,71,-1);
    TemplatePlot plot = new TemplatePlot(deed,"Home",0,0,plan,"b".repeat(64),FacilityKind.HOUSE,
            "modern_furnished_v4",box,box,door,street);
    Terms terms = new Terms(500,100,2000);
    CityLifeState city = new CityLifeState();
    Order saved;
    Phase interrupt;
    Effect evidence = Effect.UNKNOWN;
    boolean loaded = true, access = true, underground = true, lateEdit, lateSale;
    int charges, refunds, stages, homes, reads;
    final Map<Position,Cell> changes = new HashMap<>();

    TemplateCommissionTest() {
        city.bind(plan);
        city.registerFacility(deed,"HOUSE",0,0,"Home");
        var p = city.property(deed);
        p.owner = Owner.player(buyer);
        p.listed = false;
        p.version++;
    }

    @Override public Order find(UUID id) { return saved; }
    @Override public boolean replace(Order prior, Order next) {
        if (!Objects.equals(saved,prior) || next.phase() == interrupt) return false;
        saved = next;
        if (lateSale && next.phase() == Phase.CHARGING) city.property(deed).version++;
        if (lateEdit && next.phase() == Phase.PLACING) changes.put(box.high(),Cell.PLAYER_EDIT);
        return true;
    }
    @Override public Effect evidence(Order claim) { return evidence; }
    @Override public TemplatePlot reviewed(String id) { return plot; }
    @Override public boolean loaded(TemplatePlot p) { return loaded; }
    @Override public boolean accessible(TemplatePlot p) { return access; }
    @Override public boolean undergroundClear(TemplatePlot p) { return underground; }
    @Override public Terms catalogue(TemplatePlot p) { return terms; }
    @Override public Cell cell(UUID id, int x, int y, int z) {
        reads++;
        return changes.getOrDefault(new Position(x,y,z),Cell.VACANT);
    }
    @Override public Effect place(Order claim) {
        assertEquals(saved,claim);
        assertTrue(loaded && access && underground);
        if (claim.phase() == Phase.STAGING) {
            stages++;
            changes.put(box.low(),Cell.OWN_MARKER);
        } else {
            assertEquals(Phase.PLACING,claim.phase());
            homes++;
        }
        return Effect.APPLIED;
    }

    Calendar time(long units) { return new Calendar(epoch,1,CalendarPosition.fromNativeDayTime(units)); }
    UUID quote() {
        return TemplateCommission.quote(this,this,city,time(23000),buyer,deed).orElseThrow().id();
    }
    void buy(UUID id) {
        TemplateCommission.confirm(this,this,city,time(23001),id,buyer,claim -> {
            assertEquals(500,claim.terms().gold());
            charges++;
            return true;
        });
    }
    void advance(long now) { TemplateCommission.advance(this,this,city,time(now),saved.id(),false); }
    void cancel(UUID actor) {
        TemplateCommission.cancel(this,saved.id(),actor,claim -> {
            assertEquals(500,claim.terms().gold());
            refunds++;
            return true;
        });
    }
    void reload() throws Exception {
        var orders = work.resolve("project.json");
        var deeds = work.resolve("city.json");
        Files.writeString(orders,new Gson().toJson(saved));
        Files.writeString(deeds,CityLifeCodec.encode(city));
        saved = new Gson().fromJson(Files.readString(orders),Order.class);
        city = CityLifeCodec.decode(Files.readString(deeds));
    }

    @Test void stagedHouseKeepsDatesPriceIdentityAndOwnershipWhileUnloaded() throws Exception {
        var id = quote();
        assertEquals(23100,saved.start());
        assertEquals(25100,saved.due());
        buy(id);
        buy(id);
        advance(23099);
        assertEquals(0,stages);
        advance(23100);
        advance(23101);
        assertEquals(1,stages);
        loaded = false;
        int before = reads;
        reload();
        terms = new Terms(900,100,4000);
        advance(25100);
        assertEquals(before,reads);
        assertEquals(Phase.STAGED,saved.phase());
        loaded = true;
        TemplateCommission.advance(this,this,city,null,id,false);
        assertEquals(0,homes);
        var faster = new Calendar(epoch,2,time(25101).position());
        TemplateCommission.advance(this,this,city,faster,id,false);
        reload();
        advance(30000);
        cancel(buyer);
        assertEquals(id,saved.id());
        assertEquals(Phase.COMPLETED,saved.phase());
        assertEquals(1,charges);
        assertEquals(1,homes);
        assertEquals(0,refunds);
        assertTrue(city.property(deed).mayManage(buyer));
    }

    @Test void noUnreviewedUndersizedOccupiedOrUnauthorizedStart() {
        var original = plot;
        plot = null;
        assertTrue(TemplateCommission.quote(this,this,city,time(1),buyer,deed).isEmpty());
        plot = new TemplatePlot(deed,"Home",0,0,plan,original.approval(),original.kind(),original.template(),
                new Bounds(new Position(1,66,0),box.high()),box,door,street);
        assertTrue(TemplateCommission.quote(this,this,city,time(1),buyer,deed).isEmpty());
        var lowRoof = new Bounds(box.low(),new Position(15,82,15));
        plot = new TemplatePlot(deed,"Home",0,0,plan,original.approval(),original.kind(),original.template(),
                box,lowRoof,door,street);
        assertTrue(TemplateCommission.quote(this,this,city,time(1),buyer,deed).isEmpty());
        plot = original;
        assertTrue(TemplateCommission.quote(this,this,city,time(1),UUID.randomUUID(),deed).isEmpty());
        changes.put(box.high(),Cell.OWN_MARKER);
        assertTrue(TemplateCommission.quote(this,this,city,time(1),buyer,deed).isEmpty());
        changes.clear();
        var id = quote();
        assertTrue(TemplateCommission.quote(this,this,city,time(23000),buyer,deed).isEmpty());
        changes.put(door,Cell.PLAYER_EDIT);
        buy(id);
        assertEquals(Phase.CANCELLED,saved.phase());
        assertEquals(0,charges);
    }

    @Test void expireUnpaidReservationAndRecheckTermsAndRightsOnClaim() {
        var id = quote();
        TemplateCommission.confirm(this,this,city,time(23001),id,UUID.randomUUID(),
                claim -> fail("Another player cannot pay this order"));
        assertEquals(Phase.QUOTED,saved.phase());
        advance(23101);
        assertEquals(Phase.CANCELLED,saved.phase());
        buy(id);
        assertEquals(0,charges);

        var changed = new TemplateCommissionTest();
        var old = changed.quote();
        changed.terms = new Terms(700,100,2000);
        changed.buy(old);
        assertEquals(Phase.CANCELLED,changed.saved.phase());
        assertEquals(0,changed.charges);

        var sold = new TemplateCommissionTest();
        sold.lateSale = true;
        sold.buy(sold.quote());
        assertEquals(Phase.CANCELLED,sold.saved.phase());
        assertEquals(0,sold.charges);
    }

    @Test void recheckEntireReservationAfterReloadBeforeAnyWrite() throws Exception {
        for (int fault=0; fault<12; fault++) {
            var f = new TemplateCommissionTest();
            f.work = work;
            var id = f.quote();
            f.buy(id);
            f.reload();
            var p = f.city.property(deed);
            switch (fault) {
                case 0 -> f.access = false;
                case 1 -> f.underground = false;
                case 2 -> f.changes.put(box.low(),Cell.INFRASTRUCTURE);
                case 3 -> f.changes.put(box.high(),Cell.PLAYER_EDIT);
                case 4 -> f.changes.put(door,Cell.OCCUPIED);
                case 5 -> p.owner = Owner.player(UUID.randomUUID());
                case 6 -> p.version++;
                case 7 -> p.renter = UUID.randomUUID();
                case 8 -> f.city.infrastructureFingerprint = "e".repeat(64);
                case 9 -> f.plot = null;
                case 10 -> f.lateEdit = true;
                case 11 -> f.plot = new TemplatePlot(deed,"Home",0,0,plan,"f".repeat(64),
                        plot.kind(),plot.template(),box,box,door,street);
            }
            f.advance(26000);
            assertEquals(Phase.PAUSED,f.saved.phase(),"fault " + fault);
            var protectedCells = Map.copyOf(f.changes);
            f.advance(27000);
            f.cancel(UUID.randomUUID());
            assertEquals(0,f.refunds);
            f.cancel(f.buyer);
            f.cancel(f.buyer);
            f.buy(id);
            assertEquals(Phase.CANCELLED,f.saved.phase());
            assertEquals(1,f.refunds);
            assertEquals(1,f.charges);
            assertEquals(0,f.stages+f.homes);
            assertEquals(protectedCells,f.changes);
        }
    }

    @Test void revalidateAfterPausedSiteAndNeverAdvanceAcrossEpochs() {
        var id = quote();
        buy(id);
        changes.put(box.high(),Cell.UNLOADED);
        advance(25100);
        assertEquals(Phase.SCHEDULED,saved.phase());
        changes.clear();
        var other = new Calendar(UUID.randomUUID(),1,time(25100).position());
        TemplateCommission.advance(this,this,city,other,id,false);
        advance(25100);
        assertEquals(Phase.PAUSED,saved.phase());
        access = false;
        TemplateCommission.advance(this,this,city,time(25100),id,true);
        assertEquals(0,homes);
        access = true;
        TemplateCommission.advance(this,this,city,time(25100),id,true);
        assertEquals(1,homes);
        assertEquals(0,stages);
        assertEquals(1,charges);
    }

    @Test void lostAcknowledgementsNeverRepeatDebitOrPlacement() throws Exception {
        var id = quote();
        interrupt = Phase.SCHEDULED;
        buy(id);
        reload();
        interrupt = null;
        buy(id);
        TemplateCommission.recover(this,id);
        assertEquals(Phase.CHARGING,saved.phase());
        evidence = Effect.APPLIED;
        TemplateCommission.recover(this,id);
        interrupt = Phase.COMPLETED;
        advance(25100);
        reload();
        interrupt = null;
        advance(26000);
        cancel(buyer);
        assertEquals(Phase.PLACING,saved.phase());
        TemplateCommission.recover(this,id);
        assertEquals(Phase.COMPLETED,saved.phase());
        assertEquals(1,charges);
        assertEquals(1,homes);
        assertEquals(0,refunds);
    }

    @Test void unpaidRefundCannotResumeAndAmbiguousRefundCannotRepeat() throws Exception {
        var id = quote();
        buy(id);
        TemplateCommission.cancel(this,id,buyer,claim -> false);
        assertEquals(Phase.REFUND_DUE,saved.phase());
        TemplateCommission.advance(this,this,city,time(27000),id,true);
        assertEquals(0,homes);
        interrupt = Phase.CANCELLED;
        cancel(buyer);
        reload();
        interrupt = null;
        cancel(buyer);
        TemplateCommission.recover(this,id);
        assertEquals(Phase.REFUNDING,saved.phase());
        evidence = Effect.APPLIED;
        TemplateCommission.recover(this,id);
        cancel(buyer);
        assertEquals(Phase.CANCELLED,saved.phase());
        assertEquals(1,refunds);
    }
}
