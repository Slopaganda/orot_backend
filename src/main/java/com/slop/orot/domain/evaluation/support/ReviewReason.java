package com.slop.orot.domain.evaluation.support;

// [EVAL-002] 1차 검토 결과. 명백히 터무니없는 답안(의미 없음·전혀 무관·욕설 위주)만 OK가 아니고, 이때만 평가하지 않는다.
public enum ReviewReason {
    MEANINGLESS, UNRELATED, ABUSIVE, OK
}
