package com.huntersandgates.test;

import com.huntersandgates.families.sans.ColossusBody;
import com.huntersandgates.families.sans.ColossusCombatController;
import com.huntersandgates.families.sans.ColossusLeaseAnchor;
import com.huntersandgates.families.sans.ColossusRecovery;
import com.huntersandgates.families.sans.ColossusRecoveryStore;
import com.huntersandgates.families.sans.ColossusRoster;
import com.huntersandgates.families.sans.ColossusSessions;
import com.huntersandgates.families.sans.ColossusSkillRules;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.init.SololevelingModItems;

/**
 * Scripted two-body native encounters. Only the already-earned second-slot prerequisite is seeded.
 * Slot three comes from production damage/upkeep events over real game ticks, not submitted receipts.
 * These deliberately spawned encounters are not a natural-world or crowded-balance playthrough.
 */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusDualMasteryNativeGameTests {
    private static final int SECOND_CAST=620,COMBAT_START=660,FINAL_TICK=3260;

    @GameTest(template="formation_arena",batch="class_job_thirdslotrequirestworealpaidcombatsourcesandnativeconsumedmanapotions",setupTicks=4,timeoutTicks=3340)
    public static void thirdSlotRequiresTwoRealPaidCombatSourcesAndNativeConsumedManaPotions(GameTestHelper h){
        var encounter=new Encounter(h);
        try{
            encounter.prepare();encounter.startPair();
            for(int at=10;at<=FINAL_TICK;at+=10)encounter.later(at,encounter::maintainNativeMana);
            for(int at=COMBAT_START;at<=FINAL_TICK;at+=160)encounter.later(at,encounter::spawnEncounters);
            encounter.later(COMBAT_START+500,()->{
                var progress=encounter.progress();
                h.assertTrue(progress[0]>=8&&progress[1]>=8&&progress[0]<120&&progress[1]<120,
                        "Both actual sources must acquire independent partial paid combat time: "+encounter.status());
                // This interim checkpoint establishes independent real combat, not the completed two-minute objective.
                encounter.assertObservedCombat(1,2,2);
            });
            encounter.later(COMBAT_START+2300,()->{
                h.assertTrue(ColossusSessions.earnedLimit(encounter.f.player)==2,
                        "Less than 120 actual paid combat seconds per source must not certify slot three");
                var progress=encounter.progress();
                h.assertTrue(progress[0]>=100&&progress[1]>=100&&progress[0]<120&&progress[1]<120,
                        "Two-source challenge must retain actual individual paid progress before completion: "+encounter.status());
                encounter.assertObservedCombat(5,20,5);
            });
            encounter.later(FINAL_TICK,()->{
                encounter.assertSamePair();encounter.assertObservedCombat(5,20,5);
                h.assertTrue(ColossusSessions.earnedLimit(encounter.f.player)==3,
                        "Two live sources, 120 paid combat seconds each, 20 hits and 5 hostiles must earn slot three: "+encounter.status());
                var saved=ColossusRoster.decode(encounter.f.player.getData(ColossusRecoveryStore.STATE)).orElseThrow();
                h.assertTrue(saved.earned()==3&&encounter.anchors().size()==2,
                        "The new certificate must persist without admitting a free third source");
                h.assertTrue(encounter.consumed>=2&&encounter.consumed<=4&&encounter.potionCount()==4-encounter.consumed,
                        "Sustained dual combat must use and deplete the explicitly supplied native consumables");
                double nativeSpent=encounter.maximum+encounter.restored-HunterMana.current(encounter.f.player);
                h.assertTrue(nativeSpent>=2L*ColossusSkillRules.summonCost(encounter.maximum)
                                +240L*ColossusCombatController.cost(encounter.maximum,1),
                        "Third certificate must include two native casts and at least 240 actual per-body upkeep payments");
                h.assertTrue(encounter.bodyIds.stream().allMatch(id->h.getLevel().getGameTime()-encounter.bodyHits.get(id).getFirst()>=2400),
                        "Each body's native damage observations must span at least 120 elapsed combat seconds");
                encounter.command("huntercolossus select 1");encounter.command("huntercolossus dismiss");
                encounter.command("huntercolossus select 2");encounter.command("huntercolossus dismiss");
                h.assertTrue(encounter.anchors().isEmpty()&&ColossusSessions.earnedLimit(encounter.f.player)==3,
                        "Dismissing both paid sources must retain the newly saved third certificate");
                PowerCombat.clear(encounter.f.player);
                h.assertTrue(ColossusSessions.earnedLimit(encounter.f.player)==3,
                        "Ending the cast session must preserve the real earned third-slot certificate");
                encounter.close();h.succeed();
            });
        }catch(RuntimeException|Error failure){encounter.close();throw failure;}
    }

    @GameTest(template="formation_arena",batch="class_job_losingfirstpaidsourceresetsunfinisheddualcertificate",setupTicks=4,timeoutTicks=940)
    public static void losingFirstPaidSourceResetsUnfinishedDualCertificate(GameTestHelper h){resetAfterLoss(h,1);}

    @GameTest(template="formation_arena",batch="class_job_losingsecondpaidsourceresetsunfinisheddualcertificate",setupTicks=4,timeoutTicks=940)
    public static void losingSecondPaidSourceResetsUnfinishedDualCertificate(GameTestHelper h){resetAfterLoss(h,2);}

    private static void resetAfterLoss(GameTestHelper h,int lost){
        var encounter=new Encounter(h);
        try{
            encounter.prepare();encounter.startPair();
            for(int at=10;at<=890;at+=10)encounter.later(at,encounter::maintainNativeMana);
            encounter.later(COMBAT_START,encounter::spawnEncounters);
            encounter.later(820,()->{
                encounter.assertSamePair();var progress=encounter.progress();
                h.assertTrue(progress[0]>=4&&progress[1]>=4&&progress[2]>0&&progress[3]>0,
                        "Source-loss case must first earn real unfinished dual progress: "+encounter.status());
                encounter.assertObservedCombat(1,2,2);
                encounter.command("huntercolossus select "+lost);encounter.command("huntercolossus dismiss");
                String after=encounter.status();
                h.assertTrue(encounter.anchors().size()==1&&ColossusSessions.earnedLimit(encounter.f.player)==2
                                &&after.contains("120 paid seconds per dragon, 20 hits, 5 targets."),
                        "Losing slot "+lost+" must clear unfinished time/hits/targets and retain the prior certificate: "+after);
                encounter.command("huntercolossus select "+(lost==1?2:1));encounter.command("huntercolossus hold");
                encounter.clearTargets();
            });
            encounter.later(880,()->{
                var progress=encounter.progress();
                h.assertTrue(progress[0]==0&&progress[1]==0&&progress[2]==0&&progress[3]==0
                                &&ColossusSessions.earnedLimit(encounter.f.player)==2&&encounter.anchors().size()==1,
                        "The surviving source cannot resume discarded dual challenge witnesses: "+encounter.status());
                encounter.close();h.succeed();
            });
        }catch(RuntimeException|Error failure){encounter.close();throw failure;}
    }

    private static final class Encounter implements AutoCloseable {
        private static final int POTION_MANA=10000;
        private static final Pattern PROGRESS=Pattern.compile("Paid seconds (\\d+)/(\\d+) of 120; hits (\\d+)/20; targets (\\d+)/5\\.");
        final GameTestHelper h;
        final TestHunters f;
        final List<Mob> targets=new ArrayList<>();
        final Set<UUID> fixtureTargets=new HashSet<>(),hitTargets=new HashSet<>();
        final List<NativeCastCommits.Receipt> casts=new ArrayList<>();
        final Map<UUID,List<Long>> bodyHits=new HashMap<>();
        final Consumer<LivingDamageEvent.Post> damageObserver=this::observeDamage;
        Set<UUID> sourceIds=Set.of(),bodyIds=Set.of();
        double maximum,restored;
        long startTick;
        int consumed;
        boolean closed,observing;
        Encounter(GameTestHelper h){this.h=h;f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);}
        void prepare(){
            startTick=h.getLevel().getGameTime();
            f.state().Level=50;f.state().prevLevel=50;PowerProfiles.ensureAwakening(f.player);
            net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            maximum=HunterMana.maximum(f.player);f.state().Mana=maximum;f.state().MP=maximum;
            // Sole initial MP assignment. Later restoration must consume an actual native item.
            h.assertTrue(maximum>=POTION_MANA+4L*ColossusCombatController.cost(maximum,1),
                    "Native maximum must leave a safe non-overfilling large-potion use window");
            f.player.setData(ColossusRecoveryStore.STATE,new ColossusRoster(2,List.of(
                    ColossusRecovery.INITIAL,ColossusRecovery.INITIAL,ColossusRecovery.INITIAL)).encode());
            h.assertTrue(ColossusSessions.earnedLimit(f.player)==2,"Only the already-earned second-slot prerequisite is restored");
            command("huntercolossus repair false");command("huntercolossus reconstruct false");command("huntercolossus beam disabled");
            f.player.getInventory().selected=0;
            f.player.getInventory().setItem(0,new ItemStack(SololevelingModItems.LARGE_MANA_POTION.get(),4));
            h.assertTrue(potionCount()==4,"Exactly four native mana potions are initial test inventory");
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,damageObserver);observing=true;
        }
        void startPair(){
            cast();
            later(30,()->{h.assertTrue(anchors().size()==1,"First native source must finish assembly");command("huntercolossus hold");});
            later(SECOND_CAST,()->{
                h.assertTrue(!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ColossusSkillRules.ID),
                        "Second summon waits for the ordinary native cooldown; no fixture reset is used");
                float yaw=f.player.getYRot();f.player.setYRot(90);
                try{cast();}finally{f.player.setYRot(yaw);}
            });
            later(COMBAT_START-10,()->{
                h.assertTrue(anchors().size()==2&&bodies().size()==2,"Both separately paid native bodies must finish assembly");
                sourceIds=anchors().stream().map(ColossusLeaseAnchor::getUUID).collect(java.util.stream.Collectors.toSet());
                bodyIds=bodies().stream().map(ColossusBody::getUUID).collect(java.util.stream.Collectors.toSet());
                command("huntercolossus select 2");command("huntercolossus hold");
                var progress=progress();h.assertTrue(progress[0]==0&&progress[1]==0&&progress[2]==0&&progress[3]==0,
                        "Paid waiting time and another native cast must not manufacture combat progress");
            });
        }
        void cast(){
            double before=HunterMana.current(f.player);int prior=casts.size();
            try(var watch=NativeCastCommits.observe(f.player,100,casts::add).orElseThrow()){
                HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get(ColossusSkillRules.ID).name());
            }
            int cost=ColossusSkillRules.summonCost(maximum);
            h.assertTrue(casts.size()==prior+1&&casts.getLast().paidAmount()==cost
                            &&casts.getLast().abilityId().equals(ColossusSkillRules.ID)&&casts.getLast().actorId().equals(f.player.getUUID())
                            &&casts.getLast().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&HunterMana.current(f.player)==before-cost,
                    "Each source must have an independently observed exact-price native mana commit");
            h.assertTrue(casts.stream().map(NativeCastCommits.Receipt::eventId).distinct().count()==casts.size(),"Native source receipts cannot be reused");
        }
        void maintainNativeMana(){
            double before=HunterMana.current(f.player);
            h.assertTrue(HunterMana.maximum(f.player)==maximum&&before>0&&before<=maximum,
                    "Real native balance must stay finite, positive and within unchanged capacity");
            if(before>maximum-POTION_MANA)return;
            int count=potionCount();h.assertTrue(count>0,"Initial native consumables exhausted before paid combat completed");
            h.assertTrue(f.player.getMainHandItem().is(SololevelingModItems.LARGE_MANA_POTION.get()),"Native potion must be in the actual selected inventory slot");
            // Pinned SLR1.3.3 LargeManaPotionItem.use invokes native restoration/consumption
            // immediately. Its declared 20-tick animation is not a delayed effect hook.
            f.player.gameMode.useItem(f.player,h.getLevel(),f.player.getMainHandItem(),InteractionHand.MAIN_HAND);
            h.assertTrue(potionCount()==count-1&&HunterMana.current(f.player)==before+POTION_MANA&&HunterMana.current(f.player)<=maximum,
                    "Normal native use must consume one inventory potion and restore exactly 10,000 mana without overfill");
            consumed++;restored+=POTION_MANA;
        }
        int potionCount(){return f.player.getInventory().items.stream().filter(s->s.is(SololevelingModItems.LARGE_MANA_POTION.get())).mapToInt(ItemStack::getCount).sum();}
        void spawnEncounters(){
            assertSamePair();clearTargets();
            for(var body:bodies()){
                var frame=body.visualFrame();var facing=new Vec3(frame.getDouble("look_x"),0,frame.getDouble("look_z")).normalize();
                if(facing.lengthSqr()<.1)facing=new Vec3(0,0,1);
                Vec3 at=body.position().add(facing.scale(3.7)).add(0,.2,0);
                var mob=h.spawnWithNoFreeWill(EntityType.HUSK,h.relativePos(BlockPos.containing(at)));
                mob.setPos(at);mob.setNoGravity(true);mob.setPersistenceRequired();
                mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);mob.setHealth(1024);mob.setTarget(f.player);
                targets.add(mob);fixtureTargets.add(mob.getUUID());
            }
            command("huntercolossus select 1");command("huntercolossus guard");
            command("huntercolossus select 2");command("huntercolossus guard");
        }
        void observeDamage(LivingDamageEvent.Post event){
            if(closed||event.getSource().getEntity()!=f.player||!(event.getSource().getDirectEntity() instanceof ColossusBody body)
                    ||!bodyIds.contains(body.getUUID())||!fixtureTargets.contains(event.getEntity().getUUID())||event.getNewDamage()<.5f)return;
            long now=h.getLevel().getGameTime();var hits=bodyHits.computeIfAbsent(body.getUUID(),id->new ArrayList<>());
            if(!hits.isEmpty()&&now-hits.getLast()<20)return;
            hits.add(now);hitTargets.add(event.getEntity().getUUID());
        }
        void assertObservedCombat(int perBody,int total,int distinct){
            var observed=bodyIds.stream().map(id->bodyHits.getOrDefault(id,List.of()).size()).sorted().toList();
            int observedTotal=bodyHits.values().stream().mapToInt(List::size).sum();
            h.assertTrue(bodyIds.size()==2&&bodyIds.stream().allMatch(id->bodyHits.getOrDefault(id,List.of()).size()>=perBody)
                            &&observedTotal>=total&&hitTargets.size()>=distinct,
                    "Native damage at tick "+(h.getLevel().getGameTime()-startTick)+": body hits="+observed
                            +", total="+observedTotal+", targets="+hitTargets.size()
                            +"; required per body/total/targets="+perBody+"/"+total+"/"+distinct);
        }
        List<ColossusLeaseAnchor> anchors(){return h.getLevel().getEntitiesOfClass(ColossusLeaseAnchor.class,f.player.getBoundingBox().inflate(40),a->a.ownedBy(f.player)&&!a.isRemoved());}
        List<ColossusBody> bodies(){return h.getLevel().getEntitiesOfClass(ColossusBody.class,f.player.getBoundingBox().inflate(40),b->!b.isRemoved()&&b.getPersistentData().getString("huntersgates_summoner").equals(f.player.getUUID().toString()));}
        void assertSamePair(){
            h.assertTrue(anchors().stream().map(ColossusLeaseAnchor::getUUID).collect(java.util.stream.Collectors.toSet()).equals(sourceIds)
                            &&bodies().stream().map(ColossusBody::getUUID).collect(java.util.stream.Collectors.toSet()).equals(bodyIds)
                            &&sourceIds.size()==2&&bodyIds.size()==2,
                    "The same two real paid sources and living bodies must persist through the challenge");
        }
        int[] progress(){
            String value=status();var match=PROGRESS.matcher(value);h.assertTrue(match.find(),"Missing actual dual challenge progress: "+value);
            return new int[]{Integer.parseInt(match.group(1)),Integer.parseInt(match.group(2)),Integer.parseInt(match.group(3)),Integer.parseInt(match.group(4))};
        }
        String status(){return command("huntercolossus status");}
        String command(String command){
            var messages=new Messages();
            try{h.assertTrue(f.player.server.getCommands().getDispatcher().execute(command,
                    f.player.createCommandSourceStack().withPermission(0).withSource(messages))==1,"Native owner command failed: "+command+" / "+messages.values);}
            catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){throw new IllegalStateException(invalid);}
            return String.join("\n",messages.values);
        }
        void later(int ticks,Runnable action){h.runAfterDelay(ticks,()->{if(closed)return;try{action.run();}catch(RuntimeException|Error failure){close();throw failure;}});}
        void clearTargets(){for(var mob:targets)if(!mob.isRemoved())mob.discard();targets.clear();}
        @Override public void close(){
            if(closed)return;closed=true;if(observing){NeoForge.EVENT_BUS.unregister(damageObserver);observing=false;}
            PowerCombat.clear(f.player);clearTargets();f.close();
        }
    }
    private static final class Messages implements CommandSource {
        final List<String> values=new ArrayList<>();
        @Override public void sendSystemMessage(Component message){values.add(message.getString());}
        @Override public boolean acceptsSuccess(){return true;}
        @Override public boolean acceptsFailure(){return true;}
        @Override public boolean shouldInformAdmins(){return false;}
    }
}
