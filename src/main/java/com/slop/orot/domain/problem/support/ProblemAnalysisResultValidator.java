package com.slop.orot.domain.problem.support;

import com.slop.orot.domain.problem.dto.company.ProblemAnalyzeResponse;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

@Component
public class ProblemAnalysisResultValidator {

    // 문제 저장 API의 태그 제한과 같다
    private static final int MAX_TAG_COUNT = 10;
    private static final int MAX_TAG_LENGTH = 30;

    /**
     * AI의 답에서 쓸 수 없는 값을 뺀다.
     *
     * @param answer            AI의 답 (검사 전)
     * @param allowedFieldNames 고를 수 있는 분야 이름
     * @return 정리한 추천 결과. 분야나 태그가 하나도 남지 않으면 빈 값
     */
    public Optional<ProblemAnalyzeResponse> validate(ProblemAnalyzeResponse answer, List<String> allowedFieldNames) {
        List<String> fieldNames = fieldNamesOf(answer.fieldNames(), allowedFieldNames);
        List<String> tags = tagsOf(answer.tags());

        // 분야나 태그가 하나도 남지 않으면 추천할 수 없다
        if (fieldNames.isEmpty() || tags.isEmpty()) {
            return Optional.empty();
        }

        // 걸러 낸 값으로 새 응답을 만든다
        return Optional.of(new ProblemAnalyzeResponse(fieldNames, tags));
    }

    /**
     * 목록에 있는 분야만 한 번씩 남긴다.
     *
     * @param fieldNames        AI가 고른 분야 이름
     * @param allowedFieldNames 고를 수 있는 분야 이름
     * @return 남은 분야 이름
     */
    private List<String> fieldNamesOf(List<String> fieldNames, List<String> allowedFieldNames) {
        if (fieldNames == null) {
            return List.of();
        }

        return fieldNames.stream()
                .filter(Objects::nonNull)
                .map(String::strip)
                .filter(allowedFieldNames::contains)
                .distinct()
                .toList();
    }

    /**
     * 빈 값, 긴 값, 중복을 빼고 태그를 10개까지 남긴다.
     *
     * @param tags AI가 고른 태그
     * @return 남은 태그
     */
    private List<String> tagsOf(List<String> tags) {
        if (tags == null) {
            return List.of();
        }

        // 대소문자만 다른 태그를 같은 태그로 보기 위해 사용한다
        Map<String, String> unique = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        return tags.stream()
                .filter(Objects::nonNull)
                .map(String::strip)
                .filter(tag -> !tag.isEmpty() && tag.length() <= MAX_TAG_LENGTH)
                .filter(tag -> unique.putIfAbsent(tag, tag) == null)
                .limit(MAX_TAG_COUNT)
                .toList();
    }
}
