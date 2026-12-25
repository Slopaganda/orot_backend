package com.slop.orot.domain.auth.support;

import com.slop.orot.domain.member.entity.SocialProvider;
import com.slop.orot.infra.social.GithubEmailClient;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

// 카카오·네이버·깃허브의 사용자 정보를 가져온다. 구글은 OIDC라서 Spring Security 기본 서비스가 처리한다
@Component
@RequiredArgsConstructor
public class SocialUserService extends DefaultOAuth2UserService {

    static final String GITHUB_EMAIL = "verified_primary_email";

    private final GithubEmailClient githubEmailClient;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) {
        OAuth2User user = super.loadUser(request);

        if (SocialProvider.from(request.getClientRegistration().getRegistrationId()) != SocialProvider.GITHUB) {
            return user;
        }

        Map<String, Object> attributes = new HashMap<>(user.getAttributes());
        githubEmailClient.findPrimaryEmail(request.getAccessToken().getTokenValue())
                .ifPresent(email -> attributes.put(GITHUB_EMAIL, email));

        return new DefaultOAuth2User(user.getAuthorities(), attributes, "id");
    }
}
