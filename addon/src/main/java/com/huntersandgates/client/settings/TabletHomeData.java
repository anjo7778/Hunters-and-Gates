package com.huntersandgates.client.settings;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.network.SocietyView;
import java.util.List;

/** Client projection of authenticated country and News snapshots, with no fabricated records. */
final class TabletHomeData {
    record Identity(String nationality,String residence,String city){}
    private TabletHomeData(){}
    static Identity identity(CountryServer.Snapshot snapshot){
        if(snapshot==null||!snapshot.healthy()||snapshot.player()==null)return null;
        var player=snapshot.player();
        var nation=snapshot.countries().stream().filter(c->c.id()==player.nationality()).findFirst().orElse(null);
        var home=snapshot.countries().stream().filter(c->c.id()==player.residence()).findFirst().orElse(null);
        if(nation==null||home==null)return null;
        var city=home.cities().stream().filter(c->c.id()==player.city()).findFirst().orElse(null);
        return new Identity(nation.name(),home.name(),city==null?"Not recorded":city.name());
    }
    static List<SocietyView.Row> publicReports(SocietyView.Snapshot snapshot){
        if(snapshot==null||!snapshot.healthy()||snapshot.page()!=SocietyView.Page.NEWS)return List.of();
        // NEWS also contains private service offers, competition summaries,
        // standings and memorials. The portal marks its actual news rows with
        // a report verification suffix; do not relabel any other row as news.
        return snapshot.rows().stream().filter(row->row.actions().isEmpty()&&row.lines().size()==2
                &&(row.lines().getLast().endsWith(" · verified report")
                ||row.lines().getLast().endsWith(" · unverified report"))).limit(3).toList();
    }
}
