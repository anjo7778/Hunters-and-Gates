package com.huntersandgates.story.quest;

import com.huntersandgates.story.campaign.CampaignCatalog;
import java.util.List;

/** Original, executable expedition chapters. Lines have stable identities for packaged speech. */
public final class CampaignQuestCatalog {
    public record Chapter(String id, String title, String objective, String instructions, int enemies, int sites) {}
    private static final List<Chapter> CHAPTERS = List.of(
            new Chapter("first_gates", "The First Gates", "Secure the expedition landing and inspect its relay.",
                    "Defeat the hostile creatures, then right-click the marked lodestone. This original expedition does not count as a native dungeon victory.", 3, 1),
            new Chapter("architect", "The Architect", "Recover the boundary record after your native temple decision.",
                    "Current native System access opens the expedition; the later return trial remains an optional separate journey. A recorded native decline opens a mortal investigation. Defeat the record guardians and inspect both relays.", 3, 2),
            new Chapter("abnormal_gates", "Abnormal Gates", "Find Mara Vale and bring the expedition's evidence home.",
                    "Right-click Mara to ask her to follow. Walk with her to the green extraction pad. Hostiles can kill her; a real loss changes the later expedition. Inspect every marked relay.", 4, 2),
            new Chapter("forgotten_realms", "The Forgotten Realms", "Survey the ruins and recover Ivo Ren's expedition.",
                    "Visit the three physical relays. Speak to Ivo and escort him to the green extraction pad while clearing the ruins. Discoveries and survival are recorded separately.", 4, 3),
            new Chapter("national_catastrophes", "National Catastrophes", "Contain a breach before it can reach the populated world.",
                    "Defend Sera Holt and the surviving expedition members. Escort them to the green pad and shut both breach relays. This is a real local containment operation; it does not invent casualties or a national crisis elsewhere.", 6, 2),
            new Chapter("dimensional_war", "The Dimensional War", "Hold the contested crossing for your chosen expedition faction.",
                    "The Wardens provide a protected route. The Seekers require another survey under heavier opposition. Defeat the crossing force and inspect your faction's relays; your allegiance changes the physical operation.", 6, 3),
            new Chapter("beyond_divinity", "Beyond Divinity", "Decide the crossing's future and finish the final operation.",
                    "Choose a sealed sanctuary, a research outpost, or a destroyed crossing. Then complete the matching physical objectives and defeat the Threshold Sentinel. This ending grants no native rank, System access, or God qualification.", 7, 3));

    private static final List<CampaignCatalog.Scene> SCENES = List.of(
            scene("quest_first_gates", "The First Gates",
                    "The road back still leads to an ordinary city. Keep that road open for the people who cannot cross a Gate.",
                    "This landing is our first foothold. Clear the creatures around it and examine the relay before anyone follows."),
            scene("quest_architect", "The Architect",
                    "The temple keeps its own account of your decision. This expedition will not rewrite it.",
                    "Beyond that decision, a damaged record points toward a crossing that was never meant to stay open. Recover what remains."),
            scene("quest_abnormal_gates", "Abnormal Gates",
                    "Mara Vale's expedition sent one warning before its signal failed. The creatures beyond the landing do not belong together.",
                    "Choose what you will protect first. A surviving witness and a complete survey can lead to different futures."),
            scene("quest_forgotten_realms", "The Forgotten Realms",
                    "The ruins were built around a crossing, not around a throne. Their makers expected strangers to arrive.",
                    "Ivo Ren went ahead to read the surviving relays. Bring back the discoveries, and bring back the person who found them if you can."),
            scene("quest_national_catastrophes", "National Catastrophes",
                    "A breach here could become a disaster beyond the Gate. The streets behind us are still full of people going about their lives.",
                    "Sera Holt is holding the extraction route. Shut the relays, protect the expedition, and keep this danger from reaching the city."),
            scene("quest_dimensional_war", "The Dimensional War",
                    "The Wardens want a boundary that can hold. The Seekers want enough knowledge to know what lies beyond it.",
                    "Choose the expedition you will stand beside. The crossing ahead is contested, and your choice changes the ground you will have to hold."),
            scene("quest_beyond_divinity", "Beyond Divinity",
                    "The Sentinel guards a crossing that has outlived its purpose. What replaces it is now your responsibility.",
                    "You can seal a sanctuary, preserve a place for careful research, or leave no crossing for the next army. Earn that ending here."),
            scene("ending_guardian", "The Guardian's Sanctuary",
                    "The crossing is sealed. The sanctuary remains as a place to remember those who returned and those who did not.",
                    "Your expedition has ended. Beyond this place, the world continues, and your power remains the power you actually earned."),
            scene("ending_seeker", "The Seeker's Outpost",
                    "The crossing has become an outpost for observation. Its light is contained behind a boundary your expedition can defend.",
                    "There will be more questions. Your record begins with the discoveries you brought home and the people who survived to study them."),
            scene("ending_vanguard", "The Vanguard's Last Gate",
                    "The crossing is gone. Broken stone marks the place where another invasion might have begun.",
                    "You chose a clear boundary, and paid for it through the operation you completed. The living will decide what to build beyond it."),
            actorScene("npc_mara", "Mara Vale", "expedition_lead",
                    "I can still walk. Keep me in sight, and I will follow you to the extraction pad.",
                    "Whatever you found here, make sure someone gets home to explain it."),
            actorScene("npc_ivo", "Ivo Ren", "association",
                    "The relays preserve fragments of a much older route. Inspect them before we leave.",
                    "I will follow when you are ready. A discovery is only useful if we survive to read it."),
            actorScene("npc_sera", "Sera Holt", "expedition_lead",
                    "The extraction pad is our rally point. Keep the survivors together and clear a path.",
                    "We hold this breach here so the people beyond it can keep living their lives."));

    private CampaignQuestCatalog() {}
    public static List<Chapter> chapters() { return CHAPTERS; }
    public static Chapter chapter(int index) { return CHAPTERS.get(index); }
    public static List<CampaignCatalog.Scene> scenes() { return SCENES; }
    public static CampaignCatalog.Scene actorScene(QuestProgress.Role role) {
        return SCENES.get(switch (role) { case SCOUT -> 10; case ARCHIVIST -> 11; case WARDEN -> 12; });
    }
    public static CampaignCatalog.Scene scene(int chapter, QuestProgress.Ending ending, boolean ended) {
        if (ended) return SCENES.get(switch (ending) { case GUARDIAN -> 7; case SEEKER -> 8; case VANGUARD -> 9; default -> 6; });
        return SCENES.get(chapter);
    }
    private static CampaignCatalog.Scene scene(String id, String title, String... text) {
        var lines = new java.util.ArrayList<CampaignCatalog.Line>();
        for (int i = 0; i < text.length; i++) lines.add(new CampaignCatalog.Line(id + "_" + (i + 1), "Journal", "narrator", text[i]));
        return new CampaignCatalog.Scene(id, title, lines);
    }
    private static CampaignCatalog.Scene actorScene(String id, String speaker, String profile, String... text) {
        var lines = new java.util.ArrayList<CampaignCatalog.Line>();
        for (int i = 0; i < text.length; i++) lines.add(new CampaignCatalog.Line(id + "_" + (i + 1), speaker, profile, text[i]));
        return new CampaignCatalog.Scene(id, speaker, lines);
    }
}
