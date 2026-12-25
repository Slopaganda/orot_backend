package com.slop.orot.domain.statistics.controller;

import com.slop.orot.domain.auth.support.SocialLoginHandler;
import com.slop.orot.domain.auth.support.SocialUserService;
import com.slop.orot.domain.statistics.dto.EvaluationCounts;
import com.slop.orot.domain.statistics.dto.HistoryPeriod;
import com.slop.orot.domain.statistics.dto.StatisticsHistoryResponse;
import com.slop.orot.domain.statistics.dto.StatisticsResponse;
import com.slop.orot.domain.statistics.service.StatisticsQueryService;
import com.slop.orot.domain.statistics.service.GrowthSummaryService;
import com.slop.orot.global.config.SecurityConfig;
import com.slop.orot.global.exception.GlobalExceptionHandler;
import com.slop.orot.global.exception.SecurityExceptionHandler;
import com.slop.orot.global.jwt.JwtAuthenticationFilter;
import com.slop.orot.global.jwt.JwtProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StatisticsController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, SecurityExceptionHandler.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "cors.allowed-origins=http://localhost:5173")
class StatisticsControllerTest {

    private static final String PATH = "/api/users/me/statistics";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 23, 12, 0);

    @Autowired private MockMvc mockMvc;
    @MockitoBean private StatisticsQueryService queryService;
    @MockitoBean private GrowthSummaryService growthSummaryService;
    @MockitoBean private JwtProvider jwtProvider;
    @MockitoBean private SocialUserService socialUserService;
    @MockitoBean private SocialLoginHandler socialLoginHandler;

    @ParameterizedTest
    @ValueSource(strings = {"", "/history"})
    void 인증이_없으면_401(String suffix) throws Exception {
        mockMvc.perform(get(PATH + suffix)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        verifyNoInteractions(queryService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"COMPANY", "ADMIN"})
    void 참여자_이외의_역할은_403(String role) throws Exception {
        mockMvc.perform(get(PATH).with(login(role))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        verifyNoInteractions(queryService);
    }

    @Test
    void 요청의_사용자ID가_아닌_인증된_회원ID를_서비스에_전달한다() throws Exception {
        given(queryService.getCurrent(701L)).willReturn(new StatisticsResponse(NOW, null,
                new EvaluationCounts(0, 0, 0, 0), null, 0, List.of()));

        mockMvc.perform(get(PATH).param("userId", "999").param("memberId", "999").with(login("USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.evaluationCounts.evaluatedCount").value(0));

        verify(queryService).getCurrent(701L);
    }

    @Test
    void 기간을_생략하면_월간으로_조회한다() throws Exception {
        given(queryService.getHistory(701L, HistoryPeriod.MONTH)).willReturn(
                new StatisticsHistoryResponse(HistoryPeriod.MONTH, NOW, NOW.minusMonths(1), List.of(), List.of()));

        mockMvc.perform(get(PATH + "/history").with(login("USER"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("MONTH"));

        verify(queryService).getHistory(701L, HistoryPeriod.MONTH);
    }

    @Test
    void 주간을_명시하면_주간으로_조회한다() throws Exception {
        given(queryService.getHistory(701L, HistoryPeriod.WEEK)).willReturn(
                new StatisticsHistoryResponse(HistoryPeriod.WEEK, NOW, NOW.minusWeeks(1), List.of(), List.of()));

        mockMvc.perform(get(PATH + "/history").param("period", "WEEK").with(login("USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.period").value("WEEK"));
    }

    @Test
    void 지원하지_않는_기간은_공통_400_응답이다() throws Exception {
        mockMvc.perform(get(PATH + "/history").param("period", "YEAR").with(login("USER")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        verifyNoInteractions(queryService);
    }

    private RequestPostProcessor login(String role) {
        return authentication(UsernamePasswordAuthenticationToken.authenticated(701L, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
