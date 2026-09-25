package com.ssafy.apseogage.financial.integration;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.ssafy.apseogage.financial.integration.infrastructure.seed.*;
import com.ssafy.apseogage.financial.integration.domain.*;
import com.ssafy.apseogage.financial.datasource.application.*;
import java.nio.file.Path;
import java.util.List;
class DemoSeedRoutingTest {
    private DemoSeedRouting routing() {
        return new DemoSeedRouting("4", Path.of("../../infra/seed/1.1.0").toAbsolutePath().toString(), "1.1.0");
    }
    @Test void explicitBusinessOnlyAndRealPortUnchanged() {
        var real=mock(FinancialAccountPort.class);
        when(real.provider()).thenReturn(ProviderCode.SSAFY_FINANCE);
        var locator=new ProviderAccountLocator(List.of(real),mock(ProviderCredentialResolver.class));
        ReflectionTestUtils.setField(locator,"demo",routing());
        assertThat(locator.portFor(4,ProviderCode.MOCK).fetchAccounts(4L,ProviderCredential.none())).hasSize(2);
        assertThat(locator.portFor(5,ProviderCode.SSAFY_FINANCE)).isSameAs(real);
        assertThatThrownBy(()->locator.portFor(5,ProviderCode.MOCK)).isInstanceOf(RuntimeException.class);
    }
    @Test void heldCardsUseSameScopedDataset() {
        var real=mock(HeldCardPort.class);
        var service=new HeldCardQueryService(real,mock(ProviderCredentialResolver.class));
        ReflectionTestUtils.setField(service,"demo",routing());
        assertThat(service.seedFixture(4).seedVersion()).isEqualTo("1.1.0");
        assertThat(service.seedFixture(5)).isNull();
        assertThat(service.forBusiness(5)).isSameAs(service);
    }
    @Test void incompleteConfigurationFailsClosed() {
        assertThatThrownBy(()->new DemoSeedRouting("4","", "1.1.0")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->new DemoSeedRouting("", "somewhere", "1.1.0")).isInstanceOf(IllegalArgumentException.class);
        assertThat(new DemoSeedRouting("", "", "").enabled()).isFalse();
    }
}
