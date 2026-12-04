package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One paid ownership controller with a bounded set of real destructible collision surfaces. */
public final class SansBoneStructureController extends LeasedFamilyController {
    private SansBoneStructureLayout.Kind kind;private Vec3 center;private float initialHealth;
    private final List<SansBonePanel> panels=new ArrayList<>();
    private List<SansBoneStructureLayout.Panel> layout=List.of();
    private boolean admitted;
    public SansBoneStructureController(EntityType<? extends SansBoneStructureController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean initialize(FamilyExecution e){
        kind=SansBoneStructureLayout.Kind.fromHandler(e.step().text("handler",""));
        if(kind==null||!(e.actor() instanceof ServerPlayer)&&kind!=SansBoneStructureLayout.Kind.WALL)return false;
        layout=kind.panels();
        initialHealth=(float)(e.actor().getMaxHealth()*kind.healthFraction);
        if(!Float.isFinite(initialHealth)||initialHealth<=0)return false;
        initialHealth=(float)SansV2Scaling.durability(initialHealth,e.actor() instanceof ServerPlayer p?SansV2Evolution.refinement(p):0);
        if(kind==SansBoneStructureLayout.Kind.CAGE){
            var target=PowerTargets.aimed(e.actor(),kind.placement);if(target==null)return false;center=target.position();
        }else if(kind==SansBoneStructureLayout.Kind.FORTRESS)center=e.actor().position();
        else if(kind==SansBoneStructureLayout.Kind.WALL){
            Vec3 forward=PowerTargets.aim(e.actor()).multiply(1,0,1).normalize();if(forward.lengthSqr()<.01)return false;
            center=e.actor().position().add(forward.scale(3));
            if(Math.abs(forward.x)>Math.abs(forward.z))layout=List.of(new SansBoneStructureLayout.Panel(0,0,0,.35,3,5));
        }
        else {
            Vec3 eye=e.actor().getEyePosition(),end=PowerCombat.blockedEnd(e.level(),e.actor(),eye,eye.add(PowerTargets.aim(e.actor()).scale(kind.placement)));
            // The surface's top is the selected point. A small inset avoids an existing wall face.
            center=end.add(PowerTargets.aim(e.actor()).scale(-.2)).add(0,-.25,0);
        }
        // The ownership anchor stays above its own slab so solid activation cannot revoke its lease.
        setPos(center.add(0,kind==SansBoneStructureLayout.Kind.PLATFORM?.5:kind==SansBoneStructureLayout.Kind.WALL?3.25:0,0));return available(e);
    }
    public static AABB bounds(Vec3 center,SansBoneStructureLayout.Panel p){
        Vec3 at=center.add(p.x(),p.y(),p.z());return new AABB(at.x-p.width()/2,at.y,at.z-p.depth()/2,at.x+p.width()/2,at.y+p.height(),at.z+p.depth()/2);
    }
    private boolean available(FamilyExecution e){
        if(center==null||!e.planningValid()||center.distanceToSqr(e.actor().position())>kind.placement*kind.placement
                ||!PowerCombat.constructBudget(e.actor(),kind.panels().size()))return false;
        for(var panel:layout){
            AABB body=bounds(center,panel);
            if(!PowerCombat.isLoadedAndUnobstructed(e.level(),this,body)
                    ||!e.level().getEntitiesOfClass(LivingEntity.class,body,living->living.isAlive()).isEmpty())return false;
            if(kind==SansBoneStructureLayout.Kind.PLATFORM){
                AABB head=new AABB(body.minX,body.maxY,body.minZ,body.maxX,body.maxY+2,body.maxZ);
                if(!PowerCombat.isLoadedAndUnobstructed(e.level(),e.actor(),head))return false;
            }else{
                BlockPos below=BlockPos.containing(body.getCenter().x,body.minY-.05,body.getCenter().z);
                if(!e.level().hasChunkAt(below)||!e.level().getBlockState(below).isFaceSturdy(e.level(),below,net.minecraft.core.Direction.UP))return false;
            }
        }
        return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return kind!=null&&available(e);}
    @Override protected void serverTick(FamilyExecution e,int age){
        if(!admitted){
            if(!available(e)){discard();return;}admitted=true;
            for(var plan:layout){
                var panel=new SansBonePanel(SansBoneRegistration.PANEL.get(),e.level());panels.add(panel);
                if(!panel.bind(this,e.actor(),center,plan,initialHealth/kind.panels().size(),kind.buildTicks,kind.duration())
                        ||!e.level().addFreshEntity(panel)){discard();return;}
            }
        }
        panels.removeIf(SansBonePanel::isRemoved);
        if(panels.isEmpty())discard();
    }
    boolean owns(SansBonePanel panel){return panels.contains(panel)&&!isRemoved();}
    public List<SansBonePanel> panels(){return List.copyOf(panels);}
    public SansBoneStructureLayout.Kind kind(){return kind;}
    @Override protected void cleanup(FamilyExecution e){List.copyOf(panels).forEach(SansBonePanel::discard);panels.clear();}
}
