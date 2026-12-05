package com.huntersandgates.city.ui;

import com.huntersandgates.city.ui.CityTerminalNetwork.Action;
import com.huntersandgates.city.ui.CityTerminalNetwork.Row;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.Actor;
import com.huntersandgates.transport.service.TransportState.ActorKind;
import com.huntersandgates.transport.service.TransportState.Vehicle;
import com.huntersandgates.transport.service.TransportState.VehicleStatus;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityVehicleTerminalRowsTest {
    private static final UUID VEHICLE=UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID OWNER=UUID.fromString("00000000-0000-0000-0000-000000000102");
    private static final UUID ENTITY=UUID.fromString("00000000-0000-0000-0000-000000000103");
    private static final UUID RENTER=UUID.fromString("00000000-0000-0000-0000-000000000104");

    @Test void nativeRepairQuoteControlsConsentEvenWhenRoundedConditionIsFull() {
        var original=aircraft(ActorKind.PLAYER,true,100);
        var row=CityVehicleTerminalRows.aircraftSecurity(original,73);
        var repair=action(row,"aircraft_repair");
        assertEquals("Repair · 73 gold",repair.label());
        assertEquals(VEHICLE.toString(),repair.target());assertEquals("73",repair.value());
        assertTrue(row.lines().stream().anyMatch(line->line.contains("73 gold")));
        assertTrue(row.lines().stream().anyMatch(line->line.contains("registered personal owner")));
        assertFalse(row.lines().stream().anyMatch(line->line.contains("guild treasury")));
        assertEquals(new Action("Unlock","vehicle_lock",VEHICLE.toString(),"false"),row.actions().getFirst());
        assertWireBounds(row);
    }

    @Test void guildRepairNamesItsRegisteredTreasuryAndRetainsTheLockAction() {
        var row=CityVehicleTerminalRows.aircraftSecurity(aircraft(ActorKind.GUILD,false,68),641);
        assertEquals(new Action("Lock","vehicle_lock",VEHICLE.toString(),"true"),row.actions().getFirst());
        assertEquals(new Action("Repair · 641 gold","aircraft_repair",VEHICLE.toString(),"641"),action(row,"aircraft_repair"));
        assertTrue(row.lines().stream().anyMatch(line->line.contains("registered guild treasury")));
        assertFalse(row.lines().stream().anyMatch(line->line.contains("personal owner")));
        assertWireBounds(row);
    }

    @Test void originalQuoteBoundsPreserveExactMaximumConsentAndHideUnavailableOrHealthyRepairs() {
        var damaged=aircraft(ActorKind.PLAYER,false,1);
        var maximum=CityVehicleTerminalRows.aircraftSecurity(damaged,TransportState.MAX_MONEY);
        assertEquals(Long.toString(TransportState.MAX_MONEY),action(maximum,"aircraft_repair").value());
        assertEquals("Repair · "+TransportState.MAX_MONEY+" gold",action(maximum,"aircraft_repair").label());
        assertWireBounds(maximum);
        for(long quote:List.of(-1L,0L,Long.MIN_VALUE,TransportState.MAX_MONEY+1,Long.MAX_VALUE)){
            var row=CityVehicleTerminalRows.aircraftSecurity(damaged,quote);
            assertEquals(List.of(new Action("Lock","vehicle_lock",VEHICLE.toString(),"true")),row.actions(),
                    "A repair action requires a positive original quote within the wallet bound");
            assertTrue(row.lines().stream().anyMatch(line->quote==0?line.contains("full native health"):line.contains("unavailable")));
            assertWireBounds(row);
        }
    }

    @Test void rentalExpiryUsesTheInclusivePaidThroughDayAndOnlyTheSuppliedReturnEligibility() {
        var original=rental("automobility:standard",40);
        for(long cycle:List.of(39L,40L,41L))for(boolean mayReturn:List.of(false,true)){
            var row=CityVehicleTerminalRows.rental(original,"Harbour parking",cycle,mayReturn);
            assertEquals("Rental · automobility:standard",row.title());
            assertTrue(row.lines().getFirst().contains("Paid through society day 40"));
            assertEquals(cycle>40,row.lines().getFirst().contains("Expired"),"The owner permits the entire paid-through day");
            assertEquals("Storage: Harbour parking",row.lines().get(1));
            assertTrue(row.lines().stream().anyMatch(line->line.contains("Empty all cargo")));
            assertEquals(mayReturn?List.of(new Action("Return rental","vehicle_return",VEHICLE.toString(),"")):List.of(),row.actions(),
                    "Projection must not replace the caller's return eligibility with its own expiry check");
            assertWireBounds(row);
        }
    }

    @Test void rentalAddressesFitTheWireWithoutSplittingUnicodeOrChangingTheReturnTarget() {
        var original=rental("m".repeat(128),Long.MAX_VALUE);
        String fitting="倉".repeat(245)+"🚗";
        var exact=CityVehicleTerminalRows.rental(original,fitting,Long.MAX_VALUE,true);
        assertEquals(256,("Storage: "+fitting).length());
        assertEquals("Storage: "+fitting,exact.lines().get(1));
        assertFalse(exact.lines().getFirst().contains("Expired"));
        assertWireBounds(exact);
        var clipped=CityVehicleTerminalRows.rental(original,fitting+" original long address".repeat(30),Long.MAX_VALUE,true);
        assertTrue(clipped.lines().get(1).endsWith("…"));
        assertEquals(VEHICLE.toString(),action(clipped,"vehicle_return").target());
        assertEquals("",action(clipped,"vehicle_return").value());
        assertWireBounds(clipped);
    }

    private static Vehicle aircraft(ActorKind ownerKind,boolean locked,int condition) {
        return new Vehicle(VEHICLE,new Actor(ownerKind,OWNER),"simpleplanes:plane","f/0/0/hangar/0",VehicleStatus.STORED,
                ENTITY,null,null,-1,20_000,locked,Set.of(),7,condition,"Opaque original native data; projection must not parse it");
    }

    private static Vehicle rental(String model,long paidUntil) {
        return new Vehicle(VEHICLE,new Actor(ActorKind.PUBLIC,OWNER),model,"f/0/0/parking/0",VehicleStatus.RENTED,
                ENTITY,null,RENTER,paidUntil,20_000,true,Set.of(),7,68,"");
    }

    private static Action action(Row row,String verb) {
        var actions=row.actions().stream().filter(action->action.verb().equals(verb)).toList();
        assertEquals(1,actions.size());return actions.getFirst();
    }

    private static void assertWireBounds(Row row) {
        assertText(row.title(),160);assertTrue(row.lines().size()<=3);assertTrue(row.actions().size()<=3);
        row.lines().forEach(line->assertText(line,256));
        for(var action:row.actions()){
            assertText(action.label(),48);assertText(action.verb(),32);assertText(action.target(),192);assertText(action.value(),192);
        }
    }

    private static void assertText(String text,int maximum) {
        assertTrue(text.length()<=maximum,"Text must fit the terminal wire budget of "+maximum);
        for(int index=0;index<text.length();index++){
            char character=text.charAt(index);
            if(Character.isHighSurrogate(character)){
                assertTrue(index+1<text.length()&&Character.isLowSurrogate(text.charAt(index+1)),"Clipping must preserve complete Unicode characters");
                index++;
            }else assertFalse(Character.isLowSurrogate(character),"Text must not contain an orphaned surrogate");
        }
    }
}
