package com.huntersandgates.test;

import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** In-engine checks for collisions, lifecycle cleanup, and persisted identity. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class PowerMechanicsGameTests {
    private static final Vec3 FORWARD = new Vec3(0, 0, 1);

    private PowerMechanicsGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40, batch="class_mechanics_nativeclassandarchivedfamiliessurviveactualsaveanddeathclone")
    public static void nativeClassAndArchivedFamiliesSurviveActualSaveAndDeathClone(GameTestHelper helper) {
        try(var original=TestHunters.awakened(helper);var restored=TestHunters.unawakened(helper);var respawn=TestHunters.unawakened(helper)){
            helper.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(original.player,
                    net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE),"Actual native Mage fixture assignment");
            // Explicit historical-save fixture data, never an acquisition or an
            // earning playthrough in the current native class system.
            var legacy=com.huntersandgates.progression.PowerPortfolio.EMPTY.acquire("spirit_arsenal").acquire("fire");
            legacy=legacy.progress("fire",legacy.families().get("fire").preserveLegacy(
                    com.huntersandgates.policy.PowerMastery.INTERMEDIATE,java.util.Set.of("fire_1")));
            var archived=com.huntersandgates.progression.PowerPortfolioNbt.write(legacy);
            original.player.setData(PowerProfiles.FAMILY,"1:spirit_arsenal");
            original.player.setData(PowerProfiles.PROGRESSION,archived.copy());
            PowerProfiles.ensureAwakening(original.player);
            var saved=original.player.saveWithoutId(new CompoundTag());restored.player.load(saved);
            EventHooks.onPlayerClone(respawn.player,original.player,true);
            for(var fixture:java.util.List.of(original,restored,respawn)){
                var player=fixture.player;
                helper.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(player)
                                .filter(role->role==com.huntersandgates.classes.HunterRole.MAGE).isPresent()
                                &&player.getData(PowerProfiles.FAMILY).equals("1:spirit_arsenal")
                                &&player.getData(PowerProfiles.PROGRESSION).equals(archived),
                        "Actual save/load and death clone retain native Mage ownership and exact historical family data");
                helper.assertTrue(com.huntersandgates.progression.PowerProgression.get(player).isEmpty()
                                &&PowerCombat.canUseAbility(player,"fire_1")&&!PowerCombat.canUseAbility(player,"spirit_arsenal"),
                        "A saved family portfolio cannot grant a Creation job or replace native class skill admission");
            }
            PowerProfiles.ensureAwakening(original.player);
            helper.assertTrue(original.player.getData(PowerProfiles.PROGRESSION).equals(archived)
                            &&com.huntersandgates.classes.HunterClassAccess.role(original.player).orElseThrow()==com.huntersandgates.classes.HunterRole.MAGE,
                    "Reevaluation preserves exact archived progression without rerolling the native class");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch="class_mechanics_nativebonecaststopsatsolidwall")
    public static void nativeBoneCastStopsAtSolidWall(GameTestHelper helper) {
        try (var fixture = hunterInWorld(helper, FixtureClass.SOUL_WARDEN, 3.5, 1.5)) {
            wall(helper, 3, Blocks.STONE.defaultBlockState());
            Zombie target = zombie(helper, 3, 2, 5);
            float before = target.getHealth();
            List<PowerConstructEntity> bones = castConstructs(helper, fixture, "bone_barrage", PowerConstructEntity.BONE, 3);
            advance(bones, 10);
            helper.assertTrue(bones.stream().allMatch(PowerConstructEntity::isRemoved),
                    "All three native-cast projectiles must end at the wall");
            helper.assertTrue(target.getHealth() == before, "A target behind the wall must remain unharmed");
            PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch="class_mechanics_boneprojectilesrespectpartymembersandstillhithostiles")
    public static void boneProjectilesRespectPartyMembersAndStillHitHostiles(GameTestHelper helper) {
        try (var caster = hunterInWorld(helper, FixtureClass.SOUL_WARDEN, 3.5, 1.5);
             var ally = hunterInWorld(helper, FixtureClass.FIGHTER, 3.5, 3.0)) {
            caster.state().party = "Hunters Mechanics Test Party";
            ally.state().party = "Hunters Mechanics Test Party";
            Zombie target = zombie(helper, 3, 2, 5);
            float allyBefore = ally.player.getHealth();
            float targetBefore = target.getHealth();
            List<PowerConstructEntity> bones = castConstructs(helper, caster, "bone_barrage", PowerConstructEntity.BONE, 3);
            advance(bones, 10);
            helper.assertTrue(ally.player.getHealth() == allyBefore,
                    "Projectile collision filtering must preserve native party protection");
            helper.assertTrue(target.getHealth() < targetBefore,
                    "The same projectiles must still damage the hostile beyond the ally");
            PowerCombat.clear(caster.player);
            PowerCombat.clear(ally.player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch="class_mechanics_nativefighterstrikecannotreachinflatedhitboxesbehindthinwalls")
    public static void nativeFighterStrikeCannotReachInflatedHitBoxesBehindThinWalls(GameTestHelper helper) {
        BlockState pane = Blocks.GLASS_PANE.defaultBlockState()
                .setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true);
        wall(helper, 3, pane);
        Zombie target = zombie(helper, 3, 2, 4);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        // Actual body clears the pane; the generous targeting box reaches through it.
        target.setPos(origin.getX() + 3.5, origin.getY() + 2, origin.getZ() + 3.9375);
        float before = target.getHealth();
        String ability = PowerAbilities.byId("super_strength_1").name();
        try (var fixture = hunterInWorld(helper, FixtureClass.FIGHTER, 3.5, 1.5)) {
            HunterAbilityRegistry.cast(fixture.player, ability);
            helper.assertTrue(target.getHealth() == before,
                    "A native Fighter strike must not select an inflated hit box through the original thin wall");
            PowerCombat.clear(fixture.player);
        }
        wall(helper, 3, Blocks.AIR.defaultBlockState());
        // SLR starts cooldown even after noEffect(); a fresh caster keeps this a targeting check.
        try (var fixture = hunterInWorld(helper, FixtureClass.FIGHTER, 3.5, 1.5)) {
            HunterAbilityRegistry.cast(fixture.player, ability);
            helper.assertTrue(target.getHealth() < before,
                    "Removing the wall must let the same learned native ability hit that target");
            PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch="class_mechanics_orbitingspiritbladescannotlaunchbeyondthinwalls")
    public static void orbitingSpiritBladesCannotLaunchBeyondThinWalls(GameTestHelper helper) {
        try (var fixture = hunterInWorld(helper, FixtureClass.CREATION, 3.5, 3.0)) {
            BlockState pane = Blocks.GLASS_PANE.defaultBlockState()
                    .setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true);
            wall(helper, 3, pane);
            Zombie target = zombie(helper, 3, 2, 6);
            float before = target.getHealth();
            List<PowerConstructEntity> swords = castConstructs(helper, fixture, "spirit_arsenal", PowerConstructEntity.SWORD, 3);
            boolean launched = false;
            for (int tick = 0; tick < 70; tick++) {
                advance(swords, 1);
                launched |= swords.stream().anyMatch(PowerConstructEntity::flying);
            }
            helper.assertTrue(launched, "The test must exercise an actual blade launch; last states: "
                    + swords.stream().map(sword -> "age=" + sword.tickCount + ", position=" + sword.position()
                            + ", removed=" + sword.isRemoved()).toList());
            helper.assertTrue(target.getHealth() == before,
                    "An orbit must not move blades through a thin wall before they launch");
            PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch="class_mechanics_chargedbeamfiresonceandstopsatwalls")
    public static void chargedBeamFiresOnceAndStopsAtWalls(GameTestHelper helper) {
        try (var fixture = hunterInWorld(helper, FixtureClass.SOUL_WARDEN, 3.5, 1.5)) {
            Zombie exposed = zombie(helper, 3, 2, 3);
            Zombie covered = zombie(helper, 3, 2, 6);
            wall(helper, 5, Blocks.STONE.defaultBlockState());
            float exposedBefore = exposed.getHealth();
            float coveredBefore = covered.getHealth();
            PowerConstructEntity beam = beam(helper, fixture.player);
            advance(List.of(beam), 23);
            helper.assertTrue(exposed.getHealth() == exposedBefore, "A charging beam must not deal early damage");
            advance(List.of(beam), 1);
            helper.assertTrue(exposed.getHealth() < exposedBefore, "The charged beam must damage an exposed enemy");
            float afterFirstHit = exposed.getHealth();
            // Let the target accept another hit: repeated damage must not be hidden by vanilla i-frames.
            for (int tick = 0; tick < 8; tick++) {
                exposed.invulnerableTime = 0;
                advance(List.of(beam), 1);
            }
            helper.assertTrue(exposed.getHealth() == afterFirstHit, "Visual beam ticks must not apply repeated damage");
            helper.assertTrue(covered.getHealth() == coveredBefore, "The beam must not damage an enemy behind a wall");
            helper.assertTrue(beam.isRemoved(), "The visual beam must clean itself up after firing");
            PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch="class_mechanics_pendingbeamscannotsurvivelogoutdimensionchangeordeath")
    public static void pendingBeamsCannotSurviveLogoutDimensionChangeOrDeath(GameTestHelper helper) {
        for (int lifecycle = 0; lifecycle < 3; lifecycle++) {
            try (var fixture = hunterInWorld(helper, FixtureClass.SOUL_WARDEN, 3.5, 1.5)) {
                Zombie target = zombie(helper, 3, 2, 4);
                float before = target.getHealth();
                PowerConstructEntity beam = beam(helper, fixture.player);
                advance(List.of(beam), 23);
                helper.assertTrue(!beam.isRemoved(), "The beam must still be charging before the lifecycle event");
                switch (lifecycle) {
                    case 0 -> PowerCombat.logout(new PlayerEvent.PlayerLoggedOutEvent(fixture.player));
                    case 1 -> PowerCombat.dimension(new PlayerEvent.PlayerChangedDimensionEvent(
                            fixture.player, Level.OVERWORLD, Level.NETHER));
                    default -> fixture.player.setHealth(0.0F);
                }
                // A new session with the same UUID must never adopt a previous session's cast.
                PowerCombat.castSession(fixture.player);
                advance(List.of(beam), 8);
                helper.assertTrue(beam.isRemoved(), "Lifecycle change must cancel the pending beam: " + lifecycle);
                helper.assertTrue(target.getHealth() == before,
                        "A canceled pending beam must not damage its target: " + lifecycle);
                target.discard();
                PowerCombat.clear(fixture.player);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch="class_mechanics_nativetankguardcannotaccumulateorreleaseretiredkineticenergy")
    public static void nativeTankGuardCannotAccumulateOrReleaseRetiredKineticEnergy(GameTestHelper helper){
        try(var fixture=hunterInWorld(helper,FixtureClass.TANKER,3.5,1.5)){
            var target=zombie(helper,3,2,3);float health=target.getHealth();double mana=HunterMana.current(fixture.player);
            fixture.player.setData(PowerProfiles.FAMILY,"1:kinetic");
            PowerCombat.recordGuard(fixture.player,20);PowerCombat.recordGuard(fixture.player,20);
            helper.assertTrue(PowerCombat.kineticEnergy(fixture.player)==0
                            &&!PowerCombat.releaseKinetic(fixture.player)&&!PowerCombat.releaseKinetic(fixture.player),
                    "Repeated native guard callbacks cannot restore the retired charge or authorize a release");
            com.huntersandgates.integration.NativeHunterAccess.learn(fixture.player,PowerAbilities.byId("kinetic_release").name());
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("kinetic_release").name());
            helper.assertTrue(target.getHealth()==health&&HunterMana.current(fixture.player)==mana
                            &&!net.solocraft.api.AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","kinetic_release")
                            &&PowerCombat.activeConstructs(fixture.player)==0
                            &&com.huntersandgates.platform.PowerRuntime.activeCount(fixture.player)==0,
                    "A stale registered Kinetic skill cannot damage, spend native resources, start cooldown or create effects");
            helper.assertTrue(fixture.player.getData(PowerProfiles.FAMILY).equals("1:kinetic"),"Retired history remains archived");
            PowerCombat.clear(fixture.player);target.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch="class_mechanics_shortcutrequiressupportedcleargroundbeforethewall")
    public static void shortcutRequiresSupportedClearGroundBeforeTheWall(GameTestHelper helper) {
        try (var fixture = hunterInWorld(helper, FixtureClass.SOUL_WARDEN, 3.5, 1.5)) {
            wall(helper, 3, Blocks.STONE.defaultBlockState());
            Vec3 destination = PowerCombat.shortcutDestination(fixture.player);
            helper.assertTrue(destination != null, "There must be safe supported ground in front of the wall; "
                    + (destination == null ? shortcutFailureDetails(fixture.player) : ""));
            double wallZ = helper.absolutePos(new BlockPos(0, 0, 3)).getZ();
            helper.assertTrue(destination.z + fixture.player.getBbWidth() * 0.5 < wallZ,
                    "The destination must fit completely before the wall");
            var box = fixture.player.getBoundingBox().move(destination.subtract(fixture.player.position()));
            helper.assertTrue(helper.getLevel().noCollision(fixture.player, box),
                    "The destination's whole player body must be collision-free");
            for (int x = 0; x < 8; x++) {
                for (int z = 2; z < 8; z++) {
                    helper.setBlock(new BlockPos(x, 1, z), Blocks.AIR);
                }
            }
            helper.assertTrue(PowerCombat.shortcutDestination(fixture.player) == null,
                    "The same blink must be refused when all forward destinations have no supporting ground");
            PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }

    private enum FixtureClass { FIGHTER,TANKER,SOUL_WARDEN,CREATION }

    private static TestHunters hunterInWorld(GameTestHelper helper, FixtureClass role, double x, double z) {
        TestHunters fixture = TestHunters.awakened(helper);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        // GameTest's helper origin is the structure block, one below this template's floor.
        fixture.player.setPos(origin.getX() + x, origin.getY() + 2, origin.getZ() + z);
        fixture.player.setYRot(0.0F);
        fixture.player.setXRot(0.0F);
        fixture.player.setNoGravity(true);
        helper.getLevel().addNewPlayer(fixture.player);
        helper.assertTrue(helper.getLevel().getEntity(fixture.player.getUUID()) == fixture.player,
                "Construct ownership must resolve to a real player registered in the level");
        helper.assertTrue(helper.getLevel().noCollision(fixture.player, fixture.player.getBoundingBox()),
                "World fixture must stand in clear air above the template floor");
        switch(role){
            case SOUL_WARDEN -> fixture.qualifyJob(helper,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
            case CREATION -> fixture.qualifyJob(helper,com.huntersandgates.monarch.MonarchTechniques.CREATION_MANIFESTATION);
            case TANKER -> helper.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(fixture.player,
                    net.solocraft.api.hunter.HunterClassRegistry.byId(net.minecraft.resources.ResourceLocation.parse("sololeveling:tanker")).orElseThrow()),
                    "Native Tank fixture assignment");
            case FIGHTER -> helper.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(fixture.player)
                    .filter(r->r==com.huntersandgates.classes.HunterRole.FIGHTER).isPresent(),"Ordinary native Fighter fixture");
        }
        PowerProfiles.ensureAwakening(fixture.player);
        helper.assertTrue(!fixture.player.hasData(PowerProfiles.FAMILY),"Class/job setup creates no independent family assignment");
        fixture.state().MP = HunterMana.maximum(fixture.player);
        return fixture;
    }

    private static String shortcutFailureDetails(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = PowerCombat.blockedEnd(player.serverLevel(), player, eye, eye.add(FORWARD.scale(6)));
        double distance = Math.min(6, eye.distanceTo(end) - .4);
        Vec3 candidate = player.position().add(FORWARD.scale(distance));
        BlockPos feet = BlockPos.containing(candidate);
        var box = player.getBoundingBox().move(candidate.subtract(player.position())).deflate(.01);
        return "position=" + player.position() + ", look=" + player.getLookAngle() + ", allowed=" + end
                + ", candidate=" + candidate + ", box=" + box
                + ", chunk=" + player.serverLevel().hasChunkAt(feet)
                + ", border=" + player.serverLevel().getWorldBorder().isWithinBounds(box)
                + ", clear=" + player.serverLevel().noCollision(player, box)
                + ", liquid=" + player.serverLevel().containsAnyLiquid(box)
                + ", ground=" + player.serverLevel().getBlockState(feet.below())
                + ", supported=" + player.serverLevel().getBlockState(feet.below())
                        .isFaceSturdy(player.serverLevel(), feet.below(), Direction.UP);
    }

    private static List<PowerConstructEntity> castConstructs(GameTestHelper helper, TestHunters fixture,
                                                             String abilityId, int kind, int expected) {
        HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(abilityId).name());
        List<PowerConstructEntity> constructs = helper.getLevel().getEntitiesOfClass(PowerConstructEntity.class,
                fixture.player.getBoundingBox().inflate(10),
                entity -> entity.ownedBy(fixture.player) && entity.kind() == kind);
        helper.assertTrue(constructs.size() == expected,
                "A learned native ability must create the expected number of constructs: " + abilityId);
        return constructs;
    }

    private static PowerConstructEntity beam(GameTestHelper helper, ServerPlayer player) {
        // Direct physical source fixture: retain original eye origin, damage,
        //24-tick charge and7-tick visual lifetime, with its real canonical job authority.
        // A null current-registry source is deliberately rejected by class admission.
        helper.assertTrue(PowerCombat.canUseAbility(player,"gaster_blaster"),"Actual earned native job owns this direct physics source");
        PowerConstructEntity beam = PowerConstructEntity.create(player,PowerFamily.SANS,"gaster_blaster",PowerConstructEntity.BLASTER,
                player.getEyePosition(), FORWARD, 4.0F, 0);
        helper.assertTrue(helper.getLevel().addFreshEntity(beam), "The charged beam must be added to the level");
        return beam;
    }

    private static Zombie zombie(GameTestHelper helper, int x, int y, int z) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(x, y, z));
        zombie.setNoGravity(true);
        return zombie;
    }

    private static void wall(GameTestHelper helper, int z, BlockState block) {
        for (int x = 0; x < 8; x++) {
            for (int y = 2; y < 5; y++) {
                helper.setBlock(new BlockPos(x, y, z), block);
            }
        }
    }

    private static void advance(List<PowerConstructEntity> constructs, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            for (PowerConstructEntity construct : constructs) {
                if (!construct.isRemoved()) construct.tick();
            }
        }
    }
}
