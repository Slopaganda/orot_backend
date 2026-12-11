package com.slop.orot.domain.submission.support;

import com.slop.orot.domain.submission.entity.Submission;
import com.slop.orot.domain.submission.repository.SubmissionRepository;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * [USER-002] 기업에 보여 줄 익명 번호를 만든다.
 * 제출마다 새 번호를 무작위로 뽑으므로 같은 참여자라도 문제마다 번호가 다르고,
 * 번호에서 회원 ID나 제출 순서를 거꾸로 알아낼 수 없다.
 * 형식은 "ANON-" 뒤에 헷갈리는 글자(0, O, 1, I, L)를 뺀 대문자·숫자 8자리다. 예: ANON-7K3P9QXM
 * */
@Component
@RequiredArgsConstructor
public class AnonymousNoGenerator {

    public static final String PREFIX = "ANON-";
    static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
    static final int CODE_LENGTH = 8;
    static final int MAX_ATTEMPTS = 5;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final SubmissionRepository submissionRepository;

    /**
     * 풀이에 새 익명 번호를 붙인다. 풀이를 제출할 때(SUB-002) 한 번 호출한다.
     * 이미 번호가 있던 풀이(취소 후 다시 제출 등)도 새 번호로 바꾼다.
     *
     * @param submission 제출하는 풀이
     * @return 붙인 익명 번호
     * */
    public String issueTo(Submission submission) {
        String anonymousNo = generate();
        submission.assignAnonymousNo(anonymousNo);
        return anonymousNo;
    }

    /**
     * 다른 풀이와 겹치지 않는 익명 번호를 만든다.
     * 겹치면 다시 뽑고, 정해진 횟수 안에 못 만들면 실패한다.
     * 동시에 같은 번호가 뽑히는 경우는 DB의 UNIQUE 제약이 막는다.
     * */
    public String generate() {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String candidate = PREFIX + randomCode();
            if (!submissionRepository.existsByAnonymousNo(candidate)) {
                return candidate;
            }
        }
        throw new BusinessException(ErrorCode.ANONYMOUS_NO_GENERATION_FAILED);
    }

    private String randomCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
