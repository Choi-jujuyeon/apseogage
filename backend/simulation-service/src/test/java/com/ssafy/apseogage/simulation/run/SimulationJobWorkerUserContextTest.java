package com.ssafy.apseogage.simulation.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ssafy.apseogage.simulation.engine.infrastructure.RestTwinSnapshotClient;
import com.ssafy.apseogage.simulation.run.application.JobWorkerProperties;
import com.ssafy.apseogage.simulation.run.application.SimulationJobWorker;
import com.ssafy.apseogage.simulation.run.domain.SimulationJob;
import com.ssafy.apseogage.simulation.run.infrastructure.SimulationJobRepository;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

class SimulationJobWorkerUserContextTest {
    private SimulationJobRepository dispatch(String type, Long actor, String baseUrl) {
        var job = SimulationJob.queued("job_user", 77, 42, "scn_test", 7L, 17L, 18,
                "v1", "key", type, "hash", type, "{}", "USER_REQUESTED", Instant.now(), Instant.now(), actor);
        var jobs = mock(SimulationJobRepository.class);
        when(jobs.claimForRun(anyString(), anyString(), any(), any())).thenReturn(1);
        when(jobs.findByPublicId("job_user")).thenReturn(Optional.of(job));
        when(jobs.completeFailure(anyString(), anyString(), anyInt(), anyString(), anyString(), anyBoolean(), any()))
                .thenReturn(1);
        var tx = mock(TransactionTemplate.class);
        when(tx.execute(any())).thenAnswer(call ->
                ((TransactionCallback<?>) call.getArgument(0)).doInTransaction(new SimpleTransactionStatus()));
        var heartbeat = mock(ScheduledExecutorService.class);
        doReturn(mock(ScheduledFuture.class)).when(heartbeat).scheduleAtFixedRate(any(), anyLong(), anyLong(), any());
        // Legacy jobs may have no intake trace; the JDBC dependency itself is still required.
        var jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString(), eq("job_user"), eq(77L))).thenReturn(List.of());
        var worker = new SimulationJobWorker(jobs, null, null, null,
                new RestTwinSnapshotClient(baseUrl), null, tx, new ObjectMapper(), Clock.systemUTC(),
                new JobWorkerProperties(null, null, 3, null, null, null, 1), Runnable::run,
                heartbeat, new SimpleMeterRegistry(), "test-worker", jdbc, 50, Optional.empty(), 200, 20, null,
                Optional.empty());
        worker.dispatch("job_user");
        return jobs;
    }

    @ParameterizedTest
    @ValueSource(strings = {"SIMULATION", "OPTIMIZATION"})
    void workerForwardsPersistedActorToFinancialHttp(String type) throws Exception {
        AtomicReference<String> user = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            user.set(exchange.getRequestHeaders().getFirst("X-User-Id"));
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.start();
        try {
            var jobs = dispatch(type, 953L, "http://127.0.0.1:" + server.getAddress().getPort());
            assertThat(user.get()).isEqualTo("953");
            verify(jobs).completeFailure(eq("job_user"), eq("test-worker"), eq(0), eq("SNAPSHOT_NOT_FOUND"),
                    anyString(), eq(false), any());
        } finally {
            server.stop(0);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"SIMULATION", "OPTIMIZATION"})
    void legacyJobFailsClosedInsteadOfRetryingAnActorlessHttpCall(String type) {
        var jobs = dispatch(type, null, "http://127.0.0.1:1");
        verify(jobs).completeFailure(eq("job_user"), eq("test-worker"), eq(0), eq("INVALID_JOB_INPUT"),
                anyString(), eq(false), any());
    }
}
