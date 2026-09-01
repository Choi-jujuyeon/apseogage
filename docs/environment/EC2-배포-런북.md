# EC2 배포 런북 (Phase 5~6)

> 대상 서버: `j15a308.p.ssafy.io` (43.201.146.153, ap-northeast-2)
> 접속 키: `privateDocs/J15A308T.pem` — **저장소에 커밋하지 않는다** (`.gitignore` 25·36행)
>
> 이 문서는 SSAFY 공용 가이드가 아니라 **앞서가게 전용 절차서**다.
> 컨테이너 9개·`.env` 값·스키마 초기화까지 이 프로젝트 기준으로 채워져 있다.

## 이 문서가 만드는 상태

```
j15a308.p.ssafy.io
└─ EC2 (Ubuntu)
   ├─ [앱] docker compose -f docker-compose.prod.yml   ← 9 컨테이너
   │   nginx(80/443) · edge · financial · scenario · notification
   │   · ai · postgres · redis · kafka
   └─ [배포] jenkins 컨테이너 (127.0.0.1:8080, 외부 비노출)
```

---

# 0. 사전 확인

## 0-1. pem 권한 (Windows)

`ssh` 가 `UNPROTECTED PRIVATE KEY FILE` 로 거부하면 상속 권한을 끊는다.

```powershell
icacls "privateDocs\J15A308T.pem" /inheritance:r
icacls "privateDocs\J15A308T.pem" /grant:r "$env:USERNAME:(R)"
```

## 0-2. 접속

```bash
ssh -i privateDocs/J15A308T.pem ubuntu@j15a308.p.ssafy.io
```

> **터미널을 2~3개 열어둔다.** 방화벽을 잘못 건드려 SSH 가 끊기면 복구 수단이 없다.
> (SSAFY ufw 가이드 1번이 같은 이야기를 한다)

## 0-3. Security Group — 여기서 정한 것이 실제 통제다

AWS 콘솔 → EC2 → 해당 인스턴스 → Security → Inbound rules

| 포트 | Source | 이유 |
|---|---|---|
| 22 | **팀원 IP만** | SSH. 전체 개방하면 무차별 대입 대상이 된다 |
| 80 | 0.0.0.0/0 | HTTPS 리다이렉트 + Let's Encrypt 갱신 |
| 443 | 0.0.0.0/0 | 서비스 |
| 8080 | **열지 않는다** | Jenkins 는 SSH 터널로만 접근 (7장) |
| 5432 / 6379 / 9092 | **열지 않는다** | prod compose 가 호스트 포트를 매핑하지 않는다 (NFR-009/010) |

### ⚠ ufw 로는 컨테이너 포트를 통제할 수 없다

SSAFY 가이드는 `sudo ufw allow 8080` 을 안내하지만, **Docker 는 ufw 를 우회한다.**

```
ufw 규칙      → iptables INPUT 체인 (서버 자신에게 온 패킷)
Docker 포트   → PREROUTING 에서 DNAT → FORWARD 체인 (INPUT 을 안 거친다)
                + Docker 가 FORWARD 에 자기 ACCEPT 규칙을 ufw 보다 앞에 넣는다
```

결과:

- `ufw allow 80` — **안 해도 이미 열려 있다**
- `ufw deny 8080` — **막히지 않는다.** 막았다고 믿는 것이 가장 위험하다

직접 확인:

```bash
sudo ufw status                              # 8080 이 없어도
sudo iptables -L DOCKER -n --line-numbers    # 여기에 ACCEPT 가 보인다
```

**컨테이너 포트 통제는 전부 Security Group 에서 한다.** ufw 는 SSH(22) 보호 용도로만 믿는다.

---

# 1. Docker 설치

```bash
sudo apt-get update
sudo apt-get install -y ca-certificates curl gnupg git

sudo install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg \
  | sudo gpg --dearmor -o /etc/apt/keyrings/docker.gpg
sudo chmod a+r /etc/apt/keyrings/docker.gpg

echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] \
https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo $VERSION_CODENAME) stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list > /dev/null

sudo apt-get update
sudo apt-get install -y docker-ce docker-ce-cli containerd.io \
                        docker-buildx-plugin docker-compose-plugin

# sudo 없이 쓰기 위해 그룹에 추가 — 반영하려면 재로그인해야 한다
sudo usermod -aG docker $USER
```

재로그인 후 검증:

```bash
docker --version
docker compose version   # v2. "docker-compose" (하이픈) 가 아니다
docker run --rm hello-world
```

## 1-1. 메모리 확인 — 여기서 걸리면 뒤가 전부 무의미하다

```bash
free -h
```

`docker-compose.prod.yml` 의 `mem_limit` 합계는 **약 4.3GB** 다.

```
nginx 128m + edge 512m + financial 512m + scenario 512m + notification 512m
+ ai 384m + postgres 768m + redis 192m + kafka 896m = 4,416m
```

- **8GB 미만이면 컨테이너가 `exit 137`(OOM Killer)로 죽는다.** t3.medium(4GB)에서는 기동조차 안 된다
- 8GB 라면 앱 4.3GB + OS 약 0.5GB → 여유 3GB 정도. Jenkins(약 1GB)를 얹어도 된다.
  **단 Jenkins 가 빌드를 돌리지 않을 때만** 그렇다 (7장 참고)

스왑이 없으면 최소한의 완충을 만들어 둔다.

```bash
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile
sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
free -h
```

---

# 2. 소스 배치

`docker-compose.prod.yml` 이 `./infra/nginx/`, `./infra/postgres/init` 을 상대경로로 마운트한다.
저장소가 서버에 있어야 한다.

```bash
cd /home/ubuntu
git clone <GitLab 저장소 URL> apseogage
cd apseogage
git checkout Develop
```

---

# 3. `.env` 작성

**`.env` 는 커밋하지 않는다.** `.env.example` 을 복사해 서버에서 직접 채운다.

```bash
cp .env.example .env
chmod 600 .env
```

## 3-1. 반드시 채워야 하는 값

| 키 | 값 | 비고 |
|---|---|---|
| `POSTGRES_DB` | `apseogage` | |
| `POSTGRES_USER` | `apseogage` | |
| `POSTGRES_PASSWORD` | 생성 | 관리자 계정 |
| `EDGE_DB_PASSWORD` | 생성 | `03-roles.sh` 가 계정을 만들 때 쓴다 |
| `FINANCIAL_DB_PASSWORD` | 생성 | |
| `SCENARIO_DB_PASSWORD` | 생성 | |
| `NOTIFICATION_DB_PASSWORD` | 생성 | |
| `REDIS_PASSWORD` | 생성 | |
| `KAFKA_CLUSTER_ID` | 아래 명령으로 생성 | **한 번 정하면 바꾸지 않는다** |
| `JWT_SECRET` | 생성 (32바이트 이상) | |
| `CI_HASH_SECRET` | 생성 | |
| `REGISTRY` | `apseogage` | **Registry 주소가 아니다.** 이미지 이름 접두사 (OQ-008) |
| `IMAGE_TAG` | 배포할 Commit SHA | `git rev-parse --short HEAD`. `latest` 금지 |

비밀번호 생성:

```bash
openssl rand -base64 24     # 각 비밀번호마다 한 번씩
openssl rand -base64 48     # JWT_SECRET
```

Kafka 클러스터 ID (**최초 1회만**):

```bash
docker run --rm apache/kafka:4.1.2 /opt/kafka/bin/kafka-storage.sh random-uuid
```

> 이 값을 나중에 바꾸면 `kafka-data` 볼륨과 불일치해서
> 브로커가 `InconsistentClusterIdException` 으로 기동 실패한다.

## 3-2. Phase 4 전까지 비워둬도 되는 값

`KAKAO_*` · `TOSS_*` · `PORTONE_*` · `LLM_API_KEY` · `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY`

`ADAPTER_*` 는 `mock` 으로 두면 외부 연동 없이 기동된다.

```bash
ADAPTER_FINANCIAL=mock
ADAPTER_POS=mock
ADAPTER_IDENTITY=mock
ADAPTER_LLM=mock
```

## 3-3. 검증

```bash
# 미정의 변수가 없는지 — 경고가 한 줄도 안 나와야 한다
docker compose -f docker-compose.prod.yml config -q

# 이미지 이름이 제대로 만들어졌는지 (REGISTRY/IMAGE_TAG 확인)
docker compose -f docker-compose.prod.yml config | grep "image:"
```

---

# 4. 이미지 빌드와 기동

## 4-0. Registry 를 쓰지 않는다 (OQ-008)

SSAFY GitLab 에는 Container Registry 가 없다. `lab.ssafy.com/v2/` 는
`service="dependency_proxy"` — Docker Hub pull-through 캐시이고 우리 이미지를 push 할 수 없다.

빌드 머신과 실행 머신이 같은 EC2 이므로 Registry 가 필요하지 않다.
**Docker 로컬 이미지 저장소가 보관 역할을 한다.** 태그가 다르면 덮어쓰지 않으므로
이전 SHA 이미지가 남아 롤백이 된다.

`.env` 의 두 값은 이렇게 쓴다.

```bash
REGISTRY=apseogage     # Registry 주소가 아니라 이미지 이름 접두사
IMAGE_TAG=<commit sha> # git rev-parse --short HEAD
```

> ### ⚠ `docker system prune -a` 를 쓰지 않는다
>
> 실행 중이 아닌 이미지를 **태그가 있어도** 삭제한다. 롤백 대상이 전멸한다.
>
> 디스크 정리는 이걸 쓴다.
> ```bash
> docker builder prune        # 빌드 캐시만. 실측 8.2GB 중 6.5GB 회수 가능
> docker image ls             # 남길 태그를 눈으로 확인한 뒤
> docker rmi apseogage/edge-api:<오래된sha>   # 필요하면 하나씩
> ```
> 실제로 자리를 차지하는 것은 이미지(3.4GB)가 아니라 **빌드 캐시(8.2GB)** 다.

## 4-1. 빌드

```bash
cd /home/ubuntu/apseogage
git pull
bash infra/build-images.sh          # HEAD 의 short SHA 로 태깅
```

6개(edge / financial / scenario / notification / ai / frontend)를 임시 태그로 빌드한 뒤
**전부 성공했을 때만** 최종 SHA 태그를 붙인다. 일부만 성공한 상태로 배포되면 옛 이미지와
새 이미지가 섞이기 때문이다.

콜드 빌드는 약 25분이다 (Gradle bootJar 4회 + Node + Python). 코드만 바뀌면 Docker 레이어
캐시가 걸려 훨씬 짧다.

## 4-2. 기동

```bash
SHA=$(git rev-parse --short HEAD)
sed -i "s/^IMAGE_TAG=.*/IMAGE_TAG=$SHA/" .env
docker compose -f docker-compose.prod.yml up -d
docker compose -f docker-compose.prod.yml ps
```

전부 `healthy` 가 될 때까지 기다린다 (Spring 4개는 `start_period: 60s`).

```bash
watch -n 5 'docker compose -f docker-compose.prod.yml ps'
```

> 인증서가 아직 없는 새 서버라면 5-3 을 먼저 보고 nginx 설정을 HTTP 로 되돌린 뒤 기동한다.

## 4-3. 롤백

```bash
# 보관 중인 태그 확인
docker images --format '{{.Repository}}:{{.Tag}}' | grep apseogage/edge-api

# 이전 SHA 로 되돌린다
IMAGE_TAG=<이전sha> docker compose -f docker-compose.prod.yml up -d
```

**검증됨** (2026-08-31): `3f362c4` → `local` 롤백 후 컨테이너 9개 healthy, HTTPS 200.
되돌린 뒤 `.env` 의 `IMAGE_TAG` 도 같이 고쳐야 다음 `up -d` 가 옛 버전을 유지한다.

## 4-4. Kafka 토픽 생성

`KAFKA_AUTO_CREATE_TOPICS_ENABLE=false` 라서 토픽은 명시적으로 만든다.
오타 난 토픽명이 조용히 새 토픽을 만들면 Producer 는 성공하고 Consumer 는 영원히 기다린다.

```bash
docker exec -i $(docker compose -f docker-compose.prod.yml ps -q kafka) \
  bash < infra/kafka/create-topics.sh

# 확인
docker exec -i $(docker compose -f docker-compose.prod.yml ps -q kafka) \
  /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
```

멱등하다. 이미 있으면 건너뛴다.

## 4-5. 확인

```bash
curl -I http://j15a308.p.ssafy.io          # 200
curl  http://j15a308.p.ssafy.io/api/v1/health # Edge 응답
```

브라우저에서 열리면 4장 완료다. HTTPS 적용 후에는 `http://` 가 301 로 `https://` 로 넘어간다.

---

# 5. HTTPS

## 5-1. certbot 설치

certbot 은 **컨테이너가 아니라 호스트에 설치한다.**
prod compose 가 `/etc/letsencrypt` 를 읽기전용(`:ro`)으로 마운트하기 때문이다.

```bash
sudo apt-get install -y certbot
sudo mkdir -p /var/www/certbot
```

## 5-2. 발급

nginx 가 80 으로 떠 있는 상태에서 실행한다.
`/.well-known/acme-challenge/` 는 `nginx.conf` 에 이미 열려 있다.

```bash
# 먼저 리허설 — Let's Encrypt 는 같은 도메인에 주 5회 제한이 있다.
# 실패를 반복하면 일주일간 발급이 막힌다.
sudo certbot certonly --webroot \
  -w /var/www/certbot \
  -d j15a308.p.ssafy.io \
  --dry-run

# 리허설이 통과하면 실제 발급
sudo certbot certonly --webroot \
  -w /var/www/certbot \
  -d j15a308.p.ssafy.io \
  --non-interactive --agree-tos --register-unsafely-without-email
```

> 이메일을 등록하지 않았다. 만료 경고 메일을 못 받는 대신 개인정보가 외부로 나가지 않는다.
> 갱신은 5-4 의 `certbot.timer` + deploy hook 이 담당한다.
> 팀 공용 메일로 경고를 받으려면 `--register-unsafely-without-email` 대신
> `--email <주소> --no-eff-email` 을 쓴다.

확인:

```bash
sudo ls -l /etc/letsencrypt/live/j15a308.p.ssafy.io/
# fullchain.pem, privkey.pem 이 보이면 성공
```

## 5-3. TLS 설정으로 교체

저장소의 `docker-compose.prod.yml` 은 이미 `nginx-tls.conf` 를 마운트한다 (인증서 발급 완료 상태 기준).

**인증서가 없는 새 서버에서 최초 기동할 때만** HTTP 설정으로 되돌린 뒤 5-2 를 하고 다시 돌린다.

```bash
# 최초 기동용 (인증서 없을 때만)
sed -i 's#./infra/nginx/nginx-tls.conf:#./infra/nginx/nginx.conf:#' docker-compose.prod.yml
# 발급 후 되돌리기
git checkout docker-compose.prod.yml
```

적용:

```bash
docker compose -f docker-compose.prod.yml up -d nginx
docker compose -f docker-compose.prod.yml exec nginx nginx -t
```

> nginx healthcheck 는 `curl -fk https://localhost/` 로 이미 맞춰져 있다.
> HTTP 는 301 리다이렉트가 되므로 `curl -f http://localhost/` 는 실패한다 (`-f` 는 3xx 를 성공으로 보지 않는다).

## 5-4. 자동 갱신 — cron 을 걸지 않는다

Let's Encrypt 인증서는 **90일**이면 만료된다.

Ubuntu 의 certbot 패키지는 **`certbot.timer` (systemd) 를 이미 설치한다.** 확인:

```bash
systemctl list-timers certbot.timer --all
```

**여기에 cron 을 추가하면 갱신이 이중으로 돌아 Let's Encrypt 요청을 낭비한다.**
필요한 것은 갱신 뒤 Nginx 를 reload 하는 hook 하나뿐이다.
타이머는 갱신 성공 시 `/etc/letsencrypt/renewal-hooks/deploy/*` 를 실행한다.

```bash
sudo cp infra/nginx/certbot-deploy-hook.sh         /etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh
sudo chmod +x /etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh
```

> hook 이 없으면 갱신은 되지만 **Nginx 가 옛 인증서를 계속 들고 있다가 만료된다.**
> HTTPS 장애의 가장 흔한 원인이다.

리허설 (hook 까지 실제로 도는지 확인):

```bash
sudo certbot renew --dry-run
```

## 5-5. 확인

```bash
curl -I http://j15a308.p.ssafy.io      # 301 → https
curl -I https://j15a308.p.ssafy.io     # 200
curl  https://j15a308.p.ssafy.io/api/v1/health
```

---

# 6. 검증 (Phase 5 완료 판정)

```bash
# 1. 내부 포트가 외부에서 안 열렸는지 — 전부 실패해야 정상
nc -zv j15a308.p.ssafy.io 5432
nc -zv j15a308.p.ssafy.io 6379
nc -zv j15a308.p.ssafy.io 9092
nc -zv j15a308.p.ssafy.io 8080

# 2. 차단 경로 — 전부 404
curl -o /dev/null -w "%{http_code}\n" https://j15a308.p.ssafy.io/internal/foo
curl -o /dev/null -w "%{http_code}\n" https://j15a308.p.ssafy.io/actuator/health
curl -o /dev/null -w "%{http_code}\n" https://j15a308.p.ssafy.io/v3/api-docs

# 3. SPA 딥링크 — 200 (404 면 FR-JOB-004 / E2E-09 가 깨진다)
curl -o /dev/null -w "%{http_code}\n" https://j15a308.p.ssafy.io/scenarios/123

# 4. 실측 메모리 — mem_limit 재조정 근거
docker stats --no-stream

# 5. 재부팅 후 자동 복구 (restart: unless-stopped)
sudo reboot
# 2~3분 후 재접속
docker compose -f docker-compose.prod.yml ps
curl -I https://j15a308.p.ssafy.io
```

체크리스트 §5 대응:

- [ ] EC2 재부팅 후 복구
- [ ] 5432/6379/9092 외부 접근 불가
- [ ] HTTPS 정상
- [ ] Edge Health 정상
- [ ] 내부 Service 직접 인터넷 접근 불가
- [ ] `certbot renew --dry-run` 성공

---

# 7. Jenkins (배포 전용)

## 7-1. 역할 — 빌드하지 않는다

| 단계 | 담당 |
|---|---|
| 컴파일 · 테스트 · 린트 | **GitLab CI** (`.gitlab-ci.yml`, 이미 동작 중) |
| 이미지 빌드 · Registry Push | GitLab CI (Phase 6) |
| **배포 (pull → up → health → rollback)** | **Jenkins** |

Jenkins 에서 Gradle/Testcontainers 를 돌리면 **운영 컨테이너가 OOM 으로 죽는다.**
통합테스트 78개가 PostgreSQL·Kafka 컨테이너를 또 띄우기 때문이다. 빌드는 GitLab CI 에 맡긴다.

## 7-2. 실행 — 외부에 열지 않는다

```bash
mkdir -p /home/ubuntu/jenkins-data

sudo docker run -d \
  -p 127.0.0.1:8080:8080 \
  -v /home/ubuntu/jenkins-data:/var/jenkins_home \
  --name jenkins \
  --restart unless-stopped \
  jenkins/jenkins:lts
```

> SSAFY 가이드의 `-p 8080:8080` 과 다르다. `127.0.0.1:` 을 붙이면 서버 자신에서만 접근 가능하다.
> Jenkins 는 호스트 Docker 를 제어하는 권한을 갖게 되므로(7-4), 뚫리면 EC2 전체가 넘어간다.
> SSAFY 가이드 §0 도 *"인터넷 전체에 직접 노출하기보다 접속 IP 제한"* 을 권장한다.

## 7-3. 접속 — SSH 터널

각자 로컬에서:

```bash
ssh -i privateDocs/J15A308T.pem -L 8080:127.0.0.1:8080 ubuntu@j15a308.p.ssafy.io
```

터널을 연 채로 브라우저에서 `http://localhost:8080`.

초기 비밀번호:

```bash
sudo cat /home/ubuntu/jenkins-data/secrets/initialAdminPassword
```

> 이 값을 저장소·메신저·문서에 남기지 않는다.

이후 SSAFY 가이드 §4 대로 진행한다 (Install suggested plugins → 관리자 계정 생성).
플러그인 설치가 실패하면 가이드 §2·§5 의 Update Center 미러를 적용한다.

보안 설정 (가이드 §3):

- Security Realm: Jenkins 자체 사용자 DB
- `Allow anonymous read access` **해제**
- `disableSignup` **true**

## 7-4. Phase 7 로 넘길 것

- `jenkins/jenkins:lts` 에는 **docker CLI 가 없다.** 배포하려면 CLI 설치 + `docker.sock` 마운트가 필요하다
  (`-v /var/run/docker.sock:/var/run/docker.sock` + 호스트 docker 그룹 GID 매칭)
- 트리거는 **Webhook 이 아니라 Polling** 을 쓴다. localhost 바인딩이라 외부에서 Jenkins 로 들어올 수 없다

  ```groovy
  triggers { pollSCM('H/2 * * * *') }
  ```

- 이전 `IMAGE_TAG` 를 기록해 Health 실패 시 롤백

---

# 8. 문제 해결

| 증상 | 원인 | 조치 |
|---|---|---|
| Spring 4개가 `Failed to configure a DataSource: 'url' attribute is not specified` | `SPRING_PROFILES_ACTIVE` 에 `docker` 가 빠짐. 접속정보는 `application-docker.yml` 에만 있다 | `docker,prod` 인지 확인 |
| `role "edge_app" does not exist` | 최초 기동 때 `03-roles.sh` 가 실패 (비밀번호 env 누락) | `.env` 확인 후 **볼륨을 지우고 재기동**. init 스크립트는 빈 볼륨에서만 실행된다 |
| Kafka `InconsistentClusterIdException` | `KAFKA_CLUSTER_ID` 가 볼륨과 불일치 | 원래 값으로 되돌리거나 `kafka-data` 볼륨 삭제 |
| 컨테이너가 `exit 137` | OOM Killer | `free -h` / `docker stats` 확인. 인스턴스 증설 또는 `mem_limit` 조정 |
| `invalid reference format` | `REGISTRY`/`IMAGE_TAG` 미설정 | `.env` 확인 |
| certbot `Challenge failed` | 80 이 막혔거나 ACME 경로가 SPA 에 먹힘 | Security Group 80, `nginx.conf` 의 `/.well-known/` location 위치 확인 |
| nginx 기동 실패 (`cannot load certificate`) | 인증서 없이 TLS 설정을 올림 | `nginx.conf`(HTTP)로 되돌리고 5-2 부터 다시 |
| 배포 후에도 옛 화면 | `index.html` 캐시 | 설정상 `no-cache` 다. 브라우저 강력 새로고침으로 확인 |

## 볼륨 초기화 (개발 중에만)

```bash
docker compose -f docker-compose.prod.yml down -v   # ⚠ DB 데이터 전멸
docker compose -f docker-compose.prod.yml up -d
```

`down -v` 는 `postgres-data` 를 지운다. **운영 데이터가 쌓인 뒤에는 절대 쓰지 않는다.**

---

# 9. 로그

```bash
docker compose -f docker-compose.prod.yml logs -f edge-api
docker compose -f docker-compose.prod.yml logs --tail=200 postgres
docker logs -f jenkins
```

로그는 `json-file` 드라이버로 10MB × 3개까지만 보관된다 (디스크 고갈 방지).

**로그에 남으면 안 되는 것** (CLAUDE.md §9): 계좌번호 · 개인정보 · CI 원문 · Token · 비밀번호.
배포 후 실제 출력으로 한 번 확인한다.
