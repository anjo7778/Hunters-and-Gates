package com.huntersandgates.society.network;

import java.util.List;
import java.util.Objects;

/** Bounded live observations around a reported in-game incident; not a terrain generator or dispatch entitlement. */
public record IncidentOperationsView(long sampledTick,int centerX,int centerZ,int focus,int focusCount,
                                     int activeRoster,List<Terrain> terrain,List<Responder> responders,
                                     Dispatch status,boolean mayRequest,int added,List<Candidate> candidates,
                                     int recallable,int withdrawn,String recallReview) implements SocietyView.Card {
    public IncidentOperationsView(long sampledTick,int centerX,int centerZ,int focus,int focusCount,
                                  int activeRoster,List<Terrain> terrain,List<Responder> responders,
                                  Dispatch status,boolean mayRequest,int added,List<Candidate> candidates){
        this(sampledTick,centerX,centerZ,focus,focusCount,activeRoster,terrain,responders,status,mayRequest,added,candidates,0,0,"");
    }
    public IncidentOperationsView(long sampledTick,int centerX,int centerZ,int focus,int focusCount,
                                  int activeRoster,List<Terrain> terrain,List<Responder> responders,
                                  Dispatch status,boolean mayRequest,int added){
        this(sampledTick,centerX,centerZ,focus,focusCount,activeRoster,terrain,responders,status,mayRequest,added,List.of());
    }
    public static final int MAX_CANDIDATES=12;
    public record Candidate(java.util.UUID id,String name,String rank){
        public Candidate {
            Objects.requireNonNull(id);Objects.requireNonNull(name);Objects.requireNonNull(rank);
            if(name.isBlank()||name.length()>80||rank.isBlank()||rank.length()>16
                    ||name.codePoints().anyMatch(ch->Character.isISOControl(ch)||ch==0xa7)
                    ||rank.codePoints().anyMatch(ch->Character.isISOControl(ch)||ch==0xa7))
                throw new IllegalArgumentException("Invalid native reinforcement candidate");
        }
    }
    public static final int GRID=11,STEP=16,MAX_TERRAIN=GRID*GRID,MAX_RESPONDERS=32,MAX_FOCUS=65;
    public enum Surface { LAND, WATER, LAVA, VEGETATION, ROCK, SAND }
    public enum Dispatch { UNAVAILABLE, READY, QUEUED, DISPATCHED, NO_ADDITIONAL_TEAM, EXPIRED, CANCELLED, WITHDRAWN, NO_WITHDRAWAL }
    public record Terrain(int index,int height,Surface surface){
        public Terrain {Objects.requireNonNull(surface);if(index<0||index>=MAX_TERRAIN||height< -4096||height>4096)throw new IllegalArgumentException("Invalid terrain sample");}
    }
    public record Responder(int x,int z){
        public Responder {if(!validCoordinate(x)||!validCoordinate(z))throw new IllegalArgumentException("Invalid responder position");}
    }
    public IncidentOperationsView {
        Objects.requireNonNull(status);Objects.requireNonNull(recallReview);terrain=List.copyOf(terrain);responders=List.copyOf(responders);candidates=List.copyOf(candidates);
        if(sampledTick<0||!validCoordinate(centerX)||!validCoordinate(centerZ)||Math.floorMod(centerX,STEP)!=8||Math.floorMod(centerZ,STEP)!=8
                ||focusCount<1||focusCount>MAX_FOCUS||focus<0||focus>=focusCount||activeRoster< -1||activeRoster>MAX_RESPONDERS
                ||terrain.size()>MAX_TERRAIN||terrain.stream().map(Terrain::index).distinct().count()!=terrain.size()
                ||responders.size()>Math.max(0,activeRoster)||added<0||added>MAX_RESPONDERS
                ||status==Dispatch.DISPATCHED!=(added>0)||mayRequest&&(activeRoster<0||status==Dispatch.QUEUED||status==Dispatch.UNAVAILABLE)
                ||recallable<0||recallable>responders.size()||withdrawn<0||withdrawn>MAX_RESPONDERS
                ||(recallable==0?!recallReview.isEmpty():!com.huntersandgates.monster.RecallReview.valid(recallReview))
                ||(status==Dispatch.WITHDRAWN)!=(withdrawn>0)
                ||recallable>0&&(activeRoster<0||status==Dispatch.QUEUED||status==Dispatch.UNAVAILABLE)
                ||candidates.size()>MAX_CANDIDATES||!mayRequest&&!candidates.isEmpty()
                ||candidates.stream().map(Candidate::id).distinct().count()!=candidates.size())
            throw new IllegalArgumentException("Invalid incident operations projection");
    }
    public static boolean validCoordinate(int value){return Math.abs((long)value)<=30_000_008L;}
    public int minX(){return centerX-(GRID/2)*STEP-STEP/2;}
    public int minZ(){return centerZ-(GRID/2)*STEP-STEP/2;}
    public boolean onMap(Responder r){return r.x()>=minX()&&r.x()<minX()+GRID*STEP&&r.z()>=minZ()&&r.z()<minZ()+GRID*STEP;}
    public int onMapCount(){return (int)responders.stream().filter(this::onMap).count();}
}
