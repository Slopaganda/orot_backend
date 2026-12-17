package com.slop.orot.domain.submission.service;

import com.slop.orot.domain.submission.dto.AttachmentDownload;
import com.slop.orot.domain.submission.dto.AttachmentResponse;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionFile;
import com.slop.orot.domain.submission.entity.SubmissionStatus;
import com.slop.orot.domain.submission.repository.SubmissionFileRepository;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SubmissionAttachmentService {

    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
    private static final int MAX_FILE_COUNT = 5;
    private static final int MAX_NAME_LENGTH = 255;
    // html, svg는 브라우저에서 스크립트가 실행될 수 있어 받지 않는다.
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "png", "jpg", "jpeg", "gif", "webp",
            "txt", "md", "java", "py", "js", "ts", "kt", "sql", "json", "yml", "yaml");

    private final SubmissionRepository submissionRepository;
    private final SubmissionFileRepository submissionFileRepository;
    private final UserRepository userRepository;
    private final FileStorage fileStorage;

    /**
     * [API-SUB-08] 파일 첨부
     * 작성 중(DRAFT)이고 마감 전인 본인 풀이에만 올릴 수 있다. 파일당 10MB, 풀이당 5개, 허용 확장자만.
     *
     * @param memberId 로그인한 회원 ID
     * @param submissionId 첨부할 풀이 ID
     * @param file 업로드한 파일
     * @return 첨부 ID, 파일 이름, 크기
     * @throws BusinessException 본인 풀이가 없거나, 수정할 수 없는 상태거나, 파일이 제한에 걸릴 때
     */
    @Transactional
    public AttachmentResponse upload(Long memberId, Long submissionId, MultipartFile file) {
        // 풀이 행을 잠가서 동시에 올려도 개수 제한(5개)을 넘지 않게 한다.
        Submission submission = findOwnForUpdate(memberId, submissionId);
        validateWritable(submission);

        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.ATTACHMENT_EMPTY);
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException(ErrorCode.ATTACHMENT_TOO_LARGE);
        }
        String originalName = StringUtils.getFilename(StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "" : file.getOriginalFilename()));
        String extension = StringUtils.getFilenameExtension(originalName);
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT))) {
            throw new BusinessException(ErrorCode.ATTACHMENT_INVALID_TYPE);
        }
        if (submissionFileRepository.countBySubmissionSubmissionId(submissionId) >= MAX_FILE_COUNT) {
            throw new BusinessException(ErrorCode.ATTACHMENT_LIMIT_EXCEEDED);
        }
        if (originalName.length() > MAX_NAME_LENGTH) {
            originalName = originalName.substring(originalName.length() - MAX_NAME_LENGTH);
        }

        String storedPath = fileStorage.store(file, "submissions/" + submissionId);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    fileStorage.delete(storedPath);
                }
            }
        });

        SubmissionFile saved = submissionFileRepository.save(SubmissionFile.builder()
                .submission(submission)
                .originalName(originalName)
                .storedPath(storedPath)
                .contentType(file.getContentType())
                .fileSize(file.getSize())
                .build());
        return AttachmentResponse.from(saved);
    }

    /**
     * [API-SUB-09] 첨부 다운로드
     * 본인 또는 출제 기업만 받을 수 있다. 기업은 블라인드 규칙에 따라 AI 평가를 통과해 전달된(PASSED) 풀이만 받는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param submissionId 풀이 ID
     * @param attachmentId 첨부 ID
     * @return 파일과 원래 이름, 크기
     * @throws BusinessException 권한이 없거나(403), 첨부가 없을 때(404)
     */
    @Transactional(readOnly = true)
    public AttachmentDownload download(Long memberId, Long submissionId, Long attachmentId) {
        boolean isOwner = userRepository.findByMember_MemberId(memberId)
                .flatMap(user -> submissionRepository.findBySubmissionIdAndUserUserId(submissionId, user.getUserId()))
                .isPresent();
        if (!isOwner && !submissionRepository.existsPassedByOwnerCompany(submissionId, memberId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }

        SubmissionFile file = submissionFileRepository
                .findBySubmissionFileIdAndSubmissionSubmissionId(attachmentId, submissionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ATTACHMENT_NOT_FOUND));
        return new AttachmentDownload(
                fileStorage.load(file.getStoredPath()), file.getOriginalName(), file.getFileSize());
    }

    /**
     * [API-SUB-10] 첨부 삭제. 작성 중(DRAFT)이고 마감 전인 본인 풀이에서만 지울 수 있다.
     *
     * @param memberId 로그인한 회원 ID
     * @param submissionId 풀이 ID
     * @param attachmentId 지울 첨부 ID
     * @throws BusinessException 본인 풀이가 없거나, 수정할 수 없는 상태거나, 첨부가 없을 때
     */
    @Transactional
    public void delete(Long memberId, Long submissionId, Long attachmentId) {
        Submission submission = findOwnForUpdate(memberId, submissionId);
        validateWritable(submission);

        SubmissionFile file = submissionFileRepository
                .findBySubmissionFileIdAndSubmissionSubmissionId(attachmentId, submissionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ATTACHMENT_NOT_FOUND));
        submissionFileRepository.delete(file);
        deleteStoredFilesAfterCommit(List.of(file.getStoredPath()));
    }

    /**
     * 풀이의 첨부를 모두 지운다. 취소한 공개 문제에 다시 도전할 때(SUB-005) 쓴다.
     * 호출하는 쪽의 트랜잭션 안에서 실행된다.
     *
     * @param submissionId 풀이 ID
     */
    @Transactional
    public void deleteAll(Long submissionId) {
        List<SubmissionFile> files = submissionFileRepository.findBySubmissionSubmissionId(submissionId);
        if (files.isEmpty()) {
            return;
        }
        submissionFileRepository.deleteAll(files);
        deleteStoredFilesAfterCommit(files.stream().map(SubmissionFile::getStoredPath).toList());
    }

    // 실제 파일은 DB 삭제가 커밋된 뒤에 지운다. 롤백되면 파일은 그대로 남는다.
    private void deleteStoredFilesAfterCommit(List<String> storedPaths) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                storedPaths.forEach(fileStorage::delete);
            }
        });
    }

    private Submission findOwnForUpdate(Long memberId, Long submissionId) {
        User user = userRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
        return submissionRepository.findByIdAndUserIdForUpdate(submissionId, user.getUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.SUBMISSION_NOT_FOUND));
    }

    private void validateWritable(Submission submission) {
        if (submission.getStatus() != SubmissionStatus.DRAFT) {
            throw new BusinessException(ErrorCode.SUBMISSION_NOT_EDITABLE);
        }
        if (submission.isDeadlinePassed(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.SUBMISSION_DEADLINE_PASSED);
        }
    }
}
