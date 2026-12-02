package com.huntersandgates.families.sans;

import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.UUID;
import static com.huntersandgates.families.sans.OsteoforgeSwitchLedger.*;

/** Synthetic provider verifies transaction logic, not real WoM mechanics. */
public final class OsteoforgeSwitchLedgerChecks {
    private static int checks;
    private static void check(boolean yes){if(!yes)throw new AssertionError("Check "+checks);checks++;}
    private static final UUID OWNER=new UUID(1,2),SOURCE=new UUID(1,3),OTHER=new UUID(1,4);
    private static final class NativeFixture implements Port {
        final OsteoforgeSwitchLedger ledger;
        Form active=Form.SPEAR;
        long generation=1,ready=20;
        int resource=3,mutations,rollbacks;
        boolean safe=true,owned=true,reject,verifyFail,throwAfter,rollbackFail,reenter,revocation,verifyRevocation;
        boolean changedProvider,changedSpear,driftOnReplace,driftOnVerify,driftActiveOnReplace;
        String staffId="wom:netherite_staff";
        NativeFixture(OsteoforgeSwitchLedger ledger){this.ledger=ledger;}
        public boolean ownsPaidSource(UUID owner,UUID source,long generation,Form form){return owned&&OWNER.equals(owner)&&SOURCE.equals(source)&&this.generation==generation&&active==form;}
        public boolean safeToSwitch(){return safe;}
        public String provider(Form form){return switch(form){
            case SPEAR -> changedSpear?"other:spear":"wom:agony";
            case STAFF -> changedProvider?"other:staff":staffId;
            case ECLIPSE -> "wom:moonless";
        };}
        public Optional<Snapshot> capture(Form form,long now){return Optional.of(new Snapshot(form,provider(form),now,ByteBuffer.allocate(12).putInt(resource).putLong(ready).array()));}
        public boolean replaceAndRestore(Form from,Form to,Optional<Snapshot> saved,long now){
            mutations++;active=to;
            if(driftOnReplace)changedProvider=true;
            if(driftActiveOnReplace)changedSpear=true;
            if(reenter)check(ledger.cycle(OWNER,SOURCE,generation,now,this)==Result.DENIED);
            if(revocation)ledger.retire();
            if(saved.isPresent()){var buf=ByteBuffer.wrap(saved.get().payload());resource=buf.getInt();ready=buf.getLong();if(now>=ready)resource=0;}
            else{resource=0;ready=now;}
            if(throwAfter)throw new IllegalStateException("simulated partial mutation");
            return !reject;
        }
        public boolean verify(Form expected,Optional<Snapshot> previous,long now){if(verifyRevocation)ledger.retire();if(driftOnVerify)changedProvider=true;if(verifyFail)return false;return active==expected;}
        public boolean rollback(Form from,Snapshot outgoing,long now){rollbacks++;if(rollbackFail)return false;active=from;var buf=ByteBuffer.wrap(outgoing.payload());resource=buf.getInt();ready=buf.getLong();return true;}
        Result cycle(long now){var r=ledger.cycle(OWNER,SOURCE,generation,now,this);if(r==Result.SWITCHED)generation++;return r;}
    }
    public static void main(String[] args) throws InterruptedException {
        byte[] bytes={1,2,3};var snap=new Snapshot(Form.SPEAR,"wom:agony",1,bytes);bytes[0]=0;snap.payload()[1]=0;
        check(snap.payload()[0]==1&&snap.payload()[1]==2);
        check(snap.equals(new Snapshot(Form.SPEAR,"wom:agony",1,new byte[]{1,2,3})));
        for(byte[] invalid:new byte[][]{null,new byte[0],new byte[65537]}){try{new Snapshot(Form.SPEAR,"wom:agony",0,invalid);throw new AssertionError();}catch(IllegalArgumentException good){check(true);}}
        var l=new OsteoforgeSwitchLedger(OWNER,SOURCE,Form.SPEAR,0);var f=new NativeFixture(l);
        check(l.cycle(OTHER,SOURCE,1,1,f)==Result.STALE);check(l.cycle(OWNER,OTHER,1,1,f)==Result.STALE);check(l.cycle(OWNER,SOURCE,0,1,f)==Result.STALE);check(f.mutations==0);
        f.safe=false;check(f.cycle(1)==Result.DENIED);f.safe=true;f.owned=false;check(f.cycle(1)==Result.DENIED);f.owned=true;
        var result=new Result[1];var thread=new Thread(()->result[0]=f.cycle(1));thread.start();thread.join();check(result[0]==Result.DENIED);check(f.mutations==0);
        f.reenter=true;check(f.cycle(1)==Result.SWITCHED);check(l.active()==Form.STAFF&&f.resource==0);f.resource=5;f.ready=50;
        check(f.cycle(2)==Result.SWITCHED);check(l.active()==Form.ECLIPSE&&f.resource==0);f.resource=7;f.ready=70;
        check(f.cycle(3)==Result.SWITCHED);check(f.resource==3&&f.ready==20&&l.active()==Form.SPEAR);
        f.changedProvider=true;check(f.cycle(4)==Result.DENIED);check(l.active()==Form.SPEAR);f.changedProvider=false;
        check(f.cycle(4)==Result.SWITCHED);check(f.resource==5&&f.ready==50);
        check(f.cycle(5)==Result.SWITCHED);check(f.resource==7&&f.ready==70);
        check(f.cycle(30)==Result.SWITCHED);check(f.resource==0&&f.ready==20);check(f.cycle(29)==Result.DENIED);
        check(l.cycle(OWNER,SOURCE,1,31,f)==Result.STALE);
        f.resource=9;f.ready=90;long generation=l.generation();f.reject=true;
        check(f.cycle(31)==Result.ROLLED_BACK);check(f.active==Form.SPEAR&&f.resource==9&&f.ready==90&&l.generation()==generation);
        f.reject=false;f.verifyFail=true;check(f.cycle(32)==Result.ROLLED_BACK);check(f.active==Form.SPEAR&&f.resource==9);f.verifyFail=false;
        f.throwAfter=true;check(f.cycle(33)==Result.ROLLED_BACK);check(f.active==Form.SPEAR&&f.rollbacks==3);f.throwAfter=false;
        check(f.cycle(34)==Result.SWITCHED);check(f.active==Form.STAFF&&f.resource==5&&f.ready==50);
        for(int tick=100;tick<10100;tick++){check(f.cycle(tick)==Result.SWITCHED);check(f.resource==0);check(l.active()==f.active&&l.generation()==f.generation);}
        f.reject=true;f.rollbackFail=true;check(f.cycle(10101)==Result.RETIRE_REQUIRED);check(l.retired());check(f.cycle(10102)==Result.DENIED);
        var a=new OsteoforgeSwitchLedger(OWNER,SOURCE,Form.SPEAR,0);var b=new NativeFixture(a);b.revocation=true;
        check(b.cycle(1)==Result.RETIRE_REQUIRED);check(a.retired()&&b.rollbacks==0);
        var c=new OsteoforgeSwitchLedger(OWNER,SOURCE,Form.SPEAR,0);var d=new NativeFixture(c);d.verifyRevocation=true;
        check(d.cycle(1)==Result.RETIRE_REQUIRED);check(c.retired()&&d.rollbacks==0);
        // The real manifest still uses the default WoM provider. A new registry
        // entry must not replace it before its first visit or while dormant.
        var fallback=new OsteoforgeSwitchLedger(OWNER,SOURCE,Form.SPEAR,0);var fp=new NativeFixture(fallback);
        fp.staffId="wukong:jingubang";
        check(fp.cycle(1)==Result.DENIED&&fp.mutations==0&&fallback.generation()==1);
        fp.staffId="wom:netherite_staff";fp.changedSpear=true;
        check(fp.cycle(1)==Result.DENIED&&fp.mutations==0);
        fp.changedSpear=false;fp.driftOnReplace=true;
        check(fp.cycle(1)==Result.ROLLED_BACK&&fp.rollbacks==1&&fp.active==Form.SPEAR&&fp.resource==3);
        fp.changedProvider=false;fp.driftOnReplace=false;fp.driftOnVerify=true;
        check(fp.cycle(2)==Result.ROLLED_BACK&&fp.rollbacks==2&&fallback.generation()==1);
        fp.changedProvider=false;fp.driftOnVerify=false;
        check(fp.cycle(3)==Result.SWITCHED);
        fp.staffId="wukong:jingubang";
        check(fp.cycle(4)==Result.DENIED&&fallback.active()==Form.STAFF);
        fp.staffId="wom:netherite_staff";check(fp.cycle(4)==Result.SWITCHED);
        fp.staffId="wukong:jingubang";
        check(fp.cycle(5)==Result.DENIED&&fallback.active()==Form.ECLIPSE);
        fp.staffId="wom:netherite_staff";check(fp.cycle(5)==Result.SWITCHED);
        var unsafe=new OsteoforgeSwitchLedger(OWNER,SOURCE,Form.SPEAR,0);var up=new NativeFixture(unsafe);
        up.driftActiveOnReplace=true;
        check(up.cycle(1)==Result.RETIRE_REQUIRED&&unsafe.retired()&&up.rollbacks==0);
        // Synthetic future-provider contract only: no Minecraft/Wukong API claim.
        var wk=new OsteoforgeSwitchLedger(OWNER,SOURCE,Form.SPEAR,0,StaffProvider.JINGUBANG);var wp=new NativeFixture(wk);
        check(wp.cycle(1)==Result.DENIED&&wp.mutations==0);
        wp.staffId="wukong:jingubang";check(wp.cycle(1)==Result.SWITCHED);
        wp.resource=4;wp.ready=50;check(wp.cycle(2)==Result.SWITCHED);check(wp.cycle(3)==Result.SWITCHED);
        wp.staffId="wom:netherite_staff";check(wp.cycle(4)==Result.DENIED);
        wp.staffId="wukong:jingubang";check(wp.cycle(4)==Result.SWITCHED&&wp.resource==4&&wp.ready==50);
        try{new OsteoforgeSwitchLedger(OWNER,SOURCE,Form.SPEAR,0,null);throw new AssertionError();}
        catch(IllegalArgumentException good){check(true);}
        System.out.println("Osteoforge switch ledger: "+checks+" checks passed");
    }
}
