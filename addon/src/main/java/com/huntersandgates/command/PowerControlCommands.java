package com.huntersandgates.command;

import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.fire.PowerFieldEntity;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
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
                    PowerProgression.get(player).map(p->p.families().keySet()).orElse(Set.of()).stream()
                            .filter(id->!PowerPreferences.features(id).isEmpty()),builder);
        }).executes(context->{
            var actor=context.getSource().getPlayerOrException();String id=StringArgumentType.getString(context,"family");
            var controls=PowerPreferences.controls(actor,id).orElse(null);
            var values=new TreeMap<String,Object>();
            if(controls!=null)for(String key:PowerPreferences.features(id))if(!key.equals("dismiss"))values.put(key,value(controls,key));
            context.getSource().sendSuccess(()->Component.literal(controls==null?"That power has no acquired configurable mechanics.":id+": "+values+". Preferences apply to learned mechanics."),false);return controls==null?0:1;
        });
        var option=Commands.argument("option",StringArgumentType.word()).suggests((c,b)->
                SharedSuggestionProvider.suggest(PowerPreferences.features(StringArgumentType.getString(c,"family")),b));
        option.executes(c->{
            var actor=c.getSource().getPlayerOrException();String id=StringArgumentType.getString(c,"family");
            if(!StringArgumentType.getString(c,"option").equals("dismiss")||PowerPreferences.controls(actor,id).isEmpty()){
                c.getSource().sendFailure(Component.literal("Choose a supported control and value, or dismiss."));return 0;
            }
            var controllers=actor.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,actor.getBoundingBox().inflate(128),
                    e->e.ownedBy(actor)&&e.family().equals(id)&&e.isAutonomous());controllers.forEach(PowerFormationEntity::discard);
            var fields=actor.serverLevel().getEntitiesOfClass(PowerFieldEntity.class,actor.getBoundingBox().inflate(128),
                    e->e.ownedBy(actor)&&e.family().equals(id)&&e.mode().equals("primordial"));fields.forEach(PowerFieldEntity::discard);
            var armaments=actor.serverLevel().getEntitiesOfClass(PowerArmamentEntity.class,actor.getBoundingBox().inflate(128),
                    e->e.ownedBy(actor)&&e.family().equals(id)&&e.autonomous());armaments.forEach(PowerArmamentEntity::discard);
            int count=controllers.size()+fields.size()+armaments.size();
            c.getSource().sendSuccess(()->Component.literal("Dismissed "+count+" autonomous controller(s)."),false);return count;
        });
        option.then(Commands.argument("value",StringArgumentType.word()).suggests((c,b)->{
            String key=StringArgumentType.getString(c,"option");
            var values=key.equals("priority")?Arrays.stream(AutomationControls.Priority.values()).map(v->v.name().toLowerCase(Locale.ROOT))
                    :key.equals("targets")?Arrays.stream(AutomationControls.TargetPreference.values()).map(v->v.name().toLowerCase(Locale.ROOT))
                    :Set.of("offense","defense","allies","counters","bones","emergency","reposition").contains(key)?java.util.stream.Stream.of("true","false"):java.util.stream.Stream.<String>empty();
            return SharedSuggestionProvider.suggest(values,b);
        }).executes(c->edit(c,old->change(old,StringArgumentType.getString(c,"option"),StringArgumentType.getString(c,"value")))));
        family.then(option);
        return Commands.literal("automation").then(family);
    }
    private static Object value(AutomationControls c,String key){return switch(key){
        case "offense"->c.offense();case "defense"->c.defense();case "allies"->c.protectAllies();case "counters"->c.counters();case "bones"->c.bones();case "emergency"->c.emergency();case "reposition"->c.reposition();
        case "range"->c.range();case "constructs"->c.maximumConstructs();case "reserve"->c.reservePercent();case "priority"->c.priority();case "targets"->c.targets();default->"";
    };}
    private static AutomationControls change(AutomationControls old,String key,String value){return switch(key){
        case "range"->old.limits(Integer.parseInt(value),old.maximumConstructs(),old.reservePercent());
        case "constructs"->old.limits(old.range(),Integer.parseInt(value),old.reservePercent());
        case "reserve"->old.limits(old.range(),old.maximumConstructs(),Integer.parseInt(value));
        case "priority"->old.priorities(AutomationControls.Priority.valueOf(value.toUpperCase(Locale.ROOT)),old.targets());
        case "targets"->old.priorities(old.priority(),AutomationControls.TargetPreference.valueOf(value.toUpperCase(Locale.ROOT)));
        default->{if(!Set.of("true","false").contains(value))throw new IllegalArgumentException("Use true or false for this control.");yield old.toggle(key,Boolean.parseBoolean(value));}
    };}
    private static int edit(CommandContext<CommandSourceStack> context,UnaryOperator<AutomationControls> change)throws CommandSyntaxException{
        var actor=context.getSource().getPlayerOrException();String id=StringArgumentType.getString(context,"family");
        try{
            var portfolio=PowerProgression.get(actor).orElseThrow(()->new IllegalStateException("Saved power progression is unavailable."));
            if(!portfolio.owns(id))throw new IllegalArgumentException("That power is not acquired.");
            if(!PowerPreferences.features(id).contains(StringArgumentType.getString(context,"option")))throw new IllegalArgumentException("That control is not supported by this family.");
            var next=change.apply(portfolio.controlsFor(id));
            if(!PowerPreferences.configure(actor,portfolio.revision(),id,next))throw new IllegalStateException("Power records changed. Try again.");
            context.getSource().sendSuccess(()->Component.literal("Saved "+id+" controls. No techniques or progression were granted."),false);return 1;
        }catch(IllegalArgumentException|IllegalStateException invalid){context.getSource().sendFailure(Component.literal(invalid.getMessage()));return 0;}
    }
}
