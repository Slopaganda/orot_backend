package com.slop.orot.domain.evaluation.support;

import com.slop.orot.domain.evaluation.dto.DisqualifyingVerdict;
import com.slop.orot.domain.evaluation.dto.LlmEvaluationResult;
import com.slop.orot.domain.evaluation.dto.RequiredEvidence;
import com.slop.orot.domain.evaluation.dto.RequiredVerdict;
import com.slop.orot.domain.submission.dto.PrivacyCheckResponse.Detection;
import com.slop.orot.domain.submission.support.PrivacyChecker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * [EVAL-002, 004] 형식이 정해진 것만 코드로 거른다. 뜻을 읽어야 하는 판단은 LLM에 맡긴다.
 * 1. LLM을 부르기 전에 내용이 거의 없는 답안을 거른다.
 * 2. 기업에게 가는 요약·인용·판단 이유에서 이메일·휴대폰 번호·URL을 [가림]으로 바꾼다.
 * */
@Component
public class FixedFormatFilter {

    private static final String MASK = "[가림]";
    // 같은 글자가 10번 이상 이어진 구간. "ㅋㅋㅋㅋㅋㅋㅋㅋㅋㅋ", "aaaaaaaaaa"
    private static final Pattern REPEATED = Pattern.compile("(.)\\1{9,}");
    // 낱자 자음·모음. "ㅋㅋ", "ㅠㅠ", "ㅎㅎ"
    private static final Pattern JAMO = Pattern.compile("[ㄱ-ㅎㅏ-ㅣ]");
    private static final Pattern WHITESPACE = Pattern.compile("\\s");
    // 어떤 문자 체계든 글자가 하나라도 있는지 본다. 숫자·기호만 있는 답안만 걸린다.
    private static final Pattern LETTER = Pattern.compile("\\p{L}");
    private static final Pattern URL = Pattern.compile("(?i)(?:https?://|www\\.)[^\\s<>\"')\\]]+");

    private final PrivacyChecker privacyChecker;
    private final int minAnswerLength;

    public FixedFormatFilter(PrivacyChecker privacyChecker,
                             @Value("${company.evaluation.min-answer-length}") int minAnswerLength) {
        this.privacyChecker = privacyChecker;
        this.minAnswerLength = minAnswerLength;
    }

    /**
     * 평가할 내용이 없는 답안인지 본다. 다음 중 하나면 true다.
     * 비어 있음, 글자 없이 숫자·기호만 있음,
     * 공백과 반복 구간(같은 글자 10번 이상)·낱자 자음모음을 뺀 길이가 기준 미만.
     * 반복 구간을 지우고 길이를 세므로 "----------" 같은 구분선이 들어간 긴 답안은 걸리지 않는다.
     * */
    public boolean isMeaningless(String content) {
        if (content == null || content.isBlank() || !LETTER.matcher(content).find()) {
            return true;
        }
        String rest = REPEATED.matcher(content).replaceAll("");
        rest = JAMO.matcher(rest).replaceAll("");
        rest = WHITESPACE.matcher(rest).replaceAll("");
        return rest.length() < minAnswerLength;
    }

    // 기업에게 가는 문장(요약, 판정의 조건 이름·인용·이유)에서 연락처와 URL을 가린다. 참여자 피드백은 본인에게 가므로 그대로 둔다.
    public LlmEvaluationResult maskForCompany(LlmEvaluationResult result) {
        RequiredVerdict r = result.required();
        DisqualifyingVerdict d = result.disqualifying();
        return new LlmEvaluationResult(
                r == null ? null : new RequiredVerdict(r.met(), maskEvidences(r.evidences()), mask(r.reason())),
                d == null ? null : new DisqualifyingVerdict(d.triggered(), mask(d.quote()), mask(d.reason())),
                mask(result.companySummary()),
                result.participantFeedback());
    }

    private List<RequiredEvidence> maskEvidences(List<RequiredEvidence> evidences) {
        return evidences.stream()
                .map(e -> new RequiredEvidence(mask(e.point()), mask(e.quote())))
                .toList();
    }

    // 이메일·휴대폰 번호는 제출 전 검사(PrivacyChecker)와 같은 기준으로 찾는다. 검출 값은 원문과 길이가 같다.
    // URL까지 모두 원문 위치로 모은 뒤 겹치는 구간을 합치고, 구간마다 한 번씩 가린다.
    String mask(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        List<int[]> spans = new ArrayList<>();
        for (Detection d : privacyChecker.check(text, null).detected()) {
            spans.add(new int[]{d.position(), d.position() + d.excerpt().length()});
        }
        Matcher url = URL.matcher(text);
        while (url.find()) {
            spans.add(new int[]{url.start(), url.end()});
        }
        spans.sort(Comparator.comparingInt(span -> span[0]));

        StringBuilder sb = new StringBuilder();
        int written = 0;
        int i = 0;
        while (i < spans.size()) {
            int start = spans.get(i)[0];
            int end = spans.get(i)[1];
            while (++i < spans.size() && spans.get(i)[0] < end) {
                end = Math.max(end, spans.get(i)[1]);
            }
            sb.append(text, written, start).append(MASK);
            written = end;
        }
        return sb.append(text, written, text.length()).toString();
    }
}
