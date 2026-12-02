package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.neoforged.neoforge.event.level.ExplosionEvent;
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
 * Initial conventional-weapon boundary. Explicit classification deliberately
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
        if (source.is(CONVENTIONAL_DAMAGE) || isConventionalProjectile(direct)) return true;
        // An ordinary unawakened player's melee attack has no native mana source.
        // Do not classify managed Hunter melee or native magical damage by item appearance.
        if (source.is(DamageTypes.PLAYER_ATTACK) && source.getEntity() instanceof Player player) {
            return !NativeHunterAccess.isAwakened(player);
        }
        // Plain vanilla arrows/tridents from dispensers or unawakened humans.
        // A native spell can also use a projectile; never treat every arrow-shaped
        // entity or every awakened attack as ordinary without checking provenance.
        return direct instanceof AbstractArrow
                && (source.is(DamageTypes.ARROW) || source.is(DamageTypes.TRIDENT))
                && (source.getEntity() == null || source.getEntity() instanceof Player player
                    && !NativeHunterAccess.isAwakened(player));
    }

    public static boolean isConventionalProjectile(Entity direct) {
        return direct != null && direct.getType().is(CONVENTIONAL_PROJECTILES);
    }

    /** Filter conventional blast targets before damage AND explosion knockback. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (!event.getLevel().isClientSide
                && isConventionalProjectile(event.getExplosion().getDirectSourceEntity())) {
            Entity attacker=event.getExplosion().getIndirectSourceEntity();
            if(NativeTaczDuty.managed(attacker)){
                // Duty-item use never authorizes explosive damage to buildings.
                event.getAffectedBlocks().clear();
                event.getAffectedEntities().clear();
            }else event.getAffectedEntities().removeIf(MagicalBeastImmunity::isMagicalBeast);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!event.getEntity().level().isClientSide
                && isConventional(event.getSource())
                &&(isMagicalBeast(event.getEntity())||!NativeTaczDuty.permitsImpact(event.getSource().getEntity(),event.getEntity()))) {
            event.setCanceled(true);
        }
    }
}
