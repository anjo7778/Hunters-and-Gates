package com.huntersandgates.test;

import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityReconstruction;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyRepairSchedulingGameTests {
    @GameTest(template="empty",batch="huntersgates_repairscheduling",timeoutTicks=160)
    public static void blockedRepairsDoNotStarveLaterWorkAcrossSaveReload(GameTestHelper helper)throws Exception {
        var occupants=new ArrayList<Husk>();
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true)){
            var level=fixture.level;var state=fixture.state;var shop=fixture.shop;
            long cycle=CityLifeService.cycle(level.getServer()),treasury=state.publicBalance(0),total=state.totalGold();
            var points=new ArrayList<BlockPos>();
            for(int i=0;i<9;i++){
                var point=new BlockPos(shop.footprint().minX()+2+(i%3)*4,shop.groundY()+1,shop.footprint().minZ()+4+(i/3)*3);
                points.add(point);level.setBlock(point,Blocks.BRICKS.defaultBlockState(),3);
                CityReconstruction.observe(level,List.of(point));level.setBlock(point,Blocks.AIR.defaultBlockState(),3);
                if(i<8){
                    var body=EntityType.HUSK.create(level);body.setNoAi(true);body.setNoGravity(true);body.setPos(Vec3.atBottomCenterOf(point));
                    helper.assertTrue(level.addFreshEntity(body),"A real occupant prevents overwriting the earlier block");occupants.add(body);
                }
            }
            var later=state.repairs().stream().filter(j->j.blocks().getFirst().position().x()==points.getLast().getX()
                    &&j.blocks().getFirst().position().z()==points.getLast().getZ()).findFirst().orElseThrow();
            helper.assertTrue(CityReconstruction.advance(level,state,cycle+1,8)==0&&state.publicBalance(0)==treasury
                    &&state.repairs().stream().noneMatch(j->j.complete()),"First unchanged eight-item budget retains all actually occupied work");
            helper.assertTrue(state.repairs().iterator().next().id().equals(later.id()),
                    "The unexamined runnable job becomes first without skipping any blocked work");
            var recovered=CityLifeCodec.decode(CityLifeCodec.encode(state));
            helper.assertTrue(recovered.repairs().iterator().next().id().equals(later.id()),"Existing save order retains fair scheduling across reload");
            helper.assertTrue(CityReconstruction.advance(level,recovered,cycle+1,8)==1
                    &&level.getBlockState(points.getLast()).is(Blocks.BRICKS)
                    &&points.subList(0,8).stream().allMatch(p->level.getBlockState(p).isAir())
                    &&recovered.repairs().stream().filter(j->!j.complete()).count()==8
                    &&recovered.publicBalance(0)==treasury-1&&recovered.totalGold()==total,
                    "Later real work completes within the same budget after reload, with unchanged protection and one conserved payment");
        }finally{occupants.forEach(Husk::discard);}
        helper.succeed();
    }
}
