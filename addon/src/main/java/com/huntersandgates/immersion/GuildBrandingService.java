package com.huntersandgates.immersion;

import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildSavedData;

/** Cosmetic-only guild branding. No new guild, roster, authority, wallet or equipment owner. */
public final class GuildBrandingService {
    public record MemberMark(String name, int color) {}
    public record Result(boolean ok,String message) {}
    private GuildBrandingService() {}

    public static MemberMark publicMemberMark(MinecraftServer server,SocietyHunterProfile p) {
        if(server==null||!server.isSameThread()||p==null||p.hunterId==null||p.slrGuildId==null
                ||p.status==HunterLifeStatus.DEAD||p.status==HunterLifeStatus.RETIRED||p.retirementRequested) return null;
        var data=HunterSocietySavedData.get(server.overworld());
        if(data.getHunterProfile(p.hunterId)!=p||!((Object)data instanceof SocietyServicesCarrier carrier)
                ||carrier.hg$getQuarantinedServices()!=null||carrier.hg$getServices()==null)return null;
        var publicRecord=carrier.hg$getServices().civic().registration(p.hunterId);
        if(publicRecord==null||publicRecord.player()||publicRecord.concealed()
                ||publicRecord.status()!=CivicState.LicenseStatus.ACTIVE)return null;
        var guild=GuildSavedData.get(server.overworld()).getGuild(p.slrGuildId);
        if(guild==null||guild.getHunter(p.hunterId)==null)return null;
        var crest=GuildCrest.of(guild.id);
        return new MemberMark(GuildCrest.cleanName(guild.name,24),crest.palette().displayRgb);
    }

    public static boolean isMember(ServerPlayer player,UUID guildId) {
        if(player==null||player.getServer()==null||!player.getServer().isSameThread()||guildId==null)return false;
        var guild=GuildSavedData.get(player.getServer().overworld()).getGuildForPlayer(player.getUUID());
        return guild!=null&&guildId.equals(guild.id);
    }

    public static Item bannerMaterial(GuildCrest crest) {
        return switch(crest.palette().field) {
            case "BLACK" -> Items.BLACK_BANNER;
            case "RED" -> Items.RED_BANNER;
            case "BLUE" -> Items.BLUE_BANNER;
            case "GREEN" -> Items.GREEN_BANNER;
            case "PURPLE" -> Items.PURPLE_BANNER;
            case "GRAY" -> Items.GRAY_BANNER;
            case "CYAN" -> Items.CYAN_BANNER;
            default -> throw new IllegalArgumentException("Unsupported crest field");
        };
    }
    public static Item dyeMaterial(GuildCrest crest) {
        return switch(crest.palette().accent) {
            case "LIGHT_BLUE" -> Items.LIGHT_BLUE_DYE;
            case "WHITE" -> Items.WHITE_DYE;
            case "YELLOW" -> Items.YELLOW_DYE;
            case "ORANGE" -> Items.ORANGE_DYE;
            default -> throw new IllegalArgumentException("Unsupported crest accent");
        };
    }

    /**
     * Decorate the actual held banner. Two real dye items pay for the two layers.
     * No survival item minting, block writes or access rights. Native item model
     * and placement preserve normal vanilla banner behavior.
     */
    public static Result decorate(ServerPlayer player,UUID guildId) {
        if(player==null||player.getServer()==null||!player.getServer().isSameThread()
                ||!player.isAlive()||player.isRemoved()||player.isSpectator()
                ||!player.level().dimension().equals(Level.OVERWORLD)
                ||player.getPersistentData().hasUUID("hs_active_gate")
                ||TournamentService.protectedEntity(player))return no("Decorate a banner outside raids and protected events.");
        if(!isMember(player,guildId))return no("Only a current member of this guild can use its branding service.");
        var guild=GuildSavedData.get(player.getServer().overworld()).getGuild(guildId);
        if(guild==null)return no("The guild no longer exists.");
        var crest=GuildCrest.of(guild.id);
        ItemStack banner=player.getMainHandItem(),dye=player.getOffhandItem();
        if(!banner.is(bannerMaterial(crest))||banner.getCount()!=1
                ||!banner.getOrDefault(DataComponents.BANNER_PATTERNS,BannerPatternLayers.EMPTY).layers().isEmpty()
                ||!dye.is(dyeMaterial(crest))||dye.getCount()<2)
            return no("Hold exactly one blank "+crest.palette().field.toLowerCase(java.util.Locale.ROOT).replace('_',' ')
                    +" banner in your main hand and at least two matching dyes in your off hand: "+crest.materials()+".");
        var patterns=player.serverLevel().registryAccess().registryOrThrow(Registries.BANNER_PATTERN);
        var motif=switch(crest.motif()) {
            case DIAMOND -> BannerPatterns.RHOMBUS_MIDDLE;
            case CIRCLE -> BannerPatterns.CIRCLE_MIDDLE;
            case CROSS -> BannerPatterns.STRAIGHT_CROSS;
            case CHEVRON -> BannerPatterns.TRIANGLE_BOTTOM;
            case VERTICAL -> BannerPatterns.STRIPE_CENTER;
            case HORIZONTAL -> BannerPatterns.STRIPE_MIDDLE;
        };
        var accent=DyeColor.valueOf(crest.palette().accent);
        // Build and validate before spending material.
        var layers=new BannerPatternLayers.Builder()
                .add(patterns.getHolderOrThrow(motif),accent)
                .add(patterns.getHolderOrThrow(BannerPatterns.BORDER),accent).build();
        ItemStack decorated=banner.copy();
        decorated.set(DataComponents.BANNER_PATTERNS,layers);
        decorated.set(DataComponents.CUSTOM_NAME,Component.literal(GuildCrest.cleanName(guild.name,64)+" Guild Banner"));
        player.setItemInHand(InteractionHand.MAIN_HAND,decorated);
        dye.shrink(2);
        player.getInventory().setChanged();
        return new Result(true,"Guild banner decorated. One banner retained; two dyes consumed. Decorative only.");
    }
    private static Result no(String message){return new Result(false,message);}
}
