package com.huntersandgates.integration.hunterlife;

import com.huntersandgates.phone.SmartphoneItem;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.function.Supplier;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.solocraft.entity.HunterEntity;
import net.minecraft.world.level.saveddata.SavedData;

/** Complete native companion state follows its existing Society profile and native memory owner. */
public final class HunterLifeBridge {
    private record Binding(AttachmentType<Object> data, Codec<Object> codec, Method initialized, Method memory,
                           Method remember, Method recall, Method rescueLedger, Field dead, Field fallen) {}
    private static Binding binding;
    private static boolean inspected, failed;
    private HunterLifeBridge() {}

    /** A call-local checkpoint in the existing native owner, never a second memory store. */
    public static final class PresenceAdmission {
        private final HunterEntity body;
        private final SocietyHunterProfile profile;
        private final Object memory;
        private final CompoundTag snapshot;
        private final HunterLifeRescueHandoff.Pending pending;

        private PresenceAdmission(HunterEntity body, SocietyHunterProfile profile, Object memory,
                                  CompoundTag snapshot, HunterLifeRescueHandoff.Pending pending) {
            this.body = body;
            this.profile = profile;
            this.memory = memory;
            this.snapshot = snapshot;
            this.pending = pending;
        }
    }

    public static boolean supported() { return HunterLifeAvailability.supported(); }

    @SuppressWarnings("unchecked")
    private static synchronized Binding binding() {
        if (!supported()) return null;
        if (inspected) return binding;
        inspected = true;
        try {
            var data = Class.forName("com.hunterbond.HunterData");
            var memory = Class.forName("com.hunterbond.HunterMemory");
            var ledger = Class.forName("com.hunterbond.rescue.RescueLedger");
            var supplier = (Supplier<?>) Class.forName("com.hunterbond.ModAttachments").getField("HUNTER_DATA").get(null);
            binding = new Binding((AttachmentType<Object>) supplier.get(), (Codec<Object>) data.getField("CODEC").get(null), data.getMethod("isInitialized"),
                    memory.getMethod("get", MinecraftServer.class),
                    memory.getMethod("remember", MinecraftServer.class, java.util.UUID.class, data),
                    memory.getMethod("recall", MinecraftServer.class, java.util.UUID.class),
                    ledger.getMethod("get", MinecraftServer.class), ledger.getField("dead"), ledger.getField("fallen"));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(error);
        }
        return binding;
    }

    private static void fail(Throwable error) {
        if (!failed) com.mojang.logging.LogUtils.getLogger().warn("Cannot preserve reviewed HunterLife presence state through its native owner", error);
        failed = true;
    }

    /** Native hasDevice retains its own handset and additionally accepts a correctly bound HG handset. */
    public static boolean ownsPhone(ServerPlayer player) {
        return player != null && supported()
                && player.getInventory().contains(stack -> SmartphoneItem.ownedBy(stack, player));
    }

    /** Called after native identity setup, before native addFreshEntity and its join observers. */
    public static void restorePresence(SocietyHunterProfile profile, HunterEntity hunter) {
        var api = binding();
        if (api == null || hunter == null || !(hunter.level() instanceof ServerLevel level) || hunter.getServer() == null
                || !hunter.getServer().isSameThread() || profile == null || profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested
                || !HunterPresenceManager.isManagedPresence(hunter) || hunter.hasData(api.data())
                || HunterPresenceManager.profileFor(HunterSocietySavedData.get(hunter.getServer().overworld()), hunter) != profile) return;
        // A second physical body may not inherit the live body's companion or item custody.
        if (profile.presenceEntityId != null && !profile.presenceEntityId.equals(hunter.getUUID())
                && level.getEntity(profile.presenceEntityId) != null) return;
        try {
            var memory = api.memory().invoke(null, hunter.getServer());
            var pending = HunterLifeRescueHandoff.read(HunterLifeRescueHandoff.nativeSnapshot(memory, profile.hunterId), profile.hunterId);
            if (pending != null && (!HunterLifeRescueHandoff.vacant(hunter.getServer(), pending)
                    || nativeDead(api, hunter.getServer(), profile, pending.body()))) return;
            var restored = api.recall().invoke(memory, hunter.getServer(), profile.hunterId);
            if (restored != null && Boolean.TRUE.equals(api.initialized().invoke(restored))) {
                hunter.setData(api.data(), restored);
                if (pending != null && pending.active(level.getGameTime())) HunterLifeRescueHandoff.restore(hunter, pending);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    /** Only native presence dematerialization calls this; ordinary chunk unload and death do not. */
    public static void archivePresence(HunterEntity hunter) {
        if (hunter == null || !(hunter.level() instanceof ServerLevel level) || !hunter.isAlive() || hunter.isRemoved()
                || hunter.getServer() == null || !hunter.getServer().isSameThread()
                || level.getEntity(hunter.getUUID()) != hunter || !supported()) return;
        var api = binding();
        if (api == null || !hunter.hasData(api.data()) || !HunterPresenceManager.isManagedPresence(hunter)) return;
        var profile = HunterPresenceManager.profileFor(HunterSocietySavedData.get(hunter.getServer().overworld()), hunter);
        if (profile == null || profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested
                || !hunter.getUUID().equals(profile.presenceEntityId)) return;
        try {
            Object data = hunter.getData(api.data());
            if (Boolean.TRUE.equals(api.initialized().invoke(data))) {
                var memory = api.memory().invoke(null, hunter.getServer());
                Tag expected = api.codec().encodeStart(hunter.registryAccess().createSerializationContext(NbtOps.INSTANCE), data).getOrThrow();
                api.remember().invoke(memory, hunter.getServer(), profile.hunterId, data);
                CompoundTag snapshot = HunterLifeRescueHandoff.nativeSnapshot(memory, profile.hunterId);
                if (!expected.equals(snapshot)) throw new IllegalStateException("Native memory did not retain its exact latest companion snapshot");
                if (HunterLifeRescueHandoff.capture(snapshot, profile.hunterId, hunter, level.getGameTime())) ((SavedData) memory).setDirty();
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    /** The entire native add must fail if a pending original body cannot be restored safely. */
    public static PresenceAdmission preparePresenceJoin(HunterEntity hunter) {
        if (!supported()) return new PresenceAdmission(hunter, null, null, null, null);
        var api = binding();
        if (api == null || hunter == null || !(hunter.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return null;
        var profile = HunterPresenceManager.profileFor(HunterSocietySavedData.get(level.getServer().overworld()), hunter);
        if (profile == null) return null;
        try {
            Object memory = api.memory().invoke(null, level.getServer());
            CompoundTag snapshot = HunterLifeRescueHandoff.nativeSnapshot(memory, profile.hunterId);
            var pending = HunterLifeRescueHandoff.read(snapshot, profile.hunterId);
            if (nativeDead(api, level.getServer(), profile, pending == null ? hunter.getUUID() : pending.body())) return null;
            if (pending != null) {
                if (!HunterLifeRescueHandoff.vacant(level.getServer(), pending)
                        || pending.active(level.getGameTime()) && (!hunter.hasData(api.data()) || !HunterLifeRescueHandoff.restored(hunter, pending))) return null;
                return new PresenceAdmission(hunter, profile, memory, snapshot.copy(), pending);
            }
            // An older native fallen entry cannot be silently replaced by a fresh,
            // healthy UUID when there is no valid pending physical handoff.
            CompoundTag fallen = (CompoundTag) api.fallen().get(api.rescueLedger().invoke(null, level.getServer()));
            for (String id : fallen.getAllKeys()) {
                CompoundTag row = fallen.getCompound(id);
                if (profile.hunterId.toString().equals(row.getString("profile"))
                        && (!row.hasUUID("entity") || !hunter.getUUID().equals(row.getUUID("entity")))) return null;
            }
            return new PresenceAdmission(hunter, null, null, null, null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(error);
            return null;
        }
    }

    /** Called only after the original addFreshEntity returned true and owns the new physical body. */
    public static boolean presenceJoined(HunterEntity hunter, PresenceAdmission admission) {
        if (admission == null || admission.body != hunter) return false;
        if (admission.pending == null) return true;
        try {
            var api = binding();
            if (api == null || !(hunter.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                    || level.getEntity(hunter.getUUID()) != hunter || !hunter.isAlive() || hunter.isRemoved()
                    || !HunterPresenceManager.isManagedPresence(hunter)
                    || HunterPresenceManager.profileFor(HunterSocietySavedData.get(level.getServer().overworld()), hunter) != admission.profile
                    || admission.profile.status != HunterLifeStatus.ACTIVE || admission.profile.retirementRequested
                    || admission.profile.presenceEntityId != null && !admission.profile.presenceEntityId.equals(hunter.getUUID())
                    || nativeDead(api, level.getServer(), admission.profile, admission.pending.body()))
                throw new IllegalStateException("Native admission did not retain the original live canonical rescue body");
            CompoundTag snapshot = HunterLifeRescueHandoff.nativeSnapshot(admission.memory, admission.profile.hunterId);
            if (snapshot == null || !snapshot.equals(admission.snapshot))
                throw new IllegalStateException("Native admission changed its unconsumed rescue snapshot");
            if (admission.pending.active(level.getGameTime())) {
                if (!hunter.hasData(api.data()) || !Boolean.TRUE.equals(api.initialized().invoke(hunter.getData(api.data())))
                        || !HunterLifeRescueHandoff.restored(hunter, admission.pending))
                    throw new IllegalStateException("Native admission changed the original rescue identity or state");
                float maximum = hunter.getMaxHealth();
                if (!Float.isFinite(maximum) || maximum <= 0)
                    throw new IllegalStateException("Native admission has no valid final health capacity");
                // SLR's join listener initializes level attributes and heals a new
                // body. Preserve captured health only after that original work,
                // bounded by its final capacity; never write native Level or stats.
                float health = Math.min(admission.pending.health(), maximum);
                hunter.setHealth(health);
                if (hunter.getHealth() != health)
                    throw new IllegalStateException("Native admission did not retain its bounded original health");
            }
            snapshot.remove(HunterLifeRescueHandoff.KEY);
            ((SavedData) admission.memory).setDirty();
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(error);
        }
        // Discard only this newly admitted object. Native leave handlers may
        // archive it, so retain the exact original tag in the same memory owner
        // after cleanup and let the original Society caller report failed add.
        try {
            if (hunter.level() instanceof ServerLevel level && level.getEntity(hunter.getUUID()) == hunter) hunter.discard();
        } finally {
            ((HunterLifeMemoryAccess) admission.memory).hg$nativeSnapshots().put(admission.profile.hunterId, admission.snapshot.copy());
            ((SavedData) admission.memory).setDirty();
        }
        return false;
    }

    private static boolean nativeDead(Binding api, MinecraftServer server, SocietyHunterProfile profile, java.util.UUID body)
            throws ReflectiveOperationException {
        CompoundTag dead = (CompoundTag) api.dead().get(api.rescueLedger().invoke(null, server));
        return profile.status == HunterLifeStatus.DEAD || dead.getBoolean(profile.hunterId.toString()) || dead.getBoolean(body.toString());
    }
}
