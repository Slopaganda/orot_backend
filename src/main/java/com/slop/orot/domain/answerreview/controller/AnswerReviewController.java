package com.slop.orot.domain.answerreview.controller;

import com.slop.orot.domain.answerreview.dto.AnswerReviewDetailResponse;
import com.slop.orot.domain.answerreview.dto.AnswerReviewListRequest;
import com.slop.orot.domain.answerreview.dto.AnswerReviewListResponse;
import com.slop.orot.domain.answerreview.dto.AnswerReviewSubmissionResponse;
import com.slop.orot.domain.answerreview.dto.ContactResponse;
import com.slop.orot.domain.answerreview.service.AnswerReviewQueryService;
import com.slop.orot.domain.answerreview.service.ContactRequestService;
import com.slop.orot.domain.submission.dto.AttachmentDownload;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/answer-reviews")
@RequiredArgsConstructor
public class AnswerReviewController {

    private final AnswerReviewQueryService answerReviewQueryService;
    private final ContactRequestService contactRequestService;

    /**
     * [MATCH-001] 답안 검토 목록 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param request  상태 필터(review), 정렬(sort), 페이지 번호·크기 (모두 선택)
     * @return 200, 요약 숫자·필터별 개수·마감 문제 목록과 페이지 정보
     * */
    @GetMapping
    public ResponseEntity<AnswerReviewListResponse> getList(@AuthenticationPrincipal Long memberId,
                                                            @Valid @ModelAttribute AnswerReviewListRequest request) {
        return ResponseEntity.ok(answerReviewQueryService.getList(memberId, request));
    }

    /**
     * [MATCH-001, 002] 답안 검토 문제 상세 API
     *
     * @param memberId  로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId 문제 ID
     * @return 200, 문제 정보와 통과 답안 목록
     * */
    @GetMapping("/{problemId}")
    public ResponseEntity<AnswerReviewDetailResponse> getDetail(@AuthenticationPrincipal Long memberId,
                                                                @PathVariable Long problemId) {
        return ResponseEntity.ok(answerReviewQueryService.getDetail(memberId, problemId));
    }

    /**
     * [MATCH-002, 003] 통과 답안 원문·첨부·연락처 상태 API
     *
     * @param memberId     로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @return 200, 답안 원문, AI 사용 내역, 첨부 목록, 연락처 상태
     * */
    @GetMapping("/{problemId}/submissions/{submissionId}")
    public ResponseEntity<AnswerReviewSubmissionResponse> getSubmission(@AuthenticationPrincipal Long memberId,
                                                                        @PathVariable Long problemId,
                                                                        @PathVariable Long submissionId) {
        return ResponseEntity.ok(answerReviewQueryService.getSubmission(memberId, problemId, submissionId));
    }

    /**
     * [MATCH-002] 통과 답안 첨부 다운로드 API
     * 업로드 때 받은 contentType은 믿지 않고 octet-stream으로 내려, 브라우저가 파일을 실행하지 않게 한다.
     *
     * @param memberId     로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @param attachmentId 첨부 ID
     * @return 200, 파일 (파일 이름은 원본 대신 "첨부1.pdf" 같은 순번 이름)
     * */
    @GetMapping("/{problemId}/submissions/{submissionId}/attachments/{attachmentId}")
    public ResponseEntity<Resource> downloadAttachment(@AuthenticationPrincipal Long memberId,
                                                       @PathVariable Long problemId,
                                                       @PathVariable Long submissionId,
                                                       @PathVariable Long attachmentId) {
        AttachmentDownload download =
                answerReviewQueryService.downloadAttachment(memberId, problemId, submissionId, attachmentId);

        // 한글 파일 이름이 깨지지 않게 UTF-8로 인코딩한다(filename*=UTF-8''...).
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(download.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(download.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(download.resource());
    }

    /**
     * [MATCH-003] 연락처 요청 API
     * 같은 답안에 다시 요청하면 새로 만들지 않고 기존 결과를 돌려준다. 거절된 첫 요청은 7일 뒤 한 번만 다시 요청할 수 있다.
     *
     * @param memberId     로그인한 회원 ID (Access Token에서 꺼냄)
     * @param problemId    문제 ID
     * @param submissionId 풀이 ID
     * @return 200, 요청 결과(PROVIDED면 이메일 포함, DENIED면 이메일 없음)
     * */
    @PostMapping("/{problemId}/submissions/{submissionId}/contact-request")
    public ResponseEntity<ContactResponse> requestContact(@AuthenticationPrincipal Long memberId,
                                                          @PathVariable Long problemId,
                                                          @PathVariable Long submissionId) {
        return ResponseEntity.ok(contactRequestService.request(memberId, problemId, submissionId));
    }
}
