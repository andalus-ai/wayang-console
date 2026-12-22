# Wayang Console architecture

## Three planes
- Design: Wayang Studio composes, validates, tests, compiles, and packages workflows.
- Execution: Wayang Runtime executes immutable deployment packages.
- Management: Wayang Console registers, discovers, deploys, observes, and governs runtime fleets.

Console is not a workflow engine and must not load workflow execution libraries.

## Bounded contexts
Registry owns stable runtime identity, enrollment, heartbeat, and reachability. Inventory owns runtime capabilities and deployed workflow references. Environment owns organization/environment grouping. Deployment owns desired revisions and rollout state. Operations owns authenticated commands and acknowledgements. Observability owns telemetry ingestion/query contracts. Digital twin owns derived topology and desired-versus-observed projections. Governance owns authorization, audit, policy, and secret-provider integration.

Start with Registry, Inventory, Environment, and Operations. Deployment orchestration, twin reconciliation, and telemetry aggregation build on these contracts.

## Security and identity
Runtime identity is stable across restarts; registration leases are separate. Never trust organization or environment IDs supplied by an unauthenticated runtime payload. The authenticated enrollment credential determines permitted scope. Store only hashes of one-time enrollment tokens. Commands require target authorization, idempotency keys, expiry, acknowledgement, and audit. Never expose generic shell or arbitrary code execution commands.

Operator identity uses a Wayang-owned principal and identity-provider port. The default implementation validates OIDC access tokens with provider discovery/JWKS and issuer/audience checks. Numou is an optional adapter, not a Console dependency. See [ADR-009](ADR-009-identity-provider-boundary.md).

## Availability
Runtime is authoritative for in-flight execution. Console outages must not stop local workflow execution. Agents retry registration and heartbeat with backoff and bounded local telemetry buffering. Expired commands are rejected.

## Persistence
Use repository ports in domain/application layers. PostgreSQL is recommended for production. Keep database-specific types out of domain contracts and enforce organization scope in every repository query and unique constraint.

## Numou integration
Numou is optional. Define ports for identity, tenancy resolution, authorization, audit, secret references, and event publishing. Standalone Community deployments use local implementations. Numou adapters implement the same ports without importing Numou domain entities into Console core.

## Compatibility
Management APIs and events carry explicit versions. Runtime capability negotiation includes supported protocol versions. Breaking changes require a new major contract or documented compatibility window.


## Shared contract source

[Wayang Core](https://github.com/andalus-ai/wayang-core) is the canonical target for contracts shared with Wayang: component/plugin descriptors, portable manifests and schemas, capability vocabulary, and versioned management/worker protocols. Console owns its persistence entities, repositories, application services, REST resources, authorization and UI. It must not import Wayang workflow execution modules.

The current protobuf under contracts/proto remains a separately versioned schema/compatibility artifact; it is not the currently implemented REST management contract. REST/JSON remains the canonical implemented transport for the current M7 sequence. Do not migrate the schema to Core or claim transport interoperability until the reconciliation gates are met. See [management transport decision](management-transport-decision.md) and [shared Core integration](shared-core-integration.md).

## Plugin catalog boundary

The versioned plugin catalog is a metadata projection, not runtime inventory, artifact storage, deployment state, or executable extension loading. See [plugin catalog contract](plugin-catalog.md).


## Core plugin package ingestion

Console artifact intake currently verifies byte digests and publisher signatures but does not invoke the Core plugin-package archive validator. Read the [Core plugin package ingestion audit](core-plugin-package-ingestion-audit.md) before changing artifact intake, approval or distribution.
