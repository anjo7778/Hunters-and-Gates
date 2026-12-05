package com.huntersandgates.history;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.history.WorldChronicle.*;

class GeneratedFoundingHistoryTest {
    private static final UUID REGION = new UUID(716, 1), HUNTER = new UUID(716, 2), GUILD = new UUID(716, 3);

    @Test void generatedIdentitiesPersistAsBackstoryWithoutEarnedAchievementsOrMilestones() {
        var history = WorldChronicle.newWorld(5, 7, 0, Era.VETERAN, List.of(REGION));
        var actor = context(10, Kind.GENERATED_HUNTER_BACKGROUND, List.of(HUNTER));
        var guild = context(11, Kind.GENERATED_GUILD_BACKGROUND, List.of(GUILD, HUNTER));
        assertEquals(Result.ADDED, history.attachGeneratedFoundingContext(actor));
        assertEquals(Result.ADDED, history.attachGeneratedFoundingContext(guild));
        assertEquals(Result.DUPLICATE, history.attachGeneratedFoundingContext(actor));
        assertFalse(history.hasMilestone(REGION, Kind.GENERATED_HUNTER_BACKGROUND));
        assertFalse(history.hasMilestone(REGION, Kind.HUNTER_RAID_CLEAR));
        assertFalse(history.hasMilestone(REGION, Kind.GUILD_FUNCTIONAL_OBSERVED));
        assertTrue(HistoricalLegacy.view(history, HUNTER, id -> true).isEmpty());
        var saved = ChronicleCodec.decode(ChronicleCodec.encode(history));
        assertEquals(history.snapshot(), saved.snapshot());
        assertEquals(List.of(HUNTER), saved.archivedEvent(actor.id()).orElseThrow().subjects());
        assertEquals(List.of(GUILD, HUNTER), saved.archivedEvent(guild.id()).orElseThrow().subjects());
        assertTrue(saved.publicPage(0, 128).stream().allMatch(e -> e.subjects().isEmpty()),
                "Default archive cannot disclose generated identities");
    }

    @Test void generatedContextCannotEnterLiveQueueRetrofitMigratedWorldOrClaimRaidOutcomes() {
        var fresh = WorldChronicle.newWorld(5, 0, Era.ESTABLISHED, List.of(REGION));
        var context = context(10, Kind.GENERATED_HUNTER_BACKGROUND, List.of(HUNTER));
        assertThrows(IllegalArgumentException.class, () -> fresh.observe(context));
        assertThrows(IllegalArgumentException.class, () -> fresh.enqueue(context));
        var existing = WorldChronicle.existingWorld(5, 0, Era.VETERAN, List.of(REGION));
        assertThrows(IllegalArgumentException.class, () -> existing.attachGeneratedFoundingContext(context));
        assertThrows(IllegalArgumentException.class, () -> fresh.attachGeneratedFoundingContext(
                context(11, Kind.GENERATED_HUNTER_BACKGROUND, List.of())));
        assertThrows(IllegalArgumentException.class, () -> WorldChronicle.restore(new Snapshot(
                GENERATION_VERSION, 5, 0, Era.ESTABLISHED, false, List.of(REGION),
                List.of(context(11, Kind.GENERATED_HUNTER_BACKGROUND, List.of())))),
                "A redacted public projection cannot be loaded as internal founding evidence");
        assertThrows(IllegalArgumentException.class, () -> new Event(new UUID(716, 12), -1, REGION,
                Kind.RAID_CLEARED, Origin.BACKSTORY, Visibility.PUBLIC, List.of(HUNTER), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Event(new UUID(716, 13), -1, REGION,
                Kind.EARLY_GATE_ACCOUNTS, Origin.BACKSTORY, Visibility.PUBLIC, List.of(HUNTER), List.of()));
        assertThrows(IllegalArgumentException.class, () -> fresh.attachGeneratedFoundingContext(
                new Event(new UUID(716, 14), 0, REGION, Kind.GENERATED_HUNTER_BACKGROUND,
                        Origin.BACKSTORY, Visibility.PUBLIC, List.of(HUNTER), List.of())));
    }

    @Test void industrialMilestoneRequiresItsOwnCommittedSourceAndSurvivesCodec() {
        var history = WorldChronicle.newWorld(5, 0, Era.FIRST_AWAKENING, List.of(REGION));
        history.observe(new Event(new UUID(716, 20), 1, REGION, Kind.MARKET_TRADE_OBSERVED,
                Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of()));
        assertTrue(history.hasMilestone(REGION, Kind.MARKET_TRADE_OBSERVED));
        assertFalse(history.hasMilestone(REGION, Kind.HUNTER_INDUSTRY_OBSERVED));
        history.observe(new Event(new UUID(716, 21), 2, REGION, Kind.HUNTER_INDUSTRY_OBSERVED,
                Origin.COMMITTED, Visibility.PUBLIC, List.of(new UUID(716, 25)), List.of()));
        var restored = ChronicleCodec.decode(ChronicleCodec.encode(history));
        assertTrue(restored.hasMilestone(REGION, Kind.HUNTER_INDUSTRY_OBSERVED));
        assertEquals(List.of(new UUID(716, 25)), restored.archivedEvent(new UUID(716, 21)).orElseThrow().subjects());
        assertTrue(restored.milestone(REGION, Kind.HUNTER_INDUSTRY_OBSERVED).orElseThrow().subjects().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> history.observe(new Event(new UUID(716, 24), 3, REGION,
                Kind.HUNTER_INDUSTRY_OBSERVED, Origin.COMMITTED, Visibility.PUBLIC, List.of(), List.of())));
        assertThrows(IllegalArgumentException.class, () -> new Event(new UUID(716, 22), 3, REGION,
                Kind.HUNTER_INDUSTRY_OBSERVED, Origin.RUMOR, Visibility.PUBLIC, List.of(), List.of()));
    }

    @Test void privateAwakeningWitnessStaysPrivateAndInboxEvidenceIsRecoverable() {
        var history = WorldChronicle.newWorld(5, 0, Era.FIRST_AWAKENING, List.of(REGION));
        assertFalse(AwakeningHistorySource.hasWitness(history, HUNTER));
        var witnessed = AwakeningHistorySource.witnessed(HUNTER, REGION, 3);
        assertEquals(Offer.QUEUED, history.capture(witnessed));
        assertTrue(AwakeningHistorySource.hasWitness(history, HUNTER));
        assertEquals(witnessed, AwakeningHistorySource.witnessedEvent(history, HUNTER).orElseThrow());
        assertFalse(history.hasMilestone(REGION, Kind.AWAKENING));
        var loaded = ChronicleCodec.decode(ChronicleCodec.encode(history));
        assertTrue(AwakeningHistorySource.hasWitness(loaded, HUNTER));
        loaded.drain(1);
        assertTrue(loaded.publicPage(0, 128).isEmpty());
        assertFalse(loaded.hasMilestone(REGION, Kind.AWAKENING_WITNESSED_PRIVATE));
    }

    @Test void busyIndustryRetainsOnlyFirstActualRegionalReceiptIncludingPendingAndReload() {
        var history = WorldChronicle.newWorld(5, 0, Era.FIRST_AWAKENING, List.of(REGION));
        UUID firstReceipt = new UUID(716, 1000);
        for (int i = 0; i < 1000; i++) {
            int receipt = i;
            HunterIndustryHistorySource.first(history, REGION, 1 + i, new UUID(716, 1000 + receipt))
                    .ifPresent(history::capture);
        }
        assertEquals(1, history.pendingCount());
        assertEquals(0, history.archivedCount());
        var restored = ChronicleCodec.decode(ChronicleCodec.encode(history));
        assertTrue(HunterIndustryHistorySource.first(restored, REGION, 2000, new UUID(716, 3000)).isEmpty());
        restored.drain(1);
        assertEquals(1, restored.archivedCount());
        assertEquals(List.of(firstReceipt), restored.archivedEvent(HunterIndustryHistorySource.id(REGION)).orElseThrow().subjects());
        assertTrue(restored.hasMilestone(REGION, Kind.HUNTER_INDUSTRY_OBSERVED));
        assertTrue(HunterIndustryHistorySource.first(restored, REGION, 2001, new UUID(716, 3001)).isEmpty());
    }

    private static Event context(long id, Kind kind, List<UUID> subjects) {
        return new Event(new UUID(716, id), -30, REGION, kind, Origin.BACKSTORY,
                Visibility.PUBLIC, subjects, List.of());
    }
}
