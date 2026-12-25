---- MODULE CoordinatorSampling ----
EXTENDS Naturals

CONSTANTS Traces

VARIABLES traceState, reported, published

vars == <<traceState, reported, published>>

States == {"absent", "buffered", "flushed", "expired"}

TypeOK ==
    /\ traceState \in [Traces -> States]
    /\ reported \in [Traces -> BOOLEAN]
    /\ published \in [Traces -> BOOLEAN]

Init ==
    /\ traceState = [t \in Traces |-> "absent"]
    /\ reported = [t \in Traces |-> FALSE]
    /\ published = [t \in Traces |-> FALSE]

IngestTrace(t) ==
    /\ traceState[t] = "absent"
    /\ traceState' = [traceState EXCEPT ![t] = "buffered"]
    /\ UNCHANGED <<reported, published>>

ReportCandidate(t) ==
    /\ traceState[t] = "buffered"
    /\ ~reported[t]
    /\ reported' = [reported EXCEPT ![t] = TRUE]
    /\ UNCHANGED <<traceState, published>>

CoordinatorPublish(t) ==
    /\ traceState[t] = "buffered"
    /\ reported[t]
    /\ ~published[t]
    /\ published' = [published EXCEPT ![t] = TRUE]
    /\ UNCHANGED <<traceState, reported>>

FlushSampled(t) ==
    /\ traceState[t] = "buffered"
    /\ published[t]
    /\ traceState' = [traceState EXCEPT ![t] = "flushed"]
    /\ UNCHANGED <<reported, published>>

ExpireUnsampled(t) ==
    /\ traceState[t] = "buffered"
    /\ ~reported[t]
    /\ ~published[t]
    /\ traceState' = [traceState EXCEPT ![t] = "expired"]
    /\ UNCHANGED <<reported, published>>

BuggyFlushUnsampled(t) ==
    /\ traceState[t] = "buffered"
    /\ ~published[t]
    /\ traceState' = [traceState EXCEPT ![t] = "flushed"]
    /\ UNCHANGED <<reported, published>>

Next ==
    \E t \in Traces :
        \/ IngestTrace(t)
        \/ ReportCandidate(t)
        \/ CoordinatorPublish(t)
        \/ FlushSampled(t)
        \/ ExpireUnsampled(t)

NextBuggyFlush ==
    \/ Next
    \/ \E t \in Traces : BuggyFlushUnsampled(t)

PublishedImpliesReported ==
    \A t \in Traces : published[t] => reported[t]

FlushedImpliesPublished ==
    \A t \in Traces : traceState[t] = "flushed" => published[t]

ExpiredNotPublished ==
    \A t \in Traces : traceState[t] = "expired" => ~published[t]

NoDropAfterReport ==
    \A t \in Traces : traceState[t] = "expired" => ~reported[t]

Spec == Init /\ [][Next]_vars
====
