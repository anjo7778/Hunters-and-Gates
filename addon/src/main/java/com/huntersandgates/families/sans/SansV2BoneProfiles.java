package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.*;
import com.huntersandgates.progression.PowerProgression;
import com.mojang.brigadier.arguments.*;
import java.util.*;
import net.minecraft.commands.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Immutable native-cast projectile techniques. Authored fields and autonomous paid volleys keep their own contracts. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansV2BoneProfiles {
    public enum Trajectory { STRAIGHT, ARCED, PREDICTIVE }
    public enum Targeting { MANUAL, ASSISTED }
    public record Quote(UUID owner,String ability,int original,int quantity,double size,Trajectory trajectory,Targeting targeting,boolean supported,boolean valid){
        public Quote(UUID owner,String ability,int original,int quantity,double size,Trajectory trajectory,Targeting targeting,boolean supported){this(owner,ability,original,quantity,size,trajectory,targeting,supported,true);}
        public Quote {
            if(owner==null||ability==null||original<1||quantity<1||quantity>16||!Double.isFinite(size)||size<.5||size>2||trajectory==null||targeting==null)
                throw new IllegalArgumentException("Unbounded bone configuration");
        }
        public boolean modified(){return supported&&(!valid||quantity!=original||size!=1||trajectory!=Trajectory.STRAIGHT||targeting!=Targeting.MANUAL);}
        public double price(){return Math.min(2.75,Math.max(1,Math.sqrt(quantity/(double)original))*(.75+.25*size));}
        public double damageShare(){return original/(double)Math.max(original,quantity);}
        public boolean eligible(LivingEntity actor){
            if(!valid||actor==null||!actor.getUUID().equals(owner))return false;if(!modified())return true;
            if(!(actor instanceof ServerPlayer p)||!SansV2Loadouts.usable(p,ability))return false;
            int mastery=PowerProgression.earned(p,"sans").ordinal();
            return quantity<=SansV2Scaling.controlCapacity(capacity(mastery),SansV2Evolution.refinement(p),16)&&size<=1+mastery*.2&&size>=.5
                    &&(trajectory!=Trajectory.ARCED||mastery>=1)&&(trajectory!=Trajectory.PREDICTIVE||mastery>=2);
        }
        public Vec3 aim(LivingEntity actor,Vec3 manual,double speed){
            if(!supported||targeting==Targeting.MANUAL&&trajectory!=Trajectory.PREDICTIVE)return manual;
            var target=PowerTargets.aimed(actor,32);if(target==null)return manual;
            double ticks=trajectory==Trajectory.PREDICTIVE?Math.min(20,actor.distanceTo(target)/Math.max(.1,speed)):0;
            Vec3 point=target.getEyePosition().add(target.getDeltaMovement().scale(ticks));
            Vec3 aim=point.subtract(actor.getEyePosition());return aim.lengthSqr()>.001?aim.normalize():manual;
        }
    }
    private SansV2BoneProfiles(){}
    public static int capacity(int mastery){return new int[]{3,6,8,12,16,16}[Math.clamp(mastery,0,5)];}
    private static boolean supports(PowerCatalog.Ability a){return a!=null&&a.family().equals("sans")
            &&Set.of("bone_barrage","sans_bone_lance").contains(a.id())&&a.steps().size()==1&&a.steps().getFirst().type()==PowerCatalog.Operator.PROJECTILE;}
    public static Quote local(LivingEntity actor,PowerCatalog.Ability a){
        int original=supports(a)?a.steps().getFirst().integer("count",1):1;
        return new Quote(actor.getUUID(),a==null?"":a.id(),original,original,1,Trajectory.STRAIGHT,Targeting.MANUAL,supports(a));
    }
    public static Quote snapshot(LivingEntity actor,PowerCatalog.Ability a){
        var base=local(actor,a);if(!base.supported()||!(actor instanceof ServerPlayer p)||!p.hasData(SansV2Loadouts.DATA))return base;
        var root=p.getData(SansV2Loadouts.DATA);if(root.getInt("version")!=2)return base;var t=root.getCompound("bones");
        return read(p,a,t);
    }
    private static Quote read(ServerPlayer p,PowerCatalog.Ability a,CompoundTag t){
        var base=local(p,a);
        int quantity=t.getInt("quantity");double size=t.contains("size")?t.getDouble("size"):1;
        try{return new Quote(p.getUUID(),a.id(),base.original(),quantity==0?base.original():quantity,size,
                t.getString("trajectory").isEmpty()?Trajectory.STRAIGHT:Trajectory.valueOf(t.getString("trajectory")),
                t.getString("targeting").isEmpty()?Targeting.MANUAL:Targeting.valueOf(t.getString("targeting")),true);
        }catch(IllegalArgumentException invalid){return new Quote(p.getUUID(),a.id(),base.original(),1,1,Trajectory.STRAIGHT,Targeting.MANUAL,true,false);}
    }
    public static boolean canRestore(ServerPlayer p,CompoundTag t){return t.getAllKeys().stream().allMatch(Set.of("quantity","size","trajectory","targeting")::contains)
            &&read(p,PowerCatalog.get().abilities().get("bone_barrage"),t).eligible(p);}
    private static boolean configure(ServerPlayer p,java.util.function.Consumer<CompoundTag> edit){
        if(!SansV2Loadouts.migrate(p))return false;var original=p.getData(SansV2Loadouts.DATA).copy();var root=original.copy();var data=root.getCompound("bones");
        edit.accept(data);root.put("bones",data);p.setData(SansV2Loadouts.DATA,root);
        var a=PowerCatalog.get().abilities().get("bone_barrage");
        if(!snapshot(p,a).eligible(p)){p.setData(SansV2Loadouts.DATA,original);return false;}
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("Bone projectile technique configured for your next paid cast."),true);return true;
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        var root=Commands.literal("bones");
        root.then(Commands.literal("authored").executes(c->{var p=c.getSource().getPlayerOrException();if(!SansV2Loadouts.migrate(p))return 0;
            var next=p.getData(SansV2Loadouts.DATA).copy();next.remove("bones");p.setData(SansV2Loadouts.DATA,next);return 1;}));
        root.then(Commands.literal("quantity").then(Commands.argument("count",IntegerArgumentType.integer(0,16)).executes(c->configure(c.getSource().getPlayerOrException(),t->t.putInt("quantity",IntegerArgumentType.getInteger(c,"count")))?1:0)));
        root.then(Commands.literal("size").then(Commands.argument("scale",DoubleArgumentType.doubleArg(.5,2)).executes(c->configure(c.getSource().getPlayerOrException(),t->t.putDouble("size",DoubleArgumentType.getDouble(c,"scale")))?1:0)));
        for(var trajectory:Trajectory.values())root.then(Commands.literal("trajectory").then(Commands.literal(trajectory.name().toLowerCase(Locale.ROOT))
                .executes(c->configure(c.getSource().getPlayerOrException(),t->t.putString("trajectory",trajectory.name()))?1:0)));
        for(var target:Targeting.values())root.then(Commands.literal("targeting").then(Commands.literal(target.name().toLowerCase(Locale.ROOT))
                .executes(c->configure(c.getSource().getPlayerOrException(),t->t.putString("targeting",target.name()))?1:0)));
        e.getDispatcher().register(Commands.literal("huntersans").then(root));
    }
}
