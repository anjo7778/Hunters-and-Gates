package com.huntersandgates.families.cursed_energy;

import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.solocraft.entity.HunterEntity;

public final class CursedEnergyModule implements FamilyModule {
    public static DeferredHolder<EntityType<?>, EntityType<CursedExpression>> EXPRESSIONS;
    @Override public String familyId() { return "cursed_energy"; }
    @Override public void register(Registrar registrar) {
        EXPRESSIONS=registrar.controller("expression",CursedExpression::new,.2f,.2f);
        registrar.handler("expression",new ExpressionHandler());
    }
    public static int flowCost(String mode) { return switch(mode) { case "flow","sense" -> 0; case "domain","refined" -> 2; default -> 1; }; }
    public static final class ExpressionHandler implements Handler {
        @Override public Set<String> parameters() { return Set.of("mode","node_count","range","duration_ticks","damage"); }
        @Override public Limits limits() { return new Limits(1,4,240,16); }
        @Override public Set<String> controls() { return Set.of("root"); }
        @Override public void validate(PowerCatalog.Step step) {
            String mode=step.text("mode",""); double damage=step.number("damage",-1);
            if(!Set.of("flow","sense","divergent","residue","black_flash","domain","refined").contains(mode)
                    ||step.integer("node_count",0)!=4||!Double.isFinite(damage)||damage<0||damage>6
                    ||Set.of("flow","sense","residue").contains(mode)&&damage!=0)
                throw new IllegalArgumentException("Unsupported finite cursed expression");
        }
        @Override public boolean execute(FamilyExecution execution) {
            String mode=execution.step().text("mode","");
            if(execution.level().getEntitiesOfClass(CursedExpression.class,execution.actor().getBoundingBox().inflate(32),
                    field->field.ownedBy(execution.actor())&&field.sourceAbility().equals(execution.abilityId())).size()>0)return false;
            int cost=flowCost(mode);
            var flow=cost==0?null:CursedExpression.flow(execution.actor(),cost);
            if(cost>0&&flow==null)return false;
            var expression=new CursedExpression(EXPRESSIONS.get(),execution.level());
            expression.allocation(cost,flow!=null&&flow.bindingExpression());
            if(!execution.spawn(expression))return false;
            if(flow!=null&&!flow.transfer(cost)) { expression.discard(); return false; }
            return true;
        }
        @Override public boolean npcUseful(HunterEntity hunter,PowerCatalog.Step step) {
            if(hunter==null||PowerTargets.aimed(hunter,16)==null)return false;
            String mode=step.text("mode",""); int cost=flowCost(mode);
            if(mode.equals("flow"))return CursedExpression.flow(hunter,1)==null;
            if(mode.equals("sense"))return true;
            return CursedExpression.flow(hunter,cost)!=null&&PowerTargets.aimed(hunter,4)!=null;
        }
    }
}
