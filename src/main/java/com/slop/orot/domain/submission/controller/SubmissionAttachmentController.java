package com.slop.orot.domain.submission.controller;

import com.slop.orot.domain.submission.dto.AttachmentDownload;
import com.slop.orot.domain.submission.dto.AttachmentResponse;
import com.slop.orot.domain.submission.service.SubmissionAttachmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/submissions/{submissionId}/attachments")
@RequiredArgsConstructor
public class SubmissionAttachmentController {

    private final SubmissionAttachmentService submissionAttachmentService;

    /**
     * [API-SUB-08] 파일 첨부 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionId 첨부할 풀이 ID
     * @param file multipart 파일(필드 이름 file)
     * @return 201, 첨부 ID·파일 이름·크기
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AttachmentResponse> upload(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long submissionId,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(submissionAttachmentService.upload(memberId, submissionId, file));
    }

    /**
     * [API-SUB-09] 첨부 다운로드 API
     * 업로드 때 받은 contentType은 믿지 않고 octet-stream으로 내려, 브라우저가 파일을 실행하지 않게 한다.
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionId 풀이 ID
     * @param attachmentId 첨부 ID
     * @return 200, 파일
     */
    @GetMapping("/{attachmentId}")
    public ResponseEntity<Resource> download(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long submissionId,
            @PathVariable Long attachmentId) {
        AttachmentDownload download = submissionAttachmentService.download(memberId, submissionId, attachmentId);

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
     * [API-SUB-10] 첨부 삭제 API
     *
     * @param memberId 로그인한 회원 ID (Access Token에서 꺼냄)
     * @param submissionId 풀이 ID
     * @param attachmentId 지울 첨부 ID
     * @return 204
     */
    @DeleteMapping("/{attachmentId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long submissionId,
            @PathVariable Long attachmentId) {
        submissionAttachmentService.delete(memberId, submissionId, attachmentId);
        return ResponseEntity.noContent().build();
    }
}
