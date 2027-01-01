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

## 서비스 구성

서비스는 조회와 변경을 나누어 도메인마다 최대 두 개를 둔다.

| 서비스 | 책임 | 트랜잭션 | 예시 |
| --- | --- | --- | --- |
| `<도메인>QueryService` | 상태를 바꾸지 않고 조회한다. | 클래스에 `@Transactional(readOnly = true)` | `DealQueryService` |
| `<도메인>CommandService` | 도메인 객체의 상태를 바꾸는 유스케이스를 수행한다. | 클래스에 `@Transactional` | `DealCommandService` |

- 조회와 변경을 한 서비스에 섞지 않는다.
- 변경하는 유스케이스가 없는 도메인에는 `CommandService`를 미리 만들지 않는다.
- 기능마다 `DealSummaryService`처럼 서비스를 따로 만들지 않고, 같은 도메인의 서비스에 메서드를 추가한다.

## 객체지향 설계

- 반복되는 코드는 Lombok으로 줄인다. Setter를 생성하는 `@Setter`, `@Data`는 사용하지 않는다.
- Setter를 직접 작성하지 않는다. 엔티티가 자신의 비즈니스 규칙을 검증하고 의미 있는 행동 메서드로 상태를 변경한다.
- 자체 규칙이나 연산이 있는 값은 값 객체로 표현한다. 예를 들어 금액 계산은 `Money`에 위임한다.
- 인터페이스를 만들기 전에 어떤 동작을 추상화해야 하는지 확인한다. 구현체 교체 등 구체적인 필요가 있을 때만 도입한다.

## DTO와 엔티티 변환

- 엔티티에서 DTO로 변환할 때는 DTO에 `from` 또는 `of` 정적 메서드를 둔다.
- DTO에서 엔티티를 생성할 때는 DTO의 값을 엔티티의 정적 팩토리 메서드에 전달한다.
