package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import static com.huntersandgates.society.NativeDivineEvolutionState.*;

/** Strict optional original-profile field. Parsing is never an award or a live encounter capability. */
public final class NativeDivineEvolutionCodec {
    public static final String KEY = "huntersgates_divine_evolution";
    private static final Set<String> QUALIFIED = Set.of("schema", "route_version", "family", "hunter", "world_seed", "authority", "qualification");
    private static final Set<String> ASCENDED = Set.of("schema", "route_version", "family", "hunter", "world_seed", "authority", "qualification", "ascension");
    private static final Set<String> AUTHORITY = Set.of("partial_fragment", "partial_attuned_at", "partial_certified_at",
            "complete_fragment", "complete_attuned_at", "complete_certified_at");
    private static final Set<String> ADMISSION = Set.of("hunter", "body", "cast_session", "player", "party", "gate", "instance",
            "dimension", "template", "dungeon", "room", "boss_type", "encounter", "marker", "boss", "admitted_at",
            "catalogue_fingerprint", "power_policy_revision", "evolution_revision");
    private static final Set<String> CAST = Set.of("identity", "body", "session", "ability", "catalogue_fingerprint",
            "policy_revision", "paid_at", "paid_fatigue");
    private static final Set<String> DAMAGE = Set.of("cast", "target", "tick", "health_before", "health_after", "altar_window_ticks");
    private static final Set<String> SUPPORT = Set.of("cast", "kind", "recipient", "aggressor", "native_event", "tick", "available", "contributed");
    private static final Set<String> RECEIPT = Set.of("admission", "damage", "support", "death_tick", "drops_tick");
    private NativeDivineEvolutionCodec() {}

    /**
     * A decoded profile slot, including absence or an unreadable original value. No reference to
     * caller-owned NBT is retained or returned. Unknown data keeps every original field and type.
     */
    public static final class Slot {
        private final NativeDivineEvolutionState state;
        private final Tag quarantine;
        private Slot(NativeDivineEvolutionState state, Tag quarantine) {
            this.state = state; this.quarantine = quarantine == null ? null : preserve(quarantine);
        }
        public NativeDivineEvolutionState state() { return state; }
        public boolean present() { return state != null || quarantine != null; }
        public boolean quarantined() { return quarantine != null; }
        public Tag encoded() { return quarantine != null ? preserve(quarantine) : state != null ? write(state) : null; }
    }

    /**
     * CompoundTag.copy() changes map capacity and can reorder serialized fields. Preserve this
     * opaque field's existing iteration order, including through the native owner's later copy.
     * This retains the original NBT payload; it makes no claim about whole-file compression.
     */
    private static final class PreservedCompound extends CompoundTag {
        private PreservedCompound(Map<String, Tag> values) { super(values); }
        @Override public CompoundTag copy() { return (CompoundTag) preserve(this); }
    }
    private static Tag preserve(Tag original) {
        if (original instanceof CompoundTag compound) {
            var values = new LinkedHashMap<String, Tag>();
            for (var key : compound.getAllKeys()) values.put(key, preserve(compound.get(key)));
            return new PreservedCompound(values);
        }
        if (original instanceof ListTag list) {
            // Native copy also retains the element-type byte of an empty list.
            if (list.isEmpty()) return list.copy();
            var result = new ListTag();
            for (int index = 0; index < list.size(); index++) result.add(preserve(list.get(index)));
            return result;
        }
        return original.copy();
    }

    /** Foreign, malformed, future-schema and wrong-type fields remain opaque and unusable. */
    public static Slot decode(UUID originalHunter, Tag encoded) {
        if (encoded == null) return new Slot(null, null);
        try {
            if (!(encoded instanceof CompoundTag tag)) throw new IllegalArgumentException("Divine evolution is not a compound");
            var state = read(tag);
            if (!state.hunter().equals(originalHunter)) throw new IllegalArgumentException("Divine evolution owner mismatch");
            return new Slot(state, null);
        } catch (RuntimeException malformed) {
            return new Slot(null, encoded);
        }
    }

    public static CompoundTag write(NativeDivineEvolutionState state) {
        var tag = new CompoundTag();
        tag.putInt("schema", 1); tag.putInt("route_version", ROUTE_VERSION); tag.putString("family", FAMILY);
        put(tag, "hunter", state.hunter()); tag.putLong("world_seed", state.worldSeed());
        tag.put("authority", writeAuthority(state.authority())); tag.put("qualification", writeReceipt(state.qualification()));
        if (state.ascension() != null) tag.put("ascension", writeReceipt(state.ascension()));
        return tag;
    }

    public static NativeDivineEvolutionState read(CompoundTag tag) {
        exact(tag, tag.contains("ascension") ? ASCENDED : QUALIFIED);
        if (integer(tag, "schema") != 1 || integer(tag, "route_version") != ROUTE_VERSION || !text(tag, "family").equals(FAMILY))
            throw new IllegalArgumentException("Unknown Divine evolution schema, route or family");
        return new NativeDivineEvolutionState(id(tag, "hunter"), number(tag, "world_seed"), readAuthority(compound(tag, "authority")),
                readReceipt(compound(tag, "qualification")), tag.contains("ascension") ? readReceipt(compound(tag, "ascension")) : null);
    }

    private static CompoundTag writeAuthority(Authority value) {
        var tag = new CompoundTag(); put(tag, "partial_fragment", value.partialFragment());
        tag.putLong("partial_attuned_at", value.partialAttunedAt()); tag.putLong("partial_certified_at", value.partialCertifiedAt());
        put(tag, "complete_fragment", value.completeFragment()); tag.putLong("complete_attuned_at", value.completeAttunedAt());
        tag.putLong("complete_certified_at", value.completeCertifiedAt()); return tag;
    }
    private static Authority readAuthority(CompoundTag tag) {
        exact(tag, AUTHORITY);
        return new Authority(id(tag, "partial_fragment"), number(tag, "partial_attuned_at"), number(tag, "partial_certified_at"),
                id(tag, "complete_fragment"), number(tag, "complete_attuned_at"), number(tag, "complete_certified_at"));
    }
    private static CompoundTag writeAdmission(Admission value) {
        var tag = new CompoundTag(); put(tag, "hunter", value.hunter()); put(tag, "body", value.body());
        put(tag, "cast_session", value.castSession()); put(tag, "player", value.player()); put(tag, "party", value.party());
        put(tag, "gate", value.gate()); put(tag, "instance", value.instance()); tag.putString("dimension", value.dimension());
        tag.putString("template", value.template().name()); tag.putString("dungeon", value.template().dungeon());
        tag.putString("room", value.template().room()); tag.putString("boss_type", value.template().bossType());
        tag.putString("encounter", value.encounter()); tag.putString("marker", value.marker()); put(tag, "boss", value.boss());
        tag.putLong("admitted_at", value.admittedAt()); tag.putString("catalogue_fingerprint", value.catalogueFingerprint());
        tag.putLong("power_policy_revision", value.powerPolicyRevision()); tag.putLong("evolution_revision", value.evolutionRevision());
        return tag;
    }
    private static Admission readAdmission(CompoundTag tag) {
        exact(tag, ADMISSION); var template = Template.valueOf(text(tag, "template"));
        if (!template.dungeon().equals(text(tag, "dungeon")) || !template.room().equals(text(tag, "room"))
                || !template.bossType().equals(text(tag, "boss_type")))
            throw new IllegalArgumentException("Divine template disagrees with the exact native dungeon, room or boss");
        return new Admission(id(tag, "hunter"), id(tag, "body"), id(tag, "cast_session"), id(tag, "player"), id(tag, "party"),
                id(tag, "gate"), id(tag, "instance"), text(tag, "dimension"), template, text(tag, "encounter"), text(tag, "marker"),
                id(tag, "boss"), number(tag, "admitted_at"), text(tag, "catalogue_fingerprint"),
                number(tag, "power_policy_revision"), number(tag, "evolution_revision"));
    }
    private static CompoundTag writeCast(PaidCast value) {
        var tag = new CompoundTag(); put(tag, "identity", value.identity()); put(tag, "body", value.body());
        put(tag, "session", value.session()); tag.putString("ability", value.ability());
        tag.putString("catalogue_fingerprint", value.catalogueFingerprint()); tag.putLong("policy_revision", value.policyRevision());
        tag.putLong("paid_at", value.paidAt()); tag.putInt("paid_fatigue", value.paidFatigue()); return tag;
    }
    private static PaidCast readCast(CompoundTag tag) {
        exact(tag, CAST);
        return new PaidCast(id(tag, "identity"), id(tag, "body"), id(tag, "session"), text(tag, "ability"),
                text(tag, "catalogue_fingerprint"), number(tag, "policy_revision"), number(tag, "paid_at"), integer(tag, "paid_fatigue"));
    }
    private static CompoundTag writeDamage(Damage value) {
        var tag = new CompoundTag(); tag.put("cast", writeCast(value.cast())); put(tag, "target", value.target());
        tag.putLong("tick", value.tick()); tag.putDouble("health_before", value.healthBefore());
        tag.putDouble("health_after", value.healthAfter()); tag.putLong("altar_window_ticks", value.altarWindowTicks()); return tag;
    }
    private static Damage readDamage(CompoundTag tag) {
        exact(tag, DAMAGE);
        return new Damage(readCast(compound(tag, "cast")), id(tag, "target"), number(tag, "tick"), decimal(tag, "health_before"),
                decimal(tag, "health_after"), number(tag, "altar_window_ticks"));
    }
    private static CompoundTag writeSupport(Support value) {
        var tag = new CompoundTag(); tag.put("cast", writeCast(value.cast())); tag.putString("kind", value.kind().name());
        put(tag, "recipient", value.recipient()); put(tag, "aggressor", value.aggressor()); put(tag, "native_event", value.nativeEvent());
        tag.putLong("tick", value.tick()); tag.putDouble("available", value.available()); tag.putDouble("contributed", value.contributed());
        return tag;
    }
    private static Support readSupport(CompoundTag tag) {
        exact(tag, SUPPORT);
        return new Support(readCast(compound(tag, "cast")), SupportKind.valueOf(text(tag, "kind")), id(tag, "recipient"),
                id(tag, "aggressor"), id(tag, "native_event"), number(tag, "tick"), decimal(tag, "available"), decimal(tag, "contributed"));
    }
    private static CompoundTag writeReceipt(Receipt value) {
        var tag = new CompoundTag(); tag.put("admission", writeAdmission(value.admission()));
        var damage = new ListTag(); value.damage().forEach(hit -> damage.add(writeDamage(hit))); tag.put("damage", damage);
        tag.put("support", writeSupport(value.support())); tag.putLong("death_tick", value.deathTick());
        tag.putLong("drops_tick", value.dropsTick()); return tag;
    }
    private static Receipt readReceipt(CompoundTag tag) {
        exact(tag, RECEIPT); require(tag, "damage", Tag.TAG_LIST); var list = (ListTag) tag.get("damage");
        if (list.size() != OFFENSIVE_CASTS || list.getElementType() != Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Divine offensive evidence is not the exact bounded compound list");
        var damage = new ArrayList<Damage>(OFFENSIVE_CASTS);
        for (int index = 0; index < OFFENSIVE_CASTS; index++) damage.add(readDamage(list.getCompound(index)));
        return new Receipt(readAdmission(compound(tag, "admission")), damage, readSupport(compound(tag, "support")),
                number(tag, "death_tick"), number(tag, "drops_tick"));
    }
    private static void exact(CompoundTag tag, Set<String> keys) {
        if (tag == null || !tag.getAllKeys().equals(keys)) throw new IllegalArgumentException("Unknown or missing Divine evolution fields");
    }
    private static void put(CompoundTag tag, String key, UUID value) { tag.putString(key, value.toString()); }
    private static UUID id(CompoundTag tag, String key) {
        var text = text(tag, key); var id = UUID.fromString(text);
        if (!id.toString().equals(text)) throw new IllegalArgumentException("Noncanonical Divine provenance identity");
        return id;
    }
    private static String text(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_STRING); var text = tag.getString(key);
        if (text.isEmpty() || text.length() > 160) throw new IllegalArgumentException("Invalid Divine evolution text");
        return text;
    }
    private static CompoundTag compound(CompoundTag tag, String key) { require(tag, key, Tag.TAG_COMPOUND); return tag.getCompound(key); }
    private static long number(CompoundTag tag, String key) { require(tag, key, Tag.TAG_LONG); return tag.getLong(key); }
    private static int integer(CompoundTag tag, String key) { require(tag, key, Tag.TAG_INT); return tag.getInt(key); }
    private static double decimal(CompoundTag tag, String key) { require(tag, key, Tag.TAG_DOUBLE); return tag.getDouble(key); }
    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid Divine evolution field: " + key);
    }
}
