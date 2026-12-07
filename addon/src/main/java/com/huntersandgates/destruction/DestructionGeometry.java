package com.huntersandgates.destruction;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Bounded sampling of actually fired segments. No terrain reads or chunk requests. */
public final class DestructionGeometry {
    public static final int MAX_CANDIDATES=4096;
    public static final double MAX_RADIUS=8,MAX_LENGTH=256;
    private DestructionGeometry(){}
    public static boolean valid(Vec3 value) {
        return value!=null&&Double.isFinite(value.x)&&Double.isFinite(value.y)&&Double.isFinite(value.z)
                &&Math.abs(value.x)<30_000_000&&Math.abs(value.z)<30_000_000&&Math.abs(value.y)<2048;
    }
    public static List<BlockPos> impact(Vec3 center,double radius) {
        if(!valid(center)||!Double.isFinite(radius)||radius<=0||radius>MAX_RADIUS)return List.of();
        var cells=new ArrayList<BlockPos>();BlockPos anchor=BlockPos.containing(center);int reach=(int)Math.ceil(radius);
        for(int shell=0;shell<=reach&&cells.size()<MAX_CANDIDATES;shell++)
            for(int y=-shell;y<=shell;y++)for(int x=-shell;x<=shell;x++)for(int z=-shell;z<=shell;z++) {
                if(Math.max(Math.max(Math.abs(x),Math.abs(y)),Math.abs(z))!=shell)continue;
                BlockPos pos=anchor.offset(x,y,z);
                if(Vec3.atCenterOf(pos).distanceToSqr(center)<=(radius+.45)*(radius+.45)) {
                    cells.add(pos);if(cells.size()==MAX_CANDIDATES)return List.copyOf(cells);
                }
            }
        return List.copyOf(cells);
    }
    public static List<BlockPos> beam(Vec3 start,Vec3 end,double radius) {
        if(!valid(start)||!valid(end)||!Double.isFinite(radius)||radius<=0||radius>3)return List.of();
        Vec3 delta=end.subtract(start);double length=delta.length();
        if(!Double.isFinite(length)||length<.001||length>MAX_LENGTH)return List.of();
        Vec3 direction=delta.scale(1/length),terminal=end.add(direction.scale(.08));
        var cells=new LinkedHashSet<BlockPos>();int steps=(int)Math.ceil(length*2),reach=(int)Math.ceil(radius);
        // Walk backward from the collision, retaining its face for both coordinate directions.
        for(int step=0;step<=steps&&cells.size()<MAX_CANDIDATES;step++) {
            Vec3 sample=terminal.subtract(direction.scale(Math.min(length,step*.5)));
            BlockPos anchor=BlockPos.containing(sample);
            for(int y=-reach;y<=reach;y++)for(int x=-reach;x<=reach;x++)for(int z=-reach;z<=reach;z++) {
                BlockPos pos=anchor.offset(x,y,z);Vec3 point=Vec3.atCenterOf(pos);
                double axial=point.subtract(start).dot(direction);
                // Permit the contacted block, not a spherical cap carving behind cover.
                if(axial<-.5||axial>length+.58)continue;
                double t=Math.clamp(axial,0,length+.08);
                if(point.distanceToSqr(start.add(direction.scale(t)))<=(radius+.45)*(radius+.45)) {
                    cells.add(pos);if(cells.size()==MAX_CANDIDATES)return List.copyOf(cells);
                }
            }
        }
        return List.copyOf(cells);
    }
}
