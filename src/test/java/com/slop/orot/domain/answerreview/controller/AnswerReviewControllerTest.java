package com.slop.orot.domain.answerreview.controller;

import com.slop.orot.domain.answerreview.service.AnswerReviewQueryService;
import com.slop.orot.domain.answerreview.service.ContactRequestService;
import com.slop.orot.domain.submission.dto.AttachmentDownload;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AnswerReviewControllerTest {

    private final AnswerReviewQueryService queryService = mock(AnswerReviewQueryService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
            new AnswerReviewController(queryService, mock(ContactRequestService.class))).build();

    @Test
    @DisplayName("첨부는 순번 이름의 다운로드 파일로 내려주고, 브라우저가 실행하지 않게 octet-stream으로 보낸다")
    void downloadAttachment() throws Exception {
        byte[] bytes = {1, 2, 3};
        given(queryService.downloadAttachment(any(), eq(12L), eq(301L), eq(10L)))
                .willReturn(new AttachmentDownload(new ByteArrayResource(bytes), "첨부2.pdf", bytes.length));

        String disposition = mockMvc.perform(get("/api/answer-reviews/12/submissions/301/attachments/10"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM))
                .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, bytes.length))
                .andExpect(content().bytes(bytes))
                .andReturn().getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION);

        ContentDisposition parsed = ContentDisposition.parse(disposition);
        assertThat(parsed.isAttachment()).isTrue();
        assertThat(parsed.getFilename()).isEqualTo("첨부2.pdf");
    }
}
