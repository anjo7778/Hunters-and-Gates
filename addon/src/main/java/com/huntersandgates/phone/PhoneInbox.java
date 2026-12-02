package com.huntersandgates.phone;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** The phone owns only notification history; native commerce still owns all orders, money and contracts. */
public final class PhoneInbox {
    public static final int MAX_HISTORY = 64, MAX_VISIBLE = 24, MAX_CONTACTS = 24, MAX_TEXT = 160, MAX_NAME = 80;
    public enum Kind { COMMISSION, MANAGER, SPONSORSHIP, INSURANCE, SECURITY, ASSOCIATION, RECRUITMENT }
    public enum Status { WORKING, READY, CANCELLED, CLAIMED, ACTIVE, COMPLETED, EXPIRED, RECORDED, PENDING, ACCEPTED, CLOSED }
    public record Notice(UUID id, UUID specialist, Kind kind, Status status, long cycle, String title) {
        public Notice {
            Objects.requireNonNull(id); Objects.requireNonNull(kind); Objects.requireNonNull(status);
            if (cycle < 0 || !valid(kind, status) || title == null || title.length() > MAX_TEXT)
                throw new IllegalArgumentException("Invalid phone notice");
        }
    }
    public record Source(UUID owner, Notice notice) {
        public Source { Objects.requireNonNull(owner); Objects.requireNonNull(notice); }
    }
    public record State(int schema, boolean alerts, List<Notice> history) {
        public State {
            history = List.copyOf(history);
            if (schema != 1 || history.size() > MAX_HISTORY
                    || history.stream().map(Notice::id).distinct().count() != history.size())
                throw new IllegalArgumentException("Invalid phone history");
        }
        public State withAlerts(boolean enabled) { return new State(schema, enabled, history); }
    }
    public record Update(State state, int alerts) {}
    public record Contact(String name, String service) {
        public Contact { check(name, MAX_NAME); check(service, MAX_NAME); }
    }
    public record Message(String sender, String title, String status, long cycle) {
        public Message {
            check(sender, MAX_NAME); check(title, MAX_TEXT); check(status, MAX_NAME);
            if (cycle < 0) throw new IllegalArgumentException("Invalid message time");
        }
    }
    public record View(boolean available, boolean alerts, List<Contact> contacts, List<Message> messages) {
        public View {
            contacts = List.copyOf(contacts); messages = List.copyOf(messages);
            if (contacts.size() > MAX_CONTACTS || messages.size() > MAX_VISIBLE
                    || (!available && (!contacts.isEmpty() || !messages.isEmpty())))
                throw new IllegalArgumentException("Invalid communications view");
        }
    }
    private PhoneInbox() {}
    public static State empty() { return new State(1, false, List.of()); }
    public static View unavailable(boolean alerts) { return new View(false, alerts, List.of(), List.of()); }
    private static final Comparator<Notice> NEWEST = Comparator.comparingLong(Notice::cycle).reversed().thenComparing(Notice::id);

    /** Repeated observations and older snapshots cannot replay a transition or alter another player's inbox. */
    public static Update observe(UUID owner, State before, List<Source> sources) {
        Objects.requireNonNull(owner); Objects.requireNonNull(before);
        var latest = new LinkedHashMap<UUID, Notice>();
        before.history().forEach(n -> latest.put(n.id(), n));
        var changed = new java.util.HashSet<UUID>();
        for (var source : sources) {
            if (!owner.equals(source.owner())) continue;
            Notice next = source.notice();
            Notice old = latest.get(next.id());
            if (old != null) {
                if (old.kind() != next.kind() || !Objects.equals(old.specialist(), next.specialist())
                        || next.cycle() < old.cycle() || (!transition(old.status(), next.status())
                        && !(old.status() == Status.PENDING && next.status() == Status.PENDING && next.cycle() > old.cycle()))) continue;
                // Only a real transition in an already observed transaction is eligible for a popup.
                if (before.alerts() && (next.status() == Status.READY || next.status() == Status.CANCELLED
                        || next.status() == Status.COMPLETED || next.status() == Status.EXPIRED
                        || next.status() == Status.ACCEPTED || next.status() == Status.CLOSED)
                        && before.history().stream().anyMatch(n -> n.id().equals(next.id()))) changed.add(next.id());
            }
            latest.put(next.id(), next);
        }
        List<Notice> kept = latest.values().stream().sorted(NEWEST).limit(MAX_HISTORY).toList();
        int alerts = (int) kept.stream().filter(n -> changed.contains(n.id())).count();
        return new Update(new State(1, before.alerts(), kept), alerts);
    }
    private static boolean valid(Kind kind, Status status) {
        return switch (kind) {
            case COMMISSION -> status == Status.WORKING || status == Status.READY || status == Status.CANCELLED || status == Status.CLAIMED;
            case ASSOCIATION -> status == Status.RECORDED;
            case RECRUITMENT -> status == Status.PENDING || status == Status.ACCEPTED || status == Status.CLOSED;
            default -> status == Status.ACTIVE || status == Status.COMPLETED || status == Status.EXPIRED;
        };
    }
    private static boolean transition(Status old, Status next) {
        return switch (old) {
            case WORKING -> next == Status.READY || next == Status.CANCELLED || next == Status.CLAIMED;
            case READY, CANCELLED -> next == Status.CLAIMED;
            case ACTIVE -> next == Status.COMPLETED || next == Status.EXPIRED;
            case PENDING -> next == Status.ACCEPTED || next == Status.CLOSED;
            default -> false;
        };
    }
    static String clean(String value, int max) {
        if (value == null) return "";
        String result = value.replaceAll("[\\p{Cntrl}\\u00a7]", " ").strip();
        int end = Math.min(max, result.length());
        if (end > 0 && end < result.length() && Character.isHighSurrogate(result.charAt(end - 1))) end--;
        return result.substring(0, end);
    }
    private static void check(String s, int max) {
        if (s == null || s.length() > max) throw new IllegalArgumentException("Invalid phone text");
    }
}
