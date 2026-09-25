package com.ssafy.apseogage.financial.integration.infrastructure.seed;

import java.nio.file.Path;
import java.util.Set;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Explicit operator-scoped demo routing; never a fallback for a failed real provider. */
@Component
public class DemoSeedRouting implements com.ssafy.apseogage.financial.integration.domain.BusinessDemoPort {
    private final Set<Long> businesses;
    private final SeedDatasets dataset;
    public DemoSeedRouting(
            @Value("${DEMO_SEED_BUSINESS_IDS:}") String ids,
            @Value("${DEMO_SEED_DIRECTORY:}") String directory,
            @Value("${DEMO_SEED_VERSION:}") String version) {
        businesses = ids.isBlank() ? Set.of() : Arrays.stream(ids.split(","))
                .map(String::trim).map(Long::valueOf).collect(Collectors.toUnmodifiableSet());
        if (businesses.stream().anyMatch(id -> id <= 0)) throw new IllegalArgumentException("Invalid demo business scope");
        if (businesses.isEmpty()) {
            if (!directory.isBlank() || !version.isBlank()) throw new IllegalArgumentException("Demo dataset requires explicit business scope");
            dataset = null;
        } else {
            if (directory.isBlank() || version.isBlank()) throw new IllegalArgumentException("Demo scope requires a pinned dataset");
            dataset = SeedDatasets.fromDirectory(Path.of(directory), version);
        }
    }
    public String version(long business) { return require(business).seedVersion(); }
    public com.ssafy.apseogage.financial.integration.domain.FinancialAccountPort accounts(long business) {
        return new com.ssafy.apseogage.financial.integration.infrastructure.mock.MockFinancialAccountAdapter(require(business));
    }
    public com.ssafy.apseogage.financial.integration.domain.HeldCardPort cards(long business) {
        return new com.ssafy.apseogage.financial.integration.infrastructure.mock.MockHeldCardAdapter(require(business));
    }
    public boolean enabled() { return dataset != null; }
    public boolean matches(long business) { return businesses.contains(business); }
    public SeedDatasets require(long business) {
        if (!matches(business)) throw new IllegalArgumentException("Business is not configured for this demo dataset");
        return dataset;
    }
    public SeedDatasets forBusiness(long business, SeedDatasets fallback) { return matches(business) ? dataset : fallback; }
    public SeedDatasets dataset() { return dataset; }
}
