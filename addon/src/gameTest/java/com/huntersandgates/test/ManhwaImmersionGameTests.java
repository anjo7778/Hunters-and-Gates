package com.huntersandgates.test;

import com.huntersandgates.immersion.MagicalBeastImmunity;
import com.huntersandgates.monster.MonsterEntities;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.init.SololevelingModEntities;

/** Exercises actual native damage admission; synthetic tagged source is not a real TaCZ shot. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ManhwaImmersionGameTests {
    @GameTest(template = "empty", batch = "huntersgates_manhwa_immersion", timeoutTicks = 40)
    public static void conventionalDamageIsRejectedOnlyForClassifiedBeasts(GameTestHelper helper) {
        var level = helper.getLevel();
        ResourceKey<DamageType> probeKey = ResourceKey.create(Registries.DAMAGE_TYPE,
                ResourceLocation.fromNamespaceAndPath("huntersgates_test", "conventional_probe"));
        DamageSource conventional = new DamageSource(level.registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(probeKey));
        helper.assertTrue(MagicalBeastImmunity.isConventional(conventional),
                "The test-only datapack damage source is classified");
        Mob goblin = SololevelingModEntities.GOBLIN_CLUB.get().create(level);
        Mob king = SololevelingModEntities.GOBLIN_KING.get().create(level);
        Mob guard = MonsterEntities.GUARD.get().create(level);
        Mob ordinary = EntityType.PIG.create(level);
        Mob escaped = EntityType.ZOMBIE.create(level);
        Mob unmarked = EntityType.ZOMBIE.create(level);
        Mob[] entities = {goblin, king, guard, ordinary, escaped, unmarked};
        try {
            escaped.getPersistentData().putUUID("hs_gate_break_id", UUID.randomUUID());
            for (Mob mob : entities) {
                mob.setNoAi(true);
                helper.assertTrue(mob.isAlive(), "Test entity must be alive");
            }
            for (Mob beast : new Mob[]{goblin, king, guard, escaped}) {
                helper.assertTrue(MagicalBeastImmunity.isMagicalBeast(beast), "Reviewed magical beast is classified");
                float health = beast.getHealth();
                helper.assertTrue(!beast.hurt(conventional, 1), "Conventional damage is rejected before health loss");
                helper.assertTrue(beast.getHealth() == health, "Immune target retains health");
            }
            helper.assertTrue(!MagicalBeastImmunity.isMagicalBeast(ordinary)
                            && !MagicalBeastImmunity.isMagicalBeast(unmarked),
                    "Ordinary animals and unclassified vanilla hostile mobs are not magical by default");
            float health = ordinary.getHealth();
            helper.assertTrue(ordinary.hurt(conventional, 1) && ordinary.getHealth() < health,
                    "Ordinary target receives the same tagged conventional damage");
            DamageSource mage = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE,
                            ResourceLocation.fromNamespaceAndPath("sololeveling", "mage"))));
            helper.assertTrue(!MagicalBeastImmunity.isConventional(mage), "Native mage damage is not a conventional source");
            health = guard.getHealth();
            helper.assertTrue(guard.hurt(mage, 1) && guard.getHealth() < health,
                    "Classified magical beast remains vulnerable to native magical damage");
            helper.succeed();
        } finally {
            for (Mob mob : entities) if (mob != null) mob.discard();
        }
    }
}
