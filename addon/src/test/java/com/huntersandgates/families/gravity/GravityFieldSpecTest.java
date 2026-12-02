package com.huntersandgates.families.gravity;

import com.google.gson.JsonParser;
import com.huntersandgates.platform.PowerCatalog;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GravityFieldSpecTest {
    private static PowerCatalog.Step step(String overrides) {
        var parameters = JsonParser.parseString("""
                {"mode":"lift","node_count":1,"duration_ticks":100,"charge_ticks":10,
                 "range":24,"radius":4,"strength":0.18,"damage":0}
                """).getAsJsonObject();
        JsonParser.parseString(overrides).getAsJsonObject().entrySet().forEach(e -> parameters.add(e.getKey(), e.getValue()));
        var values = new HashMap<String, com.google.gson.JsonElement>();
        parameters.entrySet().forEach(e -> values.put(e.getKey(), e.getValue()));
        return new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION, values);
    }
    @Test void onlyMechanicallyConsistentReviewedAllocationsAreAdmitted() {
        assertEquals(1, GravityFieldSpec.read(step("{}")).nodes());
        assertEquals(3, GravityFieldSpec.read(step("{\"mode\":\"conjunction\",\"node_count\":3}")).nodes());
        assertEquals(8, GravityFieldSpec.read(step("{\"mode\":\"slam\",\"damage\":8}")).damage());
        for (String invalid : new String[]{"{\"mode\":\"black_hole\"}", "{\"node_count\":2}",
                "{\"mode\":\"sovereign\"}", "{\"damage\":1}", "{\"mode\":\"slam\"}"})
            assertThrows(IllegalArgumentException.class, () -> GravityFieldSpec.read(step(invalid)));
    }
    @Test void malformedTypesFractionsAndUnsafeBoundsAreRejectedBeforeWorldMutation() {
        for (String invalid : new String[]{"{\"strength\":0.26}", "{\"duration_ticks\":100.5}",
                "{\"radius\":\"4\"}", "{\"node_count\":3.1}", "{\"charge_ticks\":80}",
                "{\"duration_ticks\":40,\"charge_ticks\":20}", "{\"range\":49}"})
            assertThrows(IllegalArgumentException.class, () -> GravityFieldSpec.read(step(invalid)), invalid);
    }
}
