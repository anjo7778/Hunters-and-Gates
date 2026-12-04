package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.Page;
import com.huntersandgates.society.network.SocietyView.Row;

/** Presentation only: the public server projection remains authoritative. */
record SocietyCardStyle(String category,int icon,int accent,String title,String rank,boolean emphasizeFirstLine) {
    static SocietyCardStyle from(Page page,Row row){
        String title=row.title();
        if(row.actions().stream().anyMatch(a->a.verb().equals("accept_offer")))
            return new SocietyCardStyle("SERVICE QUOTE",4,CivicStyle.WARNING,title,"",true);
        if(row.card() instanceof com.huntersandgates.society.network.SocietyView.Crisis crisis)
            return style("REGIONAL INCIDENT",5,crisis.phase()==com.huntersandgates.society.network.SocietyView.CrisisPhase.RESOLVED
                    ?CivicStyle.GOOD:CivicStyle.WARNING,title,true);
        if(row.card() instanceof com.huntersandgates.society.network.SocietyView.NewsArticle article)
            return style(article.kind()==com.huntersandgates.society.network.SocietyView.ArticleKind.MEMORIAL?"RECORDED MEMORIAL":
                    article.verified()?"VERIFIED REPORT":"UNVERIFIED REPORT",6,article.verified()?CivicStyle.ACCENT:CivicStyle.MUTED,title,true);
        return switch(page){
            case HUNTERS -> hunter(title);
            case ACADEMY -> style(row.card() instanceof com.huntersandgates.society.network.SocietyView.PlayerAcademy?"PERSONAL QUALIFICATIONS":"ACADEMY / TRAINING",2,CivicStyle.ACCENT,title,false);
            case MARKET -> row.id().equals("proceeds")
                    ? style("MARKET PAYMENTS",3,CivicStyle.WARNING,title,true)
                    : row.actions().stream().anyMatch(a->a.verb().equals("lot_claim"))
                    ? style("WAREHOUSE",3,CivicStyle.GOOD,title,false)
                    : row.id().equals("fixed-listing")||row.lines().stream().anyMatch(line->line.startsWith("Fixed price · "))
                    ? style("FIXED PRICE",3,CivicStyle.ACCENT,title,true)
                    : style("MARKET LISTING",3,CivicStyle.WARNING,title,true);
            case SERVICES -> style(serviceCategory(row),4,CivicStyle.GOOD,title,true);
            case ASSOCIATION -> style(associationCategory(row),5,row.id().startsWith("outbreak-")?CivicStyle.WARNING:CivicStyle.ACCENT,title,true);
            case NEWS -> style(row.id().startsWith("board-")||row.id().equals("standings")?"STANDINGS":
                    row.id().startsWith("memorial-")?"MEMORIAL":"PUBLIC REPORT",6,CivicStyle.ACCENT,title,false);
            case SETTINGS -> style("WORLD POLICY",7,CivicStyle.MUTED,title,false);
            case TOURNAMENTS -> style(row.id().startsWith("standing_") || row.id().startsWith("guild_") ? "TOURNAMENT STANDINGS" :
                    !row.id().equals("tournament_setup") && row.actions().stream().anyMatch(a -> a.verb().equals("tournament_create"))
                            ? "TOURNAMENT ARENA" : "TOURNAMENT CIRCUIT",9,CivicStyle.WARNING,title,true);
            case OVERVIEW -> style(title.startsWith("Guild · ")?"GUILD DIRECTORY":row.id().contains("/")?"REGIONAL OFFICE":"SOCIETY DIRECTORY",10,CivicStyle.ACCENT,title,true);
        };
    }
    private static boolean has(Row row,String... verbs){
        return row.actions().stream().anyMatch(a->java.util.Arrays.asList(verbs).contains(a.verb()));
    }
    private static String serviceCategory(Row row){
        if(row.card() instanceof com.huntersandgates.society.network.SocietyView.Provider provider)
            return provider.profession().replace('_',' ').toUpperCase(java.util.Locale.ROOT);
        if(row.card() instanceof com.huntersandgates.society.network.SocietyView.WorkProgress)return "WORK ORDER";
        if(row.card() instanceof com.huntersandgates.society.network.SocietyView.ServiceContract contract)
            return contract.kind().name()+" CONTRACT";
        if(row.id().equals("insurance"))return "INSURANCE";
        if(has(row,"repair","commission"))return "BLACKSMITHING";
        if(has(row,"enchant"))return "ENCHANTING";
        if(has(row,"brew"))return "ALCHEMY";
        if(has(row,"manager","sponsor"))return "MANAGEMENT / SPONSORSHIP";
        if(has(row,"security"))return "SECURITY / ESCORT";
        if(has(row,"order_claim","order_cancel"))return "WORK ORDER";
        if(has(row,"contract_cancel")||row.title().startsWith("Your "))return "SERVICE CONTRACT";
        return "SERVICE RECORD";
    }
    private static String associationCategory(Row row){
        if(row.id().equals("license"))return "HUNTER LICENSE";
        if(row.id().startsWith("outbreak-"))return "EMERGENCY / OUTBREAK";
        if(row.id().startsWith("office-"))return "DEPARTMENT";
        if(row.id().startsWith("council-")||row.id().startsWith("decision-"))return "NATIONAL COUNCIL";
        if(row.id().startsWith("sanction-")||has(row,"case_resolve","case_dismiss","case_fund","case_bribe","case_refund"))return "CASE / ENFORCEMENT";
        return "ASSOCIATION RECORD";
    }
    private static SocietyCardStyle style(String category,int icon,int accent,String title,boolean emphasize){
        return new SocietyCardStyle(category,icon,accent,title,"",emphasize);
    }
    private static SocietyCardStyle hunter(String title){
        int end=title.indexOf("] ");
        if(title.startsWith("[")&&end>1&&end<=17){
            String rank=title.substring(1,end);
            if(rank.matches("[A-Za-z0-9_+ -]{1,16}")&&end+2<title.length())
                return new SocietyCardStyle("HUNTER PROFILE",1,CivicStyle.ACCENT,title.substring(end+2),rank,true);
        }
        return style("HUNTER PROFILE",1,CivicStyle.ACCENT,title,true);
    }
}
