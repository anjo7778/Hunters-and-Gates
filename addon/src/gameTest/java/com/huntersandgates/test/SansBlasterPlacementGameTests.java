package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansBlasterPlacement;
import com.huntersandgates.families.sans.SansBlasterPlacement.Mode;
import com.huntersandgates.families.sans.SansBlasterPlacement.Settings;
import com.huntersandgates.families.sans.SansBlasterProfiles;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real native terrain, target visibility, entity-ticking and recorded view;
 * these planning checks do not claim a helper itself casts or damages. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansBlasterPlacementGameTests {
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;final TestHunters f;final Mob target;final Vec3 personal;
        Fixture(GameTestHelper h){
            this.h=h;f=FormationGameTests.prepare(h,PowerMastery.MASTER);
            f.state().Level=81;f.state().prevLevel=81;PowerProfiles.ensureAwakening(f.player);
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            for(int x=2;x<=28;x++)for(int z=2;z<=28;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            BlockPos point=h.absolutePos(new BlockPos(12,2,8));f.player.setPos(point.getX()+.5,point.getY(),point.getZ()+.5);
            f.player.setNoGravity(true);f.player.setYRot(0);f.player.setXRot(0);
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(12,2,16));target.setNoGravity(true);target.setYRot(0);target.setXRot(0);
            personal=f.player.getEyePosition().add(1,.6,1);
        }
        SansBlasterPlacement.Director director(Mode mode){return new SansBlasterPlacement.Director(UUID.randomUUID(),new Settings(mode,null,null));}
        SansBlasterPlacement.Placement place(SansBlasterPlacement.Director d){return d.place(f.player,target,0,12,personal,32,32,1,12);}
        @Override public void close(){target.discard();PowerCombat.clear(f.player);f.close();}
    }

    @GameTest(template="formation_arena",batch="sans_blaster_director",setupTicks=4,timeoutTicks=80)
    public static void blasterDirectorUsesObservedModesAndImmutableNativeCastSettings(GameTestHelper h){
        try(var t=new Fixture(h)){
            for(var mode:Mode.values()){
                if(mode==Mode.MANUAL)continue;
                t.target.setDeltaMovement(mode==Mode.PREDICTIVE?new Vec3(.2,0,0):Vec3.ZERO);
                var d=t.director(mode);var placed=t.place(d);
                h.assertTrue(placed!=null,"Native clear terrain admits "+mode+" placement");
                h.assertTrue(d.candidatesLastUpdate()<=8,"One director update considers at most eight formation anchors");
                h.assertTrue(SansBlasterPlacement.valid(t.f.player,t.target,placed,32,32,1),"Actual node body, observed target and mouth ray remain valid");
                if(mode==Mode.PERSONAL)h.assertTrue(placed.origin().equals(t.personal),"Personal retains the authored origin exactly");
                else h.assertTrue(placed.origin().distanceToSqr(t.target.getEyePosition())<=144,"Remote placement stays in the target's twelve-block neighborhood");
                if(mode==Mode.BLIND_SPOT)h.assertTrue(placed.origin().subtract(t.target.getEyePosition()).dot(t.target.getLookAngle())<0,"Blind Spot uses the actual observed target facing");
                if(mode==Mode.AERIAL)h.assertTrue(placed.origin().y>t.target.getEyeY()+5,"Aerial creates a visibly elevated warned lane");
                if(mode==Mode.PREDICTIVE)h.assertTrue(placed.aimPoint().x>t.target.getEyePosition().x+.5,"Predictive projects real native velocity without reading future input");
            }
            h.assertTrue(SansBlasterPlacement.mode(t.f.player,Mode.BLIND_SPOT),"The owner may select future placement independently of a cast slot");
            var quote=SansBlasterProfiles.snapshot(t.f.player,PowerCatalog.get().abilities().get("gaster_blaster"));
            SansBlasterPlacement.mode(t.f.player,Mode.AERIAL);
            h.assertTrue(quote.placement().mode()==Mode.BLIND_SPOT&&quote.priceMultiplier()==1&&quote.modified(),
                    "A captured Standard quote keeps its placement and unchanged price after a later preference edit");
            h.setBlock(new BlockPos(12,3,20),Blocks.STONE);
            h.assertTrue(SansBlasterPlacement.mark(t.f.player)&&SansBlasterPlacement.mode(t.f.player,Mode.MANUAL),"Manual marks an actually traced loaded point under the server view");
            var manual=new SansBlasterPlacement.Director(UUID.randomUUID(),SansBlasterPlacement.snapshot(t.f.player));
            var placed=manual.place(t.f.player,t.target,0,1,t.personal,32,32,1,12);
            h.assertTrue(placed!=null&&placed.mode()==Mode.MANUAL,"The saved manual point is revalidated against this node's own target and range");
        }
        h.succeed();
    }

    @GameTest(template="formation_arena",batch="sans_blaster_director",setupTicks=4,timeoutTicks=80)
    public static void blasterDirectorRejectsActualCoverRangeAndUnloadedBodiesWithoutLoadingChunks(GameTestHelper h){
        try(var t=new Fixture(h)){
            var d=t.director(Mode.AERIAL);var placed=t.place(d);
            h.assertTrue(placed!=null,"The initial source has a valid observed elevated placement");
            h.assertTrue(d.place(t.f.player,t.target,0,12,t.personal,4,32,1,12)==null
                    &&d.place(t.f.player,t.target,0,12,t.personal,32,4,1,12)==null,
                    "A larger sibling profile or activity envelope cannot lend its range to this node");
            var rear=new SansBlasterPlacement.Placement(t.f.player.getEyePosition().add(0,.6,-5),t.target.getEyePosition(),Mode.PERSONAL);
            h.assertTrue(rear.origin().distanceToSqr(rear.aimPoint())>100
                    &&SansBlasterPlacement.valid(t.f.player,t.target,rear,32,10,1),
                    "Source activity bounds owner-to-target separately from this node's longer permitted muzzle path");
            var outside=new SansBlasterPlacement.Placement(t.target.getEyePosition().add(13,0,0),t.target.getEyePosition(),Mode.SURROUND);
            h.assertTrue(!SansBlasterPlacement.valid(t.f.player,t.target,outside,32,32,1),"Target placement allowance ends at twelve blocks");
            BlockPos body=BlockPos.containing(placed.origin());h.getLevel().setBlockAndUpdate(body,Blocks.STONE.defaultBlockState());
            h.assertTrue(!SansBlasterPlacement.valid(t.f.player,t.target,placed,32,32,1),"A real obstructed muzzle body invalidates the existing plan");
            h.getLevel().setBlockAndUpdate(body,Blocks.AIR.defaultBlockState());
            BlockPos mouth=BlockPos.containing(placed.origin().add(placed.aimPoint()).scale(.5));h.getLevel().setBlockAndUpdate(mouth,Blocks.STONE.defaultBlockState());
            h.assertTrue(!SansBlasterPlacement.valid(t.f.player,t.target,placed,32,32,1),"Real new cover on the mouth ray stops an already prepared lane");
            h.getLevel().setBlockAndUpdate(mouth,Blocks.AIR.defaultBlockState());
            for(int y=2;y<=4;y++)h.setBlock(new BlockPos(12,y,12),Blocks.STONE);
            h.assertTrue(t.place(t.director(Mode.BLIND_SPOT))==null,"A hidden target cannot be revealed by Blind Spot positioning");
            Vec3 unavailable=null;
            for(int offset=32;offset<=1008;offset+=16){
                Vec3 point=t.f.player.getEyePosition().add(offset,0,0);BlockPos block=BlockPos.containing(point);
                if(h.getLevel().getChunkSource().getChunkNow(block.getX()>>4,block.getZ()>>4)==null){unavailable=point;break;}
            }
            h.assertTrue(unavailable!=null,"Fixture has a genuinely unavailable neighboring chunk");
            int before=h.getLevel().getChunkSource().getLoadedChunksCount();
            var unloaded=new SansBlasterPlacement.Director(UUID.randomUUID(),new Settings(Mode.MANUAL,h.getLevel().dimension().location(),unavailable));
            h.assertTrue(unloaded.place(t.f.player,null,0,1,t.personal,1024,1024,1,12)==null
                    &&h.getLevel().getChunkSource().getLoadedChunksCount()==before,"Rejected remote planning never acquires or force-loads missing chunks");
        }
        h.succeed();
    }

    @GameTest(template="formation_arena",batch="sans_blaster_director",setupTicks=4,timeoutTicks=80)
    public static void blasterDirectorSingleCastPaysOnceKeepsItsTrackedSourceAndActuallyFiresFromWarnedMuzzle(GameTestHelper h){
        try(var t=new Fixture(h)){
            var player=t.f.player;var ability=PowerCatalog.get().abilities().get("gaster_blaster");
            t.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);t.target.setHealth(1000);
            SansBlasterPlacement.mode(player,Mode.BLIND_SPOT);
            double before=HunterMana.current(player);int price=HunterMana.cost(player,net.solocraft.api.AbilityCost.valueOf(ability.cost()));
            HunterAbilityRegistry.cast(player,ability.name());
            var sources=h.getLevel().getEntitiesOfClass(PowerConstructEntity.class,player.getBoundingBox().inflate(8),
                    source->source.ownedBy(player)&&source.kind()==PowerConstructEntity.BLASTER&&!source.isRemoved());
            h.assertTrue(sources.size()==1,"Actual native cast retains one owner-near tracked controller");
            var source=sources.getFirst();Vec3 muzzle=source.muzzlePosition();
            h.assertTrue(source.renderAdmitted()&&HunterMana.current(player)==before-price&&AbilityCooldowns.isOnCooldown(player,"huntersgates",ability.id()),
                    "Position choice commits the original Standard native price and one cooldown");
            h.assertTrue(muzzle.distanceToSqr(source.position())>1&&muzzle.subtract(t.target.getEyePosition()).dot(t.target.getLookAngle())<0,
                    "The synchronized physical muzzle is behind the actual observed target while its logical source remains tracked");
            SansBlasterPlacement.mode(player,Mode.AERIAL);
            for(int i=0;i<source.visualChargeTicks()-1;i++)source.tick();
            h.assertTrue(source.muzzlePosition().equals(muzzle)&&t.target.getHealth()==1000,"Later settings cannot relocate the warned source or shorten its original charge");
            source.tick();
            h.assertTrue(t.target.getHealth()<1000&&source.beamLength()>0&&HunterMana.current(player)==before-price,
                    "The real native hit starts from the warned remote muzzle with no second payment");
            PowerCombat.clear(player);AbilityCooldowns.clear(player,"huntersgates",ability.id());
            SansBlasterPlacement.mode(player,Mode.MANUAL);before=HunterMana.current(player);
            HunterAbilityRegistry.cast(player,ability.name());
            h.assertTrue(HunterMana.current(player)==before&&!AbilityCooldowns.isOnCooldown(player,"huntersgates",ability.id())&&PowerCombat.activeConstructs(player)==0,
                    "Missing manual placement rejects before native payment, cooldown or effects");
        }
        h.succeed();
    }
}
