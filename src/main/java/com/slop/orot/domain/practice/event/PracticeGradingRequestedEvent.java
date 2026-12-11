package com.slop.orot.domain.practice.event;

// 연습 문제 풀이의 채점을 요청한다. 풀이를 제출했을 때와 실패한 풀이를 다시 채점할 때 보낸다
public record PracticeGradingRequestedEvent(Long practiceSubmissionId) { }
