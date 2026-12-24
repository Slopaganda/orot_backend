package com.slop.orot.infra.business;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.slop.orot.domain.auth.dto.BusinessVerificationRequest;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class NtsBusinessClient {

    private final String serviceKey;
    private final RestClient restClient;

    @Autowired
    public NtsBusinessClient(@Value("${business-verification.service-key:}") String serviceKey) {
        this(serviceKey, createClient());
    }

    NtsBusinessClient(String serviceKey, RestClient restClient) {
        this.serviceKey = serviceKey;
        this.restClient = restClient;
    }

    private static RestClient createClient() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().requestFactory(factory).build();
    }

    public void verify(BusinessVerificationRequest request) {
        if (serviceKey == null || serviceKey.isBlank()) {
            throw new BusinessException(ErrorCode.BUSINESS_VERIFICATION_UNAVAILABLE);
        }

        // 공공데이터포털의 디코딩 인증키를 한 번만 인코딩한다. 키와 대표자 정보는 로깅하지 않는다.
        URI uri = UriComponentsBuilder.fromUriString("https://api.odcloud.kr/api/nts-businessman/v1/validate")
                .queryParam("serviceKey", "{key}").encode().buildAndExpand(serviceKey).toUri();
        Map<String, Object> body = Map.of("businesses", List.of(Map.of(
                "b_no", request.businessNumber(),
                "start_dt", request.openingDate().format(DateTimeFormatter.BASIC_ISO_DATE),
                "p_nm", request.representativeName().trim(),
                "b_nm", request.companyName().trim()
        )));

        ValidationResponse response;
        try {
            response = restClient.post().uri(uri).contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON).body(body).retrieve().body(ValidationResponse.class);
        } catch (RestClientException e) {
            log.warn("사업자 진위확인 요청 실패: {}", e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.BUSINESS_VERIFICATION_UNAVAILABLE);
        }

        if (response == null || !"OK".equals(response.statusCode())
                || response.data() == null || response.data().size() != 1) {
            throw new BusinessException(ErrorCode.BUSINESS_VERIFICATION_UNAVAILABLE);
        }
        ValidationResult result = response.data().getFirst();
        if (result == null || !request.businessNumber().equals(result.businessNumber())) {
            throw new BusinessException(ErrorCode.BUSINESS_VERIFICATION_UNAVAILABLE);
        }
        if ("02".equals(result.valid())) {
            throw new BusinessException(ErrorCode.BUSINESS_INFORMATION_MISMATCH);
        }
        if (!"01".equals(result.valid()) || result.status() == null) {
            throw new BusinessException(ErrorCode.BUSINESS_VERIFICATION_UNAVAILABLE);
        }
        String status = result.status().businessStatusCode();
        if ("02".equals(status) || "03".equals(status)) {
            throw new BusinessException(ErrorCode.BUSINESS_NOT_ACTIVE);
        }
        if (!"01".equals(status)) {
            throw new BusinessException(ErrorCode.BUSINESS_VERIFICATION_UNAVAILABLE);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ValidationResponse(@JsonProperty("status_code") String statusCode, List<ValidationResult> data) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ValidationResult(@JsonProperty("b_no") String businessNumber, String valid, BusinessStatus status) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record BusinessStatus(@JsonProperty("b_stt_cd") String businessStatusCode) { }
}
