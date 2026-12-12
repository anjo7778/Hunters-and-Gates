package com.huntersandgates.test;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.classes.HunterRole;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Actual native class, learned-skill, payment and saved-data boundaries. No separate family assignment. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class HunterClassesGameTests {
    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=100)
    public static void nativeNpcStepLookupUsesTheWholeClassAndRejectsRetiredOrCopiedSteps(GameTestHelper helper)throws ReflectiveOperationException{
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society")){helper.succeed();return;}
        try(var fixture=new ManagedFamilyFixture(helper,com.huntersandgates.power.PowerFamily.fromId("fire").orElseThrow())){
            var hunter=fixture.hunter;
            var before=com.huntersandgates.society.NativePowerStorage.state(hunter).orElseThrow();
            for(String id:java.util.List.of("fire_1","ice_1","ice_2","wind_1","earth_1")){
                var step=PowerCatalog.get().abilities().get(id).steps().getFirst();
                helper.assertTrue(id.equals(PowerCombat.abilityForStep(hunter,step)),
                        "Exact canonical Mage steps resolve independently of its first cooldown compatibility key: "+id);
                var copy=new PowerCatalog.Step(step.type(),java.util.Map.copyOf(step.parameters()));
                helper.assertTrue(copy.equals(step)&&copy!=step&&PowerCombat.abilityForStep(hunter,copy)==null,
                        "Equal reconstructed step values cannot impersonate an exact registered operation");
            }
            helper.assertTrue(PowerCombat.abilityForStep(hunter,PowerCatalog.get().abilities().get("bone_barrage").steps().getFirst())==null
                            &&PowerCombat.abilityForStep(hunter,PowerCatalog.get().abilities().get("healing_1").steps().getFirst())==null,
                    "Retired and other-class steps cannot resolve through a Mage's operation helper");
            helper.assertTrue(before.equals(com.huntersandgates.society.NativePowerStorage.state(hunter).orElseThrow())
                            &&fixture.fatigue()==0&&fixture.profile.getClass().getField("combatSkillsUsed").getLong(fixture.profile)==0,
                    "Operation lookup spends no resources and creates no cast history or independent family");
            fixture.nativeClass(HunterRole.FIGHTER);
            helper.assertTrue(PowerCombat.abilityForStep(hunter,PowerCatalog.get().abilities().get("ice_1").steps().getFirst())==null,
                    "The current native class owner immediately revokes a former Mage step");
        }
        helper.succeed();
    }

    /** Controlled eligibility setup; the real guarded native selection still owns assignment and claim. */
    @GameTest(template="empty",batch="hunter_classes_rare",timeoutTicks=100)
    public static void rareClassAdvancementRequiresEarnedNativeJobAndKeepsLegacyData(GameTestHelper helper){
        var server=helper.getLevel().getServer();
        var policy=PowerPolicyServer.policy(server);
        try(var fixture=TestHunters.awakened(helper);var restored=TestHunters.unawakened(helper);var clone=TestHunters.unawakened(helper)){
            var player=fixture.player;
            var claims=net.solocraft.util.VesselClaimSavedData.get(helper.getLevel());
            String identity="huntersgates:iron_body",key="vessel:"+identity;
            var vessel=net.solocraft.api.vessel.VesselRegistry.byId(net.minecraft.resources.ResourceLocation.parse(identity)).orElseThrow();
            var original=new CompoundTag();original.putInt("future_schema",211);original.putString("owner_note","retain");
            player.setData(PowerProfiles.FAMILY,"1:future_family");player.setData(PowerProfiles.PROGRESSION,original.copy());
            try{
                PowerPolicyServer.update(server,PowerPolicyServer.revision(server),policy.withMonarchs(
                        new com.huntersandgates.monarch.MonarchRules(com.huntersandgates.monarch.MonarchRules.Mode.UNIQUE,false,1000)));
                fixture.state().Player=true;fixture.state().Level=100;fixture.state().prevLevel=100;
                fixture.state().jobtimer=net.solocraft.util.JobChangeQuestManager.STATE_SELECTION;
                fixture.state().jobadvpoint=net.solocraft.util.JobChangeQuestManager.requiredPoints(player)-1;
                helper.assertTrue(!com.huntersandgates.monarch.MonarchVessels.ready(player,identity)
                                &&!PowerCombat.canUseAbility(player,com.huntersandgates.monarch.MonarchTechniques.IRON_MANIFESTATION),
                        "Class and level alone cannot replace the real native trial points or authorize a rare technique");
                fixture.state().jobadvpoint=net.solocraft.util.JobChangeQuestManager.requiredPoints(player);
                helper.assertTrue(!net.solocraft.api.vessel.VesselRegistry.assign(player,vessel),"Direct assignment cannot bypass guarded Job Change");
                helper.assertTrue(com.huntersandgates.monarch.MonarchVessels.ready(player,identity),
                        "Prepared native class, System, level and actual selection eligibility need no retired family draw");
                net.solocraft.util.JobChangeQuestManager.selectVessel(player,"monarch",identity);
                helper.assertTrue(net.solocraft.api.vessel.VesselRegistry.of(player).orElse(null)==vessel
                                &&com.huntersandgates.monarch.MonarchNativeAccess.holdsClaim(server,player.getUUID(),key)
                                &&net.solocraft.util.JobChangeQuestManager.isFinished(player),
                        "Original native selection commits the registered job, its real claim and the original quest finish");
                PowerProfiles.ensureAwakening(player);
                helper.assertTrue(PowerCombat.canUseAbility(player,com.huntersandgates.monarch.MonarchTechniques.IRON_MANIFESTATION)
                                &&!PowerCombat.canUseAbility(player,com.huntersandgates.monarch.MonarchTechniques.VOID_MANIFESTATION)
                                &&!PowerCombat.canUseAbility(player,"bone_barrage"),
                        "Only the earned class advancement is usable; another job and retired superhero skills stay denied");
                helper.assertTrue(original.equals(player.getData(PowerProfiles.PROGRESSION))
                                &&"1:future_family".equals(player.getData(PowerProfiles.FAMILY)),
                        "Advanced class reconciliation preserves unknown original family and progression bytes");
                var inconsistent=com.huntersandgates.progression.PowerPortfolio.EMPTY.acquire("super_strength")
                        .progress("super_strength",com.huntersandgates.progression.FamilyProgress.BEGINNER.preserveLegacy(
                                com.huntersandgates.policy.PowerMastery.TRANSCENDENT,java.util.Set.of()));
                player.setData(PowerProfiles.PROGRESSION,com.huntersandgates.progression.PowerPortfolioNbt.write(inconsistent));
                player.removeData(PowerProfiles.CLASS_ADVANCEMENTS);
                helper.assertTrue(com.huntersandgates.progression.PowerProgression.earned(player,"super_strength")
                                ==com.huntersandgates.policy.PowerMastery.MASTER,
                        "A mismatched legacy family/progression projection cannot import unverified higher-stage history");
                player.setData(PowerProfiles.PROGRESSION,original.copy());
                var advanced=player.getData(PowerProfiles.CLASS_ADVANCEMENTS).copy();
                restored.player.load(player.saveWithoutId(new CompoundTag()));clone.player.restoreFrom(player,false);
                helper.assertTrue(advanced.equals(restored.player.getData(PowerProfiles.CLASS_ADVANCEMENTS))
                                &&advanced.equals(clone.player.getData(PowerProfiles.CLASS_ADVANCEMENTS)),
                        "Advanced class research survives actual save/load and native death clone");
                claims.release(player.getUUID());
                helper.assertTrue(!PowerCombat.canUseAbility(player,com.huntersandgates.monarch.MonarchTechniques.IRON_MANIFESTATION),
                        "A stored job without its authoritative native claim cannot authorize a cast");
                player.setData(PowerProfiles.CLASS_ADVANCEMENTS,original.copy());
                claims.tryClaim(key,player.getUUID(),1);
                helper.assertTrue(com.huntersandgates.progression.PowerProgression.get(player).isEmpty()
                                &&original.equals(player.getData(PowerProfiles.CLASS_ADVANCEMENTS)),
                        "An unknown advanced checkpoint is retained and quarantined rather than replaced");
            }finally{claims.release(player.getUUID());}
        }finally{PowerPolicyServer.update(server,PowerPolicyServer.revision(server),policy);}
        helper.succeed();
    }
    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=80)
    public static void nativeClassKitsDoNotAssignAnIndependentPowerFamily(GameTestHelper helper){
        for(var role:HunterRole.values())try(var fixture=TestHunters.unawakened(helper)){
            var player=fixture.player;
            var nativeClass=HunterClassRegistry.byId(net.minecraft.resources.ResourceLocation.parse(role.nativeId())).orElseThrow();
            helper.assertTrue(HunterClassRegistry.assign(player,nativeClass),"Native class assignment is fixture setup");
            double mana=NativeHunterAccess.mana(player),xp=fixture.state().Xp,level=fixture.state().Level;
            String rank=NativeHunterAccess.rank(player);
            PowerProfiles.ensureAwakening(player);
            Set<String> names=HunterClassAccess.skills(player).stream().map(PowerCatalog.Ability::name).collect(Collectors.toSet());
            helper.assertTrue(HunterClassAccess.role(player).orElseThrow()==role,"Exact native registry id determines the role");
            helper.assertTrue(NativeHunterAccess.learned(player).containsAll(names),"Every class technique is learned through SLR");
            for(var ability:HunterClassAccess.skills(player))
                helper.assertTrue(HunterAbilityRegistry.byName(ability.name()).orElseThrow().owningClass().toString().equals(role.nativeId()),
                        "The native registry itself owns the class skill");
            helper.assertTrue(HunterAbilityRegistry.forClass(nativeClass.id()).stream()
                            .filter(a->a.id().getNamespace().equals(HuntersGates.ID))
                            .allMatch(a->role.permits(a.id().getPath())
                                    ||com.huntersandgates.classes.HunterAdvancements.isAdvancementSkill(a.id().getPath())
                                    ||com.huntersandgates.equipment.SkillRunestoneContent.find(a.id().getPath())
                                        .filter(d->com.huntersandgates.equipment.SkillRunestoneContent.requiredRole(d.family())
                                                .map(role::equals).orElse(true)).isPresent()),
                    "Native class menus offer class skills, guarded later job techniques and legitimate shared utilities");
            for(var ability:PowerCatalog.get().abilities().values())
                helper.assertTrue(PowerCombat.canUseAbility(player,ability.id())==role.permits(ability.id()),
                        "Class admission must match the curated kit: "+role+" / "+ability.id());
            helper.assertTrue(!player.hasData(PowerProfiles.FAMILY)&&!player.hasData(PowerProfiles.PROGRESSION),
                    "Class reconciliation creates no independent family or mastery progression");
            helper.assertTrue(NativeHunterAccess.hunterClass(player).equals(nativeClass.id())&&NativeHunterAccess.rank(player).equals(rank)
                            &&NativeHunterAccess.mana(player)==mana&&fixture.state().Xp==xp&&fixture.state().Level==level,
                    "Reconciliation preserves native class, rank, XP, level and mana");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=80)
    public static void retiredSkillsAreArchivedBeforeNativeSlotsAreCleared(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            var old=PowerCatalog.get().abilities().get("bone_barrage");
            player.setData(PowerProfiles.FAMILY,"1:sans");
            var previous=new CompoundTag();previous.putInt("future_schema",99);
            player.setData(PowerProfiles.PROGRESSION,previous.copy());
            helper.assertTrue(NativeHunterAccess.learn(player,old.name())&&NativeHunterAccess.equip(player,old.name(),1),"Real old learned skill and slot are migration setup");
            double mana=NativeHunterAccess.mana(player);
            PowerProfiles.ensureAwakening(player);
            var archive=player.getData(PowerProfiles.CLASS_SKILL_ARCHIVE).getCompound("skills").getCompound(old.name());
            helper.assertTrue(archive.getBoolean("learned")&&archive.getList("slots",Tag.TAG_INT).getInt(0)==1,
                    "The original learned state and exact native slot were archived first");
            helper.assertTrue("1:sans".equals(player.getData(PowerProfiles.FAMILY))&&previous.equals(player.getData(PowerProfiles.PROGRESSION)),
                    "Retired family and unknown progression bytes remain preserved");
            helper.assertTrue(!NativeHunterAccess.hasLearned(player,old.name())&&!old.name().equals(NativeHunterAccess.equipped(player,1)),
                    "The retired skill is no longer learned or equipped");
            HunterAbilityRegistry.cast(player,old.name());
            helper.assertTrue(!PowerEngine.execute(player,old)&&!PowerCombat.canUseAbility(player,old.id())
                            &&NativeHunterAccess.mana(player)==mana&&!AbilityCooldowns.isOnCooldown(player,HuntersGates.ID,old.id()),
                    "Both native registry and direct execution reject retired casting without charging or starting a cooldown");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=80)
    public static void classChangesRevokeOldSkillsWithoutDrawingPowers(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            PowerProfiles.ensureAwakening(player);
            var fighter=PowerCatalog.get().abilities().get("super_strength_1");
            helper.assertTrue(NativeHunterAccess.hasLearned(player,fighter.name()),"Fighter learns its class skill");
            fixture.state().MP=HunterMana.maximum(player);
            var source=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates","super_strength_2");
            var buff=PowerCatalog.get().abilities().get("super_strength_2");
            double mana=HunterMana.current(player);int cost=com.huntersandgates.power.NativeCastCommits.previewPlayerMana(player,buff);
            HunterAbilityRegistry.cast(player,buff.name());
            helper.assertTrue(player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).getModifier(source)!=null
                            &&player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).getModifier(source)!=null
                            &&HunterMana.current(player)==mana-cost
                            &&net.solocraft.api.AbilityCooldowns.isOnCooldown(player,"huntersgates",buff.id()),
                    "The old Fighter owns a genuinely paid live source before the native class change");
            helper.assertTrue(HunterClassRegistry.assign(player,HunterClassRegistry.COMBAT_MAGE),"Actual native class change is fixture setup");
            PowerProfiles.ensureAwakening(player);
            helper.assertTrue(player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).getModifier(source)==null
                            &&player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).getModifier(source)==null,
                    "Reconciliation immediately removes both modifiers of the now-invalid paid Fighter source");
            helper.assertTrue(!PowerCombat.canUseAbility(player,fighter.id())&&!NativeHunterAccess.hasLearned(player,fighter.name()),
                    "A stale skill and old class cannot authorize a cast");
            helper.assertTrue(PowerCombat.canUseAbility(player,"fire_1")&&NativeHunterAccess.hasLearned(player,PowerCatalog.get().abilities().get("fire_1").name()),
                    "Mage receives its own class kit");
            helper.assertTrue(PowerPolicyServer.acquireInitial(player.server,PowerHolder.player(player.getUUID())).isEmpty()
                            &&PowerPolicyServer.tryAcquireAdditional(player.server,PowerHolder.player(player.getUUID()),"sans").isPresent(),
                    "Old policy APIs cannot grant an independent superhero family");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=80)
    public static void healerSkillPaysNativeManaOnceAndKeepsItsCooldown(GameTestHelper helper){
        try(var fixture=TestHunters.unawakened(helper)){
            var player=fixture.player;
            helper.assertTrue(HunterClassRegistry.assign(player,HunterClassRegistry.SUPPORT_MAGE),"Native healer class fixture");
            player.setData(PowerProfiles.FAMILY,"1:healing");
            var legacy=com.huntersandgates.progression.PowerPortfolioNbt.write(
                    com.huntersandgates.progression.PowerPortfolio.EMPTY.acquire("healing").progress("healing",
                            com.huntersandgates.progression.FamilyProgress.BEGINNER.preserveLegacy(
                                    com.huntersandgates.policy.PowerMastery.MASTER,java.util.Set.of())));
            player.setData(PowerProfiles.PROGRESSION,legacy.copy());
            PowerProfiles.ensureAwakening(player);
            player.setHealth(Math.max(1,player.getMaxHealth()/2));
            fixture.state().MP=HunterMana.maximum(player);
            var ability=PowerCatalog.get().abilities().get("healing_1");
            int cost=com.huntersandgates.power.NativeCastCommits.previewPlayerMana(player,ability);
            double before=NativeHunterAccess.mana(player);float health=player.getHealth();
            helper.assertTrue(cost>0&&before>=cost,"The real survival healer can afford a nonzero native payment");
            HunterAbilityRegistry.cast(player,ability.name());
            helper.assertTrue(player.getHealth()>health&&Math.abs(NativeHunterAccess.mana(player)-(before-cost))<.0001,
                    "Useful class healing consumes the exact native mana quote once");
            double paid=NativeHunterAccess.mana(player);
            helper.assertTrue(AbilityCooldowns.isOnCooldown(player,HuntersGates.ID,ability.id()),"Native cooldown is committed");
            HunterAbilityRegistry.cast(player,ability.name());
            helper.assertTrue(NativeHunterAccess.mana(player)==paid,"An immediate repeat cannot debit mana again");
            helper.assertTrue(legacy.equals(player.getData(PowerProfiles.PROGRESSION))
                            &&"1:healing".equals(player.getData(PowerProfiles.FAMILY))
                            &&com.huntersandgates.progression.PowerProgression.get(player).isEmpty(),
                    "Useful ordinary class casts keep old family mastery archived instead of resuming a second progression layer");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=80)
    public static void retiredSkillArchiveSurvivesActualSaveAndDeathClone(GameTestHelper helper){
        try(var original=TestHunters.awakened(helper);var restored=TestHunters.unawakened(helper);var clone=TestHunters.unawakened(helper)){
            var ability=PowerCatalog.get().abilities().get("bone_barrage");
            original.player.setData(PowerProfiles.FAMILY,"1:future_family");
            var legacy=new CompoundTag();legacy.putInt("future_schema",101);
            var futureSlots=new net.minecraft.nbt.ListTag();futureSlots.add(net.minecraft.nbt.IntTag.valueOf(2));futureSlots.add(net.minecraft.nbt.IntTag.valueOf(7));
            legacy.put("future_slots",futureSlots);
            original.player.setData(PowerProfiles.PROGRESSION,legacy.copy());
            NativeHunterAccess.learn(original.player,ability.name());
            NativeHunterAccess.equip(original.player,ability.name(),2);
            PowerProfiles.ensureAwakening(original.player);
            var archive=original.player.getData(PowerProfiles.CLASS_SKILL_ARCHIVE).copy();
            helper.assertTrue(!archive.getCompound("skills").isEmpty(),"Real retired skills were archived");
            restored.player.load(original.player.saveWithoutId(new CompoundTag()));
            clone.player.restoreFrom(original.player,false);
            for(var entry:java.util.Map.of("saved reload",restored.player,"native death clone",clone.player).entrySet()){
                var player=entry.getValue();
                helper.assertTrue(archive.equals(player.getData(PowerProfiles.CLASS_SKILL_ARCHIVE)),
                        entry.getKey()+" preserves the exact retired-skill archive; actual="+player.getData(PowerProfiles.CLASS_SKILL_ARCHIVE));
                helper.assertTrue(legacy.equals(player.getData(PowerProfiles.PROGRESSION)),
                        entry.getKey()+" preserves unknown legacy progression; actual="+player.getData(PowerProfiles.PROGRESSION));
                helper.assertTrue("1:future_family".equals(player.getData(PowerProfiles.FAMILY)),
                        entry.getKey()+" preserves the unknown legacy family; actual="+player.getData(PowerProfiles.FAMILY));
                helper.assertTrue(!PowerCombat.canUseAbility(player,ability.id()),"Restoring archived data cannot reactivate a retired skill");
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=80)
    public static void unreadableMigrationArchiveNeverErasesOriginalNativeSkills(GameTestHelper helper){
        for(boolean futureSchema:new boolean[]{true,false})try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;var ability=PowerCatalog.get().abilities().get("bone_barrage");
            NativeHunterAccess.learn(player,ability.name());NativeHunterAccess.equip(player,ability.name(),3);
            var archive=new CompoundTag();archive.putInt("schema",futureSchema?2:1);
            if(!futureSchema){var entries=new CompoundTag();entries.put(ability.name(),new CompoundTag());archive.put("skills",entries);}
            player.setData(PowerProfiles.CLASS_SKILL_ARCHIVE,archive.copy());
            PowerProfiles.ensureAwakening(player);
            helper.assertTrue(archive.equals(player.getData(PowerProfiles.CLASS_SKILL_ARCHIVE))
                            &&NativeHunterAccess.hasLearned(player,ability.name())&&ability.name().equals(NativeHunterAccess.equipped(player,3)),
                    "Unknown or incomplete archives are preserved without deleting the original skill/slot");
            helper.assertTrue(!PowerCombat.canUseAbility(player,ability.id())&&!PowerEngine.execute(player,ability),
                    "Preserving unreadable migration data still cannot authorize a retired power");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=100)
    public static void managedNpcKitsFollowNativeClassRatherThanArchivedFamily(GameTestHelper helper){
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society")){helper.succeed();return;}
        var data=com.nexshey.huntersociety.data.HunterSocietySavedData.get(helper.getLevel().getServer().overworld());
        for(var role:HunterRole.values()){
            String name=switch(role){case FIGHTER->"Fighter";case TANKER->"Tanker";case MAGE->"Mage";
                case ASSASSIN->"Assassin";case RANGER->"Ranger";case HEALER->"Healer";};
            var profile=new com.nexshey.huntersociety.data.SocietyHunterProfile(java.util.UUID.randomUUID(),null,"HG disposable class hunter","E",name);
            profile.status=com.nexshey.huntersociety.data.HunterLifeStatus.ACTIVE;
            profile.awakeningPower=100;profile.powerCeiling=200;profile.power=100;profile.potential=50;profile.level=41;
            var carrier=(com.huntersandgates.society.NativeGrowthCarrier)(Object)profile;
            carrier.hg$setGrowth(com.huntersandgates.society.NativeGrowthState.enroll(profile.hunterId,
                    com.huntersandgates.society.NpcGrowthProfile.HumanRank.E,100,200,50,0,0,0,0));
            // Deliberate old-save fixture. The unrelated archived family must never grant abilities.
            var legacy=new com.huntersandgates.society.NativePowerState(profile.hunterId,"sans",0,java.util.Map.of());
            carrier.hg$setPowers(legacy);data.putHunterProfile(profile);
            var holder=PowerHolder.nativeHunter(profile.hunterId);
            var oldClaims=PowerPolicyServer.ownedFamilies(helper.getLevel().getServer(),holder);
            var hunter=(net.solocraft.entity.HunterEntity)net.solocraft.init.SololevelingModEntities.HUNTER.get().create(helper.getLevel());
            helper.assertTrue(hunter!=null,"Actual native hunter type exists");
            try{
                var pos=helper.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
                hunter.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);hunter.setNoGravity(true);
                hunter.getPersistentData().putBoolean(com.nexshey.huntersociety.presence.HunterPresenceManager.TAG_MANAGED,true);
                hunter.getPersistentData().putString(com.nexshey.huntersociety.presence.HunterPresenceManager.TAG_PROFILE_ID,profile.hunterId.toString());
                com.nexshey.huntersociety.combat.HunterCombatAIManager.applyProfile(hunter,profile);
                hunter.getEntityData().set(net.solocraft.entity.HunterEntity.DATA_Rank,"E");
                hunter.getEntityData().set(net.solocraft.entity.HunterEntity.DATA_HunterClass,name);
                profile.presenceEntityId=hunter.getUUID();helper.getLevel().addFreshEntity(hunter);
                com.huntersandgates.society.NativePowerStorage.ensure(hunter);
                com.huntersandgates.society.NativePowerStorage.ensure(hunter);
                com.huntersandgates.society.NativePowerStorage.observeExistingHoldings(helper.getLevel().getServer());
                helper.assertTrue(oldClaims.equals(PowerPolicyServer.ownedFamilies(helper.getLevel().getServer(),holder)),
                        "Repeated native class reconciliation and bootstrap cannot create independent family ownership claims");
                helper.assertTrue(HunterClassAccess.role(hunter).orElseThrow()==role,"Trusted native NPC profile owns the class");
                for(var ability:PowerCatalog.get().abilities().values())
                    helper.assertTrue(PowerCombat.canUseAbility(hunter,ability.id())==role.permits(ability.id()),
                            "Managed NPC admission uses its class, not the old saved family: "+role+" / "+ability.id());
                helper.assertTrue("sans".equals(carrier.hg$getPowers().familyId())&&profile.hunterClass.equals(name),
                        "Class reconciliation preserves archived family data and the actual native class");
            }finally{
                PowerCombat.clear(hunter);hunter.discard();
                var current=data.getHunterProfile(profile.hunterId);if(current!=null)data.allHunterProfiles().remove(current);data.setDirty();
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="hunter_classes",timeoutTicks=100)
    public static void runeTechniquesRespectClassAndPreserveEarnedSkillsAndItems(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            var rune=com.huntersandgates.equipment.SkillRunestoneContent.find("technique_field_medic_c").orElseThrow();
            var stack=new net.minecraft.world.item.ItemStack(com.huntersandgates.equipment.SkillRunestoneContent.item(rune));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stack.copy());
            helper.assertTrue(!com.huntersandgates.equipment.SkillRunestoneContent.learn(player,net.minecraft.world.InteractionHand.MAIN_HAND,rune)
                            &&net.minecraft.world.item.ItemStack.matches(stack,player.getMainHandItem()),
                    "A wrong-class attempt never consumes the actual rune item");
            // Deliberately restore an already earned old-save skill; it is not a new grant by reconciliation.
            NativeHunterAccess.learn(player,rune.name());NativeHunterAccess.equip(player,rune.name(),4);
            PowerProfiles.ensureAwakening(player);
            helper.assertTrue(NativeHunterAccess.hasLearned(player,rune.name())&&!rune.name().equals(NativeHunterAccess.equipped(player,4))
                            &&!com.huntersandgates.equipment.SkillRunestoneContent.mayEquip(player,rune),
                    "Class migration retains an earned rune skill but clears unusable off-class slots");
            fixture.state().MP=HunterMana.maximum(player);double mana=NativeHunterAccess.mana(player);
            HunterAbilityRegistry.cast(player,rune.name());
            helper.assertTrue(NativeHunterAccess.mana(player)==mana&&!AbilityCooldowns.isOnCooldown(player,HuntersGates.ID,rune.id()),
                    "A stale learned rune cannot bypass its class or debit native mana");
            helper.assertTrue(HunterClassRegistry.assign(player,HunterClassRegistry.SUPPORT_MAGE),"Actual native healer class fixture");
            PowerProfiles.ensureAwakening(player);
            helper.assertTrue(com.huntersandgates.equipment.SkillRunestoneContent.mayEquip(player,rune)
                            &&NativeHunterAccess.equip(player,rune.name(),4)
                            &&net.minecraft.world.item.ItemStack.matches(stack,player.getMainHandItem()),
                    "Returning to the correct class restores access to the earned skill without consuming another item");
        }
        helper.succeed();
    }
}
