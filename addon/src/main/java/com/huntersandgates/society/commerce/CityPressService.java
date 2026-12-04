package com.huntersandgates.society.commerce;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.city.ui.CityInstitutionService;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.CityLifeState.Good;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.immersion.*;
import com.huntersandgates.monster.MonsterTerrain;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Physical shop counter using existing city supply counts and the exact native item warehouse. */
public final class CityPressService {
    public record Offer(UUID id,String title,long price){}
    private static final int MAX_SHELF=4;
    private CityPressService(){}

    private static boolean publicShop(CityLifeState city,InfrastructurePlan.Facility site){
        var p=city.property(site.id());var b=city.business(site.id());
        return site.kind()==FacilityKind.SHOP&&p!=null&&b!=null
                &&p.owner().kind()==CityLifeState.OwnerKind.PUBLIC&&p.renter()==null
                &&b.employees().stream().map(city::civilian).anyMatch(c->c!=null&&c.health()>0
                    &&site.id().equals(c.workplace()));
    }

    public static void produce(MinecraftServer server,HunterSocietySavedData data,CommerceState commerce,
                               SocietyHunterProfile reporter,long cycle){
        if(cycle<0||cycle!=data.getSimulationCycle()||reporter==null||reporter.canonical
                ||reporter.status!=HunterLifeStatus.ACTIVE||reporter.retirementRequested||reporter.injuryDaysRemaining>0
                ||!reporter.isOperationallyIdle()||reporter.hasIndependentWorldActivity()
                ||reporter.hasActivePublicContractReservation(server.overworld().getGameTime())
                ||CommerceService.securityReserved(reporter.hunterId))return;
        var services=SocietyServices.state(server);
        if(services==null||services.commerce()!=commerce
                ||ProfessionDutyService.publicDuty(services,reporter.hunterId)!=ProfessionDutyService.Duty.PUBLIC_NEWS
                ||!services.life().canRecordProfessionalWork(reporter.hunterId,cycle))return;
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);
        var city=services.cityLife();
        if(plan==null||!city.bind(plan.fingerprint()))return;
        var journey=city.hunterJourney(reporter.hunterId);
        if(journey!=null&&!journey.terminal())return;
        var reg=services.civic().registration(reporter.hunterId);
        var countries=CountryServer.data(server);
        if(reg==null||!countries.healthy())return;
        var citizen=countries.state().citizen(reporter.hunterId);
        if(citizen==null||!citizen.active()||citizen.residence()!=reg.country())return;
        var workplace=CityInstitutionService.workplace(plan,reporter.hunterId,reg.country(),"REPORTER").orElse(null);
        if(workplace==null||workplace.cityId()!=citizen.city()||!InfrastructureServer.isReady(level,workplace.id()))return;
        var shop=plan.bySite(workplace.site()).stream().filter(s->publicShop(city,s)&&InfrastructureServer.isReady(level,s.id()))
                .sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).findFirst().orElse(null);
        if(shop==null)return;
        var features=HunterPublicityService.features(data,services.civic(),reg.country(),cycle);
        if(features.isEmpty())return;
        // A public, funded display is installed only in actual loaded generated wall space.
        if(installDisplay(level,city,shop,reporter,services,features.getFirst(),cycle)){data.setDirty();return;}
        if(commerce.pruneClaimedLots())commerce.changed();
        if(commerce.lots.size()>=MAX_LOTS||commerce.lots.values().stream().filter(l->shop.id().equals(l.pressShop)).count()>=MAX_SHELF)return;
        long marked=commerce.lots.values().stream().filter(l->l.status!=LotStatus.CLAIMED)
                .filter(l->PrintedCollectible.read(ItemStack.parseOptional(server.registryAccess(),l.stack))!=null).count();
        if(marked>=CollectorMarketPolicy.MAX_PRESS_LOTS)return;
        var edition=Math.floorMod(cycle+reporter.hunterId.hashCode(),2)==0?PublicityOrder.Edition.CARD:PublicityOrder.Edition.MAGAZINE;
        var material=edition==PublicityOrder.Edition.CARD?Good.PRESS_PAPER:Good.PRESS_BOOK;
        long cost=city.pressSupplyQuote(shop.id(),material,false,false);
        if(cost<=0||reporter.marketGold<cost+CollectorMarketPolicy.CASH_RESERVE)return;
        for(var feature:features){
            if(feature.subject().equals(reporter.hunterId))continue;
            ItemStack item=HunterPublicityService.createCommissionEdition(feature,cycle,edition);
            var print=PrintedCollectible.read(item);
            if(print==null||commerce.lots.values().stream().filter(l->shop.id().equals(l.pressShop))
                    .map(l->PrintedCollectible.read(ItemStack.parseOptional(server.registryAccess(),l.stack)))
                    .anyMatch(print::sameSubjectEdition))continue;
            var lot=new Lot(UUID.randomUUID(),Owner.hunter(reporter.hunterId),(CompoundTag)item.save(server.registryAccess()),
                    item.getHoverName().getString(),cycle);
            lot.pressShop=shop.id();lot.reserve=edition==PublicityOrder.Edition.CARD?12:20;
            // Same server thread, no callbacks between preflight and the stock/cash mutation.
            if(!services.life().recordProfessionalWork(reporter.hunterId,cycle))return;
            if(!city.commitPressSupply(shop.id(),material,false,false,cost))throw new IllegalStateException("Press supply changed during atomic work");
            reporter.marketGold-=cost;
            commerce.lots.put(lot.id,lot);commerce.changed();data.setDirty();return;
        }
    }

    private static boolean installDisplay(ServerLevel level,CityLifeState city,InfrastructurePlan.Facility shop,
            SocietyHunterProfile reporter,com.huntersandgates.society.SocietyServicesState services,
            HunterPublicityService.Feature feature,long cycle){
        // At most one designated billboard identity per facility, including hidden entity sections.
        UUID identity=UUID.nameUUIDFromBytes(("huntersgates:press-board:"+shop.id()).getBytes(StandardCharsets.UTF_8));
        long cost=city.pressSupplyQuote(shop.id(),Good.PRESS_MAP,true,true);
        if(cost<=0||level.getEntity(identity)!=null)return false;
        var wall=shop.entrance().relative(shop.facing().getOpposite(),2).relative(shop.facing().getClockWise(),4);
        var position=wall.relative(shop.facing());
        if(!shop.footprint().contains(position.getX(),position.getZ())||!MonsterTerrain.loadedArea(level,position,1)
                ||!level.getWorldBorder().isWithinBounds(position)||!CityLifeService.mayPublishView(level,identity,position)
                ||!level.players().stream().anyMatch(p->p.isAlive()&&!p.isSpectator()&&p.blockPosition().distSqr(position)<=64*64)
                ||TournamentService.protectedBlock(level,position)||!level.getBlockState(position).isAir())return false;
        var expected=ModernFacilityTemplates.block(shop,wall.getX(),wall.getY(),wall.getZ());
        if(expected==null||!expected.equals(level.getBlockState(wall))
                ||!expected.isFaceSturdy(level,wall,shop.facing()))return false;
        var frame=new ItemFrame(level,position,shop.facing());frame.setUUID(identity);
        if(!frame.survives()||TournamentService.protectedArea(level,frame.getBoundingBox())){frame.discard();return false;}
        var prepared=SpotlightPosterMaps.prepare(level,feature,cycle);
        // Native admission is first and empty; failed spawn or work cannot create a free filled frame.
        if(!level.addFreshEntity(frame)){frame.discard();return false;}
        if(!services.life().recordProfessionalWork(reporter.hunterId,cycle)){frame.discard();return false;}
        if(!city.commitPressSupply(shop.id(),Good.PRESS_MAP,true,true,cost)){
            frame.discard();throw new IllegalStateException("Display supply changed during atomic work");
        }
        frame.setItem(prepared.finish(level));
        frame.getPersistentData().putString("huntersgates:press_display",shop.id());
        return true;
    }

    /** One optional local purchase from the ordinary persisted NPC actor cursor.
     * The caller has not placed an auction bid during this actor's work unit. */
    static void buyForHunter(MinecraftServer server,HunterSocietySavedData data,CommerceState commerce,
                             SocietyHunterProfile hunter,long cycle){
        if(cycle!=data.getSimulationCycle()||hunter.canonical
                ||!CollectorMarketPolicy.interested(hunter.hunterId)||commerce.payments.size()>=MAX_PAYMENTS)return;
        var services=SocietyServices.state(server);
        var plan=InfrastructureServer.planFor(server.overworld()).orElse(null);
        var saved=CountryServer.data(server);
        if(services==null||services.commerce()!=commerce||plan==null||!saved.healthy())return;
        var city=services.cityLife();
        if(!city.bind(plan.fingerprint()))return;
        var resident=saved.state().citizen(hunter.hunterId);
        var journey=city.hunterJourney(hunter.hunterId);
        if(resident==null||!resident.active()||journey!=null&&!journey.terminal())return;
        var buyer=Owner.hunter(hunter.hunterId);
        for(var lot:commerce.lots.values()){
            if(lot.pressShop.isEmpty()||lot.status!=LotStatus.STORED||lot.owner.equals(buyer)
                    ||lot.equipped||lot.reserve<1)continue;
            var shop=plan.facility(lot.pressShop).orElse(null);
            if(shop==null||shop.countryId()!=resident.residence()||shop.cityId()!=resident.city()
                    ||!publicShop(city,shop)||!InfrastructureServer.isReady(server.overworld(),shop.id()))continue;
            var print=PrintedCollectible.read(ItemStack.parseOptional(server.registryAccess(),lot.stack));
            if(print==null||!CommerceService.eligibleCollectorBid(server,data,commerce,lot,buyer,print,lot.reserve,cycle))continue;
            var payment=new Payment(UUID.randomUUID(),lot.owner,lot.reserve,"Local print sale");
            var seller=data.getHunterProfile(lot.owner.id());
            hunter.marketGold-=lot.reserve;
            commerce.payments.put(payment.id,payment);
            lot.owner=buyer;lot.pressShop="";lot.endsCycle=cycle;lot.lastActionCycle=cycle;
            hunter.marketPurchases++;if(seller!=null)seller.marketSales++;
            commerce.changed();data.setDirty();return;
        }
    }

    private static boolean atCounter(ServerPlayer player,String shopId,CityLifeState city){
        if(player==null||player.getServer()==null||!player.getServer().isSameThread()
                ||!player.isAlive()||player.isRemoved()||player.isSpectator()
                ||!player.level().dimension().equals(Level.OVERWORLD)||TournamentService.protectedEntity(player))return false;
        var site=InfrastructureServer.facility(player.serverLevel(),shopId).orElse(null);
        return site!=null&&publicShop(city,site)&&InfrastructureServer.isReady(player.serverLevel(),shopId)
                &&player.blockPosition().distSqr(site.terminal())<=16*16;
    }
    public static List<Offer> offers(ServerPlayer player,String shop){
        var services=SocietyServices.state(player.getServer());
        if(services==null||!atCounter(player,shop,services.cityLife())||!CityLifeService.shopOpening(player.getServer(),shop).open())return List.of();
        return services.commerce().lots.values().stream().filter(l->shop.equals(l.pressShop)&&l.status==LotStatus.STORED)
                .limit(MAX_SHELF).map(l->new Offer(l.id,l.title,l.reserve)).toList();
    }
    public static CommerceService.Result buy(ServerPlayer player,String shop,UUID id){
        var services=SocietyServices.state(player.getServer());
        if(services==null||!atCounter(player,shop,services.cityLife()))return fail("Visit the actual completed, staffed public shop.");
        var opening=CityLifeService.shopOpening(player.getServer(),shop);if(!opening.open())return fail(opening.message());
        var commerce=services.commerce();var lot=commerce.lots.get(id);
        if(lot==null||!shop.equals(lot.pressShop)||lot.status!=LotStatus.STORED||lot.owner.kind()!=Kind.HUNTER
                ||lot.equipped||lot.reserve<1||commerce.payments.size()>=MAX_PAYMENTS)return fail("This original print is no longer for sale.");
        var item=ItemStack.parseOptional(player.registryAccess(),lot.stack);
        int slot=player.getInventory().getFreeSlot();
        if(PrintedCollectible.read(item)==null||slot<0)return fail("Keep one empty inventory slot; original stock must remain readable.");
        var payment=new Payment(UUID.randomUUID(),lot.owner,lot.reserve,"Physical press sale");
        if(!PlayerGuildFunds.spend(player,lot.reserve))return fail("Insufficient native gold.");
        commerce.payments.put(payment.id,payment);
        player.getInventory().setItem(slot,item);player.getInventory().setChanged();
        lot.stack=new CompoundTag();lot.status=LotStatus.CLAIMED;lot.pressShop="";
        commerce.changed();SocietyServices.changed(player.getServer());
        return new CommerceService.Result(true,"Purchased the original printed item for "+payment.amount+" gold.",id);
    }
    private static CommerceService.Result fail(String message){return new CommerceService.Result(false,message,null);}
}
