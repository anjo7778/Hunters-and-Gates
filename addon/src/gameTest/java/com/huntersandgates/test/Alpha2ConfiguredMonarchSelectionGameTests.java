package com.huntersandgates.test;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.SansQualification;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchVessels;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.release.Alpha1Profile;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;
import com.huntersandgates.power.NativeCastCommits;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.vessel.Vessel;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;
import net.solocraft.util.VesselManager;
import net.solocraft.util.VesselProgressionManager;

/** Actual configured Alpha 2 original-selector components. Native class,
 * System, level and pending-quest starts are explicitly supplied fixtures;
 * no trial victory, earned campaign or later Authority is claimed. */
@GameTestHolder("huntersgates")
public final class Alpha2ConfiguredMonarchSelectionGameTests {
    private static final List<String> JOBS=List.of("destruction","frost","evolution","plague","iron_body","creation","void");
    @GameTestGenerator public static Collection<TestFunction> configuredSelections(){
        if(!Boolean.getBoolean(Alpha2ConfiguredMonarchAdmissionGameTests.PROPERTY))return List.of();
        return List.of(
                new TestFunction("alpha2_destruction_selection","huntersgates:alpha2_destruction_original_native_selection","huntersgates:formation_arena",100,4,true,h->selection(h,"destruction")),
                new TestFunction("alpha2_frost_selection","huntersgates:alpha2_frost_original_native_selection","huntersgates:formation_arena",100,4,true,h->selection(h,"frost")),
                new TestFunction("alpha2_evolution_selection","huntersgates:alpha2_evolution_original_native_selection","huntersgates:formation_arena",100,4,true,h->selection(h,"evolution")),
                new TestFunction("alpha2_plague_selection","huntersgates:alpha2_plague_original_native_selection","huntersgates:formation_arena",100,4,true,h->selection(h,"plague")),
                new TestFunction("alpha2_iron_body_selection","huntersgates:alpha2_iron_body_original_native_selection","huntersgates:formation_arena",100,4,true,h->selection(h,"iron_body")),
                new TestFunction("alpha2_creation_selection","huntersgates:alpha2_creation_original_native_selection","huntersgates:formation_arena",100,4,true,h->selection(h,"creation")),
                new TestFunction("alpha2_void_selection","huntersgates:alpha2_void_original_native_selection","huntersgates:formation_arena",100,4,true,h->selection(h,"void")));
    }

    private static void profile(GameTestHelper helper,String id){
        var server=helper.getLevel().getServer();
        helper.assertTrue(Alpha1Profile.monarchsDevelopment()&&!Alpha1Profile.enabled()&&Alpha1Profile.newMonarchsWorld()
                        &&PowerPolicyServer.healthy(server)&&PowerPolicyServer.sharedProgressionVersion(server)==1
                        &&PowerPolicyServer.sansRangedVersion(server)==1
                        &&PowerPolicyServer.policy(server).monarchs().equals(MonarchRules.recommended())
                        &&helper.getLevel().getSeed()==9L&&helper.getLevel().getChunkSource().getGenerator().getClass()
                            ==net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator.class,
                "Only the actual new configured Alpha 2 normal world and original saved policy owner qualify this candidate");
        helper.assertTrue(JOBS.stream().allMatch(Alpha1Profile::permitsNewAdvancement)
                        &&Alpha1Profile.permitsNewAdvancement("shadow")&&Alpha1Profile.permitsNewAdvancement("judgment")
                        &&MonarchRoster.definitions().stream().noneMatch(entry->Alpha1Profile.permitsNewNpcAdvancement(entry.id())),
                "The actual candidate opens only native player jobs; new NPC ascension remains closed");
        if(id.equals("destruction"))com.mojang.logging.LogUtils.getLogger().info(
                "HG_ALPHA2_MONARCH_SELECTION_PROFILE alpha2={} fresh={} shared={} ranged={} mode={}",
                Alpha1Profile.monarchsDevelopment(),Alpha1Profile.newMonarchsWorld(),PowerPolicyServer.sharedProgressionVersion(server),
                PowerPolicyServer.sansRangedVersion(server),PowerPolicyServer.policy(server).monarchs().mode().name());
    }

    private static void select(ServerPlayer player,Vessel vessel){
        JobChangeQuestManager.selectVessel(player,vessel.kind().legacyType(),VesselRegistry.storedIdentity(vessel));
    }
    private static void directRefusal(GameTestHelper helper,ServerPlayer player,Vessel vessel){
        helper.assertTrue(!VesselRegistry.assign(player,vessel),"Original direct Registry assignment has no one-use selection authorization");
        if(vessel.hasLegacyJobId()){
            var definition=VesselManager.definitionForJob(vessel.legacyJobId());
            for(boolean enforce:new boolean[]{false,true})for(boolean grant:new boolean[]{false,true})
                helper.assertTrue(VesselManager.assignPlayer(player,definition,enforce,grant)==VesselManager.AssignmentResult.INVALID,
                        "No original public built-in flag combination creates an acquisition or restoration scope");
        }
    }

    /** Independent controlled selector. Keep the earlier release and copied-body
     * regressions on their own player. Only PlayerList supplies the returning state. */
    private static void diskRejoin(GameTestHelper helper,String id,Vessel vessel,String key){
        var server=helper.getLevel().getServer();
        var ledger=VesselClaimSavedData.get(server.overworld());
        try(var first=TestHunters.unawakened(helper)){
            var old=first.player;var uuid=old.getUUID();
            var path=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR)
                    .resolve(uuid+".dat");
            helper.assertTrue(java.nio.file.Files.notExists(path)&&ledger.count(key)==0,
                    "New independent profile and unclaimed native slot required");
            try{
                Alpha2NativeMonarchClaimsGameTests.prepare(helper,first);
                var baseClass=HunterClassAccess.role(old);
                select(old,vessel);
                VesselProgressionManager.reconcileEntitlements(old);
                helper.assertTrue(VesselRegistry.of(old).orElse(null)==vessel&&JobChangeQuestManager.isFinished(old)
                                &&MonarchNativeAccess.holdsClaim(server,uuid,key)&&ledger.count(key)==1,
                        "The original selector must succeed before the first real logout");
                // Native JobSkillManager may serialize without the class list's
                // sentinel. Run SLR's own class canonicalizer on the original
                // player before logout, then compare every byte across login.
                var selected=first.state().serializeNBT(old.registryAccess()).copy();
                var claims=Alpha2NativeMonarchClaimsGameTests.claims(helper);
                var raw=first.state().Plist;
                net.solocraft.procedures.ClassProgressionHelper.reconcileAliases(old);
                var formatted=first.state().Plist;
                helper.assertTrue(formatted.equals(raw)||(!raw.startsWith(".")&&formatted.equals("."+raw)),
                        "Original class formatting must preserve every learned skill and its order for "+id);
                var expected=selected.copy();
                expected.putString("Plist",formatted); // comparator only, never loaded into the player
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,old,expected,claims,
                        "Only the original list sentinel may change in pre-save class reconciliation");
                var snapshot=first.state().serializeNBT(old.registryAccess()).copy();
                var mana=HunterMana.current(old);
                first.close();
                helper.assertTrue(old.isRemoved()&&server.getPlayerList().getPlayer(uuid)==null
                                &&java.nio.file.Files.isRegularFile(path)&&java.nio.file.Files.size(path)>0
                                &&java.nio.file.Files.size(path)<=16*1024*1024,
                        "Actual PlayerList logout must save and detach the selected player");
                var digest=java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                        .digest(java.nio.file.Files.readAllBytes(path)));
                try(var second=TestHunters.reopenIdentity(helper,old.getGameProfile())){
                    var live=second.player;
                    helper.assertTrue(live!=old&&uuid.equals(live.getUUID())&&VesselRegistry.of(live).isEmpty(),
                            "Distinct same-profile body must start without a copied job");
                    second.observeNativePresences();
                    Alpha2NativeMonarchClaimsGameTests.unchanged(helper,live,snapshot,claims,"Disk login preserves native state for "+id);
                    helper.assertTrue(server.getPlayerList().getPlayer(uuid)==live&&live.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
                                    &&HunterClassAccess.role(live).equals(baseClass)&&HunterMana.current(live)==mana
                                    &&JobChangeQuestManager.isFinished(live)&&!JobChangeQuestManager.isSelectionPending(live)
                                    &&VesselRegistry.of(live).orElse(null)==vessel&&MonarchNativeAccess.holdsClaim(server,uuid,key)
                                    &&ledger.count(key)==1&&HunterAdvancements.definition(live).filter(d->d.id().equals(id)).isPresent()
                                    &&!SansQualification.trueAuthority(live)&&!SansQualification.godQualified(live),
                            "Disk login retains the sole current Survival owner, base class, entitlement and mana for "+id);
                    for(String other:JOBS)select(live,MonarchNativeAccess.vessel(MonarchRoster.byId(other).orElseThrow()).orElseThrow());
                    Alpha2NativeMonarchClaimsGameTests.unchanged(helper,live,snapshot,claims,"No duplicate or replacement after disk login");
                    var state=second.state();
                    double level=state.Level,xp=state.Xp,points=state.SkillPoints,gold=state.golds;
                    double job=state.JOB,questPoints=state.jobadvpoint;
                    helper.assertTrue(live.isAlive()&&live.hurt(live.damageSources().genericKill(),1_000_000)
                                    &&live.isDeadOrDying()&&!live.isAlive(),
                            "Controlled lethal native damage after disk login for "+id);
                    var replacement=second.respawnForLogout();
                    var restored=replacement.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
                    helper.assertTrue(replacement!=live&&replacement!=old&&replacement.getUUID().equals(uuid)
                                    &&replacement.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&restored.Player
                                    &&restored.Level==level&&restored.Xp==xp&&restored.SkillPoints==points&&restored.golds==gold
                                    &&restored.JOB==job&&restored.jobadvpoint==questPoints&&HunterClassAccess.role(replacement).equals(baseClass)
                                    &&VesselRegistry.of(replacement).orElse(null)==vessel&&JobChangeQuestManager.isFinished(replacement)
                                    &&!JobChangeQuestManager.isSelectionPending(replacement)&&MonarchNativeAccess.holdsClaim(server,uuid,key)
                                    &&HunterAdvancements.definition(replacement).filter(d->d.id().equals(id)).isPresent()
                                    &&claims.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper))&&ledger.count(key)==1
                                    &&!SansQualification.trueAuthority(replacement)&&!SansQualification.godQualified(replacement),
                            "Native death clone must retain only the original character and claim for "+id);
                    var postDeath=restored.serializeNBT(replacement.registryAccess()).copy();
                    select(replacement,vessel);
                    Alpha2NativeMonarchClaimsGameTests.unchanged(helper,replacement,postDeath,claims,"No post-death reacquisition or payout");
                    com.mojang.logging.LogUtils.getLogger().info(
                            "HG_ALPHA21_MONARCH_REJOIN id={} native={} job={} claim={} owner={} saved={} holders={} respawned={}",
                            MonarchNativeAccess.identity(replacement).orElseThrow(),VesselRegistry.of(replacement).orElseThrow().id(),
                            (int)restored.JOB,key,uuid,digest,ledger.count(key),replacement.isAlive());
                }
            }catch(java.io.IOException|java.security.NoSuchAlgorithmException failure){
                throw new AssertionError("Cannot identify the original native player save",failure);
            }finally{ledger.release(uuid);}
        }
    }

    private static void independentSkills(GameTestHelper helper,ServerPlayer player,String id){
        independentSkills(helper,player,id,null);
    }
    private static void independentSkills(GameTestHelper helper,ServerPlayer player,String id,UUID earnedTarget){
        var path=MonarchRoster.byId(id).orElseThrow();
        var portfolio=HunterAdvancements.portfolio(player).orElseThrow();
        var catalog=com.huntersandgates.platform.PowerCatalog.get().abilities();
        helper.assertTrue(portfolio.families().keySet().equals(path.supportedFamilies())
                &&portfolio.families().values().stream().allMatch(f->f.earned()==com.huntersandgates.policy.PowerMastery.BEGINNER
                        &&f.completed().isEmpty()),"No automatic mastery for "+id);
        for(var entry:portfolio.families().entrySet()){
            var family=entry.getValue();
            var evidence=family.evidence();
            if(earnedTarget!=null&&id.equals("iron_body")&&entry.getKey().equals("super_strength")){
                var hit=evidence.get("super_strength_intermediate");
                helper.assertTrue(evidence.size()==1&&hit!=null&&hit.outcomes()==1&&hit.events().size()==1
                        &&hit.lastTick()>=0&&hit.lastTick()==family.lastOutcomeTick()
                        &&hit.targets().equals(java.util.Set.of(earnedTarget))&&hit.encounters().size()==1
                        &&hit.pairs().equals(java.util.Set.of(hit.encounters().iterator().next()+":"+earnedTarget)),
                        "Only the original paid strike may advance the first challenge "+evidence);
            }else helper.assertTrue(evidence.isEmpty(),"No unearned evidence "+entry.getKey()+" for "+id);
        }
        for(String family:path.supportedFamilies()){
            for(int i=1;i<=2;i++){
                String expected=family.equals("spirit_arsenal")?(i==1?"spirit_arsenal":"arsenal_guard"):family+"_"+i;
                var root=catalog.get(expected);
                helper.assertTrue(root!=null&&HunterAdvancements.supports(path,root)
                        &&com.huntersandgates.platform.PowerEvolution.canUse(player,root)
                        &&net.solocraft.api.skill.HunterSkills.hasLearned(player,root.name()),
                        "Original learned starter "+expected+" on "+id);
            }
        }
        for(var skill:com.huntersandgates.monarch.MonarchTechniques.abilityIds(id)){
            var root=catalog.get(skill);
            helper.assertTrue(root!=null&&!com.huntersandgates.platform.PowerEvolution.canUse(player,root)
                    &&!net.solocraft.api.skill.HunterSkills.hasLearned(player,root.name()),
                    "Unearned signature cannot be learned at acquisition "+skill);
        }
        for(var root:catalog.values())if(root.tier().equals("authority")&&HunterAdvancements.supports(path,root)
                &&!HunterClassAccess.role(player).orElseThrow().permits(root.id()))
            helper.assertTrue(!com.huntersandgates.platform.PowerEvolution.canUse(player,root)
                    &&!net.solocraft.api.skill.HunterSkills.hasLearned(player,root.name()),
                    "No unearned Authority at level 100 "+root.id());
    }
    private static int choose(ServerPlayer p,String id,boolean confirm){
        try{
            return p.server.getCommands().getDispatcher().execute("huntermonarch path "+id+(confirm?" confirm":""),
                    p.createCommandSourceStack().withPermission(0));
        }catch(com.mojang.brigadier.exceptions.CommandSyntaxException e){throw new AssertionError(e);}
    }
    // Controlled native class and System level only. No attempt, points,
    // trial winner or pending Job state. This is not an earned campaign.
    /** Controlled post-login cast. The preceding checks and both stopped player
     * records must still preserve all original skills, XP and native Job state. */
    private static UUID paidStarter(GameTestHelper h,ServerPlayer p,String id){
        String root=switch(id){
            case "destruction"->"destruction_1";
            case "frost"->"ice_2";
            case "plague"->"poison_2";
            case "evolution"->"adaptation_1";
            case "iron_body"->"super_strength_1";
            case "creation"->"creation_1";
            case "void"->"dimensional_manipulation_1";
            default->throw new AssertionError(id);
        };
        var ability=com.huntersandgates.platform.PowerCatalog.get().abilities().get(root);
        var name=com.huntersandgates.power.PowerAbilities.byId(root).name();
        var at=h.absolutePos(new net.minecraft.core.BlockPos(8,2,8));
        p.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);p.setYRot(0);p.setXRot(0);
        var mob=net.minecraft.world.entity.EntityType.HUSK.create(p.serverLevel());
        h.assertTrue(mob!=null,"Original living combat target");
        mob.setPos(p.position().add(0,0,3));
        h.assertTrue(p.serverLevel().addFreshEntity(mob)&&p.hasLineOfSight(mob),"Real opponent at cast");
        var events=new java.util.ArrayList<NativeCastCommits.Receipt>();
        try(var witness=NativeCastCommits.observe(p,2,events::add).orElseThrow()){
            double before=HunterMana.current(p);int cost=NativeCastCommits.previewPlayerMana(p,ability);
            h.assertTrue(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!HunterMana.isFree(p)
                    &&cost>0&&before>=cost&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",root),
                    "Survival readiness after rejoin "+root+" mana="+before+" cost="+cost);
            float hp=mob.getHealth();
            net.solocraft.api.skill.HunterAbilityRegistry.cast(p,name);
            int remaining=AbilityCooldowns.remainingTicks(p,"huntersgates",root);
            h.assertTrue(events.size()==1&&events.getFirst().actorId().equals(p.getUUID())
                    &&events.getFirst().ability()==ability&&!events.getFirst().borrowed()
                    &&events.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                    &&events.getFirst().paidAmount()==cost&&before-HunterMana.current(p)==cost&&remaining>0,
                    "Original paid commit "+root+" receipts="+events.size()+" debit="+(before-HunterMana.current(p))+" cooldown="+remaining);
            var type=ability.steps().getFirst().type();
            boolean effect=switch(type){
                case BEAM->p.serverLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerConstructEntity.class,
                        p.getBoundingBox().inflate(4),beam->beam.ownedBy(p)&&beam.abilityId().equals(root)
                        &&beam.kind()==com.huntersandgates.entity.PowerConstructEntity.SPELL_BEAM).size()==1;
                case DOMAIN,BARRIER->com.huntersandgates.platform.PowerRuntime.activeTechniques(p,type).contains(root);
                case SUMMON->com.huntersandgates.platform.PowerRuntime.liveOwnedSummons(p).stream()
                        .anyMatch(body->body instanceof net.minecraft.world.entity.animal.IronGolem);
                case AREA_ATTACK->mob.getHealth()<hp&&mob.getKillCredit()==p;
                default->false;
            };
            h.assertTrue(effect,"Original live effect for "+root);
            // SLR 1.3.3 cast returns true for a registered cooldown refusal. It
            // returns false for an unknown name. Check dispatch AND its effects.
            float settled=mob.getHealth();
            var active=com.huntersandgates.platform.PowerRuntime.activeTechniques(p,type);
            var allies=com.huntersandgates.platform.PowerRuntime.liveOwnedSummons(p);
            var area=p.getBoundingBox().inflate(16);
            var bodies=p.serverLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerConstructEntity.class,
                    area,body->body.ownedBy(p));
            boolean handled=net.solocraft.api.skill.HunterAbilityRegistry.cast(p,name);
            h.assertTrue(handled&&events.size()==1&&HunterMana.current(p)==before-cost
                    &&AbilityCooldowns.remainingTicks(p,"huntersgates",root)==remaining
                    &&mob.getHealth()==settled&&active.equals(com.huntersandgates.platform.PowerRuntime.activeTechniques(p,type))
                    &&allies.equals(com.huntersandgates.platform.PowerRuntime.liveOwnedSummons(p))
                    &&bodies.equals(p.serverLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerConstructEntity.class,
                            area,body->body.ownedBy(p))),
                    "Cooldown refusal "+root+" handled="+handled+" commits="+events.size()+" cost="+cost
                            +" debit="+(before-HunterMana.current(p))+" cd="+remaining+" now="
                            +AbilityCooldowns.remainingTicks(p,"huntersgates",root)+" hp="+settled+" now="+mob.getHealth());
            com.mojang.logging.LogUtils.getLogger().info("HG_ALPHA21_STARTER id={} owner={} root={} paid={} cd={} effect={} repeat=false",
                    id,p.getUUID(),root,cost,remaining,type);
            return mob.getUUID();
        }finally{mob.discard();}
    }

    private static void noDivineCredit(GameTestHelper helper,net.minecraft.server.level.ServerPlayer p,String id){
        helper.assertTrue(com.huntersandgates.monarch.NaturalMonarchProgress.divineRegistration(p).isEmpty()
                        &&!com.huntersandgates.monarch.god.NativeGodQualification.earned(p)
                        &&com.huntersandgates.monarch.MonarchEndgameQualification.earnedAuthority(p).isEmpty(),
                "Independent "+id+" must not gain Dominion counterplay or Authority from a claim, one elite, death or login");
    }
    private static void independent(GameTestHelper helper,String id,Vessel vessel,String key){
        var server=helper.getLevel().getServer();
        var ledger=VesselClaimSavedData.get(server.overworld());
        try(var first=TestHunters.unawakened(helper)){
            first.observeNativePresences();
            var p=first.player;var uuid=p.getUUID();
            p.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());p.onUpdateAbilities();
            helper.assertTrue(HunterClassRegistry.assign(p,HunterClassRegistry.FIGHTER),"Original class fixture");
            var state=first.state();
            var base=HunterClassAccess.role(p);
            var before=Alpha2NativeMonarchClaimsGameTests.claims(helper);
            state.Level=state.prevLevel=100;
            helper.assertTrue(!state.Player&&choose(p,id,true)==0,"Class and level alone cannot grant a Vessel");
            state.Player=true;state.Level=state.prevLevel=99;
            helper.assertTrue(choose(p,id,true)==0,"Existing native level requirement remains");
            state.Level=state.prevLevel=Math.max(100,p.level().getGameRules().getInt(
                    net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
            JobChangeQuestManager.unlockIfEligible(p.serverLevel(),p,(int)state.Level);
            helper.assertTrue(JobChangeQuestManager.isUnlocked(p)&&!JobChangeQuestManager.isFinished(p)
                    &&!JobChangeQuestManager.isSelectionPending(p)&&state.jobadvpoint==0,"Native unlocked quest only");
            // This controlled level fixture never lived through a regeneration tick.
            // Establish a distinctive partial reserve before preview, selection and save.
            // No refill, deadline reset or resource mutation on the returning player.
            double maximum=HunterMana.maximum(p);
            helper.assertTrue(Double.isFinite(maximum)&&maximum>613&&!HunterMana.isFree(p),"Paid Survival capacity");
            state.Mana=maximum;state.MP=613;
            helper.assertTrue(HunterMana.current(p)==613,"Controlled initial reserve");
            var prior=state.serializeNBT(p.registryAccess()).copy();
            var finished=state.finished_quests;
            double level=state.Level,xp=state.Xp,gold=state.golds,points=state.SkillPoints,mana=HunterMana.current(p);
            helper.assertTrue(choose(p,"shadow",true)==0&&choose(p,"judgment",true)==0,"No reserved routes");
            p.getPersistentData().putBoolean("slr_command_vessel_selection_authorized",true);
            helper.assertTrue(choose(p,id,true)==0,"No command-authorized assignment");
            p.getPersistentData().remove("slr_command_vessel_selection_authorized");
            var foreign=UUID.randomUUID();
            try{
                ledger.claimExisting(key,foreign);
                helper.assertTrue(choose(p,id,true)==0&&MonarchNativeAccess.holdsClaim(server,foreign,key),
                        "Prior native holder is retained");
            }finally{ledger.release(foreign);}
            helper.assertTrue(choose(p,id,false)==1,"Eligible independent path preview "+id+" jobtimer="+state.jobtimer
                    +" timer="+state.JobChange_timer+" attempt="+JobChangeQuestManager.activeAttemptId(p));
            Alpha2NativeMonarchClaimsGameTests.unchanged(helper,p,prior,before,"Denials and preview are read only");
            try{
                helper.assertTrue(choose(p,id,true)==1,"Confirm the real native path "+id);
                JobChangeQuestManager.unlockIfEligible(p.serverLevel(),p,(int)level);
                helper.assertTrue(VesselRegistry.of(p).orElse(null)==vessel&&MonarchNativeAccess.holdsClaim(server,uuid,key)
                        &&ledger.count(key)==1&&com.huntersandgates.monarch.NaturalMonarchChoice.independent(p)
                        &&HunterAdvancements.definition(p).filter(d->d.id().equals(id)).isPresent()
                        &&!JobChangeQuestManager.isFinished(p)&&!JobChangeQuestManager.isVisible(p)
                        &&!JobChangeQuestManager.isSelectionPending(p)&&!JobChangeQuestManager.startDungeonRun(p)
                        &&state.jobadvpoint==0&&finished.equals(state.finished_quests)&&base.equals(HunterClassAccess.role(p))
                        &&state.Player&&state.Level==level&&state.Xp==xp&&state.golds==gold&&state.SkillPoints==points
                        &&HunterMana.current(p)==mana&&!SansQualification.trueAuthority(p)&&!SansQualification.godQualified(p),
                        "No Job completion, second attempt, progression replacement or payment for "+id);
                noDivineCredit(helper,p,id);
                independentSkills(helper,p,id);
                helper.assertTrue(state.Plist.startsWith("."),"Canonical native list before first logout");
                var learnedOnChoice=state.Plist;
                var snapshot=state.serializeNBT(p.registryAccess()).copy();var claims=Alpha2NativeMonarchClaimsGameTests.claims(helper);
                for(String path:JOBS)helper.assertTrue(choose(p,path,true)==0,"Claim replay denied");
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,p,snapshot,claims,"One identity only");
                first.close();
                try(var second=TestHunters.reopenIdentity(helper,p.getGameProfile())){
                    second.observeNativePresences();
                    var live=second.player;var saved=second.state();
                    noDivineCredit(helper,live,id);
                    independentSkills(helper,live,id);
                    helper.assertTrue(learnedOnChoice.equals(saved.Plist),"Identical native skills across disk login");
                    helper.assertTrue(live!=p&&uuid.equals(live.getUUID())&&VesselRegistry.of(live).orElse(null)==vessel
                            &&com.huntersandgates.monarch.NaturalMonarchChoice.independent(live)
                            &&claims.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper))&&ledger.count(key)==1
                            &&saved.Player&&saved.Level==level&&saved.Xp==xp&&saved.golds==gold&&saved.SkillPoints==points
                            &&saved.jobadvpoint==0&&finished.equals(saved.finished_quests)
                            &&!JobChangeQuestManager.isFinished(live)&&choose(live,id,true)==0,
                            "Native disk login keeps independent lineage without a Job award");
                    helper.assertTrue(HunterMana.current(live)==mana&&mana==613,
                            "Exact pre-choice mana after native disk login "+id+" observed="+HunterMana.current(live));
                    var victim=paidStarter(helper,live,id);
                    independentSkills(helper,live,id,victim);
                    var earned=HunterAdvancements.portfolio(live).orElseThrow().families();
                    helper.assertTrue(!id.equals("iron_body")||earned.containsKey("super_strength"),"Iron Body strike family");
                    helper.assertTrue(live.hurt(live.damageSources().genericKill(),1_000_000)&&live.isDeadOrDying(),"Native death");
                    var respawn=second.respawnForLogout();
                    helper.assertTrue(respawn!=live&&respawn.isAlive()&&respawn.getUUID().equals(uuid)
                            &&com.huntersandgates.monarch.NaturalMonarchChoice.independent(respawn)
                            &&VesselRegistry.of(respawn).orElse(null)==vessel&&MonarchNativeAccess.holdsClaim(server,uuid,key)
                            &&!JobChangeQuestManager.isFinished(respawn)&&JobChangeQuestManager.advancementPoints(respawn)==0
                            &&claims.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper))&&choose(respawn,id,true)==0,
                            "No synthetic Job, loss or duplicate after native death");
                    noDivineCredit(helper,respawn,id);
                    independentSkills(helper,respawn,id,victim);
                    helper.assertTrue(earned.equals(HunterAdvancements.portfolio(respawn).orElseThrow().families()),
                            "All earned challenge records survive native death exactly "+id);
                    helper.assertTrue(learnedOnChoice.equals(respawn.getCapability(net.solocraft.network.SololevelingModVariables
                            .PLAYER_VARIABLES_CAPABILITY,null).orElseThrow().Plist),"Identical native skills across respawn");
                    com.mojang.logging.LogUtils.getLogger().info("HG_ALPHA21_INDEPENDENT id={} owner={} claim={} points=0 rejoin=true respawn=true",id,uuid,key);
                }
            }finally{ledger.release(uuid);}
        }
    }

    /** A distinct controlled combatant. The seven fresh identity records must still
     * contain no exceptional kills. Only a real death with a paid original hit can
     * change this eighth record. No earned level or natural campaign claim. */
    private static void elite(GameTestHelper h){
        var server=h.getLevel().getServer();
        var ledger=VesselClaimSavedData.get(server.overworld());
        String id="iron_body",root="super_strength_1";
        try(var first=TestHunters.unawakened(h)){
            first.observeNativePresences();
            var p=first.player;var owner=p.getUUID();
            p.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());p.onUpdateAbilities();
            h.assertTrue(HunterClassRegistry.assign(p,HunterClassRegistry.FIGHTER),"Controlled striker");
            var state=first.state();
            state.Level=state.prevLevel=Math.max(100,p.level().getGameRules().getInt(
                    net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
            state.Player=true;state.Intelligence=65_536;state.Mana=state.MP=HunterMana.maximum(p);
            JobChangeQuestManager.unlockIfEligible(p.serverLevel(),p,(int)state.Level);
            try{
                h.assertTrue(choose(p,id,true)==1&&com.huntersandgates.monarch.NaturalMonarchProgress.observing(p),
                        "New eligible independent Iron Body combatant");
                var at=h.absolutePos(new net.minecraft.core.BlockPos(8,2,8));
                p.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);p.setYRot(0);p.setXRot(0);
                var mob=net.minecraft.world.entity.EntityType.RAVAGER.create(p.serverLevel());
                h.assertTrue(mob!=null,"Live elite");
                mob.setPos(p.position().add(0,0,3));
                h.assertTrue(p.serverLevel().addFreshEntity(mob)&&!mob.isNoAi()&&p.hasLineOfSight(mob)
                        &&mob.getHealth()==mob.getMaxHealth()&&mob.getMaxHealth()==100,"Unmodified full health Ravager");
                var target=mob.getUUID();
                var row=PowerPolicyServer.encounters(p,id);
                var events=new java.util.ArrayList<NativeCastCommits.Receipt>();
                var ability=com.huntersandgates.platform.PowerCatalog.get().abilities().get(root);
                var name=com.huntersandgates.power.PowerAbilities.byId(root).name();
                int cost=NativeCastCommits.previewPlayerMana(p,ability);
                double before=HunterMana.current(p);
                try(var witness=NativeCastCommits.observe(p,2,events::add).orElseThrow()){
                    PowerPolicyServer.recordEncounter(p,id,com.huntersandgates.monarch.MonarchEncounters.Event.ELITE,target);
                    h.assertTrue(row.elites().isEmpty()&&row.apex().isEmpty()&&row.gates().isEmpty()
                            &&row.equals(PowerPolicyServer.encounters(p,id)),"Untrusted caller cannot record a living elite");
                    h.assertTrue(cost>0&&before>=cost&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
                            &&!HunterMana.isFree(p)&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",root),"Paid source ready");
                    net.solocraft.api.skill.HunterAbilityRegistry.cast(p,name);
                    h.assertTrue(events.size()==1&&events.getFirst().actorId().equals(owner)
                            &&events.getFirst().ability()==ability&&!events.getFirst().borrowed()
                            &&events.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                            &&events.getFirst().paidAmount()==cost&&before-HunterMana.current(p)==cost
                            &&AbilityCooldowns.isOnCooldown(p,"huntersgates",root),"Actual paid strike");
                    h.assertTrue(mob.isDeadOrDying()&&mob.getHealth()==0&&mob.getKillCredit()==p,
                            "Original paid strike must defeat the full Ravager, HP="+mob.getHealth());
                    int remaining=AbilityCooldowns.remainingTicks(p,"huntersgates",root);
                    h.assertTrue(remaining>0&&net.solocraft.api.skill.HunterAbilityRegistry.cast(p,name)&&events.size()==1
                            &&HunterMana.current(p)==before-cost&&AbilityCooldowns.remainingTicks(p,"huntersgates",root)==remaining,
                            "Handled cooldown refusal cannot pay twice or restart the lock");
                }finally{mob.discard();}
                var proof=PowerPolicyServer.encounters(p,id);
                h.assertTrue(proof.registration().equals(row.registration())&&proof.elites().equals(List.of(target))
                        &&proof.apex().isEmpty()&&proof.gates().isEmpty()&&proof.stage(true).isEmpty(),
                        "Exactly the native lethal event and no Authority award: "+proof);
                first.close();
                try(var second=TestHunters.reopenIdentity(h,p.getGameProfile())){
                    second.observeNativePresences();var live=second.player;
                    h.assertTrue(p!=live&&live.getUUID().equals(owner)&&proof.equals(PowerPolicyServer.encounters(live,id))
                            &&com.huntersandgates.monarch.NaturalMonarchProgress.observing(live)
                            &&choose(live,id,true)==0&&proof.equals(PowerPolicyServer.encounters(live,id)),
                            "Encounter binding on native login and claim replay");
                    noDivineCredit(h,live,id);
                    com.mojang.logging.LogUtils.getLogger().info(
                            "HG_ALPHA21_ELITE owner={} registration={} target={} cost={} hp=100 rejoin=true",
                            owner,proof.registration(),target,cost);
                }
            }finally{ledger.release(owner);}
        }
    }

    /** Two isolated controlled XP banks exercise the real level owner and
     * quest check. No selection state, advancement points or trial win here. */
    private static void firstJobBoundary(GameTestHelper h,int threshold){
        var level=h.getLevel();
        var rule=level.getGameRules().getRule(net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL);
        int previous=rule.get();
        try(var fixture=TestHunters.unawakened(h)){
            rule.set(threshold,level.getServer());
            fixture.observeNativePresences();
            var p=fixture.player;
            var survival=net.minecraft.world.level.GameType.SURVIVAL;
            p.setGameMode(survival);survival.updatePlayerAbilities(p.getAbilities());p.onUpdateAbilities();
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(p,net.solocraft.api.hunter.HunterClassRegistry.FIGHTER),
                    "Use the original ordinary class before any Job selection");
            var role=HunterClassAccess.role(p);
            var state=fixture.state();
            state.Player=true;
            state.Level=state.prevLevel=threshold-1;
            state.Strength=10;state.Speed=20;state.perception=30;
            state.Vitality=40;state.Intelligence=50;state.Durability=60;state.SkillPoints=7;
            state.Xp=com.huntersandgates.progression.UncappedProgressionRules.requiredBetween(threshold-1,threshold).doubleValue()+.25;
            int configured=p.level().getGameRules().getInt(net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL);
            JobChangeQuestManager.unlockIfEligible(p.serverLevel(),p,configured);
            h.assertTrue(configured==threshold&&role.isPresent()&&!HunterMana.isFree(p)&&!JobChangeQuestManager.isUnlocked(p)
                    &&!JobChangeQuestManager.isVisible(p)&&!JobChangeQuestManager.isFinished(p)
                    &&JobChangeQuestManager.activeAttemptId(p)==null&&VesselRegistry.of(p).isEmpty(),
                    "One level short of the configured threshold cannot offer a first Job");
            net.solocraft.procedures.LevelUpProcedure.execute(p.level(),p.getX(),p.getY(),p.getZ(),p);
            JobChangeQuestManager.unlockIfEligible(p.serverLevel(),p,configured);
            h.assertTrue(state.Level==threshold&&state.Xp==.25&&state.SkillPoints==10
                    &&JobChangeQuestManager.isUnlocked(p)&&JobChangeQuestManager.isVisible(p)
                    &&!JobChangeQuestManager.isFinished(p)&&!JobChangeQuestManager.isSelectionPending(p)
                    &&state.JOB==0&&state.jobadvpoint==0&&JobChangeQuestManager.activeAttemptId(p)==null,
                    "Native level, XP remainder, three points and quest availability without a completed Job");
            h.assertTrue(JobChangeQuestManager.startDungeonRun(p),"Ordinary eligible first attempt must still start");
            var attempt=JobChangeQuestManager.activeAttemptId(p);
            h.assertTrue(attempt!=null&&JobChangeQuestManager.isDungeonActive(p)
                    &&JobChangeQuestManager.isAttemptActive(p.server,attempt),"Original attempt owns the active state");
            h.assertTrue(JobChangeQuestManager.failActiveAttempt(p)&&!JobChangeQuestManager.isDungeonActive(p)
                    &&JobChangeQuestManager.retryDelayTicks(p)>0&&!JobChangeQuestManager.startDungeonRun(p)
                    &&JobChangeQuestManager.activeAttemptId(p)==null&&!JobChangeQuestManager.isAttemptActive(p.server,attempt)
                    &&state.JOB==0&&state.jobadvpoint==0&&!JobChangeQuestManager.isFinished(p)
                    &&HunterClassAccess.role(p).equals(role)&&VesselRegistry.of(p).isEmpty(),
                    "A failed ordinary attempt retains the native retry lock without awarding a Vessel");
            System.out.println("HG_FIRST_JOB_CONTROLLED actor="+p.getUUID()+" threshold="+configured+" attempt="+attempt
                    +" xp="+state.Xp+" points="+state.SkillPoints+" retry="+JobChangeQuestManager.retryDelayTicks(p));
        }finally{rule.set(previous,level.getServer());}
    }
    private static void selection(GameTestHelper helper,String id){
        profile(helper,id);var server=helper.getLevel().getServer();
        if(id.equals("destruction")){
            var prior=Alpha2NativeMonarchClaimsGameTests.claims(helper);
            firstJobBoundary(helper,40);
            firstJobBoundary(helper,61);
            helper.assertTrue(prior.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper)),
                    "First Job controls must leave the original claims untouched");
        }
        var entry=MonarchRoster.byId(id).orElseThrow();var vessel=MonarchNativeAccess.vessel(entry).orElseThrow();
        var key=MonarchNativeAccess.claimKey(entry).orElseThrow();var ledger=VesselClaimSavedData.get(server.overworld());
        var before=Alpha2NativeMonarchClaimsGameTests.claims(helper);var priorPolicy=PowerPolicyServer.policy(server);
        var foreign=UUID.randomUUID();
        try(var fixture=TestHunters.unawakened(helper)){
            Alpha2NativeMonarchClaimsGameTests.prepare(helper,fixture);var player=fixture.player;
            helper.assertTrue(HunterAdvancements.permitsNewVessel(vessel),"The original actual-profile release owner admits this native identity");
            var eligible=fixture.state().serializeNBT(player.registryAccess()).copy();
            try{
                directRefusal(helper,player,vessel);
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,eligible,before,"Open release scope alone cannot authorize direct assignment");
                for(int variant=0;variant<11;variant++){
                    fixture.state().deserializeNBT(player.registryAccess(),eligible.copy());
                    if(variant==0)fixture.state().Player=false;
                    if(variant==1)fixture.state().Level=99;
                    if(variant==2)fixture.state().jobtimer=JobChangeQuestManager.STATE_IDLE;
                    if(variant==3)fixture.state().jobadvpoint=JobChangeQuestManager.requiredPoints(player)-1;
                    if(variant==4)fixture.state().JOB=.25;
                    if(variant==5)fixture.state().vesselIdentity="unknown_saved_identity";
                    if(variant==6)fixture.state().vesselType="monarch";
                    if(variant==7)player.getPersistentData().putBoolean("slr_command_vessel_selection_authorized",true);
                    if(variant==8)player.setGameMode(GameType.CREATIVE);
                    if(variant==9)player.setGameMode(GameType.SPECTATOR);
                    if(variant==10)helper.assertTrue(HunterClassRegistry.assign(player,HunterClassRegistry.NONE),"Explicit missing-native-class starting record");
                    var rejected=fixture.state().serializeNBT(player.registryAccess()).copy();
                    select(player,vessel);
                    Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,rejected,before,
                            "Actual configured original selection refuses missing prerequisite without changing its owner: "+id+"/"+variant);
                    player.getPersistentData().remove("slr_command_vessel_selection_authorized");
                    player.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(player.getAbilities());
                }
                fixture.state().deserializeNBT(player.registryAccess(),eligible.copy());
                JobChangeQuestManager.selectVessel(player,"ruler",VesselRegistry.storedIdentity(vessel));
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,eligible,before,"Wrong native category cannot consume a claim");
                try(var copy=TestHunters.reopenIdentity(helper,player.getGameProfile())){
                    copy.state().deserializeNBT(copy.player.registryAccess(),eligible.copy());
                    helper.assertTrue(copy.player!=player&&copy.player.isAlive()&&!copy.player.isRemoved()
                                    &&!copy.player.isCreative()&&HunterClassAccess.role(copy.player).isPresent()
                                    &&server.getPlayerList().getPlayer(copy.player.getUUID())==player,
                            "Copied native starting data belongs to a distinct unregistered body, while the actual current player remains registered");
                    select(copy.player,vessel);
                    Alpha2NativeMonarchClaimsGameTests.unchanged(helper,copy.player,eligible,before,"Copied native data cannot stand in for the actual current body");
                    Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,eligible,before,"The real current player is unaffected by a copied body's request");
                }
                var disabledFamilies=new LinkedHashMap<>(priorPolicy.families());var family=priorPolicy.family(entry.familyId());
                disabledFamilies.put(entry.familyId(),new PowerPolicy.FamilyRule(PowerPolicy.Availability.DISABLED,family.rarity(),0,0,false,false,family.npcMastery()));
                var disabled=new PowerPolicy(disabledFamilies,priorPolicy.playerPools(),priorPolicy.npcPools(),priorPolicy.npcMastery(),priorPolicy.playerStart(),priorPolicy.monarchs());
                for(var optedOut:List.of(disabled,priorPolicy.withMonarchs(MonarchRules.legacy()))){
                    PowerPolicyServer.update(server,PowerPolicyServer.revision(server),optedOut);
                    helper.assertTrue(PowerPolicyServer.policy(server).equals(optedOut),"Explicit original policy choice is installed by its actual owner");
                    select(player,vessel);
                    Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,eligible,before,"Explicit disabled family or legacy mode cannot be overridden by open release discovery");
                }
                PowerPolicyServer.update(server,PowerPolicyServer.revision(server),priorPolicy);
                helper.assertTrue(ledger.tryClaim(key,foreign,0),"Explicit existing foreign native holder");
                var occupied=Alpha2NativeMonarchClaimsGameTests.claims(helper);select(player,vessel);
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,eligible,occupied,"Actual unique foreign claim cannot be stolen");
                ledger.release(foreign);ledger.claimExisting("ruler:thomas_andre",player.getUUID());
                var unrelated=Alpha2NativeMonarchClaimsGameTests.claims(helper);select(player,vessel);
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,eligible,unrelated,"An unrelated native claim cannot be moved by a new selection");
                ledger.release(player.getUUID());
                if(!vessel.hasLegacyJobId())helper.assertTrue(MonarchVessels.ready(player,VesselRegistry.storedIdentity(vessel)),
                        "The same actual unclaimed body is now eligible for the original contributed selector");
                double level=fixture.state().Level,mana=HunterMana.current(player),points=fixture.state().jobadvpoint;
                var nativeClass=HunterClassAccess.role(player);
                select(player,vessel);
                helper.assertTrue(VesselRegistry.of(player).orElse(null)==vessel
                                &&fixture.state().JOB==(vessel.hasLegacyJobId()?vessel.legacyJobId():VesselRegistry.CUSTOM_VESSEL_LEGACY_MIRROR)
                                &&JobChangeQuestManager.isFinished(player)&&!JobChangeQuestManager.isSelectionPending(player)
                                &&MonarchNativeAccess.holdsClaim(server,player.getUUID(),key)&&ledger.count(key)==1,
                        "Only the original selector/claim owner commits this exact native candidate job and its quest finish: "+id);
                VesselProgressionManager.reconcileEntitlements(player);
                helper.assertTrue(fixture.state().Level==level&&HunterMana.current(player)==mana&&fixture.state().jobadvpoint==points
                                &&HunterClassAccess.role(player).equals(nativeClass)&&fixture.state().Player
                                &&HunterAdvancements.definition(player).filter(d->d.id().equals(id)).isPresent()
                                &&!SansQualification.trueAuthority(player)&&!SansQualification.godQualified(player)
                                &&PowerPolicyServer.authorityLedger(server).progress().isEmpty()
                                &&PowerPolicyServer.authorityLedger(server).fragments().isEmpty(),
                        "Native identity acquisition changes no level, points, mana, ordinary class or later Authority/God history");
                var committed=fixture.state().serializeNBT(player.registryAccess()).copy();var claimed=Alpha2NativeMonarchClaimsGameTests.claims(helper);
                directRefusal(helper,player,vessel);
                for(String other:JOBS)select(player,MonarchNativeAccess.vessel(MonarchRoster.byId(other).orElseThrow()).orElseThrow());
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,committed,claimed,"Replay and other native selections cannot overwrite the committed job");
                VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
                VesselManager.onPlayerRespawn(new PlayerEvent.PlayerRespawnEvent(player,false));
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,committed,claimed,"Actual configured native login/respawn preserves this same original owner");
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_ALPHA2_MONARCH_SELECTED id={} native={} job={} claim={} owner={} finished={} holders={}",
                        MonarchNativeAccess.identity(player).orElseThrow(),VesselRegistry.of(player).orElseThrow().id(),
                        (int)fixture.state().JOB,key,player.getUUID(),JobChangeQuestManager.isFinished(player),ledger.count(key));
                VesselManager.releaseClaim(player);
                var released=fixture.state().serializeNBT(player.registryAccess()).copy();
                VesselManager.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));select(player,vessel);
                helper.assertTrue(!MonarchNativeAccess.holdsClaim(server,player.getUUID(),key)&&HunterAdvancements.definition(player).isEmpty(),
                        "Explicit original claim release cannot be undone by lifecycle or a finished-quest replay");
                Alpha2NativeMonarchClaimsGameTests.unchanged(helper,player,released,before,"Explicit native release leaves no recreated claim or rewritten saved identity");
            }finally{
                ledger.release(player.getUUID());ledger.release(foreign);
                PowerPolicyServer.update(server,PowerPolicyServer.revision(server),priorPolicy);
            }
        }
        helper.assertTrue(before.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper))&&PowerPolicyServer.policy(server).equals(priorPolicy),
                "Configured candidate fixtures restore the original native claim ledger and explicit saved world policy");
        diskRejoin(helper,id,vessel,key);
        helper.assertTrue(before.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper))&&PowerPolicyServer.policy(server).equals(priorPolicy),
                "The independent disk rejoin releases only its own test claim");
        independent(helper,id,vessel,key);
        helper.assertTrue(before.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper))&&PowerPolicyServer.policy(server).equals(priorPolicy),
                "The independent path restores the prior claim ledger and policy");
        if(id.equals("iron_body")){
            elite(helper);
            helper.assertTrue(before.equals(Alpha2NativeMonarchClaimsGameTests.claims(helper))&&PowerPolicyServer.policy(server).equals(priorPolicy),
                    "The elite probe restores the native ledger and world policy");
        }
        helper.succeed();
    }
}
