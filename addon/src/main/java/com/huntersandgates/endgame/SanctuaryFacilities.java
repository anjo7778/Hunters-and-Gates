package com.huntersandgates.endgame;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.equipment.EquipmentMarketPreview;
import com.huntersandgates.equipment.GateDepositPlan;
import com.huntersandgates.equipment.NativeRefiningCommission;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Native physical sanctuary stations and bounded private practice. None of these
 * grants combat progress, creates items or starts a duplicate economy. */
public final class SanctuaryFacilities {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    public static final Supplier<AttachmentType<CompoundTag>> PRACTICE=ATTACHMENTS.register("sanctuary_practice",
        ()->AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());
    private static final String DISPLAY_OWNER="huntersgates:sanctuary_display_owner";
    private record Gallery(int plot,List<String> labels,List<Display.TextDisplay> bodies){}
    private static final Map<ServerPlayer,Gallery> GALLERIES=new WeakHashMap<>();
    private static final Map<ServerPlayer,SanctuaryPractice.Progress> COURSES=new WeakHashMap<>();
    private static final ThreadLocal<Display.TextDisplay> ADMITTING=new ThreadLocal<>();
    private SanctuaryFacilities(){}
    public static boolean admittingDisplay(Entity entity){return entity!=null&&entity==ADMITTING.get();}
    private static boolean near(ServerPlayer p,BlockPos pos,double radius){
        return p.position().distanceToSqr(Vec3.atCenterOf(pos))<=radius*radius
            &&p.serverLevel().getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null;
    }
    private static BlockPos gallery(SanctuaryLedger.Plot p,int slot){return new BlockPos(p.x()-11,64,p.z()-8+slot*2);}
    private static BlockPos laboratory(SanctuaryLedger.Plot p,int slot){return new BlockPos(p.x()+10,65,p.z()-9+slot*2);}
    private static boolean nearGallery(ServerPlayer p,SanctuaryLedger.Plot plot){
        for(int i=0;i<3;i++)if(near(p,gallery(plot,i),16)&&p.level().getBlockState(gallery(plot,i)).is(Blocks.SMOOTH_QUARTZ))return true;
        return false;
    }
    private static boolean nearLab(ServerPlayer p,SanctuaryLedger.Plot plot){
        for(int i=0;i<3;i++)if(near(p,laboratory(plot,i),4.5)&&p.level().getBlockState(laboratory(plot,i)).is(Blocks.BLUE_STAINED_GLASS))return true;
        return false;
    }
    /** The current loaded, signed owner plot and actual physical laboratory panels. */
    public static boolean atLaboratory(ServerPlayer p){
        var plot=PrivateSanctuary.facilitiesPlot(p).orElse(null);
        return plot!=null&&nearLab(p,plot);
    }
    private static List<String> labels(ServerPlayer p){
        var archive=PrivateSystemArchive.ownEntries(p);
        var objectives=PrivateSystemObjectives.own(p);
        long hidden=objectives.map(v->v.entries().stream().filter(e->e.status()==SystemObjectiveState.Status.COMPLETED
            &&e.key().kind()==SystemObjectiveState.Kind.HIDDEN).count()).orElse(-1L);
        long emergency=objectives.map(v->v.entries().stream().filter(e->e.status()==SystemObjectiveState.Status.COMPLETED
            &&e.key().kind()==SystemObjectiveState.Kind.EMERGENCY).count()).orElse(-1L);
        return List.of("Gate clear trophy\n"+archive.map(a->a.size()+" witnessed clears").orElse("Archive unavailable"),
            "Hidden encounter trophy\n"+(hidden<0?"History unavailable":hidden+" completed objectives"),
            "Emergency response trophy\n"+(emergency<0?"History unavailable":emergency+" completed objectives"));
    }
    private static void removeGallery(ServerPlayer p){
        var prior=GALLERIES.remove(p);
        if(prior!=null)prior.bodies().forEach(Entity::discard);
    }
    /** Three actual native text-display entities, never item/loot copies. Stale
     * loaded entity snapshots are denied by the sanctuary's admission hook. */
    public static boolean refreshGallery(ServerPlayer p){
        var plot=PrivateSanctuary.facilitiesPlot(p).orElse(null);
        if(plot==null||!nearGallery(p,plot)){removeGallery(p);return false;}
        var labels=labels(p);var prior=GALLERIES.get(p);
        if(prior!=null&&prior.plot()==plot.index()&&prior.labels().equals(labels)
                &&prior.bodies().stream().allMatch(b->!b.isRemoved()&&b.level()==p.level()))return true;
        removeGallery(p);
        if(GALLERIES.size()>=32||ADMITTING.get()!=null)return false;
        var bodies=new ArrayList<Display.TextDisplay>();
        try{
            for(int i=0;i<3;i++){
                var pedestal=gallery(plot,i);
                if(!near(p,pedestal,20)||!p.level().getBlockState(pedestal).is(Blocks.SMOOTH_QUARTZ))return false;
                var body=EntityType.TEXT_DISPLAY.create(p.serverLevel());if(body==null)return false;
                var text=new com.google.gson.JsonObject();text.addProperty("text",labels.get(i));
                var tag=body.saveWithoutId(new CompoundTag());
                tag.putString("text",text.toString());tag.putString("billboard","center");tag.putInt("line_width",140);
                // Native zero-sized displays disable culling and leave their
                // culling box at its initial origin. Author real world bounds;
                // half-scale text also fits the two-block pedestal spacing.
                tag.putFloat("width",2);tag.putFloat("height",1);
                tag.put("transformation",com.mojang.math.Transformation.EXTENDED_CODEC.encodeStart(
                    net.minecraft.nbt.NbtOps.INSTANCE,new com.mojang.math.Transformation(
                        null,null,new org.joml.Vector3f(.5f),null)).getOrThrow());
                body.load(tag);
                body.setPos(pedestal.getX()+.5,66.0,pedestal.getZ()+.5);
                body.getPersistentData().putUUID(DISPLAY_OWNER,p.getUUID());
                ADMITTING.set(body);
                try{if(!p.serverLevel().addFreshEntity(body)){body.discard();return false;}}
                finally{ADMITTING.remove();}
                bodies.add(body);
            }
            GALLERIES.put(p,new Gallery(plot.index(),List.copyOf(labels),List.copyOf(bodies)));return true;
        }finally{if(!GALLERIES.containsKey(p))bodies.forEach(Entity::discard);}
    }

    /** Read the exact held stack and the existing native registered smelting
     * recipe. Never call a crafting transaction, spend fuel, or award an output. */
    public static Optional<List<String>> labReport(ServerPlayer p){
        var plot=PrivateSanctuary.facilitiesPlot(p).orElse(null);
        if(plot==null||!nearLab(p,plot))return Optional.empty();
        var item=p.getMainHandItem();
        if(item.isEmpty())return Optional.of(List.of("Hold the original equipment or material in your main hand."));
        var copy=item.copy();var lines=new ArrayList<String>();
        lines.add(copy.getHoverName().getString());
        lines.addAll(EquipmentMarketPreview.details(copy));
        String id=BuiltInRegistries.ITEM.getKey(copy.getItem()).toString();
        for(var metal:GateDepositPlan.Metal.values())if(metal.rawId().equals(id)){
            var recipe=NativeRefiningCommission.recipeId(metal);
            var output=NativeRefiningCommission.preview(p.serverLevel(),recipe,copy.copyWithCount(1));
            if(output.isPresent())lines.add("Native smelting preview: "+BuiltInRegistries.ITEM.getKey(output.get().getItem())
                +" | 1 actual raw unit, fuel required at the original workshop.");
            else lines.add("The reviewed native recipe is currently unavailable.");
            break;
        }
        return Optional.of(List.copyOf(lines));
    }
    private static int showLab(ServerPlayer p){
        var report=labReport(p);if(report.isEmpty())return 0;
        p.sendSystemMessage(Component.literal("[System] Native laboratory inspection"));
        report.orElseThrow().forEach(s->p.sendSystemMessage(Component.literal(s)));
        p.sendSystemMessage(Component.literal("[Paid material research]").withStyle(s->s.withUnderlined(true)
            .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,
                "/huntersystem sanctuary facilities lab research"))));return 1;
    }
    private static OptionalLong best(ServerPlayer p){
        if(!p.hasData(PRACTICE))return OptionalLong.empty();
        var tag=p.getData(PRACTICE);
        if(!tag.contains("schema",Tag.TAG_INT)||tag.getInt("schema")!=1||!tag.hasUUID("owner")
                ||!tag.getUUID("owner").equals(p.getUUID())||!tag.contains("ticks",Tag.TAG_LONG)
                ||tag.getLong("ticks")<1||tag.getLong("ticks")>SanctuaryPractice.MAX_TICKS)return OptionalLong.empty();
        return OptionalLong.of(tag.getLong("ticks"));
    }
    private static void saveBest(ServerPlayer p,long ticks){
        if(ticks<1||ticks>SanctuaryPractice.MAX_TICKS)return;
        var previous=best(p);
        if(p.hasData(PRACTICE)&&previous.isEmpty())return; // preserve unreadable history
        if(previous.isPresent()&&previous.getAsLong()<=ticks)return;
        var tag=new CompoundTag();tag.putInt("schema",1);tag.putUUID("owner",p.getUUID());tag.putLong("ticks",ticks);
        p.setData(PRACTICE,tag);
    }
    public static boolean beginCourse(ServerPlayer p){
        var plot=PrivateSanctuary.facilitiesPlot(p).orElse(null);
        if(plot==null||COURSES.containsKey(p)||SanctuaryCombatPractice.active(p)
                ||COURSES.size()>=32||p.isPassenger()||p.getAbilities().flying)return false;
        var started=SanctuaryPractice.start(plot,p.serverLevel().getGameTime(),p.position()).orElse(null);
        if(started==null)return false;
        COURSES.put(p,started);
        p.sendSystemMessage(Component.literal("[System] Movement practice started. Follow four glowing checkpoints in order."));
        return true;
    }
    static boolean movementActive(ServerPlayer p){return COURSES.containsKey(p);}
    static void tick(ServerPlayer p,SanctuaryLedger.Plot plot){
        long now=p.serverLevel().getGameTime();
        if(Math.floorMod((long)p.tickCount+p.getId(),20)==0)refreshGallery(p);
        var progress=COURSES.get(p);if(progress==null)return;
        var next=p.isPassenger()||p.getAbilities().flying?null:SanctuaryPractice.observe(plot,progress,now,p.position()).orElse(null);
        if(next==null){
            COURSES.remove(p);p.sendSystemMessage(Component.literal("[System] Practice stopped: invalid, interrupted or expired movement."));return;
        }
        if(next.completed()){
            COURSES.remove(p);saveBest(p,next.elapsed());
            p.sendSystemMessage(Component.literal("[System] Movement course completed in "+next.elapsed()+" world ticks. No combat rewards issued."));
            return;
        }
        COURSES.put(p,next);
        if(now%5==0||next.next()!=progress.next()){
            var target=SanctuaryPractice.route(plot).get(next.next());
            p.serverLevel().sendParticles(ParticleTypes.END_ROD,target.getX()+.5,target.getY()+.15,target.getZ()+.5,6,.25,.25,.25,.01);
        }
    }
    static boolean interact(ServerPlayer p,BlockPos pos){
        var plot=PrivateSanctuary.facilitiesPlot(p).orElse(null);
        if(plot==null||!near(p,pos,4.5))return false;
        for(int i=0;i<3;i++){
            if(pos.equals(gallery(plot,i))&&p.level().getBlockState(pos).is(Blocks.SMOOTH_QUARTZ)){
                p.sendSystemMessage(Component.literal(labels(p).get(i)));return true;
            }
            if(pos.equals(laboratory(plot,i))&&p.level().getBlockState(pos).is(Blocks.BLUE_STAINED_GLASS))return showLab(p)==1;
        }
        if(pos.equals(SanctuaryPractice.route(plot).getFirst().below()))return beginCourse(p);
        return false;
    }
    static LiteralArgumentBuilder<CommandSourceStack> commands(){
        return Commands.literal("facilities").executes(c->{
            var p=c.getSource().getPlayerOrException();
            var plot=PrivateSanctuary.facilitiesPlot(p).orElse(null);if(plot==null)return 0;
            p.sendSystemMessage(Component.literal("[System] Gallery: west pedestals. Laboratory: east blue panels. Movement practice: stand at "
                +SanctuaryPractice.route(plot).getFirst().toShortString()+" and use sanctuary facilities practice."
                +" Melee target/sparring: sanctuary facilities combat."));
            var record=best(p);if(record.isPresent())p.sendSystemMessage(Component.literal("Best movement practice: "+record.getAsLong()+" world ticks."));
            return 1;
        }).then(Commands.literal("lab").executes(c->showLab(c.getSource().getPlayerOrException())).then(PrivateMaterialResearch.commands()))
          .then(Commands.literal("gallery").executes(c->refreshGallery(c.getSource().getPlayerOrException())?1:0))
          .then(Commands.literal("practice").executes(c->beginCourse(c.getSource().getPlayerOrException())?1:0))
          .then(SanctuaryCombatPractice.commands());
    }
    public static void close(ServerPlayer p){removeGallery(p);COURSES.remove(p);SanctuaryCombatPractice.close(p);PrivateMaterialResearch.close(p);}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p)close(p);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event){
        if(event.getOriginal() instanceof ServerPlayer p)close(p);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer p)close(p);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        var server=event.getServer();
        for(var p:new ArrayList<>(GALLERIES.keySet()))if(p.getServer()==server)close(p);
        COURSES.keySet().removeIf(p->p.getServer()==server);
    }
}
