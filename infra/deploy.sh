#!/usr/bin/env bash
#
# 배포 · Health 판정 · 실패 시 자동 롤백 (체크리스트 §7, 가이드 §7-3/§7-4).
#
# "컨테이너가 떴다" 가 아니라 "정상 동작하는 버전이 배포됐다" 까지 판정한다.
#
# 사용:
#   bash infra/deploy.sh              # HEAD 의 short SHA 를 배포
#   bash infra/deploy.sh 601b345      # 특정 태그 배포 (수동 롤백에도 쓴다)
#
# 수동 롤백은 이 스크립트로 한다. `IMAGE_TAG=x docker compose up -d` 로 직접 하면
# .env 는 그대로 남아 다음 `up -d` 가 옛 태그로 되돌린다 — 실제로 검증 중에 재현됐다.
# 이 스크립트는 .env 를 함께 고치므로 그런 어긋남이 생기지 않는다.
#
# 흐름:
#   이전 버전 기록 → 빌드 → up -d → Health 대기
#        성공 → CURRENT 갱신, 종료 0
#        실패 → 이전 버전으로 되돌리고 Health 재확인, 종료 1
#
# Secret 을 출력하지 않는다. .env 값을 echo 하지 않고, 실패 시에도 컨테이너 로그의
# 마지막 몇 줄만 보여준다 (Spring 은 기동 로그에 접속정보를 찍지 않는다).

set -uo pipefail

# 동시 배포 차단.
#
# Jenkins 는 disableConcurrentBuilds() 로 막혀 있지만, 사람이 SSH 로 이 스크립트를
# 직접 실행하는 경로는 막혀 있지 않았다. 그러면 두 프로세스가 .env 수정 ·
# docker compose up · CURRENT_VERSION 갱신을 동시에 해서 배포가 뒤엉킨다.
#
# -n: 기다리지 않고 즉시 실패한다. 배포를 큐에 쌓는 것보다 명확히 거절하는 편이 낫다.
#
# flock 유무를 먼저 확인한다. 없는 환경(예: Git Bash)에서 `flock -n` 은
# "command not found" 로 실패하는데, 그걸 "락 획득 실패" 로 오해하면
# 배포가 없는데도 "다른 배포가 진행 중" 이라는 틀린 메시지를 낸다.
if command -v flock >/dev/null 2>&1; then
    exec 200>/var/lock/apseogage-deploy.lock
    if ! flock -n 200; then
        echo "ERROR: 다른 배포가 진행 중이다. 끝난 뒤 다시 실행한다." >&2
        echo "       확인: sudo docker compose -f docker-compose.prod.yml ps" >&2
        exit 1
    fi
else
    echo "WARNING: flock 이 없어 동시 배포를 막을 수 없다." >&2
    echo "         운영 EC2(Ubuntu)에는 util-linux 로 기본 설치돼 있다." >&2
    echo "         이 경고가 배포 로그에 보이면 실행 환경을 확인한다." >&2
fi

cd "$(dirname "$0")/.."
REPO_ROOT="$(pwd)"

COMPOSE="docker compose -f docker-compose.prod.yml"
STATE_DIR="/home/ubuntu/.apseogage"
CURRENT_FILE="$STATE_DIR/CURRENT_VERSION"
PREVIOUS_FILE="$STATE_DIR/PREVIOUS_VERSION"

# Spring 앱 6~7개의 start_period 가 60s 다. 그보다 넉넉해야 정상 배포를 실패로 오판하지 않는다.
#
# 기동이 직렬화돼 있다: postgres → auth-service → gateway-api → nginx.
# financial-batch 와 simulation-b 도 각각 api/A 를 기다리므로 계층이 더 늘었다.
# 계층마다 healthcheck interval(30s)만큼 밀리므로 여유를 뒀다.
HEALTH_TIMEOUT="${HEALTH_TIMEOUT:-420}"
HEALTH_INTERVAL=10

# 평시 기동 컨테이너 수 **하한**.
#
# nginx · gateway-api · auth-service · financial-service · financial-batch
# · simulation-service · ai-service · notification-service · postgres · redis · kafka = 11
#
# `-eq` 가 아니라 `-ge` 로 비교한다. Simulation Server B 는 `--profile scale` 로만 떠서
# 평시 11 / 확장 12 다. 어느 쪽으로 상수를 고정해도 나머지 상태에서 정상 배포가 롤백된다.
EXPECTED_CONTAINERS=11

# 이미지 이름 접두사. Registry 주소가 아니다 (OQ-008).
# .env 의 REGISTRY 와 같은 값이어야 한다 — 접두사를 바꾸면 롤백 검사가 어긋난다.
REGISTRY_PREFIX="${REGISTRY:-apseogage}"

mkdir -p "$STATE_DIR"

log() { echo "[$(date '+%H:%M:%S')] $*"; }
fail() { echo "[$(date '+%H:%M:%S')] ERROR: $*" >&2; }

# ── 배포할 버전 결정 ────────────────────────────────────────
TARGET="${1:-$(git rev-parse --short HEAD)}"
PREVIOUS="$(cat "$CURRENT_FILE" 2>/dev/null || echo "")"

log "배포 대상 : $TARGET"
log "이전 버전 : ${PREVIOUS:-(없음 — 첫 배포)}"

# ── Health 판정 ─────────────────────────────────────────────
#
# 2단계로 본다. 컨테이너가 healthy 라고 서비스가 정상인 것은 아니다.
#   1) 컨테이너가 11개 이상 healthy   — 인프라 포함 기동 확인
#   2) Gateway 집계 Health 가 UP      — 하위 서비스까지 실제 응답 확인 (가이드 §7-2)
#
# 2단계는 Simulation Server B 를 optional 로 다루므로(apseogage.health.optional)
# B 가 꺼져 있어도 UP 이다. 대상은 병렬로 측정돼 응답이 ~3초다.
check_health() {
    local deadline=$(( SECONDS + HEALTH_TIMEOUT ))

    while [ $SECONDS -lt $deadline ]; do
        local healthy
        # '(healthy)' 로 정확히 센다. 'healthy' 로 세면 'Up 2 minutes (unhealthy)' 도
        # 부분문자열 매치로 잡혀서, 절반이 unhealthy 인데 통과로 오판한다.
        healthy=$($COMPOSE ps --format '{{.Status}}' 2>/dev/null | grep -c '(healthy)')

        if [ "$healthy" -ge "$EXPECTED_CONTAINERS" ]; then
            # 컨테이너는 다 떴다. Gateway 가 하위 서비스를 실제로 부를 수 있는지 확인한다.
            local body
            body=$($COMPOSE exec -T gateway-api \
                       curl -sf --max-time 10 http://localhost:8080/internal/health 2>/dev/null)

            if echo "$body" | grep -q '"status":"UP"'; then
                log "Health OK — 컨테이너 $healthy(>=$EXPECTED_CONTAINERS), Gateway 집계 UP"
                echo "$body"
                return 0
            fi
            log "컨테이너 $healthy/$EXPECTED_CONTAINERS healthy, Gateway 집계 대기 중"
        else
            log "컨테이너 $healthy/$EXPECTED_CONTAINERS healthy — 대기"
        fi

        sleep "$HEALTH_INTERVAL"
    done

    fail "Health 판정 실패 (${HEALTH_TIMEOUT}s 초과)"
    $COMPOSE ps --format '  {{.Name}}  {{.Status}}' >&2
    return 1
}

# ── 기동 ────────────────────────────────────────────────────
#
# ⚠ 이 스크립트는 Kafka 토픽을 만들지 않는다.
#
# auto.create.topics.enable=false 라 토픽은 명시적으로 만들어야 하고,
# 그건 배포마다 할 일이 아니다. 토픽은 kafka-data 볼륨에 남아 재배포를 넘어 유지된다
# (compose 의 KAFKA_LOG_DIRS 참고 — 이게 없으면 컨테이너 쓰기 레이어에 쌓여 사라졌다).
#
# 한 번만 돌리면 되는 경우:
#   - 볼륨을 비운 뒤 첫 배포 (docker compose down -v 이후)
#   - KAFKA_LOG_DIRS 수정이 처음 반영되는 배포
#
#   docker exec -i apseogage-kafka-1 bash < infra/kafka/create-topics.sh
#
# 컨테이너명이 `-1` 로 끝나는 이유: docker-compose.prod.yml 에는 container_name 이 없어
# Compose 가 `<project>-<service>-<index>` 로 이름을 만든다. `apseogage-kafka` 로 쓰면
# `No such container` 가 난다 (local compose 에만 container_name 이 있다).
#
# 멱등하므로 확신이 없으면 그냥 돌린다. 이미 있으면 건너뛴다.
start_version() {
    local tag="$1"
    sed -i "s/^IMAGE_TAG=.*/IMAGE_TAG=$tag/" .env
    $COMPOSE up -d --remove-orphans
}

# ── 1. 빌드 ─────────────────────────────────────────────────
log "===== 빌드 ====="
if ! bash infra/build-images.sh "$TARGET"; then
    fail "빌드 실패. 배포하지 않는다 — 실행 중인 ${PREVIOUS:-현재} 버전은 그대로 유지된다."
    exit 1
fi

# ── 2. 배포 ─────────────────────────────────────────────────
log "===== 배포 ($TARGET) ====="
if ! start_version "$TARGET"; then
    fail "compose up 실패"
    # up 자체가 실패해도 롤백을 시도한다. 일부만 새 버전으로 바뀌었을 수 있다.
    [ -n "$PREVIOUS" ] && { log "롤백 시도 → $PREVIOUS"; start_version "$PREVIOUS"; }
    exit 1
fi

# ── 3. Health 판정 ──────────────────────────────────────────
log "===== Health 판정 (최대 ${HEALTH_TIMEOUT}s) ====="
if check_health; then
    echo "$TARGET" > "$CURRENT_FILE"
    [ -n "$PREVIOUS" ] && echo "$PREVIOUS" > "$PREVIOUS_FILE"
    log "===== 배포 성공: $TARGET ====="
    exit 0
fi

# ── 4. 자동 롤백 ────────────────────────────────────────────
fail "배포한 $TARGET 이 Health 를 통과하지 못했다."
$COMPOSE logs --tail=15 gateway-api >&2 2>/dev/null || true

if [ -z "$PREVIOUS" ]; then
    fail "이전 버전 기록이 없어 롤백할 수 없다 (첫 배포). 서비스가 내려간 상태다."
    exit 1
fi

# 롤백 대상 이미지가 **전부** 있는지 확인한다.
#
# gateway-api 하나만 보면 안 된다. compose 는 7개 이미지를 참조하고, 그중 하나라도
# 없으면 up -d 가 "no such image" 로 실패한다. 그런데 depends_on 사슬 때문에
# auth-service 가 없으면 gateway-api 도 nginx 도 뜨지 못한다 → 80/443 이 함께 죽는다.
#
# 실제로 이런 상황이 생긴다: 새 서비스를 추가한 배포를 롤백할 때,
# 이전 SHA 에는 그 서비스의 이미지가 존재하지 않는다.
# 그때는 **시도해서 더 망가뜨리지 말고** 멈추고 사람을 부른다.
#
# 목록은 infra/build-images.sh 의 BUILDS 와 같아야 한다.
ROLLBACK_IMAGES=(
    gateway-api
    auth-service
    financial-service
    simulation-service
    notification-service
    ai-service
    frontend
)

missing=()
for name in "${ROLLBACK_IMAGES[@]}"; do
    docker image inspect "$REGISTRY_PREFIX/$name:$PREVIOUS" >/dev/null 2>&1 || missing+=("$name")
done

if [ ${#missing[@]} -gt 0 ]; then
    fail "이전 버전($PREVIOUS)의 이미지가 없다: ${missing[*]}"
    fail "자동 롤백을 시도하지 않는다 — 시도하면 부분 기동으로 상태가 더 나빠진다."
    fail ""
    fail "수동 복구 — 보관한 옛 compose 로 되돌린다:"
    fail "       cp /home/ubuntu/rollback-$PREVIOUS.env .env"
    fail "       IMAGE_TAG=$PREVIOUS docker compose -f /home/ubuntu/rollback-$PREVIOUS-compose.yml up -d"
    fail "       echo $PREVIOUS > $CURRENT_FILE"
    fail ""
    fail "  ⚠ 'bash infra/build-images.sh $PREVIOUS' 를 쓰지 마라."
    fail "    그 명령은 **현재 checkout 코드에 옛 태그를 붙인다** — 가짜 롤백 대상이 된다."
    fail "    새 서비스를 추가한 배포라면 옛 코드에 그 모듈이 없어 이미지를 만들 수도 없다."
    fail "  B. 이전 compose 파일 사본이 있으면 그것으로 기동"
    fail "  런북: docs/environment/EC2-배포-런북.md §3-4 · §7"
    exit 1
fi

log "===== 자동 롤백 → $PREVIOUS ====="
# 실패한 버전을 기록해 둔다. Jenkins 실패 로그와 수동 조사에서
# "무엇이 깨졌는지" 를 알 수 있어야 한다. CURRENT 는 건드리지 않는다.
echo "$TARGET" > "$STATE_DIR/FAILED_VERSION"
echo "$PREVIOUS" > "$PREVIOUS_FILE"
start_version "$PREVIOUS"

if check_health; then
    log "===== 롤백 성공. $PREVIOUS 로 복구됐다 ====="
    # CURRENT 는 그대로 PREVIOUS 다 — 실패한 TARGET 을 기록하지 않는다.
    echo "$PREVIOUS" > "$CURRENT_FILE"
    exit 1   # 배포 자체는 실패다. Jenkins 가 빨간불이어야 한다.
fi

fail "롤백마저 Health 를 통과하지 못했다. 수동 개입이 필요하다."
fail "  런북: docs/environment/EC2-배포-런북.md §7"
exit 1
