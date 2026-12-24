package com.slop.orot.infra.social;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

// 깃허브는 이메일을 비공개로 둘 수 있어서 이메일 목록 API를 따로 부른다
@Slf4j
@Component
public class GithubEmailClient {

    private record GithubEmail(String email, boolean primary, boolean verified) {
    }

    private final RestClient restClient;

    @Autowired
    public GithubEmailClient() {
        this(createClient());
    }

    GithubEmailClient(RestClient restClient) {
        this.restClient = restClient;
    }

    private static RestClient createClient() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().requestFactory(factory).build();
    }

    /**
     * 깃허브가 본인 확인을 마친 대표 이메일을 찾는다.
     *
     * @param accessToken 깃허브 Access Token
     * @return 대표 이메일. 없거나 조회에 실패하면 빈 값이고, 사용자가 직접 입력해 인증한다
     */
    public Optional<String> findPrimaryEmail(String accessToken) {
        try {
            List<GithubEmail> emails = restClient.get()
                    .uri("https://api.github.com/user/emails")
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() { });

            return emails == null ? Optional.empty() : emails.stream()
                    .filter(email -> email.primary() && email.verified())
                    .map(GithubEmail::email)
                    .findFirst();
        } catch (RestClientException e) {
            log.warn("깃허브 이메일 조회 실패: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }
}
