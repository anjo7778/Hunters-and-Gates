package com.huntersandgates.appearance;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeGateWorldPolicyTest {
    @Test void onlyReviewedNativeRedGateIdentityIsAccepted(){
        assertEquals(GateAppearance.Kind.RED,NativeGateWorldPolicy.disclosedType(
                NativeGateWorldPolicy.ENTITY,NativeGateWorldPolicy.RENDERER));
        assertEquals(GateAppearance.Kind.UNKNOWN,NativeGateWorldPolicy.disclosedType(
                "net.solocraft.entity.DatapackGateEntity",NativeGateWorldPolicy.RENDERER));
        assertEquals(GateAppearance.Kind.UNKNOWN,NativeGateWorldPolicy.disclosedType(
                NativeGateWorldPolicy.ENTITY,"custom.Renderer"));
        assertFalse(NativeGateWorldPolicy.eligible(NativeGateWorldPolicy.ENTITY,
                NativeGateWorldPolicy.RENDERER,false,4));
        assertTrue(NativeGateWorldPolicy.eligible(NativeGateWorldPolicy.ENTITY,
                NativeGateWorldPolicy.RENDERER,true,24*24));
        assertFalse(NativeGateWorldPolicy.eligible(NativeGateWorldPolicy.ENTITY,
                NativeGateWorldPolicy.RENDERER,true,25*25));
        assertFalse(NativeGateWorldPolicy.eligible(NativeGateWorldPolicy.ENTITY,
                NativeGateWorldPolicy.RENDERER,true,Double.NaN));
    }
    @Test void decorationBudgetNeverAddsMandatoryGameplayMarkers(){
        assertEquals(0,NativeGateWorldPolicy.haloQuads(VisualQuality.LOW));
        assertEquals(1,NativeGateWorldPolicy.haloQuads(VisualQuality.BALANCED));
        assertEquals(5,NativeGateWorldPolicy.haloQuads(VisualQuality.HIGH));
        assertEquals(9,NativeGateWorldPolicy.haloQuads(VisualQuality.CINEMATIC));
        assertEquals(0,NativeGateWorldPolicy.haloQuads(null));
    }
}
