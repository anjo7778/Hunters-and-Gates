package com.huntersandgates.phone;

import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.commerce.CommerceState;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** The authoritative service records, not invented conversations, produce owner-specific notices. */
final class PhoneSociety {
    private PhoneSociety() {}
    static PhoneNetwork.Open open(ServerPlayer viewer) {
        var services = SocietyServices.state(viewer.server);
        var profile = PhoneProfiles.read(viewer);
        if (services == null) return new PhoneNetwork.Open(PhoneFeed.unavailable(),
                PhoneInbox.unavailable(profile.map(PhoneInbox.State::alerts).orElse(false)));
        var snapshot = CivicService.snapshot(viewer, services.civic());
        var feed = PhoneFeed.project(snapshot.news().stream().map(n -> new PhoneFeed.Source(
                n.id(), n.topic().name().replace('_', ' '), n.name(), n.detail(),
                n.country(), n.cycle(), n.anonymous(), n.verified())).toList());
        if (profile.isEmpty()) return new PhoneNetwork.Open(feed, PhoneInbox.unavailable(false));
        var before = profile.get();
        var update = observe(viewer, before, services);
        PhoneProfiles.apply(viewer, before, update);
        return new PhoneNetwork.Open(feed, view(services, update.state()));
    }
    static void poll(ServerPlayer viewer, PhoneInbox.State before) {
        var services = SocietyServices.state(viewer.server);
        if (services != null) PhoneProfiles.apply(viewer, before, observe(viewer, before, services));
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
        return PhoneInbox.observe(id, before, sources);
    }
    private static PhoneInbox.View view(SocietyServicesState services, PhoneInbox.State state) {
        var contacts = new ArrayList<PhoneInbox.Contact>();
        var messages = new ArrayList<PhoneInbox.Message>();
        var seen = new HashSet<UUID>();
        for (var n : state.history()) {
            var registration = n.specialist() == null ? null : services.civic().registration(n.specialist());
            String name = registration != null && !registration.concealed()
                    && !registration.player() && !registration.status().name().equals("UNREGISTERED")
                    ? PhoneInbox.clean(registration.name(), PhoneInbox.MAX_NAME) : "";
            if (!name.isBlank() && contacts.size() < PhoneInbox.MAX_CONTACTS && seen.add(n.specialist()))
                contacts.add(new PhoneInbox.Contact(name, n.kind().name()));
            if (messages.size() < PhoneInbox.MAX_VISIBLE) {
                String sender = name.isBlank() ? "Hunter service" : name + " (service)";
                messages.add(new PhoneInbox.Message(PhoneInbox.clean(sender, PhoneInbox.MAX_NAME),
                        n.title(), n.status().name(), n.cycle()));
            }
        }
        return new PhoneInbox.View(true, state.alerts(), contacts, messages);
    }
}
