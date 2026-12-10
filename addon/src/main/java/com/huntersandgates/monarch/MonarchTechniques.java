package com.huntersandgates.monarch;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.PowerProgression;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Exact earned-identity gates for implemented Monarch techniques, within the existing power engine. */
public final class MonarchTechniques {
    public static final String FROST_DOMAIN = "monarch_frost_domain";
    public static final String FROST_MANIFESTATION = "monarch_frost_manifestation";
    public static final String IRON_REBUKE = "monarch_iron_rebuke";
    public static final String IRON_MANIFESTATION = "monarch_iron_manifestation";
    public static final String SHADOW_RETINUE = "monarch_shadow_retinue";
    public static final String SHADOW_MANIFESTATION = "monarch_shadow_manifestation";
    public static final String DESTRUCTION_BREATH = "monarch_destruction_breath";
    public static final String DESTRUCTION_MANIFESTATION = "monarch_destruction_manifestation";
    public static final String EVOLUTION_PACK = "monarch_evolution_pack";
    public static final String EVOLUTION_MANIFESTATION = "monarch_evolution_manifestation";
    public static final String JUDGMENT_DOMAIN = "monarch_judgment_domain";
    public static final String JUDGMENT_MANIFESTATION = "monarch_judgment_manifestation";
    public static final String PLAGUE_DOMAIN = "monarch_plague_domain";
    public static final String PLAGUE_BROOD = "monarch_plague_brood";
    public static final String PLAGUE_MANIFESTATION = "monarch_plague_manifestation";
    public static final String CREATION_WORKSHOP = "monarch_creation_workshop";
    public static final String CREATION_CONSTRUCT = "monarch_creation_construct";
    public static final String CREATION_MANIFESTATION = "monarch_creation_manifestation";
    public static final String VOID_DOMAIN = "monarch_void_domain";
    public static final String VOID_ROUTE = "monarch_void_route";
    public static final String VOID_MANIFESTATION = "monarch_void_manifestation";
    public static final int PLAYER_LEVEL = 100;
    private record Shape(PowerCatalog.Operator operator, String mode) {}
    private record Requirement(String monarch, String family, List<Shape> steps) {}
    private static Requirement requirement(String monarch,String family,PowerCatalog.Operator operator,String mode){
        return new Requirement(monarch,family,List.of(new Shape(operator,mode)));
    }
    private static final Set<String> NPC_ONLY = Set.of(SHADOW_RETINUE, SHADOW_MANIFESTATION);
    private static final Map<String, Requirement> REQUIREMENTS = Map.ofEntries(
            Map.entry(FROST_DOMAIN, requirement("frost", "ice", PowerCatalog.Operator.DOMAIN, "monarch_winter")),
            Map.entry(FROST_MANIFESTATION, requirement("frost", "ice", PowerCatalog.Operator.TRANSFORMATION, "monarch_frost")),
            Map.entry(IRON_REBUKE, requirement("iron_body", "super_strength", PowerCatalog.Operator.BARRIER, "monarch_iron")),
            Map.entry(IRON_MANIFESTATION, requirement("iron_body", "super_strength", PowerCatalog.Operator.TRANSFORMATION, "monarch_iron")),
            Map.entry(SHADOW_RETINUE, requirement("shadow", "necromancy", PowerCatalog.Operator.SUMMON, "monarch_shadow")),
            Map.entry(SHADOW_MANIFESTATION, requirement("shadow", "necromancy", PowerCatalog.Operator.TRANSFORMATION, "monarch_shadow")),
            Map.entry(DESTRUCTION_BREATH, requirement("destruction", "destruction", PowerCatalog.Operator.EXTENSION, "monarch_ruin")),
            Map.entry(DESTRUCTION_MANIFESTATION, new Requirement("destruction", "destruction", List.of(
                    new Shape(PowerCatalog.Operator.TRANSFORMATION, "monarch_destruction"),
                    new Shape(PowerCatalog.Operator.SUMMON, "monarch_dragon_legion")))),
            Map.entry(EVOLUTION_PACK, requirement("evolution", "adaptation", PowerCatalog.Operator.SUMMON, "monarch_evolution_pack")),
            Map.entry(EVOLUTION_MANIFESTATION, requirement("evolution", "adaptation", PowerCatalog.Operator.TRANSFORMATION, "monarch_evolution")),
            Map.entry(JUDGMENT_DOMAIN, requirement("judgment", "sans", PowerCatalog.Operator.EXTENSION, "monarch_judgment")),
            Map.entry(JUDGMENT_MANIFESTATION, new Requirement("judgment", "sans", List.of(
                    new Shape(PowerCatalog.Operator.TRANSFORMATION, "monarch_judgment"),
                    new Shape(PowerCatalog.Operator.BONE_FIELD, "none")))),
            Map.entry(PLAGUE_DOMAIN, requirement("plague", "poison", PowerCatalog.Operator.DOMAIN, "monarch_plague")),
            Map.entry(PLAGUE_BROOD, requirement("plague", "poison", PowerCatalog.Operator.SUMMON, "monarch_brood")),
            Map.entry(PLAGUE_MANIFESTATION, requirement("plague", "poison", PowerCatalog.Operator.TRANSFORMATION, "monarch_plague")),
            Map.entry(CREATION_WORKSHOP, requirement("creation", "creation", PowerCatalog.Operator.AURA, "monarch_workshop")),
            Map.entry(CREATION_CONSTRUCT, requirement("creation", "creation", PowerCatalog.Operator.SUMMON, "monarch_creation_guardian")),
            Map.entry(CREATION_MANIFESTATION, requirement("creation", "creation", PowerCatalog.Operator.TRANSFORMATION, "monarch_creation")),
            Map.entry(VOID_DOMAIN, requirement("void", "dimensional_manipulation", PowerCatalog.Operator.DOMAIN, "monarch_void")),
            Map.entry(VOID_ROUTE, requirement("void", "dimensional_manipulation", PowerCatalog.Operator.ANCHOR, "monarch_void_route")),
            Map.entry(VOID_MANIFESTATION, requirement("void", "dimensional_manipulation", PowerCatalog.Operator.TRANSFORMATION, "monarch_void")));

    private MonarchTechniques() {}

    public static Optional<String> requiredIdentity(String abilityId) {
        var rule = abilityId == null ? null : REQUIREMENTS.get(abilityId);
        return rule == null ? Optional.empty() : Optional.of(rule.monarch());
    }

    public static List<String> abilityIds(String monarchId) {
        return REQUIREMENTS.entrySet().stream().filter(e -> e.getValue().monarch().equals(monarchId))
                .map(Map.Entry::getKey).sorted().toList();
    }

    /** These adapt player-only native Shadow mechanics to real Society characters. */
    public static boolean npcOnly(String abilityId) { return abilityId!=null&&NPC_ONLY.contains(abilityId); }

    /** No entity/identity lookup here: authentication may itself require kit readiness. */
    public static boolean npcReady(String monarchId) {
        var ids = abilityIds(monarchId);
        return !ids.isEmpty() && ids.stream().allMatch(id -> exactDefinition(PowerCatalog.get().abilities().get(id)));
    }

    private static boolean exactDefinition(PowerCatalog.Ability ability) {
        if (ability == null) return false;
        var rule = REQUIREMENTS.get(ability.id());
        if (rule == null || PowerCatalog.get().abilities().get(ability.id()) != ability
                || !rule.family().equals(ability.family()) || !ability.tier().equals("signature")
                || ability.requiredMastery() != PowerMastery.MASTER || ability.steps().size() != rule.steps().size()) return false;
        for (int i=0;i<rule.steps().size();i++) {
            var shape=rule.steps().get(i);var step=ability.steps().get(i);
            if(step.type()!=shape.operator()||!step.text("mode", "").equals(shape.mode()))return false;
        }
        return true;
    }

    public static boolean canUse(LivingEntity actor, PowerCatalog.Ability ability) {
        if (actor == null || !exactDefinition(ability) || actor.getServer() == null
                || !actor.getServer().isSameThread() || !PowerPolicyServer.healthy(actor.getServer())) return false;
        if (actor instanceof ServerPlayer && npcOnly(ability.id())) return false;
        var rule = REQUIREMENTS.get(ability.id());
        if (!com.huntersandgates.classes.HunterAdvancements.definition(actor).filter(d->d.id().equals(rule.monarch())).isPresent()
                || !PowerProgression.owns(actor, rule.family())
                || PowerProgression.earned(actor, rule.family()).ordinal() < PowerMastery.MASTER.ordinal()
                || PowerProgression.effective(actor, rule.family()).ordinal() < PowerMastery.MASTER.ordinal()) return false;
        return !(actor instanceof ServerPlayer player)
                || NativeHunterAccess.isSystemPlayer(player) && NativeHunterAccess.level(player) >= PLAYER_LEVEL;
    }
}
