package com.huntersandgates.society;

import com.huntersandgates.evolution.system.NpcSystemEnrollment;
import com.huntersandgates.evolution.system.NpcSystemState;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Conservative registration pilot; native activity and inline profile remain the only owners. */
public final class NativeNpcSystemBridge {
    public static final String KEY="huntersgates_npc_system_v1";
    private static MinecraftServer activeServer;
    private static HunterSocietySavedData activeOwner;
    private NativeNpcSystemBridge(){}
    private static NativeNpcSystemCarrier carrier(SocietyHunterProfile profile){return (NativeNpcSystemCarrier)(Object)profile;}
    public static void beginSweep(MinecraftServer server,HunterSocietySavedData owner){
        if(!server.isSameThread()||server.overworld()==null||!owner.isWorldAgeInitialized()
                ||HunterSocietySavedData.get(server.overworld())!=owner)return;
        activeServer=server;activeOwner=owner;
    }
    public static void reset(){activeServer=null;activeOwner=null;}
    /** Called only at the original insertion seam when the native identity is absent. */
    public static void prepareRegistration(HunterSocietySavedData owner,SocietyHunterProfile profile){
        var c=carrier(profile);
        if(c.hg$knownSystemRegistration())return;
        c.hg$markSystemRegistrationKnown();
        var server=activeServer;
        if(server==null||!server.isSameThread()||activeOwner!=owner||!owner.isWorldAgeInitialized()
                ||owner.getHunterProfile(profile.hunterId)!=null||!eligible(server,owner,profile)
                ||profile.createdCycle!=owner.getSimulationCycle()||profile.trainingSessions!=0||profile.raids!=0||profile.wins!=0
                ||c.hg$getNpcSystem()!=null||c.hg$getQuarantinedNpcSystem()!=null)return;
        try{
            var view=NativeNpcSystemSettings.snapshot(server);
            if(!view.healthy()||!view.policy().enabled())return;
            c.hg$setPendingNpcSystem(NpcSystemEnrollment.register(profile.hunterId,server.overworld().getSeed(),view.revision(),view.policy(),counters(profile)));
        }catch(RuntimeException invalid){
            LogUtils.getLogger().warn("NPC System registration withheld for {}",profile.hunterId,invalid);
        }
    }
    /**
     * Only the bounded post-bootstrap reconciliation may finalize a candidate.
     * A donor may register a shell before marking it canonical or assigning
     * its final creation cycle. A settings change, missing growth owner, or
     * invalid finalized identity fails closed; no second selection is made.
     */
    public static boolean finalizeRegistration(MinecraftServer server,HunterSocietySavedData owner,SocietyHunterProfile profile){
        if(server!=activeServer||owner!=activeOwner||!server.isSameThread()
                ||owner.getHunterProfile(profile.hunterId)!=profile)return false;
        var c=carrier(profile);var candidate=c.hg$getPendingNpcSystem();
        if(candidate==null)return false;
        c.hg$setPendingNpcSystem(null);
        try {
            var view=NativeNpcSystemSettings.snapshot(server);
            var growth=(NativeGrowthCarrier)(Object)profile;
            if(!view.healthy()||!view.policy().enabled()||view.revision()!=candidate.policyRevision()
                    ||!candidate.state().hunter().equals(profile.hunterId)||!eligible(server,owner,profile)
                    ||profile.createdCycle!=owner.getSimulationCycle()||profile.trainingSessions!=0||profile.raids!=0||profile.wins!=0
                    ||growth.hg$getGrowth()==null||growth.hg$getQuarantinedGrowth()!=null
                    ||c.hg$getNpcSystem()!=null||c.hg$getQuarantinedNpcSystem()!=null)return false;
            c.hg$setNpcSystem(candidate);owner.setDirty();return true;
        }catch(RuntimeException invalid){
            LogUtils.getLogger().warn("NPC System finalized registration withheld for {}",profile.hunterId,invalid);
            return false;
        }
    }
    public static void preserveIdentity(SocietyHunterProfile existing,SocietyHunterProfile incoming){
        if(!existing.hunterId.equals(incoming.hunterId))return;
        var old=carrier(existing);var next=carrier(incoming);
        next.hg$markSystemRegistrationKnown();next.hg$setNpcSystem(old.hg$getNpcSystem());
        // Preserve at most the same provisional candidate, never draw again.
        next.hg$setPendingNpcSystem(old.hg$getPendingNpcSystem());
        old.hg$setPendingNpcSystem(null);
        next.hg$setQuarantinedNpcSystem(old.hg$getQuarantinedNpcSystem());
    }
    public static void writeProfile(SocietyHunterProfile profile,CompoundTag tag){
        var c=carrier(profile);
        if(c.hg$getQuarantinedNpcSystem()!=null)tag.put(KEY,c.hg$getQuarantinedNpcSystem().copy());
        else if(c.hg$getNpcSystem()!=null)tag.putString(KEY,c.hg$getNpcSystem().encode());
    }
    public static void readProfile(SocietyHunterProfile profile,CompoundTag tag){
        var c=carrier(profile);
        c.hg$markSystemRegistrationKnown();
        // A saved/reopened shell never reconstructs an unpublished candidate.
        c.hg$setPendingNpcSystem(null);
        var raw=tag.get(KEY);
        if(raw==null)return;
        try{
            if(raw.getId()!=Tag.TAG_STRING)throw new IllegalArgumentException("NPC System record must be a string");
            c.hg$setNpcSystem(NpcSystemEnrollment.decode(raw.getAsString(),profile.hunterId));
            c.hg$setQuarantinedNpcSystem(null);
        }catch(RuntimeException invalid){
            c.hg$setNpcSystem(null);c.hg$setQuarantinedNpcSystem(raw);
            LogUtils.getLogger().warn("Preserved invalid NPC System record for {}",profile.hunterId,invalid);
        }
    }
    private static NpcSystemState.Counters counters(SocietyHunterProfile profile){
        if(profile.wins>profile.raids)throw new IllegalArgumentException("Invalid native raid totals");
        return new NpcSystemState.Counters(profile.trainingSessions,profile.wins,0);
    }
    private static boolean eligible(MinecraftServer server,HunterSocietySavedData owner,SocietyHunterProfile profile){
        return profile.hunterId!=null&&!profile.canonical&&profile.status==HunterLifeStatus.ACTIVE&&!profile.retirementRequested
                &&owner.getPlayerProfile(profile.hunterId)==null&&server.getPlayerList().getPlayer(profile.hunterId)==null;
    }
    /** Called by native XP completion and bounded reconciliation. No arbitrary XP or event arguments. */
    public static boolean reconcile(MinecraftServer server,HunterSocietySavedData owner,SocietyHunterProfile profile){
        if(server!=activeServer||owner!=activeOwner||!server.isSameThread()||owner.getHunterProfile(profile.hunterId)!=profile)return false;
        var c=carrier(profile);var old=c.hg$getNpcSystem();
        if(old==null||!old.state().hunter().equals(profile.hunterId)||c.hg$getQuarantinedNpcSystem()!=null)return false;
        boolean changed=false,rewarded=false;
        try{
            var view=NativeNpcSystemSettings.snapshot(server);
            boolean eligible=eligible(server,owner,profile);
            var next=old.observe(view.revision(),view.policy(),counters(profile),eligible);
            var growthCarrier=(NativeGrowthCarrier)(Object)profile;
            var growth=growthCarrier.hg$getGrowth();
            if(eligible&&view.healthy()&&next.rewardXp(view.policy())>0
                    &&growth!=null&&growth.evolution()!=null&&growthCarrier.hg$getQuarantinedGrowth()==null
                    &&NativeSocietyGrowthBridge.evolutionGrowthActive(server,profile)){
                // Prepare both values before mutating either. Both serialize in the same native
                // profile's save() tag on the owning thread; no second wallet, ledger or awardXp call.
                var upgraded=growth.awardSystemQuest(next,view.policy());
                next=next.acknowledge(view.policy());
                growthCarrier.hg$setGrowth(upgraded);
                c.hg$setNpcSystem(next);
                changed=true;rewarded=true;
            }else if(!next.equals(old)){c.hg$setNpcSystem(next);changed=true;}
            if(changed)owner.setDirty();
        }catch(RuntimeException invalid){
            LogUtils.getLogger().warn("NPC System observation withheld for {}",profile.hunterId,invalid);
            return changed;
        }
        if(rewarded){
            try{
                NativeSocietyGrowthBridge.projectPower(profile);
                HunterProgressionRules.recalculatePower(profile);
                NativeSocietyGrowthBridge.refreshMainPresence(server,profile);
            }catch(RuntimeException invalid){
                LogUtils.getLogger().warn("NPC System reward saved; native projection will reconcile for {}",profile.hunterId,invalid);
            }
        }
        return changed;
    }
    public static void commands(RegisterCommandsEvent event){
        var root=Commands.literal("hunternpcsystem").requires(LivingTimeServer::canEdit).executes(ctx->status(ctx.getSource()));
        root.then(Commands.literal("status").executes(ctx->status(ctx.getSource())));
        root.then(Commands.literal("enable").executes(ctx->configure(ctx.getSource(),true,null)));
        root.then(Commands.literal("disable").executes(ctx->configure(ctx.getSource(),false,null)));
        root.then(Commands.literal("chance").then(Commands.argument("per_million",IntegerArgumentType.integer(0,1_000_000))
                .executes(ctx->configure(ctx.getSource(),null,IntegerArgumentType.getInteger(ctx,"per_million")))));
        root.then(Commands.literal("inspect").then(Commands.argument("hunter",StringArgumentType.word())
                .executes(ctx->inspect(ctx.getSource(),StringArgumentType.getString(ctx,"hunter")))));
        event.getDispatcher().register(root);
    }
    private static int configure(CommandSourceStack source,Boolean enabled,Integer chance){
        try{
            var before=NativeNpcSystemSettings.snapshot(source.getServer());
            NativeNpcSystemSettings.configure(source.getServer(),before.revision(),new NpcSystemState.Policy(
                    enabled==null?before.policy().enabled():enabled,chance==null?before.policy().chancePerMillion():chance));
            return status(source);
        }catch(RuntimeException invalid){source.sendFailure(Component.literal(invalid.getMessage()));return 0;}
    }
    private static int status(CommandSourceStack source){
        var v=NativeNpcSystemSettings.snapshot(source.getServer());
        if(!v.healthy()){source.sendFailure(Component.literal("NPC System settings need recovery."));return 0;}
        source.sendSuccess(()->Component.literal("NPC Systems "+(v.policy().enabled()?"enabled":"disabled")
                +" | chance "+v.policy().chancePerMillion()+"/1,000,000 | newly registered native Hunters only; training/raid quests, XP rewards require NPC evolution."),false);
        return 1;
    }
    private static int inspect(CommandSourceStack source,String raw){
        try{
            var id=UUID.fromString(raw);
            if(!id.toString().equals(raw))throw new IllegalArgumentException("Use a canonical Hunter UUID");
            var p=HunterSocietySavedData.get(source.getServer().overworld()).getHunterProfile(id);
            if(p==null)throw new IllegalArgumentException("Unknown native Hunter");
            var c=carrier(p);
            if(c.hg$getQuarantinedNpcSystem()!=null)throw new IllegalStateException("NPC System record needs recovery.");
            var s=c.hg$getNpcSystem();
            source.sendSuccess(()->Component.literal(s==null?"No recorded NPC System enrollment":
                    s.state().selection()+" | "+(s.state().quest()==null?"no active quest":
                    s.state().quest().earned()+"/"+s.state().quest().target()+" "+s.state().quest().status())),false);
            return 1;
        }catch(RuntimeException invalid){source.sendFailure(Component.literal(invalid.getMessage()));return 0;}
    }
}
