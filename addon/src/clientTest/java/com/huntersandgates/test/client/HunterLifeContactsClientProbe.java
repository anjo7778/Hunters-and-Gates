package com.huntersandgates.test.client;

import com.huntersandgates.client.PhoneScreen;
import com.huntersandgates.client.integration.HunterLifePhoneLink;
import com.huntersandgates.integration.hunterlife.HunterLifeAvailability;
import com.huntersandgates.phone.SmartphoneItem;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.solocraft.network.SololevelingModVariables;
import org.lwjgl.glfw.GLFW;

/** Actual request/response UI and native pointer input; never seeds contacts or grants relationships. */
final class HunterLifeContactsClientProbe {
    private static final String LOCK = "com.hunterbond.client.PhoneLockScreen";
    private static final String HOME = "com.hunterbond.client.CallScreen";
    private static final String PANEL = "com.hunterbond.client.PhonePanelScreen";
    private static final String OS = "com.hunterbond.client.HunterPhoneOS";
    private final Minecraft mc;
    private final Map<String, Map<String, Object>> stages = new LinkedHashMap<>();
    private final Map<String, Map<String, Object>> captures = new LinkedHashMap<>();
    private volatile ServerState before;
    private volatile boolean verifiedServer;
    private String stage;
    private InteractionHand hand;
    private Screen parentPhone;
    private Screen nativeLock;
    private Screen nativeHome;
    private boolean clicked, unlocked, contactsClicked, payloadMatched;
    private int contacts;

    private record Contact(String label, int affinity, String complete) {}
    private record ServerState(UUID owner, ItemStack main, ItemStack off,
                               Map<String, Object> progression, Map<UUID, Contact> contacts) {}

    HunterLifeContactsClientProbe(Minecraft mc) { this.mc = mc; }

    static boolean requested() {
        return System.getProperty("huntersgates.slrAddonRuntimeProof", "").contains("hunterbond=");
    }

    private static void require(boolean value, String message) {
        if (!value) throw new IllegalStateException(message);
    }

    private static Object read(Object instance, String owner, String name) {
        try {
            var field = Class.forName(owner).getDeclaredField(name);
            field.setAccessible(true);
            return field.get(instance);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Reviewed native phone field unavailable: " + owner + "." + name, error);
        }
    }

    private static Object value(Object record, String method) {
        try {
            return record.getClass().getMethod(method).invoke(record);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Reviewed native contact field unavailable: " + method, error);
        }
    }

    private static AttachmentType<?> helpBook() {
        return (AttachmentType<?>) ((Supplier<?>) read(null, "com.hunterbond.ModAttachments", "HELP_BOOK")).get();
    }

    private static Map<UUID, Contact> contacts(ServerPlayer player) {
        var type = helpBook();
        if (!player.hasData(type)) return Map.of();
        Object book = player.getData(type);
        var raw = (Map<?, ?>) read(book, "com.hunterbond.HelpBook", "contacts");
        require(raw.size() <= 256, "Disposable native contact fixture exceeded its bounded inventory");
        Map<UUID, Contact> result = new LinkedHashMap<>();
        raw.forEach((id, contact) -> result.put((UUID) id, new Contact(
                (String) value(contact, "label"), ((Number) value(contact, "affinity")).intValue(), contact.toString())));
        return Map.copyOf(result);
    }

    private static Map<String, Object> progression(ServerPlayer player) {
        var state = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
        return Map.of("level", state.Level, "system", state.Player, "rank", Objects.toString(state.ranking),
                "gold", state.golds, "job", Objects.toString(state.JOB), "skills", Objects.toString(state.abilities));
    }

    void snapshot(String phase, InteractionHand selected, ServerPlayer player) {
        require(requested() && HunterLifeAvailability.supported() && List.of("first", "rejoined").contains(phase)
                        && !stages.containsKey(phase) && before == null && player.server.isSingleplayer(),
                "Exact optional phone route and one original connected owner are required");
        require(SmartphoneItem.ownedBy(player.getItemInHand(selected), player), "The actual selected HG handset must already belong to this player");
        Item nativeItem = (Item) ((Supplier<?>) read(null, "com.hunterbond.ModItems", "SMARTPHONE")).get();
        require(!player.getInventory().contains(stack -> stack.is(nativeItem)),
                "A native donor handset must not mask the HG hardware integration");
        try {
            require(Boolean.TRUE.equals(Class.forName("com.hunterbond.HelpManager").getMethod("hasDevice", ServerPlayer.class).invoke(null, player)),
                    "The actual native hardware predicate must recognize the existing owned HG handset");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Reviewed native hardware query unavailable", error);
        }
        stage = phase;
        hand = selected;
        captures.clear();
        clicked = unlocked = contactsClicked = payloadMatched = verifiedServer = false;
        before = new ServerState(player.getUUID(), player.getMainHandItem().copy(), player.getOffhandItem().copy(),
                progression(player), contacts(player));
    }

    void beforeClick() {
        require(before != null && HunterLifePhoneLink.available() && mc.screen instanceof PhoneScreen phone
                        && phone.activeTab().equals("CONTACTS"), "The actual HG People tab must supply the native contacts action");
        parentPhone = mc.screen;
    }

    void clicked() {
        require(parentPhone != null && mc.screen != parentPhone, "The actual HG action must hand the closed GUI to the native response");
        clicked = true;
    }

    boolean lockReady() {
        return clicked && mc.screen != null && mc.screen.getClass().getName().equals(LOCK)
                && animationReady(mc.screen, PANEL, "opened");
    }

    void observeLock() {
        require(lockReady(), "The real server response must reach the donor's own lock screen");
        nativeLock = mc.screen;
        Object parent = read(nativeLock, PANEL, "parent");
        require(parent instanceof Screen screen && screen.getClass().getName().equals(HOME),
                "Native lock parent must be the actual response-created CallScreen");
        nativeHome = (Screen) parent;
        require(!nativeLock.isPauseScreen() && !nativeHome.isPauseScreen(), "Native contacts screens must leave the connected world running");
        verifyPayload();
    }

    String unlockLabel() {
        require(mc.screen == nativeLock, "Unlock input belongs to the same observed native lock screen");
        try {
            return (String) Class.forName("com.hunterbond.client.PhoneText").getMethod("text", String.class, String.class)
                    .invoke(null, "Desbloquear ↑", "Unlock ↑");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Native unlock label unavailable", error);
        }
    }

    void unlocked() {
        require(mc.screen == nativeHome, "The native unlock widget must return to its exact response-created parent");
        unlocked = true;
    }

    boolean homeInputReady() {
        return unlocked && mc.screen == nativeHome && animationReady(nativeHome, HOME, "entered");
    }

    void clickContacts() {
        require(homeInputReady() && page() == 0, "Contacts navigation starts on the actual native home page");
        int left = (nativeHome.width - 280) / 2;
        int top = Math.max(4, (nativeHome.height - Math.min(322, nativeHome.height - 8)) / 2);
        int height = Math.max(150, Math.min(322, nativeHome.height - 8));
        int x = left + 106, y = top + height - 18;
        require(x >= 0 && y >= 0 && x < nativeHome.width && y < nativeHome.height,
                "The reviewed native contacts navigation must be visibly inside the actual screen");
        // HunterPhoneOS draws this navigation itself. Route through the real
        // CallScreen pointer handler, never mutate its private page or entries.
        require(nativeHome.mouseClicked(x, y, 0), "Native phone rejected contacts navigation");
        nativeHome.mouseReleased(x, y, 0);
        require(mc.screen == nativeHome && page() == 1, "Native pointer input must select the real contacts page");
        contactsClicked = true;
        verifyPayload();
    }

    private int page() {
        var states = (Map<?, ?>) read(null, OS, "STATES");
        Object state = states.get(nativeHome);
        require(state != null, "Native phone state must already exist from its own payload and initialization");
        return ((Number) read(state, OS + "$State", "page")).intValue();
    }

    private static boolean animationReady(Screen screen, String owner, String field) {
        return System.nanoTime() - ((Number) read(screen, owner, field)).longValue() >= 300_000_000L;
    }

    private void verifyPayload() {
        var entries = (List<?>) read(nativeHome, HOME, "entries");
        require(entries.size() == Math.min(32, before.contacts().size()),
                "Native response must contain the actual existing contact book's bounded row count");
        var seen = new HashSet<UUID>();
        for (Object entry : entries) {
            UUID id = UUID.fromString((String) value(entry, "id"));
            Contact original = before.contacts().get(id);
            require(original != null && seen.add(id) && original.label().equals(value(entry, "label"))
                            && original.affinity() == ((Number) value(entry, "affinity")).intValue(),
                    "Every actual native response row must match an existing owner record without a fabricated contact");
        }
        contacts = entries.size();
        payloadMatched = true;
    }

    boolean captureReady(String name) {
        if (!requested() || before == null || !payloadMatched || mc.screen == null) return false;
        if (name.equals("hunterlife_phone_lock_" + stage)) return mc.screen == nativeLock && lockReady();
        return name.equals("hunterlife_phone_contacts_" + stage) && contactsClicked && mc.screen == nativeHome
                && page() == 1 && animationReady(nativeHome, HOME, "entered");
    }

    Map<String, Object> frame(String name, int renderFrame, int worldFrame) {
        require(captureReady(name), "Native phone frame lost its exact observed screen, stage or contact page");
        verifyPayload();
        long instance = Integer.toUnsignedLong(System.identityHashCode(mc.screen));
        require(captures.size() < 2 && !captures.containsKey(name), "Exactly one original frame per native phone page is retained");
        captures.put(name, Map.of("render_frame", renderFrame, "world_frame", worldFrame, "native_screen_instance", instance));
        return Map.of("screen", "hunterlife_phone", "screen_class", mc.screen.getClass().getName(),
                "stage", stage, "page", mc.screen == nativeLock ? "LOCK" : "CONTACTS",
                "native_contacts_count", contacts, "help_list_matches_native_book", payloadMatched,
                "non_pausing", !mc.screen.isPauseScreen(), "gui_width", mc.screen.width, "gui_height", mc.screen.height,
                "native_screen_instance", instance);
    }

    void verifyServer(ServerPlayer player) {
        require(before != null && payloadMatched && contactsClicked && before.owner().equals(player.getUUID())
                        && player.hasData(helpBook()) && contacts(player).equals(before.contacts())
                        && progression(player).equals(before.progression())
                        && ItemStack.matches(player.getMainHandItem(), before.main())
                        && ItemStack.matches(player.getOffhandItem(), before.off()),
                "Native contacts browsing must preserve contact contents, player progression and the original bound hands");
        verifiedServer = true;
    }

    void closeNative() {
        require(verifiedServer && mc.screen == nativeHome && page() == 1, "Close only the verified native contacts screen");
        require(nativeHome.keyPressed(GLFW.GLFW_KEY_ESCAPE, 0, 0) && mc.screen == null,
                "The native screen's ordinary Escape behavior must close the contacts UI");
    }

    synchronized void reopened() {
        require(verifiedServer && captures.size() == 2 && mc.screen instanceof PhoneScreen && mc.screen != parentPhone,
                "Normal registered item use must reopen the HG handset through a fresh native response");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("owner_uuid", before.owner().toString());
        result.put("hand", hand.name());
        result.put("native_has_device", true);
        result.put("native_handset_present", false);
        result.put("native_book_contacts", before.contacts().size());
        result.put("native_contacts_count", contacts);
        result.put("lock_screen", LOCK);
        result.put("contacts_screen", HOME);
        result.put("native_lock_observed", nativeLock != null);
        result.put("native_unlock_input", unlocked);
        result.put("native_contacts_input", contactsClicked);
        result.put("help_list_matches_native_book", payloadMatched);
        result.put("book_contents_unchanged", verifiedServer);
        result.put("progression_unchanged", verifiedServer);
        result.put("handset_unchanged", verifiedServer);
        result.put("hg_phone_reopened", true);
        result.put("captures", Map.copyOf(captures));
        stages.put(stage, Map.copyOf(result));
        parentPhone = nativeLock = nativeHome = null;
        before = null;
    }

    synchronized Map<String, Object> evidence() {
        return Map.of("schema", 1, "scope", "native-owned-handset-contacts-ui", "stages", Map.copyOf(stages));
    }
}
