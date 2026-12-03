package com.huntersandgates.test.client;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.currency.WorldCredits;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Test-only funding and held-item fixture; all purchases/registration use real client widgets. */
public final class NativeSocietyServicesClientProbe {
    private static WorldMoneyClientWitness money;
    private static final Map<String, Object> evidence = new LinkedHashMap<>();
    private static UUID auction, contract, academyTeacher, academyPupil, archiveReport;
    private static String academyRecord,academyName;
    private static long academyPupilGold,academyPupilTraining;
    public static String academyRecord(){return academyRecord;}
    public static String academyName(){return academyName;}
    public static String archiveRecord(){return archiveReport.toString();}
    public static final String ACADEMY_TEACHER="Academy UI Instructor";
    public static final String ACADEMY_PUPIL="Academy UI Student";
    public static final String ARCHIVE_TEXT="Test-only published report; no raid result asserted.";
    private static ItemStack original, comparisonOriginal;
    private static UUID comparisonAuction;
    public static final long COMPARISON_RESERVE=999_999_999L;
    public static UUID comparisonAuctionId(){return comparisonAuction;}
    private static long wallet, policyRevision;
    private static boolean originalCareers, savedCareers;
    private NativeSocietyServicesClientProbe() {}
    public static UUID auctionId() { return auction; }
    public static UUID contractId() { return contract; }
    public static Map<String, Object> evidence() { return Map.copyOf(evidence); }

    public static void prepare(ServerPlayer player) {
        money = new WorldMoneyClientWitness(player, evidence);
        var services = SocietyServices.state(player.server);
        require(services != null, "Native society services must be readable before the UI test");
        originalCareers = services.life().autonomousCareers();
        require(WorldCredits.add(player, 10_000), "Explicit test funding must reach the public Credits account"); wallet = money.balance(player);
        original = new ItemStack(Items.DIAMOND_SWORD); original.setDamageValue(87);
        original.enchant(player.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS),2);
        original.set(DataComponents.CUSTOM_NAME, Component.literal("Society escrow verification"));
        CompoundTag serial = new CompoundTag(); serial.putString("fixture_serial", "one-service-original");
        original.set(DataComponents.CUSTOM_DATA, CustomData.of(serial));
        player.setItemInHand(InteractionHand.MAIN_HAND, original.copy());
        evidence.put("fixture", "Test-only 10000 Credits funding and one marked damaged sword; all actions use authenticated UI packets.");
        evidence.put("wallet_before", wallet); evidence.put("world_credits_before", wallet);
    }
    public static void prepareAcademy(ServerPlayer player){
        var server=player.getServer();var services=SocietyServices.state(server);
        var data=SocietyServices.nativeData(server);
        var saved=CountryServer.data(server);
        require(saved.healthy()&&CountryServer.canEdit(player),"Academy client fixture requires the actual integrated world owner");
        var countries=saved.state();
        var country=countries.countries().stream().filter(c->{
            var panel=LifeService.academyPanel(player,c.id(),c.name());return panel==null||panel.instructors().size()<32;
        }).findFirst().orElseThrow();
        int id=country.id();var capital=country.cities().getFirst();
        long cycle=Math.max(0,data.getSimulationCycle());
        for(boolean instructor:new boolean[]{true,false}){
            var profile=new SocietyHunterProfile(UUID.randomUUID(),null,instructor?ACADEMY_TEACHER:ACADEMY_PUPIL,"E","Fighter");
            profile.level=instructor?90:70;profile.potential=50;profile.awakeningPower=100;profile.powerCeiling=500;
            profile.discipline=0;profile.marketGold=0;profile.combatFatigue=0;profile.markIndependent();
            HunterProgressionRules.recalculatePower(profile);data.putHunterProfile(profile);
            var citizen=countries.enroll(profile.hunterId,false,profile.country,capital.x(),capital.z(),true,null,cycle);
            require(citizen.residence()==id,"Native academy fixture registered in a different country");
            services.life().enroll(profile.hunterId,instructor?LifeState.Career.INSTRUCTOR:LifeState.Career.HUNTER,
                    LifeState.Specialty.FRONTLINE,"Learn",false,25,true,cycle,profile.trainingSessions,profile.raids);
            services.life().observe(profile.hunterId,cycle,profile.trainingSessions,profile.raids,true,false,id,
                    LifeState.Routine.AVAILABLE);
            services.civic().observe(profile.hunterId,false,profile.name,id,"E",CivicState.LicenseStatus.ACTIVE,cycle);
            if(instructor){
                academyTeacher=profile.hunterId;services.life().registerInstructor(academyTeacher);
            }else{
                academyPupil=profile.hunterId;academyPupilGold=profile.marketGold;academyPupilTraining=profile.trainingSessions;
            }
        }
        academyRecord=Integer.toString(id);
        academyName=services.life().academies().stream().filter(a->a.country()==id).findFirst().orElseThrow().name();
        saved.setDirty();SocietyServices.changed(server);
        var academy=LifeService.academyPanel(player,id,country.name());
        require(academy!=null&&academy.canAssign()&&academy.instructors().stream().anyMatch(i->i.assignmentTarget().equals(academyTeacher.toString())),
                "Actual local instructor appears in owner academy");
    }
    public static void academyAssigned(ServerPlayer player){
        var services=SocietyServices.state(player.server);
        var pupil=SocietyServices.nativeData(player.server).getHunterProfile(academyPupil);
        require(academyTeacher.equals(services.life().person(academyPupil).mentor())
                &&pupil.marketGold==academyPupilGold&&pupil.trainingSessions==academyPupilTraining,
                "Authenticated academy form must assign actual mentor without spending tuition or granting a training session");
        evidence.put("academy_assignment_packet",true);
    }
    public static void prepareArchive(ServerPlayer player){
        var services=SocietyServices.state(player.server);var registration=services.civic().registration(academyTeacher);
        archiveReport=UUID.randomUUID();
        long cycle=Math.max(0,SocietyServices.nativeData(player.server).getSimulationCycle());
        require(registration!=null&&services.civic().publish(archiveReport,CivicState.Topic.RAID_FAILURE,academyTeacher,
                registration.country(),cycle,ARCHIVE_TEXT,false),"Test-only archive fixture records one unverified publication");
        SocietyServices.changed(player.server);
    }
    public static void registered(ServerPlayer player) {
        var own = SocietyServices.state(player.server).civic().registration(player.getUUID());
        require(own != null && own.player() && own.status() == CivicState.LicenseStatus.ACTIVE,
                "The real registration request did not activate the awakened player's license");
        evidence.put("registration_packet", true);
    }
    public static void auctionOpened(ServerPlayer player) {
        var state = SocietyServices.state(player.server).commerce();
        var lots = state.lots().stream().filter(l -> l.owner.equals(CommerceState.Owner.player(player.getUUID()))
                && l.status == CommerceState.LotStatus.AUCTION && l.title.contains("Society escrow verification")).toList();
        require(lots.size() == 1 && player.getMainHandItem().isEmpty() && money.balance(player) == wallet,
                "The native auction packet must escrow the original item once without charging the seller");
        var lot = lots.getFirst(); auction = lot.id;
        require(ItemStack.matches(original, ItemStack.parseOptional(player.registryAccess(), lot.stack)),
                "Escrow must retain exact damage, custom name and item components");
        evidence.put("auction_uuid", auction.toString()); evidence.put("auction_packet", true);
    }
    /** Prepare a second distinct, genuinely sellable test item, not a synthetic market row. */
    public static void prepareComparisonItem(ServerPlayer player){
        auctionOpened(player);
        require(comparisonOriginal==null&&comparisonAuction==null,"Comparison fixture must be prepared only once");
        comparisonOriginal=new ItemStack(Items.DIAMOND_SWORD);comparisonOriginal.setDamageValue(31);
        comparisonOriginal.set(DataComponents.CUSTOM_NAME,Component.literal("Society escrow comparison"));
        CompoundTag serial=new CompoundTag();serial.putString("fixture_serial","two-service-comparison");
        comparisonOriginal.set(DataComponents.CUSTOM_DATA,CustomData.of(serial));
        player.setItemInHand(InteractionHand.MAIN_HAND,comparisonOriginal.copy());
    }
    /** Both lots must originate from real authenticated client auction requests. */
    public static void comparisonEscrowed(ServerPlayer player){
        auctionOpened(player);
        var state=SocietyServices.state(player.server).commerce();
        var matches=state.lots().stream().filter(l->l.owner.equals(CommerceState.Owner.player(player.getUUID()))
                &&l.status==CommerceState.LotStatus.AUCTION&&l.title.contains("Society escrow comparison")).toList();
        require(matches.size()==1,"Second exact native auction must exist");
        var lot=matches.getFirst();comparisonAuction=lot.id;
        var first=state.lot(auction);
        require(!comparisonAuction.equals(auction)&&lot.reserve==COMPARISON_RESERVE&&lot.bidder==null
                        &&first!=null&&first.reserve==1_000_000_000L&&first.bidder==null
                        &&ItemStack.matches(comparisonOriginal,ItemStack.parseOptional(player.registryAccess(),lot.stack)),
                "Comparison must use two distinct exact native lots, not simulated items or prices");
        evidence.put("comparison_auction_uuid",comparisonAuction.toString());
        evidence.put("comparison_escrow_verified",true);
    }
    public static void comparisonReadOnly(ServerPlayer player){
        UUID before=comparisonAuction;
        comparisonEscrowed(player);
        require(before!=null&&before.equals(comparisonAuction),"Inspection changed the second native auction identity");
        evidence.put("comparison_read_only",true);
    }
    public static void comparisonReturned(ServerPlayer player){
        var state=SocietyServices.state(player.server).commerce();
        var second=state.lot(comparisonAuction);var first=state.lot(auction);
        long copies=player.getInventory().items.stream().filter(s->ItemStack.matches(s,comparisonOriginal)).count();
        require(second!=null&&second.status==CommerceState.LotStatus.CLAIMED&&second.stack.isEmpty()&&copies==1
                        &&first!=null&&first.status==CommerceState.LotStatus.AUCTION&&first.bidder==null
                        &&ItemStack.matches(original,ItemStack.parseOptional(player.registryAccess(),first.stack))
                        &&money.balance(player)==wallet,
                "Collecting the comparison item must conserve both original stacks and Credits");
        evidence.put("comparison_returned_count",copies);
    }
    public static void quoteReviewed(ServerPlayer player) {
        require(money.balance(player) == wallet, "Reviewing an insurance quote charged the public Credits account");
        evidence.put("quote_before_payment", true);
    }
    public static void insurancePaid(ServerPlayer player) {
        var state = SocietyServices.state(player.server).commerce();
        var matches = state.contracts().stream().filter(c -> c.customer.equals(CommerceState.Owner.player(player.getUUID()))
                && c.kind == CommerceState.ContractKind.INSURANCE && c.status == CommerceState.ContractStatus.ACTIVE).toList();
        require(matches.size() == 1 && money.balance(player) == wallet - 350,
                "Accepting the displayed quote must pay exactly 350 Credits for one policy");
        contract = matches.getFirst().id; evidence.put("contract_uuid", contract.toString());
        evidence.put("premium", 350); evidence.put("wallet_after", money.balance(player));
        evidence.put("service_packet", true);
        evidence.put("contract_ends",matches.getFirst().endsCycle);
        evidence.put("contract_retainer",matches.getFirst().escrow);
    }
    public static void contractReadOnly(ServerPlayer player){
        var nativeRecord=SocietyServices.state(player.server).commerce().contracts().stream()
                .filter(c->c.id.equals(contract)).findFirst().orElseThrow();
        require(nativeRecord.customer.equals(CommerceState.Owner.player(player.getUUID()))
                &&nativeRecord.kind==CommerceState.ContractKind.INSURANCE
                &&nativeRecord.status==CommerceState.ContractStatus.ACTIVE
                &&nativeRecord.endsCycle==((Number)evidence.get("contract_ends")).longValue()
                &&nativeRecord.escrow==((Number)evidence.get("contract_retainer")).longValue()
                &&money.balance(player)==wallet-350,
                "Reading the contract and dismissing its action must conserve native terms and wallet");
        evidence.put("contract_read_only",true);
    }
    public static void careersChanged(ServerPlayer player) {
        var state = SocietyServices.state(player.server);
        require(state.life().autonomousCareers() != originalCareers, "The owner policy packet did not apply the displayed career choice");
        savedCareers = state.life().autonomousCareers(); policyRevision = state.policyRevision();
        evidence.put("owner_packet", true);
    }
    public static void concurrentPolicyChange(ServerPlayer player) {
        var state = SocietyServices.state(player.server); state.advancePolicyRevision(); SocietyServices.changed(player.server);
    }
    public static void staleRejected(ServerPlayer player) {
        var state = SocietyServices.state(player.server);
        require(state.life().autonomousCareers() == savedCareers && state.policyRevision() == policyRevision + 1,
                "A stale UI choice overwrote newer society policy");
        evidence.put("stale_rejected", true);
    }
    public static void beforeSave(ServerPlayer player) {
        require(auction != null && contract != null, "Service fixture has not completed its UI actions");
        policyRevision = SocietyServices.state(player.server).policyRevision();
        evidence.put("saved_policy_revision", policyRevision);
        SocietyServices.changed(player.server);
    }
    public static void afterReconnect(ServerPlayer player) {
        money.afterRejoin(player);
        var state = SocietyServices.state(player.server);
        require(state != null && state.policyRevision() == policyRevision && state.life().autonomousCareers() == savedCareers,
                "Society settings did not survive actual world closure and rejoin");
        var lot = state.commerce().lot(auction);
        require(lot != null && lot.status == CommerceState.LotStatus.AUCTION && lot.bidder == null
                && lot.owner.equals(CommerceState.Owner.player(player.getUUID()))
                && ItemStack.matches(original, ItemStack.parseOptional(player.registryAccess(), lot.stack)),
                "Real world save/rejoin lost or duplicated the escrowed item");
        require(state.commerce().contracts().stream().anyMatch(c -> c.id.equals(contract))
                && money.balance(player) == wallet - 350, "Contract and paid native balance did not survive rejoin");
        registered(player);
        evidence.put("save_rejoin_verified", true); evidence.put("reconnected_policy_revision", state.policyRevision());
    }
    public static void auctionReturned(ServerPlayer player) {
        var lot = SocietyServices.state(player.server).commerce().lot(auction);
        long copies = player.getInventory().items.stream().filter(s -> ItemStack.matches(s, original)).count();
        require(lot != null && lot.status == CommerceState.LotStatus.CLAIMED && lot.stack.isEmpty() && copies == 1,
                "Cancel and claim after reconnect must return exactly one original item and consume its warehouse entitlement");
        evidence.put("claim_after_rejoin", true); evidence.put("returned_item_count", copies);
    }
    private static void require(boolean value, String reason) { if (!value) throw new IllegalStateException(reason); }
}
