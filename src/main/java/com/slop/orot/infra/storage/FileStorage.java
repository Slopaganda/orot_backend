package com.slop.orot.infra.storage;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

// 첨부 파일 저장소. 지금은 로컬 디스크(LocalFileStorage)이고, S3로 옮길 때 구현체만 바꾼다.
public interface FileStorage {

    // 파일을 저장하고 서버 내부 경로(storedPath)를 돌려준다.
    String store(MultipartFile file, String directory);

    Resource load(String storedPath);

    // 없는 파일이면 아무것도 하지 않는다.
    void delete(String storedPath);
}
