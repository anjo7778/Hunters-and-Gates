package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/**
 * Initial conventional-firearm boundary. Explicit classification deliberately
 * avoids confusing every hostile vanilla mob or every SLR entity with a magical
 * beast. The remaining native roster and weapon paths must be audited before
 * declaring the full manhwa immunity rule complete.
 */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class MagicalBeastImmunity {
    public static final TagKey<EntityType<?>> MAGICAL_BEASTS = entityTag("magical_beasts");
    public static final TagKey<EntityType<?>> CONVENTIONAL_PROJECTILES = entityTag("conventional_projectiles");
    public static final TagKey<DamageType> CONVENTIONAL_DAMAGE = TagKey.create(
            Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "conventional_weapon_damage"));
    private MagicalBeastImmunity() {}

    private static TagKey<EntityType<?>> entityTag(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, path));
    }

    public static boolean isMagicalBeast(Entity entity) {
        if (entity instanceof PartEntity<?> part) entity = part.getParent();
        if (entity == null || entity instanceof Player || entity instanceof HunterEntity) return false;
        // These native types are exercised by the existing native encounter fixtures.
        if (entity.getType() == SololevelingModEntities.GOBLIN_CLUB.get()
                || entity.getType() == SololevelingModEntities.GOBLIN_KING.get()) return true;
        if (entity.getType().is(MAGICAL_BEASTS)) return true;
        // Native gate-break provenance is written by the existing native gate owner.
        return entity instanceof Mob && entity.getPersistentData().hasUUID("hs_gate_break_id");
    }

    public static boolean isConventional(DamageSource source) {
        Entity direct = source.getDirectEntity();
        return source.is(CONVENTIONAL_DAMAGE)
                || direct != null && direct.getType().is(CONVENTIONAL_PROJECTILES);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!event.getEntity().level().isClientSide
                && isMagicalBeast(event.getEntity()) && isConventional(event.getSource())) {
            event.setCanceled(true);
        }
    }
}
