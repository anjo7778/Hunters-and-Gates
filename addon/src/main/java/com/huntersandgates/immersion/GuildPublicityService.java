package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;
import net.solocraft.guild.GuildSavedData;

/** Dated public press notices, not guild-issued credentials, endorsements or recruitment contracts. */
public final class GuildPublicityService {
    public record Notice(UUID id,String name,String region,int country,GuildCrest crest,boolean regional) {}
    private GuildPublicityService() {}

    public static Notice localNotice(ServerPlayer viewer,HunterSocietySavedData data,
            SocietyServicesState services,UUID guildId) {
        if(viewer==null||viewer.getServer()==null||!viewer.getServer().isSameThread()
                ||!viewer.level().dimension().equals(Level.OVERWORLD)||data==null||services==null||guildId==null)return null;
        var server=viewer.getServer();
        var saved=CountryServer.data(server);
        if(!saved.healthy())return null;
        var countries=saved.state();
        int country=countries.countryAt(viewer.getX(),viewer.getZ());
        Integer home=countries.guildCountry(guildId);
        var guild=GuildSavedData.get(server.overworld()).getGuild(guildId);
        if(country<0||home==null||guild==null)return null;
        boolean regional=country!=home;
        if(regional&&!GuildOrganizationService.currentFundedOffice(server,data,services.commerce(),
                guildId,country,Math.max(0,data.getSimulationCycle())))return null;
        return new Notice(guild.id,GuildCrest.cleanName(guild.name,64),countries.country(country).name(),
                country,GuildCrest.of(guild.id),regional);
    }

    public static ProfessionDutyService.Result print(ServerPlayer viewer,UUID guildId) {
        if(guildId==null||!HunterPublicityService.canVisitReporter(viewer))
            return no("Visit a reporter outside combat and protected events.");
        var data=SocietyServices.nativeData(viewer.getServer());
        var services=ProfessionDutyService.existingServices(data);
        var notice=localNotice(viewer,data,services,guildId);
        if(notice==null)return no("No current local guild-directory entry or funded regional office is available.");
        var map=viewer.getMainHandItem();
        var ink=viewer.getOffhandItem();
        if(!ItemStack.matches(map,new ItemStack(Items.MAP))||ink.isEmpty()
                ||!ItemStack.matches(ink.copyWithCount(1),new ItemStack(Items.INK_SAC)))
            return no("Hold exactly one plain empty map and a plain ink sac in the off hand.");
        long cycle=Math.max(0,data.getSimulationCycle());
        var reporter=HunterPublicityService.availableReporter(viewer,data,services,notice.country(),cycle);
        if(reporter==null)return no("Meet an available local reporter with an unused work appointment today.");
        var crest=notice.crest();
        var pixels=GuildNoticeArt.render(notice.name(),notice.region(),crest,notice.regional(),cycle);
        var palette=new MapColor[]{MapColor.DEEPSLATE,field(crest),MapColor.QUARTZ,accent(crest),MapColor.COLOR_LIGHT_GRAY};
        var prepared=SpotlightPosterMaps.prepareImage(viewer.serverLevel(),pixels,palette,
                "Guild notice: "+notice.name(),List.of(
                        Component.literal(notice.region()+" | "+(notice.regional()?"Funded regional office":"Registered home region")),
                        Component.literal("Crest "+crest.code()+" | society day "+cycle),
                        Component.literal("Consult current guild services about joining."),
                        Component.literal("Historical press notice; no guaranteed opening or membership."),
                        Component.literal("Place in an item frame.")));
        if(!services.life().recordProfessionalWork(reporter.hunterId,cycle))
            return no("The reporter's printing appointment is no longer available.");
        viewer.setItemInHand(InteractionHand.MAIN_HAND,prepared.finish(viewer.serverLevel()));
        ink.shrink(1);
        viewer.getInventory().setChanged();
        data.setDirty();
        return new ProfessionDutyService.Result(true,"Printed a dated public guild notice. Materials consumed; no recruitment offer created.");
    }

    private static MapColor field(GuildCrest crest){
        return switch(crest.palette().field){
            case "BLACK" -> MapColor.COLOR_BLACK;
            case "RED" -> MapColor.COLOR_RED;
            case "BLUE" -> MapColor.COLOR_BLUE;
            case "GREEN" -> MapColor.COLOR_GREEN;
            case "PURPLE" -> MapColor.COLOR_PURPLE;
            case "GRAY" -> MapColor.COLOR_GRAY;
            case "CYAN" -> MapColor.COLOR_CYAN;
            default -> throw new IllegalArgumentException("Unsupported crest field");
        };
    }
    private static MapColor accent(GuildCrest crest){
        return switch(crest.palette().accent){
            case "LIGHT_BLUE" -> MapColor.COLOR_LIGHT_BLUE;
            case "WHITE" -> MapColor.QUARTZ;
            case "YELLOW" -> MapColor.GOLD;
            case "ORANGE" -> MapColor.COLOR_ORANGE;
            default -> throw new IllegalArgumentException("Unsupported crest accent");
        };
    }
    private static ProfessionDutyService.Result no(String message){return new ProfessionDutyService.Result(false,message);}
}
