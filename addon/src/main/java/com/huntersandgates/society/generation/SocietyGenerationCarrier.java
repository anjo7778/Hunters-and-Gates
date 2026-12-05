package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.data.SocietyHunterProfile;

/** Implemented only by the native society saved-data mixin. Server-thread use only. */
public interface SocietyGenerationCarrier {
    SocietyGenerationStorage.Snapshot hg$getGenerationSnapshot();

    boolean hg$initializeGeneration(SocietyGenerationSettings settings);
    boolean hg$initializeGeneration(SocietyGenerationSettings settings, FoundingGuildManifest guilds);

    /** Atomic founding configuration; only a fresh empty native owner can accept it. */
    boolean hg$initializeGeneration(SocietyGenerationSettings settings, FoundingGuildManifest guilds,
                                    FoundingIndependentRoster roster);

    /** Includes the immutable, explicitly budgeted guild-member roster. */
    boolean hg$initializeGeneration(SocietyGenerationSettings settings, FoundingGuildManifest guilds,
                                    FoundingIndependentRoster roster, FoundingGuildMemberRoster members);

    /**
     * The complete original manifest, optional frozen era policy, and matching chronology
     * install on the same fresh native owner. New policy-bearing settings require this path.
     */
    boolean hg$initializeGenerationWithHistory(SocietyGenerationSettings settings, FoundingGuildManifest guilds,
            FoundingIndependentRoster roster, FoundingGuildMemberRoster members,
            com.huntersandgates.history.WorldChronicle history);

    /** Called after the actual native scheduler has registered the expected founding slot. */
    void hg$commitIndependentSlot(int slot, SocietyHunterProfile profile);

    /** Internal native deserializer hook; not a runtime settings mutation API. */
    void hg$restoreGenerationSnapshot(SocietyGenerationStorage.Snapshot snapshot);
}
