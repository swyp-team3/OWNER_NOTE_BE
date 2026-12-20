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
