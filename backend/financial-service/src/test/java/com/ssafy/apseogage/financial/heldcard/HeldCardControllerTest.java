package com.ssafy.apseogage.financial.heldcard;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.ssafy.apseogage.financial.common.web.InternalContextResolver;
import com.ssafy.apseogage.financial.common.error.GlobalExceptionHandler;
import com.ssafy.apseogage.financial.datasource.presentation.ProviderIdentityContext;
import com.ssafy.apseogage.financial.heldcard.application.*;
import com.ssafy.apseogage.financial.heldcard.presentation.*;
import java.time.Clock;
import org.junit.jupiter.api.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class HeldCardControllerTest {
    MockMvc mvc;
    @BeforeEach void setup() {
        mvc=MockMvcBuilders.standaloneSetup(new HeldCardController(mock(HeldCardSelectionService.class),mock(HeldCardConnectionService.class),mock(HeldCardStoredQueryService.class),mock(ProviderIdentityContext.class)))
            .setCustomArgumentResolvers(new InternalContextResolver()).setControllerAdvice(new GlobalExceptionHandler(Clock.systemUTC())).build();
    }
    @Test void internalContextIsRequired() throws Exception {
        mvc.perform(get("/internal/held-cards")).andExpect(status().isUnauthorized());
    }
    @Test void malformedMonthIsBadRequest() throws Exception {
        mvc.perform(get("/internal/data-sources/ds_01JAV8Q3M7XKPZ9WY2RTBCDEF0/held-card-bills?from=2026-99")
            .header("X-User-Id","1").header("X-Business-Id","2").header("X-Store-Id","3").header("X-Internal-Caller","gateway-api"))
            .andExpect(status().isBadRequest());
    }
}
