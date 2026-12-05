package com.huntersandgates.immersion;

import java.util.ArrayList;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

/** Unknown permission is retained verbatim and can never authorize original mining. */
public final class NativeNpcMiningStorage {
    public static final String KEY = "huntersgates_npc_mining";
    private static final Set<String> KEYS = Set.of("schema", "id", "gate", "guild", "guild_owner", "team",
            "crew", "claim_tick", "admitted_tick", "start_cycle", "policy_revision", "end");
    private NativeNpcMiningStorage() {}

    public static final class Read {
        private final NativeNpcMiningSession session;
        private final Tag raw;
        private Read(NativeNpcMiningSession session, Tag raw) {
            this.session = session; this.raw = raw == null ? null : raw.copy();
        }
        public NativeNpcMiningSession session() { return session; }
        public boolean quarantined() { return raw != null; }
        public boolean absent() { return session == null && raw == null; }
        public Tag raw() { return raw == null ? null : raw.copy(); }
    }

    public static Read absent() { return new Read(null, null); }
    public static Read issued(NativeNpcMiningSession session) {
        return new Read(java.util.Objects.requireNonNull(session), null);
    }

    public static Read read(Tag original) {
        if (original == null) return absent();
        try {
            if (!(original instanceof CompoundTag tag) || !tag.getAllKeys().equals(KEYS)
                    || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != 1)
                throw new IllegalArgumentException("Unsupported NPC mining permission");
            for (String key : Set.of("id", "gate", "guild", "guild_owner", "team"))
                if (!tag.hasUUID(key)) throw new IllegalArgumentException("Missing original mining identity");
            for (String key : Set.of("claim_tick", "admitted_tick", "start_cycle", "policy_revision"))
                if (!tag.contains(key, Tag.TAG_LONG)) throw new IllegalArgumentException("Invalid original mining checkpoint");
            if (!(tag.get("crew") instanceof ListTag list) || list.isEmpty()
                    || list.size() > NativeNpcMiningSession.MAX_CREW || list.getElementType() != Tag.TAG_INT_ARRAY
                    || !tag.contains("end", Tag.TAG_STRING)) throw new IllegalArgumentException("Invalid original mining roster");
            var crew = new ArrayList<java.util.UUID>();
            for (Tag item : list) crew.add(NbtUtils.loadUUID(item));
            return issued(new NativeNpcMiningSession(tag.getUUID("id"), tag.getUUID("gate"), tag.getUUID("guild"),
                    tag.getUUID("guild_owner"), tag.getUUID("team"), crew, tag.getLong("claim_tick"),
                    tag.getLong("admitted_tick"), tag.getLong("start_cycle"), tag.getLong("policy_revision"),
                    NativeNpcMiningSession.End.valueOf(tag.getString("end"))));
        } catch (RuntimeException invalid) { return new Read(null, original); }
    }

    public static CompoundTag write(NativeNpcMiningSession session) {
        CompoundTag tag = new CompoundTag(); tag.putInt("schema", 1);
        tag.putUUID("id", session.id()); tag.putUUID("gate", session.gate()); tag.putUUID("guild", session.guild());
        tag.putUUID("guild_owner", session.guildOwner()); tag.putUUID("team", session.team());
        ListTag crew = new ListTag(); session.crew().forEach(id -> crew.add(NbtUtils.createUUID(id))); tag.put("crew", crew);
        tag.putLong("claim_tick", session.claimTick()); tag.putLong("admitted_tick", session.admittedTick());
        tag.putLong("start_cycle", session.startCycle()); tag.putLong("policy_revision", session.policyRevision());
        tag.putString("end", session.end().name()); return tag;
    }

    public static void write(NativeNpcMiningCarrier carrier, CompoundTag originalOutput) {
        Read state = carrier.hg$getNpcMining();
        if (state == null || state.absent()) return;
        originalOutput.put(KEY, state.quarantined() ? state.raw() : write(state.session()));
    }
}
