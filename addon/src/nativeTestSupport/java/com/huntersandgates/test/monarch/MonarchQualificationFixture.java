package com.huntersandgates.test.monarch;

import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import java.util.ArrayList;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;

/**
 * Disposable native-test setup, shared by GameTests and the rendered gallery.
 * Existing fixtures supply a native class and synthetic native quest history; this class commits the identity
 * only through the real native selector and world claim owner. It is not a progression playthrough.
 * The native capability, entity flags, prior claim and policy are restored; vanilla advancements and
 * recipe-book managers belong to the disposable world and are not claimed as restored by this scope.
 */
public final class MonarchQualificationFixture {
    private MonarchQualificationFixture() {}
    public static boolean supports(String abilityId) {
        return MonarchTechniques.requiredIdentity(abilityId).isPresent() && !MonarchTechniques.npcOnly(abilityId);
    }

    public static Scope prepare(ServerPlayer player, String abilityId) {
        String identity = MonarchTechniques.requiredIdentity(abilityId).orElseThrow();
        if (!supports(abilityId)) throw new AssertionError("This player fixture cannot replace an NPC adapter");
        return prepareJob(player,identity);
    }

    /** A basic advanced-class technique may need a native job whose signature is NPC-only.
     * Selecting the native player job never authorizes that NPC-only signature. */
    public static Scope prepareJob(ServerPlayer player,String identity){return prepareJob(player,identity,true);}

    /** Same-job PvP physics only, inside an explicitly unrestricted unpublished GameTest world.
     * Every actor still uses the actual native selector and native multi-owner claim ledger.
     * This scope cannot emit exclusive-job acceptance evidence. */
    public static Scope prepareUnrestrictedJob(ServerPlayer player,String identity){
        if(player==null||!(player.server instanceof net.minecraft.gametest.framework.GameTestServer)||player.server.isPublished()
                ||!player.server.isSameThread()||com.huntersandgates.monarch.MonarchWorldSettings.mode(player.server)!=MonarchRules.Mode.UNRESTRICTED
                ||player.server.overworld().getGameRules().getInt(net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT)!=4)
            throw new IllegalStateException("Shared-job physics requires the explicitly unrestricted unpublished GameTest world");
        return prepareJob(player,identity,false);
    }

    private static Scope prepareJob(ServerPlayer player,String identity,boolean exclusive){
        if (player == null || !player.server.isSameThread()) throw new IllegalStateException("Native fixture requires the server thread");
        var definition = MonarchRoster.byId(identity).orElseThrow();
        if (com.huntersandgates.classes.HunterClassAccess.role(player).isEmpty())
            throw new AssertionError("The existing fixture must supply an actual native hunter class");
        if (JobChangeQuestManager.activeAttemptId(player) != null)
            throw new AssertionError("Disposable Monarch qualification must never complete or rewrite an active native dungeon attempt");
        var scope = new Scope(player, identity,exclusive);
        try {
            scope.qualify(definition);
            return scope;
        } catch (Throwable failure) {
            try { scope.close(); } catch (Throwable cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    public static final class Scope implements AutoCloseable {
        private volatile ServerPlayer player;
        private final java.util.UUID owner;
        private final java.nio.file.Path world;
        private volatile java.lang.ref.WeakReference<net.minecraft.server.MinecraftServer> departingServer;
        private final Map<Supplier<net.neoforged.neoforge.attachment.AttachmentType<CompoundTag>>,CompoundTag> rejoinBefore=new java.util.LinkedHashMap<>();
        private int actualWorldRejoins;
        private final String identity;
        private final boolean exclusive;
        private final CompoundTag nativeBefore, persistentBefore;
        private final PowerPolicy policyBefore;
        private final String claimBefore;
        private final boolean noGravityBefore;
        private final Map<Supplier<net.neoforged.neoforge.attachment.AttachmentType<CompoundTag>>,CompoundTag> classBefore=new java.util.LinkedHashMap<>();
        private final Supplier<net.neoforged.neoforge.attachment.AttachmentType<String>> judgmentAttachment;
        private final boolean judgmentPresent;
        private final String judgmentBefore;
        private boolean policyChanged, closed;
        private Scope(ServerPlayer player, String identity,boolean exclusive) {
            this.exclusive=exclusive;
            this.player = player;
            this.owner=player.getUUID();
            this.world=player.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
            this.identity = identity;
            nativeBefore = state().serializeNBT(player.registryAccess()).copy();
            persistentBefore = player.getPersistentData().copy();
            policyBefore = PowerPolicyServer.policy(player.server);
            noGravityBefore = player.isNoGravity();
            for(var attachment:java.util.List.of(com.huntersandgates.power.PowerProfiles.CLASS_SKILL_ARCHIVE,
                    com.huntersandgates.power.PowerProfiles.CLASS_ADVANCEMENTS))
                classBefore.put(attachment,player.hasData(attachment)?player.getData(attachment).copy():null);
            judgmentAttachment = identity.equals("judgment") ? judgmentFixtureAttachment() : null;
            judgmentPresent = judgmentAttachment != null && player.hasData(judgmentAttachment);
            judgmentBefore = judgmentPresent ? player.getData(judgmentAttachment) : null;
            if (judgmentAttachment != null && com.huntersandgates.families.sans.JudgmentTrialStore.read(player)
                    .filter(progress -> progress.activeTrial() != null).isPresent())
                throw new AssertionError("Disposable Judgment fixture must never replace an active trial");
            var owned = new ArrayList<String>();
            // One bounded snapshot during test setup only; production membership is read without serialization.
            var records = claims().save(new CompoundTag(), player.registryAccess()).getList("Claims", Tag.TAG_COMPOUND);
            for (int i = 0; i < records.size(); i++) {
                var record = records.getCompound(i);
                if (record.hasUUID("Owner") && record.getUUID("Owner").equals(player.getUUID())) owned.add(record.getString("Key"));
            }
            if (owned.size() > 1) throw new AssertionError("Fixture refuses ambiguous existing native claims");
            claimBefore = owned.isEmpty() ? null : owned.getFirst();
        }
        private SololevelingModVariables.PlayerVariables state() {
            return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
        }
        private VesselClaimSavedData claims() { return VesselClaimSavedData.get(player.server.overworld()); }
        private void qualify(MonarchRoster.Definition definition) {
            var temporary = exclusive?policyBefore.withMonarchs(new MonarchRules(MonarchRules.Mode.UNIQUE,
                    policyBefore.monarchs().exceptionalAwakenings(), policyBefore.monarchs().candidateChancePerMillion())):policyBefore;
            PowerPolicyServer.update(player.server, PowerPolicyServer.revision(player.server), temporary);
            policyChanged = !PowerPolicyServer.policy(player.server).equals(policyBefore);
            if (!PowerPolicyServer.policy(player.server).equals(temporary)) throw new AssertionError("Native qualification fixture policy was rejected");
            try {
                claims().release(player.getUUID());
                var state = state();
                state.Player = true;
                state.Level = Math.max(MonarchTechniques.PLAYER_LEVEL, state.Level); state.prevLevel = state.Level;
                state.JOB = 0; state.vesselIdentity = ""; state.vesselType = "";
                // This is explicit synthetic quest history, never represented as a completed dungeon playthrough.
                state.finished_quests = "";
                state.jobtimer = JobChangeQuestManager.STATE_SELECTION;
                state.jobadvpoint = JobChangeQuestManager.requiredPoints(player);
                player.getPersistentData().remove("slr_command_vessel_selection_authorized");
                player.getPersistentData().getCompound("PlayerPersisted").remove("slr_job_change_selection_open_after");
                if (judgmentAttachment != null) {
                    // Explicit saved prerequisite only; the protected production selector still validates and commits the native claim.
                    player.setData(judgmentAttachment, new com.huntersandgates.families.sans.JudgmentTrialProgress(player.getUUID(),
                            com.huntersandgates.families.sans.JudgmentTrialProgress.Trial.JOB_CHANGE.bit(), null, null, 0).encode());
                }
                var vessel = MonarchNativeAccess.vessel(definition).orElseThrow();
                String requested = vessel.hasLegacyJobId()
                        ? net.solocraft.util.VesselManager.definitionForJob(vessel.legacyJobId()).identity() : definition.nativeVesselId();
                JobChangeQuestManager.selectVessel(player, vessel.kind().legacyType(), requested);
                String key = MonarchNativeAccess.claimKey(definition).orElseThrow();
                if (!MonarchNativeAccess.identity(player).filter(identity::equals).isPresent()
                        || !MonarchNativeAccess.holdsClaim(player.server, player.getUUID(), key)
                        || !(identity.equals("shadow") ? JobChangeQuestManager.isShadowPresentation(player)
                                : JobChangeQuestManager.isFinished(player)))
                    throw new AssertionError("Actual native selection did not commit the qualified " + identity + " fixture");
                // Ashborn selection genuinely commits its native identity and
                // claim, then enters SLR's separate presentation phase. Keep
                // that real phase: this synthetic combat fixture neither skips
                // the presentation nor claims a completed quest playthrough.
                player.setNoGravity(noGravityBefore);
                state.syncPlayerVariables(player);
            } finally {
                restorePolicy(); // No temporary settings span asynchronous casts or another family's fixture.
            }
        }
        public Map<String,Object> evidence() {
            if(!exclusive)throw new IllegalStateException("Unrestricted same-job physics cannot emit exclusive native qualification acceptance evidence");
            return Map.of("setup", "synthetic_earned_state", "progression_playthrough", false,
                    "monarch_id", identity, "native_selection_committed", true,
                    "native_unique_claim", true, "restores_original_native_state", true);
        }
        private void restorePolicy() {
            if (!policyChanged) return;
            PowerPolicyServer.update(player.server, PowerPolicyServer.revision(player.server), policyBefore);
            if (!PowerPolicyServer.policy(player.server).equals(policyBefore)) throw new AssertionError("Original fixture policy was not restored");
            policyChanged = false;
        }
        /** Drop the old player/server reference before the real integrated world
         * stops. Keep immutable NBT snapshots only; never release or recreate the
         * actual saved native claim as a substitute for persistence. */
        public void detachForRejoin(ServerPlayer current){
            if(closed||current==null||current!=player||!current.server.isSameThread()||policyChanged)
                throw new IllegalStateException("Only the live native fixture owner can stage its actual world reload");
            var definition=MonarchRoster.byId(identity).orElseThrow();
            if(!com.huntersandgates.classes.HunterAdvancements.definition(current).filter(d->d.id().equals(identity)).isPresent()
                    ||!MonarchNativeAccess.holdsClaim(current.server,owner,MonarchNativeAccess.claimKey(definition).orElseThrow()))
                throw new AssertionError("Earned native job/claim disappeared before the actual save/rejoin");
            rejoinBefore.clear();
            for(var attachment:java.util.List.of(com.huntersandgates.power.PowerProfiles.CLASS_SKILL_ARCHIVE,
                    com.huntersandgates.power.PowerProfiles.CLASS_ADVANCEMENTS,
                    com.huntersandgates.power.PowerProfiles.PROGRESSION,com.huntersandgates.power.PowerProfiles.MONARCH_ROUTES))
                rejoinBefore.put(attachment,current.hasData(attachment)?current.getData(attachment).copy():null);
            departingServer=new java.lang.ref.WeakReference<>(current.server);player=null;
        }

        public boolean detached(){return player==null&&departingServer!=null&&!closed;}
        public int actualWorldRejoins(){return actualWorldRejoins;}

        /** Resume cleanup ownership only after the same actual save reopened.
         * Verify persisted class research and native claim before any restoration;
         * this method grants no job, claim, skill, progress or resource. */
        public void resumeAfterRejoin(ServerPlayer current){
            var old=departingServer==null?null:departingServer.get();
            if(closed||player!=null||departingServer==null||current==null||!current.server.isSameThread()
                    ||!owner.equals(current.getUUID())||current.server.getPlayerList().getPlayer(owner)!=current
                    ||old!=null&&!old.isStopped()
                    ||!world.equals(current.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize()))
                throw new IllegalStateException("Native fixture requires its same owner and actual reopened save after the old server stopped");
            if(!com.huntersandgates.classes.HunterAdvancements.definition(current).filter(d->d.id().equals(identity)).isPresent())
                throw new AssertionError("The actual native class, System, earned job and world claim did not survive saved-world reload");
            for(var entry:rejoinBefore.entrySet())
                if(current.hasData(entry.getKey())!=(entry.getValue()!=null)
                        ||entry.getValue()!=null&&!entry.getValue().equals(current.getData(entry.getKey())))
                    throw new AssertionError("An actual saved class/research/legacy archive changed through world reload");
            player=current;departingServer=null;rejoinBefore.clear();actualWorldRejoins++;
        }

        @Override public void close() {
            if (closed) return;
            if(player==null)throw new IllegalStateException("Detached native fixture must resume through its actual rejoined owner");
            if (!player.server.isSameThread()) throw new IllegalStateException("Native fixture cleanup requires the server thread");
            closed = true;
            Throwable failure = null;
            try { PowerCombat.clear(player); } catch (Throwable error) { failure = error; }
            try {
                claims().release(player.getUUID());
                if (claimBefore != null) claims().claimExisting(claimBefore, player.getUUID());
                state().deserializeNBT(player.registryAccess(), nativeBefore.copy());
                for(var entry:classBefore.entrySet()){
                    if(entry.getValue()==null)player.removeData(entry.getKey());
                    else player.setData(entry.getKey(),entry.getValue().copy());
                }
                if (judgmentAttachment != null) {
                    if (judgmentPresent) player.setData(judgmentAttachment, judgmentBefore);
                    else player.removeData(judgmentAttachment);
                }
                var persistent = player.getPersistentData();
                for (String key : new ArrayList<>(persistent.getAllKeys())) persistent.remove(key);
                persistentBefore.getAllKeys().forEach(key -> persistent.put(key, persistentBefore.get(key).copy()));
                player.setNoGravity(noGravityBefore);
                state().syncPlayerVariables(player);
                if (!nativeBefore.equals(state().serializeNBT(player.registryAccess()))
                        || !persistentBefore.equals(player.getPersistentData())
                        || (claimBefore == null ? MonarchNativeAccess.hasAnyClaim(player.server, player.getUUID())
                            : !MonarchNativeAccess.holdsClaim(player.server, player.getUUID(), claimBefore)))
                    throw new AssertionError("Original native qualification fixture state was not restored exactly");
                if (judgmentAttachment != null && (player.hasData(judgmentAttachment) != judgmentPresent
                        || judgmentPresent && !judgmentBefore.equals(player.getData(judgmentAttachment))))
                    throw new AssertionError("Original Judgment trial attachment was not restored exactly");
                for(var entry:classBefore.entrySet())
                    if(player.hasData(entry.getKey())!=(entry.getValue()!=null)
                            ||entry.getValue()!=null&&!entry.getValue().equals(player.getData(entry.getKey())))
                        throw new AssertionError("Original class migration/research attachment was not restored exactly");
            } catch (Throwable error) { if (failure == null) failure = error; else failure.addSuppressed(error); }
            try { restorePolicy(); } catch (Throwable error) { if (failure == null) failure = error; else failure.addSuppressed(error); }
            if (failure instanceof Error error) throw error;
            if (failure instanceof RuntimeException error) throw error;
            if (failure != null) throw new IllegalStateException("Native qualification cleanup failed", failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static Supplier<net.neoforged.neoforge.attachment.AttachmentType<String>> judgmentFixtureAttachment() {
        // Both accessors already belong to their separate, test-only mods. Neither is packaged in production.
        for (String name : java.util.List.of("com.huntersandgates.families.sans.gametest.mixin.JudgmentStoreTestAccess",
                "com.huntersandgates.families.sans.clienttest.mixin.JudgmentStoreClientTestAccess")) {
            try {
                return (Supplier<net.neoforged.neoforge.attachment.AttachmentType<String>>) Class.forName(name).getMethod("state").invoke(null);
            } catch (ClassNotFoundException absent) {
                // The client and server harness deliberately install different optional test accessors.
            } catch (ReflectiveOperationException broken) {
                throw new AssertionError("The installed test-only Judgment attachment accessor failed", broken);
            }
        }
        throw new AssertionError("A test-only Judgment attachment accessor is required for synthetic certificate setup");
    }
}
