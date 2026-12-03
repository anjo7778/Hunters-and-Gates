package com.huntersandgates.society.raid;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import static com.huntersandgates.society.raid.RaidInstanceScope.Point;

/** Private actual traversal samples inside the existing verified native instance.
 * Never moves a body, issues an exit request, discovers hidden rooms or loads chunks. */
public final class NativeRaidTraversal {
    public static final String KEY="huntersgates_raid_traversal_v1";
    private NativeRaidTraversal(){}
    private static boolean thread(ServerPlayer player){
        return player!=null&&player.getServer()!=null&&player.getServer().isSameThread();
    }
    private static Point position(ServerPlayer player){
        var p=player.blockPosition();return new Point(p.getX(),p.getY(),p.getZ());
    }
    static void opened(ServerPlayer player,CompoundTag proof,long now){
        if(!thread(player))return;
        var tags=player.getPersistentData();
        tags.remove(KEY);
        // The actual fresh confirmation has already validated instance membership.
        // Ordinary portals have no reviewed generated-instance geometry.
        if(!proof.hasUUID("instance"))return;
        var envelope=new CompoundTag();
        envelope.put("scope",proof.copy());
        envelope.putByteArray("trail",RaidTraversalTrail.save(RaidTraversalTrail.start(position(player),now)));
        tags.put(KEY,envelope);
    }
    private record Reviewed(CompoundTag envelope,RaidTraversalTrail.State state,NativeRaidInstance.Access access){}
    private static Reviewed review(ServerPlayer player,long now){
        if(!thread(player)||now<0)return null;
        var tags=player.getPersistentData();
        if(!tags.contains(KEY,Tag.TAG_COMPOUND))return null;
        var scoped=NativeRaidRecon.scoped(player,now);
        if(scoped==null||scoped.access().binding()==null)return null;
        var envelope=tags.getCompound(KEY);
        if(!envelope.contains("scope",Tag.TAG_COMPOUND)||!envelope.contains("trail",Tag.TAG_BYTE_ARRAY)
                ||!envelope.getCompound("scope").equals(tags.getCompound(NativeRaidInstance.KEY)))return null;
        try{
            var state=RaidTraversalTrail.load(envelope.getByteArray("trail"));
            if(state.tick()<scoped.ledger().session().entered()||state.tick()>now)return null;
            return new Reviewed(envelope,state,scoped.access());
        }catch(IllegalArgumentException invalid){return null;}
    }
    /** The existing native squad tick is invoked only after entry/transition tracking permits it. */
    public static void observe(ServerPlayer player,long now){
        if(now<0||now%RaidTraversalTrail.MAX_GAP!=0)return;
        var reviewed=review(player,now);
        if(reviewed==null)return;
        var next=RaidTraversalTrail.observe(reviewed.state(),position(player),now);
        if(!next.equals(reviewed.state()))reviewed.envelope().putByteArray("trail",RaidTraversalTrail.save(next));
    }
    static void finished(ServerPlayer player){
        if(thread(player)&&!player.getPersistentData().hasUUID("hs_active_gate"))player.getPersistentData().remove(KEY);
    }
    public static List<String> describe(ServerPlayer player){
        if(!thread(player))return List.of("No verified generated dungeon return trail.");
        long now=player.serverLevel().getGameTime();
        var reviewed=review(player,now);
        if(reviewed==null)return List.of("No verified generated dungeon return trail for your current raid.");
        var state=reviewed.state();
        // A changed native room volume must not expose an outdated traversal route.
        for(var p:state.points())
            if(!RaidInstanceScope.contains(reviewed.access().volumes(),p))
                return List.of("Native room boundaries changed; the old return trail is unavailable.");
        var exit=RaidExitEvidence.review(reviewed.access().exit(),reviewed.access().volumes(),state.points());
        var result=new ArrayList<String>();
        result.addAll(NativeRaidHelperHandoff.describeMuster(player,reviewed.access()));
        result.add(switch(exit.status()){
            case UNKNOWN -> "Native return status unavailable.";
            case SUPPRESSED -> "Native return portal is suppressed.";
            case DEFERRED -> "Native return portal placement is deferred.";
            case NOT_REGISTERED -> "No return position is currently registered by the native instance.";
            case NOT_OBSERVED -> "Native return position exists but has not been recorded on your current traversal trail.";
            case OBSERVED -> "Native return position matches an observed waypoint; its actual portal interaction is not certified.";
        });
        if(state.mode()!=RaidTraversalTrail.Mode.CONNECTED||!state.last().equals(position(player))
                ||now-state.tick()>RaidTraversalTrail.MAX_GAP){
            result.add("Return trail interrupted. Reconnect at an already recorded waypoint.");
            result.add("No unobserved route or exit is inferred.");
            return List.copyOf(result);
        }
        boolean knownExit=exit.status()==RaidExitEvidence.Status.OBSERVED;
        var destination=knownExit?exit.observedPosition():state.points().getFirst();
        int steps=state.points().size()-1-state.points().indexOf(destination);
        result.add("Observed return trail: "+steps+" recorded steps toward "+(knownExit?"the native return marker.":"the confirmed entry position."));
        var points=RaidTraversalTrail.backtrackTo(state,position(player),destination,now,6);
        for(int i=0;i<points.size();i++){
            var p=points.get(i);result.add((i+1)+": "+p.x()+", "+p.y()+", "+p.z());
        }
        if(points.isEmpty())result.add(knownExit?"You are at the recorded return marker.":"You are at the recorded entry observation.");
        result.add("Past observed positions only; current terrain, hazards and exit interaction permission are not certified.");
        return List.copyOf(result);
    }
}
