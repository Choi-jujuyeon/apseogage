package com.ssafy.apseogage.financial.twin.application;

import com.ssafy.apseogage.financial.twin.domain.*;
import com.ssafy.apseogage.financial.twin.infrastructure.*;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class TwinBaselineWriter {
    private final BaselineInputReader reader;
    private final TwinBaselineRepository repository;
    public TwinBaselineWriter(BaselineInputReader reader,TwinBaselineRepository repository) { this.reader=reader; this.repository=repository; }

    @Transactional(propagation=Propagation.MANDATORY)
    public BaselineProjection create(long versionId,TwinScope scope,Instant asOf,String reason,long cash,boolean hasNoAccount) {
        repository.requireScope(versionId,scope,asOf);
        var existing=repository.find(versionId);
        BaselineProjection result;
        if (existing.isPresent()) result=existing.get();
        else {
            var input=reader.read(versionId,scope,asOf,cash,hasNoAccount);
            var revenue=new RevenueForecaster().forecast(asOf,input.salesDays(),Map.of());
            result=new BaselineAssembler().assemble(input,revenue);
            repository.insert(versionId,input,result);
        }
        if ("INITIAL_SYNC".equals(reason)) repository.insertDiagnostic(versionId,scope,result,"INITIAL_REPORT");
        return result;
    }

    /** Explicit application entry point. It reads only a previously frozen baseline. */
    @Transactional
    public BaselineProjection diagnose(long versionId,TwinScope scope,Instant asOf) {
        repository.requireScope(versionId,scope,asOf);
        var result=repository.find(versionId).orElseThrow(() -> new IllegalStateException("Frozen baseline unavailable"));
        repository.insertDiagnostic(versionId,scope,result,"DIAGNOSIS");
        return result;
    }
}
