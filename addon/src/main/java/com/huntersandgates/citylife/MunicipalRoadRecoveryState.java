package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import java.util.*;

/** Sole bounded escrow for actual canonical stacks removed from an observed
 * native road casualty. Published drops retain identity only; they cannot be
 * recreated from their receipt if their native entity is missing. */
final class MunicipalRoadRecoveryState {
    enum Kind { MATERIAL, TOOL }
    static final int MAX_MATERIALS=8*64, MAX_STACKS=MAX_MATERIALS+1;
    record Origin(double x,double y,double z) {
        Origin {
            if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)
                    ||Math.abs(x)>30_000_000||Math.abs(z)>30_000_000||Math.abs(y)>2_048)throw invalid();
        }
    }
    record Stack(Kind kind,String item,int count,int damage,Origin origin) {
        Stack(Kind kind,String item,int count,int damage){this(kind,item,count,damage,null);}
        Stack at(Origin position){return origin==null?new Stack(kind,item,count,damage,position):this;}
        Stack {
            if(kind==null||item==null||!item.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")||item.length()>128
                    ||count<1||count>64||damage<0
                    ||kind==Kind.TOOL&&(!item.equals("minecraft:iron_pickaxe")||count!=1||damage>=250)
                    ||kind==Kind.MATERIAL&&damage!=0)throw invalid();
        }
    }
    record Drop(UUID entity,Stack stack) {
        Drop { if(entity==null||stack==null)throw invalid(); }
    }
    final UUID deceased;
    final String dimension;
    final double x,y,z;
    final List<Stack> pending=new ArrayList<>();
    final List<Drop> drops=new ArrayList<>();
    UUID successor;
    MunicipalRoadRecoveryState(UUID deceased,String dimension,double x,double y,double z,List<Stack> pending,List<Drop> drops,UUID successor){
        if(deceased==null||!"minecraft:overworld".equals(dimension)||!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)
                ||Math.abs(x)>30_000_000||Math.abs(z)>30_000_000||Math.abs(y)>2_048||pending==null||drops==null)throw invalid();
        this.deceased=deceased;this.dimension=dimension;this.x=x;this.y=y;this.z=z;
        this.pending.addAll(pending);this.drops.addAll(drops);this.successor=successor;
    }
    void validate(CityLifeState state,RepairJob job){
        var a=job.roadAccess;var person=state.civilian(deceased);
        if(a==null||job.complete()||!a.placed||job.repairCargo!=null||a.coverCargo!=null||a.coverUnsettled!=null
                ||person==null||person.health!=0||person.routine!=Routine.DECEASED
                ||pending.size()+drops.size()>MAX_STACKS||drops.stream().map(Drop::entity).distinct().count()!=drops.size()
                ||successor==null&&(!deceased.equals(a.carrier)||job.repairWorker!=null)
                ||successor!=null&&(successor.equals(deceased)||!successor.equals(a.carrier)||job.repairWorker!=null&&!successor.equals(job.repairWorker)
                    ||state.civilian(successor)==null))throw invalid();
        var stacks=new ArrayList<>(pending);drops.forEach(drop->stacks.add(drop.stack));
        if(stacks.stream().filter(s->s.kind==Kind.TOOL).count()>1||stacks.stream().filter(s->s.kind==Kind.MATERIAL).mapToInt(Stack::count).sum()>MAX_MATERIALS)throw invalid();
        for(var stack:stacks){
            if(stack.kind==Kind.TOOL&&a.tool==null||stack.kind==Kind.MATERIAL&&a.parts.stream().noneMatch(p->p.material()&&p.item().equals(stack.item)))throw invalid();
        }
    }
    boolean empty(){return pending.isEmpty()&&drops.isEmpty();}
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid original native road casualty custody");}
}
