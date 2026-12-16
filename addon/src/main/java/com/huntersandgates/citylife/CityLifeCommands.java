package com.huntersandgates.citylife;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.citylife.CityLifeState.*;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.huntersandgates.city.ui.ImportedDeskRouting;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Public facility services; mutating requests always recheck the actual player and current deed version. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class CityLifeCommands {
    private CityLifeCommands() {}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        if(!ModList.get().isLoaded("hunter_society"))return;
        var root=Commands.literal("huntercity").requires(source->source.getEntity() instanceof ServerPlayer)
                .executes(ctx->status(ctx.getSource().getPlayerOrException()));
        root.then(Commands.literal("status").executes(ctx->status(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("properties").executes(ctx->list(ctx.getSource().getPlayerOrException())));
        root.then(Commands.literal("property").then(facility().executes(ctx->describe(ctx.getSource().getPlayerOrException(),id(ctx)))));
        root.then(Commands.literal("buy").then(facility().then(Commands.argument("version",LongArgumentType.longArg(0)).executes(ctx->result(ctx.getSource(),CityLifeService.purchase(ctx.getSource().getPlayerOrException(),id(ctx),LongArgumentType.getLong(ctx,"version")))))));
        root.then(Commands.literal("sell").then(facility().then(Commands.argument("version",LongArgumentType.longArg(0)).executes(ctx->result(ctx.getSource(),CityLifeService.sell(ctx.getSource().getPlayerOrException(),id(ctx),LongArgumentType.getLong(ctx,"version")))))));
        root.then(Commands.literal("rent").then(facility().then(Commands.argument("days",IntegerArgumentType.integer(1,30)).then(Commands.argument("version",LongArgumentType.longArg(0)).executes(ctx->result(ctx.getSource(),CityLifeService.rent(ctx.getSource().getPlayerOrException(),id(ctx),IntegerArgumentType.getInteger(ctx,"days"),LongArgumentType.getLong(ctx,"version"))))))));
        var guest=Commands.argument("guest",UuidArgument.uuid()).then(Commands.argument("allow",BoolArgumentType.bool())
                .executes(ctx->result(ctx.getSource(),CityLifeService.access(ctx.getSource().getPlayerOrException(),id(ctx),
                        UuidArgument.getUuid(ctx,"guest"),BoolArgumentType.getBool(ctx,"allow")))));
        root.then(Commands.literal("guest").then(facility().then(guest)));
        root.then(Commands.literal("install").then(facility().then(Commands.argument("equipment",StringArgumentType.word()).suggests((ctx,b)->SharedSuggestionProvider.suggest(java.util.Arrays.stream(Equipment.values()).map(e->e.name().toLowerCase(Locale.ROOT)),b)).then(Commands.argument("grade",StringArgumentType.word()).suggests((ctx,b)->SharedSuggestionProvider.suggest(java.util.Arrays.stream(Grade.values()).map(Enum::name),b)).executes(ctx->{try{return result(ctx.getSource(),CityLifeService.install(ctx.getSource().getPlayerOrException(),id(ctx),equipment(ctx),grade(ctx)));}catch(IllegalArgumentException ex){ctx.getSource().sendFailure(Component.literal("Choose an advertised equipment type and grade."));return 0;}})))));
        var train=Commands.literal("train").then(Commands.literal("stop").executes(ctx->result(ctx.getSource(),TrainingService.stop(ctx.getSource().getPlayerOrException(),false,"Emergency stop requested"))))
                .then(Commands.literal("reports").executes(ctx->reports(ctx.getSource().getPlayerOrException())));
        train.then(Commands.literal("start").then(facility().then(Commands.argument("equipment",StringArgumentType.word()).suggests((ctx,b)->SharedSuggestionProvider.suggest(java.util.Arrays.stream(Equipment.values()).map(e->e.name().toLowerCase(Locale.ROOT)),b)).then(Commands.argument("grade",StringArgumentType.word()).suggests((ctx,b)->SharedSuggestionProvider.suggest(java.util.Arrays.stream(Grade.values()).map(Enum::name),b)).executes(ctx->{try{return result(ctx.getSource(),TrainingService.start(ctx.getSource().getPlayerOrException(),id(ctx),equipment(ctx),grade(ctx)));}catch(IllegalArgumentException ex){ctx.getSource().sendFailure(Component.literal("Choose an advertised training scenario and grade."));return 0;}})))));
        train.then(Commands.literal("replay").then(facility().then(Commands.argument("enemy",StringArgumentType.string())
                .suggests((ctx,b)->SharedSuggestionProvider.suggest(TrainingService.discoveredEncounters(ctx.getSource().getPlayerOrException()).stream().map(e->quote(e.id())),b))
                .then(Commands.argument("grade",StringArgumentType.word()).executes(ctx->{try{return result(ctx.getSource(),TrainingService.replay(ctx.getSource().getPlayerOrException(),id(ctx),StringArgumentType.getString(ctx,"enemy"),grade(ctx)));}
                    catch(IllegalArgumentException ex){ctx.getSource().sendFailure(Component.literal("Choose a discovered opponent and supported containment grade."));return 0;}})))));
        root.then(train);
        root.then(Commands.literal("medical").then(facility().executes(ctx->result(ctx.getSource(),CityLifeService.medicalCare(ctx.getSource().getPlayerOrException(),id(ctx))))));
        var shopCount=Commands.argument("count",IntegerArgumentType.integer(1,16)).executes(ctx->result(ctx.getSource(),CityLifeService.buyGoods(ctx.getSource().getPlayerOrException(),id(ctx),StringArgumentType.getString(ctx,"item"),IntegerArgumentType.getInteger(ctx,"count"))));
        root.then(Commands.literal("shop").then(facility().then(Commands.argument("item",StringArgumentType.word()).suggests((ctx,b)->SharedSuggestionProvider.suggest(java.util.Arrays.stream(Good.values()).map(g->g.name().toLowerCase(Locale.ROOT)),b)).then(shopCount))));
        root.then(Commands.literal("equipment").then(facility().executes(ctx->equipmentCounter(ctx.getSource().getPlayerOrException(),id(ctx)))));
        root.then(Commands.literal("equipmentselect").then(facility()
                .then(Commands.argument("token",UuidArgument.uuid())
                .then(Commands.argument("row",IntegerArgumentType.integer(0,CityEquipmentCounter.MAX_ROWS-1))
                .executes(ctx->reviewPurchase(ctx.getSource().getPlayerOrException(),id(ctx),
                        UuidArgument.getUuid(ctx,"token"),IntegerArgumentType.getInteger(ctx,"row")))))));
        root.then(Commands.literal("equipmentconfirm").then(facility()
                .then(Commands.argument("receipt",UuidArgument.uuid())
                .executes(ctx->confirmPurchase(ctx.getSource().getPlayerOrException(),id(ctx),
                        UuidArgument.getUuid(ctx,"receipt"))))));
        root.then(Commands.literal("equipmentbuy").then(Commands.argument("token",UuidArgument.uuid())
                .then(Commands.argument("row",IntegerArgumentType.integer(0,CityEquipmentCounter.MAX_ROWS-1)).executes(ctx->{
                    var result=CityEquipmentCounter.purchase(ctx.getSource().getPlayerOrException(),UuidArgument.getUuid(ctx,"token"),IntegerArgumentType.getInteger(ctx,"row"));
                    if(result.ok())ctx.getSource().sendSuccess(()->Component.literal(result.message()),false);
                    else ctx.getSource().sendFailure(Component.literal(result.message()));return result.ok()?1:0;
                }))));
        var freight=Commands.literal("freight").executes(ctx->parcels(ctx.getSource().getPlayerOrException()));
        freight.then(Commands.literal("claim").then(Commands.argument("parcel",UuidArgument.uuid()).executes(ctx->result(ctx.getSource(),CityFreightService.claim(ctx.getSource().getPlayerOrException(),UuidArgument.getUuid(ctx,"parcel"))))));
        freight.then(Commands.literal("cancel").then(Commands.argument("parcel",UuidArgument.uuid()).executes(ctx->result(ctx.getSource(),CityFreightService.cancel(ctx.getSource().getPlayerOrException(),UuidArgument.getUuid(ctx,"parcel"))))));
        var fare=Commands.argument("fare",LongArgumentType.longArg(0,1_000_000)).executes(ctx->result(ctx.getSource(),CityFreightService.send(ctx.getSource().getPlayerOrException(),id(ctx),StringArgumentType.getString(ctx,"destination"),UuidArgument.getUuid(ctx,"recipient"),LongArgumentType.getLong(ctx,"fare"))));
        freight.then(Commands.literal("send").then(facility().then(Commands.argument("destination",StringArgumentType.string()).then(Commands.argument("recipient",UuidArgument.uuid()).then(fare)))));
        root.then(freight);
        root.then(Commands.literal("density").then(Commands.argument("count",IntegerArgumentType.integer(0,64)).executes(ctx->{var player=ctx.getSource().getPlayerOrException();if(!CountryServer.canEdit(player)){ctx.getSource().sendFailure(Component.literal("Only this world's owner can set civilian density."));return 0;}var state=CityLifeService.state(player.server);if(state==null)return 0;state.density(IntegerArgumentType.getInteger(ctx,"count"));SocietyServices.changed(player.server);ctx.getSource().sendSuccess(()->Component.literal("Civilian physical density: "+state.density()),false);return 1;})));
        root.then(Commands.literal("passports").executes(ctx->passportPolicy(ctx.getSource(),null))
                .then(Commands.argument("enabled",BoolArgumentType.bool()).executes(ctx->passportPolicy(ctx.getSource(),BoolArgumentType.getBool(ctx,"enabled")))));
        event.getDispatcher().register(root);
    }
    private static int passportPolicy(CommandSourceStack source,Boolean enabled)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        var player=source.getPlayerOrException();var state=com.huntersandgates.transport.service.TransportService.state(player.server);
        if(state==null)return 0;
        if(enabled!=null){
            if(!CountryServer.canEdit(player)){source.sendFailure(Component.literal("Only the world owner may change passport policy."));return 0;}
            state.configurePassportChecks(enabled);SocietyServices.changed(player.server);
        }
        source.sendSuccess(()->Component.literal("International public passenger passport checks: "+(state.passportChecks()?"enabled":"disabled")),false);
        return 1;
    }
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack,String> facility(){return Commands.argument("facility",StringArgumentType.string()).suggests((ctx,b)->{var state=CityLifeService.state(ctx.getSource().getServer());return SharedSuggestionProvider.suggest(state==null?java.util.List.<String>of():state.properties().stream().map(p->quote(p.id())).toList(),b);});}
    private static String id(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx){return StringArgumentType.getString(ctx,"facility");}
    private static Equipment equipment(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx){return Equipment.valueOf(StringArgumentType.getString(ctx,"equipment").toUpperCase(Locale.ROOT));}
    private static Grade grade(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx){return Grade.valueOf(StringArgumentType.getString(ctx,"grade").toUpperCase(Locale.ROOT));}
    public static int describe(ServerPlayer player,String id){
        var state=CityLifeService.state(player.server);Property p=state==null?null:state.property(id);
        if(p==null){player.sendSystemMessage(Component.literal("This facility is still being commissioned."));return 0;}
        player.sendSystemMessage(Component.literal(p.address()+" · "+p.kind().toLowerCase(Locale.ROOT)+" · owner "+p.owner().kind().name().toLowerCase(Locale.ROOT)));
        long day=CityLifeService.cycle(player.server);
        if(hasReminder(p,player.getUUID(),day)||occupied(p,day))
            player.sendSystemMessage(Component.literal(propertyTerms(p,player.getUUID(),day)));
        if(!occupied(p,day)&&p.owner().kind()==OwnerKind.PUBLIC){
            if(p.listed()&&p.price()>0)player.sendSystemMessage(button("[Buy furnished · "+p.price()+" gold]","/huntercity buy "+quote(id)+" "+p.version()));
            if(rentOffered(p,day))player.sendSystemMessage(button("[Rent one day · "+p.nightlyRent()+" gold · ends next society day]","/huntercity rent "+quote(id)+" 1 "+p.version()));
        }
        if(p.mayManage(player.getUUID()))player.sendSystemMessage(Component.literal("Owner access active. Guest keycards, storage, rentals and equipment use the registered deed."));
        if(p.kind().equals("WORKSHOP"))player.sendSystemMessage(button("[Local Hunter equipment counter]","/huntercity equipment "+quote(id)));
        if(!p.equipment().isEmpty()){
            player.sendSystemMessage(Component.literal("Containment "+p.grade()+" · installed "+p.equipment()));
            for(Equipment e:p.equipment())player.sendSystemMessage(button("[Start "+e.name().toLowerCase(Locale.ROOT)+"]","/huntercity train start "+quote(id)+" "+e.name().toLowerCase(Locale.ROOT)+" "+p.grade()));
            player.sendSystemMessage(button("[Emergency stop]","/huntercity train stop"));
        }
        return 1;
    }
    private static int reviewPurchase(ServerPlayer player,String id,java.util.UUID token,int row){
        var entry=ImportedDeskRouting.select(player,id,token,row).orElse(null);
        if(entry==null){
            player.sendSystemMessage(Component.literal("Reopen the workshop counter to review a current offer."));
            return 0;
        }
        var offer=entry.offer();
        var item=offer.equipment();
        player.sendSystemMessage(Component.literal(item.item()+" ×"+item.quantity()
                +(item.maxDamage()>0?" · durability "+(item.maxDamage()-item.damage())+"/"+item.maxDamage():"")
                +" · "+offer.price()+" gold · delivery to the Market warehouse"));
        player.sendSystemMessage(button("[Confirm purchase for "+offer.price()+" gold]",
                "/huntercity equipmentconfirm "+quote(offer.facility())+" "+entry.request()));
        return 1;
    }
    private static int confirmPurchase(ServerPlayer player,String id,java.util.UUID receipt){
        var result=ImportedDeskRouting.confirm(player,id,receipt);
        player.sendSystemMessage(Component.literal(switch(result){
            case COMPLETED -> "Purchase recorded. Check the Market warehouse for delivery.";
            case REPLAY -> "This receipt was already processed.";
            case PENDING -> "Settlement is pending. Check this receipt before buying again.";
            case DECLINED -> "The workshop declined this purchase.";
            case REJECTED -> "Return to the staffed counter and review the offer.";
        }));
        return result==CounterReceipts.Result.COMPLETED?1:0;
    }
    private static int equipmentCounter(ServerPlayer player,String id){
        boolean imported=ImportedDeskRouting.reserved(player,id);
        var view=ImportedDeskRouting.browse(player,id);
        player.sendSystemMessage(Component.literal(view.message()));
        for(int i=0;i<view.rows().size();i++){
            var row=view.rows().get(i);
            player.sendSystemMessage(Component.literal(row.title()+" ×"+row.quantity()+" · "+row.item()
                    +(row.maxDamage()>0?" · durability "+(row.maxDamage()-row.damage())+"/"+row.maxDamage():"")
                    +" · "+row.totalPrice()+" gold"));
            if(view.token()!=null&&imported)player.sendSystemMessage(button("[Review full stack · "+row.totalPrice()+" gold]",
                    "/huntercity equipmentselect "+quote(id)+" "+view.token()+" "+i));
            else if(view.token()!=null)player.sendSystemMessage(button("[Buy entire original stack · "+row.totalPrice()+" gold]",
                    "/huntercity equipmentbuy "+view.token()+" "+i));
        }
        return view.open()?1:0;
    }
    private static int status(ServerPlayer player){var state=CityLifeService.state(player.server);if(state==null){player.sendSystemMessage(Component.literal("Civilian services paused: original unreadable society data is preserved."));return 0;}player.sendSystemMessage(Component.literal("City services: "+state.properties().size()+" commissioned facilities, "+state.civilians().size()+" civilians, "+state.households().size()+" households, "+state.businesses().size()+" businesses. Physical density "+state.density()+"."));player.sendSystemMessage(button("[Properties and services]","/huntercity properties"));player.sendSystemMessage(button("[Training reports]","/huntercity train reports"));return 1;}
    private static int list(ServerPlayer player){
        var state=CityLifeService.state(player.server);
        if(state==null)return 0;
        var properties=state.properties();
        UUID viewer=player.getUUID();
        long day=CityLifeService.cycle(player.server);
        // Keep personal reminders ahead of the public listing cap without sorting every deed.
        int shown=0;
        for(boolean reminders : new boolean[]{true,false}){
            for(Property p:properties){
                if(hasReminder(p,viewer,day)!=reminders)continue;
                if(!reminders&&!p.listed()&&!p.mayManage(viewer)&&!p.kind().equals("HOTEL")&&p.equipment().isEmpty())continue;
                player.sendSystemMessage(button(p.address()+" · "+propertyTerms(p,viewer,day),"/huntercity property "+quote(p.id())));
                if(++shown==30)return 1;
            }
        }
        return 1;
    }
    private static boolean occupied(Property p,long day){
        return p.renter()!=null&&day<p.rentalUntil();
    }
    private static boolean rentOffered(Property p,long day){
        return p.owner().kind()==OwnerKind.PUBLIC&&!occupied(p,day)&&p.nightlyRent()>0&&day<Long.MAX_VALUE;
    }
    private static boolean hasReminder(Property p,UUID viewer,long day){
        return viewer.equals(p.renter())&&day<=p.rentalUntil();
    }
    private static String propertyTerms(Property p,UUID viewer,long day){
        if(hasReminder(p,viewer,day)){
            // Rent is prepaid. The exclusive end day is the first possible new booking.
            long remaining=p.rentalUntil()-day;
            if(remaining==0)return "Your rental ended today (society day "+day+") · 0 days left"
                    +(rentOffered(p,day)?" · Rent "+p.nightlyRent()+" gold/day":"");
            return "Your rental · "+p.nightlyRent()+" gold/day · access ends on society day "+p.rentalUntil()
                    +" · "+remaining+(remaining==1?" day left":" days left");
        }
        if(p.mayManage(viewer))return "owned";
        if(occupied(p,day))return "occupied";
        if(rentOffered(p,day))
            return "Rent "+p.nightlyRent()+" gold/day"+(p.listed()?" · Buy "+p.price()+" gold":"");
        return p.price()+" gold";
    }
    private static int reports(ServerPlayer player){var state=CityLifeService.state(player.server);if(state==null)return 0;state.reports().stream().filter(r->r.actor().equals(player.getUUID())).sorted(java.util.Comparator.comparingLong(TrainingReport::endedTick).reversed()).limit(8).forEach(r->player.sendSystemMessage(Component.literal(r.scenario()+" "+r.grade()+" · "+r.hits()+" hits / "+Math.round(r.damage())+" actual damage / "+r.successes()+" successes · "+r.reason())));return 1;}
    private static int parcels(ServerPlayer player){var state=CityLifeService.state(player.server);if(state==null)return 0;state.parcels().stream().filter(p->p.sender().equals(player.getUUID())||p.recipient().equals(player.getUUID())).limit(24).forEach(p->{
        player.sendSystemMessage(Component.literal(p.id()+" · "+p.status()+" · "+p.origin()+" → "+p.destination()));
        if(p.recovering())player.sendSystemMessage(Component.literal("Awaiting roadside recovery"));
        else if(p.status()==ParcelStatus.READY||p.status()==ParcelStatus.RETURNED){player.sendSystemMessage(Component.literal("Collect at "+p.collectionFacility()));player.sendSystemMessage(button("[Collect parcel]","/huntercity freight claim "+p.id()));}
    });return 1;}
    private static Component button(String label,String command){return Component.literal(label).withStyle(style->style.withColor(net.minecraft.ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,command)));}
    private static String quote(String id){return "\""+id+"\"";}
    private static int result(CommandSourceStack source,Outcome outcome){if(outcome.ok())source.sendSuccess(()->Component.literal(outcome.message()),false);else source.sendFailure(Component.literal(outcome.message()));return outcome.ok()?1:0;}
}
