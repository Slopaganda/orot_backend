package com.slop.orot.global.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final Path storageRoot;

    /**
     * 파일을 저장하는 곳(LocalFileStorage)과 같은 설정을 읽는다.
     *
     * @param root 파일 저장 폴더 (storage.local.root)
     */
    public WebConfig(@Value("${storage.local.root:./uploads}") String root) {
        this.storageRoot = Path.of(root).toAbsolutePath().normalize();
    }

    /**
     * 누구나 봐도 되는 파일만 주소로 바로 보여 준다.
     *
     * @param registry 주소와 폴더를 연결하는 등록부
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 기업 대표 이미지 폴더만 연다. 첨부 파일 폴더는 열지 않는다
        String location = storageRoot.resolve("company-images").toUri().toString();

        // /api/company-images/파일이름 으로 요청하면 company-images 폴더에서 꺼내 준다
        registry.addResourceHandler("/api/company-images/**")
                .addResourceLocations(location.endsWith("/") ? location : location + "/");
    }
}
