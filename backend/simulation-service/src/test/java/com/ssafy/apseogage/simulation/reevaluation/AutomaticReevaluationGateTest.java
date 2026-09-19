package com.ssafy.apseogage.simulation.reevaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.ssafy.apseogage.simulation.reevaluation.application.TwinUpdatedReevaluation;
import com.ssafy.apseogage.simulation.reevaluation.presentation.FinancialTwinUpdatedListener;
import com.ssafy.apseogage.simulation.run.application.SimulationJobExecutor;
import com.ssafy.apseogage.simulation.run.presentation.SimulationJobListener;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.ObjectMapper;

class AutomaticReevaluationGateTest {
    @ParameterizedTest
    @CsvSource({"missing,missing,false,true", "false,true,false,true", "true,true,true,true",
            "true,false,false,false", "false,false,false,false", "missing,false,false,false", "true,missing,true,true"})
    void automaticReevaluationNeedsExplicitOptInAndSharedConsumerGate(
            String automatic, String consumer, boolean automaticPresent, boolean jobPresent) {
        var context = new ApplicationContextRunner()
                .withPropertyValues("apseogage.automatic-reevaluation.service-token=synthetic-system-token-0123456789-ab")
                .withBean(TwinUpdatedReevaluation.class, () -> mock(TwinUpdatedReevaluation.class))
                .withBean(SimulationJobExecutor.class, () -> mock(SimulationJobExecutor.class))
                .withBean(ObjectMapper.class, ObjectMapper::new)
                .withUserConfiguration(FinancialTwinUpdatedListener.class, SimulationJobListener.class);
        if (!"missing".equals(automatic)) context = context.withPropertyValues("apseogage.reevaluation.automatic.enabled=" + automatic);
        if (!"missing".equals(consumer)) context = context.withPropertyValues("apseogage.kafka.consumer.enabled=" + consumer);
        context.run(result -> {
            assertThat(result.getBeansOfType(FinancialTwinUpdatedListener.class)).hasSize(automaticPresent ? 1 : 0);
            assertThat(result.getBeansOfType(SimulationJobListener.class)).hasSize(jobPresent ? 1 : 0);
        });
    }
    @org.junit.jupiter.api.Test
    void explicitOptInWithoutSystemCredentialFailsStartup() {
        new ApplicationContextRunner()
                .withPropertyValues("apseogage.reevaluation.automatic.enabled=true")
                .withBean(TwinUpdatedReevaluation.class, () -> mock(TwinUpdatedReevaluation.class))
                .withBean(ObjectMapper.class, ObjectMapper::new)
                .withUserConfiguration(FinancialTwinUpdatedListener.class)
                .run(context -> assertThat(context).hasFailed());
    }
}
