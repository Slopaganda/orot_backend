# Orot 백엔드

이력서 대신 실무 문제 풀이로 구직자와 기업을 연결하는 블라인드 채용 플랫폼의 백엔드.
Java 25, Spring Boot 4.2, Spring Security + JWT, JPA, PostgreSQL 17, Redis 7. 패키지는 `com.slop.orot`.

답변과 커밋 메시지는 한국어로 쓴다.

## 명령어

- 로컬 DB·Redis 실행: `infra/local` 폴더에서 `docker compose up -d`
- 서버 실행: `./gradlew bootRun`
- 테스트: `./gradlew test` (DB 컨테이너와 `application-secret.properties`가 있어야 통과)

## 꼭 지킬 규칙

- `ddl-auto=validate`라서 JPA가 테이블을 만들지 않는다. **엔티티를 추가·변경하면 `infra/sql/0N_xxx.sql`도 같이 고친다.** 새 테이블은 다음 번호로 새 SQL 파일을 만든다.
- 이미 만들어진 DB는 SQL 파일을 고쳐도 바뀌지 않는다. 로컬은 `infra/local`에서 `docker compose down -v`로 볼륨을 지운 뒤 `up -d`와 SQL 실행을 다시 한다. (DB·Redis 데이터가 모두 지워진다.) (제안)
- Entity를 응답으로 직접 반환하지 않는다. 요청·응답은 도메인의 `dto` 폴더에 `record`로 만든다.
- 비즈니스 로직은 Service에 둔다. Controller는 `@Valid` 검증과 응답 반환만 한다.
- 실패는 `throw new BusinessException(ErrorCode.XXX)`로 던진다. 새 에러는 `ErrorCode` enum에 추가한다.
- Entity는 `@NoArgsConstructor(access = AccessLevel.PROTECTED)` + private `@Builder` 생성자로 만들고 setter를 쓰지 않는다.
- 상태 값은 `@Enumerated(EnumType.STRING)`로 저장하고, SQL에도 같은 값으로 `CHECK` 제약을 건다. 철자는 `CANCELED`(L 하나).
- 로그인한 회원 ID는 `@AuthenticationPrincipal Long memberId`로 꺼낸다. 역할은 `USER`, `COMPANY`, `ADMIN`.
- **블라인드 규칙:** 기업에게 가는 응답에는 참여자의 이메일·닉네임·이름 등 신원 정보를 넣지 않는다. 참여자는 익명 번호로만 식별한다. 이메일은 동의가 확인된 연락처 제공 응답에서만 내려준다.
- LLM·S3 같은 외부 시스템은 `infra/` 패키지를 통해서만 호출한다.

## 하면 안 되는 것

- `application-secret.properties`, `infra/local/.env` 같은 시크릿 파일을 커밋하거나 값을 코드에 적지 않는다.
- `dev`, `main` 브랜치에 직접 커밋·push하지 않는다. `feature/<도메인>-<작업>` 브랜치에서 작업하고 `dev`로 PR을 올린다.
- `git add .`을 쓰지 않는다. 커밋할 파일을 지정해서 add한다.
- 문서(`docs/backend-common-guide.md`)에 "(제안)"으로 표시된 항목은 확정된 규칙처럼 코드에 적용하지 않는다. 필요하면 사용자에게 먼저 묻는다.

## 상세 문서

@docs/backend-common-guide.md
