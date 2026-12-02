package com.huntersandgates.client.settings;

import com.huntersandgates.policy.PowerPolicy.Availability;
import com.huntersandgates.policy.PowerPolicy.FamilyRule;
import com.huntersandgates.policy.PowerPolicy.Rarity;
import com.huntersandgates.policy.network.PowerPolicyNetwork.FamilyInfo;

/** A conservative explanation of the configured policy for new claims, not a server authorization. */
final class AvailabilityPresentation {
    private AvailabilityPresentation(){}
    static int itemHeight(boolean dense){return dense?66:84;}
    static int captionY(boolean dense){return dense?27:45;}
    static int statusY(boolean dense){return dense?40:58;}
    record Claim(String label,int color){}
    static int color(Availability availability){
        return switch(availability){
            case SHARED -> CivicStyle.GOOD;
            case UNIQUE -> CivicStyle.ACCENT;
            case PLAYER_EXCLUSIVE -> CivicStyle.WARNING;
            case DISABLED -> CivicStyle.DANGER;
        };
    }
    static Claim claim(FamilyInfo info,FamilyRule rule,boolean npc,int knownHolders,boolean legacyBlocked){
        if(!info.implemented()||(npc?!info.npcUse():!info.playerUse()))
            return new Claim("Kit unavailable",CivicStyle.MUTED);
        if(rule.availability()==Availability.DISABLED)return new Claim("Disabled",CivicStyle.DANGER);
        if(npc&&rule.availability()==Availability.PLAYER_EXCLUSIVE)
            return new Claim("Player only",CivicStyle.WARNING);
        if(rule.availability()==Availability.UNIQUE){
            if(legacyBlocked)return new Claim("Index pending",CivicStyle.WARNING);
            if(knownHolders>0)return new Claim("Claimed",CivicStyle.WARNING);
            if(rule.reservePlayer())return new Claim(npc?"Owner only":"Owner reserved",CivicStyle.WARNING);
        }
        if(npc&&(info.restricted()||rule.rarity()==Rarity.RESTRICTED)&&!rule.npcOptIn())
            return new Claim("Opt-in required",CivicStyle.WARNING);
        return new Claim("Policy permits",CivicStyle.GOOD);
    }
}
