package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.support.ChatbotDocument;
import com.slop.orot.domain.chatbot.support.ChatbotDocumentType;
import com.slop.orot.domain.chatbot.support.ConsultScript;
import com.slop.orot.domain.chatbot.support.ChatbotGuideReader;
import com.slop.orot.domain.chatbot.entity.ChatPurpose;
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
    private final ChatbotGuideReader guideReader;

    /**
     * @param introducedCount 이 대화에서 이미 소개한 문제 수. 그만큼 더 찾아야 '다른 것도'에 새 문제를 소개할 수 있다
     */
    public List<ChatbotDocument> search(String query, ChatPurpose purpose, int introducedCount) {
        if (purpose == ChatPurpose.GUIDE || purpose == ChatPurpose.FIELD) {
            var type = purpose == ChatPurpose.GUIDE ? ChatbotDocumentType.GUIDE : ChatbotDocumentType.FIELD;
            return guideReader.readAll().stream().filter(document -> document.type() == type).toList();
        }
        if (purpose == ChatPurpose.PROBLEM) {
            return searchProblems(query, introducedCount);
        }
        return List.of();
    }

    private List<ChatbotDocument> searchProblems(String query, int introducedCount) {
        var field = ConsultScript.selectedField(query);
        if (field.isPresent()) return problemReader.readOpenByField(field.get(), introducedCount);
        var found = documentStore.searchProblems(query, MAX_RESULTS + introducedCount).stream().map(ChatbotDocument::fromStored)
                .filter(document -> document.type() == ChatbotDocumentType.PROBLEM).toList();
        return refreshProblems(found);
    }

    private List<ChatbotDocument> refreshProblems(List<ChatbotDocument> found) {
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
