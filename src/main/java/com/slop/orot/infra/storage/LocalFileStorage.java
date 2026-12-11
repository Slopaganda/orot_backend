package com.slop.orot.infra.storage;

import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Component
public class LocalFileStorage implements FileStorage {

    private final Path root;

    public LocalFileStorage(@Value("${storage.local.root:./uploads}") String root) {
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    @Override
    public String store(MultipartFile file, String directory) {
        // 원래 파일 이름은 경로에 쓰지 않는다(../ 같은 경로 조작 방지). 확장자만 붙인다.
        String extension = StringUtils.getFilenameExtension(file.getOriginalFilename());
        String storedPath = directory + "/" + UUID.randomUUID()
                + (extension == null ? "" : "." + extension.toLowerCase(Locale.ROOT));
        Path target = resolve(storedPath);
        try (InputStream in = file.getInputStream()) {
            Files.createDirectories(target.getParent());
            Files.copy(in, target);
        } catch (IOException e) {
            log.error("파일 저장 실패: {}", storedPath, e);
            // 쓰다 만 파일을 지운다. 같은 이름의 파일이 이미 있어서 실패한 경우는 남의 파일이므로 지우지 않는다.
            // 정리에 실패해도 원래 예외와 응답(ATTACHMENT_STORAGE_FAILED)은 그대로 둔다.
            if (!(e instanceof FileAlreadyExistsException)) {
                try {
                    Files.deleteIfExists(target);
                } catch (IOException cleanupException) {
                    log.warn("저장 실패한 파일 정리 실패: {}", storedPath, cleanupException);
                }
            }
            throw new BusinessException(ErrorCode.ATTACHMENT_STORAGE_FAILED);
        }
        return storedPath;
    }

    @Override
    public Resource load(String storedPath) {
        Path path = resolve(storedPath);
        if (!Files.exists(path)) {
            throw new BusinessException(ErrorCode.ATTACHMENT_NOT_FOUND);
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(String storedPath) {
        try {
            Files.deleteIfExists(resolve(storedPath));
        } catch (IOException e) {
            // DB 행은 이미 지워졌으므로 실패해도 요청은 성공으로 둔다. 남은 파일은 나중에 정리한다.
            log.warn("파일 삭제 실패: {}", storedPath, e);
        }
    }

    // 저장소 폴더 밖을 가리키는 경로는 막는다.
    private Path resolve(String storedPath) {
        Path path = root.resolve(storedPath).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("잘못된 파일 경로입니다.");
        }
        return path;
    }
}
