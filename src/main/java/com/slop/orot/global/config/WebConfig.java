package com.slop.orot.global.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

/**
 * 저장한 파일 중 누구나 봐도 되는 것만 주소로 바로 보여 준다.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final Path storageRoot;

    // 파일을 저장하는 곳(LocalFileStorage)과 같은 설정을 읽는다
    public WebConfig(@Value("${storage.local.root:./uploads}") String root) {
        this.storageRoot = Path.of(root).toAbsolutePath().normalize();
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = storageRoot.resolve("company-images").toUri().toString();

        // /api/company-images/파일이름 으로 요청하면 company-images 폴더에서 꺼내 준다
        registry.addResourceHandler("/api/company-images/**")
                .addResourceLocations(location.endsWith("/") ? location : location + "/");
    }
}
