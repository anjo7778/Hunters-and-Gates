package com.huntersandgates.equipment;

import java.util.*;
import static com.huntersandgates.equipment.GateDepositPlan.Cell;

/**
 * Pure bounded geometry for surveying local template mineral faces. Candidate
 * discovery is NOT placement authorization; a reviewed manifest, actual
 * generated room, gate/instance binding and live state remain mandatory.
 */
public final class UpperOreFaceSurvey {
    public static final int MAX_EDGE=128, MAX_VOLUME=262144, MAX_PROTECTED=2048;
    public enum Kind { AIR, SUBSTRATE, FULL_SUPPORT, UNSAFE }
    public enum Facing {
        NORTH(0,-1), EAST(1,0), SOUTH(0,1), WEST(-1,0);
        final int dx,dz;
        Facing(int dx,int dz){this.dx=dx;this.dz=dz;}
    }
    public record Size(int x,int y,int z){
        public Size {
            if(x<1||y<1||z<1||x>MAX_EDGE||y>MAX_EDGE||z>MAX_EDGE
                ||(long)x*y*z>MAX_VOLUME)throw new IllegalArgumentException("Unsupported room volume");
        }
        public boolean contains(Cell p){
            return p.x()>=0&&p.y()>=0&&p.z()>=0&&p.x()<x&&p.y()<y&&p.z()<z;
        }
        public boolean interior(Cell p){
            return p.x()>0&&p.y()>0&&p.z()>0&&p.x()<x-1&&p.y()<y-1&&p.z()<z-1;
        }
        public Cell anchor(){return new Cell(x/2,y/2,z/2);}
    }
    public record Exclusion(Cell min,Cell max){
        public Exclusion{
            Objects.requireNonNull(min);Objects.requireNonNull(max);
            if(min.x()>max.x()||min.y()>max.y()||min.z()>max.z())throw new IllegalArgumentException("Inverted protection bounds");
        }
        public boolean near(Cell p){
            return p.x()>=(long)min.x()-1&&p.x()<=(long)max.x()+1
                &&p.y()>=(long)min.y()-1&&p.y()<=(long)max.y()+1
                &&p.z()>=(long)min.z()-1&&p.z()<=(long)max.z()+1;
        }
    }
    public record Face(Cell ore,Facing facing){
        public Face{Objects.requireNonNull(ore);Objects.requireNonNull(facing);}
        public Cell backing(){return offset(ore,-facing.dx,0,-facing.dz);}
        public Cell feet(){return offset(ore,facing.dx,0,facing.dz);}
        public Cell head(){return offset(feet(),0,1,0);}
        public Cell floor(){return offset(feet(),0,-1,0);}
        public List<Cell> required(){return List.of(backing(),feet(),head(),floor());}
    }
    private static Cell offset(Cell p,int dx,int dy,int dz){return new Cell(p.x()+dx,p.y()+dy,p.z()+dz);}
    private static Kind kind(Map<Cell,Kind> cells,Cell p){return cells.getOrDefault(p,Kind.UNSAFE);}
    private static boolean solid(Kind kind){return kind==Kind.SUBSTRATE||kind==Kind.FULL_SUPPORT;}
    public static boolean validFace(Size size,Map<Cell,Kind> cells,List<Exclusion> protectedAreas,Face f){
        if(!size.interior(f.ore())||!f.ore().within(size.anchor())||kind(cells,f.ore())!=Kind.SUBSTRATE
            ||f.required().stream().anyMatch(p->!size.contains(p)))return false;
        if(!solid(kind(cells,f.backing()))||!solid(kind(cells,f.floor()))
            ||kind(cells,f.feet())!=Kind.AIR||kind(cells,f.head())!=Kind.AIR)return false;
        for(var area:protectedAreas){
            if(area.near(f.ore())||f.required().stream().anyMatch(area::near))return false;
        }
        return true;
    }
    /**
     * Unknown/missing cells are unsafe. Keep backing and walking supports
     * independent of every other proposed ore, even if all are mined.
     */
    public static List<Face> survey(Size size,Map<Cell,Kind> cells,List<Exclusion> protectedAreas){
        Objects.requireNonNull(size);Objects.requireNonNull(cells);Objects.requireNonNull(protectedAreas);
        if(cells.size()>MAX_VOLUME||protectedAreas.size()>MAX_PROTECTED
            ||cells.entrySet().stream().anyMatch(e->e.getKey()==null||!size.contains(e.getKey())||e.getValue()==null)
            ||protectedAreas.stream().anyMatch(Objects::isNull))
            throw new IllegalArgumentException("Invalid bounded template metadata");
        var sorted=new TreeSet<Cell>();
        for(var e:cells.entrySet())if(e.getValue()==Kind.SUBSTRATE)sorted.add(e.getKey());
        var chosen=new ArrayList<Face>();
        var ore=new HashSet<Cell>();var reserved=new HashSet<Cell>();
        for(var p:sorted){
            if(reserved.contains(p))continue;
            for(var facing:Facing.values()){
                var face=new Face(p,facing);
                if(!validFace(size,cells,protectedAreas,face)
                    ||face.required().stream().anyMatch(ore::contains))continue;
                chosen.add(face);ore.add(p);reserved.addAll(face.required());
                break;
            }
            if(chosen.size()==GateDepositPlan.MAX_CANDIDATES)break;
        }
        return List.copyOf(chosen);
    }
    private UpperOreFaceSurvey(){}
}
