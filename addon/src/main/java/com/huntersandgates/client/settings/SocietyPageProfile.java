package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.Page;

/** Page-specific orientation from the current authoritative public record surfaces. */
record SocietyPageProfile(String heading,String inspector,String search,String summary,String description,String emptyHint,int icon) {
    static SocietyPageProfile of(Page page){
        return switch(page){
            case OVERVIEW -> new SocietyPageProfile("SOCIETY & GUILDS","ORGANIZATION DETAILS","Search guilds and society","Guilds and regional offices","Society overview, guild leadership and regional offices","No matching organizations. Clear the search or refresh.",0);
            case HUNTERS -> new SocietyPageProfile("HUNTER DIRECTORY","HUNTER DOSSIER","Search public Hunters","Public identities and careers","Public Hunter profiles, careers and available interactions","No matching disclosed Hunters. Try a different name.",1);
            case ACADEMY -> new SocietyPageProfile("ACADEMY NETWORK","ACADEMY DETAILS","Search academies","Instruction and training","Academies, instructors and recorded lessons","No matching academies. Available instructors develop through society.",2);
            case MARKET -> new SocietyPageProfile("AUCTIONS & EXCHANGE","LISTING DETAILS","Search items and auctions","Escrow and collections","Native auctions, funded bids and warehouse collections","No matching listings. Try a different item or refresh.",3);
            case SERVICES -> new SocietyPageProfile("SPECIALIST SERVICES","SERVICE DETAILS","Search specialists and contracts","Quotes and work orders","Professionals, insurance, quotes and actual working orders","No matching providers or contracts. Clear the search.",4);
            case ASSOCIATION -> new SocietyPageProfile("ASSOCIATION COMMAND","PUBLIC CASE DETAILS","Search licenses and cases","Licensing and emergency response","Licenses, departments, cases, councils and witnessed emergencies","No matching public or authorized Association records.",5);
            case NEWS -> new SocietyPageProfile("WORLD NEWS & HISTORY","REPORT DETAILS","Search news and achievements","Disclosed world events","Public reports, historical records and achievement standings","No matching reports. News follows recorded world events.",6);
            case SETTINGS -> new SocietyPageProfile("LAWS & POLICIES","POLICY DETAILS","Search policies and countries","Public law and owner controls","National laws, recognition and owner-authorized settings","No matching policy records. Clear the search.",7);
            case TOURNAMENTS -> new SocietyPageProfile("TOURNAMENT CIRCUIT","COMPETITION DETAILS","Search events and arenas","Events and standings","Arena management, rules, entry and actual results","No matching tournament records. Clear the search.",9);
        };
    }
}
