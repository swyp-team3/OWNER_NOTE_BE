# 저장소 기여 가이드

## 프로젝트 개요

OwnerNote 백엔드는 Java 21, Spring Boot 4.1.2, Spring Web MVC를 사용하는 단일 모듈 프로젝트입니다.

## 빌드, 테스트 및 로컬 실행

JDK 21을 설치한 후 저장소 루트에서 프로젝트에 포함된 Gradle Wrapper로 다음 명령어를 실행합니다.

| 명령어 | 설명 |
| --- | --- |
| `./gradlew bootRun` | 로컬 웹 서버를 시작합니다. |
| `./gradlew test` | 전체 테스트를 실행합니다. |
| `./gradlew test --tests 'com.ownernote.OwnerNoteApplicationTests'` | 애플리케이션 기동 테스트만 실행합니다. |
| `./gradlew build` | 코드를 컴파일하고 검증과 테스트를 실행한 뒤 `build/libs/`에 애플리케이션 패키지를 생성합니다. |

## 개발 컨벤션

코드를 작성하거나 수정하기 전에 작업에 해당하는 컨벤션 문서를 모두 읽고 준수한다.
기능을 구현할 때는 테스트 컨벤션에서 필수 테스트 범위도 확인한다.

| 작업 | 참조 문서 |
| --- | --- |
| Java 코드 작성 및 수정 | [코딩 컨벤션](.agents/conventions/coding-convention.md) |
| 기능 구현 및 테스트 작성·수정 | [테스트 컨벤션](.agents/conventions/testing-convention.md) |
| 엔티티, Repository 및 쿼리 작성·수정 | [JPA 컨벤션](.agents/conventions/jpa-convention.md) |
| 요청 처리 및 로깅 구현·수정 | [로깅 컨벤션](.agents/conventions/logging-convention.md) |
| 업무 용어가 들어간 이름 작성·수정 | [용어사전](docs/glossary.md) |

## 용어사전 사용

- 클래스, 필드, 메서드, 테이블, 컬럼, Enum, API 필드의 이름을 짓기 전에 [용어사전](docs/glossary.md)에서 해당 용어를 검색한다.
- 있는 용어를 먼저 사용하고, "쓰지 않는 이름"에 적힌 단어를 같은 업무 개념의 동의어로 사용하지 않는다.
- 없는 업무 용어가 필요하면 용어사전의 이름 규칙과 추가 기준에 따라 같은 작업에서 추가하고, 추가한 용어를 사용자에게 알린다.
- 뜻을 확인하지 못한 용어는 추측으로 확정하지 않고 PR 본문에 "확인 필요"로 적는다.
