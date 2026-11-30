package com.huntersandgates.power;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.EpicFightGuardBridge;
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
        add(new Definition(PowerFamily.SANS, "bone_barrage", "Bone Barrage", "Launch three magical bones.",
                "Sans family. Projectiles stop at walls and respect party allies.", ChatFormatting.WHITE,
                AbilityCost.LOW, 60, context -> spawnBones(context.player())));
        add(new Definition(PowerFamily.SANS, "shortcut", "Hunter Shortcut", "Blink a short distance to safe ground.",
                "Sans family. Needs a clear path and supported destination. Maximum six blocks.", ChatFormatting.AQUA,
                AbilityCost.LOW, 100, context -> { if (!PowerCombat.shortcut(context.player())) noEffect(context, "No safe destination."); }));
        add(new Definition(PowerFamily.SANS, "gaster_blaster", "Gaster Blaster", "Summon a skull that charges and fires a beam.",
                "Sans family. Aim when casting. The beam fires after a visible wind-up and stops at walls.", ChatFormatting.AQUA,
                AbilityCost.HIGH, 240, context -> spawnBlaster(context.player())));
        add(new Definition(PowerFamily.LIGHTNING, "lightning_mantle", "Lightning Mantle", "Reinforce movement and weapon damage for eight seconds.",
                "Lightning family. +15% movement speed and +20% attack damage. Does not replace weapon combos.", ChatFormatting.YELLOW,
                AbilityCost.MEDIUM, 320, context -> PowerCombat.lightningMantle(context.player())));
        add(new Definition(PowerFamily.LIGHTNING, "arc_lightning", "Hunter Arc Lightning", "Strike an aimed target and up to two nearby enemies.",
                "Lightning family. Each jump is weaker and requires a clear line of sight.", ChatFormatting.YELLOW,
                AbilityCost.MEDIUM, 100, context -> { if (!PowerCombat.arcLightning(context.player())) noEffect(context, "Aim at an enemy within range."); }));
        add(new Definition(PowerFamily.SPIRIT_ARSENAL, "spirit_arsenal", "Hunter Spirit Arsenal", "Summon three blades that launch one after another.",
                "Spirit Arsenal family. Turn to aim each blade as it launches. Blades stop at walls.", ChatFormatting.LIGHT_PURPLE,
                AbilityCost.MEDIUM, 160, context -> spawnSwords(context.player())));
        add(new Definition(PowerFamily.KINETIC, "kinetic_release", "Kinetic Release", "Release stored guard energy in a forward shockwave.",
                "Kinetic family. Successful guards store half the blocked damage up to 40 energy; energy slowly decays.", ChatFormatting.GOLD,
                AbilityCost.LOW, 100, context -> { if (!PowerCombat.releaseKinetic(context.player())) noEffect(context, "Store guard energy and face a nearby enemy."); }));
        registered = true;
    }

    private static void add(Definition definition) {
        HunterAbility ability = HunterAbility.instant(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, definition.id()),
                definition.name(), definition.summary(), definition.detail(), definition.color(), definition.cost(), definition.cooldown(), null);
        HunterAbilityRegistry.register(ability, context -> {
            if (!PowerCombat.eligible(context.player(), definition.family())) {
                noEffect(context, "This ability requires your assigned awakened power family.");
                return;
            }
            if (EpicFightGuardBridge.isActionLocked(context.player())) {
                noEffect(context, "Finish your current combat action before casting.");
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
        });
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

    private static void spawnBones(ServerPlayer player) {
        for (int i = -1; i <= 1; i++) {
            Vec3 direction = player.getLookAngle().yRot(i * .055f);
            player.serverLevel().addFreshEntity(PowerConstructEntity.create(player, PowerConstructEntity.BONE,
                    player.getEyePosition(), direction, PowerCombat.damage(player, 3), i + 1));
        }
        PowerCombat.sound(player, SoundEvents.SKELETON_SHOOT, .65f);
    }

    private static void spawnSwords(ServerPlayer player) {
        for (int i = 0; i < 3; i++) player.serverLevel().addFreshEntity(PowerConstructEntity.create(player,
                PowerConstructEntity.SWORD, player.getEyePosition(), player.getLookAngle(), PowerCombat.damage(player, 6), i));
        PowerCombat.sound(player, SoundEvents.ENCHANTMENT_TABLE_USE, .5f);
    }

    private static void spawnBlaster(ServerPlayer player) {
        Vec3 forward = player.getLookAngle();
        Vec3 side = new Vec3(-forward.z, 0, forward.x).normalize().scale(.7);
        Vec3 proposed = player.getEyePosition().add(side).add(0, .35, 0);
        Vec3 origin = PowerCombat.blockedEnd(player.serverLevel(), player, player.getEyePosition(), proposed);
        if (origin.distanceToSqr(proposed) > .001) origin = player.getEyePosition();
        player.serverLevel().addFreshEntity(PowerConstructEntity.create(player, PowerConstructEntity.BLASTER,
                origin, forward, PowerCombat.damage(player, 12), 0));
        PowerCombat.sound(player, SoundEvents.BEACON_POWER_SELECT, .4f);
    }
}
