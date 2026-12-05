package com.huntersandgates.story.quest;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.story.NativeStoryBridge;
import com.huntersandgates.story.campaign.CampaignCatalog;
import com.huntersandgates.story.voice.NativeNpcVoices;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

import static com.huntersandgates.story.quest.QuestProgress.*;

/** Owns original physical story encounters. No request can submit a kill, rescue, discovery or power grant. */
public final class CampaignQuestService {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, "story_realm"));
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> PROGRESS = ATTACHMENTS.register("story_campaign_quests",
            () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).copyOnDeath().build());
    static final Supplier<AttachmentType<CompoundTag>> RETURN = ATTACHMENTS.register("story_campaign_return",
            () -> AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());
    private static final String OWNER = "huntersgates_story_owner", ATTEMPT = "huntersgates_story_attempt", ROLE = "huntersgates_story_role",
            DEPLOYED = "huntersgates_story_deployed";
    private static final TicketType<UUID> TICKET = TicketType.create("huntersgates_story", UUID::compareTo);
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> LAST_ACTION = new WeakHashMap<>();
    private static final Map<ServerPlayer, Spoken> SPOKEN = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> REPLAY = new WeakHashMap<>();
    private static final System.Logger LOG = System.getLogger(CampaignQuestService.class.getName());
    private record Spoken(UUID actor, long until) {}
    private static final class Session {
        final ServerLevel level; final int slot; final UUID owner, attempt;
        int warmup;
        Session(ServerLevel level, QuestProgress state) {
            this.level = level; slot = state.slot(); owner = state.owner(); attempt = state.run().id(); warmup = 8;
            level.getChunkSource().addRegionTicket(TICKET, QuestRoom.ticket(slot), 4, owner);
        }
        void close() { level.getChunkSource().removeRegionTicket(TICKET, QuestRoom.ticket(slot), 4, owner); }
    }
    public record Option(String id, String label, String hint, boolean enabled) {}
    public record View(boolean healthy, boolean started, long revision, String chapterId, String title, String objective,
                       String detail, List<String> goals, List<Option> options, List<String> history,
                       List<String> actors, CampaignCatalog.Scene scene, boolean active) {
        public View { goals = List.copyOf(goals); options = List.copyOf(options); history = List.copyOf(history); actors = List.copyOf(actors); }
    }
    public record Result(boolean ok, String message, View view) {}
    private CampaignQuestService() {}

    public static Optional<QuestProgress> progress(ServerPlayer player) {
        return QuestCodec.read(player.hasData(PROGRESS) ? player.getData(PROGRESS) : "", player.getUUID());
    }
    public static View view(ServerPlayer player) {
        requireThread(player);
        var loaded = progress(player);
        boolean realm = player.level().dimension().equals(DIMENSION);
        if (loaded.isEmpty() || loaded.get().started() && !QuestWorldSlots.get(player.server).owns(player.getUUID(), loaded.get().slot())) {
            return new View(false, false, -1, "unavailable", "Campaign record unavailable",
                    "The saved campaign or room ownership record cannot be read safely.",
                    "The original record is preserved. A server operator can inspect it; it is not reset or replaced.", List.of(),
                    realm ? List.of(new Option("LEAVE", "Leave safely", "Return to your saved safe location or the world spawn.", true)) : List.of(),
                    List.of(), List.of(), CampaignQuestCatalog.scenes().getFirst(), false);
        }
        var state = loaded.get(); var chapter = CampaignQuestCatalog.chapter(state.chapter());
        var goals = new ArrayList<String>(); var options = new ArrayList<Option>(); var history = new ArrayList<String>();
        var people = new ArrayList<String>(); String objective = chapter.objective(), detail = chapter.instructions();
        boolean available = player.server.getLevel(DIMENSION) != null;
        if (!state.started()) {
            objective = "Begin the original seven-chapter expedition campaign.";
            detail = "The world's saved starting era supplies the setting. Your actual awakening, temple decisions, discoveries and surviving companions supply the personal story.";
            options.add(new Option("START", "Begin campaign", "Create your own expedition record. No past victories are filled in.", available));
        } else {
            if (state.phase() == Phase.ENDED) {
                objective = "Your expedition is complete: " + endingName(state.ending()) + ".";
                detail = "Visit the actual aftermath, speak with surviving companions, or continue your Hunter career. Native System, class, rank, God qualification and the world's era remain under their existing owners.";
            }
            if (state.chapter() == 1 && state.phase() == Phase.READY) {
                var nativeState = NativeStoryBridge.observe(player);
                if (nativeProof(nativeState) == NativeProof.NONE) {
                    objective = "Resolve your initial native temple route before this expedition.";
                    detail = nativeState.available()
                            ? "Clear eligible ordinary native dungeons and watch for your personal Cartenon Gate. Use the Lead tab's explicit native temple action. Current System access or the native record of a declined offer opens this chapter. The later return trial is a separate optional journey."
                            : "The native Hunter state is unavailable. No temple outcome or System access has been invented.";
                }
            }
            if (state.run() != null) {
                goals.add("Hostiles defeated: " + state.run().defeated().size() + "/" + state.requiredEnemies());
                goals.add("Physical relays inspected: " + Integer.bitCount(state.run().sites()) + "/" + state.requiredSites());
                if (!state.run().participants().isEmpty()) {
                    long unavailablePeople = state.actors().stream().filter(a -> state.run().participants().contains(a.id()) && !a.living()).count();
                    goals.add("Escorted to extraction: " + state.run().rescued().size() + "/" + state.run().participants().size()
                            + (unavailablePeople > 0 ? "; unavailable companions: " + unavailablePeople : ""));
                }
                if (state.phase() == Phase.WITHDRAWN) detail = "The operation is paused after leaving, death, or an interruption. Resume surviving entities or restart its unfinished opposition. Named actors who died or went missing are never respawned as new rescues. " + detail;
                if (state.phase() == Phase.CLEARED) { objective = "All physical objectives are resolved. Record the outcome and continue."; goals.add("The next chapter unlocks only after this proved outcome is recorded."); }
            }
            addOptions(player, state, available, realm, options);
            for (var record : state.history()) {
                String nativeText = switch (record.nativeProof()) {
                    case INITIAL_SYSTEM_RECORD -> " Native System access was confirmed; no earlier victory was inferred.";
                    case RETURN_TRIAL_RECORD -> " The native return-trial completion record was also confirmed.";
                    case DECLINED_SELECTION_RECORD -> " Continued through the mortal investigation after the recorded native decline.";
                    default -> "";
                };
                history.add(CampaignQuestCatalog.chapter(record.chapter()).title() + ": " + record.defeated() + " hostiles defeated, "
                        + record.sites() + " relays inspected, " + record.rescued().size() + " escorted out, " + record.lost().size()
                        + " recorded losses, " + record.missing().size() + " missing. Day " + record.worldDay() + "." + nativeText);
            }
            for (var actor : state.actors()) people.add(actor.role().displayName() + " — " + actor.status().name().toLowerCase(java.util.Locale.ROOT)
                    + "; trust " + actor.trust() + "/4");
            if (state.route() != Route.UNDECIDED) goals.add("Investigation: " + state.route().name().toLowerCase(java.util.Locale.ROOT));
            if (state.faction() != Faction.UNDECIDED) goals.add("Allegiance: " + state.faction().name().toLowerCase(java.util.Locale.ROOT));
        }
        if (!available) detail = "The story realm is not loaded. Reload the server's data resources before entering. " + detail;
        return new View(true, state.started(), state.revision(), chapter.id(), chapter.title(), objective, detail, goals, options, history, people,
                currentScene(player, state), realm && (state.phase() == Phase.ACTIVE || state.phase() == Phase.CLEARED || state.phase() == Phase.ENDED));
    }

    private static void addOptions(ServerPlayer player, QuestProgress state, boolean available, boolean realm, List<Option> options) {
        if (realm) options.add(new Option("LEAVE", "Leave expedition", "Keep observed progress and return to your saved safe location.", true));
        if (state.phase() == Phase.READY && !state.hasDecision()) {
            switch (state.chapter()) {
                case 2 -> {
                    options.add(new Option("RESCUE", "Prioritize the survivor", "Mara follows immediately; fewer survey sites and stronger rescue trust.", true));
                    options.add(new Option("RESEARCH", "Complete the survey", "Another relay and more opposition; Mara waits until the threats are cleared.", true));
                }
                case 5 -> {
                    options.add(new Option("WARDENS", "Stand with the Wardens", "A defensive line protects the route while you secure three relays.", true));
                    options.add(new Option("SEEKERS", "Stand with the Seekers", "An exposed survey requires four relays and additional opposition.", true));
                }
                case 6 -> {
                    options.add(new Option("GUARDIAN", "Seal a sanctuary", "Three relays; leave a sealed crossing and a protected memorial.", true));
                    options.add(new Option("SEEKER", "Build an outpost", "Four relays; leave a contained observation window and research station.", true));
                    options.add(new Option("VANGUARD", "Destroy the crossing", "Two relays and heavier opposition; leave a broken gate and no passage.", true));
                }
                default -> { }
            }
        }
        boolean readyNative = state.chapter() != 1 || state.phase() != Phase.READY || nativeProof(NativeStoryBridge.observe(player)) != NativeProof.NONE;
        if (!realm && state.phase() != Phase.CLEARED) options.add(new Option("ENTER", state.phase() == Phase.ENDED ? "Visit aftermath"
                : state.phase() == Phase.WITHDRAWN ? "Resume expedition" : "Enter expedition",
                readyNative ? "Enter your allocated physical expedition room from safe ground." : "Resolve the initial native temple route through the Lead tab first.",
                available && state.hasDecision() && readyNative && NativeHunterAccess.isAwakened(player)));
        if (state.phase() == Phase.WITHDRAWN) options.add(new Option("RETRY", "Restart unfinished encounter",
                "Rebuild only your expedition room and its unfinished opposition. Persistent actor losses remain.", available && NativeHunterAccess.isAwakened(player)));
        if (state.phase() == Phase.CLEARED) options.add(new Option("CONTINUE", "Record outcome and continue",
                "Archive the observed outcome. This action cannot complete missing objectives.", true));
        if (!state.history().isEmpty()) {
            options.add(new Option("REPLAY_PREVIOUS", "Replay archive", "Cycle completed chapter briefings, newest first. Progress stays unchanged.", true));
            options.add(new Option("REPLAY_CURRENT", "Current scene", "Return to the current chapter's dialogue.", REPLAY.containsKey(player)));
        }
    }

    public static Result act(ServerPlayer player, long expectedRevision, String actionId) {
        requireThread(player);
        if (actionId == null || actionId.length() > 24 || !player.isAlive() || player.isRemoved() || player.isSpectator()) return result(player, false, "This action is unavailable now.");
        long now = player.server.overworld().getGameTime(); Long previous = LAST_ACTION.get(player);
        if (previous != null && now >= previous && now - previous < 4) return result(player, false, "Please wait a moment before another campaign action.");
        LAST_ACTION.put(player, now);
        var decoded = progress(player);
        // Escape never depends on successfully decoding the quest's potentially damaged saved record.
        if (actionId.equals("LEAVE") && player.level().dimension().equals(DIMENSION)) {
            if (decoded.isPresent()) save(player, decoded.get().withdraw());
            close(player); SPOKEN.remove(player);
            return result(player, QuestReturn.recover(player), "The expedition remains recorded. Returning to safe ground.");
        }
        if (decoded.isEmpty()) return result(player, false, "The unreadable campaign record is preserved; no progress was changed.");
        var state = decoded.get();
        if (state.revision() != expectedRevision) return result(player, false, "The campaign changed. Review the current objectives and try again.");
        if (state.started() && !QuestWorldSlots.get(player.server).owns(player.getUUID(), state.slot())) return result(player, false, "The room ownership record is unavailable; the campaign is preserved.");
        try {
            switch (actionId) {
                case "START" -> {
                    if (state.started()) return result(player, false, "Your campaign has already begun.");
                    int slot = QuestWorldSlots.get(player.server).allocate(player.getUUID());
                    if (slot < 0) return result(player, false, "No verified story room allocation is available.");
                    save(player, state.start(slot)); REPLAY.remove(player); return result(player, true, "Your expedition record has begun.");
                }
                case "ENTER", "RETRY" -> { return enter(player, state, actionId.equals("RETRY")); }
                case "REPLAY_PREVIOUS" -> {
                    if (state.history().isEmpty()) return result(player, false, "Complete an expedition before replaying its archived briefing.");
                    Integer previousChapter = REPLAY.get(player);
                    int selected = previousChapter == null || previousChapter <= 0 ? state.history().size() - 1 : previousChapter - 1;
                    REPLAY.put(player, selected); SPOKEN.remove(player);
                    return result(player, true, "Archived briefing: " + CampaignQuestCatalog.chapter(selected).title() + ". Open Dialogue to replay it. Campaign progress is unchanged.");
                }
                case "REPLAY_CURRENT" -> {
                    if (REPLAY.remove(player) == null) return result(player, false, "The current scene is already selected.");
                    return result(player, true, "Current chapter: " + CampaignQuestCatalog.chapter(state.chapter()).title() + ". Open Dialogue to listen.");
                }
                case "CONTINUE" -> {
                    if (state.phase() != Phase.CLEARED) return result(player, false, "The physical objectives have not been resolved.");
                    var next = state.advance(Math.max(0, player.server.overworld().getDayTime() / 24000));
                    save(player, next); SPOKEN.remove(player); REPLAY.remove(player);
                    if (next.phase() == Phase.ENDED) {
                        var level = player.server.getLevel(DIMENSION);
                        if (level != null) QuestRoom.aftermath(level, next);
                        return result(player, true, "Campaign complete: " + endingName(next.ending()) + ".");
                    }
                    close(player);
                    if (player.level().dimension().equals(DIMENSION)) QuestReturn.recover(player);
                    return result(player, true, "The actual outcome was recorded. Your next chapter is ready.");
                }
                default -> {
                    var next = state.choose(actionId);
                    if (next == state) return result(player, false, "That decision is not available in the current chapter.");
                    save(player, next); SPOKEN.remove(player); REPLAY.remove(player); return result(player, true, "Your decision will shape this operation.");
                }
            }
        } catch (RuntimeException failure) {
            LOG.log(System.Logger.Level.ERROR, "Story action interrupted for " + player.getUUID(), failure);
            progress(player).ifPresent(current -> save(player, current.withdraw()));
            close(player); if (player.level().dimension().equals(DIMENSION)) QuestReturn.recover(player);
            return result(player, false, "The operation was interrupted safely. Your recorded history and named actor identities are retained.");
        }
    }

    private static Result enter(ServerPlayer player, QuestProgress state, boolean retry) {
        if (!state.started() || !state.hasDecision() || state.phase() == Phase.CLEARED || state.phase() == Phase.ACTIVE
                || retry && state.phase() != Phase.WITHDRAWN) return result(player, false, "This operation is not ready to enter.");
        if (!NativeHunterAccess.isAwakened(player) || player.isCreative() || player.isPassenger()) return result(player, false, "Enter as an awakened Hunter on foot in survival mode.");
        var level = player.server.getLevel(DIMENSION);
        if (level == null) return result(player, false, "The story realm is unavailable. Reload the world's data resources first.");
        if (level.getDifficulty() == Difficulty.PEACEFUL && state.phase() != Phase.ENDED) return result(player, false, "This combat expedition requires a difficulty that permits hostile creatures.");
        var nativeState = NativeStoryBridge.observe(player);
        if (nativeState.inTemple() || nativeState.nativeStoryIntroActive() || nativeState.nativeAwakeningChoicePending() || nativeState.returnTrial().inTrial())
            return result(player, false, "Finish or leave your current native temple encounter through its own controls before entering this expedition.");
        NativeProof proof = state.chapter() == 1 ? nativeProof(nativeState) : NativeProof.NONE;
        if (state.chapter() == 1 && state.phase() == Phase.READY && proof == NativeProof.NONE) return result(player, false, "Follow the initial native temple route from the Lead tab. The quest cannot decide or grant its outcome.");
        if (!player.level().dimension().equals(DIMENSION)) {
            if (QuestReturn.pending(player) && !QuestReturn.recover(player)) return result(player, false, "An unreadable return record is preserved. Resolve it before entering another expedition.");
            if (!QuestReturn.journal(player)) return result(player, false, "Stand on safe solid ground before entering. Your return location must be recorded first.");
        }
        QuestRoom.load(level, state.slot());
        QuestProgress next;
        if (state.phase() == Phase.ENDED) {
            next = state; QuestRoom.aftermath(level, next);
        } else if (state.phase() == Phase.WITHDRAWN && !retry) {
            next = state.resume();
        } else {
            if (state.run() != null) proof = state.run().nativeProof();
            next = createEncounter(player, level, state, proof);
        }
        save(player, next); close(player); SESSIONS.put(player, new Session(level, next));
        var entry = QuestRoom.extraction(state.slot());
        player.stopRiding(); player.teleportTo(level, entry.x, entry.y, entry.z, -45, 0); player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        if (player.level() != level) {
            save(player, next.withdraw()); close(player); return result(player, false, "Entry did not complete. Your return and expedition records remain available.");
        }
        SPOKEN.remove(player); REPLAY.remove(player);
        return result(player, true, state.phase() == Phase.ENDED ? "Returned to the expedition's actual aftermath."
                : "Entered " + CampaignQuestCatalog.chapter(state.chapter()).title() + ". Inspect marked lodestones and protect any expedition companions.");
    }

    private static QuestProgress createEncounter(ServerPlayer player, ServerLevel level, QuestProgress state, NativeProof proof) {
        // Clean only our tagged opposition in this verified player's bounded room. Named actors are retained.
        for (var entity : level.getEntitiesOfClass(Mob.class, QuestRoom.bounds(state.slot()).inflate(2)))
            if (owned(entity, player.getUUID()) && entity.getPersistentData().hasUUID(ATTEMPT)) entity.discard();
        QuestRoom.build(level, state);
        UUID attempt = UUID.randomUUID();
        // getChunk may finish before its entity data is attached. Preserve previously living identities
        // until the active session's loaded-world settling check can observe their actual bodies.
        var people = new ArrayList<>(state.actors());
        Role arrival = switch (state.chapter()) { case 2 -> Role.SCOUT; case 3 -> Role.ARCHIVIST; case 4 -> Role.WARDEN; default -> null; };
        if (arrival != null && people.stream().noneMatch(a -> a.role() == arrival)) {
            var at = QuestRoom.actorStart(state.slot(), arrival.ordinal());
            Mob npc = createActor(level, player, arrival, at); npc.getPersistentData().putUUID(DEPLOYED, attempt);
            if (!level.addFreshEntity(npc)) throw new IllegalStateException("Native expedition actor could not spawn");
            NativeNpcVoices.bind(npc, List.of(arrival.profile()));
            people.add(new Actor(arrival, npc.getUUID(), Status.PRESENT, 0));
            // Persist the actual newly spawned identity before any later spawn can fail.
            state = new QuestProgress(state.schema(), state.owner(), state.revision() + 1, state.started(), state.slot(), state.chapter(),
                    state.phase(), state.route(), state.faction(), state.ending(), people, state.history(), state.run());
            save(player, state);
        }
        var participants = QuestProgress.participantsFor(state.chapter(), people);
        for (int i = 0; i < people.size(); i++) {
            var actor = people.get(i);
            if (actor.living() && level.getEntity(actor.id()) instanceof Mob npc && matchesActor(npc, state, actor)) {
                deploy(npc, state, actor, attempt, participants);
                people.set(i, new Actor(actor.role(), actor.id(), participants.contains(actor.id()) ? Status.PRESENT : actor.status(), actor.trust()));
            }
        }
        var enemies = new ArrayList<UUID>();
        try {
            for (int i = 0; i < state.requiredEnemies(); i++) {
                Mob enemy = createEnemy(level, player, state, i);
                var tag = enemy.getPersistentData(); tag.putUUID(OWNER, player.getUUID()); tag.putUUID(ATTEMPT, attempt);
                var at = QuestRoom.enemyStart(state.slot(), i); enemy.moveTo(at.x, at.y, at.z, 0, 0);
                enemy.setPersistenceRequired(); enemy.setCanPickUpLoot(false);
                if (!level.addFreshEntity(enemy)) throw new IllegalStateException("Story opposition could not spawn");
                enemies.add(enemy.getUUID());
            }
            return state.begin(attempt, enemies, people, participants, proof);
        } catch (RuntimeException failure) {
            for (UUID enemy : enemies) { var entity = level.getEntity(enemy); if (entity != null && owned(entity, player.getUUID())) entity.discard(); }
            throw failure;
        }
    }

    private static Mob createActor(ServerLevel level, ServerPlayer player, Role role, Vec3 at) {
        Mob npc;
        if (role == Role.ARCHIVIST) {
            Villager villager = EntityType.VILLAGER.create(level);
            if (villager == null) throw new IllegalStateException("Civilian actor unavailable");
            npc = villager;
        } else {
            var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);
            if (hunter == null) throw new IllegalStateException("Native Hunter actor unavailable");
            hunter.moveTo(at.x, at.y, at.z, 180, 0);
            hunter.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null);
            hunter.tame(player); hunter.setOrderedToSit(false); npc = hunter;
        }
        npc.moveTo(at.x, at.y, at.z, 180, 0);
        npc.setPersistenceRequired(); npc.setCustomName(Component.literal(role.displayName())); npc.setCustomNameVisible(true);
        npc.getPersistentData().putUUID(OWNER, player.getUUID()); npc.getPersistentData().putString(ROLE, role.name());
        controlEscort(npc);
        var health = npc.getAttribute(Attributes.MAX_HEALTH); if (health != null && health.getBaseValue() < 40) health.setBaseValue(40);
        npc.setHealth(npc.getMaxHealth());
        return npc;
    }

    private static Mob createEnemy(ServerLevel level, ServerPlayer player, QuestProgress state, int index) {
        boolean boss = state.chapter() == 6 && index == state.requiredEnemies() - 1;
        EntityType<? extends Mob> type = boss ? EntityType.WITHER_SKELETON : switch (state.chapter()) {
            case 0 -> EntityType.ZOMBIE;
            case 1 -> index % 2 == 0 ? EntityType.HUSK : EntityType.SKELETON;
            case 2 -> index % 2 == 0 ? EntityType.SPIDER : EntityType.HUSK;
            case 3 -> index % 2 == 0 ? EntityType.STRAY : EntityType.HUSK;
            case 4 -> index % 2 == 0 ? EntityType.VINDICATOR : EntityType.ZOMBIE;
            case 5 -> index % 2 == 0 ? EntityType.PILLAGER : EntityType.VINDICATOR;
            default -> index % 2 == 0 ? EntityType.WITHER_SKELETON : EntityType.STRAY;
        };
        Mob enemy = type.create(level);
        if (enemy == null) throw new IllegalStateException("Native hostile type unavailable");
        enemy.finalizeSpawn(level, level.getCurrentDifficultyAt(QuestRoom.center(state.slot())), MobSpawnType.EVENT, null);
        enemy.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); // sunlight cannot erase witnessable objectives
        if (boss) enemy.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        for (var slot : EquipmentSlot.values()) enemy.setDropChance(slot, 0);
        double nativeLevel = Math.max(1, Math.min(100, NativeHunterAccess.level(player)));
        var health = enemy.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(boss ? 120 + nativeLevel * 2 : 18 + state.chapter() * 5 + nativeLevel * .3);
        enemy.setHealth(enemy.getMaxHealth());
        enemy.setCustomName(Component.literal(boss ? "Threshold Sentinel" : switch (state.chapter()) {
            case 0 -> "Landing intruder"; case 1 -> "Record guardian"; case 2 -> "Displaced creature";
            case 3 -> "Ruins sentinel"; case 4 -> "Breach attacker"; case 5 -> "Crossing raider"; default -> "Threshold guardian";
        }));
        enemy.setCustomNameVisible(true);
        boolean waiting = state.chapter() == 4 && index >= 2 || boss;
        enemy.setNoAi(waiting); enemy.setInvulnerable(waiting); if (!waiting) enemy.setTarget(player);
        return enemy;
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0 || !player.isAlive()) return;
        boolean realm = player.level().dimension().equals(DIMENSION);
        if (!realm) {
            if (SESSIONS.containsKey(player)) { progress(player).ifPresent(p -> save(player, p.withdraw())); close(player); }
            if (QuestReturn.pending(player)) QuestReturn.recover(player);
            return;
        }
        try { tickRealm(player); }
        catch (RuntimeException failure) {
            LOG.log(System.Logger.Level.ERROR, "Story encounter interrupted for " + player.getUUID(), failure);
            progress(player).ifPresent(p -> save(player, p.withdraw())); close(player); QuestReturn.recover(player);
        }
    }
    private static void tickRealm(ServerPlayer player) {
        var saved = progress(player);
        if (saved.isEmpty() || !saved.get().started() || !QuestWorldSlots.get(player.server).owns(player.getUUID(), saved.get().slot())) { close(player); QuestReturn.recover(player); return; }
        var state = saved.get();
        if (state.phase() == Phase.READY || state.phase() == Phase.WITHDRAWN || !QuestRoom.inside(player, state.slot()) || player.isSpectator() || player.isCreative()) {
            save(player, state.withdraw()); close(player); QuestReturn.recover(player); return;
        }
        var session = SESSIONS.get(player);
        if (session == null || !session.attempt.equals(state.run().id())) {
            close(player); QuestRoom.load(player.serverLevel(), state.slot()); session = new Session(player.serverLevel(), state); SESSIONS.put(player, session);
        }
        // Entity data from an earlier attempt can arrive after its chunk. It is owned opposition,
        // not evidence for the current operation, and must not attack the newly deployed party.
        for (var mob : player.serverLevel().getEntitiesOfClass(Mob.class, QuestRoom.bounds(state.slot()).inflate(2)))
            if (owned(mob, state.owner()) && mob.getPersistentData().hasUUID(ATTEMPT) && !taggedAttempt(mob, state)) mob.discard();
        if (session.warmup-- > 0) return; // allow real entity/chunk load before deciding an identity is absent
        if (state.phase() == Phase.ENDED || state.phase() == Phase.CLEARED) { keepCompanions(player, state, false); return; }
        if (player.level().getDifficulty() == Difficulty.PEACEFUL) { interrupt(player, state, "Hostile creatures are disabled. The unfinished operation was paused."); return; }
        var level = player.serverLevel();
        for (int i = 0; i < state.run().enemies().size(); i++) {
            UUID id = state.run().enemies().get(i);
            if (state.run().defeated().contains(id)) continue;
            Entity entity = level.getEntity(id);
            if (!(entity instanceof Mob mob) || !mob.isAlive() || !taggedAttempt(mob, state) || !QuestRoom.inside(mob, state.slot())) {
                interrupt(player, state, "A hostile disappeared without a recorded death. Resume or restart the unfinished encounter; no victory was inferred."); return;
            }
            boolean waiting = state.chapter() == 4 && i / 2 > state.run().defeated().size() / 2
                    || state.chapter() == 6 && i == state.requiredEnemies() - 1 && state.run().defeated().size() < state.requiredEnemies() - 1;
            mob.setNoAi(waiting); mob.setInvulnerable(waiting);
            if (!waiting) {
                LivingEntity target = player;
                if ((state.chapter() == 2 || state.chapter() == 4) && i % 2 == 0) {
                    for (UUID actor : state.run().participants()) {
                        if (state.run().rescued().contains(actor)) continue;
                        Entity candidate = level.getEntity(actor);
                        if (candidate instanceof LivingEntity living && living.isAlive() && owned(living, state.owner())) { target = living; break; }
                    }
                }
                mob.setTarget(target);
            }
        }
        keepCompanions(player, state, true);
    }
    private static void keepCompanions(ServerPlayer player, QuestProgress state, boolean objectives) {
        QuestProgress updated = state; var level = player.serverLevel();
        for (var actor : state.actors()) {
            if (!actor.living()) continue;
            Entity entity = level.getEntity(actor.id());
            if (!(entity instanceof Mob mob) || !mob.isAlive() || !matchesActor(mob, state, actor) || !QuestRoom.inside(mob, state.slot())) {
                updated = updated.actorUnavailable(actor.id(), Status.MISSING); continue;
            }
            if (!deployed(mob, state.run().id())) deploy(mob, state, actor, state.run().id(), state.run().participants());
            // Native class routines run while a target is non-null, including
            // retained corpses. A Tanker's native taunt can also target civilian
            // companions. Clear only invalid targets of this verified actor;
            // its real hostile combat, goals and Brain remain authoritative.
            if (invalidCompanionTarget(mob, mob.getTarget(), player, state)) mob.setTarget(null);
            if (objectives && state.run().participants().contains(actor.id()) && state.run().escorted().contains(actor.id()) && !state.run().rescued().contains(actor.id())) {
                if (mob.distanceToSqr(player) < 18 * 18) {
                    if (mob.getTarget() == null || !mob.getTarget().isAlive()) mob.getNavigation().moveTo(player, 0.9);
                    if (mob.position().distanceToSqr(QuestRoom.extraction(state.slot())) < 9 && player.position().distanceToSqr(QuestRoom.extraction(state.slot())) < 36)
                        updated = updated.rescued(actor.id());
                }
            } else if (state.run().rescued().contains(actor.id()) || !state.run().participants().contains(actor.id())) {
                var camp = QuestRoom.camp(state.slot(), actor.role().ordinal());
                if (mob.position().distanceToSqr(camp) > 4 && (mob.getTarget() == null || !mob.getTarget().isAlive())) mob.getNavigation().moveTo(camp.x, camp.y, camp.z, .8);
            }
        }
        if (updated != state) { save(player, updated); if (updated.phase() == Phase.CLEARED && state.phase() != Phase.CLEARED) cleared(player); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void changeTarget(LivingChangeTargetEvent event) {
        if (event.getTargetType() != LivingChangeTargetEvent.LivingTargetType.MOB_TARGET
                || event.getNewAboutToBeSetTarget() == null || !(event.getEntity() instanceof Mob mob)
                || !(mob.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return;
        var data = mob.getPersistentData();
        if (!data.hasUUID(OWNER) || !data.contains(ROLE)) return;
        var owner = level.getServer().getPlayerList().getPlayer(data.getUUID(OWNER));
        if (owner == null) return;
        var decoded = progress(owner);
        if (decoded.isEmpty()) return;
        var state = decoded.get();
        if (!state.started() || !QuestWorldSlots.get(owner.server).owns(owner.getUUID(), state.slot())
                || !actualCompanion(mob, state)) return;
        if (invalidCompanionTarget(mob, event.getNewAboutToBeSetTarget(), owner, state)) {
            // Preserve an existing live opponent when a native taunt proposes a
            // party member. Cancellation alone would retain an already invalid
            // target, so explicitly retain only a valid existing target.
            var current = mob.getTarget();
            event.setNewAboutToBeSetTarget(invalidCompanionTarget(mob, current, owner, state) ? null : current);
        }
    }

    /**
     * Target selection alone does not prevent an already-fired native arrow
     * from striking a party member. Cancel damage only when its attributed
     * attacker is an authenticated living campaign companion and the victim
     * is the owning player or another authenticated companion in that room.
     * Hostiles share OWNER, so that tag alone must never confer protection.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventCompanionFriendlyFire(LivingIncomingDamageEvent event) {
        if (event.isCanceled() || !(event.getEntity().level() instanceof ServerLevel level)
                || !level.dimension().equals(DIMENSION)
                || !(event.getSource().getEntity() instanceof Mob attacker)
                || attacker.level() != level) return;
        var data = attacker.getPersistentData();
        if (!data.hasUUID(OWNER) || !data.contains(ROLE)) return;
        var owner = level.getServer().getPlayerList().getPlayer(data.getUUID(OWNER));
        if (owner == null || owner.level() != level || !owner.isAlive()) return;
        var decoded = progress(owner);
        if (decoded.isEmpty()) return;
        var state = decoded.get();
        if (!state.started() || state.run() == null || !QuestWorldSlots.get(owner.server).owns(owner.getUUID(), state.slot())
                || !QuestRoom.inside(owner, state.slot()) || !actualCompanion(attacker, state)) return;
        var victim = event.getEntity();
        if (victim == owner || actualCompanion(victim, state)) event.setCanceled(true);
    }

    private static boolean invalidCompanionTarget(Mob mob, LivingEntity target, ServerPlayer owner, QuestProgress state) {
        return target != null && (!target.isAlive() || target.isRemoved() || target.level() != mob.level()
                || target == owner || actualCompanion(target, state));
    }

    private static boolean actualCompanion(LivingEntity entity, QuestProgress state) {
        if (!(entity instanceof Mob mob) || !mob.isAlive() || mob.isRemoved() || !(mob.level() instanceof ServerLevel level)
                || level.getEntity(mob.getUUID()) != mob || !QuestRoom.inside(mob, state.slot())) return false;
        // Opponents share OWNER, so only the journal's exact living UUID, role
        // and native rig establish party membership. DEPLOYED may still refer
        // to the previous operation during real entity loading; the first
        // settled pass deploys that same identity and cleans any older target.
        return state.actors().stream().anyMatch(actor -> actor.living() && matchesActor(mob, state, actor));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void death(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity().level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return;
        if (event.getEntity() instanceof ServerPlayer player) {
            progress(player).ifPresent(state -> save(player, state.withdraw())); close(player); SPOKEN.remove(player); return;
        }
        var entity = event.getEntity(); var data = entity.getPersistentData();
        if (!data.hasUUID(OWNER)) return;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(data.getUUID(OWNER));
        if (owner == null || owner.level() != level) return;
        var decoded = progress(owner); if (decoded.isEmpty()) return; var state = decoded.get();
        if (!state.started() || !QuestRoom.inside(entity, state.slot())) return;
        QuestProgress next = state;
        if (state.phase() == Phase.ACTIVE && !owner.isCreative() && !owner.isSpectator() && owner.isAlive()
                && taggedAttempt(entity, state) && state.run().enemies().contains(entity.getUUID())) next = state.defeated(entity.getUUID());
        else if (state.actors().stream().anyMatch(a -> a.id().equals(entity.getUUID()) && a.living())) next = state.actorUnavailable(entity.getUUID(), Status.LOST);
        if (next != state) { save(owner, next); if (next.phase() == Phase.CLEARED && state.phase() != Phase.CLEARED) cleared(owner); }
    }
    @SubscribeEvent public static void interactBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.level().dimension().equals(DIMENSION)) return;
        event.setCanceled(true); event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isSpectator() || player.isCreative() || !player.isAlive()) return;
        var decoded = progress(player); if (decoded.isEmpty()) return; var state = decoded.get();
        if (state.phase() != Phase.ACTIVE || !QuestRoom.inside(player, state.slot()) || player.position().distanceToSqr(Vec3.atCenterOf(event.getPos())) > 36
                || !player.level().getBlockState(event.getPos()).is(Blocks.LODESTONE)) return;
        var sight = player.level().clip(new ClipContext(player.getEyePosition(), Vec3.atCenterOf(event.getPos()),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (sight.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || !sight.getBlockPos().equals(event.getPos())) return;
        for (int i = 0; i < state.requiredSites(); i++) if (event.getPos().equals(QuestRoom.site(state.slot(), i))) {
            var next = state.inspect(i);
            if (next != state) { save(player, next); QuestRoom.inspected(player.serverLevel(), state.slot(), i); player.displayClientMessage(Component.literal("Relay " + (i + 1) + " inspected."), true); if (next.phase() == Phase.CLEARED) cleared(player); }
            return;
        }
    }
    @SubscribeEvent public static void interactActor(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND || !player.level().dimension().equals(DIMENSION)) return;
        var target = event.getTarget(); if (!(target instanceof Mob mob) || !owned(target, player.getUUID()) || !target.getPersistentData().contains(ROLE)) return;
        event.setCanceled(true); event.setCancellationResult(InteractionResult.SUCCESS);
        if (!player.isAlive() || player.isSpectator() || player.isCreative() || !mob.isAlive() || mob.distanceToSqr(player) > 36 || !mob.hasLineOfSight(player)) return;
        var decoded = progress(player); if (decoded.isEmpty()) return; var state = decoded.get();
        var actor = state.actors().stream().filter(a -> a.id().equals(target.getUUID()) && a.living()).findFirst();
        if (actor.isEmpty() || !QuestRoom.inside(target, state.slot()) || state.run() == null || !deployed(mob, state.run().id())) return;
        if (state.phase() == Phase.ACTIVE && state.chapter() == 2 && state.route() == Route.RESEARCH && state.run().defeated().size() != state.requiredEnemies()) {
            player.displayClientMessage(Component.literal("Mara: Clear the threats before I cross the exposed survey route."), false); return;
        }
        SPOKEN.put(player, new Spoken(target.getUUID(), player.server.overworld().getGameTime() + 20 * 45));
        REPLAY.remove(player);
        var next = state.escort(target.getUUID()); if (next != state) save(player, next);
        if (next != state) mob.getNavigation().moveTo(player, .9);
        com.huntersandgates.story.StoryJournal.speakWithActor(player);
    }

    public static List<UUID> sceneActors(ServerPlayer player) {
        requireThread(player); var decoded = progress(player);
        if (decoded.isEmpty() || REPLAY.containsKey(player) || !player.level().dimension().equals(DIMENSION)) return List.of();
        var spoken = SPOKEN.get(player);
        boolean liveConversation = spoken != null && player.server.overworld().getGameTime() <= spoken.until;
        return decoded.get().actors().stream().filter(Actor::living).map(Actor::id)
                .filter(id -> !liveConversation || id.equals(spoken.actor)).filter(id -> {
            var entity = player.serverLevel().getEntity(id);
            return entity instanceof LivingEntity living && living.isAlive() && owned(living, player.getUUID())
                    && decoded.get().run() != null && deployed(living, decoded.get().run().id())
                    && living.distanceToSqr(player) <= 24 * 24 && living.hasLineOfSight(player);
        }).limit(4).toList();
    }
    private static CampaignCatalog.Scene currentScene(ServerPlayer player, QuestProgress state) {
        Integer archived = REPLAY.get(player);
        if (archived != null && archived >= 0 && archived < state.history().size()) {
            var scene = CampaignQuestCatalog.scene(archived, state.ending(), false);
            return new CampaignCatalog.Scene(scene.id(), scene.title() + " — archived briefing", scene.lines());
        }
        var spoken = SPOKEN.get(player);
        if (spoken != null && player.server.overworld().getGameTime() <= spoken.until && player.level().dimension().equals(DIMENSION)) {
            var actor = state.actors().stream().filter(a -> a.id().equals(spoken.actor) && a.living()).findFirst();
            var entity = player.serverLevel().getEntity(spoken.actor);
            if (actor.isPresent() && entity instanceof LivingEntity living && living.isAlive() && living.distanceToSqr(player) <= 24 * 24
                    && owned(living, player.getUUID()) && living.hasLineOfSight(player)) {
                var scene = CampaignQuestCatalog.actorScene(actor.get().role());
                String profile = NativeNpcVoices.profile(living).orElse("narrator");
                String name = living.getDisplayName().getString(); if (name.length() > 80) name = name.substring(0, 80);
                final String speaker = name;
                var lines = scene.lines().stream().map(line -> new CampaignCatalog.Line(line.id(), speaker, profile, line.text())).toList();
                return new CampaignCatalog.Scene(scene.id(), speaker, lines);
            }
        }
        return CampaignQuestCatalog.scene(state.chapter(), state.ending(), state.phase() == Phase.ENDED);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) { progress(player).ifPresent(state -> save(player, state.withdraw())); close(player); SPOKEN.remove(player); REPLAY.remove(player); LAST_ACTION.remove(player); }
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && QuestReturn.pending(player)) {
            progress(player).ifPresent(state -> save(player, state.withdraw())); close(player); QuestReturn.recover(player);
        }
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && QuestReturn.pending(player)) QuestReturn.recover(player);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        for (var entry : List.copyOf(SESSIONS.entrySet())) if (entry.getKey().getServer() == event.getServer()) { entry.getValue().close(); SESSIONS.remove(entry.getKey()); }
        LAST_ACTION.keySet().removeIf(player -> player.getServer() == event.getServer()); SPOKEN.keySet().removeIf(player -> player.getServer() == event.getServer());
        REPLAY.keySet().removeIf(player -> player.getServer() == event.getServer());
    }
    @SubscribeEvent public static void breakBlock(BlockEvent.BreakEvent event) { if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(DIMENSION)) event.setCanceled(true); }
    @SubscribeEvent public static void placeBlock(BlockEvent.EntityPlaceEvent event) { if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(DIMENSION)) event.setCanceled(true); }
    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate event) { if (event.getLevel().dimension().equals(DIMENSION)) event.getAffectedBlocks().clear(); }
    @SubscribeEvent public static void drops(LivingDropsEvent event) { if (event.getEntity().level().dimension().equals(DIMENSION) && event.getEntity().getPersistentData().hasUUID(ATTEMPT)) event.setCanceled(true); }
    @SubscribeEvent public static void experience(LivingExperienceDropEvent event) { if (event.getEntity().level().dimension().equals(DIMENSION) && event.getEntity().getPersistentData().hasUUID(ATTEMPT)) event.setDroppedExperience(0); }
    @SubscribeEvent public static void actorLoaded(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(DIMENSION) && event.getEntity() instanceof Mob mob
                && mob.getPersistentData().hasUUID(OWNER) && mob.getPersistentData().contains(ROLE)) controlEscort(mob);
    }
    @SubscribeEvent public static void actorPresentation(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof HunterEntity hunter) || hunter.level().isClientSide || !hunter.level().dimension().equals(DIMENSION)
                || !hunter.getPersistentData().hasUUID(OWNER) || !hunter.getPersistentData().contains(ROLE)) return;
        try {
            var role = Role.valueOf(hunter.getPersistentData().getString(ROLE));
            // The native Hunter procedure refreshes its rank/class label during its own tick.
            // Restore only our original actor's presentation after that procedure; no roster identity is changed.
            var name = Component.literal(role.displayName()); if (!name.equals(hunter.getCustomName())) hunter.setCustomName(name);
        } catch (IllegalArgumentException ignored) { /* Unknown actor metadata stays untouched. */ }
    }
    private static void controlEscort(Mob mob) {
        // Native FollowOwnerGoal teleports at long range. An escort requires actual navigation instead.
        if (mob instanceof HunterEntity) mob.goalSelector.removeAllGoals(goal -> goal instanceof FollowOwnerGoal || goal instanceof RandomStrollGoal);
    }
    private static boolean deployed(Entity entity, UUID attempt) {
        return entity.getPersistentData().hasUUID(DEPLOYED) && entity.getPersistentData().getUUID(DEPLOYED).equals(attempt);
    }
    private static boolean matchesActor(Mob entity, QuestProgress state, Actor actor) {
        return owned(entity, state.owner()) && entity.getUUID().equals(actor.id()) && entity.getPersistentData().getString(ROLE).equals(actor.role().name())
                && (actor.role() == Role.ARCHIVIST ? entity instanceof Villager : entity instanceof HunterEntity);
    }
    private static void deploy(Mob npc, QuestProgress state, Actor actor, UUID attempt, List<UUID> participants) {
        if (deployed(npc, attempt)) return;
        var at = participants.contains(actor.id()) ? QuestRoom.actorStart(state.slot(), actor.role().ordinal()) : QuestRoom.camp(state.slot(), actor.role().ordinal());
        npc.moveTo(at.x, at.y, at.z, 180, 0); npc.getNavigation().stop(); npc.setTarget(null); npc.setNoAi(false);
        npc.setPersistenceRequired(); controlEscort(npc); NativeNpcVoices.bind(npc, List.of(actor.role().profile()));
        npc.getPersistentData().putUUID(DEPLOYED, attempt);
    }

    private static NativeProof nativeProof(NativeStoryBridge.Snapshot facts) {
        if (!facts.available()) return NativeProof.NONE;
        if (facts.systemPlayer()) return facts.returnTrial().cleared() ? NativeProof.RETURN_TRIAL_RECORD : NativeProof.INITIAL_SYSTEM_RECORD;
        return facts.nativeTempleResolved() && !facts.nativeTempleAccepted() ? NativeProof.DECLINED_SELECTION_RECORD : NativeProof.NONE;
    }
    private static boolean owned(Entity entity, UUID owner) { var data = entity.getPersistentData(); return data.hasUUID(OWNER) && data.getUUID(OWNER).equals(owner); }
    private static boolean taggedAttempt(Entity entity, QuestProgress state) { return state.run() != null && owned(entity, state.owner()) && entity.getPersistentData().hasUUID(ATTEMPT) && entity.getPersistentData().getUUID(ATTEMPT).equals(state.run().id()); }
    private static void save(ServerPlayer player, QuestProgress state) {
        String raw = QuestCodec.write(state);
        if (!raw.equals(player.hasData(PROGRESS) ? player.getData(PROGRESS) : "")) player.setData(PROGRESS, raw);
    }
    private static void close(ServerPlayer player) { var old = SESSIONS.remove(player); if (old != null) old.close(); }
    private static void interrupt(ServerPlayer player, QuestProgress state, String message) { save(player, state.withdraw()); close(player); QuestReturn.recover(player); player.displayClientMessage(Component.literal(message), false); }
    private static void cleared(ServerPlayer player) { player.displayClientMessage(Component.literal("Expedition objectives resolved. Open Story → Campaign to record the outcome."), false); }
    private static Result result(ServerPlayer player, boolean ok, String message) { return new Result(ok, message, view(player)); }
    private static String endingName(Ending ending) { return switch (ending) { case GUARDIAN -> "the Guardian's Sanctuary"; case SEEKER -> "the Seeker's Outpost"; case VANGUARD -> "the Vanguard's Last Gate"; default -> "an unfinished crossing"; }; }
    private static void requireThread(ServerPlayer player) { if (player == null || player.getServer() == null || !player.getServer().isSameThread()) throw new IllegalStateException("Campaign access requires the owning server thread"); }
}
