package com.slop.orot.domain.chatbot.support;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 분야 상담에서 챗봇이 하는 말. 질문, 분야 설명, 추천 규칙은 프론트의 consult.js와 같아야 한다.
 */
public final class ConsultScript {

    public static final String START = "나에게 맞는 분야가 궁금해요";

    public static final List<String> QUESTIONS = List.of(
            "어떤 일을 할 때 가장 재미있어요?",
            "사용자가 갑자기 몰려 서비스가 느려졌어요. 뭐부터 궁금해요?",
            "마지막 질문이에요. 지금 하나를 배운다면 뭐가 끌려요?");

    private static final Map<String, FieldInfo> FIELDS = Map.of(
            "백엔드", new FieldInfo("화면 뒤에서 요청을 처리하고 데이터를 지키는 분야예요.", "DevOps"),
            "프론트엔드", new FieldInfo("사용자가 직접 보고 누르는 화면을 만드는 분야예요.", "백엔드"),
            "데이터", new FieldInfo("쌓인 기록을 모으고 다듬어 의미를 찾는 분야예요.", "AI"),
            "DevOps", new FieldInfo("배포와 서버를 자동으로, 안정적으로 굴리는 분야예요.", "백엔드"),
            "AI", new FieldInfo("모델을 골라 실제 서비스에 쓸 수 있게 만드는 분야예요.", "데이터"),
            "보안", new FieldInfo("약한 곳을 먼저 찾아 서비스를 지키는 분야예요.", "백엔드"));

    private ConsultScript() {
    }

    // 문장 의도를 추측하지 않는다. 분야 이름만 보낸 경우에만 문제 찾기의 선택으로 취급한다.
    public static Optional<String> selectedField(String text) {
        if (text == null) return Optional.empty();
        return FIELDS.keySet().stream().filter(field -> field.equalsIgnoreCase(text.strip())).findFirst();
    }

    /**
     * 고른 분야로 추천을 정한다. 많이 고른 분야가 먼저고, 수가 같으면 나중에 고른 분야가 앞선다.
     *
     * @param pickedFields 질문 순서대로 고른 분야 이름
     * @return 추천 결과. 한 분야만 골랐으면 두 번째는 그 분야와 가까운 분야
     */
    public static Result recommend(List<String> pickedFields) {
        Map<String, Integer> scores = new HashMap<>();
        for (int i = 0; i < pickedFields.size(); i++) {
            scores.merge(pickedFields.get(i), 10 + i, Integer::sum);
        }
        List<String> ranked = scores.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                .map(Map.Entry::getKey)
                .toList();
        String field = ranked.getFirst();
        String second = ranked.size() > 1 ? ranked.get(1) : FIELDS.get(field).near();
        long count = pickedFields.stream().filter(field::equals).count();

        // 참여자가 쓴 답은 넣지 않는다. 이 글은 이어서 질문할 때 챗봇이 한 말로 AI에게 전달된다
        String message = """
                고르신 답을 따라 헤엄쳐 보니 **%s**에 도착했어요.

                답 %d개 가운데 %d개가 %s에 가까웠어요. %s

                **%s**도 살펴볼 만해요. %s""".formatted(field, pickedFields.size(), count, field,
                FIELDS.get(field).description(), second, FIELDS.get(second).description());
        return new Result(field, message);
    }

    /**
     * @param field   추천 분야
     * @param message 결과를 알려 주는 말
     */
    public record Result(String field, String message) {
    }

    private record FieldInfo(String description, String near) {
    }
}
