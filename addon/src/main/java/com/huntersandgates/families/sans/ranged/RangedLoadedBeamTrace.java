package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Bounded native wide-beam terrain clipping. No spawn, damage, payment,
 * chunk requests, tickets or terrain writes. A charged source must separately
 * retain its real native effect lease, original committed aim/output, hostile
 * target protection and per-target exposure. Staged and unqualified in-world. */
public final class RangedLoadedBeamTrace {
    public enum Denial { NONE,BAD_CONTEXT,INVALID_GEOMETRY,NESTED_TRACE,WORK_BUDGET,CELL_BOUND,SHAPE_BOUND }
    public record Trace(Vec3 start,Vec3 end,double width,boolean obstructed,int inspectedCells,int shapeBoxes){}
    public record Result(Denial denial,Optional<Trace> trace){}
    private static final int MAX_CELLS=4_096,MAX_VISITED=16_384,MAX_STEPS=384,MAX_BOXES_PER_CELL=128;
    private static final ThreadLocal<Scratch> SCRATCH=ThreadLocal.withInitial(Scratch::new);
    private static final class Scratch {
        final LongOpenHashSet visited=new LongOpenHashSet(MAX_VISITED);
        final RangedBeamGeometry.Workspace geometry=new RangedBeamGeometry.Workspace();
        final RangedTraceWindow window=new RangedTraceWindow();
        boolean busy,contact;
        int examined,cells,boxes,cellBoxes;
        double fraction;
    }
    private static final class Stopped extends RuntimeException {
        final Denial reason;
        Stopped(Denial reason){super(null,null,false,false);this.reason=reason;}
    }
    private static final Stopped BUDGET=new Stopped(Denial.WORK_BUDGET),CELLS=new Stopped(Denial.CELL_BOUND),SHAPES=new Stopped(Denial.SHAPE_BOUND);
    private RangedLoadedBeamTrace(){}
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.lengthSqr())
            &&Math.abs(v.x)<=29_999_990&&Math.abs(v.z)<=29_999_990&&Math.abs(v.y)<=30_000_000;}
    private static Result denied(Denial reason){return new Result(reason,Optional.empty());}
    public static Result clip(LivingEntity owner,Vec3 start,Vec3 requestedEnd,double width){
        if(owner==null||!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||owner.isRemoved()||!owner.isAlive())return denied(Denial.BAD_CONTEXT);
        if(!finite(start)||!finite(requestedEnd)||!Double.isFinite(width)||width<=0||width>4
                ||start.distanceToSqr(requestedEnd)>128*128||start.distanceToSqr(owner.getEyePosition())>128*128)
            return denied(Denial.INVALID_GEOMETRY);
        var scratch=SCRATCH.get();if(scratch.busy)return denied(Denial.NESTED_TRACE);
        scratch.busy=true;scratch.contact=false;scratch.fraction=1;scratch.examined=scratch.cells=scratch.boxes=0;
        try {
            var terrain=PowerCombat.loadedTerrainView(level);
            var context=CollisionContext.of(owner);
            var bounds=new AABB(start,requestedEnd).inflate(width*.5+1);
            double radiusSquared=width*width*.25;
            int margin=(int)Math.ceil(width*.5)+1;
            int x=(int)Math.floor(start.x),y=(int)Math.floor(start.y),z=(int)Math.floor(start.z);
            int endX=(int)Math.floor(requestedEnd.x),endY=(int)Math.floor(requestedEnd.y),endZ=(int)Math.floor(requestedEnd.z);
            double dx=requestedEnd.x-start.x,dy=requestedEnd.y-start.y,dz=requestedEnd.z-start.z;
            int sx=dx>0?1:dx<0?-1:0,sy=dy>0?1:dy<0?-1:0,sz=dz>0?1:dz<0?-1:0;
            double tx=sx==0?Double.POSITIVE_INFINITY:(x+(sx>0?1:0)-start.x)/dx;
            double ty=sy==0?Double.POSITIVE_INFINITY:(y+(sy>0?1:0)-start.y)/dy;
            double tz=sz==0?Double.POSITIVE_INFINITY:(z+(sz>0?1:0)-start.z)/dz;
            double stepX=sx==0?Double.POSITIVE_INFINITY:Math.abs(1/dx);
            double stepY=sy==0?Double.POSITIVE_INFINITY:Math.abs(1/dy);
            double stepZ=sz==0?Double.POSITIVE_INFINITY:Math.abs(1/dz);
            boolean reached=false;
            int previousX=x,previousY=y,previousZ=z;
            for(int step=0;step<MAX_STEPS;step++){
                var window=scratch.window;
                window.start(margin,x-previousX,y-previousY,z-previousZ,step==0);
                previousX=x;previousY=y;previousZ=z;
                while(window.next()){
                    // Arithmetic broad-phase work is bounded and charged too;
                    // native shape reads/boxes below are charged individually.
                    if((++scratch.examined&31)==0&&!RangedWorldWorkBudget.tryUse(owner,bounds,1))throw BUDGET;
                    int bx=x+window.x(),by=y+window.y(),bz=z+window.z();
                    long key=BlockPos.asLong(bx,by,bz);
                    if(scratch.visited.contains(key))continue;
                    if(scratch.visited.size()>=MAX_VISITED)throw CELLS;
                    scratch.visited.add(key);
                    var cell=new AABB(bx,by,bz,bx+1,by+1,bz+1);
                    // Native collision enumeration also checks one extra block
                    // for shapes extending outside their own unit cell.
                    if(RangedBeamGeometry.distanceSquared(start,requestedEnd,cell.inflate(1),scratch.geometry)>radiusSquared)continue;
                    if(scratch.cells>=MAX_CELLS)throw CELLS;
                    scratch.cells++;
                    if(!RangedWorldWorkBudget.tryUse(owner,bounds,1))throw BUDGET;
                    var position=new BlockPos(bx,by,bz);
                    var state=terrain.getBlockState(position);
                    var shape=state.getCollisionShape(terrain,position,context);
                    if(shape.isEmpty())continue;
                    scratch.cellBoxes=0;
                    shape.forAllBoxes((minX,minY,minZ,maxX,maxY,maxZ)->{
                        if(++scratch.cellBoxes>MAX_BOXES_PER_CELL)throw SHAPES;
                        if(!RangedWorldWorkBudget.tryUse(owner,bounds,1))throw BUDGET;
                        scratch.boxes++;
                        var box=new AABB(bx+minX,by+minY,bz+minZ,bx+maxX,by+maxY,bz+maxZ);
                        var contact=RangedBeamGeometry.firstContact(start,requestedEnd,width,box,scratch.geometry);
                        if(contact.isPresent()){
                            scratch.contact=true;scratch.fraction=Math.min(scratch.fraction,contact.getAsDouble());
                        }
                    });
                }
                if(x==endX&&y==endY&&z==endZ){reached=true;break;}
                double next=Math.min(tx,Math.min(ty,tz));
                if(tx<=next){x+=sx;tx+=stepX;}
                if(ty<=next){y+=sy;ty+=stepY;}
                if(tz<=next){z+=sz;tz+=stepZ;}
            }
            if(!reached)return denied(Denial.CELL_BOUND);
            double length=start.distanceTo(requestedEnd);
            boolean hit=scratch.contact;
            // Stop just before contact, including native missing-terrain
            // barriers. Never extend a thick beam through its edge obstacle.
            double fraction=hit&&length>0?Math.max(0,scratch.fraction-1.0e-6/length):scratch.fraction;
            return new Result(Denial.NONE,Optional.of(new Trace(start,start.lerp(requestedEnd,fraction),width,
                    hit,scratch.cells,scratch.boxes)));
        }catch(Stopped stopped){return denied(stopped.reason);}
        catch(IllegalArgumentException invalid){return denied(Denial.INVALID_GEOMETRY);}
        finally{scratch.visited.clear();scratch.busy=false;}
    }
}
