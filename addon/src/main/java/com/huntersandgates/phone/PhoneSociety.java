package com.huntersandgates.phone;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.commerce.CommerceState;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildSavedData;

/** The authoritative service records, not invented conversations, produce owner-specific notices. */
public final class PhoneSociety {
    private PhoneSociety() {}
    public static PhoneNetwork.Open open(ServerPlayer viewer) {
        var services = SocietyServices.state(viewer.server);
        var profile = PhoneProfiles.read(viewer);
        if (services == null) return new PhoneNetwork.Open(PhoneFeed.unavailable(),
                PhoneInbox.unavailable(profile.map(PhoneInbox.State::alerts).orElse(false))).withBank(PhoneCredits.snapshot(viewer));
        var snapshot = CivicService.snapshot(viewer, services.civic());
        var feed = PhoneFeed.project(snapshot.news().stream().map(n -> new PhoneFeed.Source(
                n.id(), n.topic().name().replace('_', ' '), n.name(), n.detail(),
                n.country(), n.cycle(), n.anonymous(), n.verified())).toList());
        // Recent live surveys are an ephemeral projection, not invented civic news
        // or a persisted discovery/entry right. Only a known jurisdiction can
        // enter the existing bounded country-indexed phone report format.
        var countries=com.huntersandgates.country.CountryServer.data(viewer.server);
        if(countries.healthy()){
            var reports=new ArrayList<PhoneFeed.Report>();
            long day=Math.max(0,SocietyServices.nativeData(viewer.server).getSimulationCycle());
            for(var survey:com.huntersandgates.society.commerce.NpcArtifactScout.publicReports(viewer.server)){
                int country=countries.state().countryAt(survey.x(),survey.z());
                if(country<0||country>31)continue;
                reports.add(new PhoneFeed.Report("Public Gate survey · "+survey.rank(),
                    "Overworld X "+survey.x()+" Y "+survey.y()+" Z "+survey.z()
                        +" · revalidated at refresh. Reopen to update; no entry permission.",country,day,true));
            }
            if(!reports.isEmpty()){
                reports.addAll(feed.reports());
                feed=new PhoneFeed.Snapshot(true,reports.stream().limit(PhoneFeed.MAX_REPORTS).toList());
            }
        }
        var publicView = PhonePublicService.snapshot(viewer, services);
        var bank = PhoneBankService.open(viewer, services);
        var market = PhoneMarketService.open(viewer, services);
        if (profile.isEmpty()) return new PhoneNetwork.Open(feed, PhoneInbox.unavailable(false), publicView, bank, market);
        var before = profile.get();
        var update = observe(viewer, before, services);
        PhoneProfiles.apply(viewer, before, update);
        return new PhoneNetwork.Open(feed, view(viewer, services, update.state()), publicView, bank, market);
    }
    static int poll(ServerPlayer viewer, PhoneInbox.State before) {
        var services=SocietyServices.state(viewer.server);
        return services==null?0:PhoneProfiles.apply(viewer,before,observe(viewer,before,services));
    }
    private static PhoneInbox.Update observe(ServerPlayer viewer, PhoneInbox.State before, SocietyServicesState services) {
        UUID id = viewer.getUUID();
        var sources = new ArrayList<PhoneInbox.Source>();
        for (var order : services.commerce().orders()) {
            if (!id.equals(order.player)) continue;
            sources.add(new PhoneInbox.Source(order.player, new PhoneInbox.Notice(order.id, order.specialist,
                    PhoneInbox.Kind.COMMISSION, PhoneInbox.Status.valueOf(order.status.name()),
                    order.lastWorkCycle, PhoneInbox.clean(order.description, PhoneInbox.MAX_TEXT))));
        }
        for (var contract : services.commerce().contracts()) {
            if (!contract.customer.equals(CommerceState.Owner.player(id))) continue;
            sources.add(new PhoneInbox.Source(id, new PhoneInbox.Notice(contract.id, contract.specialist,
                    PhoneInbox.Kind.valueOf(contract.kind.name()), PhoneInbox.Status.valueOf(contract.status.name()),
                    contract.lastWorkCycle, contract.kind.name().replace('_', ' ') + " contract")));
        }
        addAssociation(viewer, services, sources);
        addRecruitment(viewer, services, sources);
        return PhoneInbox.observe(id, before, sources);
    }
    private static void addAssociation(ServerPlayer viewer, SocietyServicesState services, List<PhoneInbox.Source> sources) {
        UUID id = viewer.getUUID();
        var registration = services.civic().registration(id);
        if (registration != null && registration.player()) {
            var current = PhoneCivicSources.license(id, registration.id(), registration.rank(), registration.status().name(),
                    registration.country(), registration.evaluatedCycle());
            if (current != null) sources.add(current);
        }
        for (var news : services.civic().news()) {
            var notice = PhoneCivicSources.civic(id, news.subject(), news.id(), news.topic().name(),
                    news.detail(), news.cycle(), news.verified());
            if (notice != null) sources.add(notice);
        }
    }

    private static void addRecruitment(ServerPlayer viewer, SocietyServicesState services, List<PhoneInbox.Source> sources) {
        UUID id = viewer.getUUID();
        var data = SocietyServices.nativeData(viewer.server);
        var account = data.getPlayerProfile(id);
        if (account == null || account.guildId == null) return;
        var guild = GuildSavedData.get(viewer.server.overworld()).getGuild(account.guildId);
        if (guild == null || !id.equals(guild.ownerUUID)) return;
        var organization = services.commerce().organizations().organization(guild.id);
        if (organization == null) return;
        for (var branch : organization.branches()) {
            if (branch.offerId() == null) continue;
            var offer = data.getHunterRecruitmentOffer(branch.offerId());
            if (offer == null || !guild.id.equals(offer.guildId)) continue;
            var notice = PhoneCivicSources.recruitment(id, guild.ownerUUID, offer.id, guild.name, branch.country,
                    offer.updatedCycle, offer.status.name(), offer.isOpen());
            if (notice != null) sources.add(notice);
        }
    }

    private static String disclosedName(SocietyServicesState services, UUID subject) {
        var registration = subject == null ? null : services.civic().registration(subject);
        return registration != null && !registration.concealed() && !registration.player()
                && !registration.status().name().equals("UNREGISTERED")
                ? PhoneInbox.clean(registration.name(), PhoneInbox.MAX_NAME) : "";
    }

    private static PhoneInbox.View view(ServerPlayer viewer, SocietyServicesState services, PhoneInbox.State state) {
        var candidates = new ArrayList<PhoneContacts.Known>();
        var messages = new ArrayList<PhoneInbox.Message>();
        // This bounded roster scan occurs only on phone use, not during alert polling.
        for (var person : services.life().people()) {
            long cycle = person.lastConversationWith(viewer.getUUID());
            if (cycle < 0) continue;
            String name = disclosedName(services, person.id());
            if (!name.isBlank()) candidates.add(new PhoneContacts.Known(person.id(), cycle, name, "In-person conversation"));
        }
        for (var n : state.history()) {
            String name = disclosedName(services, n.specialist());
            if (!name.isBlank()) candidates.add(new PhoneContacts.Known(n.specialist(), n.cycle(), name, n.kind().name()));
            if (messages.size() < PhoneInbox.MAX_VISIBLE) {
                String sender = switch (n.kind()) {
                    case ASSOCIATION -> "Hunter Association";
                    case RECRUITMENT -> "Guild recruitment office";
                    default -> name.isBlank() ? "Hunter service" : name + " (service)";
                };
                messages.add(new PhoneInbox.Message(PhoneInbox.clean(sender, PhoneInbox.MAX_NAME),
                        n.title(), n.status().name(), n.cycle()));
            }
        }
        return new PhoneInbox.View(true, state.alerts(), PhoneContacts.project(candidates), messages);
    }
}
