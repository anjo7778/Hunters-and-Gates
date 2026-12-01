package com.huntersandgates.appearance;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeGateWorldPolicyTest {
    @Test void onlyExactPortalRendererPairsAreAccepted(){
        assertTrue(NativeGateWorldPolicy.reviewedPair(NativeGateWorldPolicy.ENTITY,NativeGateWorldPolicy.RENDERER));
        assertTrue(NativeGateWorldPolicy.reviewedPair(NativeGateWorldPolicy.ORDINARY,NativeGateWorldPolicy.PORTAL_RENDERER));
        assertTrue(NativeGateWorldPolicy.reviewedPair(NativeGateWorldPolicy.DATAPACK,NativeGateWorldPolicy.PORTAL_RENDERER));
        assertFalse(NativeGateWorldPolicy.reviewedPair(NativeGateWorldPolicy.DATAPACK,
                "net.solocraft.client.renderer.DatapackGateRenderer"));
        assertFalse(NativeGateWorldPolicy.reviewedPair(NativeGateWorldPolicy.DATAPACK,NativeGateWorldPolicy.RENDERER));
        assertFalse(NativeGateWorldPolicy.reviewedPair(NativeGateWorldPolicy.ENTITY,"custom.Renderer"));
        assertFalse(NativeGateWorldPolicy.reviewedPair(null,null));
        assertFalse(NativeGateWorldPolicy.eligible(NativeGateWorldPolicy.ENTITY,NativeGateWorldPolicy.RENDERER,false,4));
        assertTrue(NativeGateWorldPolicy.eligible(NativeGateWorldPolicy.ENTITY,NativeGateWorldPolicy.RENDERER,true,24*24));
        assertFalse(NativeGateWorldPolicy.eligible(NativeGateWorldPolicy.ENTITY,NativeGateWorldPolicy.RENDERER,true,25*25));
        assertFalse(NativeGateWorldPolicy.eligible(NativeGateWorldPolicy.ENTITY,NativeGateWorldPolicy.RENDERER,true,Double.NaN));
    }
    @Test void decorationBudgetRemainsBounded(){
        assertEquals(0,NativeGateWorldPolicy.haloQuads(VisualQuality.LOW));
        assertEquals(1,NativeGateWorldPolicy.haloQuads(VisualQuality.BALANCED));
        assertEquals(5,NativeGateWorldPolicy.haloQuads(VisualQuality.HIGH));
        assertEquals(9,NativeGateWorldPolicy.haloQuads(VisualQuality.CINEMATIC));
        assertEquals(0,NativeGateWorldPolicy.haloQuads(null));
    }
}
