package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Exact source fields; unknown raw growth remains with the existing native-profile quarantine owner. */
final class NativeSparringCodec {
    private static final Set<String> FIELDS = Set.of("rule", "event", "discipline", "hunter", "opponent", "body",
            "opponent_body", "session", "opponent_session", "tournament", "match", "cycle", "started_tick",
            "completed_tick", "outcome", "evolution_revision", "catalogue_sha256", "uses", "opponent_uses");
    private static final Set<String> USE_FIELDS = Set.of("cast", "ability", "paid_tick", "hit_tick", "fatigue",
            "power_revision", "health_before", "health_after");
    private NativeSparringCodec() {}

    static CompoundTag write(NativeSparringReceipt value) {
        var tag = new CompoundTag();
        tag.putString("rule", NativeSparringReceipt.RULE); tag.putString("event", value.event().toString());
        tag.putString("discipline", value.discipline().name());
        tag.putString("hunter", value.hunter().toString()); tag.putString("opponent", value.opponent().toString());
        tag.putString("body", value.body().toString()); tag.putString("opponent_body", value.opponentBody().toString());
        tag.putString("session", value.session().toString()); tag.putString("opponent_session", value.opponentSession().toString());
        tag.putString("tournament", value.tournament().toString()); tag.putString("match", value.match().toString());
        tag.putLong("cycle", value.cycle()); tag.putLong("started_tick", value.startedTick());
        tag.putLong("completed_tick", value.completedTick()); tag.putString("outcome", value.outcome());
        if (value.winner() != null) tag.putString("winner", value.winner().toString());
        tag.putLong("evolution_revision", value.evolutionRevision()); tag.putString("catalogue_sha256", value.catalogueFingerprint());
        tag.put("uses", writeUses(value.uses())); tag.put("opponent_uses", writeUses(value.opponentUses()));
        return tag;
    }

    static NativeSparringReceipt read(CompoundTag tag) {
        var fields = new HashSet<>(FIELDS); if (tag.contains("winner")) fields.add("winner"); exact(tag, fields);
        if (!NativeSparringReceipt.RULE.equals(text(tag, "rule")) || !"ARCANE".equals(text(tag, "discipline")))
            throw new IllegalArgumentException("Unknown native sparring rule or discipline");
        var value = new NativeSparringReceipt(id(tag, "hunter"), id(tag, "opponent"), id(tag, "body"), id(tag, "opponent_body"),
                id(tag, "session"), id(tag, "opponent_session"), id(tag, "tournament"), id(tag, "match"),
                number(tag, "cycle"), number(tag, "started_tick"), number(tag, "completed_tick"), text(tag, "outcome"),
                tag.contains("winner") ? id(tag, "winner") : null, number(tag, "evolution_revision"),
                text(tag, "catalogue_sha256"), readUses(tag, "uses"), readUses(tag, "opponent_uses"));
        if (!id(tag, "event").equals(value.event())) throw new IllegalArgumentException("Native sparring source identity differs");
        return value;
    }

    private static ListTag writeUses(List<NativeSparringReceipt.Use> uses) {
        var list = new ListTag();
        for (var use : uses) {
            var tag = new CompoundTag(); tag.putString("cast", use.cast().toString()); tag.putString("ability", use.ability());
            tag.putLong("paid_tick", use.paidTick()); tag.putLong("hit_tick", use.hitTick()); tag.putInt("fatigue", use.fatigue());
            tag.putLong("power_revision", use.powerRevision()); tag.putFloat("health_before", use.healthBefore());
            tag.putFloat("health_after", use.healthAfter()); list.add(tag);
        }
        return list;
    }

    private static List<NativeSparringReceipt.Use> readUses(CompoundTag root, String field) {
        require(root, field, Tag.TAG_LIST);
        var raw = (ListTag) root.get(field);
        if (raw.getElementType() != Tag.TAG_COMPOUND || raw.size() != NativeSparringReceipt.TECHNIQUES.size())
            throw new IllegalArgumentException("Invalid native sparring technique count or type");
        var values = new ArrayList<NativeSparringReceipt.Use>();
        for (int index = 0; index < raw.size(); index++) {
            var tag = raw.getCompound(index); exact(tag, USE_FIELDS);
            require(tag, "fatigue", Tag.TAG_INT); require(tag, "health_before", Tag.TAG_FLOAT); require(tag, "health_after", Tag.TAG_FLOAT);
            values.add(new NativeSparringReceipt.Use(id(tag, "cast"), text(tag, "ability"), number(tag, "paid_tick"),
                    number(tag, "hit_tick"), tag.getInt("fatigue"), number(tag, "power_revision"),
                    tag.getFloat("health_before"), tag.getFloat("health_after")));
        }
        return List.copyOf(values);
    }

    private static UUID id(CompoundTag tag, String field) {
        String text = text(tag, field);
        if (text.length() != 36) throw new IllegalArgumentException("Invalid native sparring identity length");
        UUID value = UUID.fromString(text);
        if (!value.toString().equals(text)) throw new IllegalArgumentException("Noncanonical native sparring identity");
        return value;
    }
    private static String text(CompoundTag tag, String field) { require(tag, field, Tag.TAG_STRING); return tag.getString(field); }
    private static long number(CompoundTag tag, String field) { require(tag, field, Tag.TAG_LONG); return tag.getLong(field); }
    private static void require(CompoundTag tag, String field, int type) {
        if (!tag.contains(field, type)) throw new IllegalArgumentException("Invalid native sparring field: " + field);
    }
    private static void exact(CompoundTag tag, Set<String> fields) {
        if (!tag.getAllKeys().equals(fields)) throw new IllegalArgumentException("Unknown or missing native sparring fields");
    }
}
