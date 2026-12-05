package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.*;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Transfers one real native vehicle item into the existing registration
 * ledger. Market purchase/freight, crafting and item ownership stay native. */
public final class NativeVehicleAcquisition {
    public record FleetQuote(String model,String original,long price){}
    private NativeVehicleAcquisition() {}
    public static String model(ItemStack original) {
        if (original == null || original.isEmpty() || original.getCount() != 1
                || net.neoforged.fml.ModList.get() == null || !RoadVehicleBackends.mtsAvailable()) return null;
        String model = MtsVehicleItems.modelId(original);
        return RoadVehicleCatalog.nativeEntry(model) == null ? null : model;
    }
    public static String snapshot(ServerPlayer player, ItemStack original) {
        if (model(original) == null) return "";
        String encoded = original.save(player.registryAccess()).toString();
        return encoded.length() > 65_536 ? "" : encoded;
    }
    public static boolean mayRegister(ServerPlayer player, String dealership, String garage) {
        var state = TransportService.state(player.server);
        var city = CityLifeService.state(player.server);
        var level = player.serverLevel();
        var dealer = InfrastructureServer.facility(level, dealership).orElse(null);
        var storage = InfrastructureServer.facility(level, garage).orElse(null);
        var property = city == null || dealer == null ? null : city.property(dealer.id());
        return player.server.getPlayerList().getPlayer(player.getUUID()) == player
                && player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.isPassenger()
                && level == player.server.overworld() && state != null && state.vehicles().size() < TransportState.MAX_VEHICLES
                && dealer != null && dealer.kind() == FacilityKind.DEALERSHIP && storage != null
                && dealer.site().equals(storage.site()) && property != null
                && property.owner().kind() == CityLifeState.OwnerKind.PUBLIC
                && property.mayEnter(player.getUUID(), CityLifeService.cycle(player.server))
                && InfrastructureServer.isReady(level, dealership) && InfrastructureServer.isReady(level, garage)
                && CityLifeService.canUseGarage(player, garage)
                && level.hasChunkAt(dealer.entrance()) && player.distanceToSqr(Vec3.atCenterOf(dealer.entrance())) <= 24 * 24;
    }
    /** Public bus procurement consumes an original at the real terminal. It
     * never moves a stored vehicle from an unrelated garage or creates stock. */
    public static FleetQuote fleetQuote(ServerPlayer player,String terminal){
        var level=player.serverLevel();var state=TransportService.state(player.server);var city=CityLifeService.state(player.server);
        var site=InfrastructureServer.facility(level,terminal).orElse(null);
        var property=city==null||site==null?null:city.property(site.id());
        if(player.server.getPlayerList().getPlayer(player.getUUID())!=player||!player.isAlive()||player.isRemoved()
                ||player.isSpectator()||player.isPassenger()||level!=player.server.overworld()||state==null
                ||state.vehicles().size()>=TransportState.MAX_VEHICLES||site==null
                ||site.kind()!=FacilityKind.BUS_STOP&&site.kind()!=FacilityKind.BUS_TERMINAL
                ||property==null||property.owner().kind()!=CityLifeState.OwnerKind.PUBLIC
                ||!property.mayEnter(player.getUUID(),CityLifeService.cycle(player.server))
                ||!InfrastructureServer.isReady(level,terminal)||!level.hasChunkAt(site.entrance())
                ||player.distanceToSqr(Vec3.atCenterOf(site.entrance()))>24*24)return null;
        var entry=RoadVehicleCatalog.nativeEntry(model(player.getOffhandItem()));
        if(entry==null||!entry.roles().contains(RegionalVehicleSelector.Role.BUS))return null;
        var publicOwner=new Actor(ActorKind.PUBLIC,new UUID(0,site.countryId()+1));
        if(state.vehicles().stream().filter(v->v.owner().equals(publicOwner)&&v.garage().equals(terminal)
                &&RoadVehicleCatalog.bus(v.model())).count()>=2)return null;
        long price=entry.price()*60/100;
        if(TransportService.balance(player.server,publicOwner)<price
                ||TransportService.balance(player.server,new Actor(ActorKind.PLAYER,player.getUUID()))>TransportState.MAX_MONEY-price)return null;
        String original=snapshot(player,player.getOffhandItem());if(original.isEmpty())return null;
        try{
            UUID preview=UUID.nameUUIDFromBytes(("fleet-preview:"+player.getUUID()+":"+terminal).getBytes(StandardCharsets.UTF_8));
            String saved=stage(player,site,player.getOffhandItem(),preview,preview);
            var candidate=new Vehicle(preview,publicOwner,entry.model(),terminal,VehicleStatus.STORED,preview,null,null,-1,
                    entry.price(),true,Set.of(),0,100,saved);
            if(RegionalRoadVehicles.select(player.server,site.countryId(),player.getUUID(),RegionalVehicleSelector.Role.BUS,
                    1,0,0,java.util.List.of(candidate))==null)return null;
        }catch(RuntimeException invalid){return null;}
        return new FleetQuote(entry.model(),original,price);
    }
    public static TransportService.TripResult supplyFleet(ServerPlayer player,String terminal,FleetQuote expected){
        CountryServer.requireThread(player.server);
        if(expected==null||!expected.equals(fleetQuote(player,terminal)))return fail("The original bus, public budget or terminal policy changed; no item or money transferred.");
        var state=TransportService.state(player.server);var site=InfrastructureServer.facility(player.serverLevel(),terminal).orElseThrow();
        var entry=RoadVehicleCatalog.nativeEntry(expected.model());var original=player.getOffhandItem();
        UUID id=UUID.randomUUID(),bodyId=UUID.nameUUIDFromBytes(("vehicle:"+id).getBytes(StandardCharsets.UTF_8));
        String saved;
        try{saved=stage(player,site,original,id,bodyId);}catch(RuntimeException invalid){return fail("The original bus cannot be staged; its item and public funds are unchanged.");}
        var publicOwner=new Actor(ActorKind.PUBLIC,new UUID(0,site.countryId()+1));
        var registration=new Vehicle(id,publicOwner,entry.model(),terminal,VehicleStatus.STORED,bodyId,null,null,-1,
                entry.price(),true,Set.of(),0,100,saved);
        if(state.vehicle(id)!=null||state.vehicles().stream().anyMatch(v->v.entityId().equals(bodyId))
                ||!expected.original().equals(snapshot(player,original)))return fail("Original vehicle custody changed; no transfer.");
        if(!VehicleOwnershipService.transferMoney(player.server,publicOwner,new Actor(ActorKind.PLAYER,player.getUUID()),expected.price()))
            return fail("The finite public account cannot fund this original bus.");
        state.registerVehicle(registration);original.shrink(1);player.getInventory().setChanged();SocietyServices.changed(player.server);
        return new TransportService.TripResult(true,"Sold the original bus for "+expected.price()+" gold. This terminal can now assign that same vehicle to a qualified native route.",id);
    }
    /** Phone confirmation is bound to the exact item components, not only its
     * model. The phone stays in the main hand; the original is in the off hand. */
    public static TransportService.TripResult register(ServerPlayer player, String dealership, String garage,
                                                       String expectedItem) {
        CountryServer.requireThread(player.server);
        if (!mayRegister(player, dealership, garage) || expectedItem == null || expectedItem.isEmpty()
                || !expectedItem.equals(snapshot(player, player.getOffhandItem())))
            return fail("The original vehicle item or dealership access changed. Hold one original vehicle in your off hand and review again.");
        ItemStack source = player.getOffhandItem();
        String model = model(source);
        var entry = RoadVehicleCatalog.nativeEntry(model);
        if (entry == null || !MtsVehicleItems.exactRuntime(model)) return fail("The original vehicle requires its exact supported native content and parts packs.");
        var state = TransportService.state(player.server);
        var storage = InfrastructureServer.facility(player.serverLevel(), garage).orElseThrow();
        UUID id = UUID.randomUUID();
        UUID bodyId = UUID.nameUUIDFromBytes(("vehicle:" + id).getBytes(StandardCharsets.UTF_8));
        if (state.vehicle(id) != null || player.serverLevel().getEntity(bodyId) != null)
            return fail("Registration identity is unavailable; the original item is unchanged.");
        String saved;
        try {
            var originalNativeId = MtsVehicleItems.originalNativeId(source);
            if (originalNativeId != null && state.vehicles().stream().anyMatch(v -> v.nativeData().contains(originalNativeId.toString())))
                return fail("This packed native identity already belongs to a registered original.");
            saved=stage(player,storage,source,id,bodyId);
        } catch (RuntimeException invalid) {
            return fail("The original native vehicle could not be staged; its item, parts and fuel are unchanged.");
        }
        // No native world object or asynchronous callback is published here.
        // The existing save owns exactly one registration before the one item
        // leaves inventory; a failed preflight has made neither change.
        if (!expectedItem.equals(snapshot(player, source))) return fail("The original item changed; no registration was created.");
        state.registerVehicle(new Vehicle(id, new Actor(ActorKind.PLAYER, player.getUUID()), model, garage,
                VehicleStatus.STORED, bodyId, null, null, -1, entry.price(), true, Set.of(), 0, 100, saved));
        source.shrink(1);
        player.getInventory().setChanged();
        SocietyServices.changed(player.server);
        return new TransportService.TripResult(true, "Registered your original " + entry.name()
                + ". Its native parts and fuel are held in your garage; collect the same vehicle there.", id);
    }
    private static String stage(ServerPlayer player,InfrastructurePlan.Facility storage,ItemStack source,UUID id,UUID bodyId){
        Entity staged=null;
        try{
            var nativeId=MtsVehicleItems.originalNativeId(source);
            if(nativeId!=null&&TransportService.state(player.server).vehicles().stream().anyMatch(v->v.nativeData().contains(nativeId.toString())))
                throw new IllegalArgumentException("Original native identity already registered");
            staged=NativeConstruction.stage(player,storage,source,bodyId);
            staged.getPersistentData().putUUID(AutomobilityAdapter.VEHICLE_TAG,id);
            var captured=RoadVehicleBackends.INSTANCE.capture(staged);
            if(!model(source).equals(captured.getCompound("NeoForgeData").getString(RoadVehicleBackends.MODEL_TAG)))
                throw new IllegalArgumentException("Original model changed during staging");
            String saved=captured.toString();if(saved.length()>131_072)throw new IllegalArgumentException("Original exceeds existing escrow capacity");
            return saved;
        }finally{if(staged!=null)RoadVehicleBackends.INSTANCE.discard(staged);}
    }
    /** Keep optional native subtypes out of the common class's verification.
     * This constructor is reached only after original-item runtime admission. */
    private static final class NativeConstruction {
        private static Entity stage(ServerPlayer player,InfrastructurePlan.Facility storage,ItemStack source,UUID bodyId){
            return MtsVehicleItems.stageOriginal(player.serverLevel(),bodyId,source.copy(),
                    Vec3.atBottomCenterOf(storage.entrance()),storage.facing().toYRot(),false);
        }
    }
    private static TransportService.TripResult fail(String text) { return new TransportService.TripResult(false, text, null); }
}
