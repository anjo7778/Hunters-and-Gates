package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansGasterController;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.AfterBatch;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Prepared actual legacy controller retirement, not executed. Existing
 * controlled legacy certificates do not earn any new ranged Authority. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedFamilyRetirementGameTests {
    private static final String VISUAL_OWNERS="alpha2_ranged_originalvisualindexesretireonlythespecifiedownerandfamily";
    @BeforeBatch(batch=VISUAL_OWNERS) public static void prepareVisualOwners(net.minecraft.server.level.ServerLevel level){PvpBatchFixture.enableSharedJobs(level);}
    @AfterBatch(batch=VISUAL_OWNERS) public static void restoreVisualOwners(net.minecraft.server.level.ServerLevel level){PvpBatchFixture.restoreSharedJobs(level);}
    /** Two original native selectors in the existing finite shared-job test
     * world; no unique acquisition or progression playthrough is asserted. */
    private static TestHunters visualOwner(GameTestHelper h){
        var f=TestHunters.opposing(h);
        try{
            f.qualifyUnrestrictedJob(h,"judgment");
            h.getLevel().addNewPlayer(f.player);
            for(int i=0;i<61;i++)f.player.tick();
            PowerProfiles.ensureAwakening(f.player);return f;
        }catch(RuntimeException|Error failure){try{f.close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_originalvisualindexesretireonlythespecifiedownerandfamily")
    public static void originalVisualIndexesRetireOnlyTheSpecifiedOwnerAndFamily(GameTestHelper h){
        try(var f=visualOwner(h);var other=visualOwner(h)){
            var from=f.player.getEyePosition();var to=from.add(0,0,1);
            var own=com.huntersandgates.entity.PowerEffectEntity.spawn(f.player,"gaster_blaster",0,from,to,1,30);
            var foreign=com.huntersandgates.entity.PowerEffectEntity.spawn(other.player,"gaster_blaster",0,from,to,1,30);
            var different=com.huntersandgates.entity.PowerEffectEntity.spawn(f.player,"reinforcement_1",0,from,to,1,30);
            h.assertTrue(own!=null&&foreign!=null&&different!=null&&!own.isRemoved()&&!foreign.isRemoved()&&!different.isRemoved(),
                    "Three actual indexed native cosmetic sources exist before retirement");
            var session=PowerCombat.castSession(f.player);var otherSession=PowerCombat.castSession(other.player);
            double mana=HunterMana.current(f.player);
            try(var held=PowerCombat.retireFamilySession(f.player,PowerFamily.SANS).orElseThrow()){
                h.assertTrue(PowerCombat.retireTrackedFamily(f.player,PowerFamily.SANS)==1&&own.isRemoved()
                                &&!foreign.isRemoved()&&!different.isRemoved(),
                        "Original owner index cleans its Sans visual while preserving another actor and another family");
                h.assertTrue(com.huntersandgates.entity.PowerEffectEntity.spawn(f.player,"gaster_blaster",0,from,to,1,30)==null,
                        "The original visual producer cannot reopen a retiring family");
                h.assertTrue(PowerCombat.retireTrackedFamily(f.player,PowerFamily.SANS)==0,
                        "Repeated owner cleanup does not discover or discard foreign effects");
                com.huntersandgates.families.sans.SansNativePassives.retireForRangedMigration(f.player);
                h.assertTrue(HunterMana.current(f.player)==mana&&PowerCombat.isCurrentSession(f.player,session)
                                &&PowerCombat.isCurrentSession(other.player,otherSession),
                        "Source/passive retirement changes no native payment or either global actor session");
                PowerCombat.clear(f.player);
                h.assertTrue(!PowerCombat.isCurrentSession(f.player,session)
                                &&!PowerCombat.familyAdmissionOpen(f.player,PowerFamily.SANS)
                                &&com.huntersandgates.entity.PowerEffectEntity.spawn(f.player,"gaster_blaster",0,from,to,1,30)==null
                                &&!foreign.isRemoved()&&PowerCombat.isCurrentSession(other.player,otherSession),
                        "A subsequent original global-session cleanup cannot reopen the held family pause or affect the other actor");
            }finally{own.discard();foreign.discard();different.discard();PowerCombat.clear(f.player);PowerCombat.clear(other.player);}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_retiringsansinvalidatesarealpaidlegacysourcewithoutrefundorsessionreset")
    public static void retiringSansInvalidatesARealPaidLegacySourceWithoutRefundOrSessionReset(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var target=FormationGameTests.enemy(h);
        PowerCombat.FamilyRetirement[] retiring={null};
        Runnable close=()->{if(retiring[0]!=null){retiring[0].close();retiring[0]=null;}PowerCombat.clear(f.player);target.discard();f.close();};
        try{
            f.state().Level=100;f.state().prevLevel=100;SansQualificationFixture.newTranscendent(f.player);
            PowerProfiles.ensureAwakening(f.player);f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            var ability=PowerCatalog.get().abilities().get("sans_gaster_constellation");double before=HunterMana.current(f.player);
            h.assertTrue(HunterAbilityRegistry.cast(f.player,ability.name()),"Original native registry admits the genuine paid legacy source");
            var sources=h.getLevel().getEntitiesOfClass(SansGasterController.class,f.player.getBoundingBox().inflate(10),s->s.ownedBy(f.player));
            h.assertTrue(sources.size()==1&&HunterMana.current(f.player)<before,"One real controller and actual native MP debit");
            var source=sources.getFirst();double paid=HunterMana.current(f.player);var session=PowerCombat.castSession(f.player);
            retiring[0]=PowerCombat.retireFamilySession(f.player,PowerFamily.SANS).orElseThrow();
            h.assertTrue(!PowerCombat.familyAdmissionOpen(f.player,PowerFamily.SANS)&&!source.volley(f.player)
                            &&HunterMana.current(f.player)==paid&&PowerCombat.isCurrentSession(f.player,session),
                    "An old paid source cannot fire/refund while the same actor session is retained");
            var fresh=PowerCatalog.get().abilities().get("gaster_blaster");
            h.assertTrue(net.solocraft.api.skill.HunterSkills.hasLearned(f.player,fresh.name())
                            &&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",fresh.id()),
                    "A different actual learned native root starts without its own cooldown");
            h.assertTrue(!HunterAbilityRegistry.cast(f.player,fresh.name())&&HunterMana.current(f.player)==paid
                            &&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",fresh.id()),
                    "Family retirement vetoes new native admission before any debit or cooldown");
            h.runAfterDelay(2,()->{
                try{
                    h.assertTrue(source.isRemoved(),"Original native controller lifecycle retires its revoked source");
                    retiring[0].close();retiring[0]=null;
                    h.assertTrue(PowerCombat.familyAdmissionOpen(f.player,PowerFamily.SANS)&&!source.volley(f.player)
                                    &&HunterMana.current(f.player)==paid&&PowerCombat.isCurrentSession(f.player,session)
                                    &&AbilityCooldowns.remainingTicks(f.player,"huntersgates",ability.id())>0,
                            "Closing cleanup cannot revive a paid source, refund its debit or reset its native cooldown/session");
                    close.run();h.succeed();
                }catch(RuntimeException|Error failure){close.run();throw failure;}
            });
        }catch(RuntimeException|Error failure){close.run();throw failure;}
    }
}
