package com.huntersandgates.currency;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Integer world money. System Gold is deliberately absent from this model. */
public final class CreditsLedger {
    public static final long MAX_BALANCE = 1_000_000_000_000_000L;
    public static final int MAX_ACCOUNTS = 65_536;
    public static final int MAX_RECEIPTS = 4096;
    public enum Backend {
        LEGACY("legacy"), BUILTIN("builtin"), LIGHTMANS_CURRENCY("lightmanscurrency");
        private final String id;
        Backend(String id) { this.id = id; }
        public String id() { return id; }
        public static Backend parse(String id) {
            for (var value : values()) if (value.id.equals(id)) return value;
            throw new IllegalArgumentException("Unknown Credits backend");
        }
    }
    /** A native payout liability/receipt, never a second spendable bank balance. */
    public record Receipt(String id, UUID owner, long amount, String reason, boolean paid) {
        public Receipt {
            Objects.requireNonNull(owner);
            if (id == null || id.length() > 160 || !id.matches("[a-z_]+:[0-9a-f-]{36}")
                    || !validAmount(amount) || amount == 0 || reason == null || reason.isBlank()
                    || reason.length() > 160) throw new IllegalArgumentException("Invalid Credits receipt");
            String identity = id.substring(id.indexOf(':') + 1);
            if (!UUID.fromString(identity).toString().equals(identity)) throw new IllegalArgumentException("Invalid Credits receipt identity");
        }
        Receipt settled() { return new Receipt(id, owner, amount, reason, true); }
    }
    private final Backend backend;
    private final Map<UUID, Long> balances = new LinkedHashMap<>();
    private final Map<String, Receipt> receipts = new LinkedHashMap<>();
    private long revision;

    public CreditsLedger(Backend backend) { this.backend = Objects.requireNonNull(backend); }
    public Backend backend() { return backend; }
    public long revision() { return revision; }
    public boolean hasRevisionSpace(int mutations) { return mutations >= 0 && revision <= Long.MAX_VALUE - mutations; }
    /** Builtin credit and receipt each mutate this ledger; the optional bank owns its own credit revision. */
    public boolean canSettleReceipt() { return backend != Backend.LEGACY && hasRevisionSpace(backend == Backend.BUILTIN ? 2 : 1); }
    public boolean matches(Backend configured) { return backend == configured; }
    public Map<UUID, Long> accounts() { return Map.copyOf(balances); }
    public List<Receipt> receipts() { return List.copyOf(receipts.values()); }
    public Receipt receipt(String id) { return receipts.get(id); }
    public long balance(UUID owner) { return balances.getOrDefault(Objects.requireNonNull(owner), 0L); }
    public static boolean validAmount(long amount) { return amount >= 0 && amount <= MAX_BALANCE; }
    public boolean canAdd(UUID owner, long amount) {
        Objects.requireNonNull(owner);
        return backend == Backend.BUILTIN && validAmount(amount) && revision < Long.MAX_VALUE
                && balance(owner) <= MAX_BALANCE - amount
                && (amount == 0 || balances.containsKey(owner) || balances.size() < MAX_ACCOUNTS);
    }
    public boolean canSpend(UUID owner, long amount) {
        return backend == Backend.BUILTIN && validAmount(amount) && revision < Long.MAX_VALUE && balance(owner) >= amount;
    }
    public boolean add(UUID owner, long amount) {
        if (!canAdd(owner, amount)) return false;
        if (amount > 0) { balances.put(owner, balance(owner) + amount); revision++; }
        return true;
    }
    public boolean spend(UUID owner, long amount) {
        if (!canSpend(owner, amount)) return false;
        if (amount > 0) { balances.put(owner, balance(owner) - amount); revision++; }
        return true;
    }
    public boolean canRecord(Receipt value) {
        Objects.requireNonNull(value);
        return backend != Backend.LEGACY && !receipts.containsKey(value.id()) && receipts.size() < MAX_RECEIPTS && revision < Long.MAX_VALUE;
    }
    public boolean record(Receipt value) {
        if (!canRecord(value)) return false;
        receipts.put(value.id(), value); revision++; return true;
    }
    public boolean markPaid(String id) {
        var value = receipts.get(id);
        if (value == null || value.paid() || revision == Long.MAX_VALUE) return false;
        receipts.put(id, value.settled()); revision++; return true;
    }
    public List<Receipt> pending(UUID owner) {
        return receipts.values().stream().filter(r -> r.owner().equals(owner) && !r.paid()).toList();
    }
    public static CreditsLedger restore(Backend backend, long revision, Map<UUID, Long> accounts, List<Receipt> receipts) {
        if (revision < 0 || accounts.size() > MAX_ACCOUNTS || receipts.size() > MAX_RECEIPTS
                || backend != Backend.BUILTIN && !accounts.isEmpty()
                || backend == Backend.LEGACY && (revision != 0 || !receipts.isEmpty())) throw new IllegalArgumentException("Invalid Credits ledger");
        var result = new CreditsLedger(backend);
        for (var entry : accounts.entrySet()) {
            Objects.requireNonNull(entry.getKey());
            if (entry.getValue() == null || !validAmount(entry.getValue())) throw new IllegalArgumentException("Invalid Credits balance");
            result.balances.put(entry.getKey(), entry.getValue());
        }
        for (var receipt : receipts) if (result.receipts.put(receipt.id(), receipt) != null)
            throw new IllegalArgumentException("Duplicate Credits receipt");
        result.revision = revision;
        return result;
    }
}
