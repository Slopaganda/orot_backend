package com.slop.orot.domain.statistics.entity;

import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.user.entity.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "tbl_competency",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "field_id"}))
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Competency {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long competencyId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "field_id", nullable = false)
    private Field field;

    // 내부 누적 숙련도. 10,000을 넘어도 저장하며, 표시 점수는 조회할 때 계산한다.
    @Min(0)
    @Column(nullable = false)
    private int proficiencyScore;

    @Min(0)
    @Max(100)
    @Column(nullable = false)
    private int interestScore;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    private Competency(User user, Field field, int proficiencyScore, int interestScore) {
        this.user = user;
        this.field = field;
        this.proficiencyScore = proficiencyScore;
        this.interestScore = interestScore;
    }

    // 계산을 마친 점수로 갱신한다. 변경 이력은 호출하는 서비스가 같은 트랜잭션에서 저장한다.
    public void updateScores(int proficiencyScore, int interestScore) {
        this.proficiencyScore = proficiencyScore;
        this.interestScore = interestScore;
    }
}
