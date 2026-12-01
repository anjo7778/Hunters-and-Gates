package com.huntersandgates.families.water.gametest;

import com.huntersandgates.families.water.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.society.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Wolf;
import net.solocraft.api.*;
import net.solocraft.entity.HunterEntity;

/** Matrix supplies actual admitted player/managed-NPC casts; these are observations, not awards. */
final class ReadyWaterStatusProbe implements FamilyGameTestProbe {
    private final Map<UUID,Wolf> pets=new HashMap<>();
    private final Map<UUID,EmbeddedPlayerTicks> ticks=new HashMap<>();
    private record Before(LivingEntity patient,double mana,int cost,long tick,UUID nativeHunter) {}
    public String familyId(){return "water";}
    public boolean supports(PowerCatalog.Ability ability){return Set.of(ReadyWaterModule.SELF,ReadyWaterModule.ALLY,ReadyWaterModule.HOSTILE).contains(ability.id());}
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability){return 10;}
    @Override public void beforePreparation(Context context){
        cleanup(context);
        if(context.actor() instanceof ServerPlayer player)ticks.put(player.getUUID(),EmbeddedPlayerTicks.start(context.helper(),player));
        if(!context.ability().id().equals(ReadyWaterModule.ALLY))return;
        var pet=EntityType.WOLF.create(context.helper().getLevel());context.helper().assertTrue(pet!=null,"Native ally fixture exists");
        pet.setTame(true,true);pet.setOwnerUUID(context.actor().getUUID());pet.setOrderedToSit(true);pet.setNoGravity(true);
        pet.setPos(context.actor().position().add(1.5,0,1.5));
        context.helper().assertTrue(context.helper().getLevel().addFreshEntity(pet)&&PowerTargets.ally(context.actor(),pet),
                "A real tamed ally uses the actual player/native-hunter owner UUID and existing canonical friendly relation");
        pets.put(context.actor().getUUID(),pet);
        context.helper().testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo test){}
            public void testPassed(GameTestInfo test,GameTestRunner runner){cleanup(context);}
            public void testFailed(GameTestInfo test,GameTestRunner runner){cleanup(context);}
            public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){cleanup(context);}
        });
    }
    public void cleanup(Context context){var driver=ticks.remove(context.actor().getUUID());if(driver!=null)driver.close();var pet=pets.remove(context.actor().getUUID());if(pet!=null)pet.discard();}
    public Object capture(Context context){
        LivingEntity patient=context.ability().id().equals(ReadyWaterModule.SELF)?context.actor():
                context.ability().id().equals(ReadyWaterModule.ALLY)?pets.get(context.actor().getUUID()):context.target();
        var step=context.ability().steps().getLast();var effect=BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(step.text("effect",""))).orElseThrow();
        context.helper().assertTrue(patient!=null&&patient.isAlive()&&!patient.hasEffect(effect),"The canonical patient has a genuinely free status slot");
        UUID nativeHunter=null;
        if(context.npc()){
            var hunter=(HunterEntity)context.actor();nativeHunter=SocietyPowerAccess.identity(hunter).orElseThrow();
            context.helper().assertTrue(SocietyPowerAccess.isManaged(hunter)&&NativePowerStorage.state(hunter).orElseThrow().hunterId().equals(nativeHunter),
                    "NPC proof uses the real managed native character and its existing profile-owned power state");
        }
        return new Before(patient,context.npc()?0:HunterMana.current(context.actor()),context.npc()?0:HunterMana.cost(context.actor(),com.huntersandgates.power.PowerAbilities.byId(context.ability().id()).cost()),patient.tickCount,nativeHunter);
    }
    @Override public void afterCast(Context context,Object value){
        var before=(Before)value;
        if(context.actor() instanceof ServerPlayer player)context.helper().assertTrue(HunterMana.current(player)==before.mana()-before.cost()
                        &&AbilityCooldowns.isOnCooldown(player,"huntersgates",context.ability().id()),"One real player cast pays the native mana/cooldown once");
        else{
            var hunter=(HunterEntity)context.actor();var state=NativePowerStorage.state(hunter).orElseThrow();
            context.helper().assertTrue(state.hunterId().equals(before.nativeHunter())&&!state.ready(context.ability().id(),hunter.getServer().overworld().getGameTime()),
                    "The real managed NPC retains its native identity and committed profile-owned cooldown; the matrix checks native fatigue payment");
        }
    }
    public void verify(Context context,Object value){
        var before=(Before)value;var h=context.helper();
        var controllers=h.getLevel().getEntitiesOfClass(ReadyWaterStatus.class,context.actor().getBoundingBox().inflate(12),e->e.ownedBy(context.actor())&&e.sourceAbility().equals(context.ability().id()));
        h.assertTrue(controllers.size()==1,"One canonical paid EXTENSION owns one bounded status source");
        var controller=controllers.getFirst();var key=ResourceLocation.parse(context.ability().steps().getLast().text("effect",""));
        var effect=BuiltInRegistries.MOB_EFFECT.getHolder(key).orElseThrow();var current=before.patient().getEffect(effect);
        h.assertTrue(controller.patient()==before.patient()&&controller.leaseValid()&&current!=null&&current.getAmplifier()==0
                        &&Math.abs(current.getDuration()-(80-(before.patient().tickCount-before.tick())))<=1,
                "The declared self/ally/hostile recipient has the exact admitted amplifier and naturally elapsed duration: "+context.ability().id()
                        +" actual="+current+" elapsed="+(before.patient().tickCount-before.tick())+" correctPatient="+(controller.patient()==before.patient())+" lease="+controller.leaseValid());
        h.assertTrue(controller.releaseProof()==PowerRuntime.StatusRelease.RELEASED&&!before.patient().hasEffect(effect)
                        &&controller.releaseProof()==PowerRuntime.StatusRelease.NONE,
                "Exact-source release is truthful, idempotent and removes only the admitted source contribution");
        cleanup(context);
    }
}
