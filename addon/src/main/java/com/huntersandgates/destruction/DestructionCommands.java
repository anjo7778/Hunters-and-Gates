package com.huntersandgates.destruction;

import com.huntersandgates.HuntersGates;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Owner controls and native-wallet sponsorship; this command never invents damage. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class DestructionCommands {
    private DestructionCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hgdestruction")
            .executes(c->status(c.getSource()))
            .then(Commands.literal("status").executes(c->status(c.getSource())))
            .then(Commands.literal("incidents").executes(c->incidents(c.getSource())))
            .then(Commands.literal("repair").then(Commands.argument("incident",UuidArgument.uuid())
                .executes(c->reply(c.getSource(),DestructionService.sponsor(c.getSource().getPlayerOrException(),UuidArgument.getUuid(c,"incident"))))))
            .then(Commands.literal("mode").requires(DestructionCommands::owner)
                .then(Commands.argument("mode",StringArgumentType.word()).suggests((c,b)->{
                    for(var mode:DestructionPolicy.Mode.values())b.suggest(mode.name().toLowerCase(Locale.ROOT));
                    return b.buildFuture();
                }).executes(c->mode(c.getSource(),StringArgumentType.getString(c,"mode")))))
            .then(Commands.literal("player_property").requires(DestructionCommands::owner)
                .then(Commands.argument("enabled",BoolArgumentType.bool()).executes(c->property(c.getSource(),BoolArgumentType.getBool(c,"enabled")))))
            .then(Commands.literal("protect").requires(DestructionCommands::owner)
                .then(Commands.argument("radius",IntegerArgumentType.integer(1,128)).executes(c->protect(c.getSource(),IntegerArgumentType.getInteger(c,"radius")))))
            .then(Commands.literal("unprotect").requires(DestructionCommands::owner)
                .then(Commands.argument("zone",UuidArgument.uuid()).executes(c->unprotect(c.getSource(),UuidArgument.getUuid(c,"zone")))))
            .then(Commands.literal("section").requires(DestructionCommands::owner)
                .then(Commands.argument("min",BlockPosArgument.blockPos()).then(Commands.argument("max",BlockPosArgument.blockPos())
                    .executes(c->section(c.getSource(),BlockPosArgument.getBlockPos(c,"min"),BlockPosArgument.getBlockPos(c,"max"))))))
            .then(Commands.literal("resume_section").requires(DestructionCommands::owner)
                .then(Commands.argument("section",UuidArgument.uuid()).executes(c->reply(c.getSource(),DestructionService.resumeSection(c.getSource().getPlayerOrException(),UuidArgument.getUuid(c,"section"))))))
            .then(Commands.literal("acknowledge").requires(DestructionCommands::owner)
                .then(Commands.argument("incident",UuidArgument.uuid()).executes(c->acknowledge(c.getSource(),UuidArgument.getUuid(c,"incident"))))));
    }
    private static boolean owner(CommandSourceStack source) {
        return source.hasPermission(2)||source.getEntity() instanceof ServerPlayer player&&DestructionService.canEdit(player);
    }
    private static DestructionSavedData healthy(CommandSourceStack source) {
        var saved=DestructionService.data(source.getServer());
        if(saved.healthy(source.getServer().overworld().getSeed()))return saved;
        source.sendFailure(Component.literal("Destruction data is unavailable or preserved read-only. No changes were made."));
        return null;
    }
    private static int reply(CommandSourceStack source,String message) {
        source.sendSuccess(()->Component.literal(message),false);return 1;
    }
    private static int fail(CommandSourceStack source,String message) {
        source.sendFailure(Component.literal(message));return 0;
    }
    private static int status(CommandSourceStack source) {
        var saved=healthy(source);if(saved==null)return 0;
        int pending=0,conflicts=0;
        for(UUID id:saved.ledger().incidents()) {
            var progress=saved.ledger().progress(id);pending+=progress.pending();conflicts+=progress.conflicts();
        }
        reply(source,"Destruction: "+saved.ledger().policy().mode().name().toLowerCase(Locale.ROOT)+
                "; "+pending+" pending blocks, "+conflicts+" edit conflicts, "+saved.ledger().incidents().size()+" incidents.");
        reply(source,"Use /hgdestruction incidents and /hgdestruction repair <incident>. Owner settings are also available in the Destruction tab.");
        if(owner(source)) {
            reply(source,"Protected zones: "+saved.zones().size()+"; registered sections: "+saved.sections().size()+".");
            for(var zone:saved.zones())reply(source,"Zone "+zone.id()+" at "+zone.dimension()+" "+zone.x()+", "+zone.z()+" radius "+zone.radius());
            for(var section:saved.sections())reply(source,"Section "+section.id()+" at "+section.min.toShortString()+" to "+section.max.toShortString()+
                    (section.cancelled?" (interrupted; owner can resume)":section.triggered?" (collapse registered)":" (monitoring supports)"));
        }
        return 1;
    }
    private static int incidents(CommandSourceStack source) {
        var saved=healthy(source);if(saved==null)return 0;
        if(saved.ledger().incidents().isEmpty())return reply(source,"No tracked destruction incidents.");
        int shown=0;
        for(UUID id:saved.ledger().incidents()) {
            if(shown++>=20)break;
            var p=saved.ledger().progress(id);
            reply(source,id+": "+p.pending()+" pending, "+p.restored()+" restored, "+p.conflicts()+" conflicts"+
                    (saved.isGateIncident(id)?" (gate incident)":""));
        }
        return 1;
    }
    private static int mode(CommandSourceStack source,String value) {
        var saved=healthy(source);if(saved==null)return 0;
        try {
            var mode=DestructionPolicy.Mode.valueOf(value.toUpperCase(Locale.ROOT));
            saved.ledger().policy(saved.ledger().policy().withMode(mode));saved.setDirty();
            return reply(source,"Destruction mode: "+mode.name().toLowerCase(Locale.ROOT)+".");
        } catch(IllegalArgumentException e) {return fail(source,"Choose off, visual, limited, realistic or unrestricted.");}
    }
    private static int property(CommandSourceStack source,boolean enabled) {
        var saved=healthy(source);if(saved==null)return 0;
        saved.ledger().policy(saved.ledger().policy().withPlayerProperty(enabled));saved.setDirty();
        return reply(source,"Damage to registered private city property: "+enabled+". Explicit protection zones remain protected.");
    }
    private static int protect(CommandSourceStack source,int radius)throws CommandSyntaxException {
        var saved=healthy(source);if(saved==null)return 0;
        var player=source.getPlayerOrException();
        var zone=new DestructionSavedData.Zone(UUID.randomUUID(),player.level().dimension().location().toString(),player.blockPosition().getX(),player.blockPosition().getZ(),radius);
        if(!saved.protect(zone))return fail(source,"Protection capacity reached.");
        return reply(source,"Protected zone "+zone.id()+" with horizontal radius "+radius+".");
    }
    private static int unprotect(CommandSourceStack source,UUID id) {
        var saved=healthy(source);if(saved==null)return 0;
        return saved.unprotect(id)?reply(source,"Removed protection zone "+id+"."):fail(source,"Unknown protected zone.");
    }
    private static int section(CommandSourceStack source,BlockPos first,BlockPos second)throws CommandSyntaxException {
        var saved=healthy(source);if(saved==null)return 0;
        var player=source.getPlayerOrException();var level=player.serverLevel();
        if(level.dimension()!=Level.OVERWORLD)return fail(source,"Register destruction sections in the Overworld.");
        BlockPos min=new BlockPos(Math.min(first.getX(),second.getX()),Math.min(first.getY(),second.getY()),Math.min(first.getZ(),second.getZ()));
        BlockPos max=new BlockPos(Math.max(first.getX(),second.getX()),Math.max(first.getY(),second.getY()),Math.max(first.getZ(),second.getZ()));
        var supports=new LinkedHashSet<Long>();
        for(int x:new int[]{min.getX(),max.getX()})for(int z:new int[]{min.getZ(),max.getZ()}) {
            var pos=new BlockPos(x,min.getY(),z);
            if(!DestructionService.loaded(level,pos))return fail(source,"All support corners must be in loaded chunks.");
            var state=level.getBlockState(pos);
            if(state.hasBlockEntity()||!state.getFluidState().isEmpty()||!state.isFaceSturdy(level,pos,Direction.UP))
                return fail(source,"Each lower corner must contain a solid support with no inventory or fluid.");
            supports.add(pos.asLong());
        }
        try {
            var section=new DestructionSavedData.Section(UUID.randomUUID(),level.dimension().location().toString(),min,max,supports);
            if(!saved.register(section))return fail(source,"Section overlaps an existing section or the section limit was reached.");
            return reply(source,"Registered structural section "+section.id()+" ("+section.volume()+" blocks). Realistic/unrestricted mode monitors its supports.");
        } catch(IllegalArgumentException e) {
            return fail(source,"A section needs at least two support corners, sides of at most 32 blocks and a volume of at most 4096 blocks.");
        }
    }
    private static int acknowledge(CommandSourceStack source,UUID incident) {
        var saved=healthy(source);if(saved==null)return 0;
        return saved.acknowledge(incident)?reply(source,"Retired settled incident "+incident+"."):fail(source,"Incident still has pending damage, active jobs or unreturned funds, or is unknown.");
    }
}
