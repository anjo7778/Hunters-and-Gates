package com.huntersandgates.phone;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DeviceReadingsTest{
    @Test void registrationPrivacyAndUnknownRanksFailClosed(){
        assertTrue(DeviceReadings.disclosedRegistration("Hunter","GOD","ACTIVE",false).isPresent());
        assertTrue(DeviceReadings.disclosedRegistration("Hunter","S","SUSPENDED",false).isPresent());
        assertTrue(DeviceReadings.disclosedRegistration("Hunter","S","ACTIVE",true).isEmpty());
        assertTrue(DeviceReadings.disclosedRegistration("Hunter","S","UNREGISTERED",false).isEmpty());
        assertTrue(DeviceReadings.disclosedRegistration("Hunter","unknown","ACTIVE",false).isEmpty());
    }
    @Test void detectorUsesThreeDimensionalRangeAndMinecraftCardinals(){
        assertEquals(new DeviceReadings.GateSignal(8,"N","Strong"),DeviceReadings.gateSignal(0,0,-8).orElseThrow());
        assertEquals(new DeviceReadings.GateSignal(20,"E","Moderate"),DeviceReadings.gateSignal(20,0,0).orElseThrow());
        assertEquals(new DeviceReadings.GateSignal(32,"S","Weak"),DeviceReadings.gateSignal(0,0,32).orElseThrow());
        assertEquals("Above",DeviceReadings.gateSignal(0,8,0).orElseThrow().direction());
        assertTrue(DeviceReadings.gateSignal(30,20,0).isEmpty());
        assertTrue(DeviceReadings.gateSignal(Double.NaN,0,0).isEmpty());
    }
    @Test void boundedWearableRatiosDoNotOverflowOrInventHealth(){
        assertEquals(50,DeviceReadings.percent(10,20));
        assertEquals(100,DeviceReadings.percent(50,20));
        assertEquals(0,DeviceReadings.percent(-1,20));
        assertEquals(0,DeviceReadings.percent(20,0));
        assertEquals(0,DeviceReadings.percent(Double.NaN,20));
    }
}
