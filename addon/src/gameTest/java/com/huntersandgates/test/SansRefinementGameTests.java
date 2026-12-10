package com.huntersandgates.test;

import com.huntersandgates.entity.*;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.SansSustainedProfiles.Mode;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansRefinementGameTests {
    private static TestHunters prepare(GameTestHelper h,PowerMastery mastery){
        var f=FormationGameTests.prepare(h,mastery);f.state().Level=100;f.state().prevLevel=100;
        PowerProfiles.ensureAwakening(f.player);PowerProfiles.ensureAwakening(f.player);
        f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
        f.player.getFoodData().setFoodLevel(10);f.player.getFoodData().setSaturation(0);return f;
    }
    private static PowerFormationEntity cast(GameTestHelper h,TestHunters f,Mode mode){
        h.assertTrue(SansSustainedProfiles.select(f.player,mode,true),"Actual original root and separate refinement qualification for "+mode);
        double before=HunterMana.current(f.player);int cost=HunterMana.cost(f.player,PowerAbilities.byId(mode.root).cost());
        var receipts=new ArrayList<NativeCastCommits.Receipt>();
        try(var watch=NativeCastCommits.observe(f.player,100,receipts::add).orElseThrow()){
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(mode.root).name());
        }
        var source=FormationGameTests.only(h,f.player);
        h.assertTrue(source.refinementMode()==mode&&source.fundedActive()&&source.renderAdmitted()
                &&receipts.size()==1&&receipts.getFirst().paidAmount()==cost&&HunterMana.current(f.player)==before-cost
                &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",mode.root),"One original native admission cost and cooldown fund only the chosen refinement");
        return source;
    }
    private static void close(TestHunters f,LivingEntity target){PowerCombat.clear(f.player);target.discard();f.close();}

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansrefinementgametests_57dec34ba9dd")
    public static void refinementAdmissionPreservesOriginalGateAndCanceledAllocationCostsNothing(GameTestHelper h){
        try(var f=prepare(h,PowerMastery.MASTER)){
            f.state().Level=40;f.state().prevLevel=40;
            h.assertTrue(!SansSustainedProfiles.select(f.player,Mode.ARMOR,true),"Earned legacy mastery alone does not acquire the new level45 profile");
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(Mode.ARMOR.root).name());
            var original=FormationGameTests.only(h,f.player);h.assertTrue(original.refinementMode()==Mode.NONE,"The original finite earned root remains usable at its unchanged gate");
            PowerCombat.clear(f.player);AbilityCooldowns.clear(f.player,"huntersgates",Mode.ARMOR.root);
            f.state().Level=100;f.state().prevLevel=100;f.state().MP=HunterMana.maximum(f.player);
            h.assertTrue(SansSustainedProfiles.select(f.player,Mode.ARMOR,true),"Separate new-profile qualification now exists");double before=HunterMana.current(f.player);int[] seen={0};
            Consumer<EntityJoinLevelEvent> cancel=event->{if(event.getEntity() instanceof PowerFormationEntity source&&source.ownedBy(f.player)){
                seen[0]++;source.tick();h.assertTrue(!source.fundedActive()&&!source.renderAdmitted(),"A pending source cannot activate itself inside world admission");event.setCanceled(true);
            }};
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,cancel);
            try{HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(Mode.ARMOR.root).name());}finally{NeoForge.EVENT_BUS.unregister(cancel);}
            h.assertTrue(seen[0]==1&&HunterMana.current(f.player)==before&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",Mode.ARMOR.root)
                    &&PowerCombat.activeConstructs(f.player)==0,"Failed native source allocation consumes neither money nor original cooldown");
        }h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=180,batch="class_job_sansrefinementgametests_0ad0ebbd57b0")
    public static void refinementArmorUsesActualMitigationNativeUpkeepAndOwnedCleanup(GameTestHelper h){
        var f=prepare(h,PowerMastery.MASTER);var target=FormationGameTests.enemy(h);
        try{
            var source=cast(h,f,Mode.ARMOR);double afterEntry=HunterMana.current(f.player);int upkeep=(int)Math.ceil(HunterMana.maximum(f.player)*.01);
            h.runAfterDelay(12,()->{
                float[] before={0},after={0};
                Consumer<LivingDamageEvent.Pre> prior=event->{if(event.getEntity()==f.player)before[0]=event.getNewDamage();};
                Consumer<LivingDamageEvent.Post> actual=event->{if(event.getEntity()==f.player)after[0]=event.getNewDamage();};
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGH,false,LivingDamageEvent.Pre.class,prior);
                NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,actual);
                try{f.player.invulnerableTime=0;f.player.hurt(target.damageSources().mobAttack(target),4);
                    h.assertTrue(before[0]>0&&Math.abs(after[0]-before[0]*.85)<.005,"The charged paid source reduces actual eligible native post-mitigation damage by15%");
                }finally{NeoForge.EVENT_BUS.unregister(prior);NeoForge.EVENT_BUS.unregister(actual);}
            });
            h.runAfterDelay(40,()->{var point=f.player.position().add(7,0,0);f.player.connection.teleport(point.x,point.y,point.z,0,0);});
            h.runAfterDelay(44,()->h.assertTrue(!source.isRemoved()&&source.position().distanceToSqr(f.player.getEyePosition())<.01,"A permitted native teleport reattaches the source on the actual owner tick; removed="+source.isRemoved()+", distance="+source.position().distanceTo(f.player.getEyePosition())));
            h.runAfterDelay(126,()->{
                try{
                    h.assertTrue(!source.isRemoved()&&source.fundedActive()&&HunterMana.current(f.player)==afterEntry-6*upkeep,"Sustained armor outlives its old finite duration while six native1%upkeep debits are paid");
                    int recovery=AbilityCooldowns.remainingTicks(f.player,"huntersgates",Mode.ARMOR.root);
                    h.assertTrue(SansSustainedProfiles.select(f.player,Mode.ARMOR,false)&&source.fundedActive(),"Selecting future finite casts does not rewrite the existing source");
                    double balance=HunterMana.current(f.player);h.assertTrue(source.releaseRefinement(f.player)&&source.isRemoved()&&HunterMana.current(f.player)==balance
                            &&AbilityCooldowns.remainingTicks(f.player,"huntersgates",Mode.ARMOR.root)==recovery,"Release neither refunds mana nor resets the original native clock");
                    close(f,target);h.succeed();
                }catch(RuntimeException|Error error){close(f,target);throw error;}
            });
        }catch(RuntimeException|Error error){close(f,target);throw error;}
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=110,batch="class_job_sansrefinementgametests_ee5e1e541f3e")
    public static void refinementGuardianPaysOnlyActualSupportedInterceptionsAndRespectsCadence(GameTestHelper h){
        var f=prepare(h,PowerMastery.MASTER);var target=FormationGameTests.enemy(h);var arrows=new ArrayList<Arrow>();
        try{
            var source=cast(h,f,Mode.GUARDIAN);double[] before={0};int price=(int)Math.ceil(HunterMana.maximum(f.player)*.02);
            h.runAfterDelay(25,()->{
                before[0]=HunterMana.current(f.player);var arrow=new Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(target);arrow.setNoGravity(true);
                arrow.setPos(f.player.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-.5);h.getLevel().addFreshEntity(arrow);arrows.add(arrow);
            });
            h.runAfterDelay(28,()->h.assertTrue(arrows.getFirst().isRemoved()&&source.interceptions()==1&&HunterMana.current(f.player)==before[0]-price,
                    "An actually approaching native hostile arrow is absorbed after one2%debit"));
            h.runAfterDelay(29,()->{
                before[0]=HunterMana.current(f.player);var arrow=new Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(target);arrow.setNoGravity(true);
                arrow.setPos(f.player.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-.5);h.getLevel().addFreshEntity(arrow);arrows.add(arrow);
            });
            h.runAfterDelay(31,()->{
                h.assertTrue(!arrows.getLast().isRemoved()&&source.interceptions()==1&&HunterMana.current(f.player)==before[0],"The same source cannot intercept or spend again inside forty real server ticks");arrows.getLast().discard();
            });
            h.runAfterDelay(71,()->{
                try{
                    target.setPos(f.player.position().add(0,0,1));f.player.invulnerableTime=0;float health=f.player.getHealth();double balance=HunterMana.current(f.player);
                    f.player.hurt(target.damageSources().mobAttack(target),4);
                    h.assertTrue(source.interceptions()==2&&f.player.getHealth()==health&&HunterMana.current(f.player)==balance-price,"A later native guardable melee strike spends its own2%interception");
                    h.assertTrue(target.getHealth()==target.getMaxHealth(),"The Guardian never emits a free damaging counter");
                    arrows.forEach(Entity::discard);close(f,target);h.succeed();
                }catch(RuntimeException|Error error){arrows.forEach(Entity::discard);close(f,target);throw error;}
            });
        }catch(RuntimeException|Error error){arrows.forEach(Entity::discard);close(f,target);throw error;}
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=130,batch="class_job_sansrefinementgametests_4195e26031ca")
    public static void refinementOrbitQuotesNativeTitanVolleyAndHasNoIdleDamage(GameTestHelper h){
        var f=prepare(h,PowerMastery.MASTER);var target=FormationGameTests.enemy(h);
        target.getAttribute(Attributes.ARMOR).setBaseValue(0);target.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
        try{
            h.assertTrue(SansBlasterProfiles.preferred(f.player,SansBlasterProfiles.Profile.TITAN),"Titan is actually owned");
            var source=cast(h,f,Mode.ORBIT);SansBlasterProfiles.preferred(f.player,SansBlasterProfiles.Profile.STANDARD);
            SansAutomaticControls.configure(f.player,null,true);
            h.runAfterDelay(30,()->{
                h.assertTrue(target.getHealth()==1000&&source.nodeCount()==8,"Eight orbiting skulls produce no automatic damage even with independent blaster offense enabled");
                double balance=HunterMana.current(f.player);int price=SansBlasterProfiles.weightedPrice((int)Math.ceil(HunterMana.maximum(f.player)*.05),2.75);
                h.assertTrue(source.refinementVolley(f.player)&&HunterMana.current(f.player)==balance-price,"The retained four-Titan composition pays its mean-weighted native Standard volley quote once");
                h.assertTrue(!source.refinementVolley(f.player),"Same-source follow-up cannot duplicate within eighty ticks");
            });
            h.runAfterDelay(70,()->h.assertTrue(target.getHealth()==1000,"Every paid Titan honors its longer charge rather than the later Standard preference"));
            h.runAfterDelay(86,()->{
                try{
                    double amount=1000-target.getHealth(),maximum=FormationGameTests.magicBudget(h,f,14,.08)*2.2;
                    h.assertTrue(amount>0&&amount<=maximum+.02,"Four actual rays divide one weighted original native exposure; actual="+amount+", max="+maximum);
                    h.assertTrue(!source.isRemoved()&&source.releaseRefinement(f.player)&&!source.refinementVolley(f.player),"Releasing sustained orbit revokes all delayed source actions");
                    close(f,target);h.succeed();
                }catch(RuntimeException|Error error){close(f,target);throw error;}
            });
        }catch(RuntimeException|Error error){close(f,target);throw error;}
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_sansrefinementgametests_2fb052e6e553")
    public static void refinementBoneVolleyUsesEightRealOwnedProjectilesAndFiniteDamage(GameTestHelper h){
        var f=prepare(h,PowerMastery.MASTER);var target=FormationGameTests.enemy(h);
        target.getAttribute(Attributes.ARMOR).setBaseValue(0);target.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
        try{
            var source=cast(h,f,Mode.BONE_BARRAGE);
            h.assertTrue(!SansAutomaticControls.bones(f.player),"Independent bone offense begins disabled");
            h.runAfterDelay(22,()->{
                h.assertTrue(target.getHealth()==1000,"Idle source never damages by moving a displayed bone");
                double before=HunterMana.current(f.player);int price=(int)Math.ceil(HunterMana.maximum(f.player)*.02);
                h.assertTrue(source.refinementVolley(f.player)&&HunterMana.current(f.player)==before-price,"One actual eight-bone volley spends native2%");
                var bones=h.getLevel().getEntitiesOfClass(PowerConstructEntity.class,f.player.getBoundingBox().inflate(20),bone->bone.ownedBy(f.player)&&bone.sourceAbility().equals(Mode.BONE_BARRAGE.root));
                h.assertTrue(bones.size()==8&&bones.stream().allMatch(bone->bone.kind()==PowerConstructEntity.BONE&&bone.getDeltaMovement().lengthSqr()>1),"All eight shots are real native moving bone constructs");
                h.assertTrue(!source.refinementVolley(f.player),"No second batch can exceed eight active launched bones");
            });
            h.runAfterDelay(42,()->{
                try{
                    double damage=1000-target.getHealth();h.assertTrue(damage>0&&damage<=PowerEngine.damage(f.player,5)+.02,"Confirmed projectile hits share one original source exposure; actual="+damage);
                    h.assertTrue(source.releaseRefinement(f.player),"Source can be released");
                    h.assertTrue(h.getLevel().getEntitiesOfClass(PowerConstructEntity.class,f.player.getBoundingBox().inflate(96),bone->bone.ownedBy(f.player)&&bone.sourceAbility().equals(Mode.BONE_BARRAGE.root)).isEmpty(),"Releasing the paid source removes every remaining owned launched bone");
                    close(f,target);h.succeed();
                }catch(RuntimeException|Error error){close(f,target);throw error;}
            });
        }catch(RuntimeException|Error error){close(f,target);throw error;}
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansrefinementgametests_7404fca61a90")
    public static void refinementLegionNeedsNewTranscendenceAndSharesTheExclusiveNativeStance(GameTestHelper h){
        var f=prepare(h,PowerMastery.TRANSCENDENT);var target=FormationGameTests.enemy(h);
        try{
            h.assertTrue(!SansSustainedProfiles.select(f.player,Mode.LEGION,true),"Old Transcendent mastery does not substitute for six certificates and the independent trial");
            SansQualificationFixture.newTranscendent(f.player);PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);
            var source=cast(h,f,Mode.LEGION);
            h.assertTrue(source.nodeCount()==8&&SansCombatStates.hasPaidActive(f.player)&&!SansAutomaticControls.blasters(f.player),"Eight paid Legion skulls occupy the shared stance channel without automatic offense");
            h.runAfterDelay(10,()->{
                h.assertTrue(target.getHealth()==1000,"The idle Legion cannot invent an offensive volley");
                HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("sans_soul_overdrive").name());
            });
            h.runAfterDelay(14,()->{
                try{
                    h.assertTrue(source.isRemoved()&&SansCombatStates.overdrive(f.player)&&AbilityCooldowns.remainingTicks(f.player,"huntersgates",Mode.LEGION.root)>760,
                            "A paid safe stance switch retires Legion while its original native recovery continues");
                    h.assertTrue(!SansSustainedProfiles.select(f.player,Mode.AUTHORITY,true)&&!SansCombatStates.authority(f.player),"New Transcendence never fabricates true native Authority");
                    close(f,target);h.succeed();
                }catch(RuntimeException|Error error){close(f,target);throw error;}
            });
        }catch(RuntimeException|Error error){close(f,target);throw error;}
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansrefinementgametests_5aee601ae1fe")
    public static void refinementTrueAuthorityCannotBeEnabledByAStoredPreference(GameTestHelper h){
        try(var f=prepare(h,PowerMastery.TRANSCENDENT)){
            SansQualificationFixture.newTranscendent(f.player);PowerProfiles.ensureAwakening(f.player);
            var persisted=f.player.getPersistentData().getCompound("PlayerPersisted");var preferences=new net.minecraft.nbt.CompoundTag();preferences.putBoolean("authority",true);
            persisted.put("huntersgates_sans_refinements_v1",preferences);f.player.getPersistentData().put("PlayerPersisted",persisted);
            var quote=SansSustainedProfiles.snapshot(f.player,PowerCatalog.get().abilities().get(Mode.AUTHORITY.root));
            h.assertTrue(quote.admissionPercent()==18&&quote.minimumCooldownTicks()==1800&&quote.lifetimeTicks()==400&&!quote.eligible(f.player),"The explicit finite Authority profile retains its authored quote and genuine native entitlement boundary");
            double mana=HunterMana.current(f.player);HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(Mode.AUTHORITY.root).name());
            h.assertTrue(HunterMana.current(f.player)==mana&&!SansCombatStates.authority(f.player)&&PowerCombat.activeConstructs(f.player)==0
                    &&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",Mode.AUTHORITY.root),"A forged preference creates no bonus, attacks, debit or recovery");
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansrefinementgametests_6ba92bc327ca")
    public static void refinementSharedAdmissionDeniesFifthSourceBeforeDebitAndReleasesCapacity(GameTestHelper h){
        try(var f=prepare(h,PowerMastery.MASTER)){
            for(var mode:List.of(Mode.ARMOR,Mode.GUARDIAN,Mode.ORBIT,Mode.BONE_BARRAGE)){
                h.assertTrue(SansSustainedProfiles.select(f.player,mode,true),"Each independently owned refinement is available");
                f.state().MP=HunterMana.maximum(f.player);double before=HunterMana.current(f.player);int price=HunterMana.cost(f.player,PowerAbilities.byId(mode.root).cost());
                HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(mode.root).name());
                h.assertTrue(HunterMana.current(f.player)==before-price,"Each of the first four distinct native cast groups really pays");
            }
            h.assertTrue(PowerCombat.activeConstructs(f.player)==4,"Four actually paid original-root sources are retained");
            h.assertTrue(SansBlasterProfiles.preferred(f.player,SansBlasterProfiles.Profile.PHANTOM),"The fifth original skill opts into a new profile");
            f.state().MP=HunterMana.maximum(f.player);double before=HunterMana.current(f.player);String id="gaster_blaster";
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());
            h.assertTrue(HunterMana.current(f.player)==before&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id)&&PowerCombat.activeConstructs(f.player)==4,
                    "An over-cap new cast creates no debit, cooldown or leaked allocation");
            var armor=h.getLevel().getEntitiesOfClass(PowerFormationEntity.class,f.player.getBoundingBox().inflate(8),source->source.ownedBy(f.player)&&source.refinementMode()==Mode.ARMOR).getFirst();
            h.assertTrue(armor.releaseRefinement(f.player),"Releasing one actual source releases its reserved native cast group");
            int price=SansBlasterProfiles.weightedPrice(HunterMana.cost(f.player,PowerAbilities.byId(id).cost()),.70);
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());
            h.assertTrue(HunterMana.current(f.player)==before-price&&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id)&&PowerCombat.activeConstructs(f.player)==4,
                    "The same rejected skill can then admit exactly once through the freed capacity");
            PowerCombat.clear(f.player);h.assertTrue(PowerCombat.activeConstructs(f.player)==0,"All active and pending reservations follow source cleanup");
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_sansrefinementgametests_417641a3907b")
    public static void refinementWarningsBelongOnlyToPaidShotsAndKeepTheirNativeGeneration(GameTestHelper h){
        var f=prepare(h,PowerMastery.MASTER);var viewer=TestHunters.opposing(h);var target=FormationGameTests.enemy(h);
        Runnable cleanup=()->{PowerCombat.clear(f.player);viewer.close();close(f,target);};
        try{
            h.getLevel().addNewPlayer(viewer.player);viewer.player.setNoGravity(true);viewer.player.setPos(f.player.position().add(8,0,0));
            viewer.drainOutboundPackets();var source=cast(h,f,Mode.ORBIT);var generations=new HashMap<Integer,Long>();
            h.runAfterDelay(30,()->{
                try{
                    h.assertTrue(refinementFrames(viewer,source).stream().allMatch(frame->frame.nodes().isEmpty()),"Unfired idle skulls do not advertise fake charging or damaging rays");
                    double balance=HunterMana.current(f.player);h.assertTrue(source.refinementVolley(f.player)
                            &&HunterMana.current(f.player)==balance-Math.ceil(HunterMana.maximum(f.player)*.05),"A real native follow-up debit funds the four visible shot warnings");
                }catch(RuntimeException|Error error){cleanup.run();throw error;}
            });
            h.runAfterDelay(35,()->{
                try{
                    var frames=refinementFrames(viewer,source).stream().filter(frame->!frame.nodes().isEmpty()).toList();
                    h.assertTrue(!frames.isEmpty(),"An actual native audience receives the paid source's charging geometry");
                    var frame=frames.getLast();h.assertTrue(frame.nodes().size()==4&&frame.owner().equals(f.player.getUUID()),"Only the four paid slots are included in the owner-attributed warning");
                    for(var node:frame.nodes()){
                        h.assertTrue(node.age()<node.charge()&&node.length()==0&&node.previewLength()>0,"The native packet records actual charging, clipped future ray geometry");
                        generations.put(node.slot(),frame.tick()-node.age());
                    }
                }catch(RuntimeException|Error error){cleanup.run();throw error;}
            });
            h.runAfterDelay(43,()->{
                try{
                    var frame=refinementFrames(viewer,source).stream().filter(value->!value.nodes().isEmpty()).reduce((a,b)->b).orElseThrow();
                    h.assertTrue(frame.nodes().stream().allMatch(node->Objects.equals(generations.get(node.slot()),frame.tick()-node.age())),
                            "Refreshes preserve the actual birth tick of each paid shot rather than resetting remote warning history");
                    h.assertTrue(source.releaseRefinement(f.player),"Owned refinement release succeeds");
                    h.assertTrue(refinementFrames(viewer,source).stream().anyMatch(value->value.nodes().isEmpty()),"Source removal sends the actual audience its bounded empty cleanup frame");
                    cleanup.run();h.succeed();
                }catch(RuntimeException|Error error){cleanup.run();throw error;}
            });
        }catch(RuntimeException|Error error){cleanup.run();throw error;}
    }
    private static List<SansRemoteCues.Snapshot> refinementFrames(TestHunters viewer,PowerFormationEntity source){
        return viewer.drainOutboundPackets().stream().filter(packet->packet instanceof ClientboundCustomPayloadPacket payload
                &&payload.payload() instanceof SansRemoteCues.Snapshot frame&&frame.source().equals(source.getUUID()))
                .map(packet->(SansRemoteCues.Snapshot)((ClientboundCustomPayloadPacket)packet).payload()).toList();
    }
}
