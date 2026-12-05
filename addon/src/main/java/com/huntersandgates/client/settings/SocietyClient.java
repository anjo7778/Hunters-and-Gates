package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyDirectory.Section;
import com.huntersandgates.society.network.SocietyView.Page;
import java.util.concurrent.atomic.AtomicLong;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class SocietyClient {
    private static final AtomicLong REQUESTS = new AtomicLong();
    private SocietyClient() {}
    public static void open(Screen parent) { open(parent, Page.OVERVIEW); }
    public static void open(Screen parent, Page page) {
        open(parent,page,Section.ALL);
    }
    public static void open(Screen parent, Page page, Section section) {
        bindReplies();
        Minecraft.getInstance().setScreen(new SocietyScreen(parent,page,section));
    }
    public static void openAtFacility(Screen parent,String facility,String title,Page page,List<Page> pages) {
        bindReplies();
        Minecraft.getInstance().setScreen(new SocietyScreen(parent,page,facility,title,pages));
    }
    private static void bindReplies() {
        SocietyNetwork.setClientReceiver(reply -> {
            var current = Minecraft.getInstance().screen;
            if (current instanceof SocietyScreen screen) screen.receive(reply);
            else if (current instanceof com.huntersandgates.client.HistoryArchiveScreen archive &&
                    archive.parentScreen() instanceof SocietyScreen parent) parent.receive(reply);
            else if (current instanceof HunterTabletScreen tablet) tablet.receiveNews(reply);
            else if (current instanceof IncidentOperationsScreen operations) operations.receive(reply);
        });
    }
    static void readTabletNews(HunterTabletScreen screen) {
        bindReplies();
        long id = REQUESTS.incrementAndGet();
        screen.waitingNews(id);
        PacketDistributor.sendToServer(new SocietyNetwork.Request(id, 0, Page.NEWS, 0, "browse", "all", ""));
    }
    static void request(SocietyScreen screen, String verb, String target, String value) {
        long id = REQUESTS.incrementAndGet();
        screen.waiting(id);
        var action=new SocietyNetwork.Request(id, screen.revision(), screen.page(), screen.offset(), verb, target, value);
        if(screen.facility().isEmpty())PacketDistributor.sendToServer(action);
        else PacketDistributor.sendToServer(new CityTerminalNetwork.InstitutionRequest(screen.facility(),action));
    }
    static void requestOperations(IncidentOperationsScreen screen,String verb){
        if(!java.util.Set.of("incident_live","incident_dispatch","incident_cancel","incident_recall").contains(verb))
            throw new IllegalArgumentException("Unknown operations request");
        bindReplies();
        long id=REQUESTS.incrementAndGet();
        String value=screen.requestValue(verb);
        screen.waiting(id,verb);
        PacketDistributor.sendToServer(new SocietyNetwork.Request(id,screen.revision(),Page.ASSOCIATION,0,
                verb,screen.target(),value));
    }
    @SubscribeEvent public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) { SocietyNetwork.setClientReceiver(null); }
}
