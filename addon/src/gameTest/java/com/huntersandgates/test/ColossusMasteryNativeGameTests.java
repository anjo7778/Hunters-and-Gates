package com.huntersandgates.test;

import com.huntersandgates.families.sans.ColossusBody;
import com.huntersandgates.families.sans.ColossusCombatController;
import com.huntersandgates.families.sans.ColossusLeaseAnchor;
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
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Scripted native encounters: no certificate injection, synthetic hit receipt or accelerated challenge clock. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusMasteryNativeGameTests {
    @GameTest(template="formation_arena",batch="sans_colossus_mastery",setupTicks=4,timeoutTicks=1600)
    public static void firstCertificateRequiresRealPaidCombatAndPersistsAfterDismissal(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);
        var scenario=new Encounter(h,f);
        try{
            f.state().Level=50;f.state().prevLevel=50;PowerProfiles.ensureAwakening(f.player);
            // A single starting native balance funds the entire test. No later refill or clock jump.
            net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            scenario.maximum=HunterMana.maximum(f.player);
            h.assertTrue(ColossusRoster.decode(f.player.getData(ColossusRecoveryStore.STATE)).orElseThrow().earned()==1,
                    "Fresh Transcendent fixture must have no extra-summon certificate");
            scenario.command("huntercolossus repair false");
            scenario.command("huntercolossus reconstruct false");
            scenario.command("huntercolossus beam disabled");
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(f.player,100,receipts::add).orElseThrow()){
                var ability=PowerCatalog.get().abilities().get(ColossusSkillRules.ID);
                HunterAbilityRegistry.cast(f.player,ability.name());
            }
            h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()==ColossusSkillRules.summonCost(scenario.maximum),
                    "Challenge source must come from a real full-price native cast");
            scenario.later(30,()->{
                h.assertTrue(scenario.anchors().size()==1,"One actual paid source must survive assembly");
                scenario.command("huntercolossus hold");
            });
            scenario.later(100,()->{
                h.assertTrue(HunterMana.current(f.player)<scenario.maximum-ColossusSkillRules.summonCost(scenario.maximum),
                        "Idle source must actually pay native upkeep");
                scenario.assertNoCombatCredit("Paid idle time must not advance the certificate");
            });
            scenario.later(110,()->{
                scenario.spawnEncounter(true);
                scenario.command("huntercolossus guard");
            });
            scenario.later(225,()->{
                h.assertTrue(scenario.target.getHealth()<scenario.target.getMaxHealth(),"Native dragon must actually damage the farm-tagged target");
                scenario.assertNoCombatCredit("Real damage against a farm-tagged target must earn no challenge credit");
            });
            // Separate scripted hostile encounters keep the real combat window active. They are test mobs,
            // not a claim of natural-world encounter/balance acceptance. No health or mana is replenished.
            for(int at=240;at<=1360;at+=160)scenario.later(at,()->scenario.spawnEncounter(false));
            scenario.later(1390,()->h.assertTrue(ColossusSessions.earnedLimit(f.player)==1,
                    "Fewer than sixty actual paid combat seconds cannot unlock another source"));
            // Native knockback/recovery can delay the first confirmed combat hit.
            // Observe only the actual certificate during the existing final
            // sixty ticks of slack; every original threshold and the 1600-tick cap stay.
            scenario.later(1530,()->scenario.awaitCertificate(60,()->{
                var branch=com.huntersandgates.progression.PowerProgression.get(f.player).orElseThrow()
                        .families().get("sans").evidence().get("sans_cert_blaster_colossus");
                h.assertTrue(branch!=null&&branch.outcomes()>=1&&branch.targets().size()>=3&&!branch.encounters().isEmpty(),
                        "Actual paid native Colossus hits also reach the independent SUMMON_ASSIST branch certificate");
                h.assertTrue(ColossusSessions.earnedLimit(f.player)==2,
                        "Real hits against separate hostiles plus sixty paid combat seconds must earn slot two: "+scenario.status()
                                +"; target="+scenario.target.position()+"; velocity="+scenario.target.getDeltaMovement()
                                +"; hp="+scenario.target.getHealth()+"; body="+scenario.body().position());
                double spent=scenario.maximum-HunterMana.current(f.player);
                h.assertTrue(HunterMana.current(f.player)>0&&spent>=ColossusSkillRules.summonCost(scenario.maximum)
                                +60L*ColossusCombatController.cost(scenario.maximum,1),
                        "The certificate must be backed by actual native summon and upkeep spending");
                var saved=ColossusRoster.decode(f.player.getData(ColossusRecoveryStore.STATE)).orElseThrow();
                h.assertTrue(saved.earned()==2&&scenario.anchors().size()==1,
                        "Certification must persist the second slot without creating a free body");
                scenario.command("huntercolossus dismiss");
                h.assertTrue(scenario.anchors().isEmpty()&&ColossusSessions.earnedLimit(f.player)==2,
                        "Owner dismissal must retire the source and retain the earned certificate");
                PowerCombat.clear(f.player);
                h.assertTrue(ColossusSessions.earnedLimit(f.player)==2,
                        "Cast-session cleanup must not revoke earned saved progress");
                scenario.close();h.succeed();
            }));
        }catch(RuntimeException|Error failure){scenario.close();throw failure;}
    }

    private static final class Encounter implements AutoCloseable {
        final GameTestHelper h;
        final TestHunters fixture;
        final List<Mob> targets=new ArrayList<>();
        Mob target;
        double maximum;
        boolean closed;
        Encounter(GameTestHelper h,TestHunters fixture){this.h=h;this.fixture=fixture;}
        void later(int ticks,Runnable action){
            h.runAfterDelay(ticks,()->{if(closed)return;try{action.run();}
                catch(RuntimeException|Error failure){close();throw failure;}});
        }
        void awaitCertificate(int remaining,Runnable verify){
            if(ColossusSessions.earnedLimit(fixture.player)==2||remaining==0){verify.run();return;}
            later(1,()->awaitCertificate(remaining-1,verify));
        }
        List<ColossusLeaseAnchor> anchors(){return h.getLevel().getEntitiesOfClass(ColossusLeaseAnchor.class,
                fixture.player.getBoundingBox().inflate(40),a->a.ownedBy(fixture.player)&&!a.isRemoved());}
        ColossusBody body(){
            var bodies=h.getLevel().getEntitiesOfClass(ColossusBody.class,fixture.player.getBoundingBox().inflate(40),
                    b->b.getPersistentData().getString("huntersgates_summoner").equals(fixture.player.getUUID().toString()));
            h.assertTrue(bodies.size()==1,"Expected the same live native Colossus throughout the challenge");return bodies.getFirst();
        }
        void spawnEncounter(boolean farm){
            if(target!=null&&!target.isRemoved())target.discard();
            var body=body();var frame=body.visualFrame();
            var facing=new Vec3(frame.getDouble("look_x"),0,frame.getDouble("look_z")).normalize();
            if(facing.lengthSqr()<.1)facing=new Vec3(0,0,1);
            Vec3 position=body.position().add(facing.scale(3.7)).add(0,.2,0);
            target=h.spawnWithNoFreeWill(EntityType.HUSK,h.relativePos(BlockPos.containing(position)));
            // Keep the ordinary native hostile grounded after real Colossus knockback.
            // A gravity-disabled target can float out of melee reach for the entire encounter.
            target.setPos(position);target.setNoGravity(false);target.setPersistenceRequired();
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);target.setHealth(1024);
            target.setTarget(fixture.player);
            if(farm)target.getPersistentData().putBoolean("huntersgates_mastery_farm",true);
            targets.add(target);
        }
        void assertNoCombatCredit(String message){
            String report=status();
            h.assertTrue(ColossusSessions.earnedLimit(fixture.player)==1
                    &&report.contains("Paid seconds 0 of 60; hits 0/10; targets 0/3."),message+": "+report);
        }
        String status(){return command("huntercolossus status");}
        String command(String command){
            var messages=new Messages();
            try{
                int result=fixture.player.server.getCommands().getDispatcher().execute(command,
                        fixture.player.createCommandSourceStack().withPermission(0).withSource(messages));
                h.assertTrue(result==1,"Native owner command failed: "+command+" / "+messages.values);
            }catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){throw new IllegalStateException(invalid);}
            return String.join("\n",messages.values);
        }
        @Override public void close(){
            if(closed)return;closed=true;PowerCombat.clear(fixture.player);
            for(var mob:targets)if(!mob.isRemoved())mob.discard();fixture.close();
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
