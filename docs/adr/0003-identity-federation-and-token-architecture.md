# Identity Federation and Token Architecture

We decided to centralize user authentication, token issuance, and identity provider (IdP) federation in UI Console (Nightingale), supporting standard protocols like Keycloak/OIDC/LDAP, while ProjectManager manages tenant project hierarchies and resource access control.

## Status

Accepted

## Context

Previously, services like `alerthub` relied on decrypting custom proprietary JWE headers (TaiHu staff tokens) and looking up user records directly in MySQL `users` tables. This created tightly-coupled, opaque authentication logic ("black logic") and prevented open-source adoption across external organizations with their own enterprise identity systems.

## Decision

1. **Token Issuance**: UI Console (`nightingale`) acts as the single authority for user login and token generation, issuing standard JWT tokens containing verified user identity attributes.
2. **Identity Federation**: Integrate with standard open identity providers (e.g., Keycloak UserProvider, OIDC, OAuth2, LDAP), allowing enterprises to seamlessly connect existing corporate user directories.
3. **Decoupled Downstream Verification**: Downstream microservices (`alerthub`, `data-api-server`, `observation-ai`) consume standard JWT/Bearer tokens or trusted gateway identity headers (`X-User-Name`, `X-Project-Id`), eliminating proprietary decryption code and direct `users` table queries.
4. **Separation of Concerns**: `project-manager` focuses purely on multi-tenant workspace, project hierarchy, and resource role-mapping, rather than managing user credentials or issuing auth tokens.

## Consequences

- Completely eliminates TaiHu, WOA, and proprietary token decryption interceptors.
- Enables plug-and-play enterprise Single Sign-On (SSO) for open-source users via Keycloak or corporate OIDC providers.
