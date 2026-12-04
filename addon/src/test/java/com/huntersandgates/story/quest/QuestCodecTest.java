package com.huntersandgates.story.quest;

import static com.huntersandgates.story.quest.QuestProgress.*;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuestCodecTest {
    @Test void livePausedAndCompleteRecordsRoundTripWithoutLosingIdentityOrEvidence() {
        var state = QuestProgressTest.begin(QuestProgressTest.reach(4), NativeProof.NONE);
        UUID enemy = state.run().enemies().getFirst(); state = state.defeated(enemy).inspect(0).withdraw();
        assertEquals(state, QuestCodec.read(QuestCodec.write(state), state.owner()).orElseThrow());
        var ended = QuestProgressTest.reach(6).choose("SEEKER");
        ended = QuestProgressTest.finish(QuestProgressTest.begin(ended, NativeProof.NONE)).advance(100);
        assertEquals(ended, QuestCodec.read(QuestCodec.write(ended), ended.owner()).orElseThrow());
        assertTrue(QuestCodec.write(ended).length() < QuestCodec.MAX_CHARS);
    }

    @Test void unreadableUnknownAndForeignRecordsFailClosedRatherThanReturningNewProgress() {
        var owner = UUID.randomUUID(); var state = QuestProgress.empty(owner).start(0); String raw = QuestCodec.write(state);
        assertEquals(QuestProgress.empty(owner), QuestCodec.read("", owner).orElseThrow());
        assertTrue(QuestCodec.read(raw, UUID.randomUUID()).isEmpty());
        assertTrue(QuestCodec.read(raw.replace("\"schema\":1", "\"schema\":2"), owner).isEmpty());
        assertTrue(QuestCodec.read(raw.substring(0, raw.length() - 1), owner).isEmpty());
        assertTrue(QuestCodec.read(raw + "{}", owner).isEmpty());
        assertTrue(QuestCodec.read(" ", owner).isEmpty());
        assertTrue(QuestCodec.read("x".repeat(QuestCodec.MAX_CHARS + 1), owner).isEmpty());
        assertTrue(QuestCodec.read(null, owner).isEmpty());
    }

    @Test void duplicateFieldsCoercionUnknownEnumsOverflowAndUnknownKeysAreRejected() {
        UUID owner = UUID.randomUUID(); String raw = QuestCodec.write(QuestProgress.empty(owner).start(0));
        for (String altered : new String[]{
                raw.replace("\"schema\":1", "\"schema\":1,\"schema\":1"),
                raw.replace("\"revision\":1", "\"revision\":9223372036854775808"),
                raw.replace("\"slot\":0", "\"slot\":0.5"),
                raw.replace("\"started\":true", "\"started\":\"true\""),
                raw.replace("\"phase\":\"READY\"", "\"phase\":\"COMPLETE_FROM_CLIENT\""),
                raw.replace("\"actors\":[]", "\"actors\":null"),
                raw.replace("\"schema\":1", "\"unexpected\":true,\"schema\":1"),
                raw.replace("\"schema\":1", "schema:1")})
            assertTrue(QuestCodec.read(altered, owner).isEmpty(), altered);
    }

    @Test void anUnobservedClearOrForeignDeathCannotBeSmuggledIntoAReadableSave() {
        var state = QuestProgressTest.begin(QuestProgress.empty(UUID.randomUUID()).start(0), NativeProof.NONE);
        var tree = JsonParser.parseString(QuestCodec.write(state)).getAsJsonObject();
        tree.addProperty("phase", "CLEARED");
        assertTrue(QuestCodec.read(tree.toString(), state.owner()).isEmpty());
        tree.addProperty("phase", "ACTIVE");
        tree.getAsJsonObject("run").getAsJsonArray("defeated").add(UUID.randomUUID().toString());
        assertTrue(QuestCodec.read(tree.toString(), state.owner()).isEmpty());
    }

    @Test void excessiveActorsAndDeepStructuresAreBounded() {
        UUID owner = UUID.randomUUID(); String raw = QuestCodec.write(QuestProgress.empty(owner).start(0));
        assertTrue(QuestCodec.read(raw.replace("\"actors\":[]", "\"actors\":[" + "[".repeat(20) + "0" + "]".repeat(20) + "]"), owner).isEmpty());
        assertTrue(QuestCodec.read(raw.replace("\"history\":[]", "\"history\":[" + "0,".repeat(20) + "0]"), owner).isEmpty());
    }
}
