package com.ssafy.apseogage.gateway.importfile;

import com.ssafy.apseogage.gateway.auth.application.UserPermissions;
import com.ssafy.apseogage.gateway.auth.web.GatewayUserContext;
import com.ssafy.apseogage.gateway.common.error.*;
import com.ssafy.apseogage.gateway.importfile.ImportResponses.*;
import com.ssafy.apseogage.gateway.importfile.RestDeliveryImportClient.Scope;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping(value="/api/v1/businesses/{businessId}",produces=MediaType.APPLICATION_JSON_VALUE)
@Tag(name="File Import",description="쿠팡이츠 XLSX 명세와 POS 표준 CSV 저장. Job 조회/재시도는 Financial IMPORT만 지원한다.")
public class DeliveryImportGatewayController {
    private final GatewayUserContext context;
    private final RestDeliveryImportClient client;
    public DeliveryImportGatewayController(GatewayUserContext context,RestDeliveryImportClient client) {
        this.context=context;this.client=client;
    }
    @Operation(summary="파일 검증 (IMP-01)",description="DELIVERY_SETTLEMENT / COUPANG_EATS XLSX 또는 POS_STANDARD / POS_STANDARD CSV, 최대 20 MiB. 원본 저장 후 검증 ID를 반환한다.")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required=true,content=@Content(mediaType=MediaType.MULTIPART_FORM_DATA_VALUE,schema=@Schema(implementation=Upload.class)))
    @PostMapping(value="/stores/{storeId}/imports/validate",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public Validation validate(@PathVariable String businessId,@PathVariable String storeId,
        @Parameter(hidden=true) @RequestPart MultipartFile file,
        @Parameter(hidden=true) @RequestParam String importType,@Parameter(hidden=true) @RequestParam String platform,
        @Parameter(hidden=true) HttpServletRequest request) {
        Scope scope=storeScope(request,businessId,storeId);
        if(!supportedPair(importType,platform))
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE_TYPE);
        return client.validate(scope,file,importType,platform);
    }
    @Operation(summary="파일 Import 실행 (IMP-02)",description="영속 Job/Outbox 접수. 202 신규, 동일 키/요청 재조회는 200. Location은 실제 접수 Job이다.")
    @ApiResponses({@ApiResponse(responseCode="202",description="신규 접수",content=@Content(schema=@Schema(implementation=Acceptance.class))),
        @ApiResponse(responseCode="200",description="멱등 재조회",content=@Content(schema=@Schema(implementation=Acceptance.class)))})
    @PostMapping(value="/stores/{storeId}/imports",consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Acceptance> accept(@PathVariable String businessId,@PathVariable String storeId,
        @RequestHeader("Idempotency-Key") UUID key,@RequestBody Intake body,@Parameter(hidden=true) HttpServletRequest request) {
        Scope scope=storeScope(request,businessId,storeId);
        if(body.validationId()==null || body.validationId().isBlank() || body.errorRowPolicy()==null)
            throw new BusinessException(ErrorCode.VALIDATION_ERROR);
        var reply=client.accept(scope,key,body);
        return ResponseEntity.status(reply.status()).location(location(businessId,reply.body().jobId())).body(reply.body());
    }
    @Operation(summary="Import 결과 조회 (IMP-03)",description="명세 저장 성공은 현금흐름 반영을 뜻하지 않는다. 미확인 매출 기간은 null이다.")
    @GetMapping("/stores/{storeId}/imports/{importId}")
    public Result result(@PathVariable String businessId,@PathVariable String storeId,@PathVariable String importId,
        @Parameter(hidden=true) HttpServletRequest request) {
        return client.result(storeScope(request,businessId,storeId),importId);
    }
    @Operation(summary="Import Job 조회 (JOB-01)",description="Financial IMPORT Job만 조회한다. Simulation 등 다른 소유자의 Job 조회는 이 구현 범위에 없다.")
    @GetMapping("/jobs/{jobId}")
    public Job job(@PathVariable String businessId,@PathVariable String jobId,@Parameter(hidden=true) HttpServletRequest request) {
        Access access=businessAccess(request,businessId);
        var wrapper=client.job(access.scope(),jobId);
        authorizeJobStore(access.business(),wrapper.storeId());
        return client.decode(wrapper.job(),Job.class);
    }
    @Operation(summary="Import Job 재시도 (JOB-03)",description="먼저 원본 Job 매장 권한을 확인한 뒤 같은 원본/정책으로 새 IMPORT Job을 접수한다. Financial IMPORT만 지원한다.")
    @ApiResponses({@ApiResponse(responseCode="202",description="새 재시도 Job",content=@Content(schema=@Schema(implementation=RetryAcceptance.class))),
        @ApiResponse(responseCode="200",description="멱등 재조회",content=@Content(schema=@Schema(implementation=RetryAcceptance.class)))})
    @PostMapping("/jobs/{jobId}/retry")
    public ResponseEntity<RetryAcceptance> retry(@PathVariable String businessId,@PathVariable String jobId,
        @RequestHeader("Idempotency-Key") UUID key,@Parameter(hidden=true) HttpServletRequest request) {
        Access access=businessAccess(request,businessId);
        var existing=client.job(access.scope(),jobId);
        authorizeJobStore(access.business(),existing.storeId());
        var reply=client.retry(access.scope().forStore(existing.storeId()),jobId,key);
        return ResponseEntity.status(reply.status()).location(location(businessId,reply.body().jobId())).body(reply.body());
    }
    private record Access(UserPermissions.BusinessAccess business,Scope scope) {}
    private Access businessAccess(HttpServletRequest request,String id) {
        var permissions=context.permissions(request);
        long userId=GatewayUserContext.requireInternalUserId(permissions);
        var access=permissions.access(id).orElseThrow(BusinessException::notFound);
        if(userId<=0 || !access.hasInternalMapping()) throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        return new Access(access,new Scope(userId,access.internalBusinessId(),null,GatewayUserContext.requestId(request)));
    }
    private Scope storeScope(HttpServletRequest request,String businessId,String storeId) {
        Access access=businessAccess(request,businessId);
        Long id=access.business().internalStoreIds().get(storeId);
        if(!access.business().storeIds().contains(storeId) || id==null || id<=0) throw BusinessException.notFound();
        return access.scope().forStore(id);
    }
    private static void authorizeJobStore(UserPermissions.BusinessAccess access,long store) {
        boolean allowed=access.storeIds().stream().anyMatch(id -> Long.valueOf(store).equals(access.internalStoreIds().get(id)));
        if(!allowed) throw new BusinessException(ErrorCode.JOB_NOT_FOUND);
    }
    private static URI location(String businessId,String jobId) {
        if(jobId==null || !jobId.matches("job_[A-Za-z0-9]+")) throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        return URI.create("/api/v1/businesses/"+businessId+"/jobs/"+jobId);
    }
    private static boolean supportedPair(String importType,String platform) {
        return ("DELIVERY_SETTLEMENT".equals(importType) && "COUPANG_EATS".equals(platform))
            || ("POS_STANDARD".equals(importType) && "POS_STANDARD".equals(platform));
    }
}
