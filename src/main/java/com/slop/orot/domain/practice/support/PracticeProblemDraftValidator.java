package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.dto.PracticeProblemDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeClueDraft;
import com.slop.orot.domain.practice.dto.PracticeProblemDraft.PracticeCriteriaDraft;
import com.slop.orot.domain.practice.entity.CriteriaType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LLM이 만든 문제 초안이 저장할 수 있는 모양인지 확인한다. (PRAC-001)
 * 여기서 걸린 초안은 저장하지 않고 다시 만든다. 걸린 이유는 다음 요청에 함께 보낸다.
 * 숫자가 맞는지 같은 내용 검수는 PracticeProblemReviewer가 한다.
 * */
@Component
public class PracticeProblemDraftValidator {

    static final int MAX_TITLE_LENGTH = 200;
    static final int MAX_EXPECTED_VALUE_LENGTH = 200;
    static final int TOTAL_SCORE = 100;
    static final int MIN_CRITERIA = 3;
    static final int MAX_CRITERIA = 6;
    static final int MIN_CONDITIONS = 2;
    static final int MAX_CONDITIONS = 5;
    // 지시문 20번의 통과 기준 범위. 99점 같은 값이 그대로 저장되면 95점짜리 답안도 불합격이 된다.
    static final int MIN_PASS_SCORE = 60;
    static final int MAX_PASS_SCORE = 70;

    // qwen4가 "...(판단 항목)"처럼 자리만 채운 답을 낸 적이 있다(12월 11일 시험). 이런 값은 그대로 공개되면 안 된다.
    private static final Pattern PLACEHOLDER = Pattern.compile("\\.\\.\\.|…");
    // 단서 인용은 글자나 숫자가 이 수만큼은 있어야 한다. "..."만 옮겨 오면 어느 자료든 들어 있어서 검수를 통과한다.
    private static final int MIN_QUOTE_LETTERS = 2;
    // qwen4가 생각하던 글을 situation에 그대로 쏟아 낸 문제가 검사를 통과해 게시된 적이 있다(12월 11일 1회차).
    // 그런 글에는 답변 칸 이름이 나온다. 문제 글에는 나올 일이 없는 이름이다.
    private static final List<String> ANSWER_FIELD_NAMES = List.of(
            "find_items", "judge_items", "expected_value", "situation", "background", "materials", "requirement",
            "formulas", "clues", "pass_score");
    // 지시문 7번대로 "■ 상황", "■ 자료 1. ..."처럼 머리글로 나눴는지 본다. 생각하던 글에는 머리글이 없다.
    private static final String SECTION_MARK = "■";
    private static final String CANDIDATE = "지원자";
    private static final String FICTIONAL = "가상";
    private static final char NUL = 0;
    private static final String ESCAPED_NEWLINE = "\\n";
    private static final Pattern HANGUL = Pattern.compile("[가-힣]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");
    private static final int MIN_BACKGROUND_LENGTH = 80;
    // 한국어 낱말 바로 뒤에 영어 소문자가 붙은 글("지목되는iest"). 생각하던 영어가 새어 나온 흔적이다.
    // 9회차 시험에서 "Let's create: 회사 규모"처럼 영어로 생각하던 글이 상황 설명에 들어갔다.
    private static final Pattern ENGLISH_PHRASE = Pattern.compile("\\b[A-Za-z']+[,.:]? [A-Za-z']+[,.:]? [A-Za-z']+\\b");
    // "제품: 문서 요약 API. 문제: 지연"처럼 문장 대신 메모로 쓴 상황 설명
    private static final Pattern MEMO_LABEL = Pattern.compile("(?:^|[\\s.])(?:문제|제품|규모|회사)\\s?:");
    private static final Pattern BROKEN_WORD = Pattern.compile("[가-힣][a-z]{2,}");
    // 서버가 붙이는 머리글은 "■ 상황" 1개와 자료마다 "■ 자료 N." 1개다. 자료는 3~5개여야 한다(지시문 3번).
    // 스키마도 자료 수를 정하지만 스키마를 지키지 않는 LLM 서버도 있어 여기서 한 번 더 센다.
    private static final int MIN_SECTIONS = 1 + PracticeGenerationResponseFormat.MIN_MATERIALS;
    private static final int MAX_SECTIONS = 1 + PracticeGenerationResponseFormat.MAX_MATERIALS;
    // 상황과 자료 3~5개를 담으려면 이 정도는 필요하다. 너무 길면 지원자가 시간 안에 읽지 못한다.
    private static final int MIN_SITUATION_LENGTH = 400;
    private static final int MAX_SITUATION_LENGTH = 4000;
    private static final int MAX_FOREIGN_EXAMPLES = 3;
    private static final int FOREIGN_CONTEXT = 6;
    private static final Pattern FOREIGN_SCRIPT =
            Pattern.compile("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}\\u00C0-\\u00D6\\u00D8-\\u00F6\\u00F8-\\u024F\\u1E00-\\u1EFF]");

    /**
     * 초안의 형식을 확인한다.
     *
     * @param draft LLM이 만든 문제 초안
     * @return 걸린 이유 목록. 비어 있으면 통과
     * */
    public List<String> validate(PracticeProblemDraft draft) {
        List<String> problems = new ArrayList<>();

        validateProblem(draft, problems);
        validateClues(draft.clues(), problems);
        validateFormulas(draft.formulas(), problems);
        validateCriteria(draft.criteria(), draft.situation(), problems);
        validateScript(draft, problems);
        validatePlaceholders(draft, problems);
        validateLeakedPlanning(draft, problems);
        validateHiddenClues(draft, problems);
        validateCounts(draft, problems);
        validateStorable(draft, problems);

        return problems;
    }

    private void validateProblem(PracticeProblemDraft draft, List<String> problems) {
        if (!isBlank(draft.title()) && draft.title().contains(FICTIONAL)) {
            // 7회차 시험에서 "가상 회사: 테이크아웃 주문 앱"처럼 생각하던 메모가 제목으로 나왔다.
            problems.add("title에는 문제 내용만 씁니다. \"" + FICTIONAL + "\" 같은 메모를 쓰지 않습니다.");
        }
        if (Objects.toString(draft.situation(), "").contains(ESCAPED_NEWLINE)) {
            // 7회차 시험에서 자료 안 줄바꿈이 "\n" 글자 그대로 들어가 표와 코드가 한 줄로 뭉개졌다.
            problems.add("자료에 \"\\n\" 글자를 쓰지 않습니다. 줄을 바꿀 때는 실제로 줄을 바꿉니다.");
        }
        if (!isBlank(draft.title()) && !HANGUL.matcher(draft.title()).find()) {
            // 4회차 시험에서 "order-api-502-spike-triage" 같은 영문 이름이 제목으로 나왔다.
            problems.add("title은 한국어 문장으로 씁니다: \"" + draft.title().strip() + "\"");
        }
        if (isBlank(draft.title())) {
            problems.add("title이 비어 있습니다.");
        } else if (draft.title().strip().length() > MAX_TITLE_LENGTH) {
            problems.add("title이 " + MAX_TITLE_LENGTH + "자를 넘습니다.");
        }

        if (isBlank(draft.situation())) {
            problems.add("문제 자료(background, materials)가 비어 있습니다.");
        } else if (draft.situation().strip().length() < MIN_SITUATION_LENGTH
                || draft.situation().strip().length() > MAX_SITUATION_LENGTH) {
            problems.add("문제 자료(background와 materials를 합친 글)는 " + MIN_SITUATION_LENGTH + "~" + MAX_SITUATION_LENGTH
                    + "자로 씁니다. 지금은 "
                    + draft.situation().strip().length() + "자입니다.");
        }

        if (isBlank(draft.requirement())) {
            problems.add("requirement가 비어 있습니다.");
        }

        if (draft.estimatedMinutes() == null || draft.estimatedMinutes() <= 0) {
            problems.add("estimated_minutes는 0보다 커야 합니다.");
        }

        if (draft.passScore() == null || draft.passScore() < MIN_PASS_SCORE || draft.passScore() > MAX_PASS_SCORE) {
            problems.add("pass_score는 " + MIN_PASS_SCORE + "에서 " + MAX_PASS_SCORE + " 사이여야 합니다.");
        }
    }

    // 인용이 자료에 있는지는 PracticeProblemReviewer가 본다. 여기서 막으면 마지막 시도에서 인용만 틀린 초안이 확인 필요로 저장되지 않고 버려진다.
    private void validateClues(List<PracticeClueDraft> clues, List<String> problems) {
        if (clues == null || clues.isEmpty()) {
            problems.add("clues가 비어 있습니다. 자료에 넣어 둔 단서를 1개 이상 씁니다.");
            return;
        }

        for (PracticeClueDraft clue : clues) {
            if (clue == null || isBlank(clue.quote()) || isBlank(clue.meaning())) {
                problems.add("clues의 quote와 meaning은 비울 수 없습니다.");
                return;
            }
        }
    }

    private void validateFormulas(List<String> formulas, List<String> problems) {
        if (formulas == null || formulas.isEmpty()) {
            problems.add("formulas가 비어 있습니다. 자료 속 숫자 관계를 1줄 이상 씁니다.");
            return;
        }

        for (String formula : formulas) {
            try {
                PracticeFormula.parse(formula);
            } catch (IllegalArgumentException e) {
                problems.add(e.getMessage());
            }
        }
    }

    private void validateCriteria(List<PracticeCriteriaDraft> criteria, String situation, List<String> problems) {
        if (criteria == null || criteria.size() < MIN_CRITERIA || criteria.size() > MAX_CRITERIA) {
            problems.add("criteria는 " + MIN_CRITERIA + "~" + MAX_CRITERIA + "개여야 합니다.");
            if (criteria == null || criteria.isEmpty()) {
                return;
            }
        }

        int totalScore = 0;
        int findCount = 0;
        int judgeCount = 0;

        for (int i = 0; i < criteria.size(); i++) {
            PracticeCriteriaDraft criterion = criteria.get(i);
            String name = "criteria " + (i + 1) + "번";

            if (criterion == null) {
                problems.add(name + "이 비어 있습니다.");
                continue;
            }

            if (isBlank(criterion.item())) {
                problems.add(name + "의 item이 비어 있습니다.");
            }

            if (criterion.maxScore() == null || criterion.maxScore() < 1 || criterion.maxScore() > TOTAL_SCORE) {
                problems.add(name + "의 max_score는 1에서 100 사이여야 합니다.");
            } else {
                totalScore += criterion.maxScore();
            }

            if (CriteriaType.FIND.name().equals(criterion.itemType())) {
                findCount++;
                validateFind(criterion, situation, name, problems);
            } else if (CriteriaType.JUDGE.name().equals(criterion.itemType())) {
                judgeCount++;
                validateJudge(criterion, name, problems);
            } else {
                problems.add(name + "의 item_type은 FIND나 JUDGE여야 합니다.");
            }
        }

        if (totalScore != TOTAL_SCORE) {
            problems.add("max_score 합계가 " + totalScore + "점입니다. 정확히 100점이어야 합니다.");
        }

        // 전체 개수만 보면 FIND 2개에 JUDGE 1개, FIND 3개 같은 구성이 통과한다. 스키마가 정한 유형별 개수를 여기서도 센다.
        if (findCount < PracticeGenerationResponseFormat.MIN_FIND_ITEMS
                || findCount > PracticeGenerationResponseFormat.MAX_FIND_ITEMS
                || judgeCount < PracticeGenerationResponseFormat.MIN_JUDGE_ITEMS
                || judgeCount > PracticeGenerationResponseFormat.MAX_JUDGE_ITEMS) {
            problems.add("FIND 항목은 " + PracticeGenerationResponseFormat.MIN_FIND_ITEMS + "~"
                    + PracticeGenerationResponseFormat.MAX_FIND_ITEMS + "개, JUDGE 항목은 "
                    + PracticeGenerationResponseFormat.MIN_JUDGE_ITEMS + "~"
                    + PracticeGenerationResponseFormat.MAX_JUDGE_ITEMS + "개여야 합니다. 지금은 FIND "
                    + findCount + "개, JUDGE " + judgeCount + "개입니다.");
        }
    }

    private void validateFind(PracticeCriteriaDraft criterion, String situation, String name, List<String> problems) {
        String expectedValue = criterion.expectedValue();

        if (isBlank(expectedValue)) {
            problems.add(name + "(FIND)의 expected_value가 비어 있습니다.");
        } else if (expectedValue.strip().length() > MAX_EXPECTED_VALUE_LENGTH) {
            problems.add(name + "(FIND)의 expected_value가 " + MAX_EXPECTED_VALUE_LENGTH + "자를 넘습니다.");
        } else if (!PracticeGenerationResponseFormat.isSingleValue(expectedValue.strip())) {
            // 값 하나가 아니면 답안과 글자 그대로 대조하는 채점에서 맞는 답도 놓친다. (6회차 시험의 "사파리 38.2%", "30초")
            problems.add(name + "(FIND)의 expected_value \"" + expectedValue.strip()
                    + "\"에는 자료 속 숫자, 시각, 날짜, 버전 하나만 씁니다. 단위나 설명을 붙이지 않습니다.");
        } else {
            // 핵심 값이 자료에 없으면 지원자가 찾을 수 없다. 서버가 붙인 자료 번호는 자료 내용이 아니므로 빼고 찾는다.
            String content = PracticeGenerationResponseFormat.withoutMaterialNumbers(situation);
            // 채점보다 엄격하게 본다. "14:02:05"만 적힌 자료에서 "14:02"를 찾았다고 하지 않는다.
            if (!PracticeTextMatcher.containsWholeValue(expectedValue.strip(), content)) {
                problems.add(name + "(FIND)의 expected_value \"" + expectedValue.strip()
                        + "\"가 문제 자료에 글자 그대로 적혀 있지 않습니다.");
            }
            // item은 참여자에게 공개되므로 정답 값이 들어 있으면 안 된다.
            if (PracticeTextMatcher.containsValue(expectedValue.strip(), criterion.item())) {
                problems.add(name + "(FIND)의 item에 정답 값 \"" + expectedValue.strip()
                        + "\"가 그대로 들어 있습니다. item에서 이 값을 빼고 무엇을 찾는지만 씁니다.");
            }
        }

        if (criterion.conditions() != null && !criterion.conditions().isEmpty()) {
            problems.add(name + "(FIND)의 conditions는 빈 배열이어야 합니다.");
        }
    }

    private void validateJudge(PracticeCriteriaDraft criterion, String name, List<String> problems) {
        List<String> conditions = criterion.conditions();

        if (conditions == null || conditions.size() < MIN_CONDITIONS || conditions.size() > MAX_CONDITIONS) {
            problems.add(name + "(JUDGE)의 conditions는 " + MIN_CONDITIONS + "~" + MAX_CONDITIONS + "개여야 합니다.");
        } else if (conditions.stream().anyMatch(PracticeProblemDraftValidator::isBlank)) {
            problems.add(name + "(JUDGE)의 conditions에 빈 조건이 있습니다.");
        }

        if (!isBlank(criterion.expectedValue())) {
            problems.add(name + "(JUDGE)의 expected_value는 빈 문자열이어야 합니다.");
        }
    }

    private void validateScript(PracticeProblemDraft draft, List<String> problems) {
        List<String> texts = new ArrayList<>(List.of(
                Objects.toString(draft.title(), ""),
                Objects.toString(draft.situation(), ""),
                Objects.toString(draft.requirement(), "")));

        if (draft.clues() != null) {
            for (PracticeClueDraft clue : draft.clues()) {
                if (clue != null) {
                    texts.add(Objects.toString(clue.meaning(), ""));
                }
            }
        }

        if (draft.criteria() != null) {
            for (PracticeCriteriaDraft criterion : draft.criteria()) {
                if (criterion != null) {
                    texts.add(Objects.toString(criterion.item(), ""));
                    if (criterion.conditions() != null) {
                        criterion.conditions().forEach(condition -> texts.add(Objects.toString(condition, "")));
                    }
                }
            }
        }

        // 어느 글자가 문제인지 알려 주어야 다시 만들 때 고친다. 앞뒤 몇 글자를 함께 보여 준다.
        Set<String> found = new LinkedHashSet<>();
        for (String text : texts) {
            Matcher matcher = FOREIGN_SCRIPT.matcher(text);
            while (matcher.find() && found.size() < MAX_FOREIGN_EXAMPLES) {
                int from = Math.max(0, matcher.start() - FOREIGN_CONTEXT);
                int to = Math.min(text.length(), matcher.end() + FOREIGN_CONTEXT);
                found.add("\"" + text.substring(from, to).replace("\n", " ") + "\"");
            }
        }
        if (!found.isEmpty()) {
            problems.add("한자, 일본어, 베트남어 같은 외국 글자가 들어 있습니다. 한국어로만 씁니다: " + String.join(", ", found));
        }
    }

    // 지원자에게 보이거나 검수에 쓰는 짧은 글에 "..."이 들어 있으면 자리만 채운 답으로 본다.
    // situation은 로그나 코드에 "..."이 실제로 나올 수 있어서 보지 않는다.
    private void validatePlaceholders(PracticeProblemDraft draft, List<String> problems) {
        List<String> texts = new ArrayList<>(List.of(
                Objects.toString(draft.title(), ""),
                Objects.toString(draft.requirement(), "")));

        if (draft.clues() != null) {
            for (PracticeClueDraft clue : draft.clues()) {
                if (clue == null) {
                    continue;
                }
                texts.add(Objects.toString(clue.meaning(), ""));
                String quote = Objects.toString(clue.quote(), "");
                if (quote.codePoints().filter(Character::isLetterOrDigit).count() < MIN_QUOTE_LETTERS) {
                    problems.add("clues의 quote \"" + quote + "\"에는 자료의 글을 그대로 옮깁니다.");
                }
            }
        }

        if (draft.criteria() != null) {
            for (PracticeCriteriaDraft criterion : draft.criteria()) {
                if (criterion == null) {
                    continue;
                }
                texts.add(Objects.toString(criterion.item(), ""));
                if (criterion.conditions() != null) {
                    criterion.conditions().forEach(condition -> texts.add(Objects.toString(condition, "")));
                }
            }
        }

        texts.stream()
                .map(BROKEN_WORD::matcher)
                .filter(Matcher::find)
                .findFirst()
                .ifPresent(matcher -> problems.add("한국어 낱말에 영어가 붙어 있습니다: \""
                        + matcher.group() + "\". 한국어 문장에 영어를 섞지 않습니다."));

        texts.stream()
                .filter(text -> PLACEHOLDER.matcher(text).find())
                .findFirst()
                .ifPresent(text -> problems.add("\"...\"으로 줄여 쓴 값이 있습니다. 모든 값을 완성된 글로 씁니다: \""
                        + abbreviate(text) + "\""));
    }

    private void validateLeakedPlanning(PracticeProblemDraft draft, List<String> problems) {
        List<String> texts = new ArrayList<>(List.of(
                Objects.toString(draft.title(), ""),
                Objects.toString(draft.situation(), ""),
                Objects.toString(draft.requirement(), "")));
        if (draft.criteria() != null) {
            draft.criteria().stream().filter(Objects::nonNull)
                    .forEach(criterion -> texts.add(Objects.toString(criterion.item(), "")));
        }

        ANSWER_FIELD_NAMES.stream()
                .filter(name -> texts.stream().anyMatch(text -> text.contains(name)))
                .findFirst()
                .ifPresent(name -> problems.add("문제 글에 답변 칸 이름 \"" + name
                        + "\"이 들어 있습니다. 생각은 plan에만 쓰고, 문제 칸에는 완성된 문제만 씁니다."));
    }

    // 스키마가 정한 개수 제한을 서버에서도 센다. 스키마를 지키지 않는 LLM 서버가 자료 6개, 단서 10개짜리 답변을 내도 다시 만들게 한다.
    // 평가 항목의 유형별 개수는 validateCriteria가, JUDGE의 조건 수는 validateJudge가 센다.
    private void validateCounts(PracticeProblemDraft draft, List<String> problems) {
        String situation = Objects.toString(draft.situation(), "");
        int sections = situation.split(SECTION_MARK, -1).length - 1;
        if (!isBlank(situation) && sections < MIN_SECTIONS) {
            problems.add("materials를 " + (MIN_SECTIONS - 1) + "개 이상 씁니다.");
        } else if (sections > MAX_SECTIONS) {
            problems.add("materials는 " + (MAX_SECTIONS - 1) + "개까지 씁니다.");
        }

        if (draft.clues() != null && draft.clues().size() > PracticeGenerationResponseFormat.MAX_CLUES) {
            problems.add("clues는 " + PracticeGenerationResponseFormat.MAX_CLUES + "개까지 씁니다.");
        }

        if (draft.formulas() != null && draft.formulas().size() > PracticeGenerationResponseFormat.MAX_FORMULAS) {
            problems.add("formulas는 " + PracticeGenerationResponseFormat.MAX_FORMULAS + "줄까지 씁니다.");
        }
    }

    // PostgreSQL의 글 칸에는 NUL 문자(U+0000)를 넣을 수 없다. 여기서 막지 않으면 저장에서 오류가 나 다시 만들지 못하고 요청이 실패한다.
    // 정답 값과 계산식은 정해진 글자만 받으므로 validateFind와 PracticeFormula가 이미 막는다.
    private void validateStorable(PracticeProblemDraft draft, List<String> problems) {
        List<String> texts = new ArrayList<>();
        texts.add(draft.title());
        texts.add(draft.situation());
        texts.add(draft.requirement());
        if (draft.clues() != null) {
            draft.clues().stream().filter(Objects::nonNull).forEach(clue -> {
                texts.add(clue.quote());
                texts.add(clue.meaning());
            });
        }
        if (draft.criteria() != null) {
            draft.criteria().stream().filter(Objects::nonNull).forEach(criterion -> {
                texts.add(criterion.item());
                if (criterion.conditions() != null) {
                    texts.addAll(criterion.conditions());
                }
            });
        }

        if (texts.stream().anyMatch(text -> text != null && text.indexOf(NUL) >= 0)) {
            problems.add("글에 저장할 수 없는 문자(\\u0000)가 들어 있습니다. 눈에 보이는 글자만 씁니다.");
        }
    }

    /**
     * 자료에 숨긴 함정을 문제가 먼저 알려 주는지 본다. (지시문 4번)
     * 3회차 시험에서 게시된 4개 중 2개가 요구사항이나 상황 설명에 "메일의 배치 건수와 설정값이 다르다"처럼 정답을 적어 두었다.
     * - 상황 설명(자료 앞부분)이나 요구사항에 FIND 정답 값이 적혀 있으면 안 된다.
     * - 상황 설명이나 요구사항에 단서 인용이 그대로 들어 있으면 안 된다.
     * - 상황 설명은 회사 안 사람이 쓴 글이므로 "지원자"가 나올 일이 없다.
     * */
    private void validateHiddenClues(PracticeProblemDraft draft, List<String> problems) {
        String situation = Objects.toString(draft.situation(), "");
        int firstMaterial = situation.indexOf(SECTION_MARK + " 자료");
        String background = firstMaterial < 0 ? "" : situation.substring(0, firstMaterial);
        String requirement = Objects.toString(draft.requirement(), "");

        // 5회차 시험에서 background에 "회사 규모와 상황을 숫자와 함께 작성."처럼 지시문을 옮겨 적은 문제가 게시됐다.
        // 지시문 1번대로 회사 규모와 문제를 숫자와 함께 쓰면 이 길이를 넘고 숫자가 들어간다.
        String backgroundText = background.replaceFirst("^\\s*" + SECTION_MARK + " 상황", "").strip();
        if (firstMaterial >= 0 && (backgroundText.length() < MIN_BACKGROUND_LENGTH || !DIGIT.matcher(backgroundText).find())) {
            problems.add("background에 회사 규모, 제품, 지금 겪는 문제를 숫자와 함께 " + MIN_BACKGROUND_LENGTH
                    + "자 이상 씁니다. 지시문을 옮겨 적지 않습니다.");
        }

        if (firstMaterial >= 0 && ENGLISH_PHRASE.matcher(backgroundText).find()) {
            problems.add("background는 한국어 문장으로 씁니다. 영어로 생각한 글을 옮기지 않습니다.");
        }
        if (firstMaterial >= 0 && MEMO_LABEL.matcher(backgroundText).find()) {
            problems.add("background는 \"제품:\", \"문제:\" 같은 메모가 아니라 이어지는 문장으로 씁니다.");
        }

        if (background.contains(CANDIDATE)) {
            problems.add("background는 회사 안에서 보는 상황만 씁니다. \"" + CANDIDATE
                    + "\"가 무엇을 찾아야 하는지는 쓰지 않습니다.");
        }

        if (draft.criteria() != null) {
            for (PracticeCriteriaDraft criterion : draft.criteria()) {
                if (criterion == null || !CriteriaType.FIND.name().equals(criterion.itemType())
                        || isBlank(criterion.expectedValue())) {
                    continue;
                }
                String value = criterion.expectedValue().strip();
                if (PracticeTextMatcher.containsValue(value, background)
                        || PracticeTextMatcher.containsValue(value, requirement)) {
                    problems.add("찾아야 할 값 \"" + value + "\"이 background나 requirement에 적혀 있습니다. "
                            + "이 값은 materials 안에만 두고, 어디가 이상한지는 알려 주지 않습니다.");
                }
                // 제목과 평가 항목 문구도 풀기 전에 참여자에게 보인다. 다른 항목 문구에 정답이 있어도 답이 미리 드러난다.
                // 찾기 항목 자기 문구는 validateFind가 따로 본다.
                if (PracticeTextMatcher.containsValue(value, draft.title())
                        || draft.criteria().stream().anyMatch(other -> other != null && other != criterion
                                && PracticeTextMatcher.containsValue(value, other.item()))) {
                    problems.add("찾아야 할 값 \"" + value + "\"이 title이나 다른 평가 항목의 item에 적혀 있습니다. "
                            + "참여자에게 보이는 글에서 이 값을 뺍니다.");
                }
            }
        }

        if (draft.clues() != null) {
            for (PracticeClueDraft clue : draft.clues()) {
                if (clue != null && !isBlank(clue.quote())
                        && PracticeTextMatcher.containsQuote(clue.quote(), requirement)) {
                    problems.add("requirement에 단서 \"" + clue.quote().strip() + "\"가 그대로 적혀 있습니다. "
                            + "requirement에는 할 일과 제출물만 쓰고, 단서가 어디 있는지는 알려 주지 않습니다.");
                }
                // 배경은 참여자가 가장 먼저 읽는 글이다. 단서가 배경에 있으면 자료를 읽지 않아도 어디가 이상한지 안다.
                // 같은 글이 자료에도 있는지는 따지지 않는다. 자료에만 있는 단서는 여기에 걸리지 않는다.
                if (clue != null && !isBlank(clue.quote())
                        && PracticeTextMatcher.containsQuote(clue.quote(), backgroundText)) {
                    problems.add("background에 clues의 quote \"" + clue.quote().strip() + "\"가 그대로 적혀 있습니다. "
                            + "이 글은 materials 안에만 두고, background에는 회사 상황만 씁니다.");
                }
            }
        }
    }

    private static String abbreviate(String text) {
        String oneLine = text.replace("\n", " ").strip();
        return oneLine.length() <= 40 ? oneLine : oneLine.substring(0, 40) + "(생략)";
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
