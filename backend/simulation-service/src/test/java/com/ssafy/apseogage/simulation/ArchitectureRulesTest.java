package com.ssafy.apseogage.simulation;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 아키텍처 규칙을 <b>테스트로</b> 강제한다.
 *
 * <p>가이드 §1-3 과 CLAUDE.md 에 적어둔 규칙은 읽지 않으면 지켜지지 않는다.
 * 여기 있는 규칙은 {@code ./gradlew test} 가 막는다. 리뷰어의 기억력에 의존하지 않는다.
 *
 * <p>규칙을 바꿔야 한다면 이 파일을 고치는 것이 정상 경로다.
 * 다만 <b>왜</b> 바꾸는지 커밋 메시지에 남긴다 — 규칙을 지우는 것은 설계 결정이다.
 */
class ArchitectureRulesTest {

	private static final String ROOT = "com.ssafy.apseogage.simulation";

	private final JavaClasses classes = new ClassFileImporter()
			.withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
			.importPackages(ROOT);

	// ────────────────────────────────────────────────────────────
	// engine/domain — 순수 도메인 (NFR-001, FR-BT-003)
	// ────────────────────────────────────────────────────────────

	@Test
	@DisplayName("engine.domain 은 Spring 에 의존하지 않는다")
	void engineDomainHasNoSpringDependency() {
		ArchRule rule = noClasses()
				.that().resideInAPackage(ROOT + ".engine.domain..")
				.should().dependOnClassesThat().resideInAnyPackage("org.springframework..")
				.because("""
						엔진이 Spring 컨테이너를 필요로 하면 컨테이너 없이 테스트할 수 없고, \
						@Autowired 로 Repository 가 새어 들어와 결정론(NFR-001)이 깨진다. \
						new SimulationEngine() 으로 만들 수 있어야 한다.""");

		rule.check(classes);
	}

	@Test
	@DisplayName("engine.domain 은 JPA 에 의존하지 않는다")
	void engineDomainHasNoJpaDependency() {
		ArchRule rule = noClasses()
				.that().resideInAPackage(ROOT + ".engine.domain..")
				.should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..")
				.because("""
						@Entity 를 붙이는 순간 도메인 모델이 테이블 구조에 묶인다. \
						엔진은 Twin Snapshot 을 인자로 받고, 영속화는 run/ 이 한다.""");

		rule.check(classes);
	}

	@Test
	@DisplayName("engine.domain 은 Repository 를 부르지 않는다 — Twin Snapshot 을 인자로 받는다")
	void engineDomainDoesNotCallRepositories() {
		ArchRule rule = noClasses()
				.that().resideInAPackage(ROOT + ".engine.domain..")
				.should().dependOnClassesThat().haveSimpleNameEndingWith("Repository")
				.because("""
						엔진이 Twin 을 직접 조회하면 (1) Scenario 가 Financial 스키마에 의존하고 \
						(2) 같은 입력이어도 그 사이 Twin 이 바뀌면 결과가 달라지며 \
						(3) 후보 100개를 평가하면 Twin 을 100번 가져온다. \
						1 SimulationRun = 1 Twin Snapshot (CLAUDE.md 6).""");

		rule.check(classes);
	}

	@Test
	@DisplayName("engine.domain 은 현재 시각을 읽지 않는다 — 기준일을 인자로 받는다")
	void engineDomainDoesNotReadCurrentTime() {
		ArchRule rule = noClasses()
				.that().resideInAPackage(ROOT + ".engine.domain..")
				.should().callMethodWhere(isNowCall())
				.because("""
						지금 시각을 안에서 읽으면 같은 입력으로 돌려도 어제와 오늘의 결과가 달라지고 \
						(NFR-001 위반), 백테스트에서 과거 시점 기준으로 돌릴 방법이 없어진다 (FR-BT-003). \
						기준일은 PlanningPeriod 로 주입한다.""");

		rule.check(classes);
	}

	/**
	 * BR-046 비율(reserveRatio) 계산에 {@code BigDecimal}이 필요한 값 객체 (BE-024,
	 * Spec 2026-09-11-dashboard-goal-metrics §핵심 설계 6). 금액 자체는 이 타입들도 전부
	 * {@link com.ssafy.apseogage.simulation.engine.domain.Money}만 쓴다 — {@code BigDecimal}은
	 * 비율(reserveRatio)이거나 비율 곱을 원 단위로 떨어뜨리는 중간 계산에만 쓰인다.
	 *
	 * <p><b>이 예외는 {@code BigDecimal} 규칙에만 적용한다.</b> {@code Double}·{@code Float} 금지는
	 * 예외 없이 전체 {@code engine.domain}에 그대로 적용한다 — 두 규칙을 하나로 묶으면 예외가 늘 때마다
	 * 부동소수점 금지까지 함께 풀린다(REVIEW MEDIUM-4, 2026-09-11 재검토,
	 * `docs/APSEOGAGE_PROJECT_SETUP_GUIDE.md` "규칙은 여기서 멈춘다").
	 */
	private static final java.util.Set<String> BIG_DECIMAL_RATIO_TYPES =
			java.util.Set.of("OperatingPolicy", "TwelveMonthSummary", "MonthlyGoals",
					// BE-025, Spec 2026-09-11-baseline-plan-comparison §핵심 설계 3 — share(0.0~1.0)는
					// 원 단위 금액이 아니라 비율 자체다. CauseContribution(AI-06)과 저장 계약이 이미
					// BigDecimal share 를 쓰고 있어 같은 타입으로 맞춘다.
					"CauseAttribution", "CardAttribution");

	@Test
	@DisplayName("engine.domain 은 금액에 부동소수점(Double/Float)을 쓰지 않는다 (FR-NORM-003) — 예외 없음")
	void engineDomainUsesNoFloatingPointTypes() {
		ArchRule rule = noClasses()
				.that().resideInAPackage(ROOT + ".engine.domain..")
				.should().dependOnClassesThat().haveFullyQualifiedName("java.lang.Double")
				.orShould().dependOnClassesThat().haveFullyQualifiedName("java.lang.Float")
				.because("""
						모든 금액은 원 단위 정수다. Double/Float 는 반올림 오차를 만들고 \
						'반복 실행 결과가 원 단위까지 같다'(FR-SIM-002)를 만족할 수 없다. \
						BigDecimal 과 달리 이 규칙에는 예외를 두지 않는다 — 비율 계산도 \
						BigDecimal 로 충분하다.""");

		rule.check(classes);
	}

	@Test
	@DisplayName("engine.domain 은 금액에 BigDecimal 을 쓰지 않는다 (FR-NORM-003) — 비율 전용 값 객체만 예외")
	void engineDomainUsesNoBigDecimalForAmounts() {
		ArchRule rule = noClasses()
				.that().resideInAPackage(ROOT + ".engine.domain..")
				.and(new DescribedPredicate<JavaClass>(
						"BR-046 비율 계산에 BigDecimal 이 필요한 값 객체가 아님") {
					@Override
					public boolean test(JavaClass javaClass) {
						return !BIG_DECIMAL_RATIO_TYPES.contains(javaClass.getSimpleName());
					}
				})
				.should().dependOnClassesThat().haveFullyQualifiedName("java.math.BigDecimal")
				.because("""
						모든 금액은 원 단위 정수다. BigDecimal 을 금액에 쓰면 '반복 실행 결과가 \
						원 단위까지 같다'(FR-SIM-002)를 만족할 수 없다. \
						OperatingPolicy.reserveRatio·TwelveMonthSummary/MonthlyGoals 의 비율 곱 계산과 \
						CauseAttribution/CardAttribution 의 share(0.0~1.0)는 \
						BR-046·FR-SIM-012 이 요구하는 비율(원 단위가 아닌 소수) 자체라 예외로 둔다 \
						(BE-024, Spec 2026-09-11-dashboard-goal-metrics §핵심 설계 6; \
						BE-025, Spec 2026-09-11-baseline-plan-comparison §핵심 설계 3).""");

		rule.check(classes);
	}

	// ────────────────────────────────────────────────────────────
	// 패키지 구조 — 기능 우선 (가이드 §1-3)
	// ────────────────────────────────────────────────────────────

	@Test
	@DisplayName("서비스 최상위에 domain / application 패키지를 두지 않는다")
	void noLayerFirstPackagesAtServiceRoot() {
		ArchRule rule = noClasses()
				.that().resideInAnyPackage(
						ROOT + ".domain..",
						ROOT + ".application..",
						ROOT + ".infrastructure..",
						ROOT + ".presentation..")
				.should().beTopLevelClasses()
				.because("""
						레이어 우선 구조({서비스}/domain/**)는 기능 하나를 고칠 때 4개 폴더를 오가게 만들고 \
						여러 명이 같은 폴더를 동시에 건드려 충돌한다. \
						기능 우선({서비스}/{기능}/{레이어})로 간다.""")
				// ArchUnit 은 that() 에 걸리는 클래스가 0개면 기본적으로 실패한다.
				// 이 규칙은 "그런 패키지가 아예 없어야 한다"는 뜻이라 0개가 정상이다.
				.allowEmptyShould(true);

		rule.check(classes);
	}

	@Test
	@DisplayName("Scenario 는 다른 서비스 패키지를 import 하지 않는다")
	void noCrossServiceDependency() {
		ArchRule rule = noClasses()
				.that().resideInAPackage(ROOT + "..")
				.should().dependOnClassesThat().resideInAnyPackage(
						"com.ssafy.apseogage.gateway..",
						"com.ssafy.apseogage.auth..",
						"com.ssafy.apseogage.financial..",
						"com.ssafy.apseogage.notification..")
				.because("""
						서비스를 나눈 이유가 배포와 스키마를 분리하기 위해서인데 \
						컴파일 의존성이 생기면 그 경계가 다시 붙는다. \
						데이터가 필요하면 Internal REST · Kafka Event · Snapshot Contract 를 쓴다 (CLAUDE.md 6).""");

		rule.check(classes);
	}

	// ────────────────────────────────────────────────────────────

	/**
	 * {@code LocalDate.now()} · {@code Instant.now()} 같은 "지금 시각" 호출을 잡는다.
	 *
	 * <p>인자 없는 {@code now()} 만 막는다. {@code LocalDate.now(clock)} 은 시계를 주입받는
	 * 형태라 결정론을 깨지 않는다.
	 */
	private static DescribedPredicate<JavaMethodCall> isNowCall() {
		return new DescribedPredicate<>("현재 시각을 읽는 호출 (LocalDate.now() 등)") {
			@Override
			public boolean test(JavaMethodCall call) {
				JavaClass owner = call.getTargetOwner();
				return "now".equals(call.getName())
						&& call.getTarget().getRawParameterTypes().isEmpty()
						&& (owner.getPackageName().startsWith("java.time")
								|| owner.isEquivalentTo(System.class));
			}
		};
	}
}
