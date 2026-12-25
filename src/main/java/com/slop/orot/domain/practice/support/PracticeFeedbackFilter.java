package com.slop.orot.domain.practice.support;

import com.slop.orot.domain.practice.entity.PracticeScore;
import com.slop.orot.domain.practice.entity.Verdict;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 총평과 판정 근거를 보여 주기 전에 다듬는다. LLM이 "적었해요"처럼 잘못 쓴 말끝은 "적었어요"로 고친다.
 * 만점을 받은 답안에서는 점수와 어긋나게 모자라다고 쓴 문장을 뺀다.
 * LLM은 잘한 점과 놓친 점을 함께 쓰라는 지시를 받아서, 놓친 것이 없어도 "다만 이 부분은 조금 부족해요"를 덧붙이곤 한다.
 * 저장된 글은 그대로 두고 보여 줄 때만 다듬으므로 전에 채점한 풀이에도 똑같이 적용된다. 점수와 판정은 바꾸지 않는다.
 * */
public final class PracticeFeedbackFilter {

    // 문장을 빼고 나서 남은 글이 없을 때 대신 보여 주는 글
    static final String FULL_SUMMARY = "평가 기준을 모두 충족한 답안이에요.";
    static final String FULL_REASON = "평가 기준을 충족했어요.";

    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+");

    // "적었해요", "골랐해요"처럼 받침이 ㅆ인 글자 뒤에 "어요" 대신 "해요"를 붙인 말끝.
    // 한글은 받침만 바뀌는 글자가 28개씩 이어지므로, 받침이 ㅆ인 글자는 "갔"부터 28자마다 하나씩 있다.
    private static final Pattern WRONG_ENDING = Pattern.compile("(?<=["
            + IntStream.iterate('갔', letter -> letter <= '힣', letter -> letter + 28)
                    .mapToObj(Character::toString)
                    .collect(Collectors.joining())
            + "])해요");

    // 앞 문장과 반대되는 말을 꺼내는 문장
    private static final Pattern CONTRAST = Pattern.compile("^(?:다만|하지만|그러나|아쉽게도),?\\s+");

    // 답안에 무엇이 모자라다고 말하는 문장.
    // "근거를 적지 않았다고 지적했어요", "'근거가 부족해요'라는 문제를 짚었어요"처럼 자료의 잘못을 짚은 말은 빼지 않도록,
    // 문장이 모자라다는 말로 끝나는지까지 본다.
    private static final Pattern SHORTCOMING = Pattern.compile(
            "(?:(?:적|쓰|다루|밝히|언급하|제시하|설명하|서술하|비교하|작성하|드러나|나오)지(?:는|도)? "
                    + "(?:않아요|(?:않았|못했)(?:어요|습니다))"
                    + "|(?:언급|설명|내용|근거|서술)[은는이가도]? 없(?:었)?(?:어요|습니다)"
                    + "|좋(?:겠|았겠)(?:어요|습니다)"
                    + "|아쉬(?:워요|웠어요|웠습니다)|아쉽습니다"
                    + "|(?:부족|미흡|(?<![가-힣])약)(?:해요|했어요|합니다|했습니다)"
                    + "|(?:(?<!불)필요|해야 )(?:해요|합니다)|(?:필요|여지)[가는도]? 있(?:어요|습니다))[.!?]*$"
                    + "|보완(?:할)? 여지[가는도]? (?:있|남았)지만[,\\s]");

    private PracticeFeedbackFilter() {
    }

    /**
     * 보여 줄 총평을 만든다. 잘못 쓴 말끝을 고치고, 모든 항목이 충족일 때만 모자라다고 쓴 문장을 뺀다.
     *
     * @param summary 저장된 총평
     * @param practiceScores 풀이의 항목별 채점 결과
     * @return 다듬은 총평. 고치거나 뺄 것이 없으면 받은 그대로
     * */
    public static String filterSummary(String summary, List<PracticeScore> practiceScores) {
        boolean isFullScore = practiceScores.stream()
                .allMatch(practiceScore -> practiceScore.getVerdict() == Verdict.MET);
        String fixedSummary = fixEnding(summary);

        return isFullScore ? filter(fixedSummary, FULL_SUMMARY) : fixedSummary;
    }

    /**
     * 보여 줄 판정 근거를 만든다. 잘못 쓴 말끝을 고치고, 충족한 항목에서만 모자라다고 쓴 문장을 뺀다.
     *
     * @param practiceScore 항목별 채점 결과
     * @return 다듬은 근거. 고치거나 뺄 것이 없으면 받은 그대로
     * */
    public static String filterReason(PracticeScore practiceScore) {
        String fixedReason = fixEnding(practiceScore.getReason());

        return practiceScore.getVerdict() == Verdict.MET ? filter(fixedReason, FULL_REASON) : fixedReason;
    }

    private static String fixEnding(String text) {
        return WRONG_ENDING.matcher(text).replaceAll("어요");
    }

    private static String filter(String text, String emptyText) {
        List<String> sentences = new ArrayList<>();
        boolean removed = false;
        boolean changed = false;

        for (String sentence : SENTENCE_END.split(text)) {
            boolean contrast = CONTRAST.matcher(sentence).find();

            // 잘한 점을 말한 뒤에 "다만"으로 이어지면, 표현이 달라도 모자란 점으로 본다.
            if (SHORTCOMING.matcher(sentence).find() || (contrast && !removed && !sentences.isEmpty())) {
                removed = true;
                changed = true;
                continue;
            }

            // 모자라다는 앞 문장을 뺐으면 "다만"으로 시작하는 문장은 잘한 점이다. 이어 주는 말만 떼고 남긴다.
            sentences.add(contrast ? CONTRAST.matcher(sentence).replaceFirst("") : sentence);
            removed = false;
        }

        if (!changed) {
            return text;
        }

        return sentences.isEmpty() ? emptyText : String.join(" ", sentences);
    }
}
