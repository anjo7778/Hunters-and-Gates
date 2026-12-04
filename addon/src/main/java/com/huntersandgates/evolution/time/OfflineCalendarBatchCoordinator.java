package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/**
 * Bounded planning and write-ahead commit protocol for original durable owners.
 * The pre-level server barrier supplies an exclusive world lease, a complete
 * selected owner roster, resource-aware planning and verified original-file
 * persistence. No ordinary tick or player handler invokes this coordinator.
 */
public final class OfflineCalendarBatchCoordinator {
    public static final long MAX_BATCH_NATIVE_TICKS = 1_728_000;

    public record Slice(OfflineCalendarAdmission.Departure departure, UUID batchId,
            long fromTicks, long throughTicks) {
        public Slice {
            Objects.requireNonNull(departure); Objects.requireNonNull(batchId);
            if (fromTicks < 0 || throughTicks <= fromTicks) throw new IllegalArgumentException("Invalid offline work slice");
        }
        public CalendarPosition from() { return departure.position().advance(fromTicks, departure.settings()); }
        public CalendarPosition through() { return departure.position().advance(throughTicks, departure.settings()); }
    }

    public record Work(CompoundTag staged, int workUsed, boolean ready, String blockedReason) {
        public Work {
            staged = Objects.requireNonNull(staged).copy(); Objects.requireNonNull(blockedReason);
            if (workUsed < 0 || workUsed > OfflineCalendarBatch.MAX_WORK_PER_UPDATE || blockedReason.length() > 256
                    || ready && !blockedReason.isEmpty()) throw new IllegalArgumentException("Invalid offline planning receipt");
        }
        @Override public CompoundTag staged() { return staged.copy(); }
    }

    /** An owner remains the sole authority for the real game record. No client-supplied implementation is accepted. */
    public interface Owner {
        String id();
        CompoundTag readDurable() throws IOException;
        /** Work only on the supplied detached copy; do not touch live entities, native timers or original owners. */
        Work plan(Slice slice, CompoundTag staged, int workBudget) throws IOException;
        /**
         * Persist this whole original-owner snapshot and its own replay data;
         * compare expected first, then force and verify through its actual save
         * path. A setDirty() call is insufficient. Recovery may retry after a
         * process died before this method returned.
         */
        void install(UUID batchId, CompoundTag expected, CompoundTag next) throws IOException;
    }

    public interface Protection {
        /** Empty only while ordinary gameplay and all other owner writers are excluded. Rechecked on every update. */
        String exclusiveLeaseBlocker();
        /** All campaign, capacity and finite-resource prerequisites; runs before planning and before committing intent. */
        String admissionBlocker(Slice slice);
        /** Validate each complete detached candidate against protected original dependencies before any installation is admitted. */
        default String ownerCandidateBlocker(String owner, CompoundTag after) { return ""; }
    }

    public record Update(OfflineCalendarBatch state, int workUsed) {}
    private final OfflineCalendarBatchStore store;
    private final Map<String, Owner> owners;
    private final Protection protection;

    public OfflineCalendarBatchCoordinator(OfflineCalendarBatchStore store, Collection<? extends Owner> owners,
            Protection protection) {
        this.store = Objects.requireNonNull(store); this.protection = Objects.requireNonNull(protection);
        var sorted = owners.stream().sorted(java.util.Comparator.comparing(Owner::id)).toList();
        var indexed = new LinkedHashMap<String, Owner>();
        for (var owner : sorted) if (indexed.put(owner.id(), owner) != null) throw new IllegalArgumentException("Duplicate offline owner");
        if (indexed.isEmpty() || indexed.size() > OfflineCalendarBatch.MAX_OWNERS)
            throw new IllegalArgumentException("Invalid offline owner capacity");
        this.owners = java.util.Collections.unmodifiableMap(indexed);
    }

    public Update step(int workBudget, long requestedBatchTicks) throws IOException {
        if (workBudget < 1 || workBudget > OfflineCalendarBatch.MAX_WORK_PER_UPDATE
                || requestedBatchTicks < 1 || requestedBatchTicks > MAX_BATCH_NATIVE_TICKS)
            throw new IllegalArgumentException("Offline processing requires bounded work and interval sizes");
        var state = Objects.requireNonNull(store.read(), "No admitted offline operation");
        if (state.disposition() != OfflineCalendarBatch.Disposition.RUNNING) return new Update(state, 0);
        if (!state.requiredOwners().equals(new ArrayList<>(owners.keySet()))) return block(state, "Required offline owner set changed", 0);
        String exclusive = checked(protection.exclusiveLeaseBlocker());
        if (!exclusive.isEmpty()) return block(state, exclusive, 0);
        if (state.intent() == null) return begin(state, requestedBatchTicks);
        var intent = state.intent(); var slice = slice(state, intent);
        if (intent.applying()) return install(state, slice, workBudget);
        String denied = checked(protection.admissionBlocker(slice));
        if (!denied.isEmpty()) return block(state, denied, 0);
        // A detached plan cannot overwrite activity that occurred after its
        // input was captured, even when that activity belongs to another domain.
        for (var image : intent.owners()) {
            if (!image.before().equals(owners.get(image.owner()).readDurable()))
                return block(state, "Original owner changed during offline planning: " + image.owner(), 0);
        }
        var images = new ArrayList<>(intent.owners()); int spent = 0;
        for (int index = 0; index < images.size() && spent < workBudget; index++) {
            var image = images.get(index); if (image.ready()) continue;
            var work = owners.get(image.owner()).plan(slice, image.after(), workBudget - spent);
            if (work.workUsed() > workBudget - spent || work.workUsed() == 0 && !work.ready() && work.blockedReason().isEmpty()
                    || work.staged().sizeInBytes() > OfflineCalendarBatchStore.MAX_BYTES / 2)
                return block(state, "Offline owner returned invalid work or exceeded snapshot capacity: " + image.owner(), spent);
            if (!work.blockedReason().isEmpty()) return block(state, checked(work.blockedReason()), spent + work.workUsed());
            if (!work.ready() && work.staged().equals(image.after()))
                return block(state, "Offline owner made no durable planning progress: " + image.owner(), spent + work.workUsed());
            spent += work.workUsed();
            images.set(index, new OfflineCalendarBatch.OwnerImage(image.owner(), image.before(), work.staged(), work.ready(), false));
            // One incomplete owner stays first in deterministic event order.
            if (!work.ready()) break;
        }
        var nextIntent = new OfflineCalendarBatch.Intent(intent.fromTicks(), intent.throughTicks(), false, images);
        if (images.stream().allMatch(OfflineCalendarBatch.OwnerImage::ready)) {
            denied = checked(protection.admissionBlocker(slice));
            if (!denied.isEmpty()) return block(state, denied, spent);
            for (var image : images) if (!image.before().equals(owners.get(image.owner()).readDurable()))
                return block(state, "Original owner changed before offline commit: " + image.owner(), spent);
            for (var image : images) {
                denied = checked(protection.ownerCandidateBlocker(image.owner(), image.after()));
                if (!denied.isEmpty()) return block(state, denied, spent);
            }
            nextIntent = new OfflineCalendarBatch.Intent(intent.fromTicks(), intent.throughTicks(), true, images);
        }
        var next = state.next(state.committedNativeTicks(), OfflineCalendarBatch.Disposition.RUNNING, "", nextIntent);
        // Reserve room for a later diagnostic. Multiple independently bounded
        // owners can otherwise exhaust the aggregate journal while planning.
        if (OfflineCalendarBatchStore.encode(next).sizeInBytes() > OfflineCalendarBatchStore.MAX_BYTES - 1_024)
            return block(state, "Offline prepared snapshots exceed aggregate journal capacity", spent);
        // This forced intent is durable BEFORE any actual owner installation.
        store.commit(state, next); return new Update(next, spent);
    }

    /** Verify the terminal originals immediately before the lifecycle consumes the durable batch. */
    public OfflineCalendarBatch verifyTerminal() throws IOException {
        var state = Objects.requireNonNull(store.read(), "No offline terminal batch");
        if (state.intent() != null || state.disposition() != OfflineCalendarBatch.Disposition.COMPLETED
                && state.disposition() != OfflineCalendarBatch.Disposition.CANCELLED)
            throw new IOException("Offline transaction is not terminal");
        if (!state.requiredOwners().equals(new ArrayList<>(owners.keySet())))
            throw new IOException("Required offline terminal owner set changed");
        String exclusive = checked(protection.exclusiveLeaseBlocker());
        if (!exclusive.isEmpty()) throw new IOException(exclusive);
        if (state.committedNativeTicks() > 0) {
            if (state.committedOwnerDigests().isEmpty()) throw new IOException("Offline terminal cursor has no verified original-owner fingerprints");
            for (var owner : owners.values()) {
                if (!OfflineCalendarNativeFile.digest(owner.readDurable()).equals(state.committedOwnerDigests().get(owner.id())))
                    throw new IOException("Original owner changed before offline terminal consumption: " + owner.id());
            }
        }
        return state;
    }

    private Update begin(OfflineCalendarBatch state, long requestedBatchTicks) throws IOException {
        if (state.committedNativeTicks() > 0 && state.committedOwnerDigests().isEmpty())
            return block(state, "Offline legacy cursor has no committed original-owner fingerprints", 0);
        long through = state.committedNativeTicks() + Math.min(requestedBatchTicks, state.remainingNativeTicks());
        var images = new ArrayList<OfflineCalendarBatch.OwnerImage>(); long bytes = 0;
        for (var owner : owners.values()) {
            var before = Objects.requireNonNull(owner.readDurable());
            if (state.committedNativeTicks() > 0
                    && !OfflineCalendarNativeFile.digest(before).equals(state.committedOwnerDigests().get(owner.id())))
                return block(state, "Original owner changed after the last offline cursor commit: " + owner.id(), 0);
            bytes = Math.addExact(bytes, Math.multiplyExact(before.sizeInBytes(), 2));
            if (bytes > OfflineCalendarBatchStore.MAX_BYTES * 3 / 4)
                return block(state, "Offline owner snapshots exceed bounded journal capacity", 0);
            images.add(new OfflineCalendarBatch.OwnerImage(owner.id(), before, before, false, false));
        }
        var intent = new OfflineCalendarBatch.Intent(state.committedNativeTicks(), through, false, images);
        String denied = checked(protection.admissionBlocker(slice(state, intent)));
        if (!denied.isEmpty()) return block(state, denied, 0);
        var next = state.next(state.committedNativeTicks(), OfflineCalendarBatch.Disposition.RUNNING, "", intent);
        store.commit(state, next); return new Update(next, 0);
    }

    private Update install(OfflineCalendarBatch state, Slice slice, int budget) throws IOException {
        var intent = state.intent(); var images = new ArrayList<>(intent.owners()); int spent = 0;
        // Check every owner before writing the first one. An installed owner
        // must still match its after-image; a later unexpected change blocks
        // recovery and the caller must keep the world unavailable.
        for (var image : images) {
            var actual = owners.get(image.owner()).readDurable();
            if (image.installed() ? !actual.equals(image.after()) : !actual.equals(image.before()) && !actual.equals(image.after()))
                return block(state, "Offline recovery found a divergent original owner: " + image.owner(), 0);
        }
        for (int index = 0; index < images.size() && spent < budget; index++) {
            var image = images.get(index); if (image.installed()) continue;
            var owner = owners.get(image.owner()); var actual = owner.readDurable();
            if (actual.equals(image.before()) && !actual.equals(image.after()))
                owner.install(slice.batchId(), image.before(), image.after());
            if (!owner.readDurable().equals(image.after()))
                return block(state, "Offline owner persistence did not verify: " + image.owner(), spent + 1);
            spent++;
            images.set(index, new OfflineCalendarBatch.OwnerImage(image.owner(), image.before(), image.after(), true, true));
            // Persist each acknowledgement separately. If a process dies after
            // installation but before this record, readback recognizes the
            // exact after-image and never reapplies its effects.
            var checkpoint = state.next(state.committedNativeTicks(), OfflineCalendarBatch.Disposition.RUNNING, "",
                    new OfflineCalendarBatch.Intent(intent.fromTicks(), intent.throughTicks(), true, images));
            store.commit(state, checkpoint); state = checkpoint;
        }
        if (images.stream().allMatch(OfflineCalendarBatch.OwnerImage::installed)) {
            for (var image : images) if (!owners.get(image.owner()).readDurable().equals(image.after()))
                return block(state, "Offline owner changed before cursor commit: " + image.owner(), spent);
            var status = intent.throughTicks() == state.journal().proposal().admittedNativeTicks()
                    ? OfflineCalendarBatch.Disposition.COMPLETED : OfflineCalendarBatch.Disposition.RUNNING;
            var next = state.next(intent.throughTicks(), status, "", null, OfflineCalendarBatchStore.ownerDigests(images));
            store.commit(state, next); state = next;
        }
        return new Update(state, spent);
    }

    private static Slice slice(OfflineCalendarBatch state, OfflineCalendarBatch.Intent intent) {
        return new Slice(state.journal().departure(), intent.id(state.operationId()), intent.fromTicks(), intent.throughTicks());
    }
    private Update block(OfflineCalendarBatch state, String reason, int spent) throws IOException {
        var next = state.next(state.committedNativeTicks(), OfflineCalendarBatch.Disposition.BLOCKED, checked(reason), state.intent());
        store.commit(state, next); return new Update(next, spent);
    }
    private static String checked(String reason) {
        Objects.requireNonNull(reason);
        if (reason.length() > 256) throw new IllegalArgumentException("Offline protection notice exceeds its bound");
        return reason;
    }
}
