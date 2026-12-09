package com.huntersandgates.society;

import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.entity.HunterEntity;

/** Display-only projection. Functional native rank fields remain in the pinned E..S domain. */
public final class NativeSocietyPresentationBridge {
    private static final java.util.regex.Pattern GENERATED_MONARCH_LABEL=java.util.regex.Pattern.compile(
            " • (?:Monarch Lv\\. [0-9]+|(?:"+com.huntersandgates.monarch.MonarchRoster.definitions().stream()
                    .map(d->java.util.regex.Pattern.quote(d.name())).collect(java.util.stream.Collectors.joining("|"))+ ") • Lv\\. [0-9]+)");
    private static final int MAX_SNAPSHOT_DEPTH = 16;
    private static final int MAX_SNAPSHOT_NODES = 4096;

    private NativeSocietyPresentationBridge() {}

    /** Remove stale generated titles before entity tracking can publish an old saved nameplate. */
    public static void hideUnverifiedMonarchLabel(HunterEntity hunter){
        var name=hunter.getCustomName();
        if(name!=null){
            String original=name.getString(),hidden=GENERATED_MONARCH_LABEL.matcher(original).replaceAll("");
            if(!hidden.equals(original))hunter.setCustomName(Component.literal(hidden).setStyle(name.getStyle()));
        }
        var tag=hunter.getPersistentData();
        if(tag.contains(HunterPresenceManager.TAG_DISPLAY_NAME,Tag.TAG_STRING)){
            String original=tag.getString(HunterPresenceManager.TAG_DISPLAY_NAME);
            tag.putString(HunterPresenceManager.TAG_DISPLAY_NAME,GENERATED_MONARCH_LABEL.matcher(original).replaceAll(""));
        }
    }

    /** Read-only public registration, including offscreen characters; never enrolls or reassesses. */
    public static Optional<NpcGrowthProfile.PublicStatus> publicStatus(MinecraftServer server, UUID hunterId) {
        if (server == null || hunterId == null || !server.isSameThread() || server.overworld() == null) {
            return Optional.empty();
        }
        var profile = HunterSocietySavedData.get(server.overworld()).getHunterProfile(hunterId);
        if (profile == null || !hunterId.equals(profile.hunterId)) return Optional.empty();
        var owner = (NativeGrowthCarrier) (Object) profile;
        var growth = owner.hg$getGrowth();
        if (growth == null || owner.hg$getQuarantinedGrowth() != null || !hunterId.equals(growth.hunterId())) {
            return Optional.empty();
        }
        return Optional.of(growth.growth().publicStatus());
    }

    /** Called after native appearance selection, retaining its synced skin and other component styling. */
    public static void refreshNameplate(HunterEntity hunter, SocietyHunterProfile profile) {
        if (hunter == null || profile == null || !(hunter.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread()
                || HunterSocietySavedData.get(level.getServer().overworld()).getHunterProfile(profile.hunterId) != profile) return;
        var status = publicStatus(level.getServer(), profile.hunterId);
        var original = hunter.getCustomName();
        if (status.isEmpty() || original == null) return;
        String name = profile.name == null || profile.name.isBlank() ? "Unknown Hunter" : profile.name;
        int worldRank = hunter.getPersistentData().getInt(HunterPresenceManager.TAG_WORLD_RANK);
        String tier = status.get().registeredRank().name();
        if (profile.nationalLevel) tier += " • NATION";
        if (worldRank > 0) tier += " • #" + worldRank;
        String role = com.huntersandgates.immersion.AssociationRolePresentation.publicLabel(
                level.getServer(), profile.hunterId);
        String visible = "[" + tier + "] " + name + (role.isEmpty() ? "" : " • " + role);
        String progression = progressionLabel(level.getServer(), profile.hunterId, true);
        if (!progression.isEmpty()) visible += " • " + progression;
        var mark = com.huntersandgates.immersion.GuildBrandingService.publicMemberMark(level.getServer(),profile);
        var projected = Component.literal(visible).setStyle(original.getStyle());
        if (mark != null) {
            String suffix = " • [" + mark.name() + "]";
            projected.append(Component.literal(suffix).withStyle(style ->
                    style.withColor(net.minecraft.network.chat.TextColor.fromRgb(mark.color()))));
            visible += suffix;
        }
        hunter.getPersistentData().putString(HunterPresenceManager.TAG_DISPLAY_NAME, visible);
        if (!projected.equals(original)) hunter.setCustomName(projected);
    }

    /**
     * Presentation of already-adopted records only. Ordinary native mastery
     * stays internal; a displayed Monarch level requires a genuine sovereign
     * identity and matching earned progress. Reads never enroll or reassess.
     */
    public static String publicProgressionLabel(MinecraftServer server, UUID hunterId) {
        // Association rosters and remote rankings never learn an identity merely
        // because a character chose to display it elsewhere in the world.
        return progressionLabel(server,hunterId,false);
    }
    private static String progressionLabel(MinecraftServer server, UUID hunterId, boolean liveNameplate) {
        if (server == null || hunterId == null || !server.isSameThread() || server.overworld() == null) return "";
        var data = HunterSocietySavedData.get(server.overworld());
        var profile = data.getHunterProfile(hunterId);
        if (profile == null) return "";
        var carrier = (NativeGrowthCarrier) (Object) profile;
        var growth = carrier.hg$getGrowth();
        if (carrier.hg$getQuarantinedGrowth() != null || growth == null || !growth.bounded()) return "";
        var servicesOwner = (SocietyServicesCarrier) (Object) data;
        var services = servicesOwner.hg$getServices();
        if (servicesOwner.hg$getQuarantinedServices() != null) return "";
        if (services != null) {
            var registration = services.civic().registration(hunterId);
            if (registration != null && registration.concealed()) return "";
        }
        var sovereign = NativeSocietyMonarchAccess.identity(server, profile).orElse(null);
        var monarch = growth.boundedProgress().monarch();
        if (liveNameplate && monarch.authenticates(sovereign)
                && com.huntersandgates.monarch.MonarchDisclosure.displayed(server,
                    com.huntersandgates.policy.PowerHolder.nativeHunter(hunterId),sovereign))
            return com.huntersandgates.monarch.MonarchRoster.byId(sovereign).orElseThrow().name()+" • Lv. "+monarch.level();
        var person = services == null ? null : services.life().person(hunterId);
        if (person != null && (!person.active() || person.dead())) return "";
        if (person != null && !person.career().combat()
                && person.career() != com.huntersandgates.society.life.LifeState.Career.NATIVE_STAFF) {
            String label = com.huntersandgates.immersion.ImmersionCareers.publicLabel(person.career());
            if (label.isEmpty()) label = careerLabel(person.career().name());
            return NpcExperienceLabels.profession(profile.professionalReputation, person.workDays()) + " " + label;
        }
        String experience = NpcExperienceLabels.hunter(profile.level, profile.trainingSessions, profile.raids, profile.wins);
        String hunterClass = profile.hunterClass == null ? "" : profile.hunterClass.strip();
        if (hunterClass.length() > 48) hunterClass = hunterClass.substring(0, 48);
        return experience + (hunterClass.isEmpty() ? "" : " " + hunterClass);
    }

    private static String careerLabel(String raw) {
        String[] words = raw.toLowerCase(java.util.Locale.ROOT).split("_");
        for (int i = 0; i < words.length; i++)
            words[i] = Character.toUpperCase(words[i].charAt(0)) + words[i].substring(1);
        return String.join(" ", words);
    }

    /**
     * Reuse the native authorized snapshot and existing native viewer. Only its NPC rank
     * strings change; native numerical fields, player data and action identifiers stay intact.
     * The editable debug view intentionally retains the functional native rank values.
     */
    public static CompoundTag projectHubSnapshot(ServerPlayer viewer, CompoundTag snapshot) {
        if (viewer == null || snapshot == null || viewer.getServer() == null
                || !viewer.getServer().isSameThread() || "debug".equals(snapshot.getString("tab"))
                || !snapshot.contains("view", Tag.TAG_COMPOUND)) return snapshot;
        CompoundTag projected = snapshot.copy();
        if (projected.contains("feedback", Tag.TAG_STRING))
            projected.putString("feedback", WorldCurrencyLabels.forCurrency(projected.getString("feedback"), com.huntersandgates.currency.WorldCredits.displaysCredits(viewer)));
        projectNode(viewer.getServer(), projected.getCompound("view"), 0, new int[]{MAX_SNAPSHOT_NODES});
        return projected;
    }

    private static void projectNode(MinecraftServer server, Tag node, int depth, int[] remaining) {
        if (node == null || depth > MAX_SNAPSHOT_DEPTH || remaining[0]-- <= 0) return;
        if (node instanceof CompoundTag row) {
            if (row.contains("message", Tag.TAG_STRING))
                row.putString("message", WorldCurrencyLabels.forCurrency(row.getString("message"), com.huntersandgates.currency.WorldCredits.displaysCredits(server)));
            // Native roster/profile/contact rows use key; transfer offers use hunterKey.
            // World standings use integer rank plus a separate string hunterRank.
            if (!row.getBoolean("player")
                    && (row.contains("rank", Tag.TAG_STRING) || row.contains("hunterRank", Tag.TAG_STRING))) {
                var status = statusForKey(server, row, "key");
                if (status.isEmpty()) status = statusForKey(server, row, "hunterKey");
                if (status.isPresent()) {
                    String registered = status.get().registeredRank().name();
                    if (row.contains("rank", Tag.TAG_STRING)) row.putString("rank", registered);
                    if (row.contains("hunterRank", Tag.TAG_STRING)) row.putString("hunterRank", registered);
                }
            }
            for (String key : row.getAllKeys()) {
                Tag child = row.get(key);
                if (child instanceof CompoundTag || child instanceof ListTag) projectNode(server, child, depth + 1, remaining);
                if (remaining[0] <= 0) break;
            }
        } else if (node instanceof ListTag list) {
            for (Tag child : list) {
                if (child instanceof CompoundTag || child instanceof ListTag) projectNode(server, child, depth + 1, remaining);
                if (remaining[0] <= 0) break;
            }
        }
    }

    private static Optional<NpcGrowthProfile.PublicStatus> statusForKey(MinecraftServer server,
                                                                       CompoundTag row, String key) {
        if (!row.contains(key, Tag.TAG_STRING)) return Optional.empty();
        String raw = row.getString(key);
        // The pinned native serializer writes canonical UUID strings, not short offer IDs.
        if (raw.length() != 36) return Optional.empty();
        try { return publicStatus(server, UUID.fromString(raw)); }
        catch (IllegalArgumentException invalid) { return Optional.empty(); }
    }
}
