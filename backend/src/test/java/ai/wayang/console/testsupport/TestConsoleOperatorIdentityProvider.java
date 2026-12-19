package ai.wayang.console.testsupport;

import ai.wayang.console.security.ConsoleOperatorIdentityProvider;
import ai.wayang.console.security.ConsoleOperatorPrincipal;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.inject.Alternative;
import jakarta.inject.Inject;

import java.util.Set;
import java.util.UUID;

/**
 * Test-only identity adapter. Quarkus @TestSecurity supplies the authenticated
 * roles; fixed tenant scope keeps HTTP tests deterministic without weakening
 * the production OIDC identity adapter.
 */
@Alternative
@Priority(1)
@RequestScoped
public class TestConsoleOperatorIdentityProvider implements ConsoleOperatorIdentityProvider {
    public static final UUID ORGANIZATION_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    public static final UUID ENVIRONMENT_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");

    @Inject SecurityIdentity identity;

    @Override
    public ConsoleOperatorPrincipal current() {
        if (identity == null || identity.isAnonymous()) {
            throw new jakarta.ws.rs.NotAuthorizedException("Bearer access token required");
        }
        return new ConsoleOperatorPrincipal(identity.getPrincipal().getName(), ORGANIZATION_ID,
                Set.of(ENVIRONMENT_ID), identity.getRoles());
    }
}
