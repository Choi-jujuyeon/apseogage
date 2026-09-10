package com.ssafy.apseogage.auth.auth.presentation;

import com.ssafy.apseogage.auth.auth.application.PasswordResetIssued;
import com.ssafy.apseogage.auth.auth.application.PasswordResetService;
import com.ssafy.apseogage.auth.common.api.ApiPaths;
import jakarta.validation.Valid;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 비밀번호 재설정 (AUTH-13·14 를 Gateway 가 여기로 라우팅한다).
 */
@RestController
@RequestMapping(ApiPaths.INTERNAL + "/auth")
public class PasswordResetController {

	private final PasswordResetService passwordResetService;
	private final PasswordResetResponseTiming responseTiming;

	public PasswordResetController(
			PasswordResetService passwordResetService,
			PasswordResetResponseTiming responseTiming) {
		this.passwordResetService = passwordResetService;
		this.responseTiming = responseTiming;
	}

	/**
	 * AUTH-13.
	 *
	 * <p>계정이 없어도 같은 202 를 돌려준다. 계약 §2 가 "존재·부재 이메일에 상태·본문·헤더
	 * 차이가 없어야 한다"고 못박고 있고, {@code Location} 도 반환하지 않는다 —
	 * 내부 발송 Job ID 를 노출하지 않기 위한 공통 202 규칙의 예외다.
	 *
	 * <p>발급된 Token 원문은 <b>응답에 넣지 않고 버린다.</b> 메일 발송 연동
	 * (S15P21A308-416)이 들어오면 그 쪽으로 넘긴다. 그때까지 사용자는 링크를 받지 못한다.
	 */
	@PostMapping("/password-reset-requests")
	@ResponseStatus(HttpStatus.ACCEPTED)
	public PasswordResetAcceptedResponse requestReset(
			@Valid @RequestBody AuthRequests.PasswordResetRequest request) {

		long startedAt = responseTiming.start();
		try {
			Optional<PasswordResetIssued> issued = passwordResetService.requestReset(request.email());
			// 결과를 응답에 반영하지 않는 것이 의도다. 분기하면 계정 존재 여부가 드러난다.
			issued.ifPresent(ignored -> {
				// 메일 발송 자리 (S15P21A308-416). 여기서 Token 원문을 로그로 남기지 않는다.
			});
			return PasswordResetAcceptedResponse.alwaysSame();
		} finally {
			// 트랜잭션과 DB 잠금이 끝난 뒤 HTTP 경계에서만 기다린다.
			responseTiming.pad(startedAt);
		}
	}

	/** AUTH-14. 성공하면 본문 없이 204 다. */
	@PostMapping("/password-resets")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void confirmReset(@Valid @RequestBody AuthRequests.PasswordResetConfirm request) {
		passwordResetService.confirmReset(request.token(), request.newPassword());
	}
}
