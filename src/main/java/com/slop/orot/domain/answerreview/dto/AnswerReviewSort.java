package com.slop.orot.domain.answerreview.dto;

import java.util.Locale;

/**
 * [MATCH-001] 답안 검토 목록의 정렬. 요청에서는 new, old, pass, left로 받는다.
 * 값이 같으면 최근 마감순, 그다음 문제 ID 역순으로 한 번 더 정렬한다.
 * 통과 답안 수로 정렬할 때는 아직 통과 답안을 볼 수 없는 AI 평가 중 문제를 맨 아래로 보낸다.
 * */
public enum AnswerReviewSort {
    NEW, OLD, PASS, LEFT;

    /**
     * @param value 요청의 정렬 값 (new, old, pass, left). 없으면 NEW
     * @return 정렬
     * */
    public static AnswerReviewSort from(String value) {
        return value == null ? NEW : valueOf(value.toUpperCase(Locale.ROOT));
    }
}
