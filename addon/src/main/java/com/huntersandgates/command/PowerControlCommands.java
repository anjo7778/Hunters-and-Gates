package com.huntersandgates.command;

import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.progression.*;
import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.*;
import java.util.function.UnaryOperator;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;

/** Self-owned control adapter for the native System UI lane; no XP, power or identity grants. */
final class PowerControlCommands {
    private PowerControlCommands(){}
    static LiteralArgumentBuilder<CommandSourceStack> tree(){
        var family=Commands.argument("family",StringArgumentType.word()).suggests((context,builder)->{
            var player=context.getSource().getPlayerOrException();return SharedSuggestionProvider.suggest(
                    PowerProgression.get(player).map(p->p.families().keySet()).orElse(Set.of()),builder);
        }).executes(context->{
            var actor=context.getSource().getPlayerOrException();String id=StringArgumentType.getString(context,"family");
            var controls=PowerPreferences.controls(actor,id).orElse(null);
            context.getSource().sendSuccess(()->Component.literal(controls==null?"That power is not acquired.":id+": "+controls+". Preferences apply only to learned autonomous mechanics."),false);return controls==null?0:1;
        });
        for(String key:List.of("offense","defense","allies","counters","bones","emergency","reposition"))
            family.then(Commands.literal(key).then(Commands.argument("enabled",BoolArgumentType.bool())
                    .executes(c->edit(c,old->old.toggle(key,BoolArgumentType.getBool(c,"enabled"))))));
        family.then(Commands.literal("range").then(Commands.argument("value",IntegerArgumentType.integer(6,32))
                .executes(c->edit(c,old->old.limits(IntegerArgumentType.getInteger(c,"value"),old.maximumConstructs(),old.reservePercent())))));
        family.then(Commands.literal("constructs").then(Commands.argument("value",IntegerArgumentType.integer(1,16))
                .executes(c->edit(c,old->old.limits(old.range(),IntegerArgumentType.getInteger(c,"value"),old.reservePercent())))));
        family.then(Commands.literal("reserve").then(Commands.argument("value",IntegerArgumentType.integer(0,90))
                .executes(c->edit(c,old->old.limits(old.range(),old.maximumConstructs(),IntegerArgumentType.getInteger(c,"value"))))));
        family.then(Commands.literal("priority").then(Commands.argument("value",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(Arrays.stream(AutomationControls.Priority.values()).map(v->v.name().toLowerCase(Locale.ROOT)),b))
                .executes(c->edit(c,old->old.priorities(AutomationControls.Priority.valueOf(StringArgumentType.getString(c,"value").toUpperCase(Locale.ROOT)),old.targets())))));
        family.then(Commands.literal("targets").then(Commands.argument("value",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(Arrays.stream(AutomationControls.TargetPreference.values()).map(v->v.name().toLowerCase(Locale.ROOT)),b))
                .executes(c->edit(c,old->old.priorities(old.priority(),AutomationControls.TargetPreference.valueOf(StringArgumentType.getString(c,"value").toUpperCase(Locale.ROOT)))))));
        family.then(Commands.literal("dismiss").executes(c->{
            var actor=c.getSource().getPlayerOrException();String id=StringArgumentType.getString(c,"family");
            var controllers=actor.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,actor.getBoundingBox().inflate(128),
                    e->e.ownedBy(actor)&&e.family().equals(id)&&e.isAutonomous());controllers.forEach(PowerFormationEntity::discard);
            c.getSource().sendSuccess(()->Component.literal("Dismissed "+controllers.size()+" autonomous controller(s)."),false);return controllers.size();
        }));
        return Commands.literal("automation").then(family);
    }
    private static int edit(CommandContext<CommandSourceStack> context,UnaryOperator<AutomationControls> change)throws CommandSyntaxException{
        var actor=context.getSource().getPlayerOrException();String id=StringArgumentType.getString(context,"family");
        try{
            var portfolio=PowerProgression.get(actor).orElseThrow(()->new IllegalStateException("Saved power progression is unavailable."));
            if(!portfolio.owns(id))throw new IllegalArgumentException("That power is not acquired.");
            var next=change.apply(portfolio.controlsFor(id));
            if(!PowerPreferences.configure(actor,portfolio.revision(),id,next))throw new IllegalStateException("Power records changed. Try again.");
            context.getSource().sendSuccess(()->Component.literal("Saved "+id+" controls. No techniques or progression were granted."),false);return 1;
        }catch(IllegalArgumentException|IllegalStateException invalid){context.getSource().sendFailure(Component.literal(invalid.getMessage()));return 0;}
    }
}
