package com.huntersandgates.monarch;

import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Strict small native transaction marker. Malformed markers remain preserved and unusable. */
public final class AuthorityFragmentReceiptNbt {
    private static final Set<String> KEYS = Set.of("schema", "transaction", "fragment", "receipt", "revision", "role");
    private AuthorityFragmentReceiptNbt() {}
    public static CompoundTag write(AuthorityFragmentReceipt value) {
        var tag = new CompoundTag(); tag.putInt("schema", 1);
        tag.putUUID("transaction", value.transaction()); tag.putUUID("fragment", value.fragment());
        tag.putUUID("receipt", value.receipt()); tag.putLong("revision", value.revision());
        tag.putString("role", value.role().name()); return tag;
    }
    public static AuthorityFragmentReceipt read(CompoundTag tag) {
        if (tag == null || !tag.getAllKeys().equals(KEYS) || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != 1
                || !tag.hasUUID("transaction") || !tag.hasUUID("fragment") || !tag.hasUUID("receipt")
                || !tag.contains("revision", Tag.TAG_LONG) || !tag.contains("role", Tag.TAG_STRING))
            throw new IllegalArgumentException("Malformed native Authority receipt");
        return new AuthorityFragmentReceipt(tag.getUUID("transaction"), tag.getUUID("fragment"), tag.getUUID("receipt"),
                tag.getLong("revision"), AuthorityFragmentReceipt.Role.valueOf(tag.getString("role")));
    }
}
