package com.slop.orot.domain.chatbot.controller;

import com.slop.orot.domain.auth.support.SocialLoginHandler;
import com.slop.orot.domain.auth.support.SocialUserService;
import com.slop.orot.domain.chatbot.dto.ChatAnswerResponse;
import com.slop.orot.domain.chatbot.dto.ChatConsultSaveRequest;
import com.slop.orot.domain.chatbot.dto.ChatConsultSaveResponse;
import com.slop.orot.domain.chatbot.dto.ChatMessageSendRequest;
import com.slop.orot.domain.chatbot.dto.ChatSessionResponse;
import com.slop.orot.domain.chatbot.service.ChatHistoryService;
import com.slop.orot.domain.chatbot.service.ChatbotService;
import com.slop.orot.domain.chatbot.support.ChatbotDocumentType;
import com.slop.orot.global.config.SecurityConfig;
import com.slop.orot.global.exception.GlobalExceptionHandler;
import com.slop.orot.global.exception.SecurityExceptionHandler;
import com.slop.orot.global.jwt.JwtAuthenticationFilter;
import com.slop.orot.global.jwt.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ChatbotController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, SecurityExceptionHandler.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "cors.allowed-origins=http://localhost:5173")
class ChatbotControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private ChatbotService chatbotService;
    @MockitoBean private ChatHistoryService chatHistoryService;
    @MockitoBean private JwtProvider jwtProvider;
    @MockitoBean private SocialUserService socialUserService;
    @MockitoBean private SocialLoginHandler socialLoginHandler;

    @Test
    @DisplayName("로그인하지 않으면 401")
    void unauthorized() throws Exception {
        mockMvc.perform(get("/api/chatbot/sessions")).andExpect(status().isUnauthorized());
        mockMvc.perform(question("{\"content\":\"질문\"}")).andExpect(status().isUnauthorized());
        verifyNoInteractions(chatbotService, chatHistoryService);
    }

    @ParameterizedTest
    @DisplayName("참여자가 아니면 403")
    @ValueSource(strings = {"COMPANY", "ADMIN"})
    void forbidden(String role) throws Exception {
        mockMvc.perform(question("{\"content\":\"질문\"}").with(login(role))).andExpect(status().isForbidden());
        verifyNoInteractions(chatbotService);
    }

    @ParameterizedTest
    @DisplayName("빈 질문은 400")
    @ValueSource(strings = {"{}", "{\"content\":\"  \"}"})
    void blankQuestion(String body) throws Exception {
        mockMvc.perform(question(body).with(login("USER"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("질문을 입력해 주세요."));
        verifyNoInteractions(chatbotService);
    }

    @Test
    @DisplayName("답변과 근거를 프론트와 정한 모양으로 내려준다")
    void answer() throws Exception {
        given(chatbotService.answer(701L, new ChatMessageSendRequest(null, "질문"))).willReturn(
                new ChatAnswerResponse(10L, 20L, "답변", List.of(
                        new ChatAnswerResponse.Source(ChatbotDocumentType.GUIDE, "제출과 취소", null),
                        new ChatAnswerResponse.Source(ChatbotDocumentType.PROBLEM, "주문 API 지연", 7L))));

        mockMvc.perform(question("{\"sessionId\":null,\"content\":\"질문\"}").with(login("USER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sessionId").value(10))
                .andExpect(jsonPath("$.messageId").value(20))
                .andExpect(jsonPath("$.content").value("답변"))
                .andExpect(jsonPath("$.sources[0].type").value("GUIDE"))
                .andExpect(jsonPath("$.sources[0].problemId").isEmpty())
                .andExpect(jsonPath("$.sources[1].problemId").value(7));
    }

    @Test
    @DisplayName("상담을 저장하면 대화방 ID를 내려준다")
    void consult() throws Exception {
        given(chatHistoryService.saveConsult(701L, new ChatConsultSaveRequest(null, List.of(
                new ChatConsultSaveRequest.Answer("화면", "프론트엔드"),
                new ChatConsultSaveRequest.Answer("서버", "DevOps"),
                new ChatConsultSaveRequest.Answer("모델", "AI"))))).willReturn(new ChatConsultSaveResponse(10L));

        mockMvc.perform(consult("""
                        {"sessionId":null,"answers":[{"content":"화면","field":"프론트엔드"},
                        {"content":"서버","field":"DevOps"},{"content":"모델","field":"AI"}]}
                        """).with(login("USER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sessionId").value(10));
    }

    @ParameterizedTest
    @DisplayName("답이 3개가 아니거나 비었거나 없는 분야면 400")
    @ValueSource(strings = {
            "{}",
            "{\"answers\":[{\"content\":\"답\",\"field\":\"AI\"}]}",
            "{\"answers\":[null,null,null]}",
            "{\"answers\":[{\"content\":\"답\",\"field\":\"AI\"},{\"content\":\"답\",\"field\":\"AI\"},{\"content\":\" \",\"field\":\"AI\"}]}",
            "{\"answers\":[{\"content\":\"답\",\"field\":\"AI\"},{\"content\":\"답\",\"field\":\"AI\"},{\"content\":\"답\"}]}",
            "{\"answers\":[{\"content\":\"답\",\"field\":\"AI\"},{\"content\":\"답\",\"field\":\"AI\"},{\"content\":\"답\",\"field\":\"게임\"}]}"
    })
    void invalidConsult(String body) throws Exception {
        mockMvc.perform(consult(body).with(login("USER"))).andExpect(status().isBadRequest());
        verifyNoInteractions(chatHistoryService);
    }

    private static MockHttpServletRequestBuilder consult(String body) {
        return post("/api/chatbot/consults").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static MockHttpServletRequestBuilder question(String body) {
        return post("/api/chatbot/messages").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static RequestPostProcessor login(String role) {
        return authentication(new UsernamePasswordAuthenticationToken(701L, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    @Test
    void renameAndDeleteAreParticipantOnly() throws Exception {
        given(chatHistoryService.rename(701L, 10L, "새 제목"))
                .willReturn(new ChatSessionResponse(10L, "새 제목", null));
        mockMvc.perform(patch("/api/chatbot/sessions/10").with(login("USER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"새 제목\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("새 제목"));
        mockMvc.perform(delete("/api/chatbot/sessions/10").with(login("USER")))
                .andExpect(status().isNoContent());
        mockMvc.perform(patch("/api/chatbot/sessions/10").with(login("USER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"  \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/chatbot/sessions/10")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/chatbot/sessions/10").with(login("COMPANY")))
                .andExpect(status().isForbidden());
    }
}
