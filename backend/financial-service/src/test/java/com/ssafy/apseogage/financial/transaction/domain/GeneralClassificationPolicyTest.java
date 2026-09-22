package com.ssafy.apseogage.financial.transaction.domain;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import java.util.List;

class GeneralClassificationPolicyTest {
    @Test void posSourceIsSalesWithoutClaimingCashInflow() {
        assertThat(GeneralClassificationPolicy.rule("POS_SALE", "POS", "IN", List.of())).isEqualTo("SALES");
        assertThat(GeneralClassificationPolicy.rule("BANK_TRANSACTION", "BANK", "IN", List.of())).isNull();
    }
    @Test void clearExpenseHasDirectionAndSafeEvidence() {
        assertThat(GeneralClassificationPolicy.rule("BANK_TRANSACTION", "BANK", "OUT", List.of("월세"))).isEqualTo("FIXED_OPEX");
        assertThat(GeneralClassificationPolicy.rule("BANK_TRANSACTION", "BANK", "IN", List.of("월세"))).isNull();
        assertThat(GeneralClassificationPolicy.rule("BANK_TRANSACTION", "BANK", "OUT", List.of("대출", "상환"))).isNull();
        assertThat(GeneralClassificationPolicy.rule("BANK_TRANSACTION", "BANK", "OUT", List.of("월세", "식자재"))).isNull();
    }
    @Test void neverSendsRawDescriptionOrIdentity() {
        assertThat(GeneralClassificationPolicy.keywords("홍길동 123-456 월세", "010-9999-9999")).containsExactly("월세");
        assertThat(GeneralClassificationPolicy.keywords("홍길동1234", null)).isEmpty();
        assertThat(GeneralClassificationPolicy.keywords("월세환불", null)).containsExactly("월세");
        assertThat(GeneralClassificationPolicy.rule("BANK_TRANSACTION", "BANK", "IN",
                GeneralClassificationPolicy.keywords("월세환불", null))).isNull();
    }
}
