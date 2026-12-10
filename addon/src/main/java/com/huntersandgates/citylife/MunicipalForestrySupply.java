package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeState.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;

/** One actual observed oak generation for an immediate original municipal
 * recipe. Uses the existing bounded within-workshop stock handoff, original
 * engineer, native walking/attendance, real loot and finite native tool.
 * Natural growth and seed drops alone determine later generations. */
final class MunicipalForestrySupply {
    private record Work(Object demand,UUID worker,Position position,ItemStack tool,MunicipalOrePolicy.Work progress){}
    private static final Map<ServerLevel,Work> WORK=new WeakHashMap<>();
    private record Intent(CityLifeState state,InfrastructurePlan.Facility source,Civilian worker,BlockPos target,BlockPos feet,net.minecraft.world.entity.ai.memory.WalkTarget walk){}
    private static final Map<Villager,Intent> INTENTS=new WeakHashMap<>();
    private static void release(Villager body){
        var intent=INTENTS.remove(body);if(intent==null)return;var brain=body.getBrain();
        if(brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).orElse(null)==intent.walk){
            brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
            var path=body.getNavigation().getPath();if(path!=null&&path.getTarget().equals(intent.feet))body.getNavigation().stop();
        }
    }
    static void holdAttendance(ServerLevel level,Civilian worker,Villager body,InfrastructurePlan.Facility source,BlockPos target){
        var state=com.huntersandgates.society.SocietyServices.publishedCityState(level.getServer()).orElse(null);
        if(state==null||!body.onGround()||!CityRepairCrew.present(level,body,source,target)
                ||!MunicipalRawSupply.forestryRequested(level,state,source,worker,target)||body.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC))return;
        var feet=body.blockPosition();var walk=new net.minecraft.world.entity.ai.memory.WalkTarget(feet,.65f,0);
        INTENTS.put(body,new Intent(state,source,worker,target.immutable(),feet.immutable(),walk));keepIntent(level,body);
    }
    static void retainIntent(ServerLevel level,Civilian worker,Villager body,InfrastructurePlan.Facility source,BlockPos target,BlockPos feet){
        var state=com.huntersandgates.society.SocietyServices.publishedCityState(level.getServer()).orElse(null);
        if(state==null||!MunicipalRawSupply.forestryRequested(level,state,source,worker,target)||body.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC))return;
        var path=body.getNavigation().getPath();
        if(path==null||!path.canReach()||!path.getTarget().equals(feet)||path.getEndNode()==null||!path.getEndNode().asBlockPos().equals(feet))return;
        var walk=new net.minecraft.world.entity.ai.memory.WalkTarget(feet,.65f,0);
        INTENTS.put(body,new Intent(state,source,worker,target.immutable(),feet.immutable(),walk));keepIntent(level,body);
    }
    static void keepIntent(ServerLevel level,Villager body){
        var intent=INTENTS.get(body);if(intent==null)return;
        var state=com.huntersandgates.society.SocietyServices.publishedCityState(level.getServer()).orElse(null);
        if(state==intent.state&&state.reconstructionCommit)return;
        if(state!=intent.state||!body.isAlive()||body.isRemoved()||body.isPassenger()||level.getEntity(body.getUUID())!=body
                ||state.civilian(body.getUUID())!=intent.worker||intent.worker.trip!=null||!intent.worker.destination.isEmpty()
                ||!intent.source.id().equals(intent.worker.location)||body.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC)
                ||!MunicipalRawSupply.forestryRequested(level,state,intent.source,intent.worker,intent.target)){
            release(body);return;
        }
        var brain=body.getBrain();if(brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET).orElse(null)!=intent.walk){
            var path=body.getNavigation().getPath();
            if(path!=null&&!path.getTarget().equals(intent.feet)){
                body.getNavigation().stop();if(brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH).orElse(null)==path)brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH);
            }
            brain.setMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET,intent.walk);
        }
    }

    private MunicipalForestrySupply(){}
    static boolean needsWood(List<ItemStack> stock,String product){
        if(MunicipalRawSupply.count(stock,Items.OAK_LOG)>0)return false;
        if("minecraft:iron_pickaxe".equals(product))return MunicipalRawSupply.count(stock,Items.STICK)<2&&MunicipalRawSupply.count(stock,Items.OAK_PLANKS)<2;
        var recipe=RepairProductionPlan.Recipe.find(product).orElse(null);
        return recipe==RepairProductionPlan.Recipe.OAK_PLANKS
                ||(recipe==RepairProductionPlan.Recipe.OAK_STAIRS||recipe==RepairProductionPlan.Recipe.OAK_PLATE||recipe==RepairProductionPlan.Recipe.CRAFTING_TABLE)
                    &&MunicipalRawSupply.count(stock,Items.OAK_PLANKS)<recipe.inputCount;
    }
    private static ItemEntity entity(ServerLevel level,MunicipalForestryState f,UUID id,MunicipalForestryState.Output output){
        if(!(level.getEntity(id) instanceof ItemEntity drop)||drop.isRemoved()||!level.hasChunkAt(drop.blockPosition())
                ||!f.supplier.equals(drop.getPersistentData().getString(MunicipalForestryNative.DROP_SOURCE))
                ||drop.getPersistentData().getLong(MunicipalForestryNative.DROP_GENERATION)!=f.generation)return null;
        var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(output.item()));var actual=drop.getItem();
        return actual.getCount()==output.count()&&MunicipalRepairSupply.matches(actual,item)?drop:null;
    }
    static BlockPos target(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source){
        var f=MunicipalForestryNative.forest(state,source);if(!MunicipalForestryNative.bound(level,state,source,f))return null;
        // An accepted native identity never becomes a replacement pending lot.
        for(var receipt:f.published.entrySet()){
            var drop=entity(level,f,receipt.getKey(),receipt.getValue());
            if(drop!=null&&source.usableBounds().contains(drop.position()))return drop.blockPosition();
        }
        if(!f.pending.isEmpty())return new BlockPos(f.pending.getFirst().position().x(),f.pending.getFirst().position().y(),f.pending.getFirst().position().z());
        if(!f.published.isEmpty())return null; // Hold actual missing/stolen goods.
        if(f.phase==MunicipalForestryState.Phase.UNSEEDED){
            var stock=MunicipalRepairSupply.storage(level,state,source);
            return stock!=null&&MunicipalRawSupply.count(MunicipalRawSupply.snapshot(stock),Items.OAK_SAPLING)>0?MunicipalForestryYard.bed(source):null;
        }
        var company=state.business(source.id());var bodies=new ArrayList<Villager>();
        if(company!=null)for(var id:company.employees){
            var person=state.civilian(id);
            if(person!=null&&person.health>=16&&person.routine==Routine.WORKING&&source.id().equals(person.location)
                    &&person.trip==null&&person.destination.isEmpty()&&level.getEntity(id) instanceof Villager body&&body.isAlive())bodies.add(body);
        }
        var cells=f.standing.values().stream().filter(b->{var p=b.position();var pos=new BlockPos(p.x(),p.y(),p.z());return level.hasChunkAt(pos)&&MunicipalForestryNative.block(pos,level.getBlockState(pos)).equals(b);})
                .sorted(Comparator.comparingInt((RepairBlock b)->b.position().y()).thenComparingInt(b->b.position().x()).thenComparingInt(b->b.position().z())).toList();
        // A canopy can obscure higher logs. Prefer a real log already visible
        // from an actual existing source engineer; otherwise clear a real
        // outer leaf through the same attended native-loot transaction.
        for(var b:cells)if(b.block().equals("minecraft:oak_log")){
            var p=b.position();var pos=new BlockPos(p.x(),p.y(),p.z());
            if(bodies.stream().anyMatch(body->CityRepairCrew.present(level,body,source,pos)))return pos;
        }
        return cells.stream().sorted(Comparator.comparingInt((RepairBlock b)->b.block().equals("minecraft:oak_leaves")?0:1)
                    .thenComparingInt(b->b.position().y()).thenComparingDouble(b->{var p=b.position();return bodies.stream().mapToDouble(body->body.distanceToSqr(p.x()+.5,p.y()+.5,p.z()+.5)).min().orElse(0);}))
                .map(b->new BlockPos(b.position().x(),b.position().y(),b.position().z())).findFirst().orElse(null);
    }
    private static boolean worker(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Civilian person,Villager body,BlockPos pos){
        var company=state.business(source.id());
        return !state.reconstructionCommit&&state.civilian(person.id)==person&&body!=null&&body.isAlive()&&person.health>=16&&person.recoveryUntil<0
                &&person.job==Job.ENGINEER&&person.routine==Routine.WORKING&&person.trip==null&&person.destination.isEmpty()
                &&source.id().equals(person.location)&&source.id().equals(person.workplace)&&company!=null&&company.employees.contains(person.id)
                &&CityRepairCrew.incidentFree(state,person)&&!body.isOnFire()&&!body.isInWater()&&!body.isPassenger()
                &&CityRepairCrew.present(level,body,source,pos)&&CityRepairProcurement.carriedJob(state,person)==null;
    }
    static boolean work(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,Civilian person,Object demand,BlockPos requested){
        var f=MunicipalForestryNative.forest(state,source);var body=CityLifeService.transitBody(level,person.id);
        if(!MunicipalForestryNative.bound(level,state,source,f)||!requested.equals(target(level,state,source))||!worker(level,state,source,person,body,requested))return false;
        if(!f.pending.isEmpty())return publish(level,state,f);
        if(!f.published.isEmpty())return collect(level,state,source,f,body);
        if(f.phase==MunicipalForestryState.Phase.UNSEEDED)return plant(level,state,source,f,requested);
        var pos=MunicipalForestryNative.position(requested);var original=f.standing.get(pos);
        if(original==null||!Set.of("minecraft:oak_log","minecraft:oak_leaves").contains(original.block()))return false;
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return false;
        var stock=MunicipalRawSupply.snapshot(barrel);int slot=MunicipalRawSupply.toolSlot(stock);
        // Native oak logs legitimately yield a log with an empty hand. The
        // original sixty attended ticks also permit tool bootstrap after the
        // finite borrowed tool breaks, without granting a replacement tool.
        if(slot<0&&!body.getMainHandItem().isEmpty())return false;
        var tool=slot<0?ItemStack.EMPTY:stock.get(slot);long now=level.getGameTime();var old=WORK.get(level);
        if(old!=null&&!old.worker.equals(person.id)&&now>=old.progress.last()&&now-old.progress.last()<=MunicipalOrePolicy.MAX_GAP)return false;
        var progress=MunicipalOrePolicy.observe(old!=null&&old.demand.equals(demand)&&old.worker.equals(person.id)&&old.position.equals(pos)&&ItemStack.matches(old.tool,tool)?old.progress:null,now);
        if(old==null||old.progress.last()!=now)body.swing(InteractionHand.MAIN_HAND);
        if(!progress.complete()){WORK.put(level,new Work(demand,person.id,pos,tool.copy(),progress));return false;}
        WORK.remove(level);
        if(!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||level.getBlockEntity(requested)!=null
                ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,requested)||TrainingService.blocksAt(level,requested)
                ||!MunicipalRawSupply.unchanged(barrel,stock)||!original.equals(MunicipalForestryNative.block(requested,level.getBlockState(requested))))return false;
        var nativeBlock=level.getBlockState(requested);var drops=Block.getDrops(nativeBlock,level,requested,null,body,tool);
        var loot=new ArrayList<MunicipalForestryState.Output>();
        try{for(var drop:drops){if(!MunicipalRepairSupply.matches(drop,drop.getItem()))return false;loot.add(new MunicipalForestryState.Output(pos,BuiltInRegistries.ITEM.getKey(drop.getItem()).toString(),drop.getCount()));}}
        catch(IllegalArgumentException invalid){return false;}
        boolean leaf=original.block().equals("minecraft:oak_leaves");
        if(f.pending.size()+f.published.size()+loot.size()>MunicipalForestryState.MAX_CELLS
                ||!leaf&&(loot.size()!=1||!loot.getFirst().equals(new MunicipalForestryState.Output(pos,"minecraft:oak_log",1)))
                ||leaf&&(loot.size()>3||loot.stream().anyMatch(o->o.item().equals("minecraft:oak_log")||o.count()>(o.item().equals("minecraft:stick")?2:1))||loot.stream().map(MunicipalForestryState.Output::item).distinct().count()!=loot.size()))return false;
        var after=new ArrayList<>(stock);
        if(slot>=0){var worn=tool.copy();worn.hurtAndBreak(1,level,null,item->{});after.set(slot,worn.isEmpty()?ItemStack.EMPTY:worn);}
        state.reconstructionCommit=true;
        try{
            if(!MunicipalForestryNative.change(level,f,requested,nativeBlock,Blocks.AIR.defaultBlockState())||!level.getBlockState(requested).isAir())return false;
            if(!(leaf?f.decayed(pos,original,true,loot):f.harvested(pos,original,true,loot))){
                f.phase=MunicipalForestryState.Phase.UNCERTAIN;return false;
            }
            // Reservation exists before the original native stock callback.
            MunicipalRawSupply.commit(barrel,stock,after);return true;
        }finally{state.reconstructionCommit=false;MunicipalForestryNative.changed(level,state);}
    }
    private static boolean publish(ServerLevel level,CityLifeState state,MunicipalForestryState f){
        var output=f.pending.getFirst();var p=output.position();var pos=new BlockPos(p.x(),p.y(),p.z());
        if(!level.hasChunkAt(pos)||!level.getWorldBorder().isWithinBounds(pos))return false;
        var nativeItem=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(output.item())),output.count());
        var drop=new ItemEntity(level,p.x()+.5,p.y()+.5,p.z()+.5,nativeItem);drop.setUnlimitedLifetime();drop.setDefaultPickUpDelay();
        drop.getPersistentData().putString(MunicipalForestryNative.DROP_SOURCE,f.supplier);drop.getPersistentData().putLong(MunicipalForestryNative.DROP_GENERATION,f.generation);
        state.reconstructionCommit=true;var reserved=f.reservePublication(drop.getUUID());boolean added=false;
        try{if(!output.equals(reserved))throw new IllegalStateException("Original tree output reservation changed");added=level.addFreshEntity(drop);return added;}
        finally{
            if(!added&&!drop.isAddedToLevel())f.rejectedPublication(drop.getUUID(),output,true);
            state.reconstructionCommit=false;MunicipalForestryNative.changed(level,state);
        }
    }
    private static boolean collect(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,MunicipalForestryState f,Villager body){
        var barrel=MunicipalRepairSupply.storage(level,state,source);if(barrel==null)return false;
        for(var receipt:new ArrayList<>(f.published.entrySet())){
            var drop=entity(level,f,receipt.getKey(),receipt.getValue());
            if(drop==null||!source.usableBounds().contains(drop.position())||!CityRepairCrew.present(level,body,source,drop.blockPosition()))continue;
            var before=MunicipalRawSupply.snapshot(barrel);var after=new ArrayList<>(before);var actual=drop.getItem();var exact=actual.copy();
            if(!MunicipalRawSupply.insert(after,exact)||!MunicipalRawSupply.unchanged(barrel,before))return false;
            state.reconstructionCommit=true;boolean accepted=false;
            try{
                // The real world item leaves custody before the real stock
                // gains it. A missing published identity is never reminted.
                drop.setItem(ItemStack.EMPTY);MunicipalRawSupply.commit(barrel,before,after);
                accepted=true;f.collected(receipt.getKey(),receipt.getValue(),true);drop.discard();return true;
            }finally{
                if(!accepted)f.phase=MunicipalForestryState.Phase.UNCERTAIN;
                state.reconstructionCommit=false;MunicipalForestryNative.changed(level,state);
            }
        }
        return false;
    }
    private static boolean plant(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility source,MunicipalForestryState f,BlockPos bed){
        var barrel=MunicipalRepairSupply.storage(level,state,source);
        if(barrel==null||!bed.equals(MunicipalForestryYard.bed(source))||!level.getBlockState(bed).isAir()||!level.getBlockState(bed.below()).is(Blocks.DIRT)
                ||!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||TrainingService.blocksAt(level,bed)
                ||com.huntersandgates.tournament.TournamentService.protectedBlock(level,bed))return false;
        var cells=MunicipalForestryYard.observedCells(source);
        // A surviving log or a later player's tree cannot become the next
        // generation. Native stairs/platforms are allowed but never harvested.
        for(var p:cells)if(!level.hasChunkAt(p)||level.getBlockState(p).is(Blocks.OAK_LOG)||level.getBlockState(p).is(Blocks.OAK_LEAVES))return false;
        var before=MunicipalRawSupply.snapshot(barrel);var after=new ArrayList<>(before);boolean seed=false;
        for(int i=0;i<after.size();i++)if(MunicipalRepairSupply.matches(after.get(i),Items.OAK_SAPLING)){
            var stack=after.get(i);after.set(i,stack.getCount()==1?ItemStack.EMPTY:stack.copyWithCount(stack.getCount()-1));seed=true;break;
        }
        if(!seed||!MunicipalRawSupply.unchanged(barrel,before))return false;
        state.reconstructionCommit=true;
        try{
            MunicipalRawSupply.commit(barrel,before,after);var sapling=Blocks.OAK_SAPLING.defaultBlockState();
            if(!MunicipalForestryNative.change(level,f,bed,level.getBlockState(bed),sapling)||!sapling.equals(level.getBlockState(bed))||!f.planted(true)){
                f.phase=MunicipalForestryState.Phase.UNCERTAIN;return false;
            }
            return true;
        }finally{state.reconstructionCommit=false;MunicipalForestryNative.changed(level,state);}
    }
    static void stopped(ServerLevel level){WORK.remove(level);INTENTS.keySet().removeIf(body->body.level()==level);}
}
