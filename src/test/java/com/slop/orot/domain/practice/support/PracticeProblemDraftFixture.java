package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeClueDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeCriteriaDraft;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 테스트에서 쓰는, 형식 검증과 검수를 모두 통과하는 문제 초안
 * */
public final class PracticeProblemDraftFixture {

    public static final String SITUATION = """
            ■ 상황
            직원 40명 규모의 학원 관리 프로그램 회사입니다. 학원 320곳이 쓰고 있고, 강사 정산은 매달 한 번 자동으로 계산합니다.
            이번 달 정산 뒤 강사 정산금이 맞지 않는다는 문의가 들어왔습니다.
            ■ 자료 1. 정산 로그
            ID: 101 | 상품가: 200,000 | 할인액: 20,000 | 실결제액: 180,000 | 강사정산금: 108,000
            ID: 103 | 상품가: 150,000 | 할인액: 10,000 | 실결제액: 140,000 | 강사정산금: 72,000
            ■ 자료 2. 정산 규칙
            강사정산금은 실결제액의 60%입니다.
            할인은 학원이 부담하므로 강사정산금은 할인 뒤 금액을 기준으로 계산합니다.
            ■ 자료 3. 운영팀 메일
            보낸 사람: 운영팀
            제목: 11월 강사 정산 문의 정리
            지난주부터 강사 세 분이 정산금이 예상보다 적다고 문의했습니다.
            정산 배치는 매일 새벽 2시에 돌고, 이번 달 초에 할인 쿠폰 기능이 새로 배포되었습니다.
            강사분들께는 이번 주 금요일까지 원인과 보정 계획을 안내해야 합니다.
            """;

    private PracticeProblemDraftFixture() {
    }

    public static PracticeProblemDraft valid() {
        return withFormulas(List.of(
                "200,000 - 20,000 = 180,000",
                "180,000 * 60% = 108,000",
                "140,000 * 60% != 72,000"));
    }

    public static PracticeProblemDraft withFormulas(List<String> formulas) {
        return new PracticeProblemDraft(
                "강사 정산금 불일치 원인 분석",
                SITUATION,
                "불일치 원인과 수정 계획을 A4 1쪽으로 제출하세요.",
                List.of(new PracticeClueDraft("강사정산금: 72,000", "ID 103의 정산금이 규칙과 다르다.")),
                formulas,
                60,
                60,
                List.of(
                        new PracticeCriteriaDraft("FIND", "규칙과 다른 정산금을 찾았는가", "72,000", List.of(), 30),
                        new PracticeCriteriaDraft("JUDGE", "원인을 설명했는가", "",
                                List.of("자료의 수치를 하나 이상 인용한다", "원인 가설을 하나 이상 제시한다"), 40),
                        new PracticeCriteriaDraft("JUDGE", "수정 계획을 세웠는가", "",
                                List.of("수정 순서를 적는다", "수정 뒤 검증 방법을 적는다"), 30)));
    }

    /**
     * 초안을 LLM 답변 모양(find_items, judge_items로 나뉜 JSON 객체)으로 바꾼다.
     * */
    public static Map<String, Object> answerOf(PracticeProblemDraft draft) {
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("plan", "계획");
        answer.put("title", draft.title());
        // "■ 상황"과 "■ 자료 N. 제목" 머리글을 기준으로 배경과 자료로 나눈다.
        String[] sections = draft.situation().split("■ ");
        List<Map<String, Object>> materials = new java.util.ArrayList<>();
        String background = "";
        for (String section : sections) {
            if (section.startsWith("상황")) {
                background = section.substring("상황".length()).strip();
            } else if (section.startsWith("자료")) {
                String header = section.lines().findFirst().orElse("");
                materials.add(Map.of("title", header.replaceFirst("^자료 \\d+\\.\\s*", ""),
                        "content", section.substring(header.length()).strip()));
            }
        }
        answer.put("background", background);
        answer.put("materials", materials);
        answer.put("requirement", draft.requirement());
        answer.put("clues", draft.clues().stream()
                .map(clue -> Map.of("quote", clue.quote(), "meaning", clue.meaning())).toList());
        answer.put("formulas", draft.formulas());
        answer.put("estimated_minutes", draft.estimatedMinutes());
        answer.put("pass_score", draft.passScore());
        answer.put("find_items", draft.criteria().stream()
                .filter(criterion -> "FIND".equals(criterion.itemType()))
                .map(criterion -> Map.of("item", criterion.item(), "expected_value", criterion.expectedValue(),
                        "weight", 3))
                .toList());
        answer.put("judge_items", draft.criteria().stream()
                .filter(criterion -> "JUDGE".equals(criterion.itemType()))
                .map(criterion -> Map.of("item", criterion.item(), "conditions", criterion.conditions(),
                        "weight", 3))
                .toList());
        return answer;
    }
}
