package com.huntersandgates.test;

import com.huntersandgates.bestiary.GreenSlimeEntity;
import com.huntersandgates.bestiary.MonsterEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class MonsterPilotGameTests {
    @GameTest(template = "empty", batch = "monster_pilot", timeoutTicks = 50)
    public static void slimeRegistrationAndNativeMelee(GameTestHelper helper) {
        var type = MonsterEntities.GREEN_SLIME.get();
        helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().equals("huntersgates:green_slime"), "Stable slime entity ID");
        for(int x=1;x<=5;x++) for(int z=1;z<=5;z++) helper.setBlock(new BlockPos(x,1,z), Blocks.STONE);
        var pos = helper.absolutePos(new BlockPos(2,2,2));
        var slime = type.create(helper.getLevel());
        var victim = EntityType.COW.create(helper.getLevel());
        helper.assertTrue(slime != null && victim != null, "Create actual native mobs");
        slime.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        victim.setPos(pos.getX()+1.65,pos.getY(),pos.getZ()+.5);
        victim.setNoAi(true);
        slime.setPersistenceRequired();
        helper.getLevel().addFreshEntity(slime);
        helper.getLevel().addFreshEntity(victim);
        helper.assertTrue(slime.getAttributeValue(Attributes.MAX_HEALTH)==16, "Registered attributes");
        helper.assertTrue(slime.attackStartTick()==-1L, "No persisted in-flight strike");
        float before=victim.getHealth();
        slime.setTarget(victim);
        helper.succeedWhen(() -> {
            helper.assertTrue(victim.getHealth()<before, "Actual AI attack damages the target");
            helper.assertTrue(slime.attackStartTick()>=0, "Attack start replicated to clients");
            helper.assertTrue(victim.getHealth()>=before-3, "One bounded damage event");
        });
    }
    @GameTest(template = "empty", batch = "monster_pilot", timeoutTicks = 65)
    public static void orcRegistrationAndOneNativeStrike(GameTestHelper helper) {
        var type=MonsterEntities.ORC_WARRIOR.get();
        helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().equals("huntersgates:orc_warrior"),"Stable orc ID");
        for(int x=1;x<=5;x++) for(int z=1;z<=5;z++) helper.setBlock(new BlockPos(x,1,z),Blocks.STONE);
        var pos=helper.absolutePos(new BlockPos(2,2,2));
        var orc=type.create(helper.getLevel());
        var victim=EntityType.COW.create(helper.getLevel());
        helper.assertTrue(orc!=null && victim!=null,"Create actual native mobs");
        orc.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        victim.setPos(pos.getX()+2.4,pos.getY(),pos.getZ()+.5);
        victim.setNoAi(true);orc.setPersistenceRequired();
        helper.getLevel().addFreshEntity(orc);helper.getLevel().addFreshEntity(victim);
        helper.assertTrue(orc.getAttributeValue(Attributes.MAX_HEALTH)==48,"Native orc health");
        helper.assertTrue(orc.getAttributeValue(Attributes.ATTACK_DAMAGE)==7,"Native orc damage");
        helper.assertTrue(orc.attackStartTick()==-1,"Attack state starts empty");
        float before=victim.getHealth();
        orc.setTarget(victim);
        helper.succeedWhen(()->{
            helper.assertTrue(victim.getHealth()<before,"Actual timed native orc attack");
            helper.assertTrue(orc.attackStartTick()>=0,"Attack start replicates");
            helper.assertTrue(victim.getHealth()>=before-7,"One bounded native damage event");
        });
    }
}
