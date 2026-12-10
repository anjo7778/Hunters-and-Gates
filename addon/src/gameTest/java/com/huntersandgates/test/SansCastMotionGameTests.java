package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansCastMotionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70,batch="class_job_sanscastmotiongametests_8135f856e62a")
    public static void realNativeCastKeepsOnePaymentAndCueExpiresWithoutChangingBody(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var actor=fixture.player;
        double mana=HunterMana.current(actor);int cost=HunterMana.cost(actor,PowerAbilities.byId("bone_barrage").cost());
        var position=actor.position();var velocity=actor.getDeltaMovement();boolean gravity=actor.isNoGravity(),physics=actor.noPhysics;
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("bone_barrage").name());
        var cue=SansCastMotions.cue(actor).orElseThrow();
        h.assertTrue(cue.gesture()==SansCastGesture.FLICK&&cue.source().equals("bone_barrage")&&cue.lease().valid(actor),"A real paid native Bone Barrage creates only its canonical cosmetic cue");
        h.assertTrue(HunterMana.current(actor)==mana-cost&&AbilityCooldowns.isOnCooldown(actor,"huntersgates","bone_barrage"),"The gesture adds no mana or cooldown charge");
        h.assertTrue(actor.position().equals(position)&&actor.getDeltaMovement().equals(velocity)&&actor.isNoGravity()==gravity&&actor.noPhysics==physics,"Cosmetic feedback changes no motion, gravity or collision state");
        h.runAfterDelay(12,()->{try(fixture){
            h.assertTrue(SansCastMotions.cue(actor).isEmpty()&&AbilityCooldowns.isOnCooldown(actor,"huntersgates","bone_barrage"),"Cue expiry releases only its feedback and preserves the paid native deadline");
            h.assertTrue(actor.isNoGravity()==gravity&&actor.noPhysics==physics,"Cue expiry leaves native flags unchanged");PowerCombat.clear(actor);h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,batch="class_job_sanscastmotiongametests_7b130f91c04f")
    public static void failedControlAndOtherFamiliesProduceNoSansGesture(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            var actor=fixture.player;double mana=HunterMana.current(actor);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_blue_soul").name());
            h.assertTrue(SansCastMotions.cue(actor).isEmpty()&&HunterMana.current(actor)==mana,"No target means no effect, payment or caster gesture");
            fixture.releaseJob();
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(actor,net.solocraft.api.hunter.HunterClassRegistry.byId(
                    net.minecraft.resources.ResourceLocation.parse("sololeveling:combat_mage")).orElseThrow()),"Actual native Mage owns the ordinary Fire cast");
            PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("fire_1").name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(actor,"huntersgates","fire_1")&&SansCastMotions.cue(actor).isEmpty(),"An ordinary native Mage cast without Soul Warden authority does not acquire its feedback");PowerCombat.clear(actor);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,batch="class_job_sanscastmotiongametests_22a7465a9ef5")
    public static void sourceCleanupAndNewCastDoNotShareCueGeneration(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            var actor=fixture.player;
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("bone_barrage").name());long first=SansCastMotions.cue(actor).orElseThrow().generation();
            PowerCombat.clear(actor);h.assertTrue(SansCastMotions.cue(actor).isEmpty(),"Source cancellation removes its temporary cue immediately");
            fixture.state().MP=HunterMana.maximum(actor);HunterAbilityRegistry.cast(actor,PowerAbilities.byId("gaster_blaster").name());
            var next=SansCastMotions.cue(actor).orElseThrow();
            h.assertTrue(next.generation()>first&&next.source().equals("gaster_blaster"),"A later paid native cast has a new source generation");PowerCombat.clear(actor);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,batch="class_job_sanscastmotiongametests_5643e42fb36c")
    public static void existingSwingDeclinesOnlyTheCosmeticCue(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            var actor=fixture.player;actor.swinging=true;double mana=HunterMana.current(actor);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("bone_barrage").name());
            h.assertTrue(HunterMana.current(actor)<mana&&AbilityCooldowns.isOnCooldown(actor,"huntersgates","bone_barrage"),"Existing native skill admission/payment stays authoritative");
            h.assertTrue(actor.swinging&&SansCastMotions.cue(actor).isEmpty(),"The existing swing is never replaced by cosmetic feedback");PowerCombat.clear(actor);
        }h.succeed();
    }
}
