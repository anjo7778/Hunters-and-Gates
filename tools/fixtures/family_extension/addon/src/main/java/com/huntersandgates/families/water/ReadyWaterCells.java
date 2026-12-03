package com.huntersandgates.families.water;

import com.huntersandgates.platform.extensions.*;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Nine anchored simulation/visual cells share one source lease and one entity. */
public final class ReadyWaterCells extends LeasedFamilyController {
    private int attempts,hits;
    public ReadyWaterCells(EntityType<? extends ReadyWaterCells> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean initialize(FamilyExecution execution){
        var targets=execution.hostiles(12,1);if(targets.isEmpty())return false;
        setPos(targets.getFirst().position().add(0,.8,0));
        return nodes().stream().allMatch(node->execution.loaded(new net.minecraft.world.phys.AABB(node.subtract(.2,.2,.2),node.add(.2,.2,.2))));
    }
    public List<Vec3> nodes(){return IntStream.range(0,9).mapToObj(i->position().add((i%3-1)*.55,0,(i/3-1)*.55)).toList();}
    public int attempts(){return attempts;}
    public int hits(){return hits;}
    @Override protected void serverTick(FamilyExecution execution,int age){
        if(age%10!=0)return;
        for(var node:nodes())for(var target:execution.hostiles(12,8)){
            if(execution.loaded(new net.minecraft.world.phys.AABB(node.subtract(.2,.2,.2),node.add(.2,.2,.2)))&&target.getBoundingBox().inflate(.85).contains(node)){
                attempts++;if(execution.hit(target,execution.step().number("damage",0)))hits++;
            }
        }
    }
}
