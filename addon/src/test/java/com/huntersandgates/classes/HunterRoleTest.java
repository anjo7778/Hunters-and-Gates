package com.huntersandgates.classes;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class HunterRoleTest {
    @Test void catalogueDeclaresTheNativeClassEvidenceContract() throws Exception{
        try(var stream=HunterRoleTest.class.getResourceAsStream("/data/huntersgates/powers/catalog.json")){
            assertNotNull(stream);
            var root=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("native_hunter_classes_v1",root.get("character_system").getAsString(),
                    "A current class source cannot fall back to the historical independent-family acceptance contract");
        }
    }
    @Test void curatedClassSkillsExistAndHaveNoIndependentMasteryRequirement() {
        var catalog=com.huntersandgates.platform.PowerCatalog.get();
        var assigned=new java.util.HashSet<String>();
        for(var role:HunterRole.values())for(String id:role.skills()){
            assertTrue(assigned.add(id),"A native class skill has exactly one owner: "+id);
            assertEquals(role,HunterRole.forSkill(id).orElseThrow());
            var ability=catalog.abilities().get(id);
            assertNotNull(ability,id);
            assertEquals(com.huntersandgates.policy.PowerMastery.BEGINNER,ability.requiredMastery(),id);
            assertEquals("awakening",ability.tier(),id);
            assertTrue(ability.cooldown()>0,id);
        }
    }
    @Test void playerRolesUseThePinnedNativeRegistryIds() {
        assertEquals(HunterRole.MAGE, HunterRole.fromNativeId("sololeveling:combat_mage").orElseThrow());
        assertEquals(HunterRole.HEALER, HunterRole.fromNativeId("sololeveling:support_mage").orElseThrow());
        for (var role : HunterRole.values()) assertEquals(role, HunterRole.fromNativeId(role.nativeId()).orElseThrow());
        assertTrue(HunterRole.fromNativeId("anothermod:combat_mage").isEmpty());
        assertTrue(HunterRole.fromNativeId("sololeveling:mage").isEmpty());
        assertTrue(HunterRole.fromNativeId("sololeveling:none").isEmpty());
        assertTrue(HunterRole.fromNativeId(null).isEmpty());
    }

    @Test void societyNamesDoNotAssignAnUnknownHunterAFallbackClass() {
        assertEquals(HunterRole.HEALER, HunterRole.fromSocietyClass("Healer").orElseThrow());
        assertEquals(HunterRole.TANKER, HunterRole.fromSocietyClass("Tanker").orElseThrow());
        assertEquals(HunterRole.RANGER, HunterRole.fromSocietyClass("Archer").orElseThrow());
        assertTrue(HunterRole.fromSocietyClass("Sans").isEmpty());
        assertTrue(HunterRole.fromSocietyClass("").isEmpty());
        assertTrue(HunterRole.fromSocietyClass(null).isEmpty());
    }

    @Test void classKitsRejectSuperheroAndOtherClassSkills() {
        assertTrue(HunterRole.HEALER.permits("healing_1"));
        assertFalse(HunterRole.FIGHTER.permits("healing_1"));
        assertTrue(HunterRole.MAGE.permits("fire_1"));
        assertFalse(HunterRole.RANGER.permits("fire_1"));
        for (var role : HunterRole.values()) {
            assertFalse(role.permits("gaster_blaster"));
            assertFalse(role.permits("sans_authority"));
            assertFalse(role.permits("monarch_iron_manifestation"));
            assertThrows(UnsupportedOperationException.class, () -> role.skills().add("gaster_blaster"));
        }
    }
}
