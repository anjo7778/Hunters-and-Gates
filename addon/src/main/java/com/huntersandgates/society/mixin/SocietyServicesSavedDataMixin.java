package com.huntersandgates.society.mixin;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.generation.SocietyGenerationCarrier;
import com.huntersandgates.society.generation.SocietyGenerationStorage;
import com.huntersandgates.society.generation.SocietyGenerationSettings;
import com.huntersandgates.society.generation.FoundingGuildManifest;
import com.huntersandgates.society.generation.FoundingIndependentRoster;
import com.huntersandgates.society.generation.FoundingGuildMemberRoster;
import com.huntersandgates.society.generation.FoundingEliteIdentity;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wallets, native identities, escrow and service checkpoints save together. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.data.HunterSocietySavedData", remap = false)
public abstract class SocietyServicesSavedDataMixin implements SocietyServicesCarrier, SocietyGenerationCarrier {
    @Unique private SocietyServicesState huntersgates$services;
    @Unique private Tag huntersgates$quarantinedServices;
    @Unique private SocietyGenerationStorage.Snapshot huntersgates$generation;
    @Unique private boolean huntersgates$nativeLoaded;

    @Override public SocietyGenerationStorage.Snapshot hg$getGenerationSnapshot() {
        return huntersgates$generation == null ? SocietyGenerationStorage.Snapshot.absent() : huntersgates$generation;
    }

    @Override public boolean hg$initializeGeneration(SocietyGenerationSettings settings) {
        return hg$initializeGeneration(settings, null);
    }

    @Override public boolean hg$initializeGeneration(SocietyGenerationSettings settings, FoundingGuildManifest guilds) {
        return hg$initializeGeneration(settings, guilds, null);
    }

    @Override public boolean hg$initializeGeneration(SocietyGenerationSettings settings, FoundingGuildManifest guilds,
                                                      FoundingIndependentRoster roster) {
        return hg$initializeGeneration(settings, guilds, roster, null);
    }

    @Override public boolean hg$initializeGeneration(SocietyGenerationSettings settings, FoundingGuildManifest guilds,
            FoundingIndependentRoster roster, FoundingGuildMemberRoster members) {
        // A new era policy cannot exist without the matching authoritative chronology.
        if (settings == null || settings.eraPolicy() != null) return false;
        var ready = huntersgates$prepareGeneration(settings, guilds, roster, members);
        if (ready == null) return false;
        huntersgates$generation = ready;
        ((HunterSocietySavedData) (Object) this).setDirty();
        return true;
    }

    @Unique private SocietyGenerationStorage.Snapshot huntersgates$prepareGeneration(
            SocietyGenerationSettings settings, FoundingGuildManifest guilds,
            FoundingIndependentRoster roster, FoundingGuildMemberRoster members) {
        var data = (HunterSocietySavedData) (Object) this;
        if (settings == null || huntersgates$nativeLoaded
                || hg$getGenerationSnapshot().status() != SocietyGenerationStorage.Status.ABSENT
                || data.isWorldAgeInitialized() || data.getSimulationCycle() != 0
                || !data.allProfiles().isEmpty() || !data.allHunterProfiles().isEmpty()
                || !data.allPlayerProfiles().isEmpty() || huntersgates$services != null
                || huntersgates$quarantinedServices != null) return null;
        if (guilds != null && !guilds.matches(settings.plan())) return null;
        if (roster != null && (guilds == null || !roster.matches(settings.plan())
                || settings.plan().population().target() > FoundingIndependentRoster.MAX_SLOTS)) return null;
        if (roster != null) SocietyGenerationStorage.validateNames(guilds, roster);
        if (members != null) members.validateAgainst(settings.plan(), guilds, roster);
        return SocietyGenerationStorage.Snapshot.configured(settings, guilds,
                roster == null ? null : new FoundingIndependentRoster.Progress(roster, 0), members);
    }

    @Override public boolean hg$initializeGenerationWithHistory(SocietyGenerationSettings settings,
            FoundingGuildManifest guilds, FoundingIndependentRoster roster, FoundingGuildMemberRoster members,
            com.huntersandgates.history.WorldChronicle history) {
        if (settings == null || guilds == null || roster == null || members == null || history == null ||
                settings.plan().mode() != com.huntersandgates.society.generation.SocietyGenerationPlan.Mode.ORIGINAL)
            return false;
        var chronicle = (com.huntersandgates.history.ChronicleCarrier) (Object) this;
        if (chronicle.hg$getChronicleSnapshot().status() != com.huntersandgates.history.ChronicleStorage.Status.ABSENT)
            return false;
        // Preflight both records before the existing native fresh-owner transaction mutates anything.
        var expected = com.huntersandgates.history.WorldChronicle.newWorld(history.seed(), settings.plan().seed(),
                0, com.huntersandgates.history.WorldChronicle.Era.valueOf(settings.plan().era().name()), history.regions());
        if (!expected.snapshot().equals(history.snapshot())) return false;
        var ready = com.huntersandgates.history.ChronicleStorage.Snapshot.configured(history);
        var generation = huntersgates$prepareGeneration(settings, guilds, roster, members);
        if (generation == null) return false;
        // Both owners are fields on this same native SavedData object. No asynchronous handoff,
        // extra persistence owner or fallible generation work follows the prepared assignment.
        huntersgates$generation = generation;
        chronicle.hg$setChronicleSnapshot(ready);
        ((HunterSocietySavedData) (Object) this).setDirty();
        return true;
    }

    @Override public void hg$commitIndependentSlot(int slot, SocietyHunterProfile profile) {
        var data = (HunterSocietySavedData) (Object) this;
        var snapshot = hg$getGenerationSnapshot();
        var progress = snapshot.independents();
        if (data.isWorldAgeInitialized() || data.getSimulationCycle() != 0 || progress == null
                || progress.cursor() != slot || progress.remaining() == 0 || profile == null
                || !FoundingEliteIdentity.id(snapshot.settings().plan(), slot).equals(profile.hunterId)
                || !progress.nextName().equals(profile.name) || data.getHunterProfile(profile.hunterId) != profile)
            throw new IllegalStateException("Native founding slot was not registered");
        huntersgates$generation = SocietyGenerationStorage.Snapshot.configured(snapshot.settings(), snapshot.guilds(), progress.commit(slot), snapshot.guildMembers());
        data.setDirty();
    }

    @Override public void hg$restoreGenerationSnapshot(SocietyGenerationStorage.Snapshot snapshot) {
        if (huntersgates$nativeLoaded || huntersgates$generation != null)
            throw new IllegalStateException("Native generation snapshot already initialized");
        huntersgates$nativeLoaded = true;
        huntersgates$generation = java.util.Objects.requireNonNull(snapshot);
    }

    public SocietyServicesState hg$getServices() { return huntersgates$services; }
    public void hg$setServices(SocietyServicesState state) { huntersgates$services = state; }
    public Tag hg$getQuarantinedServices() { return huntersgates$quarantinedServices; }
    public void hg$setQuarantinedServices(Tag original) { huntersgates$quarantinedServices = original; }

    @Inject(method = "save(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"))
    private void huntersgates$saveServices(CompoundTag tag, HolderLookup.Provider registries,
            CallbackInfoReturnable<CompoundTag> callback) {
        if (callback.getReturnValue() != null) {
            SocietyServicesStorage.write(this, callback.getReturnValue());
            SocietyGenerationStorage.write(hg$getGenerationSnapshot(), callback.getReturnValue());
        }
    }

    @Inject(method = "load(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)Lcom/nexshey/huntersociety/data/HunterSocietySavedData;", at = @At("RETURN"))
    private static void huntersgates$loadServices(CompoundTag tag, HolderLookup.Provider registries,
            CallbackInfoReturnable<HunterSocietySavedData> callback) {
        if (callback.getReturnValue() != null) {
            Object loaded = callback.getReturnValue();
            SocietyServicesStorage.read((SocietyServicesCarrier) loaded, tag);
            ((SocietyGenerationCarrier) loaded).hg$restoreGenerationSnapshot(SocietyGenerationStorage.read(tag));
        }
    }
}
