package com.slop.orot.domain.answerreview.dto;

import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionFile;

import java.time.LocalDateTime;
import java.util.List;

/**
 * [MATCH-002, 003] 통과 답안의 원문, AI 사용 내역, 첨부, 연락처 상태.
 * 참여자 신원은 넣지 않는다. 첨부는 저장 경로를 빼고 ID, 이름, 크기만 담는다.
 * AI 평가 결과는 기존 API-EVAL-03을 따로 부른다.
 * */
public record AnswerReviewSubmissionResponse(
        Long submissionId,
        String anonymousNo,
        LocalDateTime submittedAt,
        String content,
        String aiUsage,
        List<Attachment> attachments,
        ContactResponse contact
) {
    public record Attachment(Long attachmentId, String originalName, Long fileSize) {
        public static Attachment from(SubmissionFile file) {
            return new Attachment(file.getSubmissionFileId(), file.getOriginalName(), file.getFileSize());
        }
    }

    public static AnswerReviewSubmissionResponse of(Submission submission, List<SubmissionFile> files,
                                                    ContactResponse contact) {
        return new AnswerReviewSubmissionResponse(
                submission.getSubmissionId(),
                submission.getAnonymousNo(),
                submission.getSubmittedAt(),
                submission.getContent(),
                submission.getAiUsage(),
                files.stream().map(Attachment::from).toList(),
                contact);
    }
}
