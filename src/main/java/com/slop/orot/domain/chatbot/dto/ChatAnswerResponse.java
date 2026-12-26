package com.slop.orot.domain.chatbot.dto;

import com.slop.orot.domain.chatbot.support.ChatbotDocument;
import com.slop.orot.domain.chatbot.support.ChatbotDocumentType;

import java.util.List;

/**
 * 챗봇의 답변
 *
 * @param sessionId 대화방 ID
 * @param messageId 답변 메시지 ID
 * @param content   답변. 굵은 글씨와 목록만 마크다운으로 쓴다
 * @param sources   답변의 근거. 없으면 빈 목록
 */
public record ChatAnswerResponse(Long sessionId, Long messageId, String content, List<Source> sources) {

    /**
     * 답변의 근거가 된 글
     *
     * @param type      글 종류
     * @param title     안내 글 제목, 분야 이름 또는 문제 제목
     * @param problemId 실무 문제 ID. PROBLEM이 아니면 null
     */
    public record Source(ChatbotDocumentType type, String title, Long problemId) {

        public static Source from(ChatbotDocument document) {
            return new Source(document.type(), document.title(), document.problemId());
        }
    }
}
