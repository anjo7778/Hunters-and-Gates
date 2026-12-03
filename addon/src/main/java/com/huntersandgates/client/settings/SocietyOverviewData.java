package com.huntersandgates.client.settings;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Only stable public summary records from one authorized overview response. */
record SocietyOverviewData(long day,List<Entry> summaries,List<Entry> notices,List<Metric> metrics) {
    private static final List<String> SUMMARY_IDS=List.of("society","life","civil");
    private static final List<String> NOTICE_IDS=List.of("work","registry-capacity");
    private static final Pattern SOCIETY=Pattern.compile("(\\d+) native Hunter identities · (\\d+) guilds");
    private static final Pattern LIFE=Pattern.compile("(\\d+) biographies · (\\d+) academy organizations");
    private static final Pattern CIVIC=Pattern.compile("(\\d+) registrations · (\\d+) recorded cases");
    record Entry(String id,String title,List<String> lines){
        Entry { lines=List.copyOf(lines); }
    }
    record Metric(String label,int value,int icon){
        String display(){return String.format(Locale.ROOT,"%,d",value);}
    }
    SocietyOverviewData {
        summaries=List.copyOf(summaries);notices=List.copyOf(notices);metrics=List.copyOf(metrics);
    }
    static SocietyOverviewData from(long day,List<Entry> rows){
        var summaries=select(rows,SUMMARY_IDS);var notices=select(rows,NOTICE_IDS);
        var metrics=new ArrayList<Metric>();
        pair(summaries,"society",SOCIETY,"Native identities",1,"Guilds",0,metrics);
        pair(summaries,"life",LIFE,"Biographies",1,"Academies",2,metrics);
        pair(summaries,"civil",CIVIC,"Registrations",5,"Recorded cases",5,metrics);
        return new SocietyOverviewData(day,summaries,notices,metrics);
    }
    private static List<Entry> select(List<Entry> rows,List<String> ids){
        var result=new ArrayList<Entry>();
        for(String id:ids){
            var matches=rows.stream().filter(row->id.equals(row.id())).toList();
            if(matches.size()==1&&!matches.getFirst().lines().isEmpty())result.add(matches.getFirst());
        }
        return result;
    }
    private static void pair(List<Entry> rows,String id,Pattern pattern,String first,int firstIcon,String second,int secondIcon,List<Metric> result){
        var row=rows.stream().filter(r->id.equals(r.id())).findFirst().orElse(null);
        if(row==null)return;
        var match=pattern.matcher(row.lines().getFirst());
        if(!match.matches())return;
        try{
            int a=Integer.parseInt(match.group(1)),b=Integer.parseInt(match.group(2));
            result.add(new Metric(first,a,firstIcon));result.add(new Metric(second,b,secondIcon));
        }catch(NumberFormatException ignored){/* Unrecognized projection: show only the original text. */}
    }
    boolean includes(String id){return summaries.stream().anyMatch(r->r.id().equals(id))||notices.stream().anyMatch(r->r.id().equals(id));}
    boolean hasCoreRecords(){return summaries.size()==SUMMARY_IDS.size()&&includes("work");}
    boolean showMetricGrid(int width,int height){return metrics.size()==6&&width>=360&&height>=232;}
}
