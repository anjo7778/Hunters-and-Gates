package com.huntersandgates.appearance;

import com.huntersandgates.platform.PowerCatalog;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PowerIconCatalogTest {
    @Test void sevenContributedSkillsHaveDistinctArtwork(){
        var icons=new HashSet<PowerIconCatalog.Icon>();
        for(String id:new String[]{"bone_barrage","shortcut","gaster_blaster","lightning_mantle","arc_lightning","spirit_arsenal","kinetic_release"}){
            var a=PowerCatalog.get().abilities().get(id);
            assertNotNull(a);
            var icon=PowerIconCatalog.ability(id);
            assertNotEquals(PowerIconCatalog.Icon.UNKNOWN,icon);
            assertTrue(icons.add(icon));
            assertEquals(icon,PowerIconCatalog.nativeName(a.name()));
            assertEquals("textures/appearance/skills/"+id+".png",PowerIconCatalog.nativeTexturePath(a.name()).orElseThrow());
        }
        assertEquals(PowerIconCatalog.Icon.UNKNOWN,PowerIconCatalog.nativeName("Gaster blaster"));
        assertEquals(PowerIconCatalog.Icon.UNKNOWN,PowerIconCatalog.nativeName("unknown skill"));
        assertTrue(PowerIconCatalog.nativeTexturePath("unknown skill").isEmpty());
        assertTrue(PowerIconCatalog.nativeTexturePath("Gaster blaster").isEmpty());
        assertTrue(PowerIconCatalog.nativeTexturePath(null).isEmpty());
    }
    @Test void categoryFallbackDoesNotEnableAPlannedPower(){
        for(var f:PowerCatalog.get().families().values())
            assertNotEquals(PowerIconCatalog.Icon.UNKNOWN,PowerIconCatalog.family(f.id()));
        assertEquals(PowerIconCatalog.Icon.UNKNOWN,PowerIconCatalog.ability("fire"));
        assertEquals(PowerIconCatalog.Icon.UNKNOWN,PowerIconCatalog.family("unrecognized"));
        assertEquals(PowerIconCatalog.Icon.UNKNOWN,PowerIconCatalog.family(null));
    }
    @Test void cellsAndWarningPriority(){
        var cells=new HashSet<String>();
        for(var icon:PowerIconCatalog.Icon.values()){
            assertTrue(icon.u()>=0&&icon.u()+32<=160&&icon.v()>=0&&icon.v()+32<=160);
            assertTrue(cells.add(icon.u()+":"+icon.v()));
        }
        assertEquals(25,cells.size());
        assertEquals(PowerIconCatalog.Icon.OMEGA,PowerIconCatalog.gate(GateAppearance.of("OMEGA","RED","STABLE")));
        assertEquals(PowerIconCatalog.Icon.WARNING,PowerIconCatalog.gate(GateAppearance.of("OMEGA","RED","BREAK")));
        assertEquals(PowerIconCatalog.Icon.CLOSED,PowerIconCatalog.gate(GateAppearance.of("OMEGA","RED","CLOSED")));
    }
}
