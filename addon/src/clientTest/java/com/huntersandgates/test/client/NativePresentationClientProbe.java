package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.immersion.GuildBrandingService;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthCodec;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativeSocietyPresentationBridge;
import com.huntersandgates.society.NativePowerCodec;
import com.huntersandgates.society.NpcGrowthProfile;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.nexshey.huntersociety.client.HunterSocietyHubScreen;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hq.HunterSocietyAccessManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.network.HunterSocietyNetwork;
import com.nexshey.huntersociety.presence.HunterAppearanceResolver;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.presence.HunterSkinLibrary;
import com.nexshey.huntersociety.registry.HunterSocietyItems;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.init.SololevelingModEntities;

import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;

/** Disposable native identities; actual entity sync, tablet requests, viewer and world save/rejoin. */
public final class NativePresentationClientProbe {
    private static final String PRESENTATION_GUILD_NAME = "HG public rank fixture";
    private static final String PRESENTATION_GUILD_MARK = " • ["
            + com.huntersandgates.immersion.GuildCrest.cleanName(PRESENTATION_GUILD_NAME, 24) + "]";
    private record Actor(UUID profile, UUID entity, String name, String rank, String skin,
                         GuildBrandingService.MemberMark guildMark,
                         NativeGrowthState growth, SocietyHunterProfile original) {}
    private static volatile List<Actor> actors = List.of();
    private static volatile Map<String, Object> evidence = Map.of();
    private static UUID guildId;
    private static ItemStack previousHand;
    private static volatile int countryId = -1;
    private static boolean saved;

    private NativePresentationClientProbe() {}

    public static void prepare(ServerPlayer player) {
        require(player.server.isSameThread() && actors.isEmpty() && NativeSocietyClientProbe.ready(player),
                "Presentation fixture requires initialized native Society on the server thread");
        var data = HunterSocietySavedData.get(player.server.overworld());
        var countries = CountryServer.data(player.server);
        var services = SocietyServices.state(player.server);
        require(countries.healthy() && services != null,
                "Public presentation fixtures require healthy native regional and Association records");
        var guilds = GuildSavedData.get(player.server.overworld());
        var guild = guilds.createGuild(PRESENTATION_GUILD_NAME, player.getUUID(), player.getGameProfile().getName());
        require(guild != null, "Native guild creation could not authorize the disposable roster viewer");
        guildId = guild.id;
        var created = new ArrayList<Actor>();
        var ranks = List.of(SS, SSS, EX, X);
        for (int index = 0; index < ranks.size(); index++) {
            var registered = ranks.get(index);
            var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Public " + registered.name(), "S", "Fighter");
            profile.createdCycle = data.getSimulationCycle();
            profile.level = 41; profile.potential = 50; profile.awakeningPower = 100; profile.powerCeiling = 200;
            HunterProgressionRules.recalculatePower(profile);
            data.putHunterProfile(profile);
            NativeSocietyGrowthBridge.enroll(profile);
            var carrier = (NativeGrowthCarrier) (Object) profile;
            var initial = carrier.hg$getGrowth();
            require(initial != null, "Presentation character did not enroll its native extension");
            var growth = new NativeGrowthState(initial.hunterId(), new NpcGrowthProfile(E, X, X, X, registered, 0),
                    initial.curve(), initial.baseAwakeningPower(), initial.basePowerCeiling(), initial.nativeMasteryPotential(),
                    initial.trainingSessions(), initial.raids(), initial.wins(), initial.lastEvaluationCycle(), initial.sequence());
            carrier.hg$setGrowth(growth);
            profile.rank = "S";
            profile.joinGuild(guild.id);
            guild.hunters.add(new GuildHunter(profile.hunterId, profile.name, "S", profile.hunterClass));
            profile.presenceAnchored = true;
            profile.presenceX = player.getX() - 6 + index * 4;
            profile.presenceY = player.getY();
            profile.presenceZ = player.getZ() + 8;
            profile.presenceLastSeenTick = player.serverLevel().getGameTime();
            var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(player.serverLevel());
            require(hunter != null, "Native presentation entity factory failed");
            hunter.setPos(profile.presenceX, profile.presenceY, profile.presenceZ);
            hunter.setNoAi(true); hunter.setNoGravity(true); hunter.setYRot(180);
            profile.presenceEntityId = hunter.getUUID();
            HunterPresenceManager.syncIdentity(profile, hunter, player.serverLevel().getGameTime());
            require(player.serverLevel().addFreshEntity(hunter), "Native presentation presence did not join");
            // These actors are created after the current civic cycle has taken
            // its population snapshot. Publish the explicit fixture's license
            // in its actual region instead of waiting for a later society day.
            // The production dossier still requires the normal disclosure gate.
            long cycle = Math.max(0, data.getSimulationCycle());
            NativeSocietyCountryBridge.reconcile(player.server, countries.state(), profile, cycle);
            var citizen = countries.state().citizen(profile.hunterId);
            require(citizen != null && citizen.active(), "Actual native presence must have a regional identity");
            services.civic().observe(profile.hunterId, false, profile.name, citizen.residence(),
                    registered.name(), CivicState.LicenseStatus.ACTIVE, cycle);
            var disclosed = services.civic().publicProfile(profile.hunterId).orElseThrow();
            require(disclosed.id().equals(profile.hunterId) && disclosed.country() == citizen.residence()
                            && disclosed.rank().equals(registered.name()),
                    "Portrait fixture must publish the exact actual native identity and registered rank");
            var guildMark = GuildBrandingService.publicMemberMark(player.server, profile);
            require(guildMark != null && !guildMark.name().isBlank(),
                    "Published native fixture must have its actual authorized guild mark");
            // Native join may temporarily overwrite CustomName; its real baseTick
            // restores the public persistent label and skin. The existing wait
            // also observes the guild mark after ordinary native identity sync;
            // publishing the license above does not force an extra refresh.
            String skin = HunterAppearanceResolver.skinKey(profile);
            require(HunterSkinLibrary.isPackSkin(profile.appearanceSkinId), "Presentation fixture must exercise a real packaged native skin");
            created.add(new Actor(profile.hunterId, hunter.getUUID(), profile.name, registered.name(), skin, guildMark, growth, profile));
        }
        actors = List.copyOf(created);
        data.setDirty(); guilds.markDirty(); countries.setDirty();
        var values = new LinkedHashMap<String, Object>();
        values.put("registered_ranks", ranks.stream().map(Enum::name).toList());
        values.put("profile_ids", actors.stream().map(actor -> actor.profile().toString()).toList());
        values.put("entity_ids", actors.stream().map(actor -> actor.entity().toString()).toList());
        values.put("native_functional_ranks", List.of("S", "S", "S", "S"));
        values.put("authorized_guild_marks", actors.stream().map(actor -> Map.of(
                "profile_uuid", actor.profile().toString(), "name", actor.guildMark().name(),
                "color_rgb", actor.guildMark().color())).toList());
        values.put("fixture", "four explicitly prepared native identities with disclosed Association licenses in their actual regions; registered ranks and hidden current ranks remain separate");
        evidence = Map.copyOf(values);
    }

    public static List<UUID> actorIds() { return actors.stream().map(Actor::entity).toList(); }
    public static String dossierProfileId(){return actors.getLast().profile().toString();}
    public static String dossierName(){return actors.getLast().name();}
    public static void observeDossierPortrait(String profile,String entity,String skin){
        var actor=actors.getLast();
        try {
            require(actor.profile().toString().equals(profile)&&actor.entity().toString().equals(entity)&&actor.skin().equals(skin),
                    "Dossier portrait must draw the same actual native profile, tracked entity and synchronized appearance");
            require(clientReady(),"Portrait drawing must preserve the actual native labels, skins and functional ranks");
        } catch (IllegalStateException failure) {
            try { recordDossierFailure(profile, entity, skin); }
            catch (RuntimeException diagnosticFailure) { failure.addSuppressed(diagnosticFailure); }
            throw failure;
        }
        update(Map.of("dossier_native_portrait",true,"dossier_profile_uuid",profile,"dossier_entity_uuid",entity,"dossier_skin_key",skin));
    }
    public static List<String> registeredRanks() { return actors.stream().map(Actor::rank).toList(); }

    public static boolean clientReady() {
        var level = Minecraft.getInstance().level;
        if (level == null || actors.size() != 4) return false;
        for (var actor : actors) {
            HunterEntity hunter = null;
            for (var entity : level.entitiesForRendering()) if (entity.getUUID().equals(actor.entity()) && entity instanceof HunterEntity nativeHunter) {
                hunter = nativeHunter; break;
            }
            if (hunter == null || hunter.getCustomName() == null) return false;
            String text = hunter.getCustomName().getString();
            if (!(text.startsWith("[" + actor.rank() + "]") || text.startsWith("[" + actor.rank() + " •"))
                    || !text.endsWith(expectedNameEnding(actor)) || !hunter.isCustomNameVisible()
                    || !actor.skin().equals(HunterAppearanceResolver.syncedSkinKey(hunter))) return false;
            require(hunter.getEntityData().get(HunterEntity.DATA_Rank).equals("S"),
                    "Synchronized presentation changed native functional rank");
        }
        return true;
    }

    private static String expectedNameEnding(Actor actor) {
        return "] " + actor.name() + " • [" + actor.guildMark().name() + "]";
    }

    /** Failure-only, bounded client observation; no entity updates or server work. */
    private static void recordDossierFailure(String profile, String entity, String skin) {
        var level = Minecraft.getInstance().level;
        var tracked = actors.stream().limit(4).toList();
        var found = new LinkedHashMap<UUID, HunterEntity>();
        int scanned = 0;
        boolean saturated = false;
        if (level != null) for (var candidate : level.entitiesForRendering()) {
            if (scanned == 4096) { saturated = true; break; }
            scanned++;
            if (candidate instanceof HunterEntity hunter
                    && tracked.stream().anyMatch(actor -> actor.entity().equals(hunter.getUUID())))
                found.put(hunter.getUUID(), hunter);
            if (found.size() == tracked.size()) break;
        }
        var states = new ArrayList<Map<String, Object>>();
        for (var actor : tracked) {
            var hunter = found.get(actor.entity());
            var state = new LinkedHashMap<String, Object>();
            state.put("profile_uuid", actor.profile().toString());
            state.put("entity_uuid", actor.entity().toString());
            state.put("expected_rank", actor.rank());
            state.put("expected_name_ending", expectedNameEnding(actor));
            state.put("expected_skin", actor.skin());
            state.put("expected_guild_mark", actor.guildMark().name());
            state.put("expected_guild_color_rgb", actor.guildMark().color());
            state.put("native_entity_found", hunter != null);
            if (hunter != null) {
                var name = hunter.getCustomName();
                String text = name == null ? "" : name.getString();
                String syncedSkin = HunterAppearanceResolver.syncedSkinKey(hunter);
                String nativeRank = hunter.getEntityData().get(HunterEntity.DATA_Rank);
                state.put("custom_name_present", name != null);
                state.put("custom_name", diagnosticText(text));
                state.put("custom_name_truncated", text.length() > 512);
                state.put("registered_rank_prefix_matches", text.startsWith("[" + actor.rank() + "]")
                        || text.startsWith("[" + actor.rank() + " •"));
                state.put("name_and_guild_ending_matches", text.endsWith(expectedNameEnding(actor)));
                state.put("custom_name_visible", hunter.isCustomNameVisible());
                state.put("synced_skin", diagnosticText(syncedSkin));
                state.put("skin_matches", actor.skin().equals(syncedSkin));
                state.put("native_rank", diagnosticText(nativeRank));
                state.put("native_rank_matches", "S".equals(nativeRank));
                state.put("alive", hunter.isAlive());
                state.put("removed", hunter.isRemoved());
            }
            states.add(Map.copyOf(state));
        }
        update(Map.of("dossier_readiness_failure", Map.of(
                "profile_uuid", diagnosticText(profile), "entity_uuid", diagnosticText(entity),
                "portrait_skin", diagnosticText(skin), "level_present", level != null,
                "actor_count", actors.size(), "render_entities_scanned", scanned,
                "entity_scan_limit", 4096, "entity_scan_saturated", saturated,
                "actors", List.copyOf(states))));
    }

    private static String diagnosticText(String value) {
        return value == null ? "" : value.substring(0, Math.min(512, value.length()));
    }

    public static void observeClientNames() {
        require(clientReady(), "Four registered native labels have not synchronized");
        update(Map.of("client_nameplates_synced", true, "packaged_skin_identity_preserved", true,
                "functional_rank_preserved", true, "guild_member_mark_preserved", true,
                "guild_member_mark", PRESENTATION_GUILD_MARK));
    }

    public static void openTablet(ServerPlayer player) {
        previousHand = player.getMainHandItem().copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HunterSocietyItems.HUNTER_TABLET.get()));
        require(HunterSocietyAccessManager.openTablet(player, "Public registered rank fixture"),
                "Native tablet access did not authorize the roster viewer");
    }

    public static void requestRoster() {
        require(Minecraft.getInstance().screen instanceof HunterSocietyHubScreen, "The actual native tablet screen is absent");
        HunterSocietyNetwork.request("hunters", 1, "");
    }

    public static String currentNativeTab(){
        return Minecraft.getInstance().screen instanceof HunterSocietyHubScreen screen ? screen.currentTab() : "";
    }
    public static boolean otherTabReady(){return differentTabReady("hunters");}
    public static boolean differentTabReady(String previous){
        if(!(Minecraft.getInstance().screen instanceof HunterSocietyHubScreen screen))return false;
        String tab=screen.currentTab();
        if(tab.isBlank()||tab.equals(previous))return false;
        var snapshot=(CompoundTag)field(screen,"snapshot");
        return snapshot!=null&&snapshot.getString("tab").equals(tab);
    }

    public static boolean rosterReady() {
        if (!(Minecraft.getInstance().screen instanceof HunterSocietyHubScreen screen) || !screen.currentTab().equals("hunters")) return false;
        CompoundTag snapshot = (CompoundTag) field(screen, "snapshot");
        if (!snapshot.getString("tab").equals("hunters")) return false;
        long openedAt = (Long) field(screen, "openedAtMs");
        long welcomeDuration = (Long) staticField("WELCOME_DURATION_MS");
        if (!(Boolean) field(screen, "introSkipped") && System.currentTimeMillis() < openedAt + welcomeDuration + 100) return false;
        var rows = snapshot.getCompound("view").getList("hunters", Tag.TAG_COMPOUND);
        assertPublicExtension(snapshot);
        for (var actor : actors) {
            boolean found = false;
            for (Tag tag : rows) if (tag instanceof CompoundTag row && row.getString("key").equals(actor.profile().toString())) {
                require(row.getString("rank").equals(actor.rank()), "Native client roster did not receive its registered public rank");
                found = true;
            }
            if (!found) return false;
        }
        return true;
    }

    public static void observeRoster() {
        require(rosterReady(), "The authorized native roster has not received all four public ranks");
        update(Map.of("native_tablet_authorized", true, "native_roster_payload_received", true,
                "native_roster_tab", "hunters", "roster_registered_ranks", registeredRanks(), "hidden_state_not_published", true));
    }

    public static boolean observeCountryRankings(ServerPlayer player) {
        var snapshot = CountryServer.snapshot(player);
        for (var country : snapshot.countries()) {
            var observed = actors.stream().filter(actor -> country.rankings().stream()
                    .anyMatch(row -> row.name().equals(actor.name()) && row.rank().equals(actor.rank())))
                    .map(Actor::rank).toList();
            // National rankings intentionally contain only the top ten. A valid
            // lower public rank need not displace another existing native NPC.
            if (observed.contains("X")) {
                countryId = country.id();
                update(Map.of("national_rankings_observed", true, "country_id", countryId,
                        "national_registered_ranks", observed));
                return true;
            }
        }
        return false;
    }

    public static int countryId() { return countryId; }

    public static void closeTablet(ServerPlayer player) {
        if (previousHand != null) player.setItemInHand(InteractionHand.MAIN_HAND, previousHand);
        previousHand = null;
    }

    public static void beforeSave(ServerPlayer player) {
        require(!saved && evidence.get("native_roster_payload_received") == Boolean.TRUE, "Presentation must be observed before save");
        var data = HunterSocietySavedData.get(player.server.overworld());
        for (var actor : actors) {
            var profile = data.getHunterProfile(actor.profile());
            require(profile == actor.original() && actor.growth().equals(((NativeGrowthCarrier) (Object) profile).hg$getGrowth()),
                    "Public viewing changed hidden growth before save");
            profile.status = HunterLifeStatus.RETIRED;
            profile.presenceAnchored = false; profile.presenceEntityId = null;
            var hunter = player.serverLevel().getEntity(actor.entity());
            if (hunter != null) hunter.discard();
        }
        data.setDirty(); GuildSavedData.get(player.server.overworld()).markDirty(); saved = true;
    }

    public static void afterReconnect(ServerPlayer player) {
        require(saved, "Presentation fixture has no saved expectation");
        var data = HunterSocietySavedData.get(player.server.overworld());
        for (var actor : actors) {
            var profile = data.getHunterProfile(actor.profile());
            require(profile != null && profile != actor.original() && profile.rank.equals("S")
                            && actor.growth().equals(((NativeGrowthCarrier) (Object) profile).hg$getGrowth())
                            && NativeSocietyPresentationBridge.publicStatus(player.server, actor.profile()).orElseThrow()
                                    .registeredRank().name().equals(actor.rank()),
                    "Native registered identity or hidden growth changed across the actual saved world reopen");
            var replacement = (HunterEntity) SololevelingModEntities.HUNTER.get().create(player.serverLevel());
            require(replacement != null, "Restored native presentation factory failed");
            HunterPresenceManager.syncIdentity(profile, replacement, player.serverLevel().getGameTime());
            require(replacement.getCustomName().getString().startsWith("[" + actor.rank())
                            && actor.skin().equals(HunterAppearanceResolver.syncedSkinKey(replacement)),
                    "Restored native identity did not project the same registered label and skin");
        }
        update(Map.of("save_rejoin_verified", true, "restored_public_projection_verified", true));
        var guilds = GuildSavedData.get(player.server.overworld());
        if (guildId != null) guilds.deleteGuild(guildId);
        data.setDirty();
    }

    public static Map<String, Object> evidence() { return evidence; }

    private static synchronized void update(Map<String, Object> values) {
        var merged = new LinkedHashMap<>(evidence); merged.putAll(values); evidence = Map.copyOf(merged);
    }

    private static void assertPublicExtension(Tag value) {
        if (value instanceof CompoundTag compound) {
            var privateKeys = Set.of(NativeGrowthCodec.TAG_KEY, NativePowerCodec.TAG_KEY,
                    "currentRank", "unlockedCeiling", "potentialCeiling", "trainingProgress");
            require(compound.getAllKeys().stream().noneMatch(privateKeys::contains),
                    "The native roster received an add-on private growth or power record");
            for (String key : compound.getAllKeys()) assertPublicExtension(compound.get(key));
        } else if (value instanceof ListTag list) for (Tag child : list) assertPublicExtension(child);
    }

    private static Object field(Object object, String name) {
        try { Field field = HunterSocietyHubScreen.class.getDeclaredField(name); field.setAccessible(true); return field.get(object); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException("Pinned native viewer observation changed: " + name, failure); }
    }
    private static Object staticField(String name) { return field(null, name); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
