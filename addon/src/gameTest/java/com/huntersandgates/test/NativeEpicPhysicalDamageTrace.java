package com.huntersandgates.test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

/** Read-only fixture sidecar. It is never consulted by native combat or the schema-2 proof reader. */
final class NativeEpicPhysicalDamageTrace {
    private static final int MAX_TARGETS = 16, MAX_RECORDS = 768, MAX_STACK = 48;
    private static final int MAX_RECORD_BYTES = 128 * 1024, MAX_SERIALIZED_BYTES = 4 * 1024 * 1024;
    private static final StackWalker WALKER = StackWalker.getInstance();
    private final IdentityHashMap<LivingEntity, Integer> targets = new IdentityHashMap<>();
    private final IdentityHashMap<DamageSource, Integer> sources = new IdentityHashMap<>();
    private final IdentityHashMap<DamageContainer, ContainerObservation> containers = new IdentityHashMap<>();
    private final ListTag records = new ListTag();
    private long droppedRecords, observationErrors;
    private int attemptedRecords, retainedBytes, outsideSelectedRecords, unmatchedPosts, ambiguousPosts;
    private boolean targetLimit, recordLimit, byteLimit, oversizedRecord;

    private static final class ContainerObservation {
        final int id;
        final DamageContainer original;
        final LivingEntity target;
        final DamageSource source;
        boolean preObserved, postMatched;
        ContainerObservation(int id, DamageContainer original, LivingEntity target, DamageSource source) {
            this.id = id; this.original = original; this.target = target; this.source = source;
        }
    }

    boolean watches(LivingEntity target) { return targets.containsKey(target); }

    void watch(LivingEntity target) {
        if (target == null || targets.containsKey(target)) return;
        if (targets.size() >= MAX_TARGETS) { targetLimit = true; return; }
        targets.put(target, targets.size() + 1);
    }

    void boundary(String stage, LivingEntity target, CompoundTag context) {
        if (!watches(target) || full()) return;
        try {
            var row = row(stage, target, context);
            row.putString("record_kind", "boundary");
            append(row);
        } catch (RuntimeException | IOException failure) { observationError(failure); }
    }

    void damage(String stage, LivingEntity target, DamageSource source, DamageContainer container,
                float original, float current, Boolean cancelled, CompoundTag context) {
        if (!watches(target) || full()) return;
        try {
            var row = row(stage, target, context);
            row.putString("record_kind", "damage_callback");
            row.putInt("source_id", sources.computeIfAbsent(source, ignored -> sources.size() + 1));
            row.putInt("source_identity_hash", System.identityHashCode(source));
            row.putString("source_class", source.getClass().getName());
            row.putString("source_type", source.typeHolder().unwrapKey().map(key -> key.location().toString()).orElse("<unregistered>"));
            entity(row, "direct", source.getDirectEntity());
            entity(row, "owner", source.getEntity());
            row.putFloat("original_amount", original); row.putInt("original_amount_bits", Float.floatToRawIntBits(original));
            row.putFloat("observed_amount", current); row.putInt("observed_amount_bits", Float.floatToRawIntBits(current));
            if (cancelled != null) row.putBoolean("observed_cancelled", cancelled);
            if (container != null) {
                var observation = containers.computeIfAbsent(container,
                        ignored -> new ContainerObservation(containers.size() + 1, container, target, source));
                row.putInt("container_id", observation.id);
                row.putInt("container_identity_hash", System.identityHashCode(container));
                row.putBoolean("same_container_target_source", observation.target == target && observation.source == source);
                if (stage.startsWith("PRE_")) observation.preObserved = true;
            } else if (stage.equals("POST_LOWEST")) {
                // Post exposes the original source but no original container. Only an
                // unambiguous still-unmatched Pre with those same object references is joined.
                var matches = new ArrayList<ContainerObservation>();
                for (var value : containers.values())
                    if (value.target == target && value.source == source && value.preObserved && !value.postMatched) matches.add(value);
                matches.sort(Comparator.comparingInt(value -> value.id));
                var ids = new int[matches.size()];
                for (int i = 0; i < ids.length; i++) ids[i] = matches.get(i).id;
                row.putIntArray("post_candidate_container_ids", ids);
                row.putBoolean("post_join_unambiguous", matches.size() == 1);
                if (matches.size() == 1) {
                    var match = matches.getFirst(); match.postMatched = true;
                    row.putInt("container_id", match.id); row.putInt("container_identity_hash", System.identityHashCode(match.original));
                } else if (matches.isEmpty()) unmatchedPosts++;
                else ambiguousPosts++;
            }
            append(row);
        } catch (RuntimeException | IOException failure) { observationError(failure); }
    }

    private CompoundTag row(String stage, LivingEntity target, CompoundTag context) {
        var row = new CompoundTag();
        row.putInt("sequence", attemptedRecords); row.putString("stage", stage);
        row.put("context", context.copy()); row.putInt("target_id", targets.get(target));
        row.putInt("target_identity_hash", System.identityHashCode(target)); row.putUUID("target_uuid", target.getUUID());
        row.putString("target_class", target.getClass().getName());
        row.putString("dimension", target.level().dimension().location().toString());
        row.putLong("native_game_time", target.level().getGameTime()); row.putInt("target_native_ticks", target.tickCount);
        row.putBoolean("target_removed", target.isRemoved());
        row.putFloat("health", target.getHealth()); row.putInt("health_bits", Float.floatToRawIntBits(target.getHealth()));
        row.putFloat("absorption", target.getAbsorptionAmount()); row.putInt("absorption_bits", Float.floatToRawIntBits(target.getAbsorptionAmount()));
        row.put("original_target_nbt", target.saveWithoutId(new CompoundTag()));
        var stack = new ListTag();
        WALKER.walk(frames -> frames.skip(1).limit(MAX_STACK).map(frame -> {
            String text = frame.toStackTraceElement().toString();
            return text.length() <= 512 ? text : text.substring(0, 512);
        }).toList()).forEach(frame -> stack.add(StringTag.valueOf(frame)));
        row.put("callback_stack", stack); row.putBoolean("callback_stack_at_bound", stack.size() == MAX_STACK);
        return row;
    }

    private static void entity(CompoundTag row, String prefix, Entity entity) {
        row.putBoolean(prefix + "_present", entity != null);
        if (entity == null) return;
        row.putUUID(prefix + "_uuid", entity.getUUID()); row.putInt(prefix + "_identity_hash", System.identityHashCode(entity));
        row.putString(prefix + "_class", entity.getClass().getName());
        row.putString(prefix + "_dimension", entity.level().dimension().location().toString());
        row.putDouble(prefix + "_x", entity.getX()); row.putDouble(prefix + "_y", entity.getY()); row.putDouble(prefix + "_z", entity.getZ());
        row.putBoolean(prefix + "_removed", entity.isRemoved());
    }

    private boolean full() {
        if (attemptedRecords < MAX_RECORDS && !byteLimit && retainedBytes < MAX_SERIALIZED_BYTES - 64 * 1024) {
            attemptedRecords++; return false;
        }
        recordLimit |= attemptedRecords >= MAX_RECORDS;
        byteLimit |= retainedBytes >= MAX_SERIALIZED_BYTES - 64 * 1024;
        if (droppedRecords < Long.MAX_VALUE) droppedRecords++;
        return true;
    }

    private void append(CompoundTag row) throws IOException {
        final int bytes;
        try { bytes = encodedSize(row, MAX_RECORD_BYTES); }
        catch (SizeLimit failure) {
            oversizedRecord = true; if (droppedRecords < Long.MAX_VALUE) droppedRecords++; return;
        }
        if (retainedBytes + bytes > MAX_SERIALIZED_BYTES - 64 * 1024) {
            byteLimit = true; if (droppedRecords < Long.MAX_VALUE) droppedRecords++; return;
        }
        if (row.getString("record_kind").equals("damage_callback") && !row.getCompound("context").getBoolean("selected_epic_candidate"))
            outsideSelectedRecords++;
        records.add(row); retainedBytes += bytes;
    }

    void observationError(Exception failure) {
        if (observationErrors < Long.MAX_VALUE) observationErrors++;
        if (observationErrors == 1) com.mojang.logging.LogUtils.getLogger().error("Epic damage sidecar observation failed; native combat is unchanged", failure);
    }

    void save(Path proofPath, CompoundTag context) {
        if (proofPath == null) return;
        try {
            var tag = new CompoundTag(); tag.putInt("diagnostic_schema", 1); tag.putString("scope", "Read-only actual target damage callbacks; no producer inferred and no acceptance substituted");
            tag.putString("original_proof_file", proofPath.getFileName().toString()); tag.putInt("original_proof_schema", 2);
            tag.put("save_context", context.copy()); tag.putInt("max_records", MAX_RECORDS); tag.putInt("max_stack_frames", MAX_STACK);
            tag.putInt("max_record_bytes", MAX_RECORD_BYTES); tag.putInt("max_serialized_bytes", MAX_SERIALIZED_BYTES);
            tag.putInt("attempted_records", attemptedRecords); tag.putInt("retained_record_bytes", retainedBytes); tag.putLong("dropped_records", droppedRecords);
            tag.putLong("observation_errors", observationErrors); tag.putBoolean("target_limit", targetLimit);
            tag.putBoolean("record_limit", recordLimit); tag.putBoolean("byte_limit", byteLimit); tag.putBoolean("oversized_record", oversizedRecord);
            tag.putInt("outside_selected_callback_records", outsideSelectedRecords);
            tag.putInt("unmatched_post_records", unmatchedPosts); tag.putInt("ambiguous_post_records", ambiguousPosts);
            tag.putBoolean("complete_observation", !targetLimit && !recordLimit && !byteLimit && !oversizedRecord && droppedRecords == 0 && observationErrors == 0);
            tag.put("records", records.copy());
            encodedSize(tag, MAX_SERIALIZED_BYTES);
            var bytes = new ByteArrayOutputStream();
            NbtIo.writeCompressed(tag, new BoundedOutput(bytes, MAX_SERIALIZED_BYTES));
            var path = proofPath.getParent().resolveSibling("native-epic-physical-diagnostics").resolve(proofPath.getFileName());
            Files.createDirectories(path.getParent()); Files.write(path, bytes.toByteArray());
        } catch (RuntimeException | IOException failure) {
            com.mojang.logging.LogUtils.getLogger().error("Could not retain Epic damage sidecar; original proof/acceptance is unchanged", failure);
        }
    }

    private static int encodedSize(CompoundTag tag, int limit) throws IOException {
        var counter = new BoundedOutput(OutputStream.nullOutputStream(), limit);
        NbtIo.write(tag, new DataOutputStream(counter)); return counter.count;
    }

    private static final class SizeLimit extends IOException {}
    private static final class BoundedOutput extends OutputStream {
        private final OutputStream delegate;
        private final int limit;
        int count;
        BoundedOutput(OutputStream delegate, int limit) { this.delegate = delegate; this.limit = limit; }
        @Override public void write(int value) throws IOException {
            if (count >= limit) throw new SizeLimit(); delegate.write(value); count++;
        }
        @Override public void write(byte[] bytes, int start, int length) throws IOException {
            if (length < 0 || length > limit - count) throw new SizeLimit(); delegate.write(bytes, start, length); count += length;
        }
        @Override public void flush() throws IOException { delegate.flush(); }
        @Override public void close() throws IOException { delegate.close(); }
    }
}
