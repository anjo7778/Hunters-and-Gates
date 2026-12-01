package com.huntersandgates.families.teleportation.gametest;

import com.huntersandgates.families.teleportation.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.extensions.FamilyGameTestProbe;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class TeleportationNativeProbe implements FamilyGameTestProbe {
    private record Before(Vec3 position,float health,boolean gravity,boolean physics,boolean noAi,UUID allocation,int arrivals) {}
    private record Legacy(float health,boolean gravity,boolean physics,boolean noAi) {}
    @Override public String familyId() { return "teleportation"; }
    private boolean extension(PowerCatalog.Ability ability) { return ability.steps().stream().anyMatch(s->s.text("handler","").startsWith("teleportation:")); }
    @Override public boolean supports(PowerCatalog.Ability ability) { return ability.family().equals("teleportation")&&(extension(ability)
            ||ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.CONTROL&&s.text("mode","").equals("blink_strike"))); }
    @Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability) {
        if(!ability.steps().getFirst().text("handler","").equals("teleportation:arrive")) return List.of();
        return List.of(new Prerequisite(ability.id().equals("teleportation_return_step")?"teleportation_safe_anchor":"teleportation_instant_circuit",30));
    }
    @Override public void beforePreparation(Context c) {
        for(int x=4;x<=25;x++) for(int z=4;z<=13;z++) {
            c.helper().setBlock(new BlockPos(x,1,z),Blocks.STONE);
            for(int y=2;y<=5;y++) c.helper().setBlock(new BlockPos(x,y,z),Blocks.AIR);
        }
        place(c,c.actor(),8.5); place(c,c.target(),!extension(c.ability())?28.5:c.ability().id().equals("teleportation_return_step")?2.5:20.5);
        c.actor().setYRot(-90); c.actor().setXRot(0); c.actor().setYHeadRot(-90);
    }
    @Override public void beforeCast(Context c) {
        if(!extension(c.ability())) { place(c,c.actor(),8.5); place(c,c.target(),20.5); return; }
        if(c.ability().steps().getFirst().text("handler","").equals("teleportation:arrive")) {
            boolean returning=c.ability().id().equals("teleportation_return_step");
            place(c,c.actor(),returning?14.5:8.5); place(c,c.target(),returning?2.5:20.5);
        }
    }
    private void place(Context c,LivingEntity entity,double x) {
        var origin=Vec3.atLowerCornerOf(c.helper().absolutePos(BlockPos.ZERO)); entity.setPos(origin.add(x,2,8.5)); entity.setDeltaMovement(Vec3.ZERO);
    }
    @Override public Object capture(Context c) {
        if(!extension(c.ability())) return new Legacy(c.target().getHealth(),c.actor().isNoGravity(),c.actor().noPhysics,c.actor() instanceof Mob mob&&mob.isNoAi());
        var books=TeleportationModule.books(c.actor()); var book=books.isEmpty()?null:books.getFirst();
        return new Before(c.actor().position(),c.target().getHealth(),c.actor().isNoGravity(),c.actor().noPhysics,c.actor() instanceof Mob mob&&mob.isNoAi(),book==null?null:book.getUUID(),book==null?0:book.arrivals());
    }
    @Override public int maximumObservationTicks(PowerCatalog.Ability ability) { return extension(ability)?8:30; }
    @Override public void verify(Context c,Object captured) {
        if(captured instanceof Legacy before) {
            c.helper().assertTrue(c.target().getHealth()<before.health(),"The legacy native moving technique confirms an actual hostile hit after its current tactical admission");
            c.helper().assertTrue(c.actor().isNoGravity()==before.gravity()&&c.actor().noPhysics==before.physics()&&(!(c.actor() instanceof Mob mob)||mob.isNoAi()==before.noAi()),"Controlled fixture geometry preserves native AI, collision and gravity ownership");
            return;
        }
        var before=(Before)captured; var books=TeleportationModule.books(c.actor()); c.helper().assertTrue(books.size()==1,"One canonical finite stored-pose allocation remains live"); var book=books.getFirst();
        c.helper().assertTrue(c.actor().isNoGravity()==before.gravity()&&c.actor().noPhysics==before.physics()&&(!(c.actor() instanceof Mob mob)||mob.isNoAi()==before.noAi()),"Arrival frames preserve native AI, gravity and collision ownership");
        if(before.allocation()!=null) {
            c.helper().assertTrue(book.getUUID().equals(before.allocation())&&book.arrivals()==before.arrivals()+1&&c.actor().position().distanceToSqr(before.position())>=4,
                    "A separately paid actual native action reaches an original validated frame once");
            c.helper().assertTrue(book.arrivalSource().equals(c.ability().id())&&book.frames().stream().filter(f->f.state()==1).count()==book.arrivals(),"Only confirmed native transport marks a consumed frame successful under the canonical dependent source");
            if(c.ability().id().equals("teleportation_displaced_strike")) c.helper().assertTrue(c.target().getHealth()<before.health(),"The real arrival is followed by an actual revalidated native strike");
        } else {
            c.helper().assertTrue(book.frames().size()==c.ability().steps().getFirst().integer("node_count",1)&&!book.getType().canSerialize(),"The paid utility records a finite unsaved set of native arrival volumes");
            for(var frame:book.frames()) c.helper().assertTrue(frame.state()==0&&PowerTargets.standable(c.actor(),frame.feet()),"Each newly stored arrival has actual loaded full-body native support and clearance");
        }
    }
}
