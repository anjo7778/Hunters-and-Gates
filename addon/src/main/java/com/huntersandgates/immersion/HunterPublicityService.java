package com.huntersandgates.immersion;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.solocraft.entity.HunterEntity;

/** Local public spotlights and physical material-backed souvenirs. Not an achievement or economy owner. */
public final class HunterPublicityService {
    public record Feature(UUID subject,String name,String rank,PublicityRules.Counts counts,long latest) {}
    public enum Edition { MAGAZINE, CARD, POSTER }
    private static final class Tally {
        int raids,rescues,discoveries,wins;
        long latest;
        PublicityRules.Counts counts(){return new PublicityRules.Counts(raids,rescues,discoveries,wins);}
    }
    private HunterPublicityService() {}

    private static String plain(String raw) {
        String value=raw==null?"":raw.replaceAll("[\\p{Cntrl}\\p{Cf}§]","").strip();
        if(value.isBlank())return "Hunter";
        int count=value.codePointCount(0,value.length());
        return count<=40?value:value.substring(0,value.offsetByCodePoints(0,40));
    }

    /** Bounded by existing 512-headline ledger; no invented awards or private stats. */
    public static List<Feature> features(HunterSocietySavedData data,CivicState state,int country,long cycle) {
        if(data==null||state==null||country<0||cycle<0)return List.of();
        var tallies=new HashMap<UUID,Tally>();
        for(var news:state.news()){
            if(!news.verified()||news.anonymous()||news.country()!=country||!PublicityRules.recent(news.cycle(),cycle))continue;
            var p=state.registration(news.subject());
            if(p==null||p.player()||p.concealed()||p.country()!=country||p.status()!=CivicState.LicenseStatus.ACTIVE)continue;
            var nativeProfile=data.getHunterProfile(p.id());
            if(nativeProfile==null||nativeProfile.status!=HunterLifeStatus.ACTIVE||nativeProfile.retirementRequested)continue;
            // A verified draw is not a win. This wording is the exact existing
            // CivicCompetitionService result; additionally require an actual win record.
            boolean win=news.topic()==CivicState.Topic.COMPETITION
                    &&news.detail().equals("Won a voluntary challenge through recorded future raid clears.")
                    &&state.competitions().wins(p.id())>0;
            if(news.topic()!=CivicState.Topic.RAID_SUCCESS&&news.topic()!=CivicState.Topic.RESCUE
                    &&news.topic()!=CivicState.Topic.DISCOVERY&&!win)continue;
            Tally tally=tallies.computeIfAbsent(p.id(),ignored->new Tally());
            switch(news.topic()){
                case RAID_SUCCESS -> tally.raids++;
                case RESCUE -> tally.rescues++;
                case DISCOVERY -> tally.discoveries++;
                case COMPETITION -> tally.wins++;
                default -> throw new IllegalStateException("Unexpected publicity topic");
            }
            tally.latest=Math.max(tally.latest,news.cycle());
        }
        return tallies.entrySet().stream().filter(e->e.getValue().counts().notable())
                .map(e->{var p=state.registration(e.getKey());
                    return new Feature(p.id(),plain(p.name()),p.rank(),e.getValue().counts(),e.getValue().latest);})
                .sorted(Comparator.comparingInt((Feature f)->f.counts().score()).reversed()
                        .thenComparing(Comparator.comparingLong(Feature::latest).reversed())
                        .thenComparing(Feature::subject)).limit(PublicityRules.MAX_FEATURES).toList();
    }

    public static List<Feature> localFeatures(ServerPlayer viewer,HunterSocietySavedData data,CivicState state) {
        if(viewer==null||viewer.getServer()==null||!viewer.getServer().isSameThread()
                ||!viewer.level().dimension().equals(Level.OVERWORLD))return List.of();
        var country=CountryServer.data(viewer.getServer());
        if(!country.healthy())return List.of();
        return features(data,state,country.state().countryAt(viewer.getX(),viewer.getZ()),
                Math.max(0,data.getSimulationCycle()));
    }

    public static ProfessionDutyService.Result print(ServerPlayer viewer,UUID subject,Edition edition) {
        if(subject==null||edition==null||!canVisitReporter(viewer))
            return no("Visit a reporter outside combat and protected events.");
        var server=viewer.getServer();
        var data=SocietyServices.nativeData(server);
        var services=ProfessionDutyService.existingServices(data);
        if(services==null)return no("Public Hunter records are unavailable.");
        long cycle=Math.max(0,data.getSimulationCycle());
        var feature=localFeatures(viewer,data,services.civic()).stream()
                .filter(f->f.subject().equals(subject)).findFirst().orElse(null);
        if(feature==null)return no("That Hunter is not currently featured in local verified public records.");
        var material=switch(edition){
            case MAGAZINE -> Items.BOOK;
            case CARD -> Items.PAPER;
            case POSTER -> Items.MAP;
        };
        var held=viewer.getMainHandItem();
        var ink=viewer.getOffhandItem();
        if(!ItemStack.matches(held,new ItemStack(material))||ink.isEmpty()
                ||!ItemStack.matches(ink.copyWithCount(1),new ItemStack(Items.INK_SAC)))
            return no("Hold exactly one plain "+switch(edition){
                case MAGAZINE -> "book";
                case CARD -> "paper";
                case POSTER -> "empty map";
            }+" in the main hand and a plain ink sac in the off hand.");
        var countries=CountryServer.data(server);
        int country=countries.state().countryAt(viewer.getX(),viewer.getZ());
        var reporter=availableReporter(viewer,data,services,country,cycle);
        if(reporter==null)return no("Meet an available local reporter with an unused work appointment today.");
        // Prepare before changing material inputs or allocating a native map ID.
        var poster=edition==Edition.POSTER?SpotlightPosterMaps.prepare(viewer.serverLevel(),feature,cycle):null;
        ItemStack output=poster==null?create(feature,cycle,edition):null;
        if(!services.life().recordProfessionalWork(reporter.hunterId,cycle))
            return no("That reporter's printing appointment is no longer available.");
        if(poster!=null)output=poster.finish(viewer.serverLevel());
        viewer.setItemInHand(InteractionHand.MAIN_HAND,output);
        ink.shrink(1);
        viewer.getInventory().setChanged();
        data.setDirty();
        return new ProfessionDutyService.Result(true,
                "Printed "+switch(edition){
                    case MAGAZINE -> "Hunter Spotlight";
                    case CARD -> "a Hunter collector card";
                    case POSTER -> "an illustrated Hunter poster";
                }+". Materials consumed; historical souvenir only.");
    }

    public static boolean canVisitReporter(ServerPlayer viewer) {
        return viewer!=null&&viewer.getServer()!=null&&viewer.getServer().isSameThread()
                &&viewer.isAlive()&&!viewer.isRemoved()&&!viewer.isSpectator()
                &&viewer.level().dimension().equals(Level.OVERWORLD)&&viewer.getLastDamageSource()==null
                &&!viewer.getPersistentData().hasUUID("hs_active_gate")&&!TournamentService.protectedEntity(viewer);
    }

    /** Shared daily work and physical presence check for all native print editions. */
    public static SocietyHunterProfile availableReporter(ServerPlayer viewer,HunterSocietySavedData data,
            SocietyServicesState services,int country,long cycle) {
        if(!canVisitReporter(viewer)||services==null||country<0)return null;
        var server=viewer.getServer();
        // Use an actual available reporter's existing daily professional work
        // checkpoint. No extra salary, cash, progression or publisher ledger.
        return viewer.level().getEntitiesOfClass(HunterEntity.class,viewer.getBoundingBox().inflate(8),
                body->body.isAlive()&&!body.isRemoved()&&body.getLastDamageSource()==null&&!body.isOnFire()
                        &&viewer.distanceToSqr(body)<=64&&viewer.hasLineOfSight(body))
                .stream().filter(HunterPresenceManager::isSocietyCombatant)
                .map(body->HunterPresenceManager.profileFor(data,body)).filter(java.util.Objects::nonNull)
                .filter(p->ProfessionDutyService.publicDuty(services,p.hunterId)==ProfessionDutyService.Duty.PUBLIC_NEWS
                        &&services.life().canRecordProfessionalWork(p.hunterId,cycle))
                .filter(p->{var body=ProfessionDutyService.availableBody(server,data,p,country);
                    return body!=null&&body.getLastDamageSource()==null&&!body.isOnFire()
                            &&viewer.distanceToSqr(body)<=64&&viewer.hasLineOfSight(body);})
                .min(Comparator.comparing(p->p.hunterId)).orElse(null);
    }

    /** Called by the native commerce work queue after the subject is revalidated. */
    public static ItemStack createCommissionEdition(Feature feature,long cycle,PublicityOrder.Edition edition) {
        return create(feature,cycle,switch(edition){
            case MAGAZINE -> Edition.MAGAZINE;
            case CARD -> Edition.CARD;
        });
    }

    private static ItemStack create(Feature feature,long cycle,Edition edition) {
        if(edition==Edition.POSTER)throw new IllegalArgumentException("Poster requires native map storage");
        if(edition==Edition.MAGAZINE){
            var stack=new ItemStack(Items.WRITTEN_BOOK);
            var pages=List.<Filterable<Component>>of(
                    Filterable.passThrough(Component.literal("HUNTER SPOTLIGHT\n\n"+feature.name()+"\n\nRegistered rank: "+feature.rank()
                            +"\n\nPrinted on society day "+cycle)),
                    Filterable.passThrough(Component.literal("Recent verified named reports\n\nRaid clears: "+feature.counts().raids()
                            +"\nRescues: "+feature.counts().rescues()+"\nDiscoveries: "+feature.counts().discoveries()
                            +"\nChallenge wins: "+feature.counts().wins())),
                    Filterable.passThrough(Component.literal("Last featured report: day "+feature.latest()
                            +"\n\nLocal 30-day record excerpt. Not a complete career record, license or power assessment.")));
            stack.set(DataComponents.WRITTEN_BOOK_CONTENT,new WrittenBookContent(Filterable.passThrough("Hunter Spotlight"),
                    "Hunter Press",2,pages,true));
            return PrintedCollectible.mark(stack,new CollectorMarketPolicy.Print(
                    feature.subject(),CollectorMarketPolicy.Edition.MAGAZINE,cycle));
        }
        var stack=new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("Hunter card: "+feature.name()));
        stack.set(DataComponents.LORE,new ItemLore(List.of(
                Component.literal("Public rank at printing: "+feature.rank()),
                Component.literal("Recent clears: "+feature.counts().raids()+" | rescues: "+feature.counts().rescues()),
                Component.literal("Discoveries: "+feature.counts().discoveries()+" | wins: "+feature.counts().wins()),
                Component.literal("Society day "+cycle+" | historical souvenir"),
                Component.literal("No authority or power bonus"))));
        return PrintedCollectible.mark(stack,new CollectorMarketPolicy.Print(
                feature.subject(),CollectorMarketPolicy.Edition.CARD,cycle));
    }
    private static ProfessionDutyService.Result no(String message){return new ProfessionDutyService.Result(false,message);}
}
