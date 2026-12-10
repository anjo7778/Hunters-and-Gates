package com.huntersandgates.families.spirit_arsenal.gametest;

import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Preserve transferred Arsenal behavior while testing real source-only cancellation. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ArsenalSourceCancellationGameTests {
    private static final String ID="arsenal_pinning_lances";
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_arsenalsourcecancellationgametests_872751845123")
    public static void exactArmamentCancellationCannotResumePinning(GameTestHelper h){cancel(h,false);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_arsenalsourcecancellationgametests_1336e7589c16")
    public static void ownerArmamentCleanupCannotResumePinning(GameTestHelper h){cancel(h,true);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_arsenalsourcecancellationgametests_e5c49767b646")
    public static void worldAdmissionCannotRetainAnAlreadyRemovedArmament(GameTestHelper h){
        try(var f=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER)){
            f.qualifyNativeJob(h,com.huntersandgates.monarch.MonarchTechniques.CREATION_MANIFESTATION);var p=PowerProgression.get(f.player).orElseThrow();var prior=p.families().get("spirit_arsenal");
            var next=p.progress("spirit_arsenal",prior.preserveLegacy(PowerMastery.TRANSCENDENT,prior.legacyAbilities()));
            if(!next.equals(p)&&!PowerProgression.updatePlayer(f.player,p.revision(),next))throw new AssertionError("Cannot prepare native Arsenal admission fixture");
            PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            double before=HunterMana.current(f.player);int[] joins={0};
            var actorLease=PowerEngine.lease(f.player,ID,PowerCatalog.get().abilities().get(ID).steps().getFirst());
            var removed=new java.util.concurrent.atomic.AtomicReference<PowerArmamentEntity>();
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> stop=event->{
                if(event.getEntity()instanceof PowerArmamentEntity field&&field.ownedBy(f.player)&&field.sourceAbility().equals(ID)){joins[0]++;removed.set(field);field.discard();}
            };
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,stop);
            try{
                HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ID).name());
                h.assertTrue(joins[0]==1&&removed.get()!=null&&removed.get().isRemoved()&&actorLease.valid(f.player),"A real world-join callback removes only the exact source while its actor/session remains valid");
                h.assertTrue(PowerCombat.activeConstructs(f.player)==0&&h.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,f.player.getBoundingBox().inflate(32),c->c.ownedBy(f.player)).isEmpty(),"A source removed during admission cannot remain tracked or alive in the native world");
                h.assertTrue(HunterMana.current(f.player)==before&&!net.solocraft.api.AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ID),"Rejected removed-source admission consumes no native mana or cooldown");
                removed.get().tick();h.assertTrue(removed.get().hits()==0&&PowerCombat.activeConstructs(f.player)==0,"A stale callback source cannot activate later");
            }finally{NeoForge.EVENT_BUS.unregister(stop);PowerCombat.clear(f.player);}
        }h.succeed();
    }
    private static void cancel(GameTestHelper h,boolean clearOwner){
        try(var f=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER)){
            f.qualifyNativeJob(h,com.huntersandgates.monarch.MonarchTechniques.CREATION_MANIFESTATION);var p=PowerProgression.get(f.player).orElseThrow();var prior=p.families().get("spirit_arsenal");
            var next=p.progress("spirit_arsenal",prior.preserveLegacy(PowerMastery.TRANSCENDENT,prior.legacyAbilities()));
            if(!next.equals(p)&&!PowerProgression.updatePlayer(f.player,p.revision(),next))throw new AssertionError("Cannot prepare native Arsenal fixture");
            PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            var target=FamilyTestFixture.enemy(h);target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,200));float health=target.getHealth();double before=HunterMana.current(f.player);
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ID).name());var found=h.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,f.player.getBoundingBox().inflate(32),c->c.ownedBy(f.player)&&c.sourceAbility().equals(ID));
            h.assertTrue(found.size()==1,"One actual paid lance formation enters the native world");var field=found.getFirst();double paid=HunterMana.current(f.player);
            var actorLease=PowerEngine.lease(f.player,ID,PowerCatalog.get().abilities().get(ID).steps().getFirst());int[] hits={0};
            var stoppedFrame=new java.util.concurrent.atomic.AtomicReference<java.util.List<PowerArmamentEntity.Blade>>();
            java.util.function.Consumer<LivingDamageEvent.Post> cancel=event->{if(event.getEntity()==target&&event.getSource().getEntity()==f.player){hits[0]++;if(clearOwner)PowerCombat.clear(f.player);else field.discard();stoppedFrame.set(field.blades());}};
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,cancel);
            try{
                for(int i=0;i<60&&!field.isRemoved();i++)field.tick();
                h.assertTrue(hits[0]==1&&target.getHealth()<health&&field.isRemoved()&&actorLease.valid(f.player)==!clearOwner,"A real native hit completes; exact discard retains the actor/session while full PowerCombat.clear invalidates it");
                h.assertTrue(!PowerOperations.controlled(target,"root")&&target.getAttributeValue(Attributes.MOVEMENT_SPEED)>0&&target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Resumed lance code cannot create a root after exact-source cleanup or erase an independent potion");
                h.assertTrue(field.blades().equals(stoppedFrame.get()),"The canceled invocation cannot publish a later allocation frame after its cleanup callback");
                var frame=field.blades();int credited=field.hits();field.tick();
                h.assertTrue(hits[0]==1&&field.hits()==credited&&field.blades().equals(frame)&&PowerCombat.activeConstructs(f.player)==0,"A stale tick cannot produce later hits or write a new allocation frame");
                h.assertTrue(paid<before&&HunterMana.current(f.player)==paid,"The admitted original cast payment remains without refund or a second debit");
            }finally{NeoForge.EVENT_BUS.unregister(cancel);PowerCombat.clear(f.player);target.discard();}
        }h.succeed();
    }
}
