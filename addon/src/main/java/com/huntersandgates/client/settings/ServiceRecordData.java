package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.Objects;

/** Read-only selection from exactly one authenticated Services page. */
record ServiceRecordData(Snapshot source,Row record,Kind kind) {
    enum Kind { PROVIDER, WORK_ORDER, QUOTE, CONTRACT, INSURANCE }
    static Kind kind(Row row){
        if(row==null)return null;
        return switch(row.card()){
            case Provider ignored -> Kind.PROVIDER;
            case WorkProgress ignored -> Kind.WORK_ORDER;
            case QuotePreview ignored -> Kind.QUOTE;
            case ServiceContract ignored -> Kind.CONTRACT;
            case Plain ignored -> row.id().equals("insurance")&&row.actions().stream().anyMatch(a->a.verb().equals("insurance"))?Kind.INSURANCE:null;
            default -> null;
        };
    }
    static boolean supports(Snapshot source,Row row){
        return source!=null&&source.healthy()&&source.page()==Page.SERVICES&&row!=null&&kind(row)!=null
                &&source.rows().contains(row)&&source.rows().stream().filter(r->r.id().equals(row.id())).count()==1;
    }
    static ServiceRecordData from(Snapshot source,Row row){
        if(!supports(source,row))throw new IllegalArgumentException("Service record is not uniquely authorized");
        return new ServiceRecordData(source,row,kind(row));
    }
    ServiceRecordData {
        Objects.requireNonNull(source);Objects.requireNonNull(record);Objects.requireNonNull(kind);
        if(!supports(source,record)||kind(record)!=kind)throw new IllegalArgumentException("Invalid service record selection");
    }
    boolean current(Snapshot snapshot,boolean pending){
        return !pending&&source==snapshot&&snapshot.healthy();
    }
    boolean offers(Action action){
        return action!=null&&record.actions().contains(action);
    }
}
