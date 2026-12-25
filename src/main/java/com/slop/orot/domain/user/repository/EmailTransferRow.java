package com.slop.orot.domain.user.repository;

import java.time.LocalDateTime;

// 이메일 전달 내역 한 줄
public interface EmailTransferRow {
    String getType();

    String getCompanyName();

    String getTitle();

    LocalDateTime getSentAt();

    Long getOfferId();

    Long getSubmissionId();
}
