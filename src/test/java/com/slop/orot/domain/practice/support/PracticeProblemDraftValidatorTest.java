package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeClueDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeCriteriaDraft;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PracticeProblemDraftValidatorTest {

    private final PracticeProblemDraftValidator validator = new PracticeProblemDraftValidator();

    @Test
    @DisplayName("규칙을 모두 지킨 초안은 통과")
    void validate_valid() {
        assertThat(validator.validate(PracticeProblemDraftFixture.valid())).isEmpty();
    }

    @Test
    @DisplayName("배점 합계가 100이 아니면 걸린다")
    void validate_scoreSum() {
        PracticeProblemDraft draft = withCriteria(List.of(
                new PracticeCriteriaDraft("FIND", "정산금을 찾았는가", "72,000", List.of(), 3),
                new PracticeCriteriaDraft("JUDGE", "원인", "", List.of("조건 1", "조건 2"), 4),
                new PracticeCriteriaDraft("JUDGE", "계획", "", List.of("조건 1", "조건 2"), 3)));

        assertThat(validator.validate(draft)).anyMatch(problem -> problem.contains("합계가 10점"));
    }

    @Test
    @DisplayName("FIND의 핵심 값이 자료에 없으면 걸린다")
    void validate_expectedValueNotInSituation() {
        List<PracticeCriteriaDraft> criteria = new ArrayList<>(PracticeProblemDraftFixture.valid().criteria());
        criteria.set(0, new PracticeCriteriaDraft("FIND", "정산금을 찾았는가", "78,000", List.of(), 30));

        assertThat(validator.validate(withCriteria(criteria)))
                .anyMatch(problem -> problem.contains("78,000") && problem.contains("문제 자료"));
    }

    @Test
    @DisplayName("자릿수 쉼표가 달라도 자료에 있는 값으로 본다")
    void validate_expectedValueDigitGrouping() {
        List<PracticeCriteriaDraft> criteria = new ArrayList<>(PracticeProblemDraftFixture.valid().criteria());
        criteria.set(0, new PracticeCriteriaDraft("FIND", "정산금을 찾았는가", "72000", List.of(), 30));

        assertThat(validator.validate(withCriteria(criteria))).isEmpty();
    }

    @Test
    @DisplayName("FIND의 공개 기준에 정답 값이 들어 있으면 걸린다")
    void validate_expectedValueInItem() {
        List<PracticeCriteriaDraft> criteria = new ArrayList<>(PracticeProblemDraftFixture.valid().criteria());
        criteria.set(0, new PracticeCriteriaDraft("FIND", "72,000원이 틀렸다는 것을 찾았는가", "72,000", List.of(), 30));

        assertThat(validator.validate(withCriteria(criteria))).anyMatch(problem -> problem.contains("item에 정답 값"));
    }

    @Test
    @DisplayName("서버가 붙인 자료 번호는 FIND 정답 값으로 인정하지 않는다")
    void validate_expectedValueOnlyInMaterialNumber() {
        List<PracticeCriteriaDraft> criteria = new ArrayList<>(PracticeProblemDraftFixture.valid().criteria());
        criteria.set(0, new PracticeCriteriaDraft("FIND", "정산금을 찾았는가", "1", List.of(), 30));

        assertThat(validator.validate(withCriteria(criteria)))
                .anyMatch(problem -> problem.contains("\"1\"") && problem.contains("문제 자료"));
    }

    @Test
    @DisplayName("더 긴 시각의 일부로만 적힌 값은 FIND 정답 값으로 인정하지 않고, %가 붙은 숫자는 인정한다")
    void validate_expectedValueInsideLongerChunk() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        List<PracticeCriteriaDraft> time = new ArrayList<>(valid.criteria());
        time.set(0, new PracticeCriteriaDraft("FIND", "장애가 시작된 시각을 찾았는가", "14:02", List.of(), 30));

        assertThat(validator.validate(withSituation(valid.situation() + "장애 시작: 14:02:05\n", time)))
                .singleElement().asString().contains("\"14:02\"").contains("문제 자료");
        assertThat(validator.validate(withSituation(valid.situation() + "장애 시작: 14:02\n", time))).isEmpty();

        // 정답 값에는 단위를 붙이지 않으므로 자료의 "60%"에서 "60"을 찾는다.
        List<PracticeCriteriaDraft> percent = new ArrayList<>(valid.criteria());
        percent.set(0, new PracticeCriteriaDraft("FIND", "강사에게 돌아가는 비율을 찾았는가", "60", List.of(), 30));
        assertThat(validator.validate(withSituation(valid.situation(), percent))).isEmpty();
    }

    private PracticeProblemDraft withSituation(String situation, List<PracticeCriteriaDraft> criteria) {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        return new PracticeProblemDraft(valid.title(), situation, valid.requirement(), valid.clues(), valid.formulas(),
                valid.estimatedMinutes(), valid.passScore(), criteria);
    }

    @Test
    @DisplayName("단서 인용이 문제 자료에 있는지는 형식 검증에서 보지 않는다 (검수가 본다)")
    void validate_clueQuoteNotInSituation() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeProblemDraft draft = new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(),
                List.of(new PracticeClueDraft("승인 지연 시간은 999ms", "자료에 없는 인용")),
                valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria());

        assertThat(validator.validate(draft)).noneMatch(problem -> problem.contains("999ms"));
    }

    @Test
    @DisplayName("다른 평가 항목의 공개 문구에 FIND 정답 값이 들어 있으면 걸린다")
    void validate_expectedValueInOtherItem() {
        List<PracticeCriteriaDraft> criteria = new ArrayList<>(PracticeProblemDraftFixture.valid().criteria());
        PracticeCriteriaDraft judge = criteria.get(1);
        criteria.set(1, new PracticeCriteriaDraft("JUDGE", "72,000원의 정산 오류 원인을 설명했는가", "",
                judge.conditions(), judge.maxScore()));

        assertThat(validator.validate(withCriteria(criteria)))
                .anyMatch(problem -> problem.contains("다른 평가 항목의 item"));
    }

    @Test
    @DisplayName("JUDGE 조건이 2~5개가 아니거나 FIND에 조건이 있으면 걸린다")
    void validate_conditionCount() {
        PracticeProblemDraft draft = withCriteria(List.of(
                new PracticeCriteriaDraft("FIND", "정산금을 찾았는가", "72,000", List.of("조건"), 30),
                new PracticeCriteriaDraft("JUDGE", "원인", "", List.of("조건 1"), 40),
                new PracticeCriteriaDraft("JUDGE", "계획", "", List.of("조건 1", "조건 2"), 30)));

        assertThat(validator.validate(draft))
                .anyMatch(problem -> problem.contains("(FIND)의 conditions"))
                .anyMatch(problem -> problem.contains("(JUDGE)의 conditions는 2~5개"));
    }

    @Test
    @DisplayName("FIND나 JUDGE가 하나도 없으면 걸린다")
    void validate_needsBothTypes() {
        PracticeProblemDraft draft = withCriteria(List.of(
                new PracticeCriteriaDraft("JUDGE", "원인", "", List.of("조건 1", "조건 2"), 40),
                new PracticeCriteriaDraft("JUDGE", "계획", "", List.of("조건 1", "조건 2"), 30),
                new PracticeCriteriaDraft("JUDGE", "소통", "", List.of("조건 1", "조건 2"), 30)));

        assertThat(validator.validate(draft)).anyMatch(problem -> problem.contains("FIND 항목은 1~2개"));
    }

    @Test
    @DisplayName("읽을 수 없는 계산식이 있으면 걸린다")
    void validate_unreadableFormula() {
        PracticeProblemDraft draft = PracticeProblemDraftFixture.withFormulas(List.of("실결제액 * 0.6 = 정산금"));

        assertThat(validator.validate(draft)).anyMatch(problem -> problem.contains("계산식"));
    }

    @Test
    @DisplayName("한자가 섞여 있으면 걸린다")
    void validate_foreignScript() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeProblemDraft draft = new PracticeProblemDraft("講師 정산금 분석", valid.situation(), valid.requirement(),
                valid.clues(), valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria());

        assertThat(validator.validate(draft)).anyMatch(problem -> problem.contains("외국 글자"));
    }

    @Test
    @DisplayName("출제 의도에 베트남어 단어가 섞여 있으면 걸린다")
    void validate_foreignScriptInClue() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeProblemDraft draft = new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(),
                List.of(new PracticeClueDraft("강사정산금: 72,000", "팀이 tưởng 규칙대로 계산됐다고 오해할 수 있다.")),
                valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria());

        assertThat(validator.validate(draft)).anyMatch(problem -> problem.contains("외국 글자"));
    }

    @Test
    @DisplayName("평가 항목을 \"...\"으로 줄여 쓰거나 단서를 \"...\"만 옮기면 걸린다")
    void validate_placeholder() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        List<PracticeCriteriaDraft> criteria = new ArrayList<>(valid.criteria());
        PracticeCriteriaDraft first = criteria.get(0);
        criteria.set(0, new PracticeCriteriaDraft(first.itemType(), "...(판단 항목)", first.expectedValue(),
                first.conditions(), first.maxScore()));
        PracticeProblemDraft draft = new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(),
                List.of(new PracticeClueDraft("...", "빠진 값이 있다는 단서입니다.")),
                valid.formulas(), valid.estimatedMinutes(), valid.passScore(), criteria);

        List<String> problems = validator.validate(draft);

        assertThat(problems).anyMatch(problem -> problem.contains("줄여 쓴 값"));
        assertThat(problems).anyMatch(problem -> problem.contains("quote"));
    }

    @Test
    @DisplayName("생각하던 글이 situation에 들어가면 걸린다")
    void validate_leakedPlanning() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeProblemDraft draft = new PracticeProblemDraft(valid.title(),
                "회사는 가상으로 정합니다. find_items expected_value에는 410을 씁니다. " + "자료를 정합니다. ".repeat(40),
                valid.requirement(), valid.clues(), valid.formulas(), valid.estimatedMinutes(), valid.passScore(),
                valid.criteria());

        List<String> problems = validator.validate(draft);

        assertThat(problems).anyMatch(problem -> problem.contains("답변 칸 이름"));
        assertThat(problems).anyMatch(problem -> problem.contains("materials를"));
    }

    @Test
    @DisplayName("요구사항이 숨긴 값이나 단서를 알려 주면 걸린다")
    void validate_revealedClue() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeProblemDraft draft = new PracticeProblemDraft(valid.title(),
                valid.situation().replace("■ 상황\n", "■ 상황\n지원자는 정산금이 틀린 곳을 찾아야 합니다.\n"),
                "ID 103의 강사정산금: 72,000이 규칙과 다른 이유를 설명하세요.", valid.clues(), valid.formulas(),
                valid.estimatedMinutes(), valid.passScore(), valid.criteria());

        List<String> problems = validator.validate(draft);

        assertThat(problems).anyMatch(problem -> problem.contains("지원자"));
        assertThat(problems).anyMatch(problem -> problem.contains("72,000") && problem.contains("requirement"));
    }

    @Test
    @DisplayName("배경에 단서 인용이 그대로 있으면 걸리고, 자료에만 있으면 통과")
    void validate_clueInBackground() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        String backgroundSentence = "이번 달 정산 뒤 강사 정산금이 맞지 않는다는 문의가 들어왔습니다.";
        PracticeProblemDraft draft = new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(),
                List.of(new PracticeClueDraft(backgroundSentence, "정산금이 맞지 않는다.")), valid.formulas(),
                valid.estimatedMinutes(), valid.passScore(), valid.criteria());

        assertThat(validator.validate(draft)).singleElement().asString()
                .startsWith("background에 clues의 quote \"" + backgroundSentence + "\"");
        // 기본 초안의 단서("강사정산금: 72,000")는 자료 1에만 있다
        assertThat(validator.validate(valid)).isEmpty();
    }

    @Test
    @DisplayName("background에 지시문을 옮겨 적거나 요구사항에 영어가 붙으면 걸린다")
    void validate_echoedInstruction() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        String situation = valid.situation().replaceFirst("■ 상황\n[^■]*", "■ 상황\n회사 규모와 상황을 숫자와 함께 작성.\n");
        PracticeProblemDraft draft = new PracticeProblemDraft(valid.title(), situation + "추가 자료 ".repeat(40),
                "실패 원인으로 지목되는iest 후보를 제시하세요.", valid.clues(), valid.formulas(),
                valid.estimatedMinutes(), valid.passScore(), valid.criteria());

        List<String> problems = validator.validate(draft);

        assertThat(problems).anyMatch(problem -> problem.contains("background에 회사 규모"));
        assertThat(problems).anyMatch(problem -> problem.contains("되iest") || problem.contains("는iest"));
    }

    @Test
    @DisplayName("제목에 메모가 들어가거나 자료에 \\n 글자가 들어가면 걸린다")
    void validate_memoTitleAndEscapedNewline() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeProblemDraft draft = new PracticeProblemDraft("가상 회사: 테이크아웃 주문 앱",
                valid.situation().replace("■ 자료 2. 정산 규칙\n", "■ 자료 2. 정산 규칙\\n"), valid.requirement(),
                valid.clues(), valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria());

        List<String> problems = validator.validate(draft);

        assertThat(problems).anyMatch(problem -> problem.contains("메모"));
        assertThat(problems).anyMatch(problem -> problem.contains("줄을 바꿉니다"));
    }

    @Test
    @DisplayName("상황 설명이 영어 메모로 쓰이면 걸린다")
    void validate_memoBackground() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        String situation = valid.situation().replaceFirst("■ 상황\n[^■]*",
                "■ 상황\nLet's create a company: 회사 규모 48명, 제품: 문서 요약 API 3종, 문제: 요청이 몰리는 오후 1시부터 4시까지 지연이 생기고 GPU 비용이 늘어남.\n");
        PracticeProblemDraft draft = new PracticeProblemDraft(valid.title(), situation, valid.requirement(),
                valid.clues(), valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria());

        List<String> problems = validator.validate(draft);

        assertThat(problems).anyMatch(problem -> problem.contains("한국어 문장으로"));
        assertThat(problems).anyMatch(problem -> problem.contains("메모가 아니라"));
    }

    @Test
    @DisplayName("FIND 정답 값에 설명이나 단위가 붙으면 걸린다")
    void validate_expectedValueNotSingleValue() {
        List<PracticeCriteriaDraft> criteria = new ArrayList<>(PracticeProblemDraftFixture.valid().criteria());
        // "운영팀"은 자료에 있는 글이지만 숫자, 시각, 날짜, 버전이 아니다.
        criteria.set(0, new PracticeCriteriaDraft("FIND", "문의를 정리한 곳을 찾았는가", "운영팀", List.of(), 30));

        assertThat(validator.validate(withCriteria(criteria)))
                .anyMatch(problem -> problem.contains("\"운영팀\"") && problem.contains("하나만 씁니다"));
    }

    @Test
    @DisplayName("통과 기준이 60~70점이 아니면 걸린다")
    void validate_passScoreRange() {
        assertThat(validator.validate(withPassScore(59))).anyMatch(problem -> problem.contains("pass_score는 60에서 70 사이"));
        assertThat(validator.validate(withPassScore(71))).anyMatch(problem -> problem.contains("pass_score는 60에서 70 사이"));
        assertThat(validator.validate(withPassScore(99))).anyMatch(problem -> problem.contains("pass_score는 60에서 70 사이"));
        assertThat(validator.validate(withPassScore(60))).isEmpty();
        assertThat(validator.validate(withPassScore(70))).isEmpty();
    }

    @Test
    @DisplayName("자료가 3개보다 적으면 걸린다")
    void validate_materialCount() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        // 자료 3의 머리글만 지워 자료 2개로 만든다. 글 길이는 그대로 400자를 넘는다.
        String twoMaterials = valid.situation().replace("■ 자료 3. 운영팀 메일\n", "");
        PracticeProblemDraft draft = new PracticeProblemDraft(valid.title(), twoMaterials, valid.requirement(), valid.clues(),
                valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria());

        assertThat(validator.validate(draft)).containsExactly("materials를 3개 이상 씁니다.");
    }

    @Test
    @DisplayName("FIND가 1~2개, JUDGE가 2~4개가 아니면 걸린다")
    void validate_itemTypeCounts() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        PracticeCriteriaDraft judge = valid.criteria().get(1);
        // 전체는 3개라 개수 제한(3~6개)은 지키지만 JUDGE가 1개뿐이다.
        PracticeProblemDraft twoFindOneJudge = withCriteria(List.of(
                new PracticeCriteriaDraft("FIND", "규칙과 다른 정산금을 찾았는가", "72,000", List.of(), 30),
                new PracticeCriteriaDraft("FIND", "규칙대로 계산된 정산금을 찾았는가", "108,000", List.of(), 30),
                new PracticeCriteriaDraft("JUDGE", judge.item(), "", judge.conditions(), 40)));
        PracticeProblemDraft threeFind = withCriteria(List.of(
                new PracticeCriteriaDraft("FIND", "규칙과 다른 정산금을 찾았는가", "72,000", List.of(), 20),
                new PracticeCriteriaDraft("FIND", "규칙대로 계산된 정산금을 찾았는가", "108,000", List.of(), 20),
                new PracticeCriteriaDraft("FIND", "할인 뒤 결제액을 찾았는가", "140,000", List.of(), 20),
                new PracticeCriteriaDraft("JUDGE", judge.item(), "", judge.conditions(), 20),
                new PracticeCriteriaDraft("JUDGE", "수정 계획을 세웠는가", "", judge.conditions(), 20)));

        assertThat(validator.validate(twoFindOneJudge))
                .containsExactly("FIND 항목은 1~2개, JUDGE 항목은 2~4개여야 합니다. 지금은 FIND 2개, JUDGE 1개입니다.");
        assertThat(validator.validate(threeFind))
                .containsExactly("FIND 항목은 1~2개, JUDGE 항목은 2~4개여야 합니다. 지금은 FIND 3개, JUDGE 2개입니다.");
    }

    @Test
    @DisplayName("자료 5개, 단서 4개, 계산식 6줄을 넘으면 걸린다")
    void validate_countUpperBounds() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        String sixMaterials = valid.situation()
                + "■ 자료 4. 배포 기록\n할인 쿠폰 기능은 이번 달 초에 배포했습니다.\n"
                + "■ 자료 5. 문의 기록\n강사 세 분이 정산금이 적다고 문의했습니다.\n"
                + "■ 자료 6. 회의 메모\n금요일까지 원인과 보정 계획을 안내하기로 했습니다.\n";
        List<PracticeClueDraft> fiveClues = List.of(
                new PracticeClueDraft("강사정산금: 72,000", "ID 103의 정산금이 규칙과 다르다."),
                new PracticeClueDraft("강사정산금: 108,000", "ID 101의 정산금은 규칙과 같다."),
                new PracticeClueDraft("실결제액: 140,000", "ID 103의 할인 뒤 금액이다."),
                new PracticeClueDraft("실결제액: 180,000", "ID 101의 할인 뒤 금액이다."),
                new PracticeClueDraft("실결제액의 60%", "정산 비율이다."));
        List<String> sevenFormulas = java.util.Collections.nCopies(7, "200,000 - 20,000 = 180,000");

        assertThat(validator.validate(new PracticeProblemDraft(valid.title(), sixMaterials, valid.requirement(),
                valid.clues(), valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria())))
                .containsExactly("materials는 5개까지 씁니다.");
        assertThat(validator.validate(new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(),
                fiveClues, valid.formulas(), valid.estimatedMinutes(), valid.passScore(), valid.criteria())))
                .containsExactly("clues는 4개까지 씁니다.");
        assertThat(validator.validate(new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(),
                valid.clues(), sevenFormulas, valid.estimatedMinutes(), valid.passScore(), valid.criteria())))
                .containsExactly("formulas는 6줄까지 씁니다.");
    }

    @Test
    @DisplayName("빈 값과 범위를 벗어난 값은 걸린다")
    void validate_blankAndRange() {
        PracticeProblemDraft draft = new PracticeProblemDraft(" ", " ", null, List.of(), List.of(), 0, 0, List.of());

        assertThat(validator.validate(draft))
                .anyMatch(problem -> problem.contains("title"))
                .anyMatch(problem -> problem.contains("문제 자료"))
                .anyMatch(problem -> problem.contains("requirement"))
                .anyMatch(problem -> problem.contains("clues"))
                .anyMatch(problem -> problem.contains("formulas"))
                .anyMatch(problem -> problem.contains("estimated_minutes"))
                .anyMatch(problem -> problem.contains("pass_score"))
                .anyMatch(problem -> problem.contains("criteria"));
    }

    private PracticeProblemDraft withPassScore(int passScore) {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        return new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(), valid.clues(),
                valid.formulas(), valid.estimatedMinutes(), passScore, valid.criteria());
    }

    private PracticeProblemDraft withCriteria(List<PracticeCriteriaDraft> criteria) {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        return new PracticeProblemDraft(valid.title(), valid.situation(), valid.requirement(), valid.clues(),
                valid.formulas(), valid.estimatedMinutes(), valid.passScore(), criteria);
    }

    @Test
    @DisplayName("저장할 수 없는 NUL 문자가 어느 글에 있어도 걸린다")
    void validate_nul() {
        PracticeProblemDraft valid = PracticeProblemDraftFixture.valid();
        String nul = String.valueOf((char) 0);
        List<PracticeClueDraft> clues = List.of(
                new PracticeClueDraft(valid.clues().get(0).quote(), "정산금이 규칙과 다르다." + nul));
        List<PracticeClueDraft> quotes = List.of(
                new PracticeClueDraft(valid.clues().get(0).quote() + nul, valid.clues().get(0).meaning()));
        List<PracticeCriteriaDraft> criteria = new ArrayList<>(valid.criteria());
        criteria.set(1, new PracticeCriteriaDraft("JUDGE", "원인을 설명했는가", "",
                List.of("자료의 수치를 하나 이상 인용한다" + nul, "원인 가설을 하나 이상 제시한다"), 40));

        List<PracticeProblemDraft> drafts = List.of(
                nulDraft(valid, valid.title() + nul, valid.situation(), valid.requirement(), valid.clues(), valid.criteria()),
                nulDraft(valid, valid.title(), valid.situation() + nul, valid.requirement(), valid.clues(), valid.criteria()),
                nulDraft(valid, valid.title(), valid.situation(), valid.requirement() + nul, valid.clues(), valid.criteria()),
                nulDraft(valid, valid.title(), valid.situation(), valid.requirement(), clues, valid.criteria()),
                nulDraft(valid, valid.title(), valid.situation(), valid.requirement(), quotes, valid.criteria()),
                nulDraft(valid, valid.title(), valid.situation(), valid.requirement(), valid.clues(), criteria));

        assertThat(drafts).allSatisfy(draft -> assertThat(new PracticeProblemDraftValidator().validate(draft))
                .singleElement().asString().contains("저장할 수 없는 문자"));
        // 계산식의 NUL은 읽을 수 없는 식으로 이미 걸린다.
        assertThat(new PracticeProblemDraftValidator().validate(
                PracticeProblemDraftFixture.withFormulas(List.of("200,000 - 20,000 = 180,000" + nul)))).isNotEmpty();
    }

    private static PracticeProblemDraft nulDraft(PracticeProblemDraft valid, String title, String situation,
                                                 String requirement, List<PracticeClueDraft> clues,
                                                 List<PracticeCriteriaDraft> criteria) {
        return new PracticeProblemDraft(title, situation, requirement, clues, valid.formulas(),
                valid.estimatedMinutes(), valid.passScore(), criteria);
    }
}
