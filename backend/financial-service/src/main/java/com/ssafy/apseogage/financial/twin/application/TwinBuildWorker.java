package com.ssafy.apseogage.financial.twin.application;

import com.ssafy.apseogage.financial.common.event.EventEnvelope;
import com.ssafy.apseogage.financial.common.event.Topics;
import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.twin.domain.TwinScope;
import com.ssafy.apseogage.financial.twin.infrastructure.TwinBuildRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/** A lease owns only Job completion. The writer's stable key independently fences duplicate capture. */
@Service
@Profile("batch")
public class TwinBuildWorker {
    private final TwinBuildRepository jobs;
    private final TwinVersionWriter writer;
    private final ObjectMapper mapper;
    private final Clock clock;
    public TwinBuildWorker(TwinBuildRepository jobs,TwinVersionWriter writer,ObjectMapper mapper,Clock clock) {
        this.jobs=jobs;this.writer=writer;this.mapper=mapper;this.clock=clock;
    }
    public void process(EventEnvelope event) {
        var payload=mapper.valueToTree(event.payload());
        if(event.schemaVersion()!=1 || event.businessId()<=0 || !Topics.FINANCIAL_SYNC_REQUESTED.equals(event.eventType())
                || !payload.isObject() || payload.size()!=3
                || !"TWIN_BUILD".equals(payload.path("jobType").asString())
                || !payload.path("storeId").isIntegralNumber() || !payload.path("storeId").canConvertToLong()
                || payload.path("storeId").asLong()<=0 || !payload.path("jobId").isString())throw invalid();
        var job=jobs.find(event.businessId(),payload.path("jobId").asString()).orElseThrow(TwinBuildWorker::invalid);
        if(!job.eventId().equals(event.eventId()) || job.storeId()!=payload.path("storeId").asLong())throw invalid();
        execute(job);
    }
    public void recover() {
        for(var job:jobs.recoverable(clock.instant())) {
            try {execute(job);} catch(RuntimeException failure) {
                // Remains durable and recoverable if failure recording itself cannot commit.
                org.slf4j.LoggerFactory.getLogger(TwinBuildWorker.class).warn("Twin build recovery deferred jobId={}",job.jobId());
            }
        }
    }
    private void execute(TwinBuildRepository.Job queued) {
        try(var trace=com.ssafy.apseogage.financial.common.web.JobTraceScope.open(queued.requestId(),queued.jobId())) {
            executeTraced(queued);
        }
    }
    private void executeTraced(TwinBuildRepository.Job queued) {
        var claim=jobs.claim(queued,UUID.randomUUID(),clock.instant());if(claim.isEmpty())return;
        var job=claim.get();
        var log=org.slf4j.LoggerFactory.getLogger(TwinBuildWorker.class);
        log.info("twin.build.started jobId={} attempt={}",job.jobId(),job.attempt());
        try {
            var version=writer.create(new TwinScope(job.businessId(),job.storeId()),job.generationReason(),job.generationKey(),
                    jobs.captureContext(job.jobId()).orElse(null));
            boolean committed=jobs.complete(job,version.versionNo(),clock.instant());
            log.info("twin.build.finished jobId={} committed={} twinVersion={}",job.jobId(),committed,version.versionNo());
        } catch(BusinessException failure) {
            log.warn("twin.build.failed jobId={} code=TWIN_BUILD_INPUT_INVALID",job.jobId());
            jobs.fail(job,false,"TWIN_BUILD_INPUT_INVALID",clock.instant());
        } catch(RuntimeException failure) {
            log.warn("twin.build.failed jobId={} code=TWIN_BUILD_FAILED",job.jobId());
            jobs.fail(job,true,"TWIN_BUILD_FAILED",clock.instant());
        }
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid Twin build envelope");}
}
