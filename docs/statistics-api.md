# 본인 역량 분석 API

## 공통

- 인증된 USER만 접근한다. 로그인 principal의 `memberId`로 기존 `User`를 찾는다.
- 클라이언트가 통계 대상 `userId`나 점수를 보내지 않는다. URL·쿼리에 임의의 회원 ID를 보내도 조회 대상은 바뀌지 않는다.
- 기본 경로는 `/api/users/me/statistics`다. 성공 시 record DTO를 그대로, 오류 시 기존 `{ code, message }`를 반환한다.
- 모든 시각은 한국 현지 시각의 ISO LocalDateTime이다.
- GET은 읽기 전용이다. 한 응답의 쿼리는 REPEATABLE READ로 동일한 DB 스냅샷을 읽는다.
- 분야 ID와 이름은 `tbl_field`에서 읽고 ID 오름차순으로 반환한다. 미평가 분야도 포함한다.
- 현재 역량은 `tbl_competency`, 과거 역량은 `tbl_competency_history`에서 읽는다. 정상 평가 횟수는 기존 평가 자료에서 집계한다.
- 평가 커밋 후 비동기로 통계를 갱신하므로 원본 평가 횟수와 저장된 역량의 반영 시점이 일시적으로 다를 수 있다. `updatedAt`은 저장된 역량 중 가장 최근 변경 시각이며, 저장된 역량이 없으면 null이다.
- 이벤트 전달·처리에 실패한 누락은 서버 준비 완료 시와 기본 10분 간격의 재집계로 보완한다. 이 간격은 최대 지연 시간을 보장하지 않는다.

## GET /api/users/me/statistics

| 필드 | 의미 |
| --- | --- |
| `asOf` | 응답을 구성한 한국 시각 |
| `updatedAt` | 현재 역량의 최근 변경 시각. 없으면 null |
| `evaluationCounts` | 정상 평가 전체·연습·기업·통과 횟수 |
| `primaryFieldId` | 주력 분야 ID. 미평가는 null |
| `primaryFieldGrowth30Days` | 주력 분야의 현재 표시 숙련도와 30일 전 같은 시각의 표시 숙련도 차이 |
| `fields` | 분야별 점수·레벨·풀이 수·다음 목표 |

`fields`의 각 항목:

| 필드 | 의미 |
| --- | --- |
| `fieldId`, `fieldName` | 기존 분야 ID와 이름 |
| `evaluated` | 저장된 역량 행이 있는지 |
| `proficiencyScore`, `interestScore`, `level` | 표시 숙련도, 관심도, 레벨 |
| `practiceCount`, `companyCount`, `passedCount` | 분야별 정상 연습·기업·통과 평가 건수. 재도전 포함 |
| `nextLevel`, `nextLevelScore` | 다음 레벨과 표시 숙련도 하한. Lv.10이면 null |
| `remainingScore` | 다음 레벨까지 필요한 표시 숙련도. Lv.10이면 0 |

- 미평가는 0점/Lv.0이다. Lv.1 진입에 필요한 것은 첫 정상 평가이며 숙련도 하한은 0이다.
- 정상 미통과 후 역량이 생기면 숙련도 0점/Lv.1이다.
- 주력 분야는 내부 숙련도 내림차순, 관심도 내림차순, 분야 ID 오름차순으로 결정한다.
- 기업 한 평가가 여러 분야에 걸쳐도 전체 평가 횟수는 한 번이다. 분야별 횟수에는 각 분야에 한 번씩 포함한다.

## GET /api/users/me/statistics/history?period=MONTH

- `period`: `WEEK` 또는 `MONTH`. 생략 시 `MONTH`, 지원하지 않는 값은 `400 INVALID_INPUT`이다.
- WEEK: 현재와 7일 전 같은 시각을 비교한다. 추이는 오늘을 포함한 최근 7일의 일별 7시점이다.
- MONTH: 현재와 한 달 전 같은 시각을 비교한다. 추이는 이번 달을 포함한 최근 6개월의 월별 6시점이다.
- 과거 일·월의 추이 기준은 해당 일·월의 마지막 시각이다. 진행 중인 오늘·이번 달의 마지막 시점은 현재 시각이다.
- 과거 일·월의 마지막 시각은 PostgreSQL 정밀도에 맞춘 `23:59:59.999999`를 사용한다.
- 월말 비교는 Java의 `minusMonths` 규칙을 따른다. 예: 3월 31일의 한 달 전은 2월 말일이다.

| 필드 | 의미 |
| --- | --- |
| `period`, `asOf`, `comparisonAt` | 선택 기간, 현재 시각, 과거 비교 시각 |
| `comparison` | 분야별 `current`, `previous`, `proficiencyChange`, `interestChange` |
| `points` | 시간순 시계열. 각 항목은 `at`과 전체 분야 `fields`를 포함 |

- `current`, `previous`, 추이의 `fields` 항목에는 분야 ID·이름, `evaluated`, 표시 숙련도·관심도·레벨이 들어 있다.
- 이력 기준 시각은 포함한다. 같은 시각에 이력이 여럿이면 가장 큰 history ID를 선택한다.
- 활동이 없는 기간에는 직전 값을 유지한다. 최초 이력 전은 0점/Lv.0이다.
- 숙련도 변화량은 상한 100점을 적용한 표시 점수끼리 비교한다.
- 조회 기간 시작 전의 최신 값과 기간 내 변경을 각각 한 번씩 조회하여 모든 시점을 구성한다. 분야·시점마다 개별 쿼리를 실행하지 않는다.

## 오류와 검증

- 미인증은 `401 UNAUTHORIZED`, USER 이외 역할 또는 User 매핑이 없으면 `403 ACCESS_DENIED`다.
- 완료된 평가의 분야 연결이 누락돼 있으면 기존 공통 예외인 `400 FIELD_NOT_FOUND`로 실패하고, 해당 평가를 조용히 누락시키지 않는다.
- 시계열 검증은 빈 이력, 최초 이력 전, 직전 값 유지, 같은 시각의 이력, 기준 시각 포함, 월말과 윤년을 포함한다.
- MockMvc는 실제 프로젝트 SecurityConfig로 인증·역할과 principal 전달, 기간 바인딩을 검증한다.
- 실제 DB 조회·잠금 통합 검증과 AI 요약 API는 후속 단계다.
