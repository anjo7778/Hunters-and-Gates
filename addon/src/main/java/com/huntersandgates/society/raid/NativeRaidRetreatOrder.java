package com.huntersandgates.society.raid;

import com.nexshey.huntersociety.data.HunterSocietySavedData;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/** Owner's optional request to defer new pursuit during this exact native raid.
 * Native follow, active combat, bodyguards, exit permission and settlement are unchanged. */
public final class NativeRaidRetreatOrder {
    public static final String KEY="huntersgates_raid_retreat_order_v1";
    public record Result(boolean ok,String message){}
    private NativeRaidRetreatOrder(){}

    private static boolean thread(ServerPlayer viewer){
        return viewer!=null&&viewer.getServer()!=null&&viewer.getServer().isSameThread();
    }

    private static boolean enabled(ServerPlayer viewer){
        var server=viewer.getServer();
        return server!=null&&server.overworld()!=null
                &&NativeTacticalReadiness.enabled(server,HunterSocietySavedData.get(server.overworld()));
    }

    private static boolean supported(ServerPlayer viewer,NativeRaidInstance.Access access){
        var muster=NativeRaidHelperHandoff.muster(viewer,access);
        return muster!=null&&muster.assigned()>=4&&muster.assigned()<=8
                &&muster.gathered()+muster.separated()==muster.assigned();
    }

    public static Result set(ServerPlayer viewer,boolean withdraw){
        if(!thread(viewer))return new Result(false,"No authoritative raid owner.");
        var tags=viewer.getPersistentData();
        if(!withdraw){
            tags.remove(KEY);
            return new Result(true,"Retreat order cancelled. Normal native tactics resume.");
        }
        var scoped=NativeRaidRecon.scoped(viewer,viewer.serverLevel().getGameTime());
        if(scoped==null)return new Result(false,"No verified current raid session.");
        if(!enabled(viewer))return new Result(false,"Autonomous raid tactics must be enabled.");
        if(!supported(viewer,scoped.access()))
            return new Result(false,"Retreat orders currently require four to eight accounted-for living NPC helpers.");
        tags.put(KEY,tags.getCompound(NativeRaidInstance.KEY).copy());
        return new Result(true,"Retreat requested. Assault Hunters may regroup instead of starting another distant fight. Immediate danger and native exit rules still apply.");
    }

    static boolean active(ServerPlayer viewer,NativeRaidRecon.ScopedReport scoped){
        if(!thread(viewer)||scoped==null)return false;
        var tags=viewer.getPersistentData();
        return tags.contains(KEY,Tag.TAG_COMPOUND)
                &&tags.getCompound(KEY).equals(tags.getCompound(NativeRaidInstance.KEY))
                &&enabled(viewer)&&supported(viewer,scoped.access());
    }

    static String describe(ServerPlayer viewer,NativeRaidRecon.ScopedReport scoped){
        if(!viewer.getPersistentData().contains(KEY))return "Retreat order: none.";
        return active(viewer,scoped)?"Retreat order: requested; immediate threats retain native combat."
                :"Retreat order: inactive or unsupported for this current squad.";
    }
}
