package com.huntersandgates.families.sans.client.music;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Owns only completed decoder streams not yet attached to a native channel.
 * No audio cache, playback clock or channel replacement. Callbacks run outside
 * the short bookkeeping lock and must not block the client thread on decoder IO. */
final class PendingPrivateStreams {
    interface Pending { void abandonBeforeAttach(); }
    private final Set<Pending> pending=Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean retired;
    synchronized boolean register(Pending stream){
        Objects.requireNonNull(stream);
        return !retired&&pending.size()<4&&pending.add(stream);
    }
    synchronized boolean beginAttach(Pending stream){return !retired&&pending.remove(stream);}
    synchronized void released(Pending stream){pending.remove(stream);}
    synchronized int pendingCount(){return pending.size();}
    void retire(){
        List<Pending> closing;
        synchronized(this){
            if(retired)return;
            retired=true;closing=List.copyOf(pending);pending.clear();
        }
        for(var stream:closing){
            try{stream.abandonBeforeAttach();}
            catch(RuntimeException failure){System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                    "Failed to close one pending private decoder; continuing owned cleanup",failure);}
        }
    }
}
