package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.Snapshot;
import java.util.regex.Pattern;

/** Read counts from the existing public, server-projected overview records.
 * No extra packets, invented counts or private hunter information. If a
 * projection changes or is filtered out, omit the summary rather than guess.
 */
record SocietyDashboard(int hunters,int guilds,int biographies,int academies,int registrations,int cases){
    private static final Pattern SOCIETY=Pattern.compile("(\\d+) native Hunter identities · (\\d+) guilds");
    private static final Pattern LIFE=Pattern.compile("(\\d+) biographies · (\\d+) academy organizations");
    private static final Pattern CIVIL=Pattern.compile("(\\d+) registrations · (\\d+) recorded cases");
    static SocietyDashboard from(Snapshot snapshot){
        if(snapshot==null||!snapshot.healthy()||snapshot.page()!=com.huntersandgates.society.network.SocietyView.Page.OVERVIEW)return null;
        int[] a=pair(snapshot,"society",SOCIETY),b=pair(snapshot,"life",LIFE),c=pair(snapshot,"civil",CIVIL);
        return a==null||b==null||c==null?null:new SocietyDashboard(a[0],a[1],b[0],b[1],c[0],c[1]);
    }
    private static int[] pair(Snapshot snapshot,String id,Pattern p){
        var row=snapshot.rows().stream().filter(r->r.id().equals(id)).findFirst().orElse(null);
        if(row==null||row.lines().isEmpty())return null;
        var m=p.matcher(row.lines().getFirst());
        if(!m.matches())return null;
        try{return new int[]{Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2))};}
        catch(NumberFormatException invalid){return null;}
    }
}
