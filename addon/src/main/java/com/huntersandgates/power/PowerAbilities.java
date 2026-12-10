package com.huntersandgates.power;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeActionCastGate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.skill.AbilityExecutor;
import net.solocraft.api.skill.HunterAbility;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Registers actual contributed SLR skills, available through its existing skill UI. */
public final class PowerAbilities {
    public record Definition(PowerFamily family, String id, String name, String summary,
                             String detail, ChatFormatting color, AbilityCost cost, int cooldown,
                             AbilityExecutor executor) {}
    private static final Map<String, Definition> DEFINITIONS = new LinkedHashMap<>();
    private static boolean registered;

    private PowerAbilities() {}

    public static void register() {
        if (registered) return;
        com.huntersandgates.progression.PowerMasteryCatalog.entries("sans"); // Validate all challenge references before gameplay.
        for (var spec : com.huntersandgates.platform.PowerCatalog.get().abilities().values()) {
            var family = PowerFamily.fromId(spec.family());
            if (family.isEmpty()) continue;
            add(new Definition(family.get(),spec.id(),spec.name(),spec.summary(),spec.detail(),
                    ChatFormatting.valueOf(spec.color()),AbilityCost.valueOf(spec.cost()),spec.cooldown(),context -> {
                boolean useful=com.huntersandgates.platform.PowerEngine.execute(context.player(),spec);
                NativeCastCommits.useful(context,spec,useful);
                if (!useful)
                    noEffect(context,"No valid target, safe destination, stored energy or effect capacity.");
            }));
        }
        registered = true;
    }

    private static void add(Definition definition) {
        var owningClass=com.huntersandgates.classes.HunterRole.forSkill(definition.id())
                .map(role->ResourceLocation.parse(role.nativeId()))
                // Retain registered legacy names so SLR can remove old learned
                // entries safely. This owner is never registered as a class or
                // offered by the native evaluator; class menus cannot offer it.
                .orElseGet(()->ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,"retired_power_family"));
        // Advanced techniques are gated by the exact earned native Vessel at execution.
        // A player can retain any native base class after Job Change.
        if(com.huntersandgates.classes.HunterAdvancements.isAdvancementSkill(definition.id())
                &&com.huntersandgates.classes.HunterRole.forSkill(definition.id()).isEmpty())owningClass=null;
        HunterAbility ability = HunterAbility.instant(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, definition.id()),
                definition.name(), definition.summary(), definition.detail(), definition.color(), definition.cost(), definition.cooldown(), owningClass);
        HunterAbilityRegistry.register(ability, context -> NativeCastCommits.execute(context,
                com.huntersandgates.platform.PowerCatalog.get().abilities().get(definition.id()), () -> {
            if (!PowerCombat.eligible(context.player(), definition.family()) || !PowerCombat.canUseAbility(context.player(), definition.id())) {
                noEffect(context, "This ability is not available to your native hunter class.");
                return;
            }
            String actionLock=NativeActionCastGate.reason(context.player());
            if (actionLock!=null) {
                // Defensive fallback for callers invoking an executor outside the registry.
                noEffect(context, actionLock);
                return;
            }
            if (definition.id().equals("bone_barrage") || definition.id().equals("gaster_blaster") || definition.id().equals("spirit_arsenal")) {
                long active = context.level().getEntitiesOfClass(PowerConstructEntity.class,
                                context.player().getBoundingBox().inflate(96), entity -> entity.ownedBy(context.player()))
                        .size();
                if (active > 6) { noEffect(context, "Your previous constructs are still active."); return; }
            }
            // Keep default stage/target cost modifiers. SLR checks this cost before executing
            // and spends it afterward, once. Never introduce an un-prechecked dynamic surcharge.
            definition.executor().execute(context);
        }));
        DEFINITIONS.put(definition.id(), definition);
    }

    public static List<Definition> all() { return List.copyOf(DEFINITIONS.values()); }
    public static List<Definition> forFamily(PowerFamily family) {
        return DEFINITIONS.values().stream().filter(definition -> definition.family() == family).toList();
    }
    public static Definition byId(String id) { return DEFINITIONS.get(id); }

    private static void noEffect(AbilityExecutor.AbilityContext context, String reason) {
        context.noEffect();
        context.player().displayClientMessage(Component.literal(reason).withStyle(ChatFormatting.GRAY), true);
    }

}
