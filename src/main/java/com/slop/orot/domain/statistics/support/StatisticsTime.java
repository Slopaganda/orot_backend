package com.slop.orot.domain.statistics.support;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;

@Component
public class StatisticsTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    public LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }
}
