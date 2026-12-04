package com.huntersandgates.policy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Strict optional extension of the original world-power save, with no new SavedData owner. */
final class AuthorityLedgerNbt {
    static CompoundTag write(AuthorityLedger ledger) {
        var root = new CompoundTag(); root.putInt("schema", 1);
        var fragments = new ListTag();
        ledger.fragments().values().stream().sorted(Comparator.comparing(f -> f.identity().toString())).forEach(f -> {
            var tag = new CompoundTag(); tag.putUUID("identity", f.identity()); tag.putUUID("token", f.token());
            tag.putUUID("drop", f.originalDrop()); tag.putString("holder", f.owner().holder().key());
            tag.putString("family", f.owner().family()); tag.putString("custody", f.custody().name());
            tag.putUUID("instance", f.source().instance()); tag.putString("encounter", f.source().encounter());
            tag.putString("marker", f.source().marker()); tag.putLong("tick", f.source().tick()); fragments.add(tag);
        });
        root.put("fragments", fragments);
        var grants = new ListTag();
        ledger.grants().values().stream().sorted(Comparator.comparing(g -> g.owner().holder().key()+"/"+g.owner().family())).forEach(g -> {
            var tag = new CompoundTag(); tag.putString("holder", g.owner().holder().key()); tag.putString("family", g.owner().family());
            tag.put("partial", write(g.partial()));
            if (g.complete() != null) tag.put("complete", write(g.complete()));
            grants.add(tag);
        });
        root.put("grants", grants); return root;
    }

    private static CompoundTag write(AuthorityLedger.Attunement value) {
        var tag = new CompoundTag(); tag.putUUID("fragment", value.fragment());
        tag.putLong("attuned_at", value.attunedAt()); tag.putLong("certified_at", value.certifiedAt()); return tag;
    }

    static AuthorityLedger read(CompoundTag root) {
        fields(root, Set.of("schema", "fragments", "grants")); require(root, "schema", Tag.TAG_INT);
        if (root.getInt("schema") != 1) throw new IllegalArgumentException("Unknown Authority archive schema");
        var fragments = new ArrayList<AuthorityLedger.Fragment>();
        for (var raw : list(root, "fragments", AuthorityLedger.MAX_FRAGMENTS)) {
            var tag = (CompoundTag) raw;
            fields(tag, Set.of("identity", "token", "drop", "holder", "family", "custody", "instance", "encounter", "marker", "tick"));
            for (String name : Set.of("identity", "token", "drop", "instance")) if (!tag.hasUUID(name)) throw new IllegalArgumentException("Missing fragment identity");
            for (String name : Set.of("holder", "family", "custody", "encounter", "marker")) require(tag, name, Tag.TAG_STRING);
            require(tag, "tick", Tag.TAG_LONG);
            fragments.add(new AuthorityLedger.Fragment(tag.getUUID("identity"), tag.getUUID("token"), tag.getUUID("drop"), key(tag),
                    new AuthorityLedger.Source(tag.getUUID("instance"), tag.getString("encounter"), tag.getString("marker"), tag.getLong("tick")),
                    AuthorityLedger.Custody.valueOf(tag.getString("custody"))));
        }
        var grants = new ArrayList<AuthorityLedger.Grant>();
        for (var raw : list(root, "grants", AuthorityLedger.MAX_GRANTS)) {
            var tag = (CompoundTag) raw;
            fields(tag, tag.contains("complete") ? Set.of("holder", "family", "partial", "complete") : Set.of("holder", "family", "partial"));
            require(tag, "holder", Tag.TAG_STRING); require(tag, "family", Tag.TAG_STRING); require(tag, "partial", Tag.TAG_COMPOUND);
            if (tag.contains("complete")) require(tag, "complete", Tag.TAG_COMPOUND);
            grants.add(new AuthorityLedger.Grant(key(tag), readAttunement(tag.getCompound("partial")),
                    tag.contains("complete") ? readAttunement(tag.getCompound("complete")) : null));
        }
        return new AuthorityLedger(fragments, grants);
    }

    private static AuthorityLedger.Key key(CompoundTag tag) {
        if (tag.getString("holder").length() > 64 || tag.getString("family").length() > 80)
            throw new IllegalArgumentException("Oversized Authority holder");
        return new AuthorityLedger.Key(PowerHolder.parse(tag.getString("holder")), tag.getString("family"));
    }

    private static AuthorityLedger.Attunement readAttunement(CompoundTag tag) {
        fields(tag, Set.of("fragment", "attuned_at", "certified_at"));
        if (!tag.hasUUID("fragment")) throw new IllegalArgumentException("Missing attuned fragment");
        require(tag, "attuned_at", Tag.TAG_LONG); require(tag, "certified_at", Tag.TAG_LONG);
        return new AuthorityLedger.Attunement(tag.getUUID("fragment"), tag.getLong("attuned_at"), tag.getLong("certified_at"));
    }

    private static ListTag list(CompoundTag root, String key, int maximum) {
        require(root, key, Tag.TAG_LIST); var values = (ListTag) root.get(key);
        if (values.size() > maximum || !values.isEmpty() && values.getElementType() != Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid Authority archive list");
        return values;
    }
    private static void fields(CompoundTag tag, Set<String> expected) {
        if (!tag.getAllKeys().equals(expected)) throw new IllegalArgumentException("Unknown or missing Authority archive fields");
    }
    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid Authority archive field: "+key);
    }
    private AuthorityLedgerNbt() {}
}
