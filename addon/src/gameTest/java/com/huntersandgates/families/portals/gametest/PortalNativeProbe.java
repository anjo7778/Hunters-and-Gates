package com.huntersandgates.families.portals.gametest;

import com.huntersandgates.families.portals.PortalGraph;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public final class PortalNativeProbe implements FamilyGameTestProbe {
    private record Before(Vec3 position,boolean gravity,boolean physics,boolean noAi) {}
    private record Prepared(UUID id,List<PortalGraph.Node> nodes,int relinks) {}
    @Override public String familyId() { return "portals"; }
    @Override public boolean supports(PowerCatalog.Ability ability) {
        return ability.family().equals("portals") && ability.steps().stream().anyMatch(step -> step.text("handler","").startsWith("portals:"));
    }
    @Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability) {
        return ability.id().equals("portals_relink_thresholds")?List.of(new Prerequisite("portals_interlinked_thresholds",30)):List.of();
    }
    @Override public void beforePreparation(Context context) {
        // Independent bounded arena setup. This never casts, pays, restores a
        // native deadline or manufactures a movement-intent tag.
        var h=context.helper();
        for(int x=4;x<=25;x++) for(int z=4;z<=13;z++) {
            h.setBlock(new net.minecraft.core.BlockPos(x,1,z),net.minecraft.world.level.block.Blocks.STONE);
            for(int y=2;y<=5;y++) h.setBlock(new net.minecraft.core.BlockPos(x,y,z),net.minecraft.world.level.block.Blocks.AIR);
        }
        place(context,context.actor(),8.5,8.5);
        place(context,context.target(),24.5,8.5);
    }
    @Override public void beforeCast(Context context) {
        if(!context.ability().id().equals("portals_relink_thresholds")) {
            place(context,context.actor(),8.5,8.5);
            place(context,context.target(),24.5,8.5);
        }
    }
    private void place(Context context,net.minecraft.world.entity.LivingEntity entity,double x,double z) {
        var origin=Vec3.atLowerCornerOf(context.helper().absolutePos(net.minecraft.core.BlockPos.ZERO));
        entity.setPos(origin.add(x,2,z)); entity.setDeltaMovement(Vec3.ZERO);
        if(entity==context.actor()) { entity.setYRot(-90); entity.setXRot(0); entity.setYHeadRot(-90); }
    }
    @Override public Object capture(Context context) {
        if(context.ability().id().equals("portals_relink_thresholds")) {
            var graph=graphs(context).getFirst();
            context.helper().assertTrue(graph.relinkReady(),"The paid six-node preparation remains live before routing changes");
            return new Prepared(graph.getUUID(),graph.nodes(),graph.relinks());
        }
        var actor=context.actor();
        return new Before(actor.position(),actor.isNoGravity(),actor.noPhysics,actor instanceof Mob mob && mob.isNoAi());
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) { return 30; }
    private List<PortalGraph> graphs(Context context) {
        return context.helper().getLevel().getEntitiesOfClass(PortalGraph.class,context.actor().getBoundingBox().inflate(32),g -> g.ownedBy(context.actor()));
    }
    @Override public void verify(Context context,Object captured) {
        var graphs=graphs(context); context.helper().assertTrue(graphs.size()==1,"A real native action retains one finite portal graph");
        var graph=graphs.getFirst();
        if(context.npc()) com.mojang.logging.LogUtils.getLogger().info("Portal native matrix {}: {}",context.ability().id(),graph.diagnostic());
        context.helper().assertTrue(graph.leaseValid() && graph.sourceFamily().equals("portals"),"The graph retains its canonical source and lifecycle");
        if(captured instanceof Prepared before) {
            context.helper().assertTrue(graph.getUUID().equals(before.id()) && graph.relinks()==before.relinks()+1
                    && graph.relinkSource().equals(context.ability().id()),"Paid relinking changes the existing allocation once with canonical source credit");
            for(int i=0;i<6;i++) context.helper().assertTrue(graph.nodes().get(i).destination()!=before.nodes().get(i).destination()
                    && graph.nodes().get(i).feet().equals(before.nodes().get(i).feet()),"Relinking changes adjacency rather than endpoint coordinates");
        } else {
            var before=(Before)captured;
            context.helper().assertTrue(graph.nodes().size()==context.ability().steps().getFirst().integer("node_count",2)
                    && graph.transits()==1 && graph.lastArrival().distanceToSqr(graph.lastDeparture())>=9
                    && context.actor().position().distanceToSqr(before.position())>=4,
                    "One real self traversal reaches a validated exit without same-tick recursion or automatic rebound: "+context.ability().id()+" "+graph.diagnostic()+", start="+before.position()+", now="+context.actor().position());
            if(context.actor() instanceof net.solocraft.entity.HunterEntity hunter) {
                context.helper().assertTrue(graph.lastArrival().distanceToSqr(context.target().position())+1<graph.lastDeparture().distanceToSqr(context.target().position()),
                        "The exact real portal destination advances toward the current native threat");
                context.helper().assertTrue(!new com.huntersandgates.families.portals.PortalModule.GraphHandler().npcMayMove(hunter,context.ability().steps().getFirst()),
                        "Even a current approach intent cannot authorize transport outside the exact in-flight graph traversal");
            }
            context.helper().assertTrue(context.actor().isNoGravity()==before.gravity() && context.actor().noPhysics==before.physics()
                    && (!(context.actor() instanceof Mob mob) || mob.isNoAi()==before.noAi()),"Transit preserves native AI, collision and gravity flags");
        }
    }
}
