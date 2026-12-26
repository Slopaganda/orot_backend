package com.slop.orot.domain.auth.support;

import com.slop.orot.domain.auth.dto.SocialEmailCodeRequest;
import com.slop.orot.domain.auth.dto.SocialProfile;
import com.slop.orot.domain.member.entity.SocialProvider;
import org.springframework.stereotype.Component;

import java.util.Map;

// 서비스마다 모양이 다른 사용자 정보를 SocialProfile로 맞춘다
@Component
public class SocialProfileMapper {

    private static final int MAX_EMAIL_LENGTH = 100;

    public SocialProfile map(SocialProvider provider, Map<String, Object> attributes) {
        return switch (provider) {
            case GOOGLE -> profile(provider, attributes.get("sub"), attributes.get("email"),
                    Boolean.TRUE.equals(attributes.get("email_verified")));
            case GITHUB -> profile(provider, attributes.get("id"),
                    attributes.get(SocialUserService.GITHUB_EMAIL), true);
            // 카카오 이메일은 콘솔에서 이메일 동의항목을 켜야 온다. 오지 않으면 직접 입력받는다.
            // 다른 카카오계정으로 넘어가 만료된 이메일도 본인이 인증번호를 받을 수 없어 오지 않은 것으로 본다
            case KAKAO -> {
                Map<?, ?> account = attributes.get("kakao_account") instanceof Map<?, ?> map ? map : Map.of();
                Object email = Boolean.TRUE.equals(account.get("is_email_valid")) ? account.get("email") : null;
                yield profile(provider, attributes.get("id"), email,
                        Boolean.TRUE.equals(account.get("is_email_verified")));
            }
            // 네이버 이메일은 본인 이메일인지 알 수 없어 인증번호로 다시 확인한다
            case NAVER -> {
                Map<?, ?> response = attributes.get("response") instanceof Map<?, ?> map ? map : Map.of();
                yield profile(provider, response.get("id"), response.get("email"), false);
            }
        };
    }

    private SocialProfile profile(SocialProvider provider, Object id, Object email, boolean emailTrusted) {
        if (id == null || id.toString().isBlank()) {
            throw new IllegalArgumentException("소셜 회원 ID가 없습니다: " + provider);
        }

        // 우리가 저장할 수 없는 이메일은 받지 않은 것으로 보고 직접 입력하게 한다
        String usableEmail = email instanceof String value && value.length() <= MAX_EMAIL_LENGTH
                && value.matches(SocialEmailCodeRequest.EMAIL_PATTERN) ? value : null;

        return new SocialProfile(provider, id.toString(), usableEmail, usableEmail != null && emailTrusted);
    }
}
