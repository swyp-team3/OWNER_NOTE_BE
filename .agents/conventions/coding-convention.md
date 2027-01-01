# 코딩 컨벤션

## 코드 작성 스타일

- 같은 목적의 코드는 한데 묶고, 서로 다른 의미 단위 사이에는 빈 줄을 한 줄 둔다.
- 코드 본문에서 패키지명을 포함한 전체 클래스 이름(FQCN)을 직접 사용하지 않는다. 필요한 타입은 `import`로 선언하고 코드에서는 단순 이름을 사용한다.
- 정적 메서드, 정적 필드, enum 상수는 `Member.create(name)`, `MemberStatus.ACTIVE`처럼 타입명을 붙여 사용할 수 있다. `static import`는 선택 사항이다.

## 패키지 구조와 책임

`com.ownernote` 바로 아래에 업무 도메인별 패키지를 둔다.
각 도메인 안에서 역할에 따라 하위 패키지를 나눈다.

| 패키지 | 책임 | 예시 |
| --- | --- | --- |
| `controller` | HTTP 요청을 받고 응답을 반환한다. | `com.ownernote.deal.controller` |
| `domain` | 엔티티와 값 객체가 비즈니스 규칙을 실행한다. | `com.ownernote.deal.domain` |
| `service` | 도메인 객체의 행동을 조합해 유스케이스를 수행한다. | `com.ownernote.deal.service` |
| `repository` | 도메인 객체를 저장하고 조회한다. | `com.ownernote.deal.repository` |
| `exception` | 도메인의 에러 코드를 정의한다. | `com.ownernote.deal.exception` |

## 서비스 구성

서비스는 조회와 변경을 나누어 도메인마다 최대 두 개를 둔다.

| 서비스 | 책임 | 트랜잭션 | 예시 |
| --- | --- | --- | --- |
| `<도메인>QueryService` | 상태를 바꾸지 않고 조회한다. | 클래스에 `@Transactional(readOnly = true)` | `DealQueryService` |
| `<도메인>CommandService` | 도메인 객체의 상태를 바꾸는 유스케이스를 수행한다. | 클래스에 `@Transactional` | `DealCommandService` |

- 조회와 변경을 한 서비스에 섞지 않는다.
- 변경하는 유스케이스가 없는 도메인에는 `CommandService`를 미리 만들지 않는다.
- 기능마다 `DealSummaryService`처럼 서비스를 따로 만들지 않고, 같은 도메인의 서비스에 메서드를 추가한다.

## 예외 처리

업무 규칙 위반과 잘못된 요청은 `BusinessException`으로 표현하고, 응답은 전역 핸들러 하나가 만든다.

| 타입 | 위치 | 책임 |
| --- | --- | --- |
| `ErrorCode` | `com.ownernote.common.exception` | 에러 코드가 제공하는 `code()`, `status()`, `message()`, `retryable()`을 정의하는 인터페이스 |
| `BusinessException` | `com.ownernote.common.exception` | `ErrorCode`와 필드별 오류 목록(`details`)을 담는 유일한 업무 예외 |
| `CommonErrorCode` | `com.ownernote.common.exception` | 여러 도메인이 함께 쓰는 코드(`VALIDATION_FAILED`, `UNAUTHENTICATED`, `INTERNAL_ERROR` 등) |
| `<도메인>ErrorCode` | `com.ownernote.<도메인>.exception` | 그 도메인의 에러 코드 enum (`DealErrorCode`) |
| `GlobalExceptionHandler` | `com.ownernote.common.controller` | 예외를 `ErrorResponse`로 바꾸는 유일한 `@RestControllerAdvice` |

- 에러 코드 값은 API 명세의 코드와 같은 문자열을 쓴다. 명세에 없는 코드는 명세를 먼저 고친 뒤에 만든다.
- 도메인 에러 코드는 해당 API를 구현할 때 필요한 것만 추가한다. 명세의 코드를 미리 모두 만들지 않는다.
- 도메인별 예외 클래스를 처음부터 만들지 않는다. 같은 오류를 여러 곳에서 던지며 코드가 중복될 때만 `BusinessException`을 상속해 만든다.
- 엔티티가 자신의 규칙을 위반하면 `BusinessException`을 직접 던진다. 서비스가 `IllegalStateException` 같은 예외를 잡아서 변환하지 않는다.
- `IllegalStateException`과 `IllegalArgumentException`은 프로그래밍 오류나 불변식 위반에만 쓴다. 업무 규칙 위반에는 쓰지 않는다.
- 요청 검증 실패는 `VALIDATION_FAILED`로 응답하고 오류가 난 필드를 `details`에 담는다.
- 도메인별 `@RestControllerAdvice`를 두지 않는다. 응답 형식, `requestId`, `Cache-Control: no-store`는 전역 핸들러 한 곳에서만 만든다.
- 필터와 인터셉터가 직접 쓰는 오류 응답도 같은 `ErrorResponse` 형식을 따른다.

전역 핸들러가 처리하는 예외는 다음과 같다.

| 예외 | 응답 |
| --- | --- |
| `BusinessException` | `ErrorCode`의 상태와 코드 |
| 요청 파라미터 형식 오류, JSON 파싱 오류, 지원하지 않는 미디어 타입, 요청 크기 초과 | 명세에 정의된 해당 코드 |
| 그 외 모든 예외 | `500 INTERNAL_ERROR`. 내부 메시지와 스택은 응답에 싣지 않는다. |

## 객체지향 설계

- 반복되는 코드는 Lombok으로 줄인다. Setter를 생성하는 `@Setter`, `@Data`는 사용하지 않는다.
- Setter를 직접 작성하지 않는다. 엔티티가 자신의 비즈니스 규칙을 검증하고 의미 있는 행동 메서드로 상태를 변경한다.
- 자체 규칙이나 연산이 있는 값은 값 객체로 표현한다. 예를 들어 금액 계산은 `Money`에 위임한다.
- 인터페이스를 만들기 전에 어떤 동작을 추상화해야 하는지 확인한다. 구현체 교체 등 구체적인 필요가 있을 때만 도입한다.

## DTO와 엔티티 변환

- 엔티티에서 DTO로 변환할 때는 DTO에 `from` 또는 `of` 정적 메서드를 둔다.
- DTO에서 엔티티를 생성할 때는 DTO의 값을 엔티티의 정적 팩토리 메서드에 전달한다.
