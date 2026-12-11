package com.slop.orot.domain.submission.dto;

import com.slop.orot.domain.submission.entity.SubmissionFile;

// [SUB-006] storedPath는 서버 내부 경로라 내려주지 않는다.
public record AttachmentResponse(
        Long attachmentId,
        String originalName,
        Long fileSize,
        String contentType
) {
    public static AttachmentResponse from(SubmissionFile file) {
        return new AttachmentResponse(
                file.getSubmissionFileId(),
                file.getOriginalName(),
                file.getFileSize(),
                file.getContentType()
        );
    }
}