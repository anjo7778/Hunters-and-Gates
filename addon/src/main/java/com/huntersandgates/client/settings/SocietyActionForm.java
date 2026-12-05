package com.huntersandgates.client.settings;

/** Client form hints only. Server authorization, costs, validation and revisions remain authoritative. */
record SocietyActionForm(Kind kind,String prompt) {
    enum Kind { DIRECT, TEXT, OPTIONAL_TEXT, GOLD, INTEGER, CONFIRM }
    static SocietyActionForm of(String verb){
        return switch(verb){
            case "calendar_offset" -> new SocietyActionForm(Kind.TEXT,"Local offset in minutes (−840 to 840)");
            case "calendar_notice" -> new SocietyActionForm(Kind.TEXT,"notice-id MM-DD Title");
            case "calendar_holiday" -> new SocietyActionForm(Kind.TEXT,"id MM-DD shops,academy Holiday title");
            case "calendar_shops","calendar_restaurants","calendar_academy","calendar_workshops","calendar_transport" -> new SocietyActionForm(Kind.TEXT,"09:00-17:00 weekdays, or off");
            case "calendar_durations" -> new SocietyActionForm(Kind.TEXT,"Daylight night sunrise sunset minutes");
            case "calendar_preset","calendar_enable","calendar_disable","calendar_notice_remove" -> new SocietyActionForm(Kind.CONFIRM,"Review this exact calendar change before applying it to the world.");
            case "auction_open" -> new SocietyActionForm(Kind.GOLD,"Starting price (gold)");
            case "auction_bid" -> new SocietyActionForm(Kind.GOLD,"Your bid (gold)");
            case "case_fund" -> new SocietyActionForm(Kind.GOLD,"Investigation funding (gold)");
            case "tournament_fund" -> new SocietyActionForm(Kind.GOLD,"Prize funding (gold)");
            case "branch_open","standings_country" -> new SocietyActionForm(Kind.TEXT,"Full country name");
            case "career" -> new SocietyActionForm(Kind.TEXT,"Career name");
            case "mentor" -> new SocietyActionForm(Kind.TEXT,"Full instructor name");
            case "academy_assign" -> new SocietyActionForm(Kind.TEXT,"Full NPC student name");
            case "commission" -> new SocietyActionForm(Kind.TEXT,"Crafting item name or recipe ID");
            case "competition_start" -> new SocietyActionForm(Kind.TEXT,"Two Hunter names separated by /");
            case "family_year" -> new SocietyActionForm(Kind.INTEGER,"Society days per family year");
            case "tournament_frequency" -> new SocietyActionForm(Kind.INTEGER,"Tournament interval (society days)");
            case "tournament_arena_create" -> new SocietyActionForm(Kind.OPTIONAL_TEXT,"Arena name (optional)");
            case "tournament_create" -> new SocietyActionForm(Kind.TEXT,"Tournament rules");
            case "tournament_enroll" -> new SocietyActionForm(Kind.TEXT,"Hunter UUID");
            case "tournament_enroll_selected" -> new SocietyActionForm(Kind.CONFIRM,"Review this exact Hunter and event before confirming enrollment.");
            case "academy_enroll","academy_exam","academy_withdraw" -> new SocietyActionForm(Kind.CONFIRM,"Review the exact personal academy course before confirming.");
            case "accept_offer" -> new SocietyActionForm(Kind.CONFIRM,"Review this exact server quote before payment.");
            case "branch_open_region" -> new SocietyActionForm(Kind.CONFIRM,"Review the exact regional office and its native guild costs.");
            case "guild_grade_member","guild_grade_officer","guild_grade_vice_master" -> new SocietyActionForm(Kind.CONFIRM,"Review this exact native administrative grade change.");
            case "branch_close" -> new SocietyActionForm(Kind.CONFIRM,"Close this regional office and withdraw unaccepted recruitment offers?");
            default -> new SocietyActionForm(Kind.DIRECT,"");
        };
    }
    boolean hasInput(){return kind==Kind.TEXT||kind==Kind.OPTIONAL_TEXT||kind==Kind.GOLD||kind==Kind.INTEGER;}
    boolean valid(String raw){
        if(!hasInput())return true;
        String value=raw.strip();
        if(value.length()>128||value.isEmpty()&&kind!=Kind.OPTIONAL_TEXT)return false;
        try{
            if(kind==Kind.GOLD)return Long.parseLong(value)>0;
            if(kind==Kind.INTEGER)return Integer.parseInt(value)>=0;
        }catch(NumberFormatException invalid){return false;}
        return true;
    }
}
