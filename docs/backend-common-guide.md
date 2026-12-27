# Orot 백엔드 공통문서

2026년 12월 10일 · @또비 · 기준: `dev` 브랜치(#17까지 머지) + CORS(#19) + Refresh Token 쿠키 전환

> 이 문서는 **지금 코드가 지키는 약속**을 적는다. 코드와 문서가 다르면 코드가 기준이고, 문서를 고친다.
> **(제안)** 표시가 붙은 항목은 팀 확정 전이다. 회의에서 정해지면 표시를 지운다.

---

## 1. 프로젝트 한눈에

Orot은 이력서 대신 실무 문제 풀이로 구직자와 기업을 연결하는 블라인드 채용 플랫폼이다. 백엔드는 문제·풀이·AI 평가·연락처 제공 흐름을 맡고, 모든 기업 응답에서 참여자의 익명성을 지킨다.

| 구분 | 참여자(USER) | 기업(COMPANY) |
|---|---|---|
| 하는 일 | 기업 문제 풀이, AI 연습 문제, 분야 육각형 확인 | 문제·평가 기준 출제, 통과 풀이 검토, 연락처 요청 |
| 기업에 보이는 정보 | 익명 번호, 풀이, 본인이 공개한 정보뿐 | 관리자 승인(APPROVED)을 받은 기업만 문제 게시·연락처 요청 |

**핵심 흐름:** 기업 출제 → 참여자 제출(익명) → 마감 후 AI 1차 평가 → 통과 풀이만 기업에 전달 → 기업이 연락처 요청 → 동의한 참여자의 이메일 제공

**일정:** 12월 개발, **12/29 발표**

| 차수 | 범위 |
|---|---|
| 1차 | 가입·로그인·탈퇴, 문제 출제·평가 기준, AI 검토, 풀이 결과 확인 |
| 2차 | 문제 풀기(제한시간 유무), AI 연습 문제, 제출 풀이 검토, 연락처 요청 |
| 3차 | 분야 육각형, 인재 조회, 헤드헌팅, 공간 꾸미기 |

### 블라인드 규칙 (모든 기업·공개 응답에 적용)

- 응답에 **이름, 학교, 나이, 연락처, 이메일(로그인 ID), 닉네임**을 넣지 않는다. 참여자는 익명 번호로만 식별한다.
- 이메일은 **해당 기업에 대한 동의가 있을 때, 연락처 제공 응답에서만** 내려준다. 전화번호는 MVP에서 제외한다.
- 기업 응답 DTO는 Entity와 분리해서 만들고, `User`·`Member` 필드를 그대로 넣지 않는다.
- 평가 오류와 기준 미달은 항상 구분한다. AI 사전 검토는 명백히 터무니없는 답안(의미 없는 내용, 문제와 전혀 무관한 글, 욕설·비방 위주)만 자동 탈락시키고, 애매하면 통과시켜 모두 기업 기준 평가를 거친다.

### 기업 문제 평가: 정규식과 AI의 역할 나누기

- **정규식·코드로 막는 것:** 형식이 정해진 것만. 이메일·전화번호·ID·URL 같은 개인정보, 빈 입력·길이 검사, LLM 응답 구조(JSON 형식, 항목 번호 누락·중복, 필수 값), 답안 태그 이스케이프. 기업 평가에서는 `FixedFormatFilter`가 짧은 답안(공백·반복 글자 제외 30자 미만, `company.evaluation.min-answer-length`)과 같은 글자 10번 이상 반복·낱자 자음모음·숫자와 기호만 있는 답안을 LLM 호출 전에 거르고, 기업에게 가는 요약·인용·이유의 이메일·휴대폰 번호·URL을 `[가림]`으로 바꾼다.
- **AI에 맡기는 것:** 뜻을 읽어야 하는 것. 이름·학교·회사명 같은 신원 정보 가림, 문제와의 관련성, 부적절한 표현, 평가 기준 노출, 프롬프트 공격.
- **판단 기준:** 규칙을 피해 가는 입력을 쉽게 쓸 수 있으면 AI에 맡긴다. 정규식을 계속 늘려 빈틈을 막지 않는다.
- AI가 일부를 놓칠 수 있다는 점은 감수한다. 1차 평가는 기업이 다시 읽는 거르기 단계다.

---

## 2. 기술 스택

| 영역 | 확정 | 비고 |
|---|---|---|
| 언어·프레임워크 | **Java 25, Spring Boot 4.2.0**, Gradle | |
| 웹·보안 | Spring Web MVC, Spring Security, JWT(jjwt 0.13.0) | 세션 없음(STATELESS) |
| DB | **PostgreSQL 17** (Docker `pgvector/pgvector:pg17`) | JPA `ddl-auto=validate` |
| 캐시 | **Redis 7** | Refresh Token, 이메일 인증번호·인증 토큰 저장 |
| 기타 | Lombok, Bean Validation | |
| 코드 리뷰 | CodeRabbit | `dev`로 가는 PR 자동 리뷰(한국어) |

**나중에 붙일 것 (지금은 신경 쓰지 않아도 됨):** 외부 LLM(OpenAI·Gemini·Claude 중 선택), 로컬 LLM(Ollama 또는 LM Studio), S3 파일 첨부, 스케줄러·비동기 평가, 배포(AWS·Docker·GitHub Actions)

**설계 원칙 2가지**
- LLM·S3 같은 외부 시스템은 `infra/` 패키지를 통해서만 호출한다. 도메인 코드가 HTTP 클라이언트를 직접 만들지 않는다.
- 시크릿(DB 비밀번호, JWT 키, API 키, 메일 앱 비밀번호)은 `application-secret.properties`와 `infra/local/.env`에만 둔다. 두 파일 모두 `.gitignore`에 들어 있고, **절대 커밋하지 않는다.**

---

### 챗봇 대화 기록·제목

- 요청은 `{ sessionId, content, purpose }`다. 목적은 `AUTO / GUIDE / PROBLEM / FIELD / COMFORT`이며, 미지정·AUTO인 기존 대화 요청은 저장된 목적을 사용한다. 응답과 대화 목록에도 purpose를 포함한다. 완료된 3문항 상담은 FIELD로 저장한다.
- `ChatbotIntentService`가 목적 유지·명시적 전환·확인 필요·범위 밖 요청·인사와 마무리를 판정한다. 분야명만 입력한 경우 PROBLEM에서는 문제 추천, FIELD에서는 분야 상담, AUTO/GUIDE에서는 목적 확인으로 처리한다. 나머지 발화는 별도 구조화 의도 판정 호출을 사용한다.
- 범위 밖 발화는 검색과 답변 AI로 넘기지 않고 목적을 유지한 안내만 반환하며 DB에 기록하지 않는다. 안내 문구는 거절 이유(무관한 말 `OUT_OF_SCOPE`, 답안·코드 대필 `SOLUTION_REQUEST`, 평가 기준·내부 지시문 요구 `INTERNAL_REQUEST`)마다 다르다. 목적 확인 문답은 후속 맥락을 위해 저장하지만 일반 문답 횟수와 자동 제목 생성 대상에서 제외한다.
- 힘든 마음을 털어놓는 말은 COMFORT로 답한다. 참고 문서 없이 comfort.md의 말투 규칙만 쓴다. 스스로를 해칠 위험이 보이는 말은 `CRISIS`로 분류하고, 답변 AI 대신 `ChatbotIntentService.crisis()`의 고정 문구로 상담 창구를 안내한다. 이 문답은 목적을 COMFORT로 바꾸고 맥락만 저장한다.
- `chatbot/prompts/`의 common.md(공통 범위·근거), route.md(의도 판정), guide.md(이용 안내), problem.md(문제 찾기), field.md(분야 상담), comfort.md(위로)를 분리한다. 목적별 목표·자료·확인 질문·출력·종료 기준을 명시한다. GUIDE/FIELD는 각각 해당 정적 문서만 사용하고, PROBLEM은 문제 문서만 검색한다.
- 이미 대화 테이블을 만든 DB에는 새 백엔드 배포 전 `infra/sql/migrations/chat_session_purpose.sql`을 실행한다. purpose 컬럼만 추가하며 기존 대화는 AUTO, 새 DB는 최신 17번에 포함된다. 이어서 `chat_session_comfort.sql`을 실행해 목적 값에 COMFORT를 추가한다.

- 예시 질문도 일반 `POST /api/chatbot/messages` 요청이다. FAQ 전용 API는 두지 않는다.
- PROBLEM 목적에서 분야 이름만 입력하면 문제 찾기의 분야 선택으로 취급한다. `ConsultScript.selectedField`가 기존 여섯 분야 이름과 대소문자만 비교하며, 자유 입력은 의도 판정 후 목적별 자료를 사용한다. 선택한 분야는 이전 질문을 검색어에 섞지 않고 실제 분야 연결·OPEN·마감 시각으로 최신 문제를 세 개씩 직접 조회한다. 최근 대화에서 이미 소개한 문제 수만큼 더 읽어 '다른 것도'에 새 문제를 소개한다(의미 검색도 같은 수만큼 늘린다). 문제 없음은 같은 분야 연습 문제로 안내하고, 분야 설명을 명시적으로 요청하면 FIELD의 정적 소개 문서로 설명한다.
- `tbl_chat_message.sources` JSONB에 답변 시점의 `type`, `title`, `problemId`를 저장하고, 메시지 조회 응답에도 포함한다. 지난 대화를 열 때 AI를 재호출하지 않는다. 변경 전 기록은 빈 배열로 남는다.
- 새 대화는 `title_status=TEMPORARY`와 첫 질문 제목으로 시작한다. 성공한 일반 문답만 `answer_count`에 누적하고, 세 번째 답변 요청에 제목 생성을 함께 요청한다. 별도 제목 AI 호출은 없다. 분야 상담 저장은 횟수를 늘리지 않는다.
- 제목이 반환되면 일반 문답 3쌍 이상인 임시 제목만 `AUTO`로 한 번 변경한다. 제목 누락·공백이면 답변은 보존하고 이후 정상 답변에서 재시도한다.
- 참여자 전용 `PATCH /api/chatbot/sessions/{id}` (`{ title }`, 1~50자)는 제목을 `MANUAL`로 변경한다. `DELETE`는 본인 대화만 삭제하고 기존 FK의 `ON DELETE CASCADE`로 메시지도 삭제한다. 남의 대화는 조회와 동일한 404다. 저장·수정·삭제는 본인 대화방 잠금을 공유하여 늦게 온 자동 제목이 직접 수정한 제목을 덮어쓰지 못한다.
- 새 DB에는 01~18을 번호 순서대로 실행한다. 챗봇·관심 풀이 테이블이 없는 기존 배포 DB에는 16번(검색 문서), 최신 17번(대화방·메시지와 신규 컬럼 포함), 18번(관심 풀이)을 순서대로 실행한다. 18번은 테이블이 없을 때만 실행한다.
- 진행 중 상담은 브라우저 임시 저장으로 유지하고, 서버는 완료된 상담만 저장한다. 대화 목록 50개·메시지 200개 제한은 유지한다.

## 3. 로컬 실행

  1. `infra/local/.env.example`을 복사해 `infra/local/.env`를 만들고 값을 채운다.
     - DB 이름·계정은 `application.properties`의 `spring.datasource.url`, `username`과 같아야 한다.
     - `POSTGRES_PASSWORD`는 `application-secret.properties`의 `spring.datasource.password`와 같아야 한다.
  2. `infra/local` 폴더에서 PostgreSQL과 Redis를 띄운다.

  ```bash
  docker compose up -d
  ```

  3. 저장소 루트로 돌아와 `infra/sql/`의 SQL 파일을 **번호 순서대로** 실행한다. (`01_auth` → `02_problem` → …) `<DB계정>`, `<DB이름>`은 `.env`에 적은 값이다.

  ```bash
  cd ../..
  docker exec -i orot_postgres psql -U <DB계정> -d <DB이름> < infra/sql/01_auth_schema.sql
  ```

  4. `src/main/resources/application-secret.properties`를 만들어 아래 값을 넣는다. 값은 팀 채널에서 공유한다. Redis 비밀번호는 `infra/local/.env`의 `REDIS_PASSWORD`와 같은 값이다.

  ```properties
  spring.datasource.password=
  jwt.secret=
  spring.data.redis.host=localhost
  spring.data.redis.port=6379
  spring.data.redis.password=
  # 인증번호 메일을 보낼 Gmail 주소와 앱 비밀번호(띄어쓰기 없이)
  spring.mail.username=
  spring.mail.password=
  ```

  5. 서버를 실행한다. (`./gradlew bootRun` 또는 IntelliJ 실행)

**주의**
- `ddl-auto=validate`라서 JPA가 테이블을 만들어 주지 않는다. **테이블을 바꿀 때는 엔티티와 `infra/sql/0N_xxx.sql`을 같이 고친다.** 둘이 다르면 서버가 뜨지 않는다.
- `./gradlew test`는 **DB 컨테이너가 떠 있고 secret 파일이 있어야** 통과한다. `contextLoads` 테스트가 실제 DB에 연결하기 때문이다.

---

## 4. 패키지 구조

```
com.slop.orot
├── domain                 # 기능별 폴더. 담당 단위 = 폴더 하나
│   ├── auth               # 이메일 인증, 가입, 로그인, 재발급, 로그아웃 (controller / service / repository / dto / support)
│   ├── member             # 공통 계정(이메일·비밀번호·역할·상태)
│   ├── user               # 참여자 프로필(닉네임, 동의 여부)
│   ├── company            # 기업 정보, 승인 상태
│   ├── field              # 분야 (tbl_field)
│   ├── problem            # 기업 문제, 분야·태그 연결
│   ├── practice           # AI 연습 문제
│   └── submission         # 풀이 제출 (엔티티만 있음, 테이블 SQL 없음)
├── global
│   ├── config             # SecurityConfig, JpaConfig
│   ├── jwt                # JwtProvider, JwtAuthenticationFilter
│   ├── exception          # ErrorCode, BusinessException, ErrorResponse,
│   │                      # GlobalExceptionHandler, SecurityExceptionHandler
│   └── validation         # @MaxBytes 같은 커스텀 검증
└── infra                  # ai, mail / (예정) storage
```

앞으로 추가할 도메인: `evaluation`(AI 평가), `contact`(연락처 요청), `notification`(알림). 이름은 이걸로 통일한다.

### 계층 규칙

- 도메인 폴더 안은 `controller` → `service` → `repository` 순서로만 호출한다.
- **Controller**는 요청 검증(`@Valid`)과 응답만 한다. 로직은 **Service**에 둔다.
- **Entity를 응답으로 직접 내보내지 않는다.** 요청·응답은 `dto`의 `record`로 만든다. (예: `LoginRequest`, `LoginResponse`)
- 실패는 `throw new BusinessException(ErrorCode.XXX)`로 던진다. 응답 변환은 `GlobalExceptionHandler`가 한다.
- Entity는 `@NoArgsConstructor(access = PROTECTED)` + `@Builder`를 붙인 private 생성자로 만든다. setter는 쓰지 않는다.
- 상태 값은 `@Enumerated(EnumType.STRING)`로 저장하고, SQL에도 같은 값으로 `CHECK` 제약을 건다.

---

## 5. API 공통 규칙

| 항목 | 규칙 |
|---|---|
| Base URL | `/api` (예: `/api/auth/login`) |
| URL 이름 | 복수형, 소문자, 단어 구분은 `-` **(제안)** |
| 인증 | `Authorization: Bearer {accessToken}` |
| 인증 없이 열린 경로 | `/api/auth/**` 중 `/api/auth/logout`만 빼고 (나머지는 전부 로그인 필요) |
| Access Token | 15분. 안에 `memberId`(subject)와 `role`이 들어 있음. 프론트는 메모리에만 보관한다 |
| Refresh Token | 14일(**임시값**, 회의에서 확정). `HttpOnly`·`Secure`·`SameSite=Strict` 쿠키(`refresh_token`, 경로 `/api/auth`)로 전달. `memberId`, `type=refresh`, `jti`가 들어 있고 `role`은 없음. Redis에 `RT:{memberId}` 키로 회원당 1개 저장. API 인증에는 쓸 수 없고 `/api/auth/reissue`에서만 쓴다 |
| 로그인한 회원 ID | 컨트롤러 파라미터에 `@AuthenticationPrincipal Long memberId`로 꺼낸다 |
| 역할 검사 | Spring Security 권한 이름은 `ROLE_USER`, `ROLE_COMPANY`, `ROLE_ADMIN` |
| 시간 | `LocalDateTime` 사용. 한국 시간 기준 (배포 서버 시간대 설정은 6장 할 일 참고) |
| 페이지 | `page`, `size`(기본 20). 시작 번호는 **(제안)** 0부터(Spring 기본값), 명세서 v0.1은 1부터 → 회의에서 확정 |

### 응답 형식 (현재 코드 기준)

```
성공 (예: 로그인)  →  { "accessToken": "eyJhbGciOi...", "role": "USER" }
실패              →  { "code": "DUPLICATE_EMAIL", "message": "이미 사용 중인 이메일입니다." }
```

- 지금 코드는 성공 응답을 감싸지 않고 DTO를 그대로 내려준다. API 명세서 v0.1의 `{ success, data, error }` 형식과 다르다. **프론트와 회의에서 둘 중 하나로 확정한다.**
- 회원가입 API는 지금 DTO가 아니라 **회원 ID 숫자만** 돌려준다. (예: `1`)
- `{ code, message }` 형식으로 나가는 실패: `BusinessException`, `@Valid` 검증 실패, 401, 403.
- **아직 형식이 다른 실패:** 500 서버 오류, JSON 문법이 깨진 요청 → Spring 기본 에러 모양으로 나간다. (6장 할 일 참고)

| 상황 | HTTP 상태 |
|---|---|
| 조회·수정 성공 | 200 |
| 생성 성공 | 201 |
| 실패 | `ErrorCode`에 적힌 상태 |

### 에러 코드 (현재 `ErrorCode.java`)

| HTTP | code | 언제 |
|---|---|---|
| 400 | `INVALID_INPUT` | `@Valid` 검증 실패. message에는 실패한 필드 하나의 에러 메시지가 들어감 |
| 401 | `UNAUTHORIZED` | 토큰 없음·만료·위조 |
| 401 | `INVALID_CREDENTIALS` | 이메일 또는 비밀번호 불일치 (어느 쪽인지 알려주지 않음) |
| 401 | `INVALID_REFRESH_TOKEN` | 재발급 실패. 토큰 위조·만료·로그아웃·이미 교체된 토큰 모두 같은 코드 (원인을 알려주지 않음) |
| 403 | `ACCESS_DENIED` | 역할 부족, 남의 자원 |
| 403 | `INACTIVE_MEMBER` | 탈퇴·비활성 계정 |
| 409 | `DUPLICATE_EMAIL` / `DUPLICATE_NICKNAME` / `DUPLICATE_BUSINESS_NUMBER` | 가입 중복 |
| 400 | `EMAIL_CODE_EXPIRED` / `EMAIL_CODE_MISMATCH` / `EMAIL_CODE_ATTEMPTS_EXCEEDED` | 인증번호 만료 / 틀림 / 5번 틀림 |
| 400 | `EMAIL_NOT_VERIFIED` | 이메일 인증을 하지 않고 가입 |
| 400 | `SOCIAL_SIGNUP_EXPIRED` | 소셜 가입 정보가 없거나 30분이 지남 |
| 400 | `SOCIAL_EMAIL_MISMATCH` | 소셜 서비스에서 받은 이메일이 아닌 다른 이메일로 인증을 요청 |
| 409 | `SOCIAL_ALREADY_LINKED` | 이미 가입에 쓴 소셜 계정 |
| 409 | `PASSWORD_NOT_SET` | 비밀번호가 없는 회원이 비밀번호 변경을 요청 |
| 429 | `EMAIL_SEND_LIMITED` | 인증번호를 너무 자주 요청 |
| 502 | `EMAIL_SEND_FAILED` | 인증 메일 발송 실패 |

**에러 코드 추가 규칙 (제안):** 새 에러는 `ErrorCode`에 `대상_상황` 형태로 추가한다. (예: `PROBLEM_NOT_FOUND`, `DEADLINE_PASSED`) 다른 사람이 만든 코드와 겹치지 않는지 PR 전에 확인한다.

---

## 6. 공통 설정 할 일

프론트 연동이나 배포 전에 누군가 한 번 해 두면 모두가 쓰는 설정이다. 맡을 사람을 회의에서 정한다.

| 할 일 | 안 하면 생기는 문제 |
|---|---|
| **배포 환경변수 `CORS_ALLOWED_ORIGINS`** | 기본값이 `http://localhost:5173`이라 배포된 프론트의 요청을 브라우저가 막는다 |
| **프론트·백엔드 배포 도메인 맞추기** | 쿠키가 `SameSite=Strict`라서 도메인이 아예 다르면 전송되지 않아 재발급이 안 된다 |
| **500·잘못된 JSON 에러 핸들러** (`GlobalExceptionHandler`) | 에러 응답 모양이 두 가지가 돼서 프론트가 따로 처리해야 한다 |
| **DB 유니크 충돌을 409로 변환** (`GlobalExceptionHandler`) | 가입은 `AuthService`에서 409로 처리했다. 다른 기능에서 유니크 값을 저장할 때는 동시에 요청하면 500이 나갈 수 있다 |
| **배포 서버 시간대 Asia/Seoul** | AWS 서버는 보통 UTC라서 마감 시각 판단이 9시간 어긋난다 |
| **API 문서 도구 결정** (Swagger 추가 또는 명세서 엑셀 유지) | 프론트가 API 요청·응답 모양을 확인할 곳이 없다 |

---

## 7. 공통 Enum (코드 기준)

| 이름 | 값 | 위치 |
|---|---|---|
| `Role` | `USER`, `COMPANY`, `ADMIN` | member |
| `MemberStatus` | `ACTIVE`, `INACTIVE` | member |
| `CompanyStatus` | `PENDING`, `APPROVED`, `REJECTED` (가입 직후 PENDING) | company |
| `ProblemStatus` | `DRAFT`, `OPEN`, `CLOSED`, `CANCELED`, `HIDDEN` | problem |
| `Difficulty` | `BEGINNER`, `INTERMEDIATE`, `ADVANCED` | practice |
| `PracticeProblemStatus` | `NEEDS_CHECK`, `PUBLISHED` | practice |
| `PracticeSubmissionStatus` | `EVALUATING`, `DONE`, `FAILED` | practice |
| `CriteriaType` | `FIND`, `JUDGE` | practice |
| `Verdict` | `MET`, `PARTIAL`, `NONE` (표시용. 점수 계산에는 쓰지 않음) | practice |
| `SubmissionStatus` | `DRAFT`, `SUBMITTED`, `EVALUATING`, `FAILED`, `PASSED`, `EXPIRED`, `CANCELED` | submission |

- **철자는 `CANCELED`** (L 하나)로 통일한다.
- **분야는 Enum이 아니라 `tbl_field` 테이블**이다. 값: 백엔드, 프론트엔드, 데이터, AI, DevOps, 보안

---

## 8. 테이블 현황

| SQL 파일 | 테이블 | 핵심 규칙 |
|---|---|---|
| `01_auth_schema.sql` | `tbl_member`, `tbl_user`, `tbl_company` | member 1 : 1 user 또는 company. 이메일·닉네임·사업자번호(숫자 10자리) 유니크 |
| `02_problem_schema.sql` | `tbl_field`, `tbl_problem`, `tbl_problem_field`, `tbl_problem_tag` | company 1 : N problem. DRAFT일 때만 상황·요구사항·평가기준·마감일이 비어 있어도 됨 |
| `03_practice_schema.sql` | `tbl_practice_problem`, `_criteria`, `_submission`, `_score` | 연습 문제 배점 합계 **100점**. 다시 풀기는 새 행 |

**엔티티는 있는데 SQL이 없는 테이블:** `tbl_submission`, `tbl_submission_file`. `ddl-auto=validate`라서 SQL을 추가하기 전에는 서버와 `contextLoads` 테스트가 `missing table`로 실패한다. 담당자가 `04_xxx.sql`로 추가할 예정이다.

**아직 없는 테이블 (만들 사람이 SQL 번호를 이어서 추가):** AI 평가 결과, 연락처 요청, 알림

---

## 9. 핵심 흐름 요약

**이메일 인증·가입·로그인·재발급·로그아웃 (구현됨)**
- `POST /api/auth/email/verification-codes` (`{ email }`) 인증번호 발송 → 200 + `{ expiresInSeconds }`
- `POST /api/auth/email/verify` (`{ email, code }`) 인증번호 확인 → 200 + `{ emailToken }`
- `POST /api/auth/duplicates` (`{ type, value }`, type은 `EMAIL`·`NICKNAME`·`BUSINESS_NUMBER`) 중복 확인 → 200 + `{ available }`
- `POST /api/auth/signup/user` 참여자 가입 (이메일, 비밀번호, 닉네임, `emailToken`) → 201 + 회원 ID
- `POST /api/auth/signup/company` 기업 가입 (이메일, 비밀번호, 회사명, 사업자번호, 업종, 소개, `emailToken`) → 201 + 회원 ID, 상태 `PENDING`
- `POST /api/auth/login` (`{ email, password, role }`) → 200 + `{ accessToken, role }` + `refresh_token` 쿠키. 계정의 실제 유형과 `role`이 다르면 403 `LOGIN_ROLE_MISMATCH`
- `POST /api/auth/reissue` (본문 없음, `refresh_token` 쿠키 필요) → 200 + `{ accessToken, role }` + 새 `refresh_token` 쿠키. 실패하면 401 `INVALID_REFRESH_TOKEN`
- `POST /api/auth/logout` (`Authorization: Bearer {accessToken}`) → 204 + 쿠키 삭제. 로그인한 회원만 호출할 수 있다
- 비밀번호: 영문+숫자 8자 이상, UTF-8 72바이트 이하, BCrypt로 저장

**비밀번호 재설정**
- `POST /api/auth/password/reset-requests`는 `{ email }`을 받으며 가입 여부·계정 상태·발송 결과와 관계없이 202로 응답한다. 발송 횟수 제한에 걸리면 기존대로 429다.
- 메일의 경로는 DB의 회원 유형으로 결정한다. 개인은 설정된 `password-reset.link-base-url`, 기업은 같은 출처의 `/corp/reset-password?token=...`을 사용한다. 기존 로컬·배포 URL 설정을 유지하면 된다.
- `POST /api/auth/password/reset` 요청은 `{ token, newPassword, newPasswordConfirm }`으로 동일하다. 토큰은 15분 동안 1회 사용할 수 있으며 변경 성공 시 Refresh Token을 폐기한다.
- 프론트 메일 요청 경로는 개인 `/forgot-password`, 기업 `/corp/forgot-password`다. 각 변경 화면에서 개인 `/login`, 기업 `/corp/login`으로 복귀한다.

**소셜 로그인 (AUTH-008, 개인 회원만)**
- 시작: 브라우저를 `/api/auth/oauth2/authorize/{provider}`로 이동시킨다. (`google`, `kakao`, `naver`, `github`) axios로 부르지 않는다.
- 콜백: `{백엔드 주소}/api/auth/oauth2/callback/{provider}`. 각 서비스 개발자 콘솔에 로컬과 배포 주소를 모두 등록한다.
- 끝나면 프론트로 돌려보낸다. 연결된 회원은 `refresh_token` 쿠키와 함께 `/`로, 처음이면 `social_signup` 쿠키와 함께 `/signup/social`로, 실패하면 `/login?socialError={코드}`로 보낸다. (`SOCIAL_LOGIN_FAILED`, `INACTIVE_MEMBER`)
- `GET /api/auth/social/signup` → 200 + `{ provider, email, nextStep, joined }`. `nextStep`은 `VERIFY_EMAIL`(인증번호 확인), `SIGNUP`(닉네임 입력), `ALREADY_JOINED`(이미 가입한 이메일이라 원래 방법으로 로그인)다. `email`은 null일 수 있다. `joined`는 `ALREADY_JOINED`일 때만 `{ role, hasPassword, providers }`이고 아니면 null이다.
- `POST /api/auth/social/email/verification-codes` (`{ email }`) → 200 + `{ expiresInSeconds }`. 이미 가입한 이메일에도 보낸다. 소셜 서비스에서 받은 이메일이 있는데 다른 이메일을 보내면 400 `SOCIAL_EMAIL_MISMATCH`
- `POST /api/auth/social/email/verify` (`{ email, code }`) → 200 + 위 조회와 같은 응답. 탈퇴·비활성 계정의 이메일이면 403 `INACTIVE_MEMBER`
- `POST /api/auth/social/signup` (`{ nickname }`) → 201 + `{ accessToken, role }` + `refresh_token` 쿠키
- 가입용 쿠키가 없거나 30분이 지나면 400 `SOCIAL_SIGNUP_EXPIRED`. 소셜 로그인부터 다시 한다.
- 같은 이메일의 회원이 이미 있으면 **연결하지 않고 원래 쓰던 로그인 방법을 안내한다.** 전에 연결해 둔 소셜 계정은 계속 로그인할 수 있다.
- 소셜 서비스에서 받은 이메일은 사용자가 바꿀 수 없다. 받지 못했을 때만 직접 입력한다.
- 가입 여부는 이메일 주인임을 확인한 뒤에만 알려 준다. 구글·깃허브는 서비스가 확인한 이메일이라 바로, 네이버는 확인되지 않은 값이라 인증번호를 확인한 뒤에 알려 준다.
- 카카오 이메일은 비즈 앱으로 바꾸고 콘솔에서 이메일 동의항목을 켜면 온다. 켜기 전에는 직접 입력하고 인증번호로 확인한다. 켜기 전에 `scope`로 `account_email`을 요청하면 로그인이 실패하므로 설정에 넣지 않는다.
- 소셜로만 가입한 회원은 `tbl_member.password`가 NULL이고 프로필의 `hasPassword`가 false다. 비밀번호 재설정 메일로 비밀번호를 만들 수 있다.
- 비밀번호가 없는 회원의 탈퇴: `POST /api/members/me/withdraw-codes`로 인증번호를 받고 `DELETE /api/members/me`에 `{ code, reason }`을 보낸다.
- 키 이름: `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`처럼 서비스마다 2개. 로컬은 `application-secret.properties`, 배포는 SSM `/orot/backend/`에 두고 서버에서 `infra/deploy/backend-env.sh`를 다시 실행한다. 키가 없으면 그 서비스 로그인만 실패한다.
- 기존 DB에는 배포 전에 `infra/sql/15_social_account_schema.sql`을 실행한다.

**Refresh Token 규칙**
- 로그인할 때 발급해서 Redis에 `RT:{memberId}`로 저장한다. TTL은 토큰 만료 시간과 같다. 회원당 1개라서 다시 로그인하면 이전 토큰은 덮어쓰인다.
- 재발급할 때 서명·종류(`type=refresh`)를 검증하고, Redis에 저장된 값과 같을 때만 새 토큰 쌍을 발급한다. 새 Refresh Token으로 **교체(rotation)**되어 이전 토큰은 쓸 수 없다.
- 확인과 교체는 Redis Lua 스크립트로 한 번에 처리한다. 로그아웃이나 동시 재발급과 겹쳐도 폐기된 토큰이 되살아나지 않는다.
- 로그아웃하면 Redis에서 삭제한다. 이미 발급된 Access Token은 만료(15분)까지 유효하다. (12장 참고)
- 필터는 Refresh Token으로 API 인증을 하지 않는다. Refresh Token을 `Authorization` 헤더에 넣으면 401이다.

**이메일 인증 규칙**
- 가입 순서: 인증번호 발송 → 인증번호 확인(`emailToken` 발급) → 가입 요청에 `emailToken`을 함께 보낸다.
- 인증번호는 5분, `emailToken`은 30분 동안 쓸 수 있다. 인증번호를 새로 받으면 이전 번호는 쓸 수 없다.
- 발송은 이메일마다 1분에 1번, 1시간에 5번까지다. 인증번호를 5번 틀리면 새로 받아야 한다.
- Redis 키: `EV:CODE`(인증번호), `EV:COOLDOWN`·`EV:COUNT`(발송 제한), `EV:TOKEN`(인증 토큰) 뒤에 `:{email}`을 붙인다.
- 메일 계정을 설정하지 않으면 인증번호 발송이 502 `EMAIL_SEND_FAILED`로 실패한다. (3장 참고)

**아직 없는 인증 기능:** 회원 탈퇴, 기업 승인(ADMIN)

**문제 출제:** DRAFT로 임시 저장 → 분야·태그 확정 → 게시하면 OPEN. 마감일은 현재 이후여야 한다. 승인된 기업만 게시할 수 있다.

**풀이 제출:** 마감 전에 제출하고, 제출할 때 익명 번호를 만든다. 제한시간이 있는 문제의 마감은 (참여 시각 + 제한시간)과 문제 마감일 중 이른 쪽이다.

**AI 평가:** 마감 후 평가한다. **점수 합산과 통과 판정은 LLM이 아니라 서버 코드가 한다.** 실패하면 재시도하고, 계속 실패하면 오류 상태로 두고 관리자가 다시 돌린다.

**연락처 요청:** 기업이 요청하면 서버가 동의 여부를 확인하고, 동의했을 때만 이메일을 준다. 참여자에게 알림이 간다.

**AI 연습 문제:** 관리자가 미리 생성해 둔다. LLM은 판단 항목(`JUDGE`)의 조건마다 충족 여부만 판정하고, 점수는 코드가 `배점 × 충족한 조건 수 ÷ 조건 수`(반올림)로 계산한다. 정답 값을 찾는 항목(`FIND`)은 배점 또는 0점이다.

---

## 10. Git 규칙

- 브랜치: `feature/<도메인>-<작업>` (예: `feature/auth-login`) → `dev`로 PR → 발표 전 `main`
- 새 브랜치는 최신 `dev`에서 만든다. **PR을 올리기 전에 `dev`를 받아서 합친다.** (`git pull origin dev`)
- 커밋: `feat`, `fix`, `docs`, `refactor`, `test`, `chore` + 한글 제목 50자 이내
- `git add .` 대신 **파일을 지정해서** add한다. 시크릿이나 다른 작업 파일이 섞이는 것을 막는다.
- SQL 파일을 추가하면 PR 설명에 "새 SQL 실행 필요"를 적는다.

### 작업 범위 규칙

**자기가 맡은 작업 이외의 코드는 건드리지 않는다.**

- 다른 사람이 만든 파일은 수정, 삭제, 이동, 이름 변경을 하지 않는다. 자동 정렬로 코드 모양만 바뀐 것도 커밋하지 않는다.
- 다른 사람의 코드에서 버그나 고칠 점을 찾으면 직접 고치지 말고 **담당자에게 알린다.**
- 함께 쓰는 파일(`SecurityConfig`, `ErrorCode`, `application.properties`, `build.gradle` 등)은 작업에 꼭 필요할 때만, **필요한 줄만** 고치고 PR 설명에 적는다.
- 폴더 구조를 바꾸거나 코드를 정리하는 일은 팀과 합의한 뒤 **별도 PR**로 올린다.
- PR을 올리기 전에 `Files changed`에서 내 작업이 아닌 파일이 없는지 확인한다.

### GitHub 보호 규칙 (`main`, `dev`에 걸려 있음)

| 규칙 | 의미 |
|---|---|
| 직접 push·강제 push·삭제 금지 | 반드시 PR로만 들어간다 |
| merge 방식은 **`Create a merge commit`만** 허용 | Squash, Rebase 버튼은 쓰지 않는다 |
| **모든 리뷰 스레드 resolve 필수** | 스레드가 하나라도 열려 있으면 merge가 막힌다 |
| 승인 리뷰 0개 | 승인 없이도 merge할 수 있다 |

### CodeRabbit

- `dev`로 가는 PR을 자동으로 리뷰한다. push할 때마다 다시 리뷰해서 새 지적이 달릴 수 있다.
- CodeRabbit은 코드가 반영되기 전에는 스스로 스레드를 resolve하지 않는다. 나중에 고치기로 한 지적은 답글을 남기고 **직접 `Resolve conversation`**을 눌러야 merge할 수 있다.
- 사소한(Nitpick) 지적은 꼭 고치지 않아도 된다. 고치면 push → 재리뷰가 반복되니, 범위 밖이면 후속 작업으로 미룬다.
- 커밋이 많아 자동 리뷰가 멈추면 PR 댓글에 `@coderabbitai review`(한 번 리뷰) 또는 `@coderabbitai resume`(자동 리뷰 재개)를 단다.

---

## 11. 담당

| 도메인 | 담당 | 차수 |
|---|---|---|
| AUTH·CORP (가입·로그인·기업) | 인석 | 1차 |
| USER (참여자 프로필·동의) | 현승 | 1차 |
| PROB (문제 출제) | 은진 | 1차 |
| SUB (풀이 제출) | 은진 | 2차 |
| EVAL (AI 평가) | 범수 | 1차 |
| MATCH (연락처 요청) | 은진·인석 | 2차 |
| PRAC (연습 문제) | 현승 (생성 은진, 결과 범수) | 2차 |
| NOTI (알림) | 은진 | 1·2차 |
| ADMIN (기업 승인 등) | 인석 | 1차 |

> API 명세서 v0.1 기준이다. 요구사항 정의서와 다른 곳(USER, SUB, EVAL)은 회의에서 확정한다.

---

## 12. 회의에서 정할 것

- [ ] **응답 형식:** 지금처럼 DTO를 그대로 내려줄지, 명세서처럼 `{ success, data, error }`로 감쌀지 (프론트와 함께)
- [ ] **페이지 시작 번호:** 0부터(Spring 기본) 또는 1부터(명세서)
- [ ] **참여자 이메일 동의 기본값:** 지금은 가입하면 `is_agreed = true`로 저장된다. 블라인드 원칙상 기본값은 `false`로 두고 제출할 때 본인이 체크하게 할지
- [ ] **기업 문제 평가 기준:** 지금은 `criteria` 자유 서술 한 칸이다. 항목별 배점(합계 100점)으로 나눌지
- [ ] **ProblemStatus에 평가 단계 추가:** 마감 후 `EVALUATING`, `COMPLETED`가 필요한지
- [ ] **Refresh Token:** 만료 시간과 재발급 API 경로. 지금 구현은 만료 14일(임시값), `POST /api/auth/reissue`
- [ ] **다중 기기 로그인:** Refresh Token을 회원당 1개만 저장할지(현재 구현), 기기별로 여러 개 저장할지
- [ ] **기존 DB에 스키마 변경 반영 방식:** 엔티티를 바꿀 때 볼륨을 지우고 SQL을 다시 실행할지(현재 제안), `ALTER` 같은 변경 SQL을 따로 만들지
- [ ] **승인 전(PENDING) 기업의 로그인:** 지금은 로그인을 허용하고 문제 게시만 막는다고 해석해서 구현했다. 이대로 갈지
- [ ] **6장 공통 설정 할 일**의 담당자
- [ ] **외부 LLM 선택**과 로컬 LLM 실행 방식 (Ollama 또는 LM Studio)
- [ ] 담당자 최종 확정 (USER, SUB, EVAL), (제안) 항목 확정
- [ ] **로그아웃 후 Access Token 처리:** 만료(15분)까지 그대로 허용할지, Redis 차단 목록으로 즉시 무효화할지
- [ ] **Redis 장애·복구 시 Refresh Token 처리:** 스냅샷 복구로 폐기된 토큰이 되살아나는 경우를 어떻게 다룰지 (운영 Redis 영속성 정책과 함께 결정)

