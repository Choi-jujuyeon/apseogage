package com.ssafy.apseogage.financial.datasource.application;

import com.ssafy.apseogage.financial.integration.domain.HeldCardPort;
import com.ssafy.apseogage.financial.integration.domain.ProviderCode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Business-scoped entry point for held-card provider reads, available in real mode only. */
@Service
@ConditionalOnProperty(name = "apseogage.integration.financial.adapter", havingValue = "real")
public class HeldCardQueryService {

    private final HeldCardPort port;
    private final ProviderCredentialResolver credentials;

    public HeldCardQueryService(HeldCardPort port, ProviderCredentialResolver credentials) {
        this.port = port;
        this.credentials = credentials;
    }

    public List<HeldCardPort.Card> list(long businessId) {
        requireBusiness(businessId);
        return port.list(businessId, credentials.resolve(businessId, ProviderCode.SSAFY_FINANCE));
    }

    public HeldCardPort.TransactionPage transactions(long businessId, String cardId,
            LocalDate from, LocalDate to) {
        requireBusiness(businessId);
        requireCardId(cardId);
        if (from == null || to == null || from.isAfter(to)
                || java.time.temporal.ChronoUnit.DAYS.between(from, to) >= 31) {
            throw new IllegalArgumentException("transaction range must contain at most 31 days");
        }
        return port.transactions(businessId, credentials.resolve(businessId, ProviderCode.SSAFY_FINANCE),
                cardId, from, to);
    }

    public List<HeldCardPort.WeeklyBill> bills(long businessId, String cardId,
            YearMonth from, YearMonth to) {
        requireBusiness(businessId);
        requireCardId(cardId);
        if (from == null || to == null || from.isAfter(to)
                || java.time.temporal.ChronoUnit.MONTHS.between(from, to) >= 12) {
            throw new IllegalArgumentException("billing range must contain at most 12 months");
        }
        return port.bills(businessId, credentials.resolve(businessId, ProviderCode.SSAFY_FINANCE),
                cardId, from, to);
    }

    private static void requireBusiness(long businessId) {
        if (businessId <= 0) {
            throw new IllegalArgumentException("businessId must be positive");
        }
    }

    private static void requireCardId(String cardId) {
        if (cardId == null || !cardId.matches("[A-Za-z0-9_-]{43}")) {
            throw new IllegalArgumentException("cardId must be a Base64URL token");
        }
    }
}
