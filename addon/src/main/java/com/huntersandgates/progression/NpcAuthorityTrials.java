package com.huntersandgates.progression;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerMastery;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Authored later trials, stored as ordinary evidence in the same family portfolio. */
public final class NpcAuthorityTrials {
    public record Definition(List<PowerMasteryCatalog.Entry> partial, List<PowerMasteryCatalog.Entry> complete) {
        public Definition { partial = List.copyOf(partial); complete = List.copyOf(complete); }
    }
    private static final Map<String, Definition> DEFINITIONS = load();

    public static boolean supports(String family) { return DEFINITIONS.containsKey(family); }
    public static List<PowerMasteryCatalog.Entry> entries(String family, AuthorityLedger.Stage stage) {
        var value = DEFINITIONS.get(family);
        return value == null || stage == AuthorityLedger.Stage.NONE ? List.of()
                : stage == AuthorityLedger.Stage.PARTIAL ? value.partial() : value.complete();
    }
    public static List<MasteryChallenge> challenges(String family, AuthorityLedger.Stage stage) {
        return entries(family, stage).stream().map(PowerMasteryCatalog.Entry::challenge).toList();
    }

    /** A legacy level-derived Transcendent checkpoint is not proof of the authored family milestones. */
    public static boolean masteryProven(String family, FamilyProgress progress) {
        var milestones = PowerMasteryCatalog.challenges(family);
        return supports(family) && progress != null && progress.earned() == PowerMastery.TRANSCENDENT
                && !milestones.isEmpty() && milestones.stream().allMatch(c -> progress.completed().contains(c.id()));
    }

    public static boolean complete(String family, AuthorityLedger.Stage stage, FamilyProgress progress, long attunedAt) {
        var required = challenges(family, stage);
        return masteryProven(family, progress) && progress.lastOutcomeTick() > attunedAt && !required.isEmpty()
                && required.stream().allMatch(c -> progress.completed().contains(c.id()));
    }

    private static Map<String, Definition> load() {
        try (var stream = NpcAuthorityTrials.class.getResourceAsStream("/data/huntersgates/powers/npc_authority_trials.json")) {
            if (stream == null) throw new IllegalStateException("Missing NPC Authority trials");
            return parse(JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException failure) { throw new IllegalStateException("Cannot read NPC Authority trials", failure); }
    }

    public static Map<String, Definition> parse(JsonObject root) {
        if (root.get("schema").getAsInt() != 1) throw new IllegalArgumentException("Unknown NPC Authority trial schema");
        var families = root.getAsJsonObject("families");
        if (families.size() > 64) throw new IllegalArgumentException("Too many NPC Authority families");
        var result = new LinkedHashMap<String, Definition>(); var ids = new HashSet<String>();
        for (var row : families.entrySet()) {
            var family = PowerCatalog.get().families().get(row.getKey());
            if (family == null || !family.authorityEligible() || family.id().equals("sans"))
                throw new IllegalArgumentException("NPC Authority trials require an eligible non-Sans family");
            var value = row.getValue().getAsJsonObject();
            result.put(family.id(), new Definition(parseTrials(family.id(), value, "partial", ids),
                    parseTrials(family.id(), value, "complete", ids)));
        }
        return Map.copyOf(result);
    }

    private static List<PowerMasteryCatalog.Entry> parseTrials(String family, JsonObject value, String stage, Set<String> ids) {
        var entries = value.getAsJsonArray(stage);
        if (entries.isEmpty() || entries.size() > 8) throw new IllegalArgumentException("Invalid Authority trial count");
        var result = new ArrayList<PowerMasteryCatalog.Entry>();
        for (var raw : entries) {
            var row = raw.getAsJsonObject(); String id = row.get("id").getAsString();
            if (!id.startsWith("authority_" + family + "_" + stage + "_") || !ids.add(id))
                throw new IllegalArgumentException("Duplicate or foreign Authority trial");
            var kinds = EnumSet.noneOf(MasteryEvidence.Kind.class);
            for (var kind : row.getAsJsonArray("kinds")) kinds.add(MasteryEvidence.Kind.valueOf(kind.getAsString().toUpperCase(Locale.ROOT)));
            var tactics = EnumSet.noneOf(MasteryEvidence.Tactic.class);
            for (var tactic : row.getAsJsonArray("tactics")) tactics.add(MasteryEvidence.Tactic.valueOf(tactic.getAsString().toUpperCase(Locale.ROOT)));
            var abilities = new HashSet<String>();
            for (var named : row.getAsJsonArray("abilities")) {
                String ability = named.getAsString(); var definition = PowerCatalog.get().abilities().get(ability);
                if (definition == null || !definition.family().equals(family)
                        || stage.equals("partial") && definition.tier().equals("authority"))
                    throw new IllegalArgumentException("Authority trial requires an unavailable technique");
                abilities.add(ability);
            }
            if (abilities.isEmpty()) throw new IllegalArgumentException("Authority trials must name their actual owned techniques");
            var challenge = new MasteryChallenge(id, PowerMastery.TRANSCENDENT, kinds, abilities,
                    row.get("outcomes").getAsInt(), row.get("targets").getAsInt(), row.get("encounters").getAsInt(),
                    row.get("minimum_interval").getAsInt(), row.get("minimum_magnitude").getAsDouble(), false, tactics);
            String name = row.get("name").getAsString(), objective = row.get("objective").getAsString();
            if (name.isBlank() || name.length() > 100 || objective.isBlank() || objective.length() > 600)
                throw new IllegalArgumentException("Invalid Authority trial description");
            result.add(new PowerMasteryCatalog.Entry(challenge, name, objective));
        }
        return List.copyOf(result);
    }
    private NpcAuthorityTrials() {}
}
