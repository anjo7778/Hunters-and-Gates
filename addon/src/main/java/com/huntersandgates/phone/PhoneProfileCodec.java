package com.huntersandgates.phone;

import com.google.gson.Gson;
import java.util.Optional;

/** Unknown or malformed versions are retained by the attachment rather than silently replaced. */
final class PhoneProfileCodec {
    private static final Gson GSON = new Gson();
    private static final int MAX_CHARS = 64_000;
    private PhoneProfileCodec() {}
    static Optional<PhoneInbox.State> read(String saved) {
        if (saved == null || saved.length() > MAX_CHARS) return Optional.empty();
        if (saved.isEmpty()) return Optional.of(PhoneInbox.empty());
        try { return Optional.ofNullable(GSON.fromJson(saved, PhoneInbox.State.class)); }
        catch (RuntimeException invalid) { return Optional.empty(); }
    }
    static String write(PhoneInbox.State state) {
        String encoded = GSON.toJson(state);
        if (encoded.length() > MAX_CHARS) throw new IllegalArgumentException("Phone history too large");
        return encoded;
    }
}
