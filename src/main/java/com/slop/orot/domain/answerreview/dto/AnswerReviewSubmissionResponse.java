package com.slop.orot.domain.answerreview.dto;

import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * [MATCH-002, 003] 통과 답안의 원문, AI 사용 내역, 첨부, 연락처 상태.
 * 참여자 신원은 넣지 않는다. 첨부는 저장 경로와 원본 파일명을 빼고 ID, 순번 이름, 크기만 담는다.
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
    /**
     * 첨부 목록의 한 줄. 원본 파일명에 이름·연락처가 들어 있을 수 있어(블라인드 규칙) "첨부1.pdf"처럼 순번과 확장자만 내려준다.
     * */
    public record Attachment(Long attachmentId, String fileName, Long fileSize) {
        private static Attachment of(SubmissionFile file, int order) {
            return new Attachment(file.getSubmissionFileId(), "첨부" + order + extensionOf(file.getOriginalName()),
                    file.getFileSize());
        }

        /**
         * 상세 목록과 다운로드의 파일 이름이 같도록 순번은 여기서만 붙인다.
         *
         * @param files 답안의 전체 첨부 (올린 순서)
         * @return 순번 이름을 붙인 첨부 목록
         * */
        public static List<Attachment> listOf(List<SubmissionFile> files) {
            return IntStream.range(0, files.size()).mapToObj(i -> of(files.get(i), i + 1)).toList();
        }

        // 마지막 점 뒤가 영문·숫자 1~10자일 때만 확장자로 보고 소문자로 붙인다. 아니면 확장자 없이 둔다.
        static String extensionOf(String originalName) {
            if (originalName == null) {
                return "";
            }
            int dot = originalName.lastIndexOf('.');
            String extension = dot < 0 ? "" : originalName.substring(dot + 1);
            boolean valid = !extension.isEmpty() && extension.length() <= 10
                    && extension.chars().allMatch(c -> c < 128 && Character.isLetterOrDigit(c));
            return valid ? "." + extension.toLowerCase(Locale.ROOT) : "";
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
                Attachment.listOf(files),
                contact);
    }
}
