package com.ssafy.apseogage.financial.integration.infrastructure.seed;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Explicit operator-scoped demo routing; never a fallback for a failed real provider.
 *
 * <p>Each business maps to one pinned dataset. {@code DEMO_SEED_BUSINESS_IDS} share the
 * {@code DEMO_SEED_DIRECTORY} dataset; {@code DEMO_SEED_ROUTES} adds {@code id=version@directory}
 * entries separated by {@code ;}, so two demo stores can run different fixtures at once. The
 * choice is by path, so fixtures that share a version label stay apart.
 */
@Component
public class DemoSeedRouting implements com.ssafy.apseogage.financial.integration.domain.BusinessDemoPort {
    private final Map<Long, SeedDatasets> routes = new HashMap<>();
    private final SeedDatasets dataset;
    public DemoSeedRouting(String ids, String directory, String version) { this(ids, directory, version, ""); }
    @Autowired
    public DemoSeedRouting(
            @Value("${DEMO_SEED_BUSINESS_IDS:}") String ids,
            @Value("${DEMO_SEED_DIRECTORY:}") String directory,
            @Value("${DEMO_SEED_VERSION:}") String version,
            @Value("${DEMO_SEED_ROUTES:}") String extra) {
        var businesses = ids.isBlank() ? java.util.List.<Long>of() : Arrays.stream(ids.split(","))
                .map(String::trim).map(Long::valueOf).distinct().toList();
        if (businesses.isEmpty()) {
            if (!directory.isBlank() || !version.isBlank()) throw new IllegalArgumentException("Demo dataset requires explicit business scope");
            dataset = null;
        } else {
            if (directory.isBlank() || version.isBlank()) throw new IllegalArgumentException("Demo scope requires a pinned dataset");
            dataset = SeedDatasets.fromDirectory(Path.of(directory), version);
            businesses.forEach(id -> route(id, dataset));
        }
        for (String entry : extra.split(";")) {
            if (entry.isBlank()) continue;
            int eq = entry.indexOf('='), at = entry.indexOf('@');
            if (eq <= 0 || at <= eq + 1 || at == entry.length() - 1) throw new IllegalArgumentException("Invalid demo seed route");
            route(Long.valueOf(entry.substring(0, eq).trim()),
                    SeedDatasets.fromDirectory(Path.of(entry.substring(at + 1).trim()), entry.substring(eq + 1, at).trim()));
        }
    }
    private void route(long business, SeedDatasets seeds) {
        if (business <= 0) throw new IllegalArgumentException("Invalid demo business scope");
        if (routes.putIfAbsent(business, seeds) != null) throw new IllegalArgumentException("Demo business routed twice");
    }
    public String version(long business) { return require(business).seedVersion(); }
    public com.ssafy.apseogage.financial.integration.domain.FinancialAccountPort accounts(long business) {
        return new com.ssafy.apseogage.financial.integration.infrastructure.mock.MockFinancialAccountAdapter(require(business));
    }
    public com.ssafy.apseogage.financial.integration.domain.HeldCardPort cards(long business) {
        return new com.ssafy.apseogage.financial.integration.infrastructure.mock.MockHeldCardAdapter(require(business));
    }
    public boolean enabled() { return !routes.isEmpty(); }
    public boolean matches(long business) { return routes.containsKey(business); }
    public SeedDatasets require(long business) {
        if (!matches(business)) throw new IllegalArgumentException("Business is not configured for this demo dataset");
        return routes.get(business);
    }
    public SeedDatasets forBusiness(long business, SeedDatasets fallback) { return routes.getOrDefault(business, fallback); }
    public SeedDatasets dataset() { return dataset; }
}
