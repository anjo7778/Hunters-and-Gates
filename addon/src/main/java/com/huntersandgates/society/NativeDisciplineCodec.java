package com.huntersandgates.society;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Strict, named discipline semantics; the containing original owner preserves rejected raw tags. */
final class NativeDisciplineCodec {
    private NativeDisciplineCodec() {}
    static CompoundTag write(NativeDisciplineTalents value) {
        var root = new CompoundTag(); root.putInt("schema", value.lastSparring() == null ? 1 : 2);
        root.putString("rule", NativeDisciplineTalents.RULE); root.putString("hunter", value.hunter().toString());
        var entries = new CompoundTag();
        value.disciplines().forEach((discipline, aptitude) -> {
            var entry = new CompoundTag(); entry.putInt("initial_permille", aptitude.initialPermille());
            entry.putLong("earned_permille", aptitude.earnedPermille()); entries.put(discipline.name(), entry);
        });
        root.put("disciplines", entries);
        if (value.lastLesson() != null) root.put("last_lesson", writeLesson(value.lastLesson()));
        if (value.lastSparring() != null) root.put("last_sparring", NativeSparringCodec.write(value.lastSparring()));
        return root;
    }
    static NativeDisciplineTalents read(CompoundTag root) {
        var fields = new HashSet<>(Set.of("schema", "rule", "hunter", "disciplines"));
        if (root.contains("last_lesson")) fields.add("last_lesson");
        require(root, "schema", Tag.TAG_INT); int schema = root.getInt("schema");
        if (schema == 2) fields.add("last_sparring");
        exact(root, fields);
        if ((schema != 1 && schema != 2) || !text(root, "rule").equals(NativeDisciplineTalents.RULE))
            throw new IllegalArgumentException("Unknown native discipline rules");
        require(root, "disciplines", Tag.TAG_COMPOUND);
        var entries = root.getCompound("disciplines");
        var names = new HashSet<String>();
        for (var discipline : NativeDisciplineTalents.Discipline.values()) names.add(discipline.name());
        exact(entries, names);
        var values = new EnumMap<NativeDisciplineTalents.Discipline, NativeDisciplineTalents.Aptitude>(NativeDisciplineTalents.Discipline.class);
        for (var discipline : NativeDisciplineTalents.Discipline.values()) {
            require(entries, discipline.name(), Tag.TAG_COMPOUND);
            var entry = entries.getCompound(discipline.name());
            exact(entry, Set.of("initial_permille", "earned_permille")); require(entry, "initial_permille", Tag.TAG_INT);
            values.put(discipline, new NativeDisciplineTalents.Aptitude(entry.getInt("initial_permille"), number(entry, "earned_permille")));
        }
        if (root.contains("last_lesson")) require(root, "last_lesson", Tag.TAG_COMPOUND);
        if (schema == 2) require(root, "last_sparring", Tag.TAG_COMPOUND);
        return new NativeDisciplineTalents(identity(root, "hunter"), values,
                root.contains("last_lesson") ? readLesson(root.getCompound("last_lesson")) : null,
                schema == 2 ? NativeSparringCodec.read(root.getCompound("last_sparring")) : null);
    }
    private static CompoundTag writeLesson(NativePaidLessonReceipt value) {
        var root = new CompoundTag(); root.putString("rule", NativePaidLessonReceipt.RULE);
        root.putString("event", value.event().toString()); root.putString("hunter", value.hunter().toString());
        root.putString("teacher", value.teacher().toString()); root.putString("discipline", value.discipline().name());
        root.putLong("cycle", value.cycle()); root.putLong("training_sessions", value.trainingSessions());
        root.putLong("tuition", value.tuition()); root.putLong("raw_xp", value.rawXp());
        return root;
    }
    private static NativePaidLessonReceipt readLesson(CompoundTag root) {
        exact(root, Set.of("rule", "event", "hunter", "teacher", "discipline", "cycle", "training_sessions", "tuition", "raw_xp"));
        if (!text(root, "rule").equals(NativePaidLessonReceipt.RULE)) throw new IllegalArgumentException("Unknown native lesson rules");
        var value = new NativePaidLessonReceipt(identity(root, "hunter"), identity(root, "teacher"),
                NativeDisciplineTalents.Discipline.valueOf(text(root, "discipline")), number(root, "cycle"),
                number(root, "training_sessions"), number(root, "tuition"), number(root, "raw_xp"));
        if (!identity(root, "event").equals(value.event())) throw new IllegalArgumentException("Native lesson source identity mismatch");
        return value;
    }
    private static UUID identity(CompoundTag root, String field) {
        String text = text(root, field); UUID id = UUID.fromString(text);
        if (!id.toString().equals(text)) throw new IllegalArgumentException("Noncanonical native discipline identity");
        return id;
    }
    private static String text(CompoundTag root, String field) { require(root, field, Tag.TAG_STRING); return root.getString(field); }
    private static long number(CompoundTag root, String field) { require(root, field, Tag.TAG_LONG); return root.getLong(field); }
    private static void require(CompoundTag root, String field, int type) {
        if (!root.contains(field, type)) throw new IllegalArgumentException("Invalid native discipline field: " + field);
    }
    private static void exact(CompoundTag root, Set<String> fields) {
        if (!root.getAllKeys().equals(fields)) throw new IllegalArgumentException("Unknown or missing native discipline fields");
    }
}
