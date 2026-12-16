package com.huntersandgates.citylife;

import com.google.gson.JsonParser;
import com.huntersandgates.citylife.CityLifeState.Owner;
import com.huntersandgates.citylife.TemplateCommission.*;
import com.huntersandgates.citylife.TemplateOrders.Receipt;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TemplateOrdersTest implements TemplateOrders.Proof {
    final TemplateCommissionTest site = new TemplateCommissionTest();
    TemplateOrders orders = open();
    int changes, debits, refunds;
    boolean durable = true;
    Receipt receipt;
    Order retired;

    TemplateOrders open() {
        return new TemplateOrders(site.city,() -> site.city,() -> changes++,this);
    }
    void restart() {
        String snapshot = CityLifeCodec.encode(site.city);
        site.city = CityLifeCodec.decode(snapshot);
        orders = open();
        assertEquals(snapshot,CityLifeCodec.encode(site.city));
    }
    @Override public Order checkpoint(Order claim) {
        if (!durable) return null;
        var image = CityLifeCodec.decode(CityLifeCodec.encode(site.city));
        site.saved = image.commissions.get(claim.id()).order();
        return site.saved;
    }
    @Override public Receipt settled(Order claim) { return receipt; }
    @Override public Order retired(Order cancelled) { return retired; }
    Order quote() {
        return TemplateCommission.quote(orders,site,site.city,site.time(23000),site.buyer,site.deed).orElseThrow();
    }
    void confirm(Order quote) {
        TemplateCommission.confirm(orders,site,site.city,site.time(23001),quote.id(),site.buyer,
                c -> { debits++; return true; });
    }
    void advance(UUID id, long time) {
        TemplateCommission.advance(orders,site,site.city,site.time(time),id,false);
    }
    Order commission() {
        return TemplateCommission.commission(orders,site,site.city,site.time(23000),
                site.request,site.deed,() -> changes++).orElseThrow();
    }
    @Test void municipalMoneyAndPhasesShareTheSaveAcrossReentryAndRefund() {
        site.publicLot();
        long before = site.city.publicBalance(0);
        var paid = commission();
        assertTrue(paid.municipal());
        assertEquals(Phase.SCHEDULED,paid.phase());
        restart();
        assertEquals(paid,commission());
        assertEquals(before-500,site.city.publicBalance(0));
        assertEquals(500,site.city.externalOutflow());
        TemplateCommission.cancelMunicipal(orders,site.city,paid.id(),() -> changes++);
        restart();
        TemplateCommission.cancelMunicipal(orders,site.city,paid.id(),() -> fail());
        assertEquals(Phase.CANCELLED,commission().phase());
        assertEquals(before,site.city.publicBalance(0));
        assertEquals(500,site.city.externalInflow());
    }
    @Test void noSecondDebitAfterExceptionAndOnlyTheExactReceiptCanSettle() {
        var quote = quote();
        assertThrows(IllegalStateException.class,() -> TemplateCommission.confirm(orders,site,site.city,
                site.time(23000),quote.id(),site.buyer,c -> { debits++; throw new IllegalStateException(); }));
        restart();
        var claim = orders.find(quote.id());
        assertEquals(Phase.CHARGING,claim.phase());
        confirm(quote);
        for (var bad : new Receipt[]{null,new Receipt(quote,Effect.APPLIED),new Receipt(claim,Effect.UNKNOWN)}) {
            receipt = bad;
            TemplateCommission.recover(orders,quote.id());
            assertEquals(claim,orders.find(quote.id()));
        }
        receipt = new Receipt(claim,Effect.APPLIED);
        TemplateCommission.recover(orders,quote.id());
        restart();
        TemplateCommission.recover(orders,quote.id());
        confirm(quote);
        assertEquals(Phase.SCHEDULED,orders.find(quote.id()).phase());
        assertEquals(1,debits);
    }
    @Test void lostPlacementAcknowledgementDoesNotPlaceOrStageAgain() {
        var quote = quote();
        confirm(quote);
        restart();
        advance(quote.id(),23100);
        assertEquals(Phase.STAGED,orders.find(quote.id()).phase());
        restart();
        durable = false;
        advance(quote.id(),25100);
        var claim = orders.find(quote.id());
        assertEquals(Phase.PLACING,claim.phase());
        assertEquals(0,site.homes);
        restart();
        durable = true;
        assertEquals(claim,checkpoint(claim));
        assertEquals(Effect.APPLIED,site.place(claim)); // provider wrote the home but lost its reply
        restart();
        advance(quote.id(),25200);
        TemplateCommission.cancel(orders,quote.id(),site.buyer,c -> fail());
        TemplateCommission.recover(orders,quote.id());
        assertEquals(claim,orders.find(quote.id()));
        receipt = new Receipt(claim,Effect.APPLIED);
        TemplateCommission.recover(orders,quote.id());
        restart();
        advance(quote.id(),25300);
        assertEquals(Phase.COMPLETED,orders.find(quote.id()).phase());
        assertFalse(orders.retire(quote.id()));
        assertTrue(TemplateCommission.quote(orders,site,site.city,site.time(25400),site.buyer,site.deed).isEmpty());
        assertEquals(1,site.homes);
        assertEquals(1,site.stages);
    }
    @Test void refundAndMarkerRetirementCannotFreeASuccessorsClaim() {
        var q = quote();
        confirm(q);
        var id = q.id();
        assertThrows(IllegalStateException.class,() -> TemplateCommission.cancel(orders,id,site.buyer,
                c -> { refunds++; throw new IllegalStateException(); }));
        restart();
        var claim = orders.find(id);
        assertEquals(Phase.REFUNDING,claim.phase());
        TemplateCommission.cancel(orders,id,site.buyer,c -> fail());
        receipt = new Receipt(claim,Effect.APPLIED);
        TemplateCommission.recover(orders,id);
        restart();
        var cancelled = orders.find(id);
        assertEquals(Phase.CANCELLED,cancelled.phase());
        assertEquals(1,refunds);
        retired = claim;
        assertFalse(orders.retire(id));
        assertTrue(TemplateCommission.quote(orders,site,site.city,site.time(23002),site.buyer,site.deed).isEmpty());
        retired = cancelled;
        assertTrue(orders.retire(id));
        restart();
        assertFalse(orders.replace(null,q));
        var next = quote();
        restart();
        assertFalse(orders.retire(id));
        assertFalse(orders.replace(claim,cancelled));
        assertEquals(next,orders.find(next.id()));
        assertEquals(cancelled,orders.find(id));
    }
    @Test void newDeedOnSameLandCannotBypassTheReservation() {
        var q = quote();
        var p = q.plot();
        String occupied = "f/0/0/house/1";
        site.city.registerFacility(occupied,"HOUSE",0,0,"Occupied");
        var home = site.city.property(occupied);
        home.owner = Owner.player(site.buyer);
        home.listed = false;
        home.version++;
        var protectedPlot = new TemplatePlot(occupied,"Occupied",0,0,p.infrastructure(),"c".repeat(64),p.kind(),
                p.template(),p.plot(),p.building(),p.entrance(),p.approach());
        assertTrue(site.city.households().stream().anyMatch(h -> h.home().equals(occupied)));
        assertFalse(protectedPlot.controlled(site.city,site.buyer,home.version(),false));
        String alias = "f/0/0/house/2";
        site.city.registerFacility(alias,"HOUSE",0,0,"Other");
        var property = site.city.property(alias);
        property.owner = Owner.player(site.buyer);
        property.listed = false;
        property.version++;
        site.plot = new TemplatePlot(alias,"Other",0,0,p.infrastructure(),"c".repeat(64),p.kind(),
                p.template(),p.plot(),p.building(),p.entrance(),p.approach());
        restart();
        assertFalse(protectedPlot.controlled(site.city,site.buyer,home.version(),false));
        assertTrue(site.city.households().stream().noneMatch(h -> h.home().equals(alias)));
        assertTrue(site.plot.controlled(site.city,site.buyer,property.version(),false));
        assertTrue(TemplateCommission.quote(orders,site,site.city,site.time(23002),site.buyer,alias).isEmpty());
        assertEquals(q,orders.find(q.id()));
    }
    @Test void sameIdCannotChangeTermsOrSkipPaymentOrSurviveAsAStaleWriter() {
        var q = quote();
        int before = changes;
        assertFalse(orders.replace(q,q.next(Phase.COMPLETED)));
        assertFalse(orders.replace(q,new Order(q.id(),q.buyer(),q.plot(),q.version(),
                new Terms(1,0,1),q.epoch(),q.quoted(),Phase.CHARGING,1)));
        var stale = orders;
        restart();
        assertNull(stale.find(q.id()));
        assertFalse(stale.replace(q,q.next(Phase.CANCELLED)));
        assertEquals(before,changes);
        durable = false;
        confirm(q);
        assertEquals(0,debits);
        restart();
        receipt = new Receipt(orders.find(q.id()),Effect.NONE);
        TemplateCommission.recover(orders,q.id());
        assertEquals(Phase.CANCELLED,orders.find(q.id()).phase());
    }
    @Test void malformedOrConflictingSaveCannotSilentlyDropOrUnlockAClaim() {
        var q = quote();
        var json = JsonParser.parseString(CityLifeCodec.encode(site.city)).getAsJsonObject();
        var entries = json.getAsJsonArray("commissions");
        var row = entries.get(0).getAsJsonObject();
        var order = row.getAsJsonObject("order");
        order.remove("municipal");
        assertEquals(q,CityLifeCodec.decode(json.toString()).commissions.get(q.id()).order());
        entries.add(row.deepCopy());
        assertThrows(IllegalArgumentException.class,() -> CityLifeCodec.decode(json.toString()));
        entries.get(1).getAsJsonObject().getAsJsonObject("order").addProperty("id",UUID.randomUUID().toString());
        assertThrows(IllegalArgumentException.class,() -> CityLifeCodec.decode(json.toString()));
        entries.remove(1);
        row.addProperty("released",true);
        assertThrows(IllegalArgumentException.class,() -> CityLifeCodec.decode(json.toString()));
        row.addProperty("released",false);
        order.addProperty("phase","COMPLETED");
        assertThrows(IllegalArgumentException.class,() -> CityLifeCodec.decode(json.toString()));
        order.addProperty("phase","QUOTED");
        order.getAsJsonObject("plot").addProperty("infrastructure","d".repeat(64));
        assertThrows(IllegalArgumentException.class,() -> CityLifeCodec.decode(json.toString()));
    }
}
