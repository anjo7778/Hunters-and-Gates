package com.huntersandgates.story.campaign;

import org.junit.jupiter.api.Test;
import static com.huntersandgates.story.campaign.CampaignState.*;
import static org.junit.jupiter.api.Assertions.*;

class CampaignCodecTest {
    private static String valid() {
        return CampaignCodec.write(CampaignRules.start(CampaignState.empty(), "ESTABLISHED", 10));
    }

    @Test void emptyMeansNewAndValidStateRoundTrips() {
        assertEquals(CampaignState.empty(), CampaignCodec.read("").orElseThrow());
        var encoded = valid();
        assertEquals(encoded, CampaignCodec.write(CampaignCodec.read(encoded).orElseThrow()));
    }

    @Test void corruptUnknownAndFutureStateIsNotSilentlyReplaced() {
        var encoded = valid();
        for (String bad : new String[]{
                "null", "[]", "{}", "{", " ", encoded + "{}",
                encoded.replace("\"schema\":1", "\"schema\":2"),
                encoded.replace("\"schema\":1", "\"schema\":4294967297"),
                encoded.replace("\"schema\":1", "\"schema\":1.5"),
                encoded.replace("\"revision\":1", "\"revision\":9223372036854775808"),
                encoded.replace("\"enabled\":true", "\"enabled\":\"true\""),
                encoded.replace("\"started\":true", "\"started\":1"),
                encoded.replace("\"eraId\":\"ESTABLISHED\"", "\"eraId\":\"DIVINE\""),
                encoded.replace("\"offer\":\"LOCKED\"", "\"offer\":\"FUTURE\""),
                encoded.replace(",\"enabled\":true", ""),
                encoded.replace("\"journal\":[", "\"journal\":null,\"oldJournal\":["),
                encoded.substring(0, encoded.length() - 1) + ",\"futureField\":true}",
                encoded.substring(0, encoded.length() - 1) + ",\"schema\":1}",
                encoded.replace("\"schema\"", "schema"),
                "// comment\n" + encoded,
                encoded.replace("\"schema\":1", "\"schema\":null")
        }) {
            assertTrue(CampaignCodec.read(bad).isEmpty(), bad);
        }
        assertTrue(CampaignCodec.read(null).isEmpty());
        assertTrue(CampaignCodec.read(" ".repeat(CampaignCodec.MAX_CHARS + 1)).isEmpty());
    }

    @Test void malformedReceiptsCannotBeReinterpretedAsEarnedProgress() {
        var state = CampaignRules.start(CampaignState.empty(), "", 2);
        state = CampaignRules.observe(state, new CampaignRules.Observation(
                Milestone.NATIVE_SYSTEM_OBSERVED, "native:player/system", 3, Provenance.NATIVE_SNAPSHOT));
        String encoded = CampaignCodec.write(state);
        assertTrue(CampaignCodec.read(encoded).isPresent());
        for (String bad : new String[]{
                encoded.replace("\"NATIVE_SYSTEM_OBSERVED\"", "\"FUTURE_MILESTONE\""),
                encoded.replace("\"worldDay\":3", "\"worldDay\":\"3\""),
                encoded.replace("\"sourceId\":\"native:player/system\"", "\"sourceId\":5"),
                encoded.replace("\"sourceId\":\"native:player/system\"", "\"sourceId\":\"native:player/system\",\"unknown\":false"),
                encoded.replace("\"offer\":\"RESOLVED\"", "\"offer\":\"AVAILABLE\""),
                encoded.replace("\"NATIVE_SNAPSHOT\"", "\"FUTURE_PROVENANCE\""),
                encoded.replace("\"sequence\":2", "\"sequence\":1"),
                encoded.replace("\"sourceId\":\"native:player/system\"", "\"sourceId\":\"native:player/system\",\"sourceId\":\"overwritten\"")
        }) {
            assertTrue(CampaignCodec.read(bad).isEmpty(), bad);
        }
    }

    @Test void snapshotsOfRaidClearsAndUnboundedNestedContentAreRejected() {
        var state = CampaignRules.start(CampaignState.empty(), "", 0);
        state = CampaignRules.observe(state, new CampaignRules.Observation(
                Milestone.ORDINARY_GATE_CLEARED, "native:raid/live", 3, Provenance.LIVE_OBSERVATION));
        var encoded = CampaignCodec.write(state);
        assertTrue(CampaignCodec.read(encoded.replace("\"LIVE_OBSERVATION\"", "\"NATIVE_SNAPSHOT\"")).isEmpty());
        assertTrue(CampaignCodec.read("{\"schema\":[[[[[[[[1]]]]]]]]}").isEmpty());
    }
}
