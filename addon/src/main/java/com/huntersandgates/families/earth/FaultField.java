package com.huntersandgates.families.earth;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** One finite controller, fixed prepared ground plane and at most nine visual stone extrusions.
 * The stones are temporary presentation, never placed blocks, collision walls or drops. */
public final class FaultField extends LeasedFamilyController {
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(FaultField.class,EntityDataSerializers.COMPOUND_TAG);
    public record Cell(Vec3 position,int phase){}
    private record Node(Vec3 position,int ordinal){}
    private final List<Node> nodes=new ArrayList<>();
    private final Set<LivingEntity> held=new HashSet<>();
    private boolean terraces; private int charge,hits;
    public FaultField(EntityType<? extends FaultField> type,Level level){super(type,level);}
    protected void defineFamilyData(SynchedEntityData.Builder builder){builder.define(FRAME,new CompoundTag());}
    protected boolean initialize(FamilyExecution execution){
        setPos(execution.actor().position());
        var forward=PowerTargets.aim(execution.actor()).multiply(1,0,1).normalize();
        if(forward.lengthSqr()<.5)return false;
        var right=new Vec3(forward.z,0,-forward.x);
        terraces=execution.step().text("mode","").equals("terraces");
        charge=execution.step().integer("charge_ticks",12);
        int count=execution.step().integer("node_count",0);
        for(int i=0;i<count;i++){
            double ahead=terraces?3+(i/3)*2:3+i*2;
            double side=terraces?(i%3-1)*2:0;
            var node=position().add(forward.scale(ahead)).add(right.scale(side));
            if(connected(execution,node))nodes.add(new Node(node,i));
            else if(!terraces)break; // A pit or wall severs the advancing fault.
        }
        if(nodes.isEmpty()||execution.hostiles(16,16).stream().noneMatch(t->covered(t)))return false;
        publish(0);return true;
    }
    private boolean connected(FamilyExecution execution,Vec3 end){
        // Validate the complete visible extrusion as well as the narrow route.
        if(!execution.loaded(new AABB(end.add(-1.05,.04,-1.05),end.add(1.05,1.5,1.05))))return false;
        var delta=end.subtract(position()); int samples=(int)Math.ceil(delta.length()*2);
        for(int i=0;i<=samples;i++){
            var sample=position().add(delta.scale(i/(double)Math.max(1,samples)));
            var support=BlockPos.containing(sample.add(0,-.08,0));
            if(!execution.level().hasChunkAt(support)||!execution.level().getBlockState(support).isFaceSturdy(execution.level(),support,Direction.UP)
                    ||!execution.loaded(new AABB(sample.add(-.2,.04,-.2),sample.add(.2,1.5,.2))))return false;
        }
        var eye=end.add(0,1,0);
        return PowerCombat.blockedEnd(execution.level(),execution.actor(),execution.actor().getEyePosition(),eye).distanceToSqr(eye)<.001;
    }
    private boolean grounded(LivingEntity target){
        var support=BlockPos.containing(target.position().add(0,-.08,0));
        return target.level()==level()&&level().hasChunkAt(support)
                &&level().getBlockState(support).isFaceSturdy(level(),support,Direction.UP);
    }
    private boolean covered(LivingEntity target){
        return grounded(target)&&Math.abs(target.getY()-getY())<.7&&nodes.stream().anyMatch(n->target.position().distanceToSqr(n.position())<=1.7*1.7);
    }
    private int phase(Node node,int age){return age-charge-(terraces?0:node.ordinal()*6);}
    private boolean active(Node node,int age){int phase=phase(node,age);return phase>=0&&(terraces||phase<=16);}
    protected void serverTick(FamilyExecution execution,int age){
        if(age%2!=0)return;
        // Recheck each meaningful boundary. Opening a pit or closing a passage ends
        // that branch rather than permitting the field to tunnel through it.
        for(int i=nodes.size()-1;i>=0;i--)if(!connected(execution,nodes.get(i).position()))nodes.remove(i);
        if(nodes.isEmpty()){discard();return;}
        held.removeIf(target->{
            boolean inside=false;
            for(var node:nodes)if(active(node,age)&&Math.abs(target.getY()-getY())<.7
                    &&target.position().distanceToSqr(node.position())<=1.7*1.7){inside=true;break;}
            if(target.isAlive()&&grounded(target)&&inside)return false;
            PowerOperations.releaseControl(execution.actor(),target,execution.lease());return true;
        });
        if(age>=charge&&age%10==0){
            for(var target:execution.hostiles(16,16)){
                if(!grounded(target)||Math.abs(target.getY()-getY())>=.7)continue;
                for(var node:nodes)if(active(node,age)&&target.position().distanceToSqr(node.position())<=1.7*1.7){
                    if(execution.hit(target,execution.step().number("damage",0))){
                        hits++;
                        if(execution.control(target,"root",25))held.add(target);
                    }
                    break; // Adjacent terraces never multiply one victim's exposure.
                }
            }
        }
        publish(age);
    }
    private void publish(int age){
        int[] data=new int[nodes.size()*4];
        for(int i=0;i<nodes.size();i++){
            var node=nodes.get(i);var relative=node.position().subtract(position());
            data[i*4]=(int)Math.round(relative.x*4096);data[i*4+1]=(int)Math.round(relative.y*4096);
            data[i*4+2]=(int)Math.round(relative.z*4096);data[i*4+3]=phase(node,age);
        }
        var frame=new CompoundTag();frame.putIntArray("cells",data);frame.putBoolean("terraces",terraces);entityData.set(FRAME,frame);
    }
    public List<Cell> cells(){
        int[] data=entityData.get(FRAME).getIntArray("cells");
        if(data.length>9*4||data.length%4!=0)return List.of();
        var result=new ArrayList<Cell>();
        for(int i=0;i<data.length;i+=4)result.add(new Cell(position().add(data[i]/4096.0,data[i+1]/4096.0,data[i+2]/4096.0),data[i+3]));
        return List.copyOf(result);
    }
    public boolean terraces(){return entityData.get(FRAME).getBoolean("terraces");}
    public int hits(){return hits;}
    public int heldCount(){return held.size();}
    protected void cleanup(FamilyExecution execution){
        PowerOperations.releaseControls(execution.actor(),execution.lease());held.clear();
    }
}
