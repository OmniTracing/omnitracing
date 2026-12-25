# AlertHub

AlertHub is the alert aggregation, deduplication, incident lifecycle, and notification dispatch service for OmniTracing.

## Capabilities
- Alert fingerprint calculation, deduplication, and noise reduction chain
- Active incident caching and lifecycle state machine (`triggered` -> `processing` -> `closed`)
- Label & selector matching for routing and escalation
- Multi-channel notification dispatch (Webhook, Email, pluggable SPI)
- Incident search and MTTD / MTTA / MTTR analytics
