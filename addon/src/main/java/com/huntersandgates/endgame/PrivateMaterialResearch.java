package com.huntersandgates.endgame;

import com.huntersandgates.equipment.GateDepositPlan;
import com.huntersandgates.equipment.MaterialAssay;
import com.huntersandgates.equipment.NativeRefiningCommission;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** The owned laboratory delegates paid material work to existing native specialist escrow. */
public final class PrivateMaterialResearch {
    private static final String COMMAND="/huntersystem sanctuary facilities lab research";
    private record Offer(UUID token,UUID specialist,ResourceLocation recipe,long fee,int days,long expires,
                         int selected,List<ItemStack> inventory){}
    private static final Map<ServerPlayer,Offer> OFFERS=new WeakHashMap<>();
    private PrivateMaterialResearch(){}
    private static boolean available(ServerPlayer player){
        return PrivateSystemArchive.eligible(player)&&ModList.get().isLoaded("hunter_society");
    }
    private static boolean atLab(ServerPlayer player){return available(player)&&SanctuaryFacilities.atLaboratory(player);}
    private static void pruneOffers(ServerPlayer current){
        long now=current.server.overworld().getGameTime();
        OFFERS.entrySet().removeIf(e->{
            var player=e.getKey();
            return player==null||player.server==current.server&&(player.isRemoved()||!player.isAlive()
                ||current.server.getPlayerList().getPlayer(player.getUUID())!=player||now>e.getValue().expires());
        });
    }
    private static boolean pending(CommerceState.Order order){
        return order.assay!=null&&(order.status==CommerceState.OrderStatus.WORKING||order.status==CommerceState.OrderStatus.READY);
    }
    /** Server-only eligibility for the same paid specialist service. Physical command access is checked separately. */
    public static boolean canCommission(ServerPlayer player,CommerceState state,ResourceLocation recipe){
        if(!available(player)||state==null||recipe==null||!NativeRefiningCommission.approved(recipe))return false;
        var services=SocietyServices.state(player.server);
        if(services==null||services.commerce()!=state)return false;
        var ledger=SystemArchiveLedger.get(player.server);if(!ledger.healthy())return false;
        var reservations=state.orders().stream().filter(PrivateMaterialResearch::pending)
            .filter(o->ledger.research(o.player,o.assay.recipe()).filter(d->d.order().equals(o.id)).isEmpty()).toList();
        if(reservations.stream().anyMatch(o->o.player.equals(player.getUUID())&&o.assay.recipe().equals(recipe.toString())))return false;
        int own=(int)reservations.stream().filter(o->o.player.equals(player.getUUID())).count();
        return ledger.canResearch(player.getUUID(),recipe.toString(),reservations.size(),own);
    }
    /** Called only before the original completed output is released by CommerceService.claimOrder. */
    public static boolean archiveCompleted(ServerPlayer player,CommerceState state,CommerceState.Order order){
        if(!available(player)||state==null||order==null||order.assay==null||state.order(order.id)!=order
                ||!order.player.equals(player.getUUID())||order.status!=CommerceState.OrderStatus.READY
                ||!order.assay.validEscrow(order.status.name(),order.completedWork,order.requiredWork,
                    order.lastWorkCycle,order.inputs.size(),order.outputs.size())
                ||!Set.of("BLACKSMITH","ENGINEER").contains(order.profession)||order.publicity!=null)return false;
        var services=SocietyServices.state(player.server);
        if(services==null||services.commerce()!=state)return false;
        var output=ItemStack.parseOptional(player.registryAccess(),order.outputs.getFirst());
        // Final work already validated the then-current native recipe. This exact
        // completed output remains owed even if a later datapack removes that recipe.
        if(output.isEmpty()||output.getCount()!=1
                ||!BuiltInRegistries.ITEM.getKey(output.getItem()).toString().equals(order.assay.output()))return false;
        var ledger=SystemArchiveLedger.get(player.server);if(!ledger.healthy())return false;
        var discovery=new MaterialAssay.Discovery(order.id,order.specialist,order.assay,order.fee,
            order.completedWork,order.lastWorkCycle,player.server.overworld().getGameTime());
        var existing=ledger.research(player.getUUID(),order.assay.recipe()).orElse(null);
        if(existing!=null){if(!existing.sameWork(discovery))return false;}
        else if(!ledger.appendResearch(player.getUUID(),discovery))return false;
        return ledger.checkpoint(player.server);
    }
    public static int showArchive(ServerPlayer player){
        var result=PrivateSystemArchive.ownResearch(player);
        if(result.isEmpty())return say(player,"Private material research archive unavailable.",false);
        var entries=result.orElseThrow();
        say(player,"[System] Material research: "+entries.size()+"/"+MaterialAssay.MAX_RECIPES+" paid native assays.",true);
        for(var discovery:entries){
            var assay=discovery.assay();
            say(player,assay.input()+" + 1 coal → "+assay.output()+" | Native recipe "+assay.recipe()
                +" | Paid "+discovery.fee()+" gold for "+discovery.completedWork()+" completed work days"
                +" | Specialist "+discovery.specialist()+" | Order "+discovery.order(),true);
        }
        return 1;
    }
    private static Optional<ResourceLocation> heldRecipe(ServerPlayer player){
        var held=player.getMainHandItem();if(held.isEmpty())return Optional.empty();
        var id=BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        return Arrays.stream(GateDepositPlan.Metal.values()).filter(m->m.rawId().equals(id))
            .map(NativeRefiningCommission::recipeId).findFirst();
    }
    private static int showLab(ServerPlayer player){
        if(!atLab(player))return say(player,"Use your own sanctuary laboratory with the native System and specialist services available.",false);
        showArchive(player);
        var services=SocietyServices.state(player.server);
        if(services==null)return say(player,"The original specialist records are unavailable; saved work remains preserved.",false);
        say(player,"Hold one original raw metal sample. A paid assay uses one sample, one coal and the quoted gold labor fee. Work follows ordinary society days.",true);
        var data=SocietyServices.nativeData(player.server);
        CommerceService.snapshot(player,data,services.commerce()).specialists().stream().filter(CommerceService.SpecialistView::canRepair)
            .filter(s->{var record=services.civic().registration(s.id());return record==null||!record.concealed();})
            .limit(8).forEach(s->action(player,"Request assay quote: "+s.name(),"quote "+s.id()));
        for(var order:services.commerce().orders())if(order.assay!=null&&order.player.equals(player.getUUID())&&order.status!=CommerceState.OrderStatus.CLAIMED){
            say(player,order.description+" | "+order.status+" | Work "+order.completedWork+"/"+order.requiredWork,true);
            if(order.status==CommerceState.OrderStatus.WORKING)action(player,"Cancel and return original inputs","cancel "+order.id);
            else action(player,"Collect original output or returned materials","claim "+order.id);
        }
        action(player,"Collect unused labor refunds","proceeds");
        return 1;
    }
    private static int quote(ServerPlayer player,UUID specialist){
        if(!atLab(player))return say(player,"Return to your own physical laboratory before requesting a quote.",false);
        var services=SocietyServices.state(player.server);var recipe=heldRecipe(player).orElse(null);
        if(services==null||recipe==null)return say(player,"Hold an original reviewed raw metal sample.",false);
        var record=services.civic().registration(specialist);
        if(record!=null&&record.concealed())return say(player,"That specialist is not publicly available.",false);
        var quote=CommerceService.quoteAssay(player,SocietyServices.nativeData(player.server),services.commerce(),specialist,recipe);
        if(!quote.available())return say(player,quote.message(),false);
        pruneOffers(player);
        if(OFFERS.size()>=32&&!OFFERS.containsKey(player))return say(player,"The laboratory quote queue is busy; retry shortly.",false);
        var offer=new Offer(UUID.randomUUID(),specialist,recipe,quote.fee(),quote.days(),player.server.overworld().getGameTime()+1200,
            player.getInventory().selected,player.getInventory().items.stream().map(ItemStack::copy).toList());
        OFFERS.put(player,offer);
        say(player,"Assay quote: "+quote.fee()+" gold, one held raw unit, one coal, "+quote.days()+" completed work days. "+quote.message(),true);
        action(player,"Accept this paid material assay","accept "+offer.token());return 1;
    }
    private static int accept(ServerPlayer player,UUID token){
        if(!atLab(player))return say(player,"Return to your own physical laboratory to accept its quote.",false);
        var offer=OFFERS.remove(player);var services=SocietyServices.state(player.server);
        if(offer==null||!offer.token().equals(token)||services==null||player.server.overworld().getGameTime()>offer.expires()
                ||player.getInventory().selected!=offer.selected()||offer.inventory().size()!=player.getInventory().items.size())
            return say(player,"The assay quote expired or changed. Request a current quote.",false);
        for(int i=0;i<offer.inventory().size();i++)if(!ItemStack.matches(offer.inventory().get(i),player.getInventory().getItem(i)))
            return say(player,"Your original sample or inventory changed. Request a new quote.",false);
        var data=SocietyServices.nativeData(player.server);
        var current=CommerceService.quoteAssay(player,data,services.commerce(),offer.specialist(),offer.recipe());
        if(!current.available()||current.fee()!=offer.fee()||current.days()!=offer.days())
            return say(player,"The specialist, research reservation or price changed. Request a current quote.",false);
        var result=CommerceService.commissionAssay(player,data,services.commerce(),offer.specialist(),offer.recipe());
        return say(player,result.message(),result.ok());
    }
    private static int collect(ServerPlayer player,UUID id,boolean cancel){
        if(!atLab(player))return say(player,"Return to your own laboratory, or use the existing specialist service to recover original escrow.",false);
        var services=SocietyServices.state(player.server);if(services==null)return 0;
        var order=services.commerce().order(id);
        if(order==null||order.assay==null||!order.player.equals(player.getUUID()))return say(player,"That assay does not belong to you.",false);
        var data=SocietyServices.nativeData(player.server);
        var result=cancel?CommerceService.cancelOrder(player,data,services.commerce(),id)
            :CommerceService.claimOrder(player,data,services.commerce(),id);
        return say(player,result.message(),result.ok());
    }
    private static int proceeds(ServerPlayer player){
        if(!atLab(player))return 0;var services=SocietyServices.state(player.server);if(services==null)return 0;
        var result=CommerceService.claimProceeds(player,SocietyServices.nativeData(player.server),services.commerce());
        return say(player,result.message(),result.ok());
    }
    private static int say(ServerPlayer player,String text,boolean success){player.sendSystemMessage(Component.literal(text));return success?1:0;}
    private static void action(ServerPlayer player,String label,String suffix){
        player.sendSystemMessage(Component.literal("["+label+"]").withStyle(s->s.withUnderlined(true)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,COMMAND+" "+suffix))));
    }
    static LiteralArgumentBuilder<CommandSourceStack> commands(){
        return Commands.literal("research").executes(c->showLab(c.getSource().getPlayerOrException()))
            .then(Commands.literal("quote").then(Commands.argument("specialist",UuidArgument.uuid())
                .executes(c->quote(c.getSource().getPlayerOrException(),UuidArgument.getUuid(c,"specialist")))))
            .then(Commands.literal("accept").then(Commands.argument("offer",UuidArgument.uuid())
                .executes(c->accept(c.getSource().getPlayerOrException(),UuidArgument.getUuid(c,"offer")))))
            .then(Commands.literal("claim").then(Commands.argument("order",UuidArgument.uuid())
                .executes(c->collect(c.getSource().getPlayerOrException(),UuidArgument.getUuid(c,"order"),false))))
            .then(Commands.literal("cancel").then(Commands.argument("order",UuidArgument.uuid())
                .executes(c->collect(c.getSource().getPlayerOrException(),UuidArgument.getUuid(c,"order"),true))))
            .then(Commands.literal("proceeds").executes(c->proceeds(c.getSource().getPlayerOrException())));
    }
    static void close(ServerPlayer player){OFFERS.remove(player);}
}
