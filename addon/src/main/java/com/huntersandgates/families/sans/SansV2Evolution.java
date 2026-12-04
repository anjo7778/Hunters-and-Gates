package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.progression.MasteryEvidence;
import java.math.BigInteger;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.solocraft.api.HunterMana;

/** Fresh useful-combat cycles after earned God/Ascension. Never changes native level, job, rank or rewards. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansV2Evolution {
    public enum Tier { GOD,SUPREME,PRIMORDIAL,COSMIC,ORIGIN,BOUNDLESS }
    private record State(int tier,BigInteger cycles,SansGodQualificationQuest quest){}
    private SansV2Evolution(){}
    private static Optional<State> read(ServerPlayer p){
        if(p==null||!p.server.isSameThread()||!p.hasData(SansV2Loadouts.DATA))return Optional.empty();
        var root=p.getData(SansV2Loadouts.DATA);if(root.getInt("version")!=2)return Optional.empty();
        var t=root.getCompound("evolution");int tier=t.getInt("tier");String cycles=t.getString("cycles");
        if(cycles.isEmpty())cycles="0";
        if(tier<0||tier>5||!cycles.matches("0|[1-9][0-9]{0,127}"))return Optional.empty();
        var q=SansGodQualificationQuest.decode(p.getUUID(),t.getString("quest"));
        return q.map(value->new State(tier,new BigInteger(t.getString("cycles").isEmpty()?"0":t.getString("cycles")),value));
    }
    private static boolean eligible(ServerPlayer p){return p!=null&&p.isAlive()&&!p.isRemoved()&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
            &&!HunterMana.isFree(p)&&SansQualification.godQualified(p);}
    private static void write(ServerPlayer p,State s){
        var root=p.getData(SansV2Loadouts.DATA).copy();var t=new CompoundTag();t.putInt("tier",s.tier());t.putString("cycles",s.cycles().toString());
        t.putString("quest",s.quest().encode());root.put("evolution",t);p.setData(SansV2Loadouts.DATA,root);
    }
    public static double refinement(ServerPlayer p){
        if(p==null||!p.server.isSameThread()||!com.huntersandgates.progression.PowerProgression.owns(p,"sans"))return 0;
        var s=read(p).filter(v->SansQualification.godQualified(p));return SansV2Scaling.refinement(Math.max(1,NativeHunterAccess.refinementLevel(p)),s.map(State::tier).orElse(0),s.map(v->v.cycles().doubleValue()).orElse(0.0));
    }
    public static String status(ServerPlayer p){
        var s=read(p);if(s.isEmpty())return "V2 evolution journal unavailable; saved data preserved.";
        if(!SansQualification.godQualified(p))return "Post-God evolution is locked until separately earned God qualification and Ascension. Saved refinement evidence is preserved.";
        return Tier.values()[s.get().tier()].name()+" · refinements "+s.get().cycles()+" · fresh objectives "+s.get().quest().completedGoals()+"/10."
                +(eligible(p)?" /huntersans evolution start or claim.":" Earn God qualification and independent Ascension first.");
    }
    public static void observe(ServerPlayer p,MasteryEvidence event){
        if(!eligible(p)||event==null||event.training()||event.temporary()||event.tick()!=p.server.overworld().getGameTime())return;
        var state=read(p);if(state.isEmpty())return;var old=state.get();
        var a=com.huntersandgates.platform.PowerCatalog.get().abilities().get(event.abilityId());
        if(a==null||!a.family().equals("sans")||SansV2Powers.retired(a.id())||!NativeHunterAccess.hasLearned(p,a.name()))return;
        var next=old.quest().observe(event);if(next!=old.quest())write(p,new State(old.tier(),old.cycles(),next));
    }
    public static boolean start(ServerPlayer p){
        if(!eligible(p))return false;SansV2Loadouts.migrate(p);var state=read(p);if(state.isEmpty())return false;var old=state.get();
        var next=old.quest().start(UUID.randomUUID(),p.server.overworld().getGameTime());
        if(next.isEmpty())return false;write(p,new State(old.tier(),old.cycles(),next.get()));return true;
    }
    public static boolean claim(ServerPlayer p){
        if(!eligible(p))return false;var state=read(p);if(state.isEmpty())return false;var old=state.get();
        if(old.quest().claim(p.server.overworld().getGameTime()).isEmpty())return false;
        BigInteger cycles=old.tier()==5?old.cycles().add(BigInteger.ONE):old.cycles();if(cycles.toString().length()>128)return false;
        write(p,new State(Math.min(5,old.tier()+1),cycles,SansGodQualificationQuest.initial(p.getUUID())));return true;
    }
    @SubscribeEvent public static void commands(net.neoforged.neoforge.event.RegisterCommandsEvent e){
        var command=Commands.literal("evolution").executes(c->{var p=c.getSource().getPlayerOrException();p.sendSystemMessage(Component.literal(status(p)));return 1;});
        for(boolean begin:new boolean[]{true,false})command.then(Commands.literal(begin?"start":"claim").executes(c->{var p=c.getSource().getPlayerOrException();
            boolean ok=begin?start(p):claim(p);p.sendSystemMessage(Component.literal((ok?"Evolution updated. ":"Requires earned God/Ascension and a valid fresh combat journal. ")+status(p)));return ok?1:0;}));
        e.getDispatcher().register(Commands.literal("huntersans").then(command));
    }
}
