# OwnerNote 용어사전

코드, DB, API에서 쓰는 업무 용어의 기준이다.

## 용어사전 사용

- 클래스, 필드, 메서드, 테이블, 컬럼, Enum, API 필드의 이름을 짓기 전에 이 문서에서 해당 용어를 검색한다.
- 있는 용어를 먼저 사용한다. 같은 뜻의 다른 영어 단어를 만들지 않고, "쓰지 않는 이름"에 적힌 단어를 같은 업무 개념의 동의어로 사용하지 않는다.
- 없는 업무 용어가 필요하면 이름 규칙(1절)과 추가 기준(6절)에 따라 같은 작업에서 추가하고, 추가한 용어를 사용자에게 알린다.
- 뜻을 확인하지 못한 용어는 추측으로 확정하지 않고 PR 본문에 "확인 필요"로 적는다.

## 1. 이름 규칙

- 새 이름은 기본 단어를 조합한다. 순서는 `대상 + 속성`이다. 예: `customer` + `phone` → `customer_phone`
- 여러 도메인에서 뜻이 달라질 수 있는 단어는 대상을 붙인다. 예: `supplier_name`, `customer_name`

| 대상 | 규칙 | 예 |
|---|---|---|
| 클래스, Enum | `PascalCase` | `EstimateItem`, `EstimateStatus` |
| 필드, 메서드 | `camelCase` | `paymentDueDate` |
| 테이블 | 단수형 소문자 `snake_case` | `estimate_item` |
| 컬럼 | 소문자 `snake_case` | `payment_due_date` |
| Enum 값 | `UPPER_SNAKE_CASE` | `BANK_TRANSFER` |
| 내부 식별자 | 한글명은 "○○ ID", 영문명은 `{테이블}_id` | 회원 ID, `member_id` |
| 화면에 보이는 번호 | `{테이블}_number` | `estimate_number` |
| 시각 / 날짜 | `_at` / `_date` | `accepted_at`, `paid_date` |
| 금액 / 단가 | `_amount` / `_price` | `total_amount`, `unit_price` |

## 2. 기본 단어

"쓰지 않는 이름"은 해당 업무 개념을 나타낼 때 쓰지 않는 동의어다. 다른 뜻으로 쓰는 같은 단어나 외부 라이브러리의 이름에는 적용하지 않는다. 예: 회원을 `account`로 부르지 않지만, 계좌번호 `account_number`는 쓴다.

| 한글 | 영문 | 쓰지 않는 이름 | 구분 |
|---|---|---|---|
| 회원 | `member` | `user`, `account` | 가입한 사장님 |
| 사장님 | `owner` | `seller` | 행위 주체를 구분할 때만 사용 |
| 사업장 | `business` | `store`, `shop` | |
| 공급자 | `supplier` | `provider`, `vendor` | 견적서에 기록된 사업장 정보 |
| 고객 | `customer` | `client`, `buyer` | |
| 거래 | `deal` | `order`, `transaction` | |
| 견적서 | `estimate` | `quote`, `quotation` | |
| 청구서 | `invoice` | `bill` | |
| 입금 | `payment` | `deposit` | 실제로 받은 돈 |
| 계약금 | `deposit` | `down_payment` | 받기로 약속한 돈 |
| 품목 | `item` | `product`, `goods` | |
| 등록 품목 | `catalog_item` | `product` | 재사용하려고 저장한 품목 |
| 조정 | `adjustment` | `modification` | 청구할 때 추가하거나 뺀 금액 |
| 공급가액 | `supply_amount` | `net_amount` | |
| 세액 | `vat_amount` | `tax_amount` | |
| 합계 | `total_amount` | `sum`, `total_price` | |
| 청구금액 | `billing_amount` | `invoice_amount` | 합계와 다름 |
| 수락 | `accept` | `approve` | 고객 또는 사장님이 견적을 확정함 |
| 발송 | `send` | `dispatch` | 보내기 버튼을 누름. 전송 성공을 뜻하지 않음 |
| 열람 | `view` | `read`, `open` | |

## 3. 도메인별 용어

공통 시간 컬럼이 있는 테이블에서 `created_at`은 행이 처음 저장된 시각, `updated_at`은 마지막으로 변경된 시각이다. 기본 키, 외래 키, 공통 시간 컬럼은 아래 표에서 생략한다.

### 회원 `Member` (`member`)

소셜 로그인으로 가입한 사장님

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 소셜 로그인 제공자 | `oauth_provider` | 가입에 사용한 소셜 서비스 |
| 소셜 사용자 식별자 | `social_user_id` | 제공자가 발급한 사용자 고유값. 제공자와 함께 유일 |
| 이메일 | `email` | 회원 이메일. 계정 통합 기준으로 쓰지 않음 |
| 이름 | `name` | 회원 이름 |
| 견적 열람·수락 알림 수신 여부 | `estimate_notifications_enabled` | 견적 열람·수락 알림을 받을지 여부 |
| 입금 예정일 알림 수신 여부 | `payment_notifications_enabled` | 입금 예정일 알림을 받을지 여부 |

### 인증 세션 `AuthSession` (`auth_session`)

로그인할 때 발급한 서비스 토큰 한 쌍을 관리한다. 회원은 여러 세션을 가질 수 있다.

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 액세스 토큰 해시 | `access_token_hash` | 보호 API에 사용하는 서비스 액세스 토큰의 해시 |
| 갱신 토큰 해시 | `refresh_token_hash` | 토큰 갱신과 로그아웃에 사용하는 갱신 토큰의 해시 |
| 액세스 토큰 만료 시각 | `access_token_expires_at` | 액세스 토큰을 사용할 수 있는 기한 |
| 갱신 토큰 만료 시각 | `refresh_token_expires_at` | 세션의 최종 만료 시각 |
| 세션 종료 시각 | `ended_at` | 로그아웃 또는 사용한 갱신 토큰의 재사용으로 세션이 종료된 시각 |

### 사용한 갱신 토큰 `UsedRefreshToken` (`used_refresh_token`)

이미 교체한 갱신 토큰의 해시를 세션 ID와 함께 보관한다. 같은 토큰이 다시 제출되면 해당 세션을 종료한다.

### Apple 로그인 시도 `AppleLoginChallenge` (`apple_login_challenge`)

Apple 인증 요청과 ID 토큰을 연결하는 일회용 시도다.

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 로그인 시도 ID | `challenge_id` | Apple 로그인 시작 요청에서 발급하는 일회용 ID |
| 일회용 값 | `nonce` | Apple 인증 요청과 ID 토큰의 값을 대조하는 데 사용 |
| 시도 만료 시각 | `expires_at` | 로그인 시도를 사용할 수 있는 기한 |
| 시도 사용 시각 | `consumed_at` | 일회용 값이 확인되고 로그인 시도가 사용된 시각 |

### 사업장 `Business` (`business`)

회원의 공급자·계좌 정보이자 거래의 소유 단위

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 상호명 | `business_name` | 사업장의 상호 |
| 대표자 성명 | `representative_name` | 사업장 대표자의 이름. 문서의 공급자 성명 |
| 연락처 | `phone` | 공급자 전화번호 |
| 은행 | `bank` | 입금받을 은행 |
| 계좌번호 | `account_number` | 입금받을 계좌번호 |
| 예금주 | `account_holder` | 계좌 명의자 |
| 사업자등록번호 | `registration_number` | 사업자에게 부여된 외부 번호. 선택 |
| 사업장 주소 | `business_address` | 사업장 주소. 고객의 작업 주소와 다름 |
| 업태 | `business_type` | 사업의 큰 분류. 고객 유형과 다름 |
| 종목 | `business_category` | 업태 안의 세부 사업 내용 |
| 부가세 기본값 | `default_vat_type` | 새 견적서를 작성할 때 기본으로 적용할 부가세 유형 |

### 고객 `Customer` (`customer`)

다음 견적에 재사용할 수 있는 고객 정보

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 고객명 | `name` | 고객 이름 |
| 연락처 | `phone` | 고객 전화번호 |
| 고객 유형 | `customer_type` | 개인·사업자 구분 |
| 상호명 | `company_name` | 사업자 고객의 상호 |
| 사업자등록번호 | `registration_number` | 사업자 고객의 등록번호 |
| 기본 주소 | `default_address` | 다음 견적에 재사용할 주소 |

### 등록 품목 `CatalogItem` (`catalog_item`)

재사용할 품목과 기본 단가

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 품목명 | `name` | 재사용할 품목 이름 |
| 기본 단가 | `default_price` | 견적을 작성할 때 불러올 단가 |
| 단위 | `unit` | 수량 단위 |

### 거래 `Deal` (`deal`)

견적부터 입금까지 이어지는 업무 단위

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 거래명 | `name` | 거래를 구분하는 이름 |
| 거래 진행 단계 | `status` | 거래의 현재 상태 |
| 작업 예정일 | `scheduled_date` | 작업을 시작할 예정 날짜. 시각은 관리하지 않는다. 한 번 정하면 바꿀 수 없다 |
| 작업 확정 일시 | `confirmed_at` | "작업 확정"을 누른 시각. 견적 수락 일시와 다름 |
| 작업 완료 일시 | `completed_at` | 작업을 완료 처리한 시각 |
| 상태 변경 일시 | `status_changed_at` | 거래 상태가 마지막으로 바뀐 시각. 전체 목록의 카드 날짜와 정렬 기준. 상태가 그대로인 수정은 바꾸지 않음 |
| 청구 건너뜀 여부 | `invoice_skipped` | 청구서를 보내지 않고 건너뛰었으면 true. 처음은 false이고 한 번 true가 되면 입금 완료 뒤에도 유지하며 청구서를 보낼 수 없다. API 응답 필드 `invoiceSkipped`로 내려준다. 청구서를 보냈는지는 청구서가 있는지로 확인한다 |
| 입금 예정일 | `payment_due_date` | 돈을 받기로 한 현재 날짜. 견적서를 쓸 때 정하고 청구서를 보낼 때 바꿀 수 있음. 목록과 기한 지남 계산은 이 값을 씀 |
| 공유 토큰 | `share_token` | 고객 링크를 식별하는 무작위 값. 거래마다 하나 |

DB에 저장하지 않고 다른 값으로 계산하는 값은 다음과 같다. 입금 예정일, 견적서 수락 일시, 작업 완료 일시가 기준이다.

| 한글명 | 영문명 | 정의 |
|---|---|---|
| 입금 예정일까지 남은 일수 | `d_day` | 입금 예정일 − 오늘(한국 날짜)을 일 단위로 계산한 값. 당일은 0, 지났으면 음수 |
| 입금 예정일 미정 여부 | `payment_due_date_undecided` | 청구 전(`WORK_COMPLETED`) 또는 입금 대기(`PAYMENT_PENDING`) 거래에 입금 예정일이 없으면 true. 견적서를 쓸 때 정하지 않았거나 해제한 경우 |
| 기한 지남 | `overdue` | 입금 예정일이 오늘보다 이전인 청구/입금대기 거래 |
| 견적 확정일 | `estimate_accepted_date` | 유효한 견적서의 수락 일시를 한국 날짜로 나타낸 값 |
| 작업 완료일 | `work_completed_date` | 작업 완료 일시를 한국 날짜로 나타낸 값. 시각은 내려주지 않는다 |

### 견적서 `Estimate` (`estimate`)

고객에게 제시한 금액·조건과 당시 정보. 수정하면 기존 행을 취소하고 새 행을 추가함

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 견적번호 | `estimate_number` | 고객에게 보이는 견적서 번호. 내부 식별자인 견적서 ID와 다름 |
| 견적 제목 | `title` | 견적서 제목이자 작업명 |
| 견적서 상태 | `status` | 견적서의 발송·열람·확정·취소 상태 |
| 공급자 이름 또는 상호명 | `supplier_name` | 견적서에 기록된 공급자 이름 |
| 공급자 연락처 | `supplier_phone` | 견적서에 기록된 공급자 전화번호 |
| 공급자 사업자등록번호 | `supplier_registration_number` | 견적서에 기록된 공급자 등록번호 |
| 입금 은행 | `bank` | 견적서에 기록된 은행 |
| 계좌번호 | `account_number` | 견적서에 기록된 계좌번호 |
| 예금주 | `account_holder` | 견적서에 기록된 예금주 |
| 고객명 | `customer_name` | 견적서에 기록된 고객 이름 |
| 고객 연락처 | `customer_phone` | 저장하되 견적서에 표시하지 않는 전화번호 |
| 고객 유형 | `customer_type` | 견적 당시 고객의 개인·사업자 구분 |
| 고객 상호명 | `customer_company_name` | 견적서에 기록된 고객 상호 |
| 고객 사업자등록번호 | `customer_registration_number` | 견적서에 기록된 고객 등록번호 |
| 작업 주소 | `work_address` | 작업 장소 |
| 작업 예정일 | `scheduled_date` | 견적서에 제시한 작업 예정 날짜. 시각은 관리하지 않는다 |
| 공급가액 | `supply_amount` | 견적의 부가세를 뺀 금액 |
| 세액 | `vat_amount` | 견적의 부가세 금액 |
| 합계 | `total_amount` | 견적의 공급가액과 세액을 더한 금액 |
| 계약금 설정 유형 | `deposit_type` | 계약금을 정한 방식 |
| 계약금 금액 | `deposit_amount` | 받기로 한 계약금. 실제 입금액과 다름 |
| 입금 예정일 | `payment_due_date` | 견적서에 제시한 입금 예정일. 거래의 입금 예정일은 이 값에서 시작함 |
| 고객 전달 내용 | `message` | 견적서의 비고. 발송 메시지와 다름 |
| 수락 주체 | `accepted_by` | 고객 수락인지 사장님 직접 확정인지 구분 |
| 수락 일시 | `accepted_at` | 견적이 확정된 시각 |
| 취소 일시 | `canceled_at` | 새 견적서로 대체된 시각. 대체되지 않았으면 NULL |

### 견적 품목 `EstimateItem` (`estimate_item`)

견적서에 적힌 개별 품목

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 품목명 | `name` | 견적서에 적힌 품목 이름. 규격 포함 |
| 수량 | `quantity` | 품목 수량. 소수 한 자리까지 허용 |
| 단위 | `unit` | 수량 단위. 선택 |
| 적용 단가 | `unit_price` | 이 견적에 실제 적용한 단가. 0원 허용 |
| 부가세 유형 | `vat_type` | 이 품목의 별도·포함·미적용 구분. 한 견적서에 여러 유형을 섞을 수 있음 |
| 표시 순서 | `display_order` | 견적서 안에서의 표시 순서 |

### 견적서 열람 이력 `EstimateViewHistory` (`estimate_view_history`)

공유 링크로 견적서를 연 기록

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 열람 일시 | `viewed_at` | 공유 링크를 연 시각 |

### 견적서 발송 이력 `EstimateSendHistory` (`estimate_send_history`)

보내기 버튼을 누른 기록. 전송 성공을 뜻하지 않음

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 발송 수단 | `channel` | 견적서를 보낼 때 선택한 수단 |
| 발송 요청 메시지 | `message` | 해당 발송에 사용한 메시지 |
| 발송 요청 일시 | `send_requested_at` | 보내기 버튼을 누른 시각 |

### 청구서 `Invoice` (`invoice`)

작업 후 남은 금액을 청구하는 문서

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 청구번호 | `invoice_number` | 고객에게 보이는 청구서 번호. `I-발송일(yyyyMMdd)-거래 ID`. 예: I-20261217-301 |
| 공급가액 | `supply_amount` | 청구서에 적힌 부가세를 뺀 금액 |
| 세액 | `vat_amount` | 청구서에 적힌 부가세 금액 |
| 합계 | `total_amount` | 청구서의 공급가액과 세액을 더한 금액. 청구금액과 다름 |
| 청구 당시 누적 입금액 | `paid_amount_at_issue` | 청구서를 보낼 때까지 받은 금액. 이후 입금이 있어도 바뀌지 않음 |
| 청구금액 | `billing_amount` | 청구서를 보낼 때 고객에게 요청한 금액. 이후 입금이 있어도 바뀌지 않음. 현재 남은 돈과 다름 |
| 고객 전달 내용 | `message` | 청구서의 비고 |
| 발송 요청 일시 | `send_requested_at` | 청구서 보내기 버튼을 누른 시각 |

### 청구 조정 항목 `InvoiceAdjustment` (`invoice_adjustment`)

청구할 때 추가하거나 차감한 금액

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 조정 유형 (추가·차감) | `adjustment_type` | 추가 금액인지 차감 금액인지 구분 |
| 제목 | `title` | 조정 항목 이름 |
| 상세 사유 | `reason` | 조정한 이유 |
| 수량 | `quantity` | 조정 항목의 수량 |
| 단위 | `unit` | 조정 항목의 수량 단위. 선택 |
| 단가 | `unit_price` | 조정 항목의 단가. 부가세 유형이 별도이면 부가세를 뺀 금액, 포함이면 부가세를 포함한 금액 |
| 부가세 유형 | `vat_type` | 이 조정 항목의 별도·포함·미적용 구분. 견적 품목과 같은 규칙 |
| 공급가액 | `supply_amount` | 조정 항목의 부가세를 뺀 금액. 부가세 유형별 계산은 5절 금액 계산의 표와 같음 |
| 세액 | `vat_amount` | 조정 항목의 부가세 금액. 부가세 유형별 계산은 5절 금액 계산의 표와 같음 |
| 조정 금액 | `amount` | 추가하거나 차감할 부가세 포함 금액. 조정 항목의 공급가액과 세액을 더한 값 |

### 입금 내역 `Payment` (`payment`)

사장님이 기록한 실제 수령 건

| 한글명 | 컬럼 | 정의 |
|---|---|---|
| 입금 금액 | `amount` | 실제로 받은 금액 |
| 입금일 | `paid_date` | 해당 금액을 실제로 받은 날짜 |
| 결제 수단 | `method` | 고객이 돈을 낸 방법 |

## 4. Enum

Enum 값을 추가하거나 바꾸면 이 표도 같은 PR에서 고친다.

### 거래 진행 단계 `DealStatus`

사용하는 컬럼: `deal.status`

| 값 | 표시명 | 뜻 |
|---|---|---|
| `ESTIMATE_SENT` | 보냄 | 견적서의 보내기 버튼을 누름 |
| `ESTIMATE_VIEWED` | 고객 열람 | 고객이 링크를 처음 엶 |
| `ESTIMATE_CONFIRMED` | 견적 확정 | 고객이 수락하거나 사장님이 직접 확정함 |
| `WORK_IN_PROGRESS` | 작업 중 | 사장님이 작업 확정을 누름 |
| `WORK_COMPLETED` | 작업 완료 | 작업은 끝났고 청구서는 아직 보내지 않음 |
| `PAYMENT_PENDING` | 청구/입금대기 | 청구서를 보내거나 건너뛰었고 받을 돈이 남음 |
| `PAYMENT_COMPLETED` | 입금 완료 | 작업을 완료한 뒤 견적서 총금액(청구 항목 포함)을 전액 받음. 작업 완료 전에 전액을 받아도 작업 완료를 누를 때까지는 바뀌지 않음 |

### 견적서 상태 `EstimateStatus`

사용하는 컬럼: `estimate.status`

| 값 | 표시명 | 뜻 |
|---|---|---|
| `SENT` | 발송 | 발송을 요청해 견적서가 생성됨 |
| `VIEWED` | 열람 | 고객이 견적서를 열람함 |
| `ACCEPTED` | 수락 | 고객 또는 사장님이 견적을 확정함 |
| `CANCELED` | 취소 | 수정으로 새 견적서에 대체됨. 거래 취소가 아님 |

### 수락 주체 `AcceptedBy`

사용하는 컬럼: `estimate.accepted_by`

| 값 | 표시명 | 뜻 |
|---|---|---|
| `OWNER` | 사업주 | 사장님이 직접 확정함 |
| `CUSTOMER` | 고객 | 고객이 링크에서 수락함 |

### 계약금 설정 유형 `DepositType`

사용하는 컬럼: `estimate.deposit_type`

| 값 | 표시명 | 뜻 |
|---|---|---|
| `NONE` | 없음 | 계약금을 받지 않음 |
| `PERCENT_30` | 계약금 30% | 합계의 30% |
| `PERCENT_50` | 계약금 50% | 합계의 50% |
| `FULL` | 전액 | 합계 전액을 먼저 받음 |
| `CUSTOM` | 직접 입력 | 사장님이 금액을 직접 정함 |

### 발송 수단 `SendChannel`

사용하는 컬럼: `estimate_send_history.channel`

| 값 | 표시명 | 뜻 |
|---|---|---|
| `KAKAO` | 카카오톡 | 카카오톡으로 보냄 |
| `SMS` | 문자 | 문자로 보냄 |

### 부가세 유형 `VatType`

사용하는 컬럼: `estimate_item.vat_type`, `business.default_vat_type`

| 값 | 표시명 | 뜻 |
|---|---|---|
| `EXCLUSIVE` | 부가세 별도 | 금액에 10%를 추가함 |
| `INCLUSIVE` | 부가세 포함 | 금액에 세금이 포함됨 |
| `NOT_APPLICABLE` | 부가세 해당 없음 | 세금을 적용하지 않음 |

### 고객 유형 `CustomerType`

사용하는 컬럼: `customer.customer_type`, `estimate.customer_type`

| 값 | 표시명 | 뜻 |
|---|---|---|
| `INDIVIDUAL` | 개인 | 사업자가 아닌 고객 |
| `BUSINESS` | 사업자 | 상호와 사업자등록번호를 입력할 수 있는 고객 |

### 조정 유형 `AdjustmentType`

사용하는 컬럼: `invoice_adjustment.adjustment_type`

| 값 | 표시명 | 뜻 |
|---|---|---|
| `ADDITION` | 추가 | 청구금액에 더함 |
| `DEDUCTION` | 차감 | 청구금액에서 뺌 |

### 결제 수단 `PaymentMethod`

사용하는 컬럼: `payment.method`

| 값 | 표시명 | 뜻 |
|---|---|---|
| `BANK_TRANSFER` | 계좌이체 | 계좌로 받음 |
| `CASH` | 현금 | 현금으로 받음 |
| `CARD` | 카드 | 카드로 받음 |
| `OTHER` | 기타 | 그 외 방법으로 받음 |

### 소셜 로그인 제공자 `OAuthProvider`

사용하는 컬럼: `member.oauth_provider`

| 값 | 표시명 | 뜻 |
|---|---|---|
| `KAKAO` | 카카오 | 카카오 계정으로 가입함 |
| `APPLE` | 애플 | Apple 계정으로 가입함 |

### 은행 `BankCode`

은행 이름과 금융결제원 코드의 목록이다. 값이 많으므로 코드의 `BankCode`를 기준으로 한다.

## 5. 금액 계산

금액은 원 단위로 관리하며 1원 미만은 반올림한다. 부가세 유형은 견적 품목과 청구 조정 항목마다 정한다. 아래 표는 품목(조정 항목)마다 계산하고, 견적서의 공급가액·세액·합계는 품목별 값을 모두 더한다. 청구서의 공급가액·세액은 견적서 값에 추가 항목을 더하고 차감 항목을 뺀 값이다. 품목 금액은 수량 × 적용 단가(조정 항목은 수량 × 단가)다.

| 부가세 유형 | 공급가액 | 세액 | 합계 |
|---|---|---|---|
| `EXCLUSIVE` | 품목 금액 | 공급가액 × 10% | 공급가액 + 세액 |
| `INCLUSIVE` | 품목 금액 ÷ 1.1 | 품목 금액 − 공급가액 | 품목 금액 |
| `NOT_APPLICABLE` | 품목 금액 | 0 | 품목 금액 |

DB에 저장하지 않고 입금 내역으로 계산하는 금액은 다음과 같다.

| 한글명 | 영문명 | 정의 |
|---|---|---|
| 이미 받은 돈 | `received_amount` | 거래의 입금 금액을 모두 더한 값. 계약금 약정액은 포함하지 않음 |
| 남은 돈 | `remaining_amount` | 현재 시점에 더 받아야 할 금액 |
| 계약금 충당액 | `deposit_covered_amount` | 입금 한 건 중 계약금을 채운 금액. 입금을 입금일 순서(같은 날이면 입금 ID순)로 쌓으며 계약금을 먼저 채운다. 0이면 계약금이 아닌 입금, 입금액과 같으면 전부 계약금 |
| 계약금 충당 완료일 | `deposit_covered_date` | 입금이 계약금을 모두 채운 날짜. 계약금 충당액을 입금일 순서로 쌓다가 계약금이 모두 채워지는 입금의 입금일. 계약금이 0원이거나 아직 다 채우지 못했으면 없음 |

청구금액과 남은 돈은 다음과 같이 계산한다.

- 청구금액 = 견적서 합계 + 추가 금액 − 차감 금액 − 청구 당시 누적 입금액
- 남은 돈 = 견적서 합계 + 추가 금액 − 차감 금액 − 이미 받은 돈

청구금액은 청구서를 보낼 때의 값으로 저장하고, 남은 돈은 조회할 때 계산한다.

계약금 충당액 = min(입금액, max(0, 계약금 − 이전 입금 누적액)). 저장하지 않고 조회할 때 유효한 견적서의 계약금 금액으로 계산한다.

## 6. 용어 추가 기준

- 테이블, 컬럼, Enum, API 필드에 쓰는 업무 용어를 추가한다. 지역 변수와 기술 용어는 추가하지 않는다.
- 기능을 개발하는 PR에서 함께 추가한다.
- 해당 도메인의 표에 한 줄로 추가하고, 관련 없는 행은 재정렬하지 않는다.
