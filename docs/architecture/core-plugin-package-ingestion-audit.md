# Core Plugin Package Ingestion Audit

> Status: source audit of the current Console mainline. This is not an implementation of a package parser or installer.

## Executive finding

Wayang Console is the current central artifact-intake and distribution host, but its artifact upload path is **format-agnostic**. It validates the caller-supplied artifact digest, manifest digest and Ed25519 signature, stores the bytes, and later serves approved artifacts to authenticated runtimes. It does not parse a Wayang Core plugin-package archive or invoke the Core `PluginPackageValidator`.

This is a concrete integration gap between the Core archive-validation contract and the Console artifact supply-chain path. It does not imply that Console should load or execute plugin code.

## Audited implementation

| Source | Implemented responsibility | Not implemented by this source |
|---|---|---|
| `ArtifactResource.upload` | Admin-authenticated, organization/environment-scoped raw artifact intake | Plugin package format parsing or archive validation |
| `ArtifactRegistryService.register` | Validates digest syntax, stores bytes through `ArtifactStorage`, verifies digest/signature and persists artifact metadata | Core package index/manifest validation, contribution validation, archive policy |
| `ArtifactStorage.put` | Storage port returns stored digest and size | Package semantics or publisher authorization |
| `LocalArtifactStorage.put` | Bounded stream, SHA-256 verification, temporary file then content-addressed move | Core archive structural validation or immutable staging hand-off to a parser |
| `PluginCatalogService.publish` | Validates catalog envelope/identity and canonicalizes bounded JSON metadata | Validating that metadata corresponds to the contents of the signed artifact |
| `PluginApprovalService` | Requires a registered, currently trusted artifact for the catalog manifest digest before approval | Parsing package contents or proving that the archive contains the catalog's declared contribution inventory |
| `ArtifactRegistryService.openApprovedPluginForRuntime` | Enforces approval/governance, re-verifies signature and returns stored artifact bytes | Runtime package installation or activation |
| `ArtifactResource.downloadApprovedPlugin` | Authenticated runtime download with digest/signature headers | Runtime-side validation or activation |

## Current trust chain

1. An operator uploads opaque bytes with artifact digest, manifest digest, signing key ID and detached signature.
2. Console stores bytes after checking the artifact digest and configured publisher-signing trust.
3. A separate catalog record stores plugin ID/version, manifest digest and bounded JSON metadata.
4. Approval requires a registered artifact matching the catalog manifest digest and a currently trusted signature.
5. An authenticated runtime downloads the approved artifact. Console rechecks approval/governance and signature at download time.
6. Runtime is documented as independently verifying package bytes and manifest before applying the package.

The chain establishes artifact-byte integrity and signing-key trust at Console intake. It does **not** establish that the archive is a valid Core plugin package, that its embedded manifest digest matches the catalog projection, or that its declared components/dependencies match the catalog metadata. Those checks must be made against the exact artifact bytes before approval and/or again by the runtime before installation.

## Correct integration boundary

The Core `PluginPackageValidator` is a structural, non-extracting validator. It should be invoked by a host-owned package-ingestion service, not by the catalog metadata service and not by the artifact storage adapter.

The future Console ingestion flow should:

1. Receive a bounded upload into a host-owned private staging area.
2. Compute and verify the artifact digest while staging; do not trust a client-provided digest.
3. Validate the staged file with the Core validator, applying explicit package limits.
4. Read the package index/manifest from that same staged artifact using the Core parser/reader contract, and bind plugin identity/version plus manifest digest to the catalog publication.
5. Verify publisher signature and trust against the same artifact digest and canonical manifest digest.
6. Persist or atomically publish the exact validated bytes into content-addressed storage; ensure the stored digest is identical to the staged digest.
7. Only then permit catalog approval/distribution.
8. Ensure runtime independently validates the downloaded bytes and does not install based solely on Console approval.

The exact Core artifact/API version and how parsed manifest content is exposed must be checked against the released Core artifact before implementation. Do not invent a dependency coordinate or duplicate the ZIP parser in Console.

## Open design questions

- Which released Core artifact exposes `PluginPackageValidator` and the package index/manifest reader, and which Java baseline does it require?
- Does Console validate before durable artifact registration, or does it store an unapproved quarantine object and validate before catalog approval? Either design must prevent invalid packages from becoming distributable.
- How does the package index bind to the existing catalog `manifestDigest`? Define one canonical byte representation and digest algorithm; do not compare unrelated JSON projections by assumption.
- Should package structural validation be performed both at Console intake and runtime install? The runtime must remain an independent trust boundary.
- How are package limits configured and versioned across Console and Runtime?
- What is the crash-recovery and cleanup policy for staged uploads and quarantined objects?

## Explicit non-goals

- Console must not load plugin classes, execute plugin code, or become a workflow engine.
- This audit does not add a package installer, dynamic classloader, worker sandbox, marketplace scanner or new API.
- A valid signature is not proof of package safety; Core structural validation is not publisher authorization.
- Catalog publication/approval does not itself install or activate a plugin.

## Verification

Source/documentation audit only. No code, dependency, migration, test or runtime behavior is changed by this increment. No build/test pass is claimed.
