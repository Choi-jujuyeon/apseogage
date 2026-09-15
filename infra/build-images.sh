#!/usr/bin/env bash
#
# 이미지 7개를 Commit SHA 로 태깅해 빌드한다.
#
# Registry 를 쓰지 않는다 (OQ-008). 빌드 머신과 실행 머신이 같은 EC2 이므로
# Docker 로컬 이미지 저장소가 보관 역할을 한다. 태그가 다르면 덮어쓰지 않으므로
# 이전 SHA 이미지가 남아 롤백이 가능하다.
#
# 사용:
#   bash infra/build-images.sh                 # HEAD 의 short SHA 로 태깅
#   bash infra/build-images.sh 601b345         # 태그를 직접 지정
#
# 빌드 후:
#   IMAGE_TAG=<sha> docker compose -f docker-compose.prod.yml up -d
#
# ⚠ docker system prune -a 를 쓰지 않는다. 실행 중이 아닌 이미지를 태그가 있어도
#   삭제하므로 롤백 대상이 전멸한다. 디스크 정리는 docker builder prune 을 쓴다.

set -euo pipefail

cd "$(dirname "$0")/.."
REPO_ROOT="$(pwd)"

REGISTRY="${REGISTRY:-apseogage}"
TAG="${1:-$(git rev-parse --short HEAD 2>/dev/null || echo "")}"

if [ -z "$TAG" ]; then
    echo "태그를 결정할 수 없다. git 저장소가 아니면 인자로 넘긴다: bash $0 <tag>" >&2
    exit 1
fi

# 커밋되지 않은 변경이 있으면 태그가 실제 커밋 내용과 달라진다.
if git rev-parse --git-dir >/dev/null 2>&1 && ! git diff-index --quiet HEAD -- 2>/dev/null; then
    echo "경고: 커밋되지 않은 변경이 있다. 태그 '$TAG' 가 커밋 내용과 일치하지 않는다." >&2
fi

echo "Registry(접두사) : $REGISTRY"
echo "태그             : $TAG"
echo

# 서비스명:Dockerfile경로:빌드컨텍스트
#
# 백엔드 5개는 컨텍스트가 저장소 루트다 — Dockerfile 이 gradlew·settings.gradle·backend/ 를
# 복사하기 때문이다. ai/frontend 는 자기 디렉터리만 쓴다.
BUILDS=(
    "gateway-api:backend/gateway-api/Dockerfile:."
    "auth-service:backend/auth-service/Dockerfile:."
    "financial-service:backend/financial-service/Dockerfile:."
    "simulation-service:backend/simulation-service/Dockerfile:."
    "notification-service:backend/notification-service/Dockerfile:."
    "ai-service:ai/ai-service/Dockerfile:ai/ai-service"
    "frontend:frontend/Dockerfile:frontend"
)

# 임시 태그로 전부 빌드한 뒤 마지막에 한꺼번에 최종 태그를 붙인다.
#
# 7개 중 일부만 성공한 상태로 배포하면 옛 이미지와 새 이미지가 섞인다.
# 실패하면 최종 태그가 하나도 안 만들어지므로, up -d 가 존재하지 않는 태그를 만나
# 즉시 실패한다 — 섞인 배포보다 낫다.
STAGING="build-in-progress-$$"
BUILT=()

cleanup_staging() {
    for name in "${BUILT[@]}"; do
        docker rmi "$REGISTRY/$name:$STAGING" >/dev/null 2>&1 || true
    done
}
trap cleanup_staging EXIT

# 프론트만 빌드 인자가 필요하다. Vite 는 `VITE_*` 를 빌드 시점에 번들로 굽는데
# `frontend/.env` 는 `.gitignore` 대상이라 배포 머신에는 없다 (S15P21A308-436).
# 값은 compose 가 이미 쓰고 있는 루트 `.env` 의 KAKAO_CLIENT_ID 하나를 재사용한다 —
# 같은 카카오 앱이므로 두 벌로 관리할 이유가 없다.
#
# `.env` 를 통째로 source 하지 않는다. 그러면 LLM 키·JWT 키까지 이 셸에 올라온다
# (docker-compose.prod.yml 의 "env_file 로 통째로 넣지 않는다" 와 같은 이유).
# `client_id` 는 인가 주소 쿼리로 나가는 공개값이라 번들에 있어도 된다. secret 은 넘기지 않는다.
KAKAO_CLIENT_ID="${KAKAO_CLIENT_ID:-$(
    sed -n 's/^[[:space:]]*KAKAO_CLIENT_ID=//p' "$REPO_ROOT/.env" 2>/dev/null \
        | tail -n1 | tr -d "\"' "
)}"
if [ -z "$KAKAO_CLIENT_ID" ]; then
    echo "경고: KAKAO_CLIENT_ID 가 비어 있다. 배포본에서 카카오 로그인 버튼이 비활성이 된다." >&2
fi

for entry in "${BUILDS[@]}"; do
    IFS=':' read -r name dockerfile context <<< "$entry"
    echo "===== BUILD $name ====="
    BUILD_ARGS=()
    if [ "$name" = "frontend" ]; then
        BUILD_ARGS=(--build-arg "VITE_KAKAO_CLIENT_ID=$KAKAO_CLIENT_ID")
    fi
    docker build \
        -f "$REPO_ROOT/$dockerfile" \
        -t "$REGISTRY/$name:$STAGING" \
        "${BUILD_ARGS[@]+"${BUILD_ARGS[@]}"}" \
        "$REPO_ROOT/$context"
    BUILT+=("$name")
done

echo
echo "===== 7개 전부 성공. 태그 '$TAG' 확정 ====="
for name in "${BUILT[@]}"; do
    docker tag "$REGISTRY/$name:$STAGING" "$REGISTRY/$name:$TAG"
    echo "  $REGISTRY/$name:$TAG"
done

echo
echo "배포:"
echo "  IMAGE_TAG=$TAG docker compose -f docker-compose.prod.yml up -d"
echo
# 롤백 가능한 태그를 센다.
#
# gateway-api 태그만 보면 안 된다. deploy.sh 의 자동 롤백은 7개 이미지가 **전부** 있어야
# 동작한다. 서비스를 추가한 배포 이후에는 이전 SHA 에 그 이미지가 없어서
# gateway-api 태그가 보여도 실제로는 롤백이 불가능하다.
echo "현재 보관 중인 태그 (7개가 다 있는 SHA 만 롤백 가능):"
docker images --format '{{.Repository}}:{{.Tag}}' \
    | grep "^$REGISTRY/" \
    | grep -v "build-in-progress" \
    | awk -F: -v n="${#BUILDS[@]}" '{ tag[$NF]++ } END {
          for (t in tag) printf "  %-12s %d/%d %s\n", t, tag[t], n,
              (tag[t] == n ? "✔ 롤백 가능" : "✘ 이미지 부족 — 자동 롤백 불가")
      }' \
    | sort -r
