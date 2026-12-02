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

    @Test void watchAndSurveyBounds(){
        assertEquals(new WatchVitals(false,0,0,-1),WatchVitals.off());
        assertThrows(IllegalArgumentException.class,()->new WatchVitals(false,20,10,30));
        assertThrows(IllegalArgumentException.class,()->new WatchVitals(true,101,20,100));
        assertThrows(IllegalArgumentException.class,()->new WatchVitals(true,100,21,0));
        assertThrows(IllegalArgumentException.class,()->new WatchVitals(true,100,20,-2));
        assertEquals("33–64",DeviceReadings.surveySignal(64,0,0).orElseThrow().distanceBand());
        assertEquals("E",DeviceReadings.surveySignal(64,0,0).orElseThrow().direction());
        assertEquals("Above",DeviceReadings.surveySignal(0,10,0).orElseThrow().direction());
        assertTrue(DeviceReadings.surveySignal(64,1,0).isEmpty());
        assertTrue(DeviceReadings.surveySignal(Double.NaN,0,0).isEmpty());
    }

    @Test void coarseManaNeverExceedsDisclosedOrSuppressedCalibration(){
        assertTrue(DeviceReadings.manaIntensity(false,100,100,100).isEmpty());
        assertEquals(DeviceReadings.ManaIntensity.FAINT,DeviceReadings.manaIntensity(true,0,1000,1000).orElseThrow());
        assertEquals(DeviceReadings.ManaIntensity.LOW,DeviceReadings.manaIntensity(true,100000,100,1000).orElseThrow());
        assertEquals(DeviceReadings.ManaIntensity.SATURATED,DeviceReadings.manaIntensity(true,1e12,1e12,1000).orElseThrow());
        assertEquals(DeviceReadings.manaIntensity(true,1000,1000,1000),DeviceReadings.manaIntensity(true,1e12,1e12,1000));
        assertTrue(DeviceReadings.manaIntensity(true,Double.NaN,1000,1000).isEmpty());
    }
}
