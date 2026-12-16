package com.huntersandgates.society.mixin;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.gate.NativeGateCredit;
import java.util.ArrayDeque;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.nexshey.huntersociety.ranker.RankerCareerManager",remap=false)
public abstract class CivicPlayerClearMixin {
    @Unique private static final ThreadLocal<ArrayDeque<Long>> huntersgates$clears=ThreadLocal.withInitial(ArrayDeque::new);
    @Inject(method="recordGateClear(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;IZZ)V",at=@At("HEAD"))
    private static void huntersgates$beginClear(ServerPlayer player,UUID raidGuild,int rank,boolean externalHelper,boolean solo,CallbackInfo callback) {
        long before=huntersgates$counter(player);var stack=huntersgates$clears.get();if(stack.size()>=8)stack.clear();stack.push(before);
    }
    @Inject(method="recordGateClear(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;IZZ)V",at=@At("RETURN"))
    private static void huntersgates$finishClear(ServerPlayer player,UUID raidGuild,int rank,boolean externalHelper,boolean solo,CallbackInfo callback) {
        var stack=huntersgates$clears.get();if(stack.isEmpty())return;long before=stack.pop();if(stack.isEmpty())huntersgates$clears.remove();
        if(player!=null && player.getServer()!=null){
            long after=huntersgates$counter(player);
            if(after<=before)return;
            var credit=NativeGateCredit.returning(player,rank);
            UUID gate=credit==null?null:credit.gate();
            CivicService.nativePlayerClearRecorded(player,gate,before,after);
            if(credit!=null && before>=0 && after-before==1){
                com.huntersandgates.society.gate.NativeGateClearance.completed(player,credit,rank,solo);
                boolean red=credit.red();
                com.huntersandgates.families.sans.ranged.JudgmentDevelopment.cleared(player,gate,rank,red);
                com.huntersandgates.monarch.NaturalMonarchProgress.cleared(player,gate,rank,red);
            }
        }
    }
    @Unique private static long huntersgates$counter(ServerPlayer player) {
        if(player==null || player.getServer()==null || !player.getServer().isSameThread())return 0;
        var profile=SocietyServices.nativeData(player.getServer()).getPlayerProfile(player.getUUID());
        if(profile==null)return 0;long a=Math.max(0,profile.soloGateClears),b=Math.max(0,profile.partyGateClears);return a>Long.MAX_VALUE-b?Long.MAX_VALUE:a+b;
    }
}
