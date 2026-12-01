package com.huntersandgates.client.settings;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CivicInputStyleTest {
    @Test void keyboardFocusHasPriorityOverHover(){
        assertEquals(CivicStyle.ACCENT,CivicStyle.inputEdge(true,true,false));
        assertEquals(CivicStyle.ACCENT,CivicStyle.inputEdge(true,true,true));
        assertEquals(CivicStyle.EDGE,CivicStyle.inputEdge(true,false,false));
        assertNotEquals(CivicStyle.EDGE,CivicStyle.inputEdge(true,false,true));
    }
    @Test void disabledFieldsNeverLookFocusedOrEditable(){
        for(boolean focused:new boolean[]{true,false})
            for(boolean hovered:new boolean[]{true,false})
                assertEquals(CivicStyle.EDGE,CivicStyle.inputEdge(false,focused,hovered));
        assertEquals(CivicStyle.TEXT,CivicStyle.inputText(true));
        assertEquals(CivicStyle.MUTED,CivicStyle.inputText(false));
    }
}
