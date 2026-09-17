package com.ssafy.apseogage.gateway.twin;

import com.ssafy.apseogage.gateway.auth.web.GatewayUserContext;
import com.ssafy.apseogage.gateway.common.error.*;
import com.ssafy.apseogage.gateway.twin.RestTwinClient.Scope;
import com.ssafy.apseogage.gateway.twin.TwinResponses.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value="/api/v1/businesses/{businessId}/stores/{storeId}",produces=MediaType.APPLICATION_JSON_VALUE)
@Tag(name="Twin",description="Persisted Twin build and frozen partial views")
public class TwinGatewayController {
    private final GatewayUserContext context;private final RestTwinClient client;
    public TwinGatewayController(GatewayUserContext context,RestTwinClient client){this.context=context;this.client=client;}
    @Operation(summary="Create Twin build (TWIN-01)")
    @PostMapping(value="/twins",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Acceptance> accept(@PathVariable String businessId,@PathVariable String storeId,
        @RequestHeader("Idempotency-Key") String key,@RequestBody Intake intake,@Parameter(hidden=true) HttpServletRequest request){
        Scope scope=scope(request,businessId,storeId);UUID uuid=key(key);
        if(intake==null || intake.reason()==null || !Set.of("INITIAL","USER_CONFIRMATION","CLASSIFICATION_CHANGED","NEW_DATA").contains(intake.reason()))
            throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        var reply=client.accept(scope,uuid,intake);
        return ResponseEntity.status(reply.status()).location(location(businessId,reply.body().jobId())).body(reply.body());
    }
    @Operation(summary="Restore latest Twin build Job")
    @GetMapping("/twins/build-job")
    public Job buildJob(@PathVariable String businessId,@PathVariable String storeId,@Parameter(hidden=true) HttpServletRequest request){
        Scope scope=scope(request,businessId,storeId);var envelope=client.current(scope);
        if(!scope.storeId().equals(envelope.storeId()))throw new BusinessException(ErrorCode.JOB_NOT_FOUND);
        return RestTwinClient.publicJob(envelope.job());
    }
    @Operation(summary="Read current frozen Twin (TWIN-02)")
    @GetMapping("/twins/current")
    public ResponseEntity<Twin> current(@PathVariable String businessId,@PathVariable String storeId,@Parameter(hidden=true) HttpServletRequest request){
        return twin(businessId,storeId,request,null);
    }
    @Operation(summary="Read frozen Twin version (TWIN-03)")
    @GetMapping("/twins/{twinVersion}")
    public ResponseEntity<Twin> version(@PathVariable String businessId,@PathVariable String storeId,@PathVariable String twinVersion,
        @Parameter(hidden=true) HttpServletRequest request){return twin(businessId,storeId,request,version(twinVersion));}
    @Operation(summary="Read frozen partial baseline (TWIN-05)")
    @ApiResponse(responseCode="200",content=@Content(schema=@Schema(implementation=Baseline.class)))
    @GetMapping("/baseline")
    public ResponseEntity<Map<String,Object>> baseline(@PathVariable String businessId,@PathVariable String storeId,
        @RequestParam(required=false) String twinVersion,@RequestParam(required=false) String include,
        @Parameter(hidden=true) HttpServletRequest request){
        Scope scope=scope(request,businessId,storeId);Long v=twinVersion==null?null:version(twinVersion);validateInclude(include);
        Baseline b;
        try {b=client.baseline(scope,v,include);}
        catch(BusinessException absent){throw publicAbsence(absent,ErrorCode.BASELINE_NOT_READY);}
        Baseline publicBody=new Baseline(businessId,storeId,b.twinVersion(),b.asOf(),b.baseDate(),b.availability(),b.simulationReady(),
            b.limitations(),b.baselineId(),b.baseMonth(),b.forecastBasis(),b.engineVersion(),b.minimumReserveAmount(),b.summary(),
            b.dailyRisk(),b.monthlyRisk(),b.costComponents(),b.baselineOperatingExpenseMonthly(),b.monthly(),b.daily(),b.currentMonthBasis(),b.notice());
        return ResponseEntity.ok().eTag("\""+b.twinVersion()+"\"").body(selectedBaseline(publicBody,include));
    }
    /** Top-level allowlist keeps requested sections conditional; NullNode defeats global NON_NULL for unknown money. */
    private static Map<String,Object> selectedBaseline(Baseline b,String include){
        var result=new LinkedHashMap<String,Object>();
        result.put("businessId",b.businessId());result.put("storeId",b.storeId());result.put("twinVersion",b.twinVersion());
        result.put("asOf",b.asOf());result.put("baseDate",b.baseDate());result.put("availability",b.availability());
        result.put("simulationReady",b.simulationReady());result.put("limitations",b.limitations());
        result.put("baselineId",b.baselineId());result.put("baseMonth",b.baseMonth());result.put("forecastBasis",b.forecastBasis());
        result.put("engineVersion",nullable(b.engineVersion()));result.put("minimumReserveAmount",nullable(b.minimumReserveAmount()));
        result.put("summary",b.summary());result.put("dailyRisk",nullable(b.dailyRisk()));result.put("monthlyRisk",nullable(b.monthlyRisk()));
        result.put("costComponents",b.costComponents());result.put("baselineOperatingExpenseMonthly",b.baselineOperatingExpenseMonthly());
        if(include==null || include.contains("monthly"))result.put("monthly",nullable(b.monthly()));
        if(include==null || include.contains("daily"))result.put("daily",nullable(b.daily()));
        result.put("currentMonthBasis",b.currentMonthBasis());result.put("notice",b.notice());
        return result;
    }
    private static Object nullable(Object value){return value==null?tools.jackson.databind.node.NullNode.getInstance():value;}
    private ResponseEntity<Twin> twin(String businessId,String storeId,HttpServletRequest request,Long version){
        Scope scope=scope(request,businessId,storeId);Twin t;
        try {t=client.twin(scope,version);}
        catch(BusinessException absent){throw publicAbsence(absent,version==null?ErrorCode.TWIN_NOT_FOUND:ErrorCode.TWIN_VERSION_NOT_FOUND);}
        Twin publicBody=new Twin(businessId,storeId,t.twinVersion(),t.asOf(),t.baseDate(),t.availability(),t.simulationReady(),
            t.limitations(),t.createdAt(),t.currentCash(),t.dataRange(),t.confidence(),t.recurringOutflows(),t.recurringInflows(),
            t.scheduledCashflows(),t.settlementPattern(),t.assumptions(),t.versions(),t.sourceWatermark(),t.diagnostic());
        return ResponseEntity.ok().eTag("\""+t.twinVersion()+"\"").body(publicBody);
    }
    private Scope scope(HttpServletRequest request,String businessId,String storeId){
        var permissions=context.permissions(request);long user=GatewayUserContext.requireInternalUserId(permissions);
        var access=permissions.access(businessId).orElseThrow(BusinessException::notFound);
        if(user<=0 || !access.hasInternalMapping())throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        Long store=access.internalStoreIds().get(storeId);
        if(!access.storeIds().contains(storeId) || store==null || store<=0)throw BusinessException.notFound();
        return new Scope(user,access.internalBusinessId(),store,GatewayUserContext.requestId(request));
    }
    private static UUID key(String value){
        try {if(value==null || !value.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}"))throw new IllegalArgumentException();return UUID.fromString(value);}
        catch(IllegalArgumentException bad){throw new BusinessException(ErrorCode.VALIDATION_ERROR);}
    }
    private static Long version(String value){
        if(value==null || !value.matches("[1-9][0-9]*"))throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        try {return Long.parseLong(value);}catch(NumberFormatException bad){throw new BusinessException(ErrorCode.VALIDATION_ERROR);}
    }
    private static void validateInclude(String include){
        if(include==null)return;var seen=new HashSet<String>();
        for(String part:include.split(",",-1))if(!Set.of("daily","monthly").contains(part) || !seen.add(part))
            throw new BusinessException(ErrorCode.VALIDATION_ERROR);
    }
    private static URI location(String businessId,String jobId){return URI.create("/api/v1/businesses/"+businessId+"/jobs/"+jobId);}
    private static BusinessException publicAbsence(BusinessException cause,ErrorCode routeCode){
        return cause.errorCode()==ErrorCode.RESOURCE_NOT_FOUND?new BusinessException(routeCode):cause;
    }
}
