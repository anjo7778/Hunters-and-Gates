package com.huntersandgates.test;

import com.huntersandgates.bestiary.MonsterEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class YoungDragonGameTests {
    @GameTest(template="empty",batch="monster_pilot",timeoutTicks=70)
    public static void dragonRegistersWithFlyingNavigationAndTimedNativeAttack(GameTestHelper helper){
        var type=MonsterEntities.YOUNG_DRAGON.get();
        helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().equals("huntersgates:young_dragon"),"Stable dragon ID");
        for(int x=1;x<=6;x++)for(int z=1;z<=5;z++)helper.setBlock(new BlockPos(x,1,z),Blocks.STONE);
        var pos=helper.absolutePos(new BlockPos(2,2,2));
        var dragon=type.create(helper.getLevel());
        var victim=EntityType.COW.create(helper.getLevel());
        helper.assertTrue(dragon!=null&&victim!=null,"Create actual mobs");
        dragon.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        victim.setPos(pos.getX()+3,pos.getY(),pos.getZ()+.5);
        victim.setNoAi(true);dragon.setPersistenceRequired();
        helper.getLevel().addFreshEntity(dragon);helper.getLevel().addFreshEntity(victim);
        helper.assertTrue(dragon.getNavigation() instanceof FlyingPathNavigation,"Native aerial pathfinding");
        helper.assertTrue(dragon.getMoveControl() instanceof FlyingMoveControl,"Native flight control");
        helper.assertTrue(dragon.isNoGravity(),"Flying mob has no gravity while alive");
        helper.assertTrue(dragon.getAttributeValue(Attributes.MAX_HEALTH)==140,"Registered dragon health");
        helper.assertTrue(dragon.getAttributeValue(Attributes.ATTACK_DAMAGE)==12,"Registered attack damage");
        helper.assertTrue(dragon.attackStartTick()==-1,"No persisted in-flight strike");
        float before=victim.getHealth();
        dragon.setTarget(victim);
        helper.succeedWhen(()->{
            helper.assertTrue(victim.getHealth()<before,"Actual server-controlled headbutt");
            helper.assertTrue(dragon.attackStartTick()>=0,"Synchronized attack start");
            helper.assertTrue(victim.getHealth()>=before-12,"Single bounded native impact");
        });
    }
}
