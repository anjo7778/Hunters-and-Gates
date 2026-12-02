package com.huntersandgates.families.soul_manipulation.gametest;

import com.huntersandgates.families.soul_manipulation.SoulLinks;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SoulGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("soul_manipulation").orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow();var old=portfolio.families().get("soul_manipulation");
        helper.assertTrue(PowerProgression.updatePlayer(fixture.player,portfolio.revision(),
                portfolio.progress("soul_manipulation",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()))),"Explicit independent stage fixture");
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);return fixture;
    }
    private static SoulLinks cast(GameTestHelper helper,FamilyTestFixture fixture) {
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("soul_manipulation_soul_pin").name());
        var fields=helper.getLevel().getEntitiesOfClass(SoulLinks.class,fixture.player.getBoundingBox().inflate(24),field->field.ownedBy(fixture.player));
        helper.assertTrue(fields.size()==1,"Actual native paid cast owns one soul link");return fields.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void aNormallySpawnedNativeCasterKeepsItsRealImagesReadableAcrossNativeTicks(GameTestHelper helper) {
        var reader=prepare(helper);
        var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("sololeveling:hunter"));
        var caster=(net.solocraft.entity.HunterEntity)type.create(helper.getLevel());
        caster.setPos(reader.player.position().add(0,0,12));caster.setNoGravity(true);caster.setNoAi(false);
        caster.finalizeSpawn(helper.getLevel(),helper.getLevel().getCurrentDifficultyAt(caster.blockPosition()),net.minecraft.world.entity.MobSpawnType.COMMAND,null);
        caster.getPersistentData().putString("huntersgates_family_v1","illusions");com.huntersandgates.platform.NpcPowerProfiles.ensure(caster);
        helper.assertTrue(helper.getLevel().addFreshEntity(caster),"The separate source follows actual native spawn finalization and world admission");
        var images=new java.util.ArrayList<com.huntersandgates.entity.PowerDecoyEntity>();
        helper.runAfterDelay(3,()->{
            try {
                var capability=caster.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
                helper.assertTrue(caster.isAlive()&&!caster.isNoAi()&&(capability==null||capability.isEmpty())
                                &&com.huntersandgates.platform.PowerEngine.castNpc(caster,com.huntersandgates.platform.PowerCatalog.get().abilities().get("illusions_1")),
                        "An ordinarily initialized Beginner native source casts without manufactured player mana or disabled AI");
                images.addAll(helper.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerDecoyEntity.class,caster.getBoundingBox().inflate(8),image->image.ownerId().equals(caster.getUUID())));
                helper.assertTrue(images.size()==3,"The eligible native source actually admits three images");
                int slot=0;for(var image:images)image.teleportTo(reader.player.getX()+slot++*.5,reader.player.getY(),reader.player.getZ()+2.5);
                HunterAbilityRegistry.cast(reader.player,PowerAbilities.byId("soul_manipulation_soul_reading").name());
            } catch(RuntimeException|Error failure) { images.forEach(net.minecraft.world.entity.Entity::discard);PowerCombat.clear(caster);caster.discard();reader.close();throw failure; }
        });
        helper.runAfterDelay(7,()->{
            try {
                var fields=helper.getLevel().getEntitiesOfClass(SoulLinks.class,reader.player.getBoundingBox().inflate(24),field->field.ownedBy(reader.player));
                helper.assertTrue(caster.isAlive()&&fields.size()==1&&fields.getFirst().hollow(0)
                                &&images.stream().allMatch(net.minecraft.world.entity.Entity::isAlive),
                        "The real native caster and its observed hollow bodies survive ordinary native ticks: caster="+caster
                                +" subjects="+fields.stream().map(field->String.valueOf(field.subject(0))).toList()+" images="+images.stream().map(image->image.isAlive()+" "+image.position()).toList());
            } finally { images.forEach(net.minecraft.world.entity.Entity::discard);PowerCombat.clear(caster);caster.discard();reader.close(); }
            helper.succeed();
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void aRealCrowdCannotExpandConstellationOrKeepMovementLockedAfterExpiry(GameTestHelper helper) {
        var fixture=prepare(helper);var crowd=new java.util.ArrayList<LivingEntity>();
        for(int i=0;i<64;i++) {
            double angle=i*Math.PI/32,radius=6+i%4;
            var target=helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK,net.minecraft.core.BlockPos.ZERO);
            target.setNoGravity(true);target.setTarget(fixture.player);
            target.teleportTo(fixture.player.getX()+Math.sin(angle)*radius,fixture.player.getY(),fixture.player.getZ()+Math.cos(angle)*radius);
            crowd.add(target);
        }
        var identities=crowd.stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        String id="soul_manipulation_soul_constellation";double mana=HunterMana.current(fixture.player);
        int cost=HunterMana.cost(fixture.player,PowerAbilities.byId(id).cost());
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
        var fields=helper.getLevel().getEntitiesOfClass(SoulLinks.class,fixture.player.getBoundingBox().inflate(24),link->link.ownedBy(fixture.player));
        helper.assertTrue(fields.size()==1&&HunterMana.current(fixture.player)==mana-cost&&PowerCombat.activeConstructs(fixture.player)==1,
                "One real paid native Constellation admits one shared-accounted controller for a 64-body encounter");
        var field=fields.getFirst();
        helper.runAfterDelay(14,()->helper.assertTrue(field.confirmedPins()==3
                        &&crowd.stream().filter(target->PowerOperations.controlled(target,"soul_lock")).count()==3
                        &&PowerCombat.activeConstructs(fixture.player)==1,
                "A real crowd retains exactly three identity subjects and cannot multiply pin slots or controllers"));
        helper.runAfterDelay(60,()->{
            try {
                helper.assertTrue(field.isRemoved()&&PowerCombat.activeConstructs(fixture.player)==0&&crowd.stream().allMatch(target->target.isAlive()
                                &&identities.contains(target.getUUID())&&!PowerOperations.controlled(target,"soul_lock")
                                &&target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue()>0),
                        "Native source expiry restores all 64 bodies' movement without replacing identities or recapturing new subjects");
            } finally { crowd.forEach(net.minecraft.world.entity.Entity::discard);fixture.close(); }
            helper.succeed();
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void aPaidReadingRecognizesAnImageWithoutInventingAPinnableSoulOrOwnerIdentity(GameTestHelper helper) {
        var reader=prepare(helper);var owner=FamilyTestFixture.awakened(helper);
        owner.player.setPos(reader.player.position().add(0,0,8));owner.player.setNoGravity(true);
        helper.getLevel().addNewPlayer(owner.player);for(int i=0;i<61;i++)owner.player.tick();
        PowerProfiles.assignForTest(owner.player,PowerFamily.fromId("illusions").orElseThrow());
        owner.state().MP=HunterMana.maximum(owner.player);double ownerMana=HunterMana.current(owner.player);
        HunterAbilityRegistry.cast(owner.player,PowerAbilities.byId("illusions_1").name());
        var images=helper.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerDecoyEntity.class,
                owner.player.getBoundingBox().inflate(8),image->image.ownerId().equals(owner.player.getUUID()));
        helper.assertTrue(images.size()==3&&HunterMana.current(owner.player)<ownerMana,"A separate actual player pays for the three native image bodies");
        owner.player.teleportTo(reader.player.getX(),reader.player.getY(),reader.player.getZ()+40);
        double mana=HunterMana.current(reader.player);
        HunterAbilityRegistry.cast(reader.player,PowerAbilities.byId("soul_manipulation_soul_reading").name());
        var fields=helper.getLevel().getEntitiesOfClass(SoulLinks.class,reader.player.getBoundingBox().inflate(24),field->field.ownedBy(reader.player));
        helper.assertTrue(fields.size()==1&&HunterMana.current(reader.player)<mana,"Soul Reading pays native mana to observe an actual image");
        var reading=fields.getFirst();var observed=reading.subject(0).getUUID();
        helper.assertTrue(reading.hollow(0)&&images.stream().anyMatch(image->image.getUUID().equals(observed))
                        &&!observed.equals(owner.player.getUUID()),"The hollow cue names only the visible image entity, never its distant owner");
        mana=HunterMana.current(reader.player);
        HunterAbilityRegistry.cast(reader.player,PowerAbilities.byId("soul_manipulation_soul_pin").name());
        helper.assertTrue(HunterMana.current(reader.player)==mana&&!net.solocraft.api.AbilityCooldowns.isOnCooldown(reader.player,"huntersgates","soul_manipulation_soul_pin"),
                "An image-only encounter admits no soul pin, native payment or cooldown");
        helper.runAfterDelay(12,()->{
            try {
                helper.assertTrue(reading.hollow(0)&&reading.confirmedPins()==0&&images.stream().allMatch(image->image.isAlive()
                                &&image.getHealth()==1&&!PowerOperations.controlled(image,"soul_lock"))
                                &&PowerProgression.get(reader.player).orElseThrow().families().get("soul_manipulation").evidence().isEmpty(),
                        "Reading leaves fragile images intact and invents no control, useful outcome or independent soul");
            } finally { images.forEach(net.minecraft.world.entity.Entity::discard);owner.close();reader.close(); }
            helper.succeed();
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void escapingPreparationConsumesTheAttemptAndPreservesIdentity(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);var identity=enemy.getUUID();
        double mana=HunterMana.current(fixture.player);var links=cast(helper,fixture);
        enemy.teleportTo(enemy.getX()+4,enemy.getY(),enemy.getZ());
        helper.runAfterDelay(14,()->{
            try {
                helper.assertTrue(links.isRemoved()&&links.confirmedPins()==0&&!PowerOperations.controlled(enemy,"soul_lock")
                        &&enemy.getUUID().equals(identity)&&HunterMana.current(fixture.player)<mana,
                        "A real escape breaks preparation, returns no native payment and creates no identity copy");
            } finally { enemy.discard();fixture.close(); }
            helper.succeed();
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void onePinExpiresWithoutRecaptureOrPermanentMovementLoss(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);var links=cast(helper,fixture);
        helper.runAfterDelay(14,()->helper.assertTrue(PowerOperations.controlled(enemy,"soul_lock"),"Real prepared pin restricts native movement briefly"));
        helper.runAfterDelay(60,()->{
            try {
                helper.assertTrue(links.isRemoved()&&links.confirmedPins()==1&&!PowerOperations.controlled(enemy,"soul_lock")
                        &&enemy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue()>0,
                        "Source-owned expiry restores movement once and cannot recapture the same identity");
            } finally { enemy.discard();fixture.close(); }
            helper.succeed();
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void retiringSoulLinkPreservesALaterAdmittedControl(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);var links=cast(helper,fixture);
        helper.runAfterDelay(14,()->{
            try {
                PowerOperations.applyControl(fixture.player,enemy,"root",60);
                helper.assertTrue(PowerOperations.controlled(enemy,"root"),"A separate native source was actually admitted");
                links.discard();
                helper.assertTrue(PowerOperations.controlled(enemy,"root"),"Retiring the exact soul lease preserves another control");
            } finally { enemy.discard();fixture.close(); }
            helper.succeed();
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void occlusionEndsAnActualTraceWithoutRevealingAHiddenPosition(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);var identity=enemy.getUUID();
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("soul_manipulation_echo_trace").name());
        var fields=helper.getLevel().getEntitiesOfClass(SoulLinks.class,fixture.player.getBoundingBox().inflate(24),field->field.ownedBy(fixture.player));
        helper.assertTrue(fields.size()==1,"Paid Echo Trace admits exactly one finite observed identity");
        var links=fields.getFirst();
        helper.runAfterDelay(12,()->{
            var observed=links.point(0,1);
            for(int y=2;y<=5;y++)helper.setBlock(new net.minecraft.core.BlockPos(8,y,11),net.minecraft.world.level.block.Blocks.STONE);
            helper.runAfterDelay(4,()->{
                try {
                    helper.assertTrue(links.isRemoved()&&links.confirmedPins()==0&&links.point(0,1).distanceToSqr(observed)<.01
                                    &&enemy.isAlive()&&enemy.getUUID().equals(identity),
                            "Real occlusion retires the observation without remote updates, control, identity edits or fabricated mastery");
                } finally { enemy.discard();fixture.close(); }
                helper.succeed();
            });
        });
    }
}
