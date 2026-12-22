package com.slop.orot.domain.submission.service;

import com.slop.orot.domain.submission.dto.AttachmentDownload;
import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.entity.SubmissionFile;
import com.slop.orot.domain.submission.repository.SubmissionFileRepository;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.domain.user.entity.User;
import com.slop.orot.domain.user.repository.UserRepository;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.storage.FileStorage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SubmissionAttachmentServiceTest {

    @Mock
    private SubmissionRepository submissionRepository;
    @Mock
    private SubmissionFileRepository submissionFileRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private FileStorage fileStorage;
    @InjectMocks
    private SubmissionAttachmentService service;

    @Test
    @DisplayName("본인은 원본 이름 그대로 첨부를 받는다")
    void downloadOwn() {
        User user = mock(User.class);
        given(user.getUserId()).willReturn(5L);
        given(userRepository.findByMember_MemberId(1L)).willReturn(Optional.of(user));
        given(submissionRepository.findBySubmissionIdAndUserUserId(301L, 5L))
                .willReturn(Optional.of(mock(Submission.class)));
        given(submissionFileRepository.findBySubmissionFileIdAndSubmissionSubmissionId(9L, 301L))
                .willReturn(Optional.of(SubmissionFile.builder()
                        .originalName("포트폴리오.pdf").storedPath("a").fileSize(3L).build()));
        given(fileStorage.load("a")).willReturn(new ByteArrayResource(new byte[3]));

        AttachmentDownload download = service.download(1L, 301L, 9L);

        assertThat(download.fileName()).isEqualTo("포트폴리오.pdf");
    }

    @Test
    @DisplayName("참여자가 아닌 회원(출제 기업 포함)은 ACCESS_DENIED")
    void downloadByCompany() {
        given(userRepository.findByMember_MemberId(2L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.download(2L, 301L, 9L))
                .extracting("errorCode").isEqualTo(ErrorCode.ACCESS_DENIED);
        verifyNoInteractions(submissionFileRepository, fileStorage);
    }
}
