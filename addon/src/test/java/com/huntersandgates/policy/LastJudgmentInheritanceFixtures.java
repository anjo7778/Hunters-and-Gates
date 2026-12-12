package com.huntersandgates.policy;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Explicit codec specimens only. None is an earned native encounter or a publication capability. */
final class LastJudgmentInheritanceFixtures {
    private LastJudgmentInheritanceFixtures() {}
    static UUID id(int n) { return new UUID(0x4c6173744a756467L, n); }
    static CompoundTag encounter(LastJudgmentInheritance.State state, int offset) {
        var t = new CompoundTag(); t.putInt("schema", 1); t.putString("origin", "LAST_JUDGMENT"); t.putInt("baseline", 1);
        t.putString("dimension", LastJudgmentInheritance.DIMENSION); t.putUUID("owner", id(offset + 1));
        t.putUUID("attempt", id(offset + 2)); t.putUUID("boss", id(offset + 3)); t.putUUID("session", id(offset + 4));
        t.putLong("admitted_at", 100); t.putLong("reserved_revision", 1); t.putString("state", state.name());
        var home = new CompoundTag(); home.putString("dimension", "minecraft:overworld");
        home.putDouble("x", 10.5); home.putDouble("y", 64); home.putDouble("z", -3.5); home.putFloat("yaw", 180); home.putFloat("pitch", 0);
        t.put("home", home);
        if (state == LastJudgmentInheritance.State.DEFEATED || state == LastJudgmentInheritance.State.RETURNED) {
            var d = new CompoundTag(); d.putUUID("actor", id(offset + 1)); d.putUUID("target", id(offset + 3)); d.putUUID("session", id(offset + 4));
            d.putUUID("cast", id(offset + 5)); d.putUUID("paid_event", id(offset + 6)); d.putUUID("death_event", id(offset + 7));
            d.putInt("mana", 40); d.putDouble("damage", 12.5); d.putLong("paid_at", 180); d.putLong("died_at", 200); d.putLong("confirmed_at", 201);
            t.put("death", d);
        }
        if (state == LastJudgmentInheritance.State.RETURNED || state == LastJudgmentInheritance.State.FAILED_RETURNED) {
            var r = new CompoundTag(); r.putUUID("actor", id(offset + 1)); r.putUUID("attempt", id(offset + 2)); r.putUUID("receipt", id(offset + 8));
            r.putLong("at", 220); r.putLong("revision", 3); t.put("returned", r);
        }
        return t;
    }
    static CompoundTag journal(AuthorityLedger legacy, CompoundTag... encounters) {
        var t = AuthorityLedgerCodec.write(legacy); t.putInt("schema", 2); t.putLong("revision", 100);
        var rows = new ListTag(); for (var encounter : encounters) rows.add(encounter.copy()); t.put("last_judgments", rows); return t;
    }
    static PowerPolicySavedData owner(CompoundTag authority) {
        var saved = PowerPolicySavedData.newAlpha2Policy(PowerPolicy.defaults()).save(new CompoundTag(), null);
        saved.putLong("revision", authority.getLong("revision")); saved.put(AuthorityLedgerCodec.TAG_KEY, authority.copy());
        return PowerPolicySavedData.load(saved, null);
    }
}
