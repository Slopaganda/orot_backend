package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.support.ChatbotDocument;
import com.slop.orot.domain.chatbot.support.ChatbotDocumentType;
import com.slop.orot.domain.chatbot.support.ConsultScript;
import com.slop.orot.infra.ai_external.ChatbotDocumentStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 질문과 가까운 글을 찾는다.
 */
@Service
@RequiredArgsConstructor
public class ChatbotDocumentSearchService {

    private static final int MAX_RESULTS = 8;

    private final ChatbotDocumentStore documentStore;
    private final ChatbotProblemReader problemReader;

    /**
     * 질문과 뜻이 가까운 글을 가까운 순서로 찾는다.
     * 문제는 검색 테이블의 글을 그대로 쓰지 않고 tbl_problem에서 다시 읽는다.
     * 그사이 마감·취소·숨김된 문제는 빠지고, 비공개 문제의 상황과 요구사항은 나올 수 없다.
     *
     * @param query 질문
     * @return 찾은 글. 없으면 빈 목록
     */
    // OpenAI의 답을 기다리는 동안 DB 트랜잭션을 잡지 않도록 @Transactional을 붙이지 않는다
    public List<ChatbotDocument> search(String query) {
        var selectedField = ConsultScript.selectedField(query);
        if (selectedField.isPresent()) {
            return problemReader.readOpenByField(selectedField.get());
        }
        List<ChatbotDocument> found = documentStore.search(query, MAX_RESULTS).stream()
                .map(ChatbotDocument::fromStored)
                .toList();

        List<Long> problemIds = found.stream()
                .map(ChatbotDocument::problemId)
                .filter(Objects::nonNull)
                .toList();
        Map<Long, ChatbotDocument> openProblems = problemReader.readOpen(problemIds).stream()
                .collect(Collectors.toMap(ChatbotDocument::problemId, Function.identity()));

        return found.stream()
                .map(document -> document.type() == ChatbotDocumentType.PROBLEM
                        ? openProblems.get(document.problemId())
                        : document)
                .filter(Objects::nonNull)
                .toList();
    }
}
