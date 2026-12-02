package com.huntersandgates.families.sans;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static com.huntersandgates.families.sans.ColossusRenewal.*;

/** Survival owner-only settings; no command creates a summon or grants mana. */
public final class ColossusRenewalCommands {
    private ColossusRenewalCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var command=Commands.literal("huntercolossus").executes(c->status(c.getSource()));
        command.then(Commands.literal("status").executes(c->status(c.getSource())));
        command.then(Commands.literal("menu").executes(c->openMenu(c.getSource())));
        command.then(Commands.literal("select").then(Commands.argument("slot",IntegerArgumentType.integer(1,3)).executes(c->{
            int slot=IntegerArgumentType.getInteger(c,"slot");
            return result(c.getSource(),ColossusSessions.select(c.getSource().getPlayerOrException(),slot-1),"Selected Colossus "+slot);
        })));
        command.then(Commands.literal("repair").then(Commands.argument("enabled",BoolArgumentType.bool()).executes(c->
                edit(c.getSource(),s->new Settings(BoolArgumentType.getBool(c,"enabled"),s.rebuild(),s.reserve(),s.priority(),s.beam())))));
        command.then(Commands.literal("reconstruct").then(Commands.argument("enabled",BoolArgumentType.bool()).executes(c->
                edit(c.getSource(),s->new Settings(s.repair(),BoolArgumentType.getBool(c,"enabled"),s.reserve(),s.priority(),s.beam())))));
        command.then(Commands.literal("reserve").then(Commands.argument("percent",IntegerArgumentType.integer(0,90)).executes(c->
                edit(c.getSource(),s->new Settings(s.repair(),s.rebuild(),IntegerArgumentType.getInteger(c,"percent"),s.priority(),s.beam())))));
        command.then(Commands.literal("priority").then(Commands.argument("mode",StringArgumentType.word())
                .suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(new String[]{"low","normal","high"},b))
                .executes(c->edit(c.getSource(),s->new Settings(s.repair(),s.rebuild(),s.reserve(),
                        Priority.valueOf(StringArgumentType.getString(c,"mode").toUpperCase(Locale.ROOT)),s.beam())))));
        command.then(Commands.literal("beam").then(Commands.argument("mode",StringArgumentType.word())
                .suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(new String[]{"automatic","manual","disabled"},b))
                .executes(c->edit(c.getSource(),s->new Settings(s.repair(),s.rebuild(),s.reserve(),s.priority(),
                        Beam.valueOf(StringArgumentType.getString(c,"mode").toUpperCase(Locale.ROOT)))))));
        for(var next:ColossusCombatController.Command.values()){
            String id=next.name().toLowerCase(Locale.ROOT);
            command.then(Commands.literal(id).executes(c->control(c.getSource(),next)));
        }
        command.then(Commands.literal("dismiss").executes(c->dismiss(c.getSource())));
        command.then(Commands.literal("strike").then(Commands.argument("attack",StringArgumentType.word())
                .suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(
                        java.util.Arrays.stream(ColossusCombatController.Attack.values()).map(a->a.name().toLowerCase(Locale.ROOT)).toList(),b))
                .executes(c->strike(c.getSource(),StringArgumentType.getString(c,"attack")))));
        event.getDispatcher().register(command);
    }
    private static int openMenu(CommandSourceStack source)throws CommandSyntaxException{
        return result(source,ColossusMenuNetwork.open(source.getPlayerOrException()),"Colossus management opened");
    }
    private static int control(CommandSourceStack source,ColossusCombatController.Command next)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();var active=ColossusSessions.current(owner);
        var target=next==ColossusCombatController.Command.ATTACK?com.huntersandgates.platform.PowerTargets.aimed(owner,36):null;
        return result(source,active.isPresent()&&active.get().command(owner,next,target,owner.position()),"Colossus: "+next.name().toLowerCase(Locale.ROOT));
    }
    private static int dismiss(CommandSourceStack source)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        return result(source,ColossusSessions.current(owner).map(a->a.dismiss(owner)).orElse(false),"Colossus dismissed");
    }
    private static int strike(CommandSourceStack source,String name)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        try{
            var kind=ColossusCombatController.Attack.valueOf(name.toUpperCase(Locale.ROOT));
            return result(source,ColossusSessions.current(owner).map(a->a.strike(owner,kind,
                    com.huntersandgates.platform.PowerTargets.aimed(owner,36))).orElse(false),"Colossus attack prepared");
        }catch(IllegalArgumentException invalid){return result(source,false,"");}
    }
    private static int result(CommandSourceStack source,boolean success,String message){
        if(!success){source.sendFailure(Component.literal("No active Colossus, valid target, safe position, available attack or sufficient mana."));return 0;}
        source.sendSuccess(()->Component.literal(message),false);return 1;
    }
    private static int status(CommandSourceStack source)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        if(!PowerCombat.eligible(owner,PowerFamily.SANS)){source.sendFailure(Component.literal("An awakened Sans owner is required."));return 0;}
        var result=ColossusRecoveryStore.settings(owner);
        if(result.isEmpty()){source.sendFailure(Component.literal("Unknown saved settings; original preserved."));return 0;}
        source.sendSuccess(()->Component.literal(ColossusSessions.status(owner)),false);
        var s=result.get();source.sendSuccess(()->Component.literal("Colossus: repair="+s.repair()+"; reconstruct="+s.rebuild()
                +"; reserve="+s.reserve()+"%; priority="+s.priority()+"; beam="+s.beam()),false);return 1;
    }
    private static int edit(CommandSourceStack source,UnaryOperator<Settings> update)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        try{if(ColossusRecoveryStore.configure(owner,update))return status(source);}
        catch(IllegalArgumentException invalid){source.sendFailure(Component.literal("Invalid Colossus setting."));return 0;}
        source.sendFailure(Component.literal("Sans ownership and recognized settings are required."));return 0;
    }
}
