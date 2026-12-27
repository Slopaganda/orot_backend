package com.slop.orot.global.config;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenTelemetryLogConfig {

    // Logback은 Spring보다 먼저 켜지므로, 전송 도구를 나중에 연결해 줌
    public OpenTelemetryLogConfig(OpenTelemetry openTelemetry) {
        OpenTelemetryAppender.install(openTelemetry);
    }
}
