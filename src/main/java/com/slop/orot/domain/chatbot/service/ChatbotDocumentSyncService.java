package com.slop.orot.domain.chatbot.service;

import com.slop.orot.domain.chatbot.support.ChatbotDocument;
import com.slop.orot.domain.chatbot.support.ChatbotGuideReader;
import com.slop.orot.infra.ai_external.ChatbotDocumentStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 검색 테이블을 원본(안내 글, 모집 중인 문제)과 맞춘다.
 * 문제를 게시하는 코드와 따로 돌아서, OpenAI에 오류가 나도 문제 게시는 실패하지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatbotDocumentSyncService {

    private final ChatbotGuideReader guideReader;
    private final ChatbotProblemReader problemReader;
    private final ChatbotDocumentStore documentStore;

    /**
     * 원본에 없는 글(마감·취소·숨김 문제 등)은 지우고, 새 글과 바뀐 글만 저장한다.
     * 바뀐 것이 없으면 OpenAI를 부르지 않는다.
     */
    // OpenAI의 답을 기다리는 동안 DB 트랜잭션을 잡지 않도록 @Transactional을 붙이지 않는다
    public void sync() {
        List<ChatbotDocument> documents =
                Stream.concat(guideReader.readAll().stream(), problemReader.readAllOpen().stream()).toList();
        Map<UUID, String> storedHashes = documentStore.findHashes();

        // 저장이 실패해도 마감된 문제는 빠지도록 먼저 지운다
        Set<UUID> removedIds = new HashSet<>(storedHashes.keySet());
        removedIds.removeAll(documents.stream().map(ChatbotDocument::id).collect(Collectors.toSet()));
        if (!removedIds.isEmpty()) {
            documentStore.delete(removedIds);
        }

        List<ChatbotDocument> changed = documents.stream()
                .filter(document -> !document.hash().equals(storedHashes.get(document.id())))
                .toList();
        if (!changed.isEmpty()) {
            documentStore.save(changed.stream().map(ChatbotDocument::toStored).toList());
        }

        if (!removedIds.isEmpty() || !changed.isEmpty()) {
            log.info("챗봇 검색 글을 맞췄습니다. 저장 {}건, 삭제 {}건", changed.size(), removedIds.size());
        }
    }
}
