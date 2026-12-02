package com.huntersandgates.command;

import com.huntersandgates.equipment.ArtifactActivation;
import com.huntersandgates.equipment.CuriosArtifactAccess;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Normal player command used by configurable keys; the connection supplies its actor. */
public final class ArtifactCommands {
    private static final Map<ServerPlayer,Long> REQUESTS=new WeakHashMap<>();
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("hgartifact")
            .executes(c->{
                c.getSource().sendSuccess(()->Component.translatable("message.huntersgates.artifact.help"),false);
                return 1;
            })
            .then(Commands.literal("guardian").executes(c->use(c.getSource(),ArtifactActivation.Kind.GUARDIAN)))
            .then(Commands.literal("regeneration").executes(c->use(c.getSource(),ArtifactActivation.Kind.REGENERATION))));
    }
    private static int use(CommandSourceStack source,ArtifactActivation.Kind kind){
        if(!(source.getEntity() instanceof ServerPlayer player)||player.getServer()==null||!player.getServer().isSameThread())return 0;
        long now=player.getServer().overworld().getGameTime();
        Long prior=REQUESTS.get(player);
        if(prior!=null&&now>=prior&&now-prior<4)return 0;
        REQUESTS.put(player,now);
        var result=CuriosArtifactAccess.activate(player,kind);
        String key=switch(result){
            case ACTIVATED -> "activated";
            case NOT_EQUIPPED -> "not_equipped";
            case INELIGIBLE -> "ineligible";
            case COOLDOWN -> "cooldown";
            default -> "unavailable";
        };
        player.displayClientMessage(Component.translatable("message.huntersgates.artifact."+key,kind.item().getDescription()),true);
        return result==ArtifactActivation.Result.ACTIVATED?1:0;
    }
    private ArtifactCommands(){}
}
