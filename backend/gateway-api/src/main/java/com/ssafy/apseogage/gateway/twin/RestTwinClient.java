package com.ssafy.apseogage.gateway.twin;

import com.ssafy.apseogage.gateway.common.error.*;
import com.ssafy.apseogage.gateway.common.web.InternalRestSupport;
import com.ssafy.apseogage.gateway.twin.TwinResponses.*;
import java.time.Duration;
import java.time.YearMonth;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Financial FIN-I21~27 private transport with a strict, typed public projection. */
@Component
public class RestTwinClient {
    private static final Set<ErrorCode> PUBLIC_ERRORS=EnumSet.of(ErrorCode.VALIDATION_ERROR,ErrorCode.RESOURCE_NOT_FOUND,
        ErrorCode.JOB_NOT_FOUND,ErrorCode.JOB_NOT_RETRYABLE,ErrorCode.IDEMPOTENCY_KEY_REUSED,
        ErrorCode.TWIN_BUILD_ALREADY_RUNNING,ErrorCode.UNCONFIRMED_CANDIDATES_EXIST,ErrorCode.TWIN_NOT_READY);
    public record Scope(long userId,long businessId,Long storeId,String requestId) {
        public Scope forStore(long id){return new Scope(userId,businessId,id,requestId);}
    }
    public record Reply<T>(int status,T body) {}
    private final RestClient client; private final ObjectMapper mapper;
    public RestTwinClient(@Value("${apseogage.financial.base-url:http://financial-service:8081}") String baseUrl,ObjectMapper mapper) {
        client=InternalRestSupport.client(baseUrl,Duration.ofSeconds(5),Duration.ofSeconds(20));this.mapper=mapper;
    }
    public Reply<Acceptance> accept(Scope scope,UUID key,Intake intake) {
        var r=exchange(scope,HttpMethod.POST,"/internal/twin-builds",key,intake);
        if(r.status()!=200 && r.status()!=202)throw unavailable();
        Acceptance a=decode(r.body(),Acceptance.class);
        if(!validJobId(a.jobId()) || !"TWIN_BUILD".equals(a.type()) || !validStatus(a.status()))throw unavailable();
        return new Reply<>(r.status(),a);
    }
    public JobEnvelope current(Scope scope) {
        return envelope(exchange(scope,HttpMethod.GET,"/internal/twin-builds/current-job",null,null).body());
    }
    public JobEnvelope job(Scope scope,String jobId) {
        JobEnvelope found=envelope(exchange(scope,HttpMethod.GET,"/internal/twin-builds/jobs/"+segment(jobId),null,null).body());
        if(!jobId.equals(found.job().jobId()))throw unavailable();
        return found;
    }
    public Reply<Acceptance> retry(Scope scope,String jobId,UUID key) {
        var r=exchange(scope,HttpMethod.POST,"/internal/twin-builds/jobs/"+segment(jobId)+"/retry",key,null);
        if(r.status()!=200 && r.status()!=202)throw unavailable();
        requireStore(r.body());
        AcceptanceEnvelope envelope=decode(r.body(),AcceptanceEnvelope.class);
        if(!envelope.storeId().equals(scope.storeId()) || envelope.job()==null)throw unavailable();
        Acceptance j=envelope.job();
        if(!validJobId(j.jobId()) || !"TWIN_BUILD".equals(j.type()) || !validStatus(j.status())
            || !jobId.equals(j.retryOfJobId()))throw unavailable();
        return new Reply<>(r.status(),j);
    }
    public Twin twin(Scope scope,Long version) {
        String path=version==null?"/internal/twin-views/current":"/internal/twin-views/versions/"+version;
        JsonNode node=exchange(scope,HttpMethod.GET,path,null,null).body();
        validateTwinNode(node);
        Twin v=decode(node,Twin.class);
        if(!validTwin(v.twinVersion(),v.availability(),v.simulationReady()) || v.diagnostic()==null || v.confidence()==null
            || v.dataRange()==null || v.versions()==null || v.settlementPattern()!=null || v.assumptions()!=null
            || v.recurringOutflows()==null || v.recurringInflows()==null || v.scheduledCashflows()==null)throw unavailable();
        if(version!=null && !version.equals(v.twinVersion()))throw unavailable();
        return v;
    }
    public Baseline baseline(Scope scope,Long version,String include) {
        String path="/internal/twin-views/baseline";
        var params=new ArrayList<String>();if(version!=null)params.add("twinVersion="+version);if(include!=null)params.add("include="+include);
        if(!params.isEmpty())path+="?"+String.join("&",params);
        JsonNode node=exchange(scope,HttpMethod.GET,path,null,null).body();
        validateBaselineNode(node,include);
        Baseline b=decode(node,Baseline.class);
        if(!validTwin(b.twinVersion(),b.availability(),b.simulationReady()) || b.baselineId()==null || !b.baselineId().matches("bsl_[A-Za-z0-9]+")
            || b.forecastBasis()==null || b.summary()==null || b.currentMonthBasis()==null || b.costComponents()==null
            || b.baselineOperatingExpenseMonthly()==null || b.baselineOperatingExpenseMonthly().size()!=12
            || b.engineVersion()!=null || b.minimumReserveAmount()!=null || b.dailyRisk()!=null || b.monthlyRisk()!=null
            || (include==null || include.contains("monthly")) && (b.monthly()==null || b.monthly().size()!=12))throw unavailable();
        if(version!=null && !version.equals(b.twinVersion()))throw unavailable();
        for(CostComponent c:b.costComponents())if(c.componentId()==null || !c.componentId().matches("component_[1-9][0-9]*"))throw unavailable();
        return b;
    }
    public static Job publicJob(JobSource j) {
        if(j==null || !validJobId(j.jobId()) || !"TWIN_BUILD".equals(j.type()) || !validStatus(j.status())
            || j.retryable()==null || j.progressPercent()!=null && (j.progressPercent()<0 || j.progressPercent()>100))throw unavailable();
        JobError error=j.errorCode()==null?null:new JobError(safeCode(j.errorCode()),safeMessage(j.errorMessage()));
        ResultRef result=null;
        if(j.resultRef()!=null) {
            if(j.resultRef().twinVersion()==null || j.resultRef().twinVersion()<=0)throw unavailable();
            result=new ResultRef("TWIN",j.resultRef().twinVersion());
        }
        if(j.stage()!=null && !Set.of("QUEUED","RUNNING","CAPTURING","SUCCEEDED","FAILED").contains(j.stage()))throw unavailable();
        return new Job(j.jobId(),j.requestId(),"TWIN_BUILD",j.status(),j.progressPercent(),j.stage(),null,null,null,
            j.updatedAt(),j.retryable(),error,result,j.startedAt(),j.completedAt(),false);
    }
    private JobEnvelope envelope(JsonNode node) {
        requireStore(node);
        JobEnvelope e=decode(node,JobEnvelope.class);
        if(e.storeId()==null || e.storeId()<=0 || e.job()==null)throw unavailable();
        publicJob(e.job());return e;
    }
    private static void requireStore(JsonNode node) {
        if(node==null || !node.isObject() || !node.path("storeId").isIntegralNumber()
            || !node.path("storeId").canConvertToLong() || node.path("storeId").longValue()<=0
            || !node.path("job").isObject())throw unavailable();
    }
    private static void validateTwinNode(JsonNode node) {
        requireFrozenCommon(node);
        money(node,"currentCash");
        JsonNode diagnostic=object(node,"diagnostic");
        money(diagnostic,"actualCashIn","actualCashOut","actualNetCashFlow","monthlyAverageCashIn","monthlyAverageCashOut",
            "currentCashBalance","remainingFixedCost","taxReserve","availableCash");
        for(JsonNode month:array(diagnostic,"analyzedMonths"))money(month,"cashIn","cashOut","netCashFlow");
        for(JsonNode month:array(diagnostic,"completedComparisonMonths"))money(month,"cashIn","cashOut","netCashFlow");
        object(diagnostic,"availability");
        for(JsonNode recurring:array(node,"recurringOutflows"))validateRecurring(recurring);
        for(JsonNode recurring:array(node,"recurringInflows"))validateRecurring(recurring);
        for(JsonNode scheduled:array(node,"scheduledCashflows")) {
            money(scheduled,"amount");
            if(!scheduled.has("scheduledCashflowId") || !scheduled.path("scheduledCashflowId").isNull())throw unavailable();
        }
        object(node,"dataRange");object(node,"confidence");object(node,"versions");
    }
    private static void validateBaselineNode(JsonNode node,String include) {
        requireFrozenCommon(node);
        String baseMonth=node.path("baseMonth").asText("");
        if(!baseMonth.matches("[0-9]{4}-(0[1-9]|1[0-2])"))throw unavailable();
        YearMonth axis;
        try {axis=YearMonth.parse(baseMonth);}catch(RuntimeException bad){throw unavailable();}
        money(node,"minimumReserveAmount");money(object(node,"summary"),"endingBalance");
        JsonNode basis=object(node,"forecastBasis");object(basis,"trainingPeriod");object(basis,"dataQuality");
        if(!baseMonth.equals(basis.path("baseMonth").asText()))throw unavailable();
        for(JsonNode model:array(basis,"validation")) {
            text(model,"model");
            for(JsonNode fold:array(model,"folds")) {
                text(fold,"month");requiredWholeWon(fold,"actualRevenue","predictedRevenue");
            }
        }
        array(basis,"limitations");
        JsonNode current=object(node,"currentMonthBasis");text(current,"month");text(current,"dataStatus");
        if(!baseMonth.equals(current.path("month").asText()))throw unavailable();
        money(current,"monthStartBalance","actualCashIn","actualCashOut","expectedCashIn","expectedCashOut");
        var componentIds=new HashSet<String>();
        for(JsonNode component:array(node,"costComponents")) {
            text(component,"componentId");text(component,"driver");text(component,"category");money(component,"amount");
            String id=component.path("componentId").asText();
            if(!id.matches("component_[1-9][0-9]*") || !componentIds.add(id))throw unavailable();
        }
        if(array(node,"baselineOperatingExpenseMonthly").size()!=12)throw unavailable();
        int expenseIndex=0;
        for(JsonNode expense:array(node,"baselineOperatingExpenseMonthly")) {
            text(expense,"month");text(expense,"dataStatus");
            references(expense,"componentIds",componentIds);references(expense,"excludedComponentIds",componentIds);money(expense,"amount");
            if(!axis.plusMonths(expenseIndex++).toString().equals(expense.path("month").asText()))throw unavailable();
        }
        if(include==null || include.contains("monthly")) {
            if(array(node,"monthly").size()!=12)throw unavailable();
            int monthIndex=0;
            for(JsonNode month:array(node,"monthly")) {
                text(month,"month");text(month,"confidence");references(month,"assumptions",componentIds);
                JsonNode status=object(month,"dataStatus");text(status,"revenue");text(status,"cost");text(status,"cash");
                money(month,"revenue","cost","cashIn","cashOut","netCashFlow","endingBalance");
                if(!axis.plusMonths(monthIndex++).toString().equals(month.path("month").asText()))throw unavailable();
            }
        }
        if(include==null || include.contains("daily")) {
            // Partial FIN-I27 has no modeled daily rows. Do not pass through a future private array.
            JsonNode daily=node.get("daily");if(daily==null || !daily.isNull())throw unavailable();
        }
    }
    private static void requireFrozenCommon(JsonNode node) {
        if(node==null || !node.isObject() || node.has("businessId") || node.has("storeId")
            || !node.path("twinVersion").isIntegralNumber() || !node.path("twinVersion").canConvertToLong()
            || node.path("twinVersion").longValue()<=0 || !node.path("asOf").isTextual()
            || !node.path("baseDate").isTextual() || !node.path("limitations").isArray()
            || !"INCOMPLETE".equals(node.path("availability").asText())
            || !node.path("simulationReady").isBoolean() || node.path("simulationReady").booleanValue())throw unavailable();
    }
    private static JsonNode object(JsonNode parent,String field) {
        JsonNode value=parent.path(field);if(!value.isObject())throw unavailable();return value;
    }
    private static JsonNode array(JsonNode parent,String field) {
        JsonNode value=parent.path(field);if(!value.isArray())throw unavailable();return value;
    }
    private static void text(JsonNode parent,String field) {
        if(!parent.path(field).isTextual() || parent.path(field).asText().isBlank())throw unavailable();
    }
    private static void validateRecurring(JsonNode recurring) {
        money(recurring,"amount","averageAmount");text(recurring,"patternId");
        if(!recurring.path("patternId").asText().matches("rp_[0-9A-HJKMNP-TV-Z]{26}"))throw unavailable();
    }
    private static void references(JsonNode parent,String field,Set<String> componentIds) {
        for(JsonNode ref:array(parent,field))
            if(!ref.isTextual() || !componentIds.contains(ref.asText()))throw unavailable();
    }
    private static void requiredWholeWon(JsonNode parent,String... fields) {
        if(!parent.isObject())throw unavailable();
        for(String field:fields) {
            JsonNode value=parent.get(field);
            if(value==null || !value.isIntegralNumber() || !value.canConvertToLong())throw unavailable();
        }
    }
    private static void money(JsonNode parent,String... fields) {
        if(!parent.isObject())throw unavailable();
        for(String field:fields) {
            JsonNode value=parent.get(field);
            if(value==null || !(value.isNull() || value.isIntegralNumber() && value.canConvertToLong()))throw unavailable();
        }
    }
    private <T> T decode(JsonNode node,Class<T> type) {
        if(node==null || !node.isObject())throw unavailable();
        try {T value=mapper.treeToValue(node,type);if(value==null)throw unavailable();return value;}
        catch(RuntimeException bad){throw unavailable();}
    }
    private Reply<JsonNode> exchange(Scope scope,HttpMethod method,String path,UUID key,Object body) {
        try {
            var req=client.method(method).uri(path).header("X-Internal-Caller","gateway-api")
                .header("X-User-Id",Long.toString(scope.userId())).header("X-Business-Id",Long.toString(scope.businessId()))
                .header("X-Request-Id",scope.requestId());
            if(scope.storeId()!=null)req.header("X-Store-Id",scope.storeId().toString());
            if(key!=null)req.header("Idempotency-Key",key.toString());
            if(body!=null)req.contentType(MediaType.APPLICATION_JSON).body(body);
            var response=req.retrieve().toEntity(String.class);
            if(response.getBody()==null || !response.getStatusCode().is2xxSuccessful())throw unavailable();
            return new Reply<>(response.getStatusCode().value(),mapper.readTree(response.getBody()));
        } catch(HttpClientErrorException e) {throw InternalRestSupport.mapped(e,mapper,PUBLIC_ERRORS);}
        catch(RestClientException e){throw unavailable();}
        catch(BusinessException e){throw e;}
        catch(RuntimeException e){throw unavailable();}
    }
    private static String segment(String value) {
        if(!validJobId(value))throw new BusinessException(ErrorCode.VALIDATION_ERROR);return value;
    }
    private static boolean validJobId(String id){return id!=null && id.matches("job_[A-Za-z0-9]+");}
    private static boolean validStatus(String s){return s!=null && Set.of("QUEUED","RUNNING","SUCCEEDED","FAILED").contains(s);}
    private static boolean validTwin(Long version,String availability,Boolean ready){return version!=null && version>0 && "INCOMPLETE".equals(availability) && Boolean.FALSE.equals(ready);}
    private static String safeCode(String value){return value!=null && Set.of("TWIN_BUILD_FAILED","TWIN_BUILD_INTERRUPTED","TWIN_BUILD_INPUT_INVALID").contains(value)?value:"TWIN_BUILD_FAILED";}
    private static String safeMessage(String value){return "분석을 완료하지 못했습니다. 다시 시도해 주세요.";}
    private static BusinessException unavailable(){return new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);}
}
