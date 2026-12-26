# Shared Wayang Core integration

## Status

Architecture and migration guidance. The Console currently owns its local management protocol source and implementation. The shared Core repository has been bootstrapped, but its protocol/model artifacts are not yet published or consumed here.

## Ownership

| Concern | Owner |
|---|---|
| Shared component/plugin descriptors, manifest schemas, capability vocabulary, versioning and protocol definitions | [Wayang Core](https://github.com/andalus-ai/wayang-core) |
| Workflow definitions, BPMN/DMN/EIP/agent semantics, compilation, runtime execution and local plugin lifecycle | [Wayang](https://github.com/andalus-ai/wayang) |
| Runtime enrollment, fleet registry, central plugin catalog/approval/distribution, deployment orchestration, audit, governance and Console UI | This repository |

Core is a library/contract source, not a service. Console must not depend on Wayang execution libraries. Wayang must not depend on Console. Both consume compatible Core artifacts.

## What Console should consume from Core

- Stable component and plugin identifiers, versions and descriptors.
- Plugin manifest schema and contribution inventory.
- Component capability and compatibility vocabulary.
- Canonical runtime management protocol messages.
- Worker protocol metadata only where Console needs to display or govern worker capability.
- Shared error codes and contract fixtures.

## What remains local to Console

- RuntimeInstance, EnrollmentToken, Deployment and Audit persistence entities.
- Repositories, application services, REST resources and OIDC/operator security principal.
- Organization/environment authorization enforcement.
- Plugin approval workflow, distribution policy, rollout state, deployment orchestration and audit.
- Digital twin projections, telemetry storage/query and Console UI.

A shared descriptor does not imply shared persistence entities. Console maps Core contracts into its own domain model and database representation.

## Current protocol baseline

The current management protocol source is at contracts/proto/wayang/management/v1/management.proto. It defines runtime registration, heartbeat, inventory reporting, command polling and acknowledgements.

This source remains the compatibility baseline until a deliberate move to Core. Do not create a second independently maintained protobuf definition. The planned migration is to make Core the canonical source and generate or consume the Console server/client types from a released, versioned contract.

During migration:
1. Add golden wire fixtures and tests for current protobuf messages.
2. Move the source schema to Core without changing field numbers or wire meanings.
3. Publish the management contract version.
4. Update Console generation/dependencies and verify existing runtime interoperability.
5. Remove the local source only after consumer tests prove compatibility.

## Plugin governance boundary

Console is responsible for central registry metadata, publisher review, policy approval, distribution, rollout and revocation. Wayang runtime is responsible for local manifest validation, artifact verification, dependency resolution, activation, execution and draining.

A plugin being listed in Console does not mean it is approved, compatible, installed or active on a runtime. Track these states separately. Console must never execute plugin code or use a generic remote shell command to install arbitrary artifacts.

## Migration order

1. Keep Console's current local DTOs and protobuf behavior stable.
2. Extract shared component/plugin model and schemas into Core.
3. Migrate Wayang to Core first, retaining compatibility adapters.
4. Move the canonical management protocol source to Core.
5. Migrate Console to released Core model/protocol artifacts.
6. Add cross-repository compatibility tests and a release matrix.
7. Keep Console persistence and management application services local.

See [Wayang Core architecture](https://github.com/andalus-ai/wayang-core/blob/main/docs/ARCHITECTURE.md), [module strategy](https://github.com/andalus-ai/wayang-core/blob/main/docs/MODULE-STRATEGY.md), and [roadmap](https://github.com/andalus-ai/wayang-core/blob/main/docs/ROADMAP.md).


## M7 contract baseline work

The current Console-side field inventory and consumer-boundary findings are recorded in [management contract baseline](management-contract-baseline.md). Synthetic protobuf TextFormat examples for all five management RPC request/response pairs are under contracts/fixtures/management/v1.

These are characterization inputs only. They are not binary serialization goldens and do not satisfy the M7 wire-compatibility acceptance gate until generated-message serialization, unknown-field tests, and actual runtime/Console adapter interoperability tests execute in CI.


## Maven consumer readiness

Core currently targets GitHub Packages at `https://maven.pkg.github.com/andalus-ai/wayang-core`. Its Maven artifacts are not yet published, and this Console backend does not currently declare a Core dependency. Keep that state explicit: do not add guessed artifact versions, SNAPSHOT dependencies, or a dependency on Wayang's application/runtime modules.

After the Core owner publishes and announces a non-SNAPSHOT release, add only the specific Core modules required by a completed contract migration. Pin those dependencies to the same reviewed Core release and verify them from a clean Console checkout before marking this integration complete.

For local or CI Maven resolution, configure a repository entry in the Console consumer POM (or a shared parent/profile when one is introduced):

```xml
<repositories>
    <repository>
        <id>wayang-core-github</id>
        <url>https://maven.pkg.github.com/andalus-ai/wayang-core</url>
    </repository>
</repositories>
```

Configure matching credentials in the developer's Maven `settings.xml` or CI setup-java configuration. The server ID must match the repository ID:

```xml
<settings>
    <servers>
        <server>
            <id>wayang-core-github</id>
            <username>YOUR_GITHUB_USERNAME</username>
            <password>YOUR_READ_PACKAGES_TOKEN</password>
        </server>
    </servers>
</settings>
```

Use a GitHub personal access token (classic) with `read:packages` for local resolution, or grant the Console repository access to the package and use its workflow token where GitHub package permissions allow it. **Public package visibility does not remove Maven client authentication requirements for GitHub Packages.** Never commit tokens or credential-bearing settings files.

Consumer acceptance is not met by a successful Core publication alone. It requires all of the following:

1. A published, immutable Core release coordinate and confirmed package visibility/access.
2. A reviewed mapping from the exact Core module/API to each Console contract being migrated.
3. A clean Console build resolving the exact released artifacts from GitHub Packages.
4. Contract tests for serialization, additive compatibility, unknown fields, and the actual Wayang runtime/Console adapter interoperability.
5. A documented rollback/compatibility policy before removing any local DTO or protobuf source.

Until those gates pass, the local Console DTOs and protobuf source remain authoritative and unchanged.