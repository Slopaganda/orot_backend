package com.slop.orot.domain.auth.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class SocialEmailCodeRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "user@example.com", "USER.name+tag@sub.example.co.kr", "a@b.io", "user_1@my-company.com", "user@xn--9n2bp8q.kr"
    })
    @DisplayName("정상 이메일은 받는다")
    void acceptsValidEmail(String email) {
        assertThat(isValid(email)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "user@example..com", "user@exam/ple.com", "user@.example.com", "user@example.com.", "user@-example.com",
            "user@example", ".user@example.com", "us..er@example.com", "user@@example.com", "us er@example.com",
            "usеr@example.com", "user@example.com\n"
    })
    @DisplayName("형식이 틀렸거나 ASCII가 아닌 문자가 있는 이메일은 거절한다")
    void rejectsInvalidEmail(String email) {
        assertThat(isValid(email)).isFalse();
    }

    @Test
    @DisplayName("아주 긴 값도 오류 없이 거절한다")
    void rejectsVeryLongEmail() {
        assertThat(isValid("a.".repeat(50_000) + "a@example.com")).isFalse();
        assertThat(isValid("a@" + "a.".repeat(50_000) + "com")).isFalse();
    }

    // 이메일 형식은 인증번호 요청과 확인 요청이 같이 쓴다
    private boolean isValid(String email) {
        boolean codeRequest = validator.validate(new SocialEmailCodeRequest(email)).isEmpty();
        boolean verifyRequest = validator.validate(new SocialEmailVerifyRequest(email, "123456")).isEmpty();
        assertThat(codeRequest).isEqualTo(verifyRequest);
        return codeRequest;
    }
}
