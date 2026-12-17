package com.slop.orot.domain.submission.dto;

import org.springframework.core.io.Resource;

// [SUB-006] 다운로드할 때 서비스가 컨트롤러로 넘기는 값. 응답 본문(JSON)으로 나가지 않는다.
public record AttachmentDownload(
        Resource resource,
        String fileName,
        long size
) {
}
