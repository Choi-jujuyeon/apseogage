// 배포 파이프라인 (Phase 7).
//
// 역할 분담 — Jenkins 는 빌드 검증을 하지 않는다.
//   컴파일 · 테스트 · 린트 · 계약 검사 : GitLab CI (.gitlab-ci.yml)
//   이미지 빌드 · 배포 · Health · 롤백  : 여기
//
// Jenkins 에서 Gradle/Testcontainers 를 돌리면 통합테스트가 PostgreSQL·Kafka 컨테이너를
// 또 띄워 운영 컨테이너와 메모리를 다툰다. 빌드 검증은 GitLab CI 에 맡긴다.
//
// Webhook 이 아니라 Polling 이다. Jenkins 는 127.0.0.1:8080 에 바인딩돼 있어
// 외부(GitLab)에서 들어올 수 없다. 나가는 방향인 polling 은 제약이 없다.

pipeline {
    agent any

    options {
        // 콜드 빌드가 약 25분이다. 폴링 주기(2분)보다 길어서 빌드가 겹칠 수 있다.
        // 겹치면 같은 compose 프로젝트를 두 빌드가 동시에 건드려 배포가 뒤섞인다.
        disableConcurrentBuilds()
        timeout(time: 60, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '30'))
        timestamps()
    }

    triggers {
        pollSCM('H/2 * * * *')
    }

    environment {
        // 호스트와 같은 경로여야 한다.
        // Jenkins 는 호스트 Docker 데몬에 명령하므로 compose 의 ./infra/... 상대경로가
        // 호스트 기준으로 해석된다. 컨테이너 안 경로가 다르면 빈 디렉터리가 마운트된다.
        DEPLOY_DIR = '/home/ubuntu/apseogage'
        DEPLOY_BRANCH = 'Develop'
    }

    stages {
        stage('소스 갱신') {
            steps {
                // Jenkins 자체 workspace 가 아니라 배포 디렉터리를 갱신한다.
                // .env 가 거기 있고, compose 상대경로도 거기 기준이다.
                withCredentials([usernamePassword(
                        credentialsId: 'gitlab-deploy-token',
                        usernameVariable: 'GIT_U',
                        passwordVariable: 'GIT_P')]) {
                    // 자격증명을 URL 이나 .git/config 에 남기지 않는다.
                    // credential.helper 로 그 호출에만 넘긴다.
                    sh '''
                        set -e
                        cd "$DEPLOY_DIR"
                        git checkout -- .
                        git -c credential.helper='!f() { echo "username=$GIT_U"; echo "password=$GIT_P"; }; f' \
                            pull --ff-only origin "$DEPLOY_BRANCH"
                        echo "배포 대상 커밋: $(git rev-parse --short HEAD)"
                    '''
                }
            }
        }

        stage('배포') {
            steps {
                // deploy.sh 가 빌드 → up -d → Health 판정 → 실패 시 자동 롤백까지 한다.
                // 실패하면 0 이 아닌 값을 반환하므로 이 스테이지가 빨간불이 된다.
                sh '''
                    set -e
                    cd "$DEPLOY_DIR"
                    bash infra/deploy.sh
                '''
            }
        }
    }

    post {
        success {
            sh '''
                cd "$DEPLOY_DIR"
                echo "===== 배포 성공 ====="
                echo "커밋 : $(git rev-parse --short HEAD)"
                echo "버전 : $(cat /home/ubuntu/.apseogage/CURRENT_VERSION 2>/dev/null || echo unknown)"
                docker compose -f docker-compose.prod.yml ps --format "  {{.Name}}  {{.Status}}"
            '''
        }
        failure {
            // 실패 원인을 한자리에 모은다. deploy.sh 가 롤백했다면 이전 버전이 떠 있다.
            sh '''
                cd "$DEPLOY_DIR"
                echo "===== 배포 실패 ====="
                echo "실패한 버전 : $(cat /home/ubuntu/.apseogage/FAILED_VERSION 2>/dev/null || echo unknown)"
                echo "현재 떠있음  : $(cat /home/ubuntu/.apseogage/CURRENT_VERSION 2>/dev/null || echo unknown)"
                echo "직전 버전    : $(cat /home/ubuntu/.apseogage/PREVIOUS_VERSION 2>/dev/null || echo none)"
                docker compose -f docker-compose.prod.yml ps --format "  {{.Name}}  {{.Status}}" || true
                echo "--- 수동 롤백: bash infra/deploy.sh <이전sha> ---"
                echo "--- 런북: docs/environment/EC2-배포-런북.md §7 ---"
            '''
        }
    }
}
