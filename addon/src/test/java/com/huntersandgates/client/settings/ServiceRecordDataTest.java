package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ServiceRecordDataTest {
    private static final Action ACCEPT=new Action("accept_offer","Accept service","Review exact price");
    private static final Row QUOTE=new Row("quote","Quote",List.of("Native terms"),List.of(ACCEPT),new QuotePreview(350,7,null,null,false));
    private static Snapshot snapshot(Page page,boolean healthy,List<Row> rows){
        return new Snapshot(page,0,rows.size(),2,5,healthy,false,"loaded","",rows);
    }
    @Test void selectsOnlyActualUniqueAuthorizedServiceRecords(){
        var s=snapshot(Page.SERVICES,true,List.of(QUOTE));
        var selected=ServiceRecordData.from(s,QUOTE);
        assertEquals(ServiceRecordData.Kind.QUOTE,selected.kind());
        assertTrue(selected.current(s,false));
        assertFalse(selected.current(s,true));
        assertFalse(selected.current(snapshot(Page.SERVICES,true,List.of(QUOTE)),false));
        assertTrue(selected.offers(ACCEPT));
        assertFalse(selected.offers(new Action("contract_cancel","Cancel","")));
        assertThrows(IllegalArgumentException.class,()->ServiceRecordData.from(snapshot(Page.MARKET,true,List.of(QUOTE)),QUOTE));
        assertThrows(IllegalArgumentException.class,()->ServiceRecordData.from(snapshot(Page.SERVICES,false,List.of(QUOTE)),QUOTE));
        assertThrows(IllegalArgumentException.class,()->ServiceRecordData.from(snapshot(Page.SERVICES,true,List.of(QUOTE,QUOTE)),QUOTE));
        assertThrows(IllegalArgumentException.class,()->ServiceRecordData.from(snapshot(Page.SERVICES,true,List.of()),QUOTE));
    }
    @Test void classificationsDoNotGuessFromTitlesAndContractBoundsRejectMalformedTerms(){
        var contract=new Row("contract","Any title",List.of(),List.of(),new ServiceContract(ServiceKind.INSURANCE,ServiceStatus.ACTIVE,12,0));
        assertEquals(ServiceRecordData.Kind.CONTRACT,ServiceRecordData.kind(contract));
        assertNull(ServiceRecordData.kind(new Row("contract","Your contract",List.of(),List.of())));
        assertEquals(ServiceRecordData.Kind.PROVIDER,ServiceRecordData.kind(new Row("provider","Any",List.of(),List.of(),new Provider("BLACKSMITH"))));
        assertEquals(ServiceRecordData.Kind.WORK_ORDER,ServiceRecordData.kind(new Row("order","Any",List.of(),List.of(),new WorkProgress(1,2))));
        assertEquals(ServiceRecordData.Kind.INSURANCE,ServiceRecordData.kind(new Row("insurance","Any",List.of(),List.of(new Action("insurance","Review","")))));
        assertThrows(IllegalArgumentException.class,()->new ServiceContract(ServiceKind.INSURANCE,ServiceStatus.ACTIVE,-1,0));
        assertThrows(IllegalArgumentException.class,()->new ServiceContract(ServiceKind.SECURITY,ServiceStatus.ACTIVE,2,-1));
    }
}
