package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.EvolutionPolicyData;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.NativeDisciplineTalents;
import com.huntersandgates.society.NativeEvolutionPresentation;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.network.SocietyView;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;

/** Disposable original actors and real funded service; never creates a talent, receipt, or UI payload. */
final class NativeTalentClientProbe {
    static final String PUPIL_NAME = "Rendered talent pupil";
    private final Path output;
    private final Map<String, Object> evidence = new LinkedHashMap<>();
    private UUID owner, pupil, teacher;
    private NativeDisciplineTalents paidTalents;
    private int frozenBase;

    NativeTalentClientProbe(Path output) { this.output = output; }
    UUID pupil() { return pupil; }
    Map<String, Object> evidence() { return Map.copyOf(evidence); }

    void prepare(ServerPlayer player) {
        require(owner == null, "Rendered talent actors require a fresh disposable world");
        requireOwner(player); owner = player.getUUID();
        require(EvolutionPolicyServer.npcGrowthEnabled(player.server)
                        && EvolutionPolicyServer.npcTalentsEnabled(player.server),
                "Connected owner must first enable both original prospective options");
        var services = SocietyServices.state(player.server);
        require(services != null, "Original Society services are unavailable");
        services.life().settings(false, false);
        pupil = actor(player, PUPIL_NAME, 35, 500);
        teacher = actor(player, "Rendered talent instructor", 40, 100);
        SocietyServices.changed(player.server);
        evidence.put("owner", owner.toString()); evidence.put("pupil", pupil.toString()); evidence.put("teacher", teacher.toString());
        evidence.put("pupil_name", PUPIL_NAME);
        evidence.put("fixture", "Two disclosed original noncanonical Fighter records, levels 35 and 40, native wallets 500 and 100, matching FRONTLINE specialty and existing country residence. Original discipline 0 prevents autonomous mentor selection; the owner explicitly requests one compatible paid lesson. Normal post-tick growth reconciliation performs adoption. No talent record, receipt, XP award, or UI response is inserted.");
        evidence.put("created_game_time", player.server.overworld().getGameTime());
    }

    private UUID actor(ServerPlayer viewer, String name, int level, long wallet) {
        var data = SocietyServices.nativeData(viewer.server);
        long cycle = Math.max(0, data.getSimulationCycle());
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, name, "E", "Fighter");
        // Let the original dossier owner initialize first; later native sweeps must not replace the disclosed controls.
        HunterReputationManager.ensureNpcDossier(profile);
        profile.level = level; profile.potential = 50; profile.discipline = 0;
        profile.awakeningPower = 100; profile.powerCeiling = 500;
        profile.marketGold = wallet; profile.combatFatigue = 0;
        profile.status = HunterLifeStatus.ACTIVE; profile.operationalState = HunterOperationalState.IDLE;
        profile.injuryDaysRemaining = 0; profile.markIndependent(); HunterProgressionRules.recalculatePower(profile);
        var initialized = profile.save();
        require(!HunterReputationManager.ensureNpcDossier(profile) && initialized.equals(profile.save()),
                "Original dossier initialization must preserve these disclosed settled prerequisites");
        data.putHunterProfile(profile);
        var services = SocietyServices.state(viewer.server);
        services.life().enroll(profile.hunterId, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE,
                "Learn", false, 24, false, cycle, profile.trainingSessions, profile.raids);
        services.life().observe(profile.hunterId, cycle, profile.trainingSessions, profile.raids,
                true, false, 0, LifeState.Routine.AVAILABLE);
        var countries = CountryServer.data(viewer.server);
        var capital = countries.state().country(0).cities().getFirst();
        var citizen = countries.state().enroll(profile.hunterId, false, profile.country,
                capital.x(), capital.z(), true, null, cycle);
        require(citizen.residence() == 0, "The actual native record must have its declared original country residence");
        services.civic().observe(profile.hunterId, false, profile.name, 0, profile.rank, CivicState.LicenseStatus.ACTIVE, cycle);
        countries.setDirty(); data.setDirty();
        require(growth(profile) == null, "Native registration must not fabricate an already learned talent");
        return profile.hunterId;
    }

    boolean adopted(ServerPlayer player) {
        identity(player);
        for (UUID id : List.of(pupil, teacher)) {
            var profile = profile(player, id); var state = growth(profile);
            require(((NativeGrowthCarrier) (Object) profile).hg$getQuarantinedGrowth() == null,
                    "Normal original adoption must not quarantine these disclosed actors");
            if (state == null || state.evolution() == null) return false;
            require(state.evolution().talents() == null && profile.trainingSessions == 0,
                    "The rendered prerequisite cannot contain earlier talent work");
        }
        evidence.put("adopted_game_time", player.server.overworld().getGameTime());
        evidence.put("adoption", "original_bounded_post_tick_reconciliation");
        return true;
    }

    void paidLesson(ServerPlayer player) {
        identity(player); require(paidTalents == null, "Only one disclosed paid lesson is permitted");
        var data = SocietyServices.nativeData(player.server); var pupilProfile = profile(player, pupil);
        var teacherProfile = profile(player, teacher); var before = growth(pupilProfile);
        require(before != null && before.evolution() != null && before.evolution().talents() == null,
                "The original pupil must have a settled unlearned continuation");
        require(LifeService.changeCareer(player.server, teacher, LifeState.Career.INSTRUCTOR)
                        && LifeService.requestMentor(player.server, pupil, teacher),
                "Original compatible instructor and mentor admission must succeed");
        long cycle = data.getSimulationCycle(); long oldTraining = pupilProfile.trainingSessions;
        long pupilGold = pupilProfile.marketGold, teacherGold = teacherProfile.marketGold;
        int pupilFatigue = pupilProfile.combatFatigue, teacherFatigue = teacherProfile.combatFatigue;
        long tuition = 5L + teacherProfile.level;
        long raw = HunterProgressionRules.trainingXp(1,
                new Random(pupil.getMostSignificantBits() ^ teacher.getLeastSignificantBits() ^ cycle));
        frozenBase = before.evolution().efficiencyPermille();
        var unlearned = NativeDisciplineTalents.enroll(pupil); // Pure expected arithmetic; never installed.
        int priorRate = unlearned.efficiency(frozenBase, NativeDisciplineTalents.Discipline.PHYSICAL);
        var beforeView = readonlyView(player);
        require(beforeView.disciplines() == null, "Read-only inspection must not enroll missing talents");
        evidence.put("before", snapshot(player, "native-before"));
        require(LifeService.trainAtAcademy(player.server, pupil), "The original funded academy transaction must complete");
        var after = growth(pupilProfile); paidTalents = after.evolution().talents();
        require(paidTalents != null && paidTalents.lastLesson() != null
                        && paidTalents.lastLesson().hunter().equals(pupil)
                        && paidTalents.lastLesson().teacher().equals(teacher)
                        && paidTalents.lastLesson().cycle() == cycle
                        && paidTalents.lastLesson().tuition() == tuition
                        && paidTalents.lastLesson().rawXp() == raw,
                "Only the original committed paid lesson may issue this exact talent receipt");
        require(pupilProfile.marketGold == pupilGold - tuition && teacherProfile.marketGold == teacherGold + tuition
                        && pupilProfile.combatFatigue == pupilFatigue + 8 && teacherProfile.combatFatigue == teacherFatigue + 2
                        && pupilProfile.trainingSessions == oldTraining + 1 && after.trainingSessions() == oldTraining + 1,
                "Original wallets, both fatigue charges and one native training checkpoint must settle together");
        require(after.evolution().progress().equals(before.evolution().progress().award(raw, priorRate)),
                "The original single XP award must use the prior rate before earned improvement");
        for (var discipline : NativeDisciplineTalents.Discipline.values())
            require(paidTalents.disciplines().get(discipline).earnedPermille()
                            == (discipline == NativeDisciplineTalents.Discipline.PHYSICAL ? 1 : 0),
                    "One physical lesson cannot fabricate other discipline improvement");
        var savedPupil = pupilProfile.save(); var savedTeacher = teacherProfile.save();
        require(!LifeService.trainAtAcademy(player.server, pupil)
                        && savedPupil.equals(pupilProfile.save()) && savedTeacher.equals(teacherProfile.save()),
                "The original same-cycle lesson replay must be read-only and denied");
        // End this actual assignment through its original owner. Native personality 0 prevents reassignment.
        SocietyServices.state(player.server).life().releaseMentor(pupil, cycle); data.setDirty();
        evidence.put("after", snapshot(player, "native-after"));
        evidence.put("lesson", Map.of("cycle", cycle, "tuition", tuition, "raw_xp", raw,
                "prior_physical_permille", priorRate, "receipt", paidTalents.lastLesson().event().toString(),
                "same_cycle_replay_denied", true, "mentor_released_after_completion", true));
        evidence.put("active", expectedView(player, true));
    }

    boolean paused(ServerPlayer player) {
        identity(player);
        if (EvolutionPolicyServer.npcTalentsEnabled(player.server)) return false;
        require(EvolutionPolicyServer.npcGrowthEnabled(player.server), "Pausing talent must preserve ordinary NPC growth");
        evidence.put("paused", expectedView(player, false));
        evidence.put("paused_native", snapshot(player, "native-paused"));
        return true;
    }

    Map<String, Object> expectedView(ServerPlayer player, boolean active) {
        identity(player); var view = readonlyView(player); var rates = view.disciplines();
        var state = growth(profile(player, pupil));
        require(rates != null && rates.active() == active && view.growthActive()
                        && state.evolution().efficiencyPermille() == frozenBase
                        && paidTalents.equals(state.evolution().talents()),
                "The original owner view must preserve the paid rates and reflect the current independent policy");
        return Map.of("base_permille", frozenBase, "physical_permille", rates.physicalPermille(),
                "weapon_technique_permille", rates.weaponTechniquePermille(), "arcane_permille", rates.arcanePermille(),
                "healing_permille", rates.healingPermille(), "active", rates.active(), "growth_active", view.growthActive(),
                "native_rank", profile(player, pupil).rank, "owner_readonly", true);
    }

    private SocietyView.EvolutionInspection readonlyView(ServerPlayer player) {
        var pupilProfile = profile(player, pupil); var before = pupilProfile.save();
        var teacherBefore = profile(player, teacher).save();
        var view = NativeEvolutionPresentation.ownerView(player, pupilProfile);
        require(view != null && before.equals(pupilProfile.save()) && teacherBefore.equals(profile(player, teacher).save()),
                "The actual authorized owner projection must leave both full original profiles unchanged");
        return view;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> snapshot(ServerPlayer player, String label) {
        try {
            var data = SocietyServices.nativeData(player.server); var directory = output.resolve(label);
            require(!Files.exists(directory), "Evidence snapshots cannot overwrite earlier native observations");
            Files.createDirectories(directory); data.setDirty(); player.server.overworld().getDataStorage().save();
            IOUtilities.waitUntilIOWorkerComplete();
            var worldData = player.server.getWorldPath(LevelResource.ROOT).resolve("data");
            var files = new LinkedHashMap<String, Object>();
            for (String name : List.of("hunter_society.dat", EvolutionPolicyData.NAME + ".dat")) {
                Path source = worldData.resolve(name), target = directory.resolve(name);
                require(Files.isRegularFile(source), "Original native SavedData file missing: " + name);
                Files.copy(source, target); files.put(name, artifact(target));
            }
            NbtIo.writeCompressed(profile(player, pupil).save(), directory.resolve("pupil.nbt"));
            NbtIo.writeCompressed(profile(player, teacher).save(), directory.resolve("teacher.nbt"));
            files.put("pupil.nbt", artifact(directory.resolve("pupil.nbt")));
            files.put("teacher.nbt", artifact(directory.resolve("teacher.nbt")));
            var member = HunterSocietySavedData.class.getDeclaredField("FACTORY"); member.setAccessible(true);
            var factory = (SavedData.Factory<HunterSocietySavedData>) member.get(null);
            var reader = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer(), player.registryAccess());
            var reopened = reader.get(factory, "hunter_society");
            require(reopened != null && reopened.getSimulationCycle() == data.getSimulationCycle(),
                    "The original native factory must reopen this actual saved Society cycle");
            for (UUID id : List.of(pupil, teacher)) {
                var live = profile(player, id); var loaded = reopened.getHunterProfile(id);
                require(loaded != null && loaded != live && loaded.hunterId.equals(id)
                                && growth(loaded).equals(growth(live)) && loaded.marketGold == live.marketGold
                                && loaded.combatFatigue == live.combatFatigue && loaded.trainingSessions == live.trainingSessions,
                        "Original disk reopen must preserve identities, continued XP, talent, payment and fatigue");
            }
            return Map.of("files", files, "native_cycle", data.getSimulationCycle(),
                    "game_time", player.server.overworld().getGameTime(), "original_factory_reopen", true);
        } catch (Exception failure) { throw new IllegalStateException("Cannot retain original talent evidence: " + label, failure); }
    }

    private Map<String, Object> artifact(Path path) throws Exception {
        return Map.of("filename", output.relativize(path).toString().replace('\\', '/'), "bytes", Files.size(path),
                "sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))));
    }
    private void identity(ServerPlayer player) {
        requireOwner(player);
        require(owner != null && owner.equals(player.getUUID()) && pupil != null && teacher != null,
                "Original connected owner and both native identities must persist");
        require(profile(player, pupil).hunterId.equals(pupil) && profile(player, teacher).hunterId.equals(teacher),
                "The original native registry must retain both exact IDs");
    }
    private static void requireOwner(ServerPlayer player) {
        require(player != null && player.server.isSameThread() && !player.server.isDedicatedServer()
                        && !player.server.isPublished() && player.server.getPlayerList().getPlayer(player.getUUID()) == player
                        && CountryServer.canEdit(player) && player.isAlive() && !player.isCreative() && !player.isSpectator(),
                "Rendered talent acceptance requires its actual connected private integrated survival owner");
    }
    private static SocietyHunterProfile profile(ServerPlayer player, UUID id) {
        var profile = SocietyServices.nativeData(player.server).getHunterProfile(id);
        require(profile != null, "Original native actor is missing: " + id); return profile;
    }
    private static NativeGrowthState growth(SocietyHunterProfile profile) {
        return ((NativeGrowthCarrier) (Object) profile).hg$getGrowth();
    }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }
}
