# OWNER_NOTE_BE

Java 21, Spring Boot 4.1.2, Spring Web MVC 기반의 OwnerNote 백엔드입니다.
JDK 21을 설정하고 저장소 루트에서 실행합니다.

## 실행 환경

공통 설정은 `src/main/resources/application.yml`에 있습니다. 활성 프로필을 지정하지 않으면
`local`을 사용합니다. 기본 포트는 8080입니다.

| 환경 | 설정 파일 | 실행 명령 |
| --- | --- | --- |
| 로컬 | `src/main/resources/application-local.yml` | `./gradlew bootRun` |
| 운영 | `src/main/resources/application-prod.yml` | `SPRING_PROFILES_ACTIVE=prod ./gradlew bootRun` |
| 테스트 | `src/test/resources/application-test.yml` | `./gradlew test` |

운영 서버는 종료 시 진행 중인 요청이 끝나기를 기다립니다.
`contextLoads()`는 `test` 프로필로 애플리케이션 컨텍스트가 로드되는지 확인합니다.
`./gradlew build`로 테스트를 실행하고 `build/libs/`에 JAR을 생성합니다.

## 카카오 로그인

`POST /api/v1/auth/social/kakao`는 카카오 SDK에서 받은 `accessToken`을 JSON으로 받습니다.
서버는 `OWNERNOTE_AUTH_KAKAO_APP_ID`에 설정한 카카오 앱의 숫자 ID와 토큰의 발급 앱을 비교합니다.
앱 ID가 없으면 로그인 요청에 `503 AUTH_TEMPORARILY_UNAVAILABLE`을 반환합니다.

기본 `local` 프로필은 H2와 실제 토큰 인증을 사용합니다. MySQL 개발 DB에 연결해서 실행할 때는
`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`와 앱 ID를 설정합니다.
개발 DB에는 `member`, `auth_session`, `used_refresh_token` 테이블이 필요합니다. 빈 로컬 테스트 DB에서는 다음 명령으로 테이블을 생성할 수 있습니다.

```sh
./gradlew bootRun --args='--spring.profiles.active=kakao --spring.jpa.hibernate.ddl-auto=update'
```

카카오 응답을 모의로 처리하는 통합 테스트는 `./gradlew test --tests '*KakaoLoginTests'`로 실행합니다.

거래 목록 다섯 경로는 로그인 응답의 OwnerNote 액세스 토큰을 `Authorization: Bearer <accessToken>`으로 받습니다.
로컬에서 화면 작업에 임시 인증이 필요한 경우 아래 명령으로 실행하면
`Authorization: Bearer mock-<memberId>`를 사용할 수 있습니다.

```sh
./gradlew bootRun --args='--spring.profiles.active=local,local-mock'
```

개발 서버 Compose는 `prod` 프로필로 실행하며, 임시 토큰은 `401`로 거절합니다.

## Apple 로그인

Apple 네이티브 앱의 번들 ID를 `OWNERNOTE_AUTH_APPLE_CLIENT_ID`에 넣습니다.
Apple 개발자 계정의 Sign in with Apple 키로 발급한 클라이언트 시크릿 JWT는
`OWNERNOTE_AUTH_APPLE_CLIENT_SECRET`으로 주입합니다. 클라이언트 시크릿은 만료 전에 교체합니다.
개발 DB에는 `apple_login_challenge` 테이블도 추가합니다.

앱은 먼저 `POST /api/v1/auth/social/apple/challenges`에 빈 JSON 객체를 보냅니다.
응답의 `nonce`를 Apple 인증 요청에 그대로 넣고,
인증을 마치면 `challengeId`, `identityToken`, `authorizationCode`를 로그인 요청에 보냅니다.
만료되거나 사용한 로그인 시도는 다시 쓸 수 없습니다.

## 개발 서버 소셜 로그인 설정

`deployment/compose.yaml`은 GCP 개발 서버의 다음 Blue-Green 배포에 적용할 후보 설정입니다.
개발 기간에는 `SPRING_JPA_HIBERNATE_DDL_AUTO=update`로 앱이 시작될 때 개발 DB의 테이블을 갱신합니다.
첫 적용 전에 앱 DB 계정에 개발 스키마의 테이블 생성·변경 권한이 있는지 확인합니다.
개발이 끝나면 값을 `none`으로 바꿉니다.

앱의 카카오 ID는 `1720564`, Apple Client ID는 `com.swyp.workand`입니다.
배포 전에 같은 App ID에 연결된 키로 `sub`가 `com.swyp.workand`인 Apple Client Secret을 발급하고,
GCP Secret Manager의 `ownernote-dev-apple-client-secret` 버전 2로 준비합니다.

버전 2를 VM의 `/opt/swyp/deploy/secrets/ownernote.auth.apple.client-secret.v2`에
기존 DB 비밀번호와 같은 소유권 `root:10001`, 권한 `0440`으로 준비합니다. Compose는 이 파일을
`/run/secrets/ownernote.auth.apple.client-secret`에 읽기 전용으로 마운트하고, Spring Boot의
`prod` 프로필은 이 경로를 속성으로 읽습니다. Apple `.p8` 파일은 팀의 비밀 저장소에 보관합니다.

후보 설정을 `/opt/swyp/deploy/social-login-prep/compose.yaml`에 두면 배포 없이 아래 명령으로 검증할 수 있습니다.

```sh
sudo docker compose --project-directory /opt/swyp/deploy \
  --env-file /opt/swyp/deploy/blue.env \
  --file /opt/swyp/deploy/social-login-prep/compose.yaml config --quiet
```

배포할 때 검증한 후보를 `/opt/swyp/deploy/compose.yaml`에 반영합니다.
Client Secret을 교체할 때는 새 버전 파일을 준비하고 Compose의 `file` 경로를 바꿉니다.

토큰 갱신은 서버 한 대에서 클라이언트 IP당 30초에 60건이 기본값입니다.
개발 서버에서는 Nginx가 설정한 `X-Real-IP`를 Tomcat이 읽습니다.
개발 환경에서 한도를 바꾸려면 `ownernote.auth.refresh.max-requests`를 설정합니다.

## 헬스 체크

서버를 실행한 뒤 다른 터미널에서 확인합니다. 포트를 변경했다면 주소에도 반영합니다.

```sh
curl -i http://localhost:8080/actuator/health
```

정상이면 HTTP 200을 반환하며 응답의 `status`는 `UP`입니다. `components`에서 구성 요소별 상태와 상세 정보를 확인할 수 있습니다.

로컬과 운영 모두 `GET /actuator`를 호출하면 현재 노출된 엔드포인트 목록을 JSON으로 확인할 수 있습니다.
`GET /actuator/info`에서 애플리케이션 이름과 빌드 버전을 확인합니다.
`GET /actuator/metrics`에서 지표 목록을, `GET /actuator/metrics/jvm.memory.used`에서 JVM 메모리 사용량을 확인합니다.

현재 헬스 상세 정보, 빌드 정보 및 지표 조회에는 인증이 필요하지 않습니다. 외부 공개 전 관리 경로에 접근 제한을 적용하세요.
