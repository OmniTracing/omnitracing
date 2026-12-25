---- MODULE AlertIncidentLifecycle ----
EXTENDS Naturals

CONSTANTS MaxAlerts

VARIABLES progress, snoozed, acked, alertCnt, recovered

vars == <<progress, snoozed, acked, alertCnt, recovered>>

ProgressStates == {"idle", "triggered", "processing", "closed"}

TypeOK ==
    /\ progress \in ProgressStates
    /\ snoozed \in BOOLEAN
    /\ acked \in BOOLEAN
    /\ alertCnt \in 0..MaxAlerts
    /\ recovered \in BOOLEAN

Init ==
    /\ progress = "idle"
    /\ snoozed = FALSE
    /\ acked = FALSE
    /\ alertCnt = 0
    /\ recovered = FALSE

TriggerIncident ==
    /\ progress = "idle"
    /\ alertCnt = 0
    /\ progress' = "triggered"
    /\ alertCnt' = 1
    /\ recovered' = FALSE
    /\ UNCHANGED <<snoozed, acked>>

AggregateAlert ==
    /\ progress \in {"triggered", "processing"}
    /\ alertCnt < MaxAlerts
    /\ alertCnt' = alertCnt + 1
    /\ recovered' = FALSE
    /\ UNCHANGED <<progress, snoozed, acked>>

AckIncident ==
    /\ progress = "triggered"
    /\ ~acked
    /\ progress' = "processing"
    /\ acked' = TRUE
    /\ UNCHANGED <<snoozed, alertCnt, recovered>>

SnoozeIncident ==
    /\ progress \in {"triggered", "processing"}
    /\ ~snoozed
    /\ snoozed' = TRUE
    /\ UNCHANGED <<progress, acked, alertCnt, recovered>>

UnsnoozeIncident ==
    /\ snoozed
    /\ snoozed' = FALSE
    /\ UNCHANGED <<progress, acked, alertCnt, recovered>>

RecoverIncident ==
    /\ progress \in {"triggered", "processing"}
    /\ ~recovered
    /\ recovered' = TRUE
    /\ UNCHANGED <<progress, snoozed, acked, alertCnt>>

CloseIncident ==
    /\ progress \in {"triggered", "processing"}
    /\ progress' = "closed"
    /\ snoozed' = FALSE
    /\ UNCHANGED <<acked, alertCnt, recovered>>

ReopenIncident ==
    /\ progress = "closed"
    /\ progress' = "triggered"
    /\ acked' = FALSE
    /\ recovered' = FALSE
    /\ UNCHANGED <<snoozed, alertCnt>>

BuggyCloseWhileSnoozed ==
    /\ progress \in {"triggered", "processing"}
    /\ snoozed
    /\ progress' = "closed"
    /\ UNCHANGED <<snoozed, acked, alertCnt, recovered>>

Next ==
    \/ TriggerIncident
    \/ AggregateAlert
    \/ AckIncident
    \/ SnoozeIncident
    \/ UnsnoozeIncident
    \/ RecoverIncident
    \/ CloseIncident
    \/ ReopenIncident

NextBuggyClose ==
    \/ Next
    \/ BuggyCloseWhileSnoozed

ClosedNotSnoozed ==
    progress = "closed" => ~snoozed

ProcessingRequiresAck ==
    progress = "processing" => acked

TriggeredHasAlerts ==
    progress = "triggered" => alertCnt >= 1

AlertCountBounded ==
    alertCnt >= 0 /\ alertCnt <= MaxAlerts

Spec == Init /\ [][Next]_vars
====
