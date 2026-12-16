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
    Phase interrupt, unloadDuring;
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
        if (next.phase() == Phase.CHARGING && onCharge != null) onCharge.run();
        if (lateSale && next.phase() == Phase.CHARGING) city.property(deed).version++;
        if (lateEdit && next.phase() == Phase.PLACING) changes.put(box.high(),Cell.PLAYER_EDIT);
        return true;
    }
    @Override public boolean ready(Order claim) { return claim.equals(saved); }
    @Override public Effect evidence(Order claim) { return evidence; }
    @Override public TemplatePlot reviewed(String id) { return plot; }
    @Override public boolean loaded(TemplatePlot p) { return loaded; }
    @Override public boolean accessible(TemplatePlot p) { return access; }
    @Override public boolean undergroundClear(TemplatePlot p) { return underground; }
    @Override public Terms catalogue(TemplatePlot p) { return terms; }
    @Override public Cell cell(UUID id, int x, int y, int z) {
        reads++;
        var cell = new Position(x,y,z);
        if (unloadDuring != null && saved.phase() == unloadDuring && cell.equals(box.high()))
            return Cell.UNLOADED;
        return changes.getOrDefault(cell,Cell.VACANT);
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

    final UUID request = UUID.randomUUID();
    TemplatePlot needed;
    Runnable onCharge;
    int publicChanges;

    @Override public boolean requested(UUID id, TemplatePlot candidate, Terms price) {
        return request.equals(id) && candidate.equals(needed) && price.equals(terms);
    }
    void publicLot() {
        var lot = city.property(deed);
        lot.owner = Owner.publicOwner(lot.country());
        lot.version++;
        needed = plot;
    }
    java.util.Optional<Order> commission() {
        return TemplateCommission.commission(this,this,city,time(23000),request,deed,() -> publicChanges++);
    }

    @Test void publicDemandRequiresSuitableUnreservedVacantLandAndAvailableFunds() {
        long funds = city.publicBalance(0);
        needed = plot;
        assertTrue(commission().isEmpty(),"private deed");
        publicLot();
        var approved = plot;
        needed = null;
        assertTrue(commission().isEmpty(),"no local demand");
        needed = approved;
        plot = null;
        assertTrue(commission().isEmpty(),"unreviewed roadside");
        plot = new TemplatePlot(deed,"Home",0,0,plan,"c".repeat(64),approved.kind(),
                approved.template(),box,box,door,street);
        assertTrue(commission().isEmpty(),"review differs from the one requested");
        plot = approved;
        var lot = city.property(deed);
        lot.listed = true;
        assertTrue(commission().isEmpty());
        lot.listed = false;
        lot.guests.add(buyer);
        assertTrue(commission().isEmpty());
        lot.guests.clear();
        lot.renter = buyer;
        assertTrue(commission().isEmpty());
        lot.renter = null;
        underground = false;
        assertTrue(commission().isEmpty());
        underground = true;
        for (var cell : java.util.List.of(Cell.INFRASTRUCTURE,Cell.PLAYER_EDIT,Cell.OCCUPIED)) {
            changes.put(box.low(),cell);
            assertTrue(commission().isEmpty());
            assertEquals(cell,changes.get(box.low()));
        }
        changes.clear();
        terms = new Terms(funds+1,100,2000);
        assertTrue(commission().isEmpty());
        assertNull(saved);
        assertEquals(funds,city.publicBalance(0));
        assertEquals(0,publicChanges+stages+homes);
    }

    private TemplatePlot withHome(String id, String template) {
        return new TemplatePlot(id,"Home",0,0,plan,plot.approval(),FacilityKind.HOUSE,
                template,box,box,door,street);
    }

    @Test void aRegisteredHouseholdStillOccupiesItsDeedWithoutActiveGuestKeys() {
        String occupied = "f/0/0/house/1";
        city.registerFacility(occupied,"HOUSE",0,0,"Home");
        var household = city.households().iterator().next();
        assertEquals(occupied,household.home());
        var lot = city.property(occupied);
        lot.owner = Owner.publicOwner(0);
        lot.guests.clear();
        lot.version++;
        city = CityLifeCodec.decode(CityLifeCodec.encode(city));
        var original = plot;
        needed = plot = withHome(occupied,original.template());
        long funds = city.publicBalance(0);
        assertTrue(TemplateCommission.commission(this,this,city,time(23000),request,occupied,
                () -> publicChanges++).isEmpty(),"a household still lives here");
        assertNull(saved);
        assertEquals(funds,city.publicBalance(0));
        assertEquals(0,publicChanges);
        assertEquals(0,reads);
        city.property(occupied).owner = Owner.player(buyer);
        assertTrue(TemplateCommission.quote(this,this,city,time(23000),buyer,occupied).isEmpty());
        plot = original;
        publicLot();
        assertEquals(Phase.SCHEDULED,commission().orElseThrow().phase(),"nearby vacant deed");
        assertEquals(household,city.households().iterator().next());
    }

    @Test void aHouseholdAssignedAfterStagingProtectsItsHomeAcrossReload() throws Exception {
        publicLot();
        long funds = city.publicBalance(0);
        var order = commission().orElseThrow();
        advance(order.start());
        UUID family = UUID.randomUUID(), member = UUID.randomUUID();
        city.households.put(family,new CityLifeState.Household(family,deed,java.util.List.of(member)));
        city.civilians.put(member,new CityLifeState.Civilian(member,family,"Resident",deed,0,0,31,
                CityLifeState.Job.CLERK,0));
        reload();
        assertEquals(order.version(),city.property(deed).version());
        advance(order.due());
        assertEquals(Phase.PAUSED,saved.phase());
        TemplateCommission.advance(this,this,city,time(order.due()+1),request,true);
        assertEquals(0,homes);
        assertEquals(Cell.OWN_MARKER,changes.get(box.low()));
        TemplateCommission.cancelMunicipal(this,city,request,() -> publicChanges++);
        assertEquals(Phase.CANCELLED,saved.phase());
        assertEquals(funds,city.publicBalance(0));
        assertEquals(deed,city.civilian(member).home());
    }

    @Test void unsupportedCatalogueCannotReserveEvenWhenReviewAndRequestAgree() {
        publicLot();
        needed = plot = withHome(deed,"retired_home");
        long funds = city.publicBalance(0);
        assertTrue(commission().isEmpty());
        assertNull(saved);
        assertEquals(funds,city.publicBalance(0));
        assertEquals(0,publicChanges);
        assertEquals(0,reads);
    }

    @Test void aRetiredTemplateCanStillBeLoadedAndRefundedWithoutPlacement() throws Exception {
        publicLot();
        long funds = city.publicBalance(0);
        var paid = commission().orElseThrow();
        plot = withHome(deed,"retired_home");
        saved = new Order(paid.id(),paid.buyer(),plot,paid.version(),paid.terms(),
                paid.epoch(),paid.quoted(),paid.phase(),paid.revision(),true);
        reload();
        advance(paid.due());
        assertEquals(Phase.PAUSED,saved.phase());
        assertEquals(0,homes);
        TemplateCommission.cancelMunicipal(this,city,request,() -> publicChanges++);
        assertEquals(Phase.CANCELLED,saved.phase());
        assertEquals(funds,city.publicBalance(0));
    }

    @Test void aStaleDemandQuoteCannotTurnIntoASecondChoiceOnReplay() throws Exception {
        publicLot();
        interrupt = Phase.CHARGING;
        assertEquals(Phase.QUOTED,commission().orElseThrow().phase());
        reload();
        interrupt = null;
        needed = null;
        assertEquals(Phase.CANCELLED,commission().orElseThrow().phase());
        needed = plot;
        assertEquals(Phase.CANCELLED,commission().orElseThrow().phase());
        assertEquals(0,publicChanges);
        assertEquals(0,city.externalOutflow());
    }

    @Test void publicRequestCannotTakeAPlayerReservationEvenAfterTheDeedChanges() throws Exception {
        UUID id = quote();
        var playerOrder = saved;
        publicLot();
        reload();
        assertTrue(commission().isEmpty());
        assertTrue(TemplateCommission.commission(this,this,city,time(23000),id,deed,() -> fail()).isEmpty());
        TemplateCommission.cancelMunicipal(this,city,id,() -> fail());
        assertEquals(playerOrder,saved);
        assertEquals(0,city.externalOutflow());
        var legacy = new Gson().toJsonTree(playerOrder).getAsJsonObject();
        legacy.remove("municipal");
        assertEquals(playerOrder,new Gson().fromJson(legacy,Order.class));
    }

    @Test void publicDemandIsRecheckedAfterTheChargeClaim() {
        publicLot();
        onCharge = () -> needed = null;
        assertEquals(Phase.CANCELLED,commission().orElseThrow().phase());
        assertEquals(0,city.externalOutflow());
        assertEquals(0,publicChanges);
    }

    @Test void otherSpendingDuringReservationCannotOverdrawTheTreasury() {
        publicLot();
        long spent = city.publicBalance(0)-terms.gold()+1;
        onCharge = () -> assertTrue(city.spendPublic(0,spent));
        assertEquals(Phase.CANCELLED,commission().orElseThrow().phase());
        assertEquals(terms.gold()-1,city.publicBalance(0));
        assertEquals(spent,city.externalOutflow());
        assertEquals(0,publicChanges);
    }

    @Test void aNewPlayerRightBlocksFinalPlacementAndDoesNotRedirectTheRefund() throws Exception {
        publicLot();
        long funds = city.publicBalance(0);
        assertEquals(Phase.SCHEDULED,commission().orElseThrow().phase());
        advance(saved.start());
        reload();
        var lot = city.property(deed);
        lot.owner = Owner.player(buyer);
        lot.version++;
        advance(saved.due());
        assertEquals(Phase.PAUSED,saved.phase());
        assertEquals(0,homes);
        assertEquals(Cell.OWN_MARKER,changes.get(box.low()));
        interrupt = Phase.CANCELLED;
        TemplateCommission.cancelMunicipal(this,city,request,() -> publicChanges++);
        assertEquals(Phase.REFUNDING,saved.phase());
        reload();
        interrupt = null;
        TemplateCommission.cancelMunicipal(this,city,request,() -> fail());
        assertEquals(Phase.REFUNDING,saved.phase());
        evidence = Effect.APPLIED;
        TemplateCommission.recover(this,request);
        assertEquals(Phase.CANCELLED,saved.phase());
        assertEquals(2,publicChanges);
        assertEquals(funds,city.publicBalance(0));
        assertEquals(Owner.player(buyer),city.property(deed).owner());
    }

    @Test void restartFromPublicQuoteOrUncertainDebitNeverPaysTwice() throws Exception {
        publicLot();
        long funds = city.publicBalance(0);
        interrupt = Phase.CHARGING;
        var quote = commission().orElseThrow();
        assertTrue(quote.municipal());
        assertEquals(Phase.QUOTED,quote.phase());
        TemplateCommission.confirm(this,this,city,time(23000),request,quote.buyer(),claim -> fail());
        TemplateCommission.cancel(this,request,quote.buyer(),claim -> fail());
        assertEquals(quote,saved);
        reload();
        interrupt = Phase.SCHEDULED;
        assertEquals(Phase.CHARGING,commission().orElseThrow().phase());
        assertEquals(funds-500,city.publicBalance(0));
        reload();
        interrupt = null;
        TemplateCommission.recover(this,request);
        assertEquals(Phase.CHARGING,commission().orElseThrow().phase());
        evidence = Effect.APPLIED;
        TemplateCommission.recover(this,request);
        assertEquals(Phase.SCHEDULED,commission().orElseThrow().phase());
        assertEquals(1,publicChanges);
        assertEquals(500,city.externalOutflow());
        assertEquals(funds-500,city.publicBalance(0));
    }

    @Test void editedPublicSitePausesAndSettlesOnlyToItsOriginalTreasury() throws Exception {
        publicLot();
        long funds = city.publicBalance(0);
        assertEquals(Phase.SCHEDULED,commission().orElseThrow().phase());
        loaded = false;
        advance(26000);
        reload();
        loaded = true;
        lateEdit = true;
        advance(26000);
        assertEquals(Phase.PAUSED,saved.phase());
        assertEquals(Cell.PLAYER_EDIT,changes.get(box.high()));
        assertEquals(0,homes+stages);
        TemplateCommission.cancel(this,request,saved.buyer(),claim -> fail());
        assertEquals(Phase.PAUSED,saved.phase());
        TemplateCommission.cancelMunicipal(this,city,request,() -> publicChanges++);
        reload();
        TemplateCommission.cancelMunicipal(this,city,request,() -> fail());
        assertEquals(Phase.CANCELLED,commission().orElseThrow().phase());
        assertEquals(2,publicChanges);
        assertEquals(funds,city.publicBalance(0));
        assertEquals(500,city.externalInflow());
        assertEquals(500,city.externalOutflow());
        assertEquals(Cell.PLAYER_EDIT,changes.get(box.high()));
    }

    @Test void publicHouseKeepsItsSingleApprovalPaymentAndDeadlineAfterUnload() throws Exception {
        publicLot();
        long funds = city.publicBalance(0);
        var order = commission().orElseThrow();
        assertEquals(Phase.SCHEDULED,order.phase());
        assertEquals(request,order.id());
        assertEquals(25100,order.due());
        advance(order.start());
        assertEquals(Phase.STAGED,saved.phase());
        loaded = false;
        advance(order.due());
        reload();
        assertEquals(Phase.STAGED,commission().orElseThrow().phase());
        loaded = true;
        advance(order.due());
        reload();
        advance(order.due()+1);
        assertEquals(Phase.COMPLETED,commission().orElseThrow().phase());
        assertEquals(Owner.publicOwner(0),city.property(deed).owner());
        assertEquals(request,saved.id());
        assertEquals(order.plot(),saved.plot());
        assertEquals(1,stages);
        assertEquals(1,homes);
        assertEquals(1,publicChanges);
        assertEquals(funds-500,city.publicBalance(0));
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

    @Test void unloadDuringClaimWaitsForReloadWithoutRepeatingStageOrCharge() throws Exception {
        var id = quote();
        buy(id);
        unloadDuring = Phase.STAGING;
        advance(23100);
        assertEquals(Phase.SCHEDULED,saved.phase());
        assertEquals(0,stages);
        reload();
        unloadDuring = null;
        advance(23101);
        assertEquals(1,stages);

        unloadDuring = Phase.PLACING;
        advance(25100);
        assertEquals(Phase.STAGED,saved.phase());
        assertEquals(0,homes);
        loaded = false;
        reload();
        unloadDuring = null;
        advance(26000);
        loaded = true;
        advance(27000);
        reload();
        advance(28000);
        buy(id);
        assertEquals(Phase.COMPLETED,saved.phase());
        assertEquals(id,saved.id());
        assertEquals(25100,saved.due());
        assertEquals(1,charges);
        assertEquals(1,stages);
        assertEquals(1,homes);
    }

    @Test void waitingPlacementRechecksEditsAndApprovalBeforeAnyAutomaticRetry() throws Exception {
        for (boolean edited : new boolean[]{true,false}) {
            var f = new TemplateCommissionTest();
            f.work = work;
            var id = f.quote();
            f.buy(id);
            f.unloadDuring = Phase.PLACING;
            f.advance(25100);
            assertEquals(Phase.SCHEDULED,f.saved.phase());
            f.reload();
            f.unloadDuring = null;
            if (edited) f.changes.put(box.high(),Cell.PLAYER_EDIT);
            else f.plot = null;
            var protectedCells = Map.copyOf(f.changes);
            f.advance(26000);
            assertEquals(Phase.PAUSED,f.saved.phase());
            f.reload();
            f.advance(27000);
            TemplateCommission.advance(f,f,f.city,f.time(27000),id,true);
            assertEquals(Phase.PAUSED,f.saved.phase());
            assertEquals(0,f.homes+f.stages);
            assertEquals(protectedCells,f.changes);
            f.cancel(f.buyer);
            f.cancel(f.buyer);
            assertEquals(id,f.saved.id());
            assertEquals(Phase.CANCELLED,f.saved.phase());
            assertEquals(1,f.charges);
            assertEquals(1,f.refunds);
        }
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

    @Test void failedWaitCheckpointKeepsTheClaimAndCannotBypassAnExplicitPause() throws Exception {
        var id = quote();
        buy(id);
        unloadDuring = Phase.PLACING;
        interrupt = Phase.SCHEDULED;
        advance(25100);
        reload();
        interrupt = null;
        unloadDuring = null;
        TemplateCommission.recover(this,id);
        advance(26000);
        assertEquals(Phase.PLACING,saved.phase());
        assertEquals(0,homes);

        evidence = Effect.NONE;
        TemplateCommission.recover(this,id);
        assertEquals(Phase.PAUSED,saved.phase());
        unloadDuring = Phase.PLACING;
        TemplateCommission.advance(this,this,city,time(27000),id,true);
        reload();
        unloadDuring = null;
        advance(28000);
        assertEquals(Phase.PAUSED,saved.phase());
        assertEquals(0,homes);
        TemplateCommission.advance(this,this,city,time(28000),id,true);
        assertEquals(Phase.COMPLETED,saved.phase());
        assertEquals(1,homes);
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
