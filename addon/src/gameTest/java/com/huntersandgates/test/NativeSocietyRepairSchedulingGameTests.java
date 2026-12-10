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
    @GameTest(template="empty",batch="huntersgates_citylife",timeoutTicks=160)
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

    @GameTest(template="empty",batch="huntersgates_citylife",timeoutTicks=160)
    public static void overlappingDamageRetainsOnePendingClaimAndAllowsLaterDamage(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true)){
            var level=fixture.level;var state=fixture.state;var shop=fixture.shop;
            long cycle=CityLifeService.cycle(level.getServer()),treasury=state.publicBalance(0),money=state.totalGold();
            var first=new BlockPos(shop.footprint().minX()+2,shop.groundY()+1,shop.footprint().minZ()+4);
            var second=first.offset(4,0,0);
            helper.assertTrue(state.repairs().isEmpty(),"A fresh fixture has no competing repair job");
            level.setBlock(first,Blocks.BRICKS.defaultBlockState(),3);
            level.setBlock(second,Blocks.BRICKS.defaultBlockState(),3);
            CityReconstruction.observe(level,List.of(first));
            var original=state.repairs().iterator().next();
            helper.assertTrue(original.blocks().size()==1,"The initial original native block is retained");
            CityReconstruction.observe(level,List.of(first,first));
            helper.assertTrue(state.repairs().size()==1&&state.repairs().contains(original),
                    "Repeated threatened observation retains the original unpaid job instead of opening a second claim");
            CityReconstruction.observe(level,List.of(first,second,second));
            helper.assertTrue(state.repairs().size()==2&&state.repairs().stream().mapToInt(j->j.blocks().size()).sum()==2
                    &&state.repairs().contains(original)&&state.repairs().stream().anyMatch(j->j!=original
                    &&j.blocks().getFirst().position().x()==second.getX()),
                    "A mixed overlapping observation admits only its distinct new original block");
            var reloaded=CityLifeCodec.decode(CityLifeCodec.encode(state));
            helper.assertTrue(reloaded.repairs().size()==2&&reloaded.repairs().stream().mapToInt(j->j.blocks().size()).sum()==2
                    &&reloaded.repairs().stream().anyMatch(j->j.id().equals(original.id())&&j.blocks().equals(original.blocks())),
                    "Saved original claims retain their identity and one record per outstanding block");
            level.setBlock(first,Blocks.AIR.defaultBlockState(),3);
            level.setBlock(second,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(CityReconstruction.advance(level,state,cycle+1,8)==2
                    &&state.repairs().stream().allMatch(j->j.complete())
                    &&level.getBlockState(first).is(Blocks.BRICKS)&&level.getBlockState(second).is(Blocks.BRICKS)
                    &&state.publicBalance(0)==treasury-2&&state.totalGold()==money,
                    "Only the two actual missing originals receive repair work and conserved fees");
            CityReconstruction.observe(level,List.of(first));
            helper.assertTrue(state.repairs().size()==3&&state.repairs().stream().filter(j->!j.complete()).count()==1,
                    "The previously repaired original is eligible for a new incident");
            level.setBlock(first,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(CityReconstruction.advance(level,state,cycle+1,8)==1
                    &&level.getBlockState(first).is(Blocks.BRICKS)&&state.publicBalance(0)==treasury-3
                    &&state.totalGold()==money,
                    "A genuine later loss is repaired and paid once; completed history cannot suppress it");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="huntersgates_citylife",timeoutTicks=160)
    public static void largeIncidentRetainsLaterNativeClaimsAcrossReload(GameTestHelper helper)throws Exception {
        try(var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true)){
            var level=fixture.level;var state=fixture.state;var shop=fixture.shop;
            long cycle=CityLifeService.cycle(level.getServer()),treasury=state.publicBalance(0),money=state.totalGold();
            var points=new ArrayList<BlockPos>();
            for(int i=0;i<140;i++){
                var p=new BlockPos(shop.footprint().minX()+2+i%12,shop.groundY()+1,shop.footprint().minZ()+2+i/12);
                helper.assertTrue(level.hasChunkAt(p),"Original fixture's repair position is loaded");
                level.setBlock(p,Blocks.BRICKS.defaultBlockState(),3);points.add(p);
            }
            CityReconstruction.observe(level,points);
            var jobs=List.copyOf(state.repairs());
            helper.assertTrue(jobs.size()==2&&jobs.get(0).blocks().size()==128&&jobs.get(1).blocks().size()==12,
                    "One native observation retains all 140 original records in existing bounded jobs");
            CityReconstruction.observe(level,points);
            helper.assertTrue(state.repairs().size()==2&&state.publicBalance(0)==treasury&&state.totalGold()==money,
                    "Repeated observation neither duplicates unpaid claims nor spends funds");
            for(var p:points.subList(128,140))level.setBlock(p,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(CityReconstruction.advance(level,state,cycle+1,8)==0&&state.publicBalance(0)==treasury,
                    "The original inspection budget does not pay for intact records");
            var recovered=CityLifeCodec.decode(CityLifeCodec.encode(state));
            helper.assertTrue(recovered.repairs().iterator().next().id().equals(jobs.get(1).id()),
                    "Saved scheduling retains the later batch ahead of the inspected original job");
            helper.assertTrue(CityReconstruction.advance(level,recovered,cycle+1,8)==8
                    &&points.subList(128,136).stream().allMatch(p->level.getBlockState(p).is(Blocks.BRICKS))
                    &&points.subList(136,140).stream().allMatch(p->level.getBlockState(p).isAir())
                    &&recovered.publicBalance(0)==treasury-8&&recovered.totalGold()==money,
                    "The later batch performs only eight actual native writes and conserved fees within the unchanged pass budget");
        }
        helper.succeed();
    }
}
