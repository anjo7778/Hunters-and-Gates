package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.Page;
import com.huntersandgates.society.network.SocietyView.Row;

/** Presentation only: the public server projection remains authoritative. */
record SocietyCardStyle(String category,int icon,int accent,String title,String rank,boolean emphasizeFirstLine) {
    static SocietyCardStyle from(Page page,Row row){
        String title=row.title();
        if(row.actions().stream().anyMatch(a->a.verb().equals("accept_offer")))
            return new SocietyCardStyle("SERVICE QUOTE",4,CivicStyle.WARNING,title,"",true);
        return switch(page){
            case HUNTERS -> hunter(title);
            case ACADEMY -> style("ACADEMY / TRAINING",2,CivicStyle.ACCENT,title,false);
            case MARKET -> row.id().equals("proceeds")
                    ? style("MARKET PAYMENTS",3,CivicStyle.WARNING,title,true)
                    : row.actions().stream().anyMatch(a->a.verb().equals("lot_claim"))
                    ? style("WAREHOUSE",3,CivicStyle.GOOD,title,false)
                    : row.id().equals("fixed-listing")||row.lines().stream().anyMatch(line->line.startsWith("Fixed price · "))
                    ? style("FIXED PRICE",3,CivicStyle.ACCENT,title,true)
                    : style("MARKET LISTING",3,CivicStyle.WARNING,title,true);
            case SERVICES -> style(row.id().equals("insurance")?"INSURANCE":"SERVICE RECORD",4,CivicStyle.GOOD,title,true);
            case ASSOCIATION -> style(row.id().equals("license")?"HUNTER LICENSE":"ASSOCIATION RECORD",5,CivicStyle.ACCENT,title,true);
            case NEWS -> style(row.id().startsWith("board-")||row.id().equals("standings")?"STANDINGS":
                    row.id().startsWith("memorial-")?"MEMORIAL":"PUBLIC REPORT",6,CivicStyle.ACCENT,title,false);
            case SETTINGS -> style("WORLD POLICY",7,CivicStyle.MUTED,title,false);
            case TOURNAMENTS -> style(row.id().startsWith("standing_") || row.id().startsWith("guild_") ? "TOURNAMENT STANDINGS" :
                    !row.id().equals("tournament_setup") && row.actions().stream().anyMatch(a -> a.verb().equals("tournament_create"))
                            ? "TOURNAMENT ARENA" : "TOURNAMENT CIRCUIT",9,CivicStyle.WARNING,title,true);
            case OVERVIEW -> style("SOCIETY DIRECTORY",10,CivicStyle.ACCENT,title,true);
        };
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
