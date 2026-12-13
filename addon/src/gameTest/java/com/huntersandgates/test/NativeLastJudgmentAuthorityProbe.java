package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.util.VesselClaimSavedData;

/** Continues only the actual native victory actor. No fixture can install the
 * required certificate, grant the newly available roots or fund their sources. */
final class NativeLastJudgmentAuthorityProbe implements AutoCloseable {
    private final GameTestHelper helper;
    private final NativeLastJudgmentFixtures fixture;
    private final List<Zombie> targets=new ArrayList<>();
    private final List<FamilyExecution.PaidDamage> damage=new ArrayList<>();
    private final List<NativeCastCommits.Receipt> children=new ArrayList<>();
    private FamilyDamageObservations.Subscription observation;
    private NativeCastCommits.Subscription childWatch;
    private Vec3 anchor,domainAnchor,gateAnchor,componentHome;
    private float componentYaw,componentPitch;
    private UUID gateSource,manifestationSource;
    private RangedAuthorityController.Observation domain,gate;
    private RangedManifestationController.Observation manifestation;
    private int age,step,gateAt;
    private double domainEntry,gateEntry,manifestationEntry;
    private boolean closed,completed,sitePrepared;
    private final long observationStartedNanos=System.nanoTime();
    private final int observationStartedNativeTick;
    private int gateObservedAge=-1,gateObservedNativeTick=-1,lastPresentGateAge=-1,lastPresentGateNativeTick=-1;
    private RangedAuthorityController.Observation lastPresentGate;
    private boolean failureObserved;

    NativeLastJudgmentAuthorityProbe(GameTestHelper helper,NativeLastJudgmentFixtures fixture){
        this.helper=helper;this.fixture=fixture;
        observationStartedNativeTick=fixture.player.server.getTickCount();
        helper.assertTrue(fixture.returned()&&RangedLastJudgmentQualification.earnedStage(fixture.player)
                        .filter(stage->stage==AuthorityLedger.Stage.PARTIAL).isPresent(),
                "Only the original paid native victory and durable returned Partial actor may enter the positive Authority component");
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){close();}
            public void testAddedForRerun(GameTestInfo before,GameTestInfo after,GameTestRunner runner){close();}
        });
    }

    boolean tick(){
        try{return tickControls();}
        catch(RuntimeException|Error failure){
            try{observeStep3Failure();}catch(RuntimeException|Error unavailable){failure.addSuppressed(unavailable);}
            throw failure;
        }
    }
    private boolean tickControls(){
        if(completed)return true;
        helper.assertTrue(!closed&&++age<=600&&fixture.player.isAlive(),
                "Actual returned player must remain alive and finish bounded native Authority controls; step="+step);
        var player=fixture.player;
        helper.assertTrue(RangedLastJudgmentQualification.earnedStage(player).orElse(null)==AuthorityLedger.Stage.PARTIAL,
                "Paid territory does not promote Partial inheritance to Complete or God");
        HunterClassAccess.ensurePlayer(player);
        if(step==0){
            if(!learned(RangedLegacyRoutes.Destination.JUDGMENT_HALL.canonicalRoot)
                    ||!learned(RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT.canonicalRoot)
                    ||!learned(RangedManifestationRules.ROOT))return false;
            if(!sitePrepared){checkTrialReadout();prepareComponentSite();return false;}
            if(player.isChangingDimension()||!componentSiteReady())return false;
            for(int i=0;i<2;i++){
                var enemy=new Husk(EntityType.HUSK,player.serverLevel());enemy.setPos(anchor.add(i==0?-.7:.7,0,6+i));
                enemy.setTarget(player);enemy.setPersistenceRequired();
                helper.assertTrue(player.serverLevel().addFreshEntity(enemy)&&!enemy.isNoAi()&&!enemy.noPhysics&&!enemy.isInvulnerable(),
                        "Actual positive territory target keeps native hostile AI, physics and vulnerability");targets.add(enemy);
            }
            faceTargets();
            observation=FamilyDamageObservations.open(player,
                    ()->!closed&&RangedLastJudgmentQualification.hasInitialAuthority(player),targets::contains,damage::add).orElseThrow();
            manifestationEntry=cast(RangedManifestationRules.ROOT);step=1;return false;
        }
        if(step==1){
            manifestation=RangedManifestationController.observe(player).orElse(null);if(manifestation==null)return false;
            manifestationSource=manifestation.source();
            helper.assertTrue(manifestation.active()&&manifestation.entryPaid()==manifestationEntry
                            &&RangedManifestationController.observedIntensity(player).orElse(null)==RangedManifestationRules.Intensity.MEDIUM,
                    "Actual returned Partial pays for Medium; no Complete or Full source is fabricated");
            domainAnchor=player.position();domainEntry=cast(RangedLegacyRoutes.Destination.JUDGMENT_HALL.canonicalRoot);step=2;return false;
        }
        if(step==2){
            domain=RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.DOMAIN).orElse(null);
            if(domain==null||domain.upkeepPayments()<1)return false;
            helper.assertTrue(domain.active()&&domain.anchor().equals(domainAnchor)&&domain.radius()==16&&domain.entryMana()==domainEntry
                            &&domain.upkeepMana()>0&&domain.paidWaves()==0,
                    "Anchored Partial Judgment Hall retains its actual entry and continuing native payments, without passive attacks");
            manifestation=RangedManifestationController.observe(player).orElseThrow();
            helper.assertTrue(manifestation.active()&&manifestation.source().equals(manifestationSource)
                            &&manifestation.continuingPayments()>0&&manifestation.continuingMana()>0
                            &&RangedManifestationController.observedIntensity(player).orElse(null)==RangedManifestationRules.Intensity.MEDIUM,
                    "The original Medium source has actually renewed through native payment before territory work");
            helper.assertTrue(targets.stream().allMatch(t->t.getHealth()==t.getMaxHealth())&&damage.isEmpty(),
                    "Manifestation and Domain alone cannot deal unavoidable passive damage");
            var target=targets.stream().filter(t->RangedAuthorityController.gravityMultiplier(player,t)>1).findFirst().orElse(null);
            helper.assertTrue(target!=null&&RangedAuthorityController.gravityMultiplier(player,target)<=1.5,
                    "A real paid perceived hostile receives one bounded additive gravity contribution");
            var tier=RangedAuthorityController.paidHallTier(player);
            helper.assertTrue(tier>=1&&tier<=3
                            &&Math.abs(RangedAuthorityController.karmaMultiplier(player,target)-(1+.1*tier))<1e-9,
                    "The renewed Hall only enhances marks at its actual paid tier for the original observed hostile");
            faceTargets();gateAnchor=player.position();rejectDepartedGateTargets();gateEntry=cast(RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT.canonicalRoot);
            childWatch=NativeCastCommits.observe(player,200,()->!closed&&RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.GATE)
                    .filter(source->source.active()&&(gateSource==null||source.source().equals(gateSource))).isPresent(),receipt->{
                var route=RangedLegacyRoutes.route(receipt.ability().id()).orElse(null);
                if(route!=null&&(route.destination()==RangedLegacyRoutes.Destination.GASTER_DOMINION
                        ||route.destination()==RangedLegacyRoutes.Destination.BONE_DOMINION))children.add(receipt);
            }).orElseThrow();
            gateAt=age;step=3;return false;
        }
        if(step==3){
            gate=RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.GATE).orElse(null);
            gateObservedAge=age;gateObservedNativeTick=player.server.getTickCount();
            if(gate!=null){lastPresentGate=gate;lastPresentGateAge=age;lastPresentGateNativeTick=gateObservedNativeTick;}
            if(gate!=null&&gateSource==null)gateSource=gate.source();
            if(gate!=null)helper.assertTrue(gate.source().equals(gateSource)&&gate.anchor().equals(gateAnchor)&&gate.radius()==32&&gate.entryMana()==gateEntry
                            &&gate.paidWaves()<=10,"The finite actual Gate keeps its bounded anchor and original entry debit");
            if(gate==null||!gate.active()||gate.paidWaves()<1||damage.isEmpty())return false;
            helper.assertTrue(children.size()==gate.paidWaves()&&children.stream().allMatch(receipt->
                            receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&receipt.paidAmount()>0
                                    &&gate.nativeWaveInvocations().contains(receipt.eventId()))
                            &&children.stream().mapToLong(NativeCastCommits.Receipt::paidAmount).sum()==gate.waveMana(),
                    "Every new observed child receipt belongs to this exact currently active Gate's original native invocation list");
            var invocations=children.stream().map(NativeCastCommits.Receipt::eventId).collect(java.util.stream.Collectors.toSet());
            helper.assertTrue(gate.waveMana()>0&&damage.stream().allMatch(fact->fact.actor()==player&&targets.contains(fact.originalTarget())
                            &&fact.entryManaPaid()>0&&fact.actualHealthAndAbsorptionLost()>0
                            &&invocations.contains(fact.nativeInvocation())
                            &&fact.manifestation().filter(boost->boost.source().equals(manifestationSource)
                                    &&boost.maximumNativeDamage()==RangedManifestationRules.enhancedDamage(fact.originalAllocatedDamage(),RangedManifestationRules.Intensity.MEDIUM)).isPresent()
                            &&RangedLegacyRoutes.route(fact.abilityId()).filter(route->route.destination()==RangedLegacyRoutes.Destination.GASTER_DOMINION
                                    ||route.destination()==RangedLegacyRoutes.Destination.BONE_DOMINION).isPresent())
                            &&damage.stream().map(FamilyExecution.PaidDamage::event).distinct().count()==damage.size(),
                    "A Gate child actually pays through an original learned attack and deals distinct native attributed damage");
            // Existing finite attacks may finish; their paid source is never
            // converted to a free continuing Gate after ordinary dismissal.
            helper.assertTrue(RangedAuthorityController.dismiss(player,RangedAuthorityRules.Mode.GATE)
                            &&RangedAuthorityController.dismiss(player,RangedAuthorityRules.Mode.DOMAIN)
                            &&RangedManifestationController.dismiss(player),"Original player dismisses the exact active paid sources");
            helper.assertTrue(RangedAuthorityController.paidHallTier(player)==0
                            &&targets.stream().allMatch(body->RangedAuthorityController.karmaMultiplier(player,body)==1),
                    "Dismissed Hall can no longer lend angles or mark bonuses");
            helper.assertTrue(RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.GATE).isEmpty()
                            &&RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.DOMAIN).isEmpty()
                            &&RangedManifestationController.observedIntensity(player).isEmpty()
                            &&RangedAuthorityController.gravityMultiplier(player,targets.getFirst())==1,
                    "Dismissed original sources retain no Authority assist, capacity bonus or autonomous wave permission");
            var report=new LinkedHashMap<String,Object>(Map.of(
                    "owner",player.getStringUUID(),"stage","PARTIAL","manifestation","MEDIUM",
                    "manifestation_entry_mana",manifestationEntry,"domain_entry_mana",domainEntry,"domain_upkeep_mana",domain.upkeepMana(),
                    "gate_entry_mana",gateEntry,"gate_wave_mana",gate.waveMana(),"actual_paid_hits",damage.size(),
                    "observed_gate_ticks",age-gateAt));
            report.put("scope","post_return_paid_authority_component_not_ordinary_travel");
            report.put("original_return_position",componentHome.toString());report.put("declared_component_position",anchor.toString());
            report.put("component_territory_loaded",componentSiteReady());
            returnFromComponentSite();
            System.out.println("HG_LAST_JUDGMENT_AUTHORITY_RESULT "+new com.google.gson.Gson().toJson(report));
            completed=true;close();return true;
        }
        return false;
    }
    /** One failure-only snapshot before cleanup. Existing Gate queries are
     * cached with their observation times; they are never replayed as proof. */
    private void observeStep3Failure(){
        if(step!=3||failureObserved)return;failureObserved=true;
        var player=fixture.player;var level=player.serverLevel();
        int nativeTick=player.server.getTickCount();
        var row=new LinkedHashMap<String,Object>();
        row.put("scope","original_post_return_authority_step3_before_cleanup");
        row.put("owner",player.getStringUUID());row.put("age",age);row.put("step",step);row.put("gate_started_age",gateAt);
        row.put("native_tick",nativeTick);row.put("elapsed_native_ticks",nativeTick-observationStartedNativeTick);
        row.put("elapsed_monotonic_nanos",System.nanoTime()-observationStartedNanos);
        row.put("dimension",level.dimension().location().toString());row.put("actor_health",player.getHealth());
        row.put("actor_position",player.position());row.put("gate_source",gateSource);row.put("manifestation_source",manifestationSource);
        row.put("gate_observed_age",gateObservedAge);row.put("gate_observed_native_tick",gateObservedNativeTick);
        row.put("gate_present_at_last_query",gate!=null);row.put("gate_at_last_query",gate);
        row.put("last_present_gate_age",lastPresentGateAge);row.put("last_present_gate_native_tick",lastPresentGateNativeTick);
        row.put("last_present_gate",lastPresentGate);row.put("child_receipts",children.size());row.put("paid_damage_facts",damage.size());
        row.put("child_invocations",children.stream().limit(10).map(NativeCastCommits.Receipt::eventId).toList());
        row.put("damage_invocations",damage.stream().limit(10).map(FamilyExecution.PaidDamage::nativeInvocation).toList());
        row.put("gaster_clock",TestHunters.observeNativeAbilityClock(player,"gaster_blaster"));
        row.put("bone_clock",TestHunters.observeNativeAbilityClock(player,"bone_barrage"));
        var bodies=new ArrayList<Map<String,Object>>();
        for(var body:targets.stream().limit(2).toList()){
            var facts=new LinkedHashMap<String,Object>();var reason=body.getRemovalReason();var bodyLevel=body.level();
            facts.put("id",body.getStringUUID());facts.put("native_entity_id",body.getId());facts.put("native_ticks",body.tickCount);
            facts.put("position",body.position());facts.put("health",body.getHealth());facts.put("maximum_health",body.getMaxHealth());
            facts.put("alive",body.isAlive());facts.put("removed",body.isRemoved());facts.put("removal_reason",reason==null?"none":reason.name());
            facts.put("dimension",bodyLevel.dimension().location().toString());facts.put("same_world_as_actor",bodyLevel==level);
            if(bodyLevel instanceof net.minecraft.server.level.ServerLevel bodyWorld){
                facts.put("loaded_uuid_lookup_same_body",bodyWorld.getEntity(body.getUUID())==body);
                facts.put("position_entity_ticking",bodyWorld.isPositionEntityTicking(body.blockPosition()));
            }else facts.put("native_world_observation","unavailable_non_server_world");
            bodies.add(facts);
        }
        row.put("original_targets",bodies);row.put("limits",Map.of("rows",1,"targets",2,"child_invocations",10,"damage_invocations",10));
        System.out.println("HG_LAST_JUDGMENT_AUTHORITY_FAILURE "+new com.google.gson.Gson().toJson(row));
    }
    /** This is an explicitly arranged post-return component, after the real
     * fight/return assertions. The ordinary seed can place a GameTest home at
     * Y=-57, below the legal full territory volume. Keep that original home and
     * native receipt intact; place only this disposable combat floor at a valid
     * height and return the same actor afterward. No resource or history reset. */
    private void prepareComponentSite(){
        var player=fixture.player;var world=player.serverLevel();
        helper.assertTrue(fixture.returned()&&world==player.server.overworld(),"The original completed return precedes component arrangement");
        componentHome=player.position();componentYaw=player.getYRot();componentPitch=player.getXRot();
        double y=Math.ceil(Math.max(world.getMinBuildHeight()+16,Math.min(world.getMaxBuildHeight()-16,componentHome.y)));
        anchor=new Vec3(componentHome.x,y,componentHome.z);
        var bounds=componentBounds(anchor);
        helper.assertTrue(bounds.minY>=world.getMinBuildHeight()&&bounds.maxY<=world.getMaxBuildHeight()
                        &&world.getWorldBorder().isWithinBounds(bounds),"Full Domain and Gate volume lies inside the original native world");
        int minX=SectionPos.blockToSectionCoord((int)Math.floor(bounds.minX)),maxX=SectionPos.blockToSectionCoord((int)Math.floor(bounds.maxX));
        int minZ=SectionPos.blockToSectionCoord((int)Math.floor(bounds.minZ)),maxZ=SectionPos.blockToSectionCoord((int)Math.floor(bounds.maxZ));
        helper.assertTrue((maxX-minX+1)*(maxZ-minZ+1)<=25,"Only the bounded original Gate territory chunks may be prepared");
        var inventory=player.getInventory().save(new ListTag());double mana=HunterMana.current(player);float health=player.getHealth();
        var session=PowerCombat.castSession(player);var ledger=PowerPolicyServer.authorityLedger(player.server);
        var claims=VesselClaimSavedData.get(world).save(new CompoundTag(),player.server.registryAccess()).copy();
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)world.getChunk(x,z);
        // The same small disposable floor/air arrangement as before, at a
        // supported height. Production Authority still never writes terrain.
        var origin=BlockPos.containing(anchor);
        for(int x=-2;x<=2;x++)for(int z=-1;z<=8;z++){
            world.setBlockAndUpdate(origin.offset(x,-1,z),Blocks.STONE.defaultBlockState());
            for(int height=0;height<3;height++)world.setBlockAndUpdate(origin.offset(x,height,z),Blocks.AIR.defaultBlockState());
        }
        player.teleportTo(world,anchor.x,anchor.y,anchor.z,componentYaw,componentPitch);
        helper.assertTrue(player.getHealth()==health&&HunterMana.current(player)==mana
                        &&inventory.equals(player.getInventory().save(new ListTag()))&&PowerCombat.isCurrentSession(player,session)
                        &&PowerPolicyServer.authorityLedger(player.server)==ledger
                        &&claims.equals(VesselClaimSavedData.get(world).save(new CompoundTag(),player.server.registryAccess())),
                "Declared component placement preserves the exact actual resources, inventory, session, claims and earned history");
        sitePrepared=true;
        helper.assertTrue(componentSiteReady(),"The supported actor and all original territory chunks are actually ready before paid input");
    }
    private static AABB componentBounds(Vec3 center){
        int radius=RangedAuthorityRules.radius(RangedAuthorityRules.Mode.GATE,AuthorityLedger.Stage.PARTIAL);
        return new AABB(center.x-radius,center.y-8,center.z-radius,center.x+radius,center.y+12,center.z+radius);
    }
    private boolean componentSiteReady(){
        if(!sitePrepared||anchor==null)return false;
        var player=fixture.player;var world=player.serverLevel();var bounds=componentBounds(player.position());
        if(world!=player.server.overworld()||bounds.minY<world.getMinBuildHeight()||bounds.maxY>world.getMaxBuildHeight()
                ||!world.getWorldBorder().isWithinBounds(bounds)||!PowerCombat.hasLoadedBlockSupport(world,player))return false;
        int minX=SectionPos.blockToSectionCoord((int)Math.floor(bounds.minX)),maxX=SectionPos.blockToSectionCoord((int)Math.floor(bounds.maxX));
        int minZ=SectionPos.blockToSectionCoord((int)Math.floor(bounds.minZ)),maxZ=SectionPos.blockToSectionCoord((int)Math.floor(bounds.maxZ));
        if((maxX-minX+1)*(maxZ-minZ+1)>25)return false;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)if(world.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }
    private void returnFromComponentSite(){
        var player=fixture.player;double mana=HunterMana.current(player);float health=player.getHealth();
        var inventory=player.getInventory().save(new ListTag());var session=PowerCombat.castSession(player);
        helper.assertTrue(componentHome!=null&&player.isAlive()&&!player.isRemoved(),"Only the same live completed component actor returns");
        player.teleportTo(player.server.overworld(),componentHome.x,componentHome.y,componentHome.z,componentYaw,componentPitch);
        helper.assertTrue(fixture.returned()&&player.getHealth()==health&&HunterMana.current(player)==mana
                        &&inventory.equals(player.getInventory().save(new ListTag()))&&PowerCombat.isCurrentSession(player,session),
                "Explicit component travel restores only the original position, never resources, cooldowns or a cast session");
    }
    private boolean learned(String root){return HunterSkills.hasLearned(fixture.player,PowerCatalog.get().abilities().get(root).name());}
    private void faceTargets(){
        var player=fixture.player;var target=targets.stream().filter(Zombie::isAlive).findFirst().orElseThrow();
        var direction=target.getEyePosition().subtract(player.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(direction.y,Math.sqrt(direction.x*direction.x+direction.z*direction.z)));
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,player.onGround()));
    }
    private void checkTrialReadout(){
        var player=fixture.player;
        double mana=HunterMana.current(player);
        var position=player.position();
        var history=PowerPolicyServer.lastJudgmentInheritance(player.server,player.getUUID()).orElseThrow();
        var lines=new ArrayList<String>();
        var output=new net.minecraft.commands.CommandSource(){
            @Override public void sendSystemMessage(net.minecraft.network.chat.Component message){lines.add(message.getString());}
            @Override public boolean acceptsSuccess(){return true;}
            @Override public boolean acceptsFailure(){return true;}
            @Override public boolean shouldInformAdmins(){return false;}
        };
        try{
            var source=player.createCommandSourceStack().withPermission(0).withSource(output);
            helper.assertTrue(player.server.getCommands().getDispatcher().execute("hunterjudgment trials",source)==1
                            &&lines.size()==5&&lines.get(0).contains("Soul Warden")&&lines.get(1).contains("Last Judgment")
                            &&lines.get(2).contains("Beyond the Sovereign")&&lines.get(3).contains("Divine Qualification")
                            &&lines.getLast().equals(RangedCompletionAchievements.status(player))
                            &&lines.getLast().contains("Complete Authority progress"),
                    "Ordinary returned player sees the actual Partial achievements and four ordered trials: "+lines);
        }catch(com.mojang.brigadier.exceptions.CommandSyntaxException exception){
            throw new AssertionError("Ordinary trial readout unavailable",exception);
        }
        helper.assertTrue(HunterMana.current(player)==mana&&player.position().equals(position)
                        &&PowerPolicyServer.lastJudgmentInheritance(player.server,player.getUUID()).orElse(null)==history
                        &&RangedLastJudgmentQualification.earnedStage(player).orElse(null)==AuthorityLedger.Stage.PARTIAL,
                "Trial readout preserves native return, mana, position and Partial Authority");
    }

    /** Controlled stale-plan test only. Move the two original fixture hostiles out of
     * the vertical footprint during admission, then restore them before ordinary combat. */
    private void rejectDepartedGateTargets(){
        var player=fixture.player;
        var root=RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT.canonicalRoot;
        var ability=PowerCatalog.get().abilities().get(root);
        var original=targets.stream().map(Zombie::position).toList();
        double before=HunterMana.current(player);
        var joined=new ArrayList<RangedAuthorityController>();
        var receipts=new ArrayList<NativeCastCommits.Receipt>();
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> move=event->{
            if(event.getEntity() instanceof RangedAuthorityController gate&&gate.ownedBy(player)&&root.equals(gate.sourceAbility())){
                joined.add(gate);
                for(var body:targets)body.setPos(body.getX(),gateAnchor.y+15,body.getZ());
            }
        };
        var watch=NativeCastCommits.observe(player,1,()->!closed,receipts::add).orElseThrow();
        var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,move);
        try{HunterAbilityRegistry.cast(player,ability.name());}
        finally{
            bus.unregister(move);watch.close();
            for(int i=0;i<targets.size();i++)targets.get(i).setPos(original.get(i));
        }
        int cooldown=net.solocraft.api.AbilityCooldowns.remainingTicks(player,"huntersgates",root);
        helper.assertTrue(joined.size()==1&&joined.getFirst().isRemoved()&&receipts.isEmpty()
                        &&HunterMana.current(player)==before&&cooldown==0
                        &&RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.GATE).isEmpty()
                        &&RangedAuthorityController.observe(player,RangedAuthorityRules.Mode.DOMAIN)
                            .filter(current->current.active()&&current.source().equals(domain.source())).isPresent(),
                "Departed Gate targets must veto payment without disturbing the paid Hall. Joins="+joined.size()
                        +" receipts="+receipts.size()+" debit="+(before-HunterMana.current(player))+" cooldown="+cooldown);
    }

    private int cast(String root){
        var player=fixture.player;var ability=PowerCatalog.get().abilities().get(root);
        helper.assertTrue(ability!=null&&HunterSkills.hasLearned(player,ability.name()),"Only the original owner-learned root can be invoked: "+root);
        var paid=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(player);
        var watch=NativeCastCommits.observe(player,1,()->RangedLastJudgmentQualification.hasInitialAuthority(player),paid::add).orElseThrow();
        try{HunterAbilityRegistry.cast(player,ability.name());}finally{watch.close();}
        helper.assertTrue(paid.size()==1&&paid.getFirst().ability()==ability&&paid.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                        &&paid.getFirst().paidAmount()>0&&before-HunterMana.current(player)==paid.getFirst().paidAmount(),
                "Recognized input is insufficient; actual exact native debit and original paid receipt required for "+root
                        +"; nativeTick="+player.server.getTickCount()+" step="+step+" receipts="+paid.size()
                        +" manaBefore="+before+" manaAfter="+HunterMana.current(player)+" territoryReady="+componentSiteReady()
                        +" position="+player.position());
        return paid.getFirst().paidAmount();
    }
    @Override public void close(){
        if(closed)return;closed=true;
        if(childWatch!=null)childWatch.close();
        if(observation!=null)observation.close();
        for(var mode:RangedAuthorityRules.Mode.values())RangedAuthorityController.dismiss(fixture.player,mode);
        RangedManifestationController.dismiss(fixture.player);targets.forEach(Zombie::discard);
    }
}
