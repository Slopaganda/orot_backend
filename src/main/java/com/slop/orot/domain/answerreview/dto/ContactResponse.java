package com.slop.orot.domain.answerreview.dto;

import com.slop.orot.domain.answerreview.entity.ContactRequest;
import com.slop.orot.domain.answerreview.entity.ContactRequestStatus;

import java.time.LocalDateTime;

/**
 * [MATCH-003] 연락처 요청 결과. 이메일은 PROVIDED일 때만 담는다(블라인드 규칙).
 * 아직 요청하지 않았으면 status만 NONE이고 나머지는 null이다.
 * canRequestAgainAt은 거절된 첫 요청일 때만 다시 요청할 수 있는 시각을 담는다.
 * */
public record ContactResponse(
        ContactStatus status,
        String email,
        LocalDateTime requestedAt,
        LocalDateTime lastRequestedAt,
        Integer requestCount,
        LocalDateTime canRequestAgainAt
) {
    public static ContactResponse none() {
        return new ContactResponse(ContactStatus.NONE, null, null, null, null, null);
    }

    public static ContactResponse from(ContactRequest request) {
        boolean provided = request.getStatus() == ContactRequestStatus.PROVIDED;
        return new ContactResponse(
                provided ? ContactStatus.PROVIDED : ContactStatus.DENIED,
                provided ? request.getProvidedEmail() : null,
                request.getRequestedAt(),
                request.getLastRequestedAt(),
                (int) request.getRequestCount(),
                request.canRequestAgainAt());
    }

    // 통과 답안 목록의 연락처 태그
    public static ContactStatus statusOf(ContactRequest request) {
        if (request == null) {
            return ContactStatus.NONE;
        }
        return request.getStatus() == ContactRequestStatus.PROVIDED ? ContactStatus.PROVIDED : ContactStatus.DENIED;
    }
}
