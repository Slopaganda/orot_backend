package com.slop.orot.domain.practice.service;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeClueDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeCriteriaDraft;
import com.slop.orot.domain.practice.entity.CriteriaType;
import com.slop.orot.domain.practice.entity.Difficulty;
import com.slop.orot.domain.practice.entity.PracticeCriteria;
import com.slop.orot.domain.practice.entity.PracticeProblem;
import com.slop.orot.domain.practice.repository.PracticeCriteriaRepository;
import com.slop.orot.domain.practice.repository.PracticeProblemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 검증과 검수를 마친 문제 초안을 문제와 평가 기준으로 한 번에 저장한다.
 * LLM 호출은 오래 걸려서 트랜잭션 밖에서 하고, 저장만 여기서 트랜잭션으로 묶는다.
 * */
@Component
@RequiredArgsConstructor
public class PracticeProblemWriter {

    private final PracticeProblemRepository practiceProblemRepository;
    private final PracticeCriteriaRepository practiceCriteriaRepository;

    /**
     * 문제와 평가 기준을 저장한다. 검수 사유가 있으면 확인 필요(NEEDS_CHECK)로, 없으면 공개(PUBLISHED)로 저장된다.
     *
     * @param field 분야
     * @param difficulty 난이도
     * @param draft 형식 검증을 통과한 문제 초안
     * @param checkReasons 검수에 걸린 이유. 없으면 빈 목록
     * @return 저장된 문제
     * */
    @Transactional
    public PracticeProblem save(Field field, Difficulty difficulty, PracticeProblemDraft draft, List<String> checkReasons) {
        PracticeProblem practiceProblem = practiceProblemRepository.save(PracticeProblem.builder()
                .field(field)
                .difficulty(difficulty)
                .title(draft.title().strip())
                .situation(draft.situation().strip())
                .requirement(draft.requirement().strip())
                .intent(intentOf(draft.clues()))
                .formula(draft.formulas().stream().map(String::strip).collect(Collectors.joining("\n")))
                // 예상 시간은 난이도로 정한다. LLM이 쓴 estimated_minutes는 지시문의 값을 옮겨 적은 것이라 틀릴 수 있다.
                .estimatedMinutes(difficulty.getEstimatedMinutes())
                .passScore(draft.passScore())
                .checkReason(checkReasons.isEmpty() ? null : String.join("\n", checkReasons))
                .build());

        practiceCriteriaRepository.saveAll(draft.criteria().stream()
                .map(criterion -> toCriteria(practiceProblem, criterion))
                .toList());

        return practiceProblem;
    }

    // 단서마다 "- 의미 (자료: "인용")" 한 줄로 적는다. 채점 LLM과 관리자가 읽는다.
    private String intentOf(List<PracticeClueDraft> clues) {
        return clues.stream()
                .map(clue -> "- " + clue.meaning().strip() + " (자료: \"" + clue.quote().strip() + "\")")
                .collect(Collectors.joining("\n"));
    }

    private PracticeCriteria toCriteria(PracticeProblem practiceProblem, PracticeCriteriaDraft criterion) {
        CriteriaType itemType = CriteriaType.valueOf(criterion.itemType());
        boolean find = itemType == CriteriaType.FIND;

        return PracticeCriteria.builder()
                .practiceProblem(practiceProblem)
                .itemType(itemType)
                .item(criterion.item().strip())
                .expectedValue(find ? criterion.expectedValue().strip() : null)
                .conditions(find ? null : criterion.conditions().stream().map(String::strip).toList())
                .maxScore(criterion.maxScore())
                .build();
    }
}
