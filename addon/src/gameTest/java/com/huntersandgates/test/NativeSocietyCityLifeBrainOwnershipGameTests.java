package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Authored original-biography publication component. This does not qualify
 * autonomous employment, movement, wages or a separate-process daily schedule. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyCityLifeBrainOwnershipGameTests {
    private NativeSocietyCityLifeBrainOwnershipGameTests(){}
    @GameTest(template="empty",batch="huntersgates_citylife_joined_brain",
            timeoutTicks=NativeFixtureReadiness.SETUP_TICK_BACKSTOP+40)
    public static void nativeJoinedCityLifeViewRetainsItsOriginalScheduleAndBrain(GameTestHelper helper)throws Exception{
        NativeSocietyCityLifeGameTests.whenResidenceReady(helper,(fixture,observer)->{
            var person=fixture.state.civilians().stream().findFirst().orElseThrow();
            var level=fixture.level;var source=CityLifeCodec.encode(fixture.state);
            var at=fixture.apartment.entrance();var memory=GlobalPos.of(level.dimension(),at);
            Villager owned=null,unmanaged=null;
            try{
                helper.assertTrue(level.getEntity(person.id())==null,"The original ready biography has no competing native view");
                owned=EntityType.VILLAGER.create(level);unmanaged=EntityType.VILLAGER.create(level);
                helper.assertTrue(owned!=null&&unmanaged!=null,"Two original native body candidates are available");
                owned.setUUID(person.id());owned.setPersistenceRequired();owned.setPos(Vec3.atBottomCenterOf(at));
                owned.getPersistentData().putBoolean(CityLifeService.CIVILIAN_TAG,true);
                owned.getBrain().setMemory(MemoryModuleType.POTENTIAL_JOB_SITE,memory);
                helper.assertTrue(owned.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).isPresent(),
                        "The actual initial view contains a competing vanilla job nomination before publication");
                helper.assertTrue(level.addFreshEntity(owned),"The same original resident receives its normal native publication");
                CityLifeService.joined(level,owned);
                helper.assertTrue(level.getEntity(person.id())==owned&&owned.isAlive()&&!owned.isNoAi()
                                &&!owned.isNoGravity()&&!owned.noPhysics&&!owned.isPassenger()
                                &&owned.position().equals(Vec3.atBottomCenterOf(at))
                                &&owned.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).isEmpty()
                                &&owned.getBrain().getMemory(MemoryModuleType.JOB_SITE).isEmpty(),
                        "Original publication releases competing vanilla jobs while retaining real AI, gravity, position and identity");
                var brain=owned.getBrain();CityLifeService.joined(level,owned);
                helper.assertTrue(owned.getBrain()==brain&&source.equals(CityLifeCodec.encode(fixture.state)),
                        "Repeated original publication observations preserve the configured brain and every economic owner");
                unmanaged.getBrain().setMemory(MemoryModuleType.POTENTIAL_JOB_SITE,memory);
                var ordinaryBrain=unmanaged.getBrain();CityLifeService.joined(level,unmanaged);
                helper.assertTrue(unmanaged.getBrain()==ordinaryBrain
                                &&unmanaged.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).orElseThrow().equals(memory)
                                &&source.equals(CityLifeCodec.encode(fixture.state)),
                        "An ordinary unowned villager keeps its original job nomination without changing the city");
            }finally{
                if(owned!=null)owned.discard();if(unmanaged!=null)unmanaged.discard();
            }
        });
    }
}
