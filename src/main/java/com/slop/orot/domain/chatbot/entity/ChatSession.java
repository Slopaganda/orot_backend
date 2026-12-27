package com.slop.orot.domain.chatbot.entity;

import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "tbl_chat_session")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatSession {

    private static final int MAX_TITLE_LENGTH = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long chatSessionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = MAX_TITLE_LENGTH)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChatTitleStatus titleStatus = ChatTitleStatus.TEMPORARY;

    // 분야 상담의 고정 문답은 세지 않고, 성공한 일반 질문·답변만 센다.
    @Column(nullable = false)
    private int answerCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChatPurpose purpose = ChatPurpose.AUTO;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    private ChatSession(User user, String title) {
        this.user = user;
        this.title = toTitle(title);
    }

    public boolean needsTitleOnNextAnswer() {
        return titleStatus == ChatTitleStatus.TEMPORARY && answerCount >= 2;
    }

    public void recordAnswer(String generatedTitle) {
        answerCount++;
        if (answerCount >= 3 && titleStatus == ChatTitleStatus.TEMPORARY
                && generatedTitle != null && !generatedTitle.isBlank()) {
            title = toTitle(generatedTitle);
            titleStatus = ChatTitleStatus.AUTO;
        }
    }

    public void rename(String title) {
        this.title = toTitle(title);
        this.titleStatus = ChatTitleStatus.MANUAL;
    }

    public void changePurpose(ChatPurpose purpose) {
        this.purpose = purpose;
    }

    // 첫 질문처럼 긴 글도 들어올 수 있어 한 줄로 만들어 앞부분만 쓴다. 이모지가 반으로 잘리지 않게 문자(코드 포인트) 단위로 센다
    private static String toTitle(String text) {
        String line = text.strip().replaceAll("(?U)\\s+", " ");
        if (line.codePointCount(0, line.length()) <= MAX_TITLE_LENGTH) {
            return line;
        }
        return line.substring(0, line.offsetByCodePoints(0, MAX_TITLE_LENGTH - 1)) + "…";
    }
}
