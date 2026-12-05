import com.google.gson.GsonBuilder;
import com.huntersandgates.story.campaign.CampaignCatalog;
import com.huntersandgates.story.campaign.CampaignState;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import static com.huntersandgates.story.campaign.CampaignState.*;

/** Exports actual authored Java catalogue values; no hand-copied voice script. */
public final class StoryVoiceExport {
    public record SpokenLine(String scene, String line, String speaker, String profile, String text, String sound) {}
    private static final TreeMap<String, SpokenLine> LINES = new TreeMap<>();

    public static void main(String[] args) throws Exception {
        add(CampaignCatalog.introduction(""));
        for (var era : StartingEra.values()) add(CampaignCatalog.introduction(era.name()));
        // Exhaust the finite, pure narrative state. This never starts Minecraft or grants progress.
        for (int mask = 0; mask < (1 << Milestone.values().length); mask++) {
            var receipts = new ArrayList<Receipt>();
            boolean resolved = false;
            for (var milestone : Milestone.values()) if ((mask & (1 << milestone.ordinal())) != 0) {
                receipts.add(new Receipt(milestone, "voice-export/" + milestone.name(), 0, Provenance.LIVE_OBSERVATION));
                resolved |= milestone == Milestone.NATIVE_SYSTEM_OBSERVED || milestone == Milestone.NATIVE_SYSTEM_DECLINED;
            }
            for (var offer : Offer.values()) {
                if ((offer == Offer.RESOLVED) != resolved) continue;
                for (var approach : Approach.values()) for (boolean enabled : new boolean[] {false, true})
                    add(CampaignCatalog.currentScene(new CampaignState(SCHEMA, true, enabled, "", 1, offer, approach,
                            receipts, List.of(new JournalEntry(1, JournalKind.STARTED, 0)))));
            }
        }
        try {
            var type = Class.forName("com.huntersandgates.story.quest.CampaignQuestCatalog");
            for (Object scene : (List<?>) type.getMethod("scenes").invoke(null)) add((CampaignCatalog.Scene) scene);
        } catch (ClassNotFoundException unavailable) {
            if (List.of(args).contains("--require-quests")) throw unavailable;
        }
        System.out.println(new GsonBuilder().setPrettyPrinting().create().toJson(LINES.values()));
    }

    private static void add(CampaignCatalog.Scene scene) {
        for (var line : scene.lines()) {
            String profile = line.voiceProfileId().contains(":") ? line.voiceProfileId() : "huntersgates:" + line.voiceProfileId();
            String sound = "huntersgates:story." + scene.id() + "." + line.id();
            var value = new SpokenLine(scene.id(), line.id(), line.speaker(), profile, line.text(), sound);
            SpokenLine old = LINES.putIfAbsent(sound, value);
            if (old != null && !old.equals(value)) throw new IllegalStateException("Multiple texts share voice ID " + sound);
        }
    }
}
