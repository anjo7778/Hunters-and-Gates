package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.*;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** Disposable-world fixtures only; the real command, civic publisher, network and save owner are used. */
final class NativeHistoryClientProbe {
    private static final Map<String,Object> evidence = new LinkedHashMap<>();
    private static final UUID PRIVATE = new UUID(317,90001);
    private static final List<UUID> REPORTS = new ArrayList<>();
    private static WorldChronicle.Event privateEvent;
    private static int publicFloor;
    private static long startCycle;
    private static UUID scoutRoot;
    private static int scoutEpisode;
    private static UUID defenseTarget;
    private static UUID defenseReceipt;
    private NativeHistoryClientProbe() {}

    static void absent(ServerPlayer p) {
        require(NativeChronicleRuntime.snapshot(p.server).status() == ChronicleStorage.Status.ABSENT,
                "Ordinary world must not enable history without owner consent");
        evidence.put("initially_absent", true);
    }

    static boolean configured(ServerPlayer p) {
        var snapshot = NativeChronicleRuntime.snapshot(p.server);
        return snapshot.status() == ChronicleStorage.Status.CONFIGURED &&
                snapshot.chronicle().migrated() && snapshot.chronicle().initialEra() == WorldChronicle.Era.ESTABLISHED;
    }

    static void publish(ServerPlayer p) {
        require(configured(p), "Actual owner command did not configure the ordinary world");
        var h = NativeChronicleRuntime.configured(p.server).orElseThrow();
        var data = SocietyServices.nativeData(p.server);
        var civic = SocietyServices.state(p.server).civic();
        var own = civic.registration(p.getUUID());
        require(own != null, "Existing native registration required for the public report fixture");
        var country = CountryServer.data(p.server).state();
        long cycle = data.getSimulationCycle();
        startCycle = h.startCycle();
        REPORTS.clear();
        // These are deliberately labeled test-only publications, not claims of played raids.
        for (int i=0;i<18;i++) {
            UUID source = UUID.randomUUID();
            require(civic.publish(source,CivicState.Topic.REASSESSMENT,p.getUUID(),own.country(),cycle,
                    "Disposable archive UI fixture",i%2==0), "Fixture publication rejected");
            REPORTS.add(CivicChronicleSource.reportId(source));
        }
        UUID region = CivicChronicleSource.countryRegion(country.seed(),own.country());
        privateEvent = new WorldChronicle.Event(PRIVATE,cycle,region,WorldChronicle.Kind.AWAKENING_WITNESSED_PRIVATE,
                WorldChronicle.Origin.COMMITTED,WorldChronicle.Visibility.PRIVATE,List.of(p.getUUID()),List.of());
        require(h.observe(privateEvent) == WorldChronicle.Result.ADDED, "Private fixture admission");
        data.setDirty();
        evidence.put("owner_command", true);
        evidence.put("fixture", "Test-only published reports and private record; no invented played raid or completed objective.");
    }

    static boolean ready(ServerPlayer p) {
        var h = NativeChronicleRuntime.configured(p.server).orElseThrow();
        for (UUID id : REPORTS) {
            var stored = h.retainedEvent(id);
            if (stored.isEmpty()) return false;
        }
        // publicPage contains only committed archive entries, never pending or private records.
        var snapshot = h.snapshot();
        if (!REPORTS.stream().allMatch(id -> snapshot.events().stream().anyMatch(e -> e.id().equals(id)))) return false;
        var view = HistoryArchiveService.read(p,HistoryArchiveView.Query.initial());
        int count = (int)snapshot.events().stream().filter(e -> e.visibility()==WorldChronicle.Visibility.PUBLIC).count();
        require(view.total()==count && view.ceiling()==count && count>=18, "Private record leaked into public count");
        require(h.retainedEvent(PRIVATE).orElseThrow().equals(privateEvent), "Private source lost");
        require(view.rows().stream().noneMatch(row -> row.title().equals("Awakening witnessed private")), "Private fixture leaked into page");
        publicFloor = count;
        evidence.put("publications_archived", REPORTS.size());
        evidence.put("private_excluded", true);
        return true;
    }

    static boolean scoutReady(ServerPlayer p) {
        var incidentId = NativeSocietyMonsterClientProbe.incidentId();
        var offered = NativeStoryObjectives.offers(p).stream().filter(o -> o.incident().equals(incidentId) &&
                o.type()==StoryObjectives.Type.SCOUT && o.available()).findFirst();
        if (offered.isEmpty()) return false;
        var saved = com.huntersandgates.monster.MonsterSocietyServer.existingData(p.server);
        var incident = saved.state().disasters().incident(incidentId).orElseThrow();
        var h = NativeChronicleRuntime.configured(p.server).orElseThrow();
        UUID root = MonsterChronicleSource.rootId(incident);
        if (h.snapshot().events().stream().noneMatch(e -> e.id().equals(root))) return false;
        scoutRoot = root;
        scoutEpisode = offered.get().episode();
        evidence.put("native_incident_archived", true);
        return true;
    }
    static int scoutEpisode() { return scoutEpisode; }
    static boolean scoutStatus(ServerPlayer p, StoryObjectives.Status expected) {
        var h = NativeChronicleRuntime.configured(p.server).orElseThrow();
        boolean match = scoutRoot != null &&
                StoryObjectives.status(h,p.getUUID(),scoutRoot,StoryObjectives.Type.SCOUT)==expected;
        if (match && expected==StoryObjectives.Status.ACCEPTED) evidence.put("scout_accept_command",true);
        if (match && expected==StoryObjectives.Status.COMPLETED) evidence.put("scout_real_survey",true);
        return match;
    }
    static boolean defenseReady(ServerPlayer p) {
        return NativeStoryRuntime.offers(p).stream().anyMatch(o -> o.incident().equals(NativeSocietyMonsterClientProbe.incidentId()) &&
                o.episode()==scoutEpisode && o.available() && o.liveTarget());
    }

    static void acceptDefense(ServerPlayer p) {
        command(p,"hunterstory accept " + NativeSocietyMonsterClientProbe.incidentId() + " " + scoutEpisode);
        var h=NativeChronicleRuntime.configured(p.server).orElseThrow();
        require(StoryDefense.status(h,p.getUUID(),scoutRoot)==StoryDefense.Status.ACCEPTED,
                "Native defense acceptance was not recorded");
        evidence.put("defense_accept_command",true);
    }

    static void defeatDefense(ServerPlayer p) {
        var h=NativeChronicleRuntime.configured(p.server).orElseThrow();
        require(StoryDefense.status(h,p.getUUID(),scoutRoot)==StoryDefense.Status.ACCEPTED,
                "Defense must be accepted before damage");
        defenseTarget=NativeSocietyMonsterClientProbe.defeatForStory(p);
        evidence.put("defense_player_attributed_damage",true);
    }

    static boolean defenseRecorded(ServerPlayer p) {
        var h=NativeChronicleRuntime.configured(p.server).orElseThrow();
        var saved=com.huntersandgates.monster.MonsterSocietyServer.existingData(p.server);
        var incident=saved.state().disasters().incident(NativeSocietyMonsterClientProbe.incidentId()).orElseThrow();
        if(!MonsterChronicleSource.confirmedEscape(incident,defenseTarget,scoutEpisode))return false;
        if(StoryDefense.status(h,p.getUUID(),scoutRoot)!=StoryDefense.Status.COMPLETED)return false;
        var events=h.snapshot().events();
        var completed=events.stream().filter(e -> e.kind()==WorldChronicle.Kind.STORY_DEFENSE_COMPLETED &&
                e.subjects().equals(List.of(p.getUUID(),defenseTarget))).toList();
        if(completed.isEmpty())return false; // Wait for the normal durable history drain.
        require(completed.size()==1,"Duplicate defense completion for the actual creature");
        var receipt=completed.getFirst();
        require(receipt.visibility()==WorldChronicle.Visibility.PRIVATE && receipt.origin()==WorldChronicle.Origin.COMMITTED &&
                receipt.causes().size()==1,"Defense completion must be a committed private causal record");
        var accepted=h.archivedEvent(receipt.causes().getFirst()).orElseThrow();
        require(accepted.kind()==WorldChronicle.Kind.STORY_DEFENSE_ACCEPTED &&
                accepted.subjects().equals(List.of(p.getUUID())) && accepted.causes().equals(List.of(scoutRoot)),
                "Defense receipt must identify the exact accepted incident and actor");
        defenseReceipt=receipt.id();
        evidence.put("defense_native_loss_confirmed",true);
        evidence.put("defense_private_archived_once",true);
        return true;
    }

    static void rejoined(ServerPlayer p) {
        require(configured(p), "History opt-in lost on actual world reopen");
        var h = NativeChronicleRuntime.configured(p.server).orElseThrow();
        require(h.startCycle()==startCycle && h.retainedEvent(PRIVATE).orElseThrow().equals(privateEvent),
                "Original history baseline or private record changed across world reopen");
        for (UUID id : REPORTS) require(h.snapshot().events().stream().filter(e -> e.id().equals(id)).count()==1,
                "Original publication missing or duplicated after world reopen");
        require(HistoryArchiveService.read(p,HistoryArchiveView.Query.initial()).total()>=publicFloor,
                "Public history shrank across actual reopen");
        require(scoutStatus(p,StoryObjectives.Status.COMPLETED), "Private scout completion missing after actual world reopen");
        require(defenseReceipt!=null && StoryDefense.status(h,p.getUUID(),scoutRoot)==StoryDefense.Status.COMPLETED &&
                h.archivedEvent(defenseReceipt).filter(e -> e.visibility()==WorldChronicle.Visibility.PRIVATE &&
                        e.subjects().equals(List.of(p.getUUID(),defenseTarget))).isPresent() &&
                h.snapshot().events().stream().filter(e -> e.kind()==WorldChronicle.Kind.STORY_DEFENSE_COMPLETED &&
                        e.subjects().equals(List.of(p.getUUID(),defenseTarget))).count()==1,
                "Exact private native defense receipt must survive the actual world reopen without duplication");
        evidence.put("defense_rejoin_verified",true);
        evidence.put("save_rejoin_verified", true);
    }

    static void enable(ServerPlayer p) {
        command(p,"hunterhistory enable_existing established");
        require(configured(p), "History initialization did not persist");
    }

    static void acceptScout(ServerPlayer p) {
        command(p,"hunterstory field accept scout " + NativeSocietyMonsterClientProbe.incidentId() + " " + scoutEpisode);
        require(scoutStatus(p,StoryObjectives.Status.ACCEPTED), "Native scout acceptance was not recorded");
    }

    static void surveyScout(ServerPlayer p) {
        command(p,"hunterstory field survey scout " + NativeSocietyMonsterClientProbe.incidentId() + " " + scoutEpisode);
        require(scoutStatus(p,StoryObjectives.Status.COMPLETED), "Real loaded native escapee was not surveyed");
    }

    static void open(ServerPlayer p) { command(p,"hunterhistory open"); }

    private static void command(ServerPlayer p,String value) {
        try {
            require(p.server.getCommands().getDispatcher().execute(value,p.createCommandSourceStack()) == 1,
                    "Native history command rejected: " + value);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException failure) {
            throw new IllegalStateException("Native history command failed: " + value,failure);
        }
    }

    static int publicFloor() { return publicFloor; }
    static Map<String,Object> evidence() { return Map.copyOf(evidence); }
    private static void require(boolean ok,String reason) { if (!ok) throw new IllegalStateException(reason); }
}
