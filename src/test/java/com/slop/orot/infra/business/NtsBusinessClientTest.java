package com.slop.orot.infra.business;

import com.slop.orot.domain.auth.dto.BusinessVerificationRequest;
import com.slop.orot.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class NtsBusinessClientTest {
    private MockRestServiceServer server;
    private NtsBusinessClient client;
    private final BusinessVerificationRequest request = new BusinessVerificationRequest(
            "test@example.com", "token", " 테스트기업 ", "1234567891", " 대표자 ", LocalDate.of(2020, 1, 1));

    @BeforeEach
    void setUp() {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new NtsBusinessClient("test+key/=", builder.build());
    }

    private void respond(String json) {
        server.expect(requestTo("https://api.odcloud.kr/api/nts-businessman/v1/validate?serviceKey=test%2Bkey%2F%3D"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("\"start_dt\":\"20200101\"")))
                .andExpect(content().string(containsString("\"p_nm\":\"대표자\"")))
                .andExpect(content().string(containsString("\"b_nm\":\"테스트기업\"")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    @Test
    void acceptsMatchedActiveBusinessAndUnknownResponseFields() {
        respond("""
                {"status_code":"OK","request_cnt":1,"data":[{"b_no":"1234567891","valid":"01",
                "request_param":{},"status":{"b_stt_cd":"01","tax_type":"일반과세자"}}]}
                """);
        assertThatCode(() -> client.verify(request)).doesNotThrowAnyException();
        server.verify();
    }

    @Test
    void rejectsUnmatchedBusiness() {
        respond("""
                {"status_code":"OK","data":[{"b_no":"1234567891","valid":"02","valid_msg":"확인할 수 없습니다"}]}
                """);
        assertThatThrownBy(() -> client.verify(request)).extracting("errorCode")
                .isEqualTo(ErrorCode.BUSINESS_INFORMATION_MISMATCH);
    }

    @ParameterizedTest
    @ValueSource(strings = {"02", "03"})
    void rejectsSuspendedOrClosedBusiness(String status) {
        respond("""
                {"status_code":"OK","data":[{"b_no":"1234567891","valid":"01","status":{"b_stt_cd":"%s"}}]}
                """.formatted(status));
        assertThatThrownBy(() -> client.verify(request)).extracting("errorCode").isEqualTo(ErrorCode.BUSINESS_NOT_ACTIVE);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}", "null", "{\"status_code\":\"OK\",\"data\":[]}",
            "{\"status_code\":\"ERROR\",\"data\":[]}",
            "{\"status_code\":\"OK\",\"data\":[null]}",
            "{\"status_code\":\"OK\",\"data\":[{\"b_no\":\"9999999999\",\"valid\":\"01\"}]}",
            "{\"status_code\":\"OK\",\"data\":[{\"b_no\":\"1234567891\",\"valid\":\"01\"}]}"
    })
    void malformedOrIncompleteResponseNeverPasses(String json) {
        respond(json);
        assertThatThrownBy(() -> client.verify(request)).extracting("errorCode")
                .isEqualTo(ErrorCode.BUSINESS_VERIFICATION_UNAVAILABLE);
    }

    @Test
    void missingKeyFailsWithoutNetworkRequest() {
        var unconfigured = new NtsBusinessClient("", RestClient.builder().build());
        assertThatThrownBy(() -> unconfigured.verify(request)).extracting("errorCode")
                .isEqualTo(ErrorCode.BUSINESS_VERIFICATION_UNAVAILABLE);
        server.verify();
    }

    @Test
    void upstreamFailureDoesNotExposeKeyOrAcceptBusiness() {
        server.expect(anything()).andRespond(withServerError());
        assertThatThrownBy(() -> client.verify(request)).extracting("errorCode")
                .isEqualTo(ErrorCode.BUSINESS_VERIFICATION_UNAVAILABLE);
    }
}
