package com.huntersandgates.client.settings;

import java.util.Objects;

/** Tracks one request and requires an authoritative read after an uncertain timeout.
 * The caller supplies monotonic nanoTime values, including their signed wraparound;
 * this state neither creates request IDs nor sends or retries requests. */
final class CityTerminalRequestState {
    static final long TIMEOUT_NANOS=10_000_000_000L;
    enum Kind { READ, MUTATION }
    enum Phase { READY, PENDING, REFRESH_REQUIRED }

    private long lastStarted=-1;
    private long pending=-1;
    private long awaitingReply=-1;
    private long startedNanos;
    private Kind pendingKind;
    private boolean refreshRequired;

    boolean begin(long requestId,Kind kind,long nowNanos) {
        Objects.requireNonNull(kind);
        expire(nowNanos);
        if(requestId<=lastStarted||pending>=0||kind==Kind.MUTATION&&refreshRequired)return false;
        lastStarted=requestId;pending=requestId;awaitingReply=requestId;pendingKind=kind;startedNanos=nowNanos;
        return true;
    }

    /** The caller must check the reply's facility before presenting it here. */
    boolean acceptReply(long requestId,long nowNanos) {
        expire(nowNanos);
        if(awaitingReply<0||requestId!=awaitingReply)return false;
        if(pendingKind==Kind.READ)refreshRequired=false;
        clearPending();
        return true;
    }

    boolean expire(long nowNanos) {
        // Subtract timestamps rather than comparing an absolute deadline: nanoTime can wrap.
        if(pending<0||nowNanos-startedNanos<TIMEOUT_NANOS)return false;
        // The wait expiring does not invalidate the latest authoritative reply.
        // A successful newer begin supersedes it; accepting it consumes it once.
        pending=-1;refreshRequired=true;
        return true;
    }

    Phase phase(){return pending>=0?Phase.PENDING:refreshRequired?Phase.REFRESH_REQUIRED:Phase.READY;}
    boolean canRead(){return pending<0;}
    boolean canAct(){return pending<0&&!refreshRequired;}
    boolean refreshRequired(){return refreshRequired;}

    private void clearPending(){pending=-1;awaitingReply=-1;pendingKind=null;}
}
