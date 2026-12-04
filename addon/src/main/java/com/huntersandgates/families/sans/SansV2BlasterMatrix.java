package com.huntersandgates.families.sans;

import com.huntersandgates.formation.FormationLayout;
import com.huntersandgates.platform.PowerCatalog;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Orthogonal ordinary-formation intent captured by the native quote. No new payment or entity owner. */
public final class SansV2BlasterMatrix {
    public enum Formation {
        SINGLE("gaster_blaster",FormationLayout.Shape.WALL),TWIN("sans_twin_blasters",FormationLayout.Shape.WALL),
        QUAD("sans_quad_blasters",FormationLayout.Shape.WALL),WALL("sans_blaster_wall",FormationLayout.Shape.WALL),
        CROSSFIRE("sans_crossfire",FormationLayout.Shape.CROSSFIRE),CIRCLE("sans_orbital_blasters",FormationLayout.Shape.ORBIT),
        ORBITAL("sans_orbital_blasters",FormationLayout.Shape.ORBIT),TUNNEL("sans_blaster_tunnel",FormationLayout.Shape.TUNNEL),
        DOME("sans_blaster_formation","sans_blaster_dome",FormationLayout.Shape.DOME),AERIAL("sans_judgment_rain",FormationLayout.Shape.RAIN),
        SURROUND("sans_crossfire",FormationLayout.Shape.ORBIT),CONVERGING("sans_concentrated_judgment",FormationLayout.Shape.WEDGE);
        public final String ability,gate;public final FormationLayout.Shape shape;
        Formation(String ability,FormationLayout.Shape shape){this(ability,ability,shape);}
        Formation(String ability,String gate,FormationLayout.Shape shape){this.ability=ability;this.gate=gate;this.shape=shape;}
    }
    public enum Firing {
        CONTINUOUS("gaster_blaster",FormationLayout.Mode.PARALLEL),SWEEPING("sans_blastermination",FormationLayout.Mode.SWEEP),
        RAPID_FIRE("sans_blaster_barrage",FormationLayout.Mode.SEQUENTIAL),CHARGED("sans_concentrated_judgment",FormationLayout.Mode.SIMULTANEOUS),
        DELAYED("sans_blaster_wall",FormationLayout.Mode.PARALLEL),CONVERGING("sans_concentrated_judgment",FormationLayout.Mode.CONVERGE),
        PURSUIT("sans_tracking_blasters",FormationLayout.Mode.TRACKING),MANUAL("gaster_blaster",FormationLayout.Mode.PARALLEL);
        public final String ability;public final FormationLayout.Mode mode;
        Firing(String ability,FormationLayout.Mode mode){this.ability=ability;this.mode=mode;}
    }
    public enum Targeting { MANUAL,TRACKING,PREDICTIVE,EXECUTION }
    public record Settings(Formation formation,Firing firing,Targeting targeting,boolean active,boolean valid){
        public Settings {Objects.requireNonNull(formation);Objects.requireNonNull(firing);Objects.requireNonNull(targeting);}
        public boolean eligible(LivingEntity actor){
            if(!valid)return false;if(!active)return true;
            if(!(actor instanceof ServerPlayer p)||!SansV2Loadouts.usable(p,formation.ability)||!SansV2Loadouts.usable(p,formation.gate)||!SansV2Loadouts.usable(p,firing.ability))return false;
            return targeting==Targeting.MANUAL||SansV2Loadouts.usable(p,targeting==Targeting.TRACKING?"sans_tracking_blasters":"sans_concentrated_judgment");
        }
        public int charge(int original){return switch(firing){case CHARGED->Math.max(12,Math.min(400,(int)Math.ceil(original*1.5)));case DELAYED->Math.min(400,original+20);default->original;};}
        public boolean follows(){return formation==Formation.ORBITAL;}
        public double price(){return firing==Firing.CHARGED?1.15:1;}
        public boolean commonManualPoint(){return firing==Firing.CONVERGING||firing==Firing.CHARGED||firing==Firing.RAPID_FIRE;}
        public Vec3 aim(LivingEntity actor,LivingEntity selected,Vec3 origin,Vec3 initial,double remaining){
            if(targeting==Targeting.MANUAL||selected==null)return initial;
            Vec3 point=selected.getEyePosition();
            if(targeting==Targeting.PREDICTIVE)point=point.add(selected.getDeltaMovement().scale(Math.max(0,Math.min(20,remaining))));
            Vec3 delta=point.subtract(origin);return delta.lengthSqr()>.001?delta.normalize():initial;
        }
    }
    public static final Settings NONE=new Settings(Formation.SINGLE,Firing.CONTINUOUS,Targeting.MANUAL,false,true);
    private SansV2BlasterMatrix(){}
    public static boolean supports(PowerCatalog.Ability a){return a!=null&&a.family().equals("sans")&&a.steps().size()==1
            &&a.steps().getFirst().type()==PowerCatalog.Operator.BEAM&&a.steps().getFirst().text("behavior","offense").equals("offense");}
    public static <E extends Enum<E>> Optional<E> parse(Class<E> type,String text){try{return Optional.of(Enum.valueOf(type,text.toUpperCase(Locale.ROOT)));}catch(RuntimeException invalid){return Optional.empty();}}
    private static Settings read(CompoundTag tag){
        if(tag.isEmpty())return NONE;
        var formation=parse(Formation.class,tag.getString("formation"));var firing=parse(Firing.class,tag.getString("firing"));var targeting=parse(Targeting.class,tag.getString("targeting"));
        if(tag.size()!=3||formation.isEmpty()||firing.isEmpty()||targeting.isEmpty())return new Settings(Formation.SINGLE,Firing.CONTINUOUS,Targeting.MANUAL,true,false);
        return new Settings(formation.get(),firing.get(),targeting.get(),true,true);
    }
    public static Settings preferences(ServerPlayer p){return p.hasData(SansV2Loadouts.DATA)&&p.getData(SansV2Loadouts.DATA).getInt("version")==2?read(p.getData(SansV2Loadouts.DATA).getCompound("blaster_matrix")):NONE;}
    public static Settings snapshot(LivingEntity actor,PowerCatalog.Ability a){
        if(!supports(a)||!(actor instanceof ServerPlayer p)||!p.hasData(SansV2Loadouts.DATA)||p.getData(SansV2Loadouts.DATA).getInt("version")!=2)return NONE;
        return read(p.getData(SansV2Loadouts.DATA).getCompound("blaster_matrix"));
    }
    public static boolean canRestore(ServerPlayer p,CompoundTag tag){return read(tag).eligible(p);}
    private static void write(ServerPlayer p,Settings value){
        var root=p.getData(SansV2Loadouts.DATA).copy();var tag=new CompoundTag();
        tag.putString("formation",value.formation().name());tag.putString("firing",value.firing().name());tag.putString("targeting",value.targeting().name());
        root.put("blaster_matrix",tag);p.setData(SansV2Loadouts.DATA,root);
    }
    public static boolean formation(ServerPlayer p,String name){
        var formation=parse(Formation.class,name);if(formation.isEmpty()||!SansV2Loadouts.migrate(p))return false;
        var old=read(p.getData(SansV2Loadouts.DATA).getCompound("blaster_matrix"));
        var value=new Settings(formation.get(),old.firing(),old.targeting(),true,true);
        if(!value.eligible(p)||!SansV2Loadouts.select(p,SansV2Powers.GASTER_BLASTER_MANIPULATION,formation.get().ability))return false;
        SansBlasterProfiles.quantity(p,0);write(p,value);return true;
    }
    public static boolean firing(ServerPlayer p,String name){return edit(p,name,true);}
    public static boolean targeting(ServerPlayer p,String name){return edit(p,name,false);}
    private static boolean edit(ServerPlayer p,String name,boolean firing){
        if(!SansV2Loadouts.migrate(p))return false;var old=read(p.getData(SansV2Loadouts.DATA).getCompound("blaster_matrix"));
        var f=firing?parse(Firing.class,name):Optional.of(old.firing());var t=firing?Optional.of(old.targeting()):parse(Targeting.class,name);
        if(f.isEmpty()||t.isEmpty())return false;var value=new Settings(old.formation(),f.get(),t.get(),true,true);
        if(!value.eligible(p))return false;
        if(!old.active()&&!SansV2Loadouts.select(p,SansV2Powers.GASTER_BLASTER_MANIPULATION,old.formation().ability))return false;
        write(p,value);return true;
    }
    public static boolean reset(ServerPlayer p){if(!SansV2Loadouts.migrate(p))return false;var root=p.getData(SansV2Loadouts.DATA).copy();root.remove("blaster_matrix");p.setData(SansV2Loadouts.DATA,root);return true;}
}
