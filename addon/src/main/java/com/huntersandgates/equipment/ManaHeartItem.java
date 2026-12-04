package com.huntersandgates.equipment;

import java.util.List;
import com.huntersandgates.integration.NativeHunterAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;

/** Finite ordinary accessory restoring the pinned SLR native spendable MP. */
public final class ManaHeartItem extends Item {
    public static final int CHARGES=5,COOLDOWN_TICKS=2400;
    public static final double FRACTION=.15,MAX_RESTORE=80;
    public static final String SPENT="huntersgates:mana_heart_spent";
    public ManaHeartItem(Properties properties){super(properties);}
    public static int remaining(ItemStack stack){
        if(stack==null||!stack.is(ArtifactContent.MANA_HEART.get())||stack.getCount()!=1)return 0;
        var custom=stack.get(DataComponents.CUSTOM_DATA);
        if(custom==null||!custom.contains(SPENT))return CHARGES;
        var tag=custom.copyTag();
        if(!tag.contains(SPENT,Tag.TAG_INT))return 0;
        int spent=tag.getInt(SPENT);
        return spent>=0&&spent<CHARGES?CHARGES-spent:0;
    }
    /** Zero if invalid, full, or the positive gain is not representable. */
    public static double gain(double current,double maximum){
        if(!Double.isFinite(current)||!Double.isFinite(maximum)||current<0||maximum<=0||current>=maximum)return 0;
        double next=Math.min(maximum,current+Math.min(MAX_RESTORE,maximum*FRACTION));
        return next>current?next-current:0;
    }
    private static SololevelingModVariables.PlayerVariables state(Player player){
        if(player==null||!NativeHunterAccess.isAwakened(player))return null;
        var nativeState=player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
        if(nativeState==null||nativeState.isEmpty())return null;
        var state=nativeState.get();
        // Do not overwrite a mismatched/invalid capability or native mana mode.
        return Double.compare(state.MP,HunterMana.current(player))==0?state:null;
    }
    public static boolean available(Player player){
        var nativeState=state(player);
        return nativeState!=null&&gain(nativeState.MP,HunterMana.maximum(player))>0;
    }
    /** Invoked only after the real slot debit and cooldown reservation. */
    static boolean restore(ServerPlayer player){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread()
            ||!player.isAlive()||player.isSpectator()
            ||com.huntersandgates.tournament.TournamentSuppression.limited(player)
            ||com.huntersandgates.tournament.TournamentService.protectedEntity(player))return false;
        var nativeState=state(player);
        if(nativeState==null)return false;
        double maximum=HunterMana.maximum(player),delta=gain(nativeState.MP,maximum);
        if(delta<=0)return false;
        // Same actual SLR capability + synchronization contract used by native
        // power operations. No mutation of Mana/max, rank, class or System.
        nativeState.MP=Math.min(maximum,nativeState.MP+delta);
        nativeState.syncPlayerVariables(player);
        return true;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        return ArtifactActivation.useInHand(ArtifactActivation.Kind.MANA_HEART,level,player,hand);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("item.huntersgates.mana_heart.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.huntersgates.mana_heart.charges",remaining(stack),CHARGES).withStyle(ChatFormatting.AQUA));
        if(net.neoforged.fml.ModList.get().isLoaded("curios"))
            lines.add(Component.translatable("item.huntersgates.mana_heart.hint").withStyle(ChatFormatting.DARK_AQUA));
    }
}
