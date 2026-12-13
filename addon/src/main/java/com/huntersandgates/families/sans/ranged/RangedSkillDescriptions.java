package com.huntersandgates.families.sans.ranged;

import java.util.Optional;

/** Read-only descriptions for the adopted ranged presentation. Stable native
 * names, definitions, costs, learned records and legacy worlds stay original. */
public final class RangedSkillDescriptions {
    public record Text(String summary,String detail) {}
    private RangedSkillDescriptions() {}
    public static Optional<Text> forRoot(String id){
        if(id==null||RangedLegacyRoutes.nativeShadowOwned(id))return Optional.empty();
        return RangedLegacyRoutes.route(id).map(route->switch(route.destination()){
            case GASTER_DOMINION -> new Text("Deploy charged Gaster attacks with your chosen formation.",
                    "Choose Standard or Titan, formation, firing pattern and output through the Power Wheel. Temporary and sustained blasters share your earned capacity. Every attack costs mana; sustained groups also pay upkeep. Charged aim stays committed, walls block fire, and friendly targets are protected.");
            case BONE_DOMINION -> new Text("Control the battlefield with paid offensive bone patterns.",
                    "Choose adaptive patterns or a manual barrage, eruption, wave, prison or orbit. White bones damage on contact, blue punish movement, and orange punish staying still. Patterns share your earned bone capacity and respect walls. Bones provide attacks and control, not a protective shield.");
            case SOUL_GRAVITY -> new Text("Choose Gravity Well, Crush, Repulsion or directed Soul Grip.",
                    "Manipulate visible hostile targets within loaded space. Strength, target count and duration affect mana cost; actual soul resistance and control fatigue limit the result. Gravity never grants permanent immobilization, block destruction or another character's movement authority.");
            case SHORTCUT -> new Text("Move to a safe nearby position or aim a precise Shortcut.",
                    "Tap for directional movement or hold to aim a precise destination. The route must be loaded, clear and legal in your current world. Earned development increases reach. Each successful movement pays mana and recovery; it grants no invulnerability or passage through locked dimensions.");
            case AUTOMATIC_EVASION -> new Text("Spend mana to evade a perceived attack when a safe route exists.",
                    "Automatic defense or the emergency input can request a real sidestep, dash or short teleport. Perception, actual attack geometry, collision, recovery, fatigue and available mana decide whether it succeeds. Several simultaneous threats must have one safe solution; an impossible dodge leaves you vulnerable.");
            case MANIFESTATION -> new Text("Become Judgment Incarnate through a paid sustained Manifestation.",
                    "Earn Monarch mastery through the Association route or complete the original Judgment Job for Low Manifestation. Partial Authority unlocks Medium. Complete Authority unlocks Full. Paid intensity improves attacks, shared capacity, control resistance and charge timing. It protects your emergency mana reserve and ends or reduces intensity when upkeep cannot be funded.");
            case KARMA -> new Text("Your useful paid attacks leave finite, decaying Karma on hostile targets.",
                    "Marks come from actual damage and observed hostile action. They have per-target limits, do not multiply without bound through overlapping attacks, and decay when unused. After earning Complete Authority, Final Verdict can consume a target's marks once.");
            case JUDGMENT_HALL -> new Text("Sustain a bounded Judgment territory with earned Authority.",
                    "Earn Complete Authority through the Association route or return with original trial Authority, then activate an anchored territory around a safe loaded position. It supports paid control and attacks against valid hostiles inside its bounds. The territory costs activation mana and upkeep, can be left, and creates neither passive unavoidable damage nor a physical portal.");
            case GATE_OF_JUDGMENT -> new Text("Release a finite coordinated sequence of paid blasters and bones.",
                    "Earn Partial Authority first. A Gate coordinates the original Gaster and Bone techniques within your shared capacity and current mana budget. Its attacks still require legal targets, clear geometry and individual payment. The magical gateways cannot be entered.");
            case FINAL_VERDICT -> new Text("Consume earned Karma once for a resisted Judgment strike.",
                    "Earn Complete Authority through useful paid dungeon techniques and a qualifying boss clear. Mark a visible hostile with real attacks, then pay Final Verdict's high mana cost and brief charge. The strike consumes only that target's available Karma and respects native resistance. It is not instant death; the original two-minute recovery still applies.");
            case LEVITATION -> new Text("Use paid personal flight above nearby loaded ground.",
                    "Earn Expert Association mastery or complete the original Judgment Job, then learn this skill. Toggle flight, then use normal movement, ascend, descend and sprint controls. Earned development increases bounded hover height and speed. Activation prepays one second; each further second needs actual mana while protecting your reserve. Ending flight restores ordinary falling and collision.");
            case ARCHIVE -> new Text("This historical skill is not an active ranged action.",
                    "Your earned history is retained. Use the consolidated Gaster, Bones, Gravity, mobility and Authority controls for current ranged combat. This old name does not grant a shield, army, construct, healing source or additional cast.");
        });
    }
}
