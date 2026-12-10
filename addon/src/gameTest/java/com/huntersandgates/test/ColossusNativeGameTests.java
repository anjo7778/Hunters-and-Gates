package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.integration.NativeHunterAccess;
import java.util.ArrayList;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusNativeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_colossusnativegametests_c9bc10007c8d")
    public static void realNativeLevelGateCostAndCleanup(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED);
        var p=f.player;var a=PowerCatalog.get().abilities().get(ColossusSkillRules.ID);
        try{
            // Explicit earlier learned-skill checkpoint after the actual native
            // job selection; a debug level downgrade does not itself forget history.
            NativeHunterAccess.forget(p,a.name());
            f.state().Level=49;f.state().prevLevel=49;
            PowerProfiles.ensureAwakening(p);
            h.assertTrue(!PowerEvolution.canUse(p,a)&&!NativeHunterAccess.hasLearned(p,a.name()),"Level 49 cannot learn Colossus");
            f.state().Level=50;f.state().prevLevel=50;PowerProfiles.ensureAwakening(p);
            h.assertTrue(PowerEvolution.canUse(p,a)&&NativeHunterAccess.hasLearned(p,a.name()),"Level 50 Advanced hunter learns Colossus");
            var lockedView=ColossusMenuNetwork.snapshot(p);
            h.assertTrue(lockedView.capacity()==1&&lockedView.selected()==0&&lockedView.activeCount()==0
                    &&lockedView.slots().get(1).healthBps()==-1,"Menu reflects earned single-slot capacity before summoning");
            h.assertTrue(command(p,"huntercolossus select 2")==0&&ColossusMenuNetwork.snapshot(p).selected()==0,
                    "Uncertified menu/command slot cannot be selected");
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
            f.state().Mana=HunterMana.maximum(p);f.state().MP=f.state().Mana;
            int price=ColossusSkillRules.summonCost(HunterMana.maximum(p));
            f.state().MP=price-1;
            HunterAbilityRegistry.cast(p,a.name());
            h.assertTrue(HunterMana.current(p)==price-1&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",a.id()),"Insufficient exact cost pays no mana or cooldown");
            f.state().MP=HunterMana.maximum(p);double before=HunterMana.current(p);
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(p,80,receipts::add).orElseThrow()){
                HunterAbilityRegistry.cast(p,a.name());
                h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()==price&&HunterMana.current(p)==before-price
                        &&AbilityCooldowns.isOnCooldown(p,"huntersgates",a.id()),"Real native cast debits exactly 18% and commits cooldown");
            }
            h.runAfterDelay(45,()->{try(f){
                var bodies=h.getLevel().getEntitiesOfClass(ColossusBody.class,p.getBoundingBox().inflate(40),
                        e->e.getPersistentData().getString("huntersgates_summoner").equals(p.getUUID().toString()));
                h.assertTrue(bodies.size()==1&&bodies.getFirst().isAlive(),"Actual paid dragon survives assembly");
                h.assertTrue(HunterMana.current(p)<=before-price-ColossusCombatController.cost(HunterMana.maximum(p),1),"Idle upkeep paid");
                PowerCombat.clear(p);h.assertTrue(bodies.getFirst().isRemoved(),"Lease cleanup removes real body");
                h.succeed();
            }});
        }catch(RuntimeException|Error failed){PowerCombat.clear(p);f.close();throw failed;}
    }
    /** The fixture represents a previously earned save; this is not proof that the combat challenge can be earned. */
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=160,batch="class_job_colossusnativegametests_2466c3d6b8ed")
    public static void restoredCertificatesAdmitIndependentPaidSlots(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);
        var p=f.player;var a=PowerCatalog.get().abilities().get(ColossusSkillRules.ID);
        try{
            f.state().Level=50;f.state().prevLevel=50;PowerProfiles.ensureAwakening(p);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
            f.state().Mana=HunterMana.maximum(p);f.state().MP=f.state().Mana;
            h.assertTrue(ColossusSessions.earnedLimit(p)==1,"Transcendent mastery alone does not grant extra dragons");
            p.setData(ColossusRecoveryStore.STATE,new ColossusRoster(3,java.util.List.of(
                    new ColossusRecovery(1),new ColossusRecovery(.75f),new ColossusRecovery(.50f))).encode());
            h.assertTrue(ColossusSessions.earnedLimit(p)==3,"Restored previously earned certificates unlock three slots");
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            var watch=NativeCastCommits.observe(p,140,receipts::add).orElseThrow();
            int price=ColossusSkillRules.summonCost(HunterMana.maximum(p));
            HunterAbilityRegistry.cast(p,a.name());
            h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()==price,"First dragon uses native debit");
            HunterAbilityRegistry.cast(p,a.name());
            h.assertTrue(receipts.size()==1,"Cannot bypass native cooldown to summon another");
            h.runAfterDelay(30,()->{
                // Explicit fixture-only cooldown reset isolates paid admission; the production path keeps the cooldown.
                AbilityCooldowns.clear(p,"huntersgates",a.id());p.setYRot(90);
                HunterAbilityRegistry.cast(p,a.name());
                h.assertTrue(receipts.size()==2&&receipts.get(1).paidAmount()==price,"Second slot independently paid");
            });
            h.runAfterDelay(60,()->{
                AbilityCooldowns.clear(p,"huntersgates",a.id());p.setYRot(-90);
                HunterAbilityRegistry.cast(p,a.name());
                h.assertTrue(receipts.size()==3&&receipts.get(2).paidAmount()==price,"Third slot independently paid");
            });
            h.runAfterDelay(100,()->{try(f;watch){
                var bodies=h.getLevel().getEntitiesOfClass(ColossusBody.class,p.getBoundingBox().inflate(40),
                        e->e.getPersistentData().getString("huntersgates_summoner").equals(p.getUUID().toString()));
                h.assertTrue(bodies.size()==3&&bodies.stream().allMatch(ColossusBody::isAlive),"Three actual distinct living bodies");
                var roster=ColossusRoster.decode(p.getData(ColossusRecoveryStore.STATE)).orElseThrow();
                h.assertTrue(roster.earned()==3&&roster.slots().get(0).health()>roster.slots().get(2).health(),
                        "Independent wounded slot is not refilled on admission");
                AbilityCooldowns.clear(p,"huntersgates",a.id());double mana=HunterMana.current(p);
                HunterAbilityRegistry.cast(p,a.name());
                h.assertTrue(receipts.size()==3&&HunterMana.current(p)==mana,"Fourth admission rejected without native debit");
                var view=ColossusMenuNetwork.snapshot(p);
                h.assertTrue(view.capacity()==3&&view.activeCount()==3&&view.selected()==0
                        &&view.slots().get(0).healthBps()>view.slots().get(2).healthBps(),
                        "Management snapshot reports all independently paid sources and their own health");
                h.assertTrue(command(p,"huntercolossus select 3")==1&&command(p,"huntercolossus hold")==1,
                        "Owner selects and commands third source");
                view=ColossusMenuNetwork.snapshot(p);
                h.assertTrue(view.selected()==2&&view.slots().get(2).phase().equals("hold")
                        &&view.slots().get(0).phase().equals("follow")&&view.slots().get(1).phase().equals("follow"),
                        "Order changes only the selected source");
                h.assertTrue(command(p,"huntercolossus dismiss")==1,"Selected third source can be dismissed");
                view=ColossusMenuNetwork.snapshot(p);
                h.assertTrue(view.activeCount()==2&&view.selected()==2&&!view.slots().get(2).active()
                        &&!view.slots().get(2).orders(),"Dismissed selection stays dormant with actions disabled");
                h.assertTrue(command(p,"huntercolossus hold")==0
                        &&ColossusMenuNetwork.snapshot(p).slots().get(0).phase().equals("follow"),
                        "An order after dismissal does not silently retarget another dragon");
                h.assertTrue(HunterMana.current(p)==mana&&receipts.size()==3,"Selection and physical orders create no extra cast or mana grant");
                PowerCombat.clear(p);h.assertTrue(bodies.stream().allMatch(ColossusBody::isRemoved),"All three sources retire on cleanup");
                p.setData(ColossusRecoveryStore.STATE,"future-version-untouched");
                h.assertTrue(ColossusMenuNetwork.snapshot(p).capacity()==0&&command(p,"huntercolossus select 1")==0
                        &&p.getData(ColossusRecoveryStore.STATE).equals("future-version-untouched"),
                        "Unknown saved roster is preserved and cannot select a source");
                h.succeed();
            }});
            // Disable automatic paid repairs so the fixture's wounded health comparison remains meaningful.
            p.server.getCommands().getDispatcher().execute("huntercolossus repair false",p.createCommandSourceStack());
        }catch(com.mojang.brigadier.exceptions.CommandSyntaxException failure){PowerCombat.clear(p);f.close();throw new IllegalStateException(failure);}
        catch(RuntimeException|Error failure){PowerCombat.clear(p);f.close();throw failure;}
    }

    private static int command(net.minecraft.server.level.ServerPlayer player,String command){
        try{return player.getServer().getCommands().getDispatcher().execute(command,player.createCommandSourceStack());}
        catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){throw new IllegalStateException(invalid);}
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=140,batch="class_job_colossusnativegametests_d4edd212e828")
    public static void automaticRenewalRespectsBothGlobalAndColossusNativeManaReserve(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED);var p=f.player;
        try{
            f.state().Level=50;f.state().prevLevel=50;PowerProfiles.ensureAwakening(p);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
            h.assertTrue(SansAutomaticControls.configure(p,90,null),"Owner sets actual global automatic reserve");
            h.assertTrue(command(p,"huntercolossus reserve 0")==1&&command(p,"huntercolossus priority high")==1
                    &&command(p,"huntercolossus beam disabled")==1,"Set ordinary local recovery controls without a test-only runtime bypass");
            f.state().Mana=HunterMana.maximum(p);f.state().MP=f.state().Mana;
            HunterAbilityRegistry.cast(p,PowerCatalog.get().abilities().get(ColossusSkillRules.ID).name());
            var body=new ColossusBody[1];var wounded=new float[1];
            h.runAfterDelay(30,()->{
                var bodies=h.getLevel().getEntitiesOfClass(ColossusBody.class,p.getBoundingBox().inflate(40),
                        e->e.isAlive()&&e.getPersistentData().getString("huntersgates_summoner").equals(p.getUUID().toString()));
                h.assertTrue(bodies.size()==1,"Actual paid Colossus exists before reserve observation");
                body[0]=bodies.getFirst();body[0].setHealth(body[0].getMaxHealth()*.5f);wounded[0]=body[0].getHealth();
            });
            h.runAfterDelay(60,()->{
                h.assertTrue(body[0].getHealth()==wounded[0]&&HunterMana.current(p)<HunterMana.maximum(p)*.9,
                        "Higher global reserve prevents optional repair despite local reserve zero");
                h.assertTrue(SansAutomaticControls.configure(p,0,null)&&command(p,"huntercolossus reserve 90")==1,
                        "Owner reverses the two actual reserve settings");
            });
            h.runAfterDelay(85,()->{
                h.assertTrue(body[0].getHealth()==wounded[0],"Higher Colossus reserve also prevents optional repair");
                h.assertTrue(command(p,"huntercolossus reserve 0")==1,"Owner permits affordable native repair");
            });
            h.runAfterDelay(115,()->{try(f){
                h.assertTrue(body[0].getHealth()>wounded[0]&&HunterMana.current(p)>0,"Repair resumes only when both reserves allow native spending and upkeep survives");
                PowerCombat.clear(p);h.assertTrue(body[0].isRemoved(),"Reserve behavior does not retain a body after its native source ends");h.succeed();
            }});
        }catch(RuntimeException|Error failure){PowerCombat.clear(p);f.close();throw failure;}
    }

    /** Two previously earned slots are explicit fixture data; each real body still pays its own native summon and upkeep. */
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=140,batch="class_job_colossusnativegametests_05733f18d0bd")
    public static void optionalColossusRepairAlternatesUnderOneRepairNativeBudget(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var p=f.player;
        try{
            f.state().Level=50;f.state().prevLevel=50;PowerProfiles.ensureAwakening(p);
            p.setData(ColossusRecoveryStore.STATE,new ColossusRoster(2,ColossusRoster.INITIAL.slots()).encode());
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
            h.assertTrue(SansAutomaticControls.configure(p,0,null)&&command(p,"huntercolossus reserve 0")==1
                    &&command(p,"huntercolossus priority low")==1&&command(p,"huntercolossus beam disabled")==1,
                    "Actual owner controls permit optional repairs after mandatory upkeep");
            f.state().Mana=HunterMana.maximum(p);f.state().MP=f.state().Mana;
            var ability=PowerCatalog.get().abilities().get(ColossusSkillRules.ID);
            HunterAbilityRegistry.cast(p,ability.name());
            AbilityCooldowns.clear(p,"huntersgates",ability.id());p.setYRot(90);
            HunterAbilityRegistry.cast(p,ability.name());
            var bodies=new ArrayList<ColossusBody>();var wounded=new float[2];
            int unit=ColossusCombatController.cost(HunterMana.maximum(p),1);
            h.runAfterDelay(30,()->{
                bodies.addAll(h.getLevel().getEntitiesOfClass(ColossusBody.class,p.getBoundingBox().inflate(40),
                        e->e.isAlive()&&e.getPersistentData().getString("huntersgates_summoner").equals(p.getUUID().toString())));
                h.assertTrue(bodies.size()==2,"Two independently paid assembled Colossi exist");
                for(int i=0;i<2;i++){bodies.get(i).setHealth(bodies.get(i).getMaxHealth()*.5f);wounded[i]=bodies.get(i).getHealth();}
                f.state().MP=unit*3; // Exactly one optional repair plus both bodies' next mandatory upkeep.
            });
            h.runAfterDelay(35,()->{
                int healed=0;for(int i=0;i<2;i++)if(bodies.get(i).getHealth()>wounded[i])healed++;
                h.assertTrue(healed==1&&HunterMana.current(p)==unit*2,"Exactly one repair may spend while both next upkeep bills remain reserved");
                f.state().MP=HunterMana.maximum(p); // Sustain the intervening mandatory bills, never credit an optional repair.
            });
            h.runAfterDelay(105,()->f.state().MP=unit*3);
            h.runAfterDelay(115,()->{try(f){
                for(int i=0;i<2;i++)h.assertTrue(Math.abs(bodies.get(i).getHealth()-(wounded[i]+bodies.get(i).getMaxHealth()*.05f))<.001,
                        "The next due opportunity prioritizes the other body instead of repeatedly repairing the oldest");
                h.assertTrue(HunterMana.current(p)==unit*2,"Fair alternation preserves exactly both next native upkeep bills");
                PowerCombat.clear(p);h.assertTrue(bodies.stream().allMatch(ColossusBody::isRemoved),"No deferred repair survives source cleanup");h.succeed();
            }});
        }catch(RuntimeException|Error failure){PowerCombat.clear(p);f.close();throw failure;}
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_colossusnativegametests_223d42319ca0")
    public static void queuedColossusBeamLosesItsTargetBeforeDebitWithoutFreeRetry(GameTestHelper h){queuedBeam(h,false);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_colossusnativegametests_9e4a197c5a42")
    public static void queuedColossusBeamKeepsItsOriginalRayAndPaysEvenWhenDodged(GameTestHelper h){queuedBeam(h,true);}
    private static void queuedBeam(GameTestHelper h,boolean dodged){
        var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED);var p=f.player;
        try{
            f.state().Level=50;f.state().prevLevel=50;PowerProfiles.ensureAwakening(p);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
            h.assertTrue(command(p,"huntercolossus repair false")==1&&command(p,"huntercolossus beam manual")==1
                    &&command(p,"huntercolossus reserve 0")==1&&SansAutomaticControls.configure(p,90,null),
                    "Manual beam retains its reviewed local reserve even with a higher automatic reserve");
            f.state().Mana=HunterMana.maximum(p);f.state().MP=f.state().Mana;
            var ability=PowerCatalog.get().abilities().get(ColossusSkillRules.ID);
            HunterAbilityRegistry.cast(p,ability.name());
            var body=new ColossusBody[1];var anchor=new ColossusLeaseAnchor[1];
            var target=new net.minecraft.world.entity.LivingEntity[1];var before=new double[1];
            int upkeep=ColossusCombatController.cost(HunterMana.maximum(p),1),beam=ColossusCombatController.cost(HunterMana.maximum(p),4);
            h.runAfterDelay(30,()->{
                body[0]=h.getLevel().getEntitiesOfClass(ColossusBody.class,p.getBoundingBox().inflate(40),
                        e->e.isAlive()&&e.getPersistentData().getString("huntersgates_summoner").equals(p.getUUID().toString())).getFirst();
                anchor[0]=h.getLevel().getEntitiesOfClass(ColossusLeaseAnchor.class,p.getBoundingBox().inflate(40),e->e.ownedBy(p)).getFirst();
                target[0]=FormationGameTests.enemy(h);target[0].setPos(body[0].position().add(0,0,10));
                f.state().MP=HunterMana.maximum(p)*.5;before[0]=HunterMana.current(p);
                h.assertTrue(anchor[0].strike(p,ColossusCombatController.Attack.GASTER_BEAM,target[0]),
                        "An actual assembled owned body admits the native-priced manual beam at a valid observed target");
            });
            h.runAfterDelay(40,()->{if(dodged)target[0].setPos(target[0].position().add(8,0,0));else target[0].discard();});
            h.runAfterDelay(55,()->{try(f){
                double expected=before[0]-upkeep-(dodged?beam:0);
                h.assertTrue(HunterMana.current(p)==expected,"Only the actual native upkeep and genuinely fired beam may debit: expected "+expected+", got "+HunterMana.current(p));
                if(dodged)h.assertTrue(target[0].getHealth()==1000,"The paid shot keeps its original ray and cannot retarget or refund a genuine miss");
                var replacement=FormationGameTests.enemy(h);replacement.setPos(body[0].position().add(0,0,10));
                h.assertTrue(!anchor[0].strike(p,ColossusCombatController.Attack.GASTER_BEAM,replacement)
                        &&HunterMana.current(p)==expected,"Canceled or missed queued beam retains its original recovery; no free retry");
                replacement.discard();if(!target[0].isRemoved())target[0].discard();PowerCombat.clear(p);h.succeed();
            }});
        }catch(RuntimeException|Error failure){PowerCombat.clear(p);f.close();throw failure;}
    }

}
