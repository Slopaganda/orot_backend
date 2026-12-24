package com.slop.orot.domain.headhunt.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ContactMaskerTest {

    private final ContactMasker masker = new ContactMasker();

    @ParameterizedTest
    @DisplayName("이메일은 조금 바꿔 적어도 가린다")
    @ValueSource(strings = {
            "user@example.com",
            "first.last+tag@mail.example.co.kr",
            "user @ example.com",
            "user (at) example.com",
            "user[at]example[dot]com",
            "user골뱅이example.com",
            "user 골뱅이 example 점 com",
            "ｕｓｅｒ＠ｅｘａｍｐｌｅ．ｃｏｍ",
            "user\\@example.com",
            "user**@**example.com",
            "user﹫example。com",
            "user&#64;example.com",
            "user&commat;example&period;com",
            "user\u200B@exam\u200Bple.com",
            "user @example.com",
            "user(@)example.com",
            "user[@]example[.]com",
            "user at example dot com",
            "user123@gmail",
            "user123@네이버",
            "user123 골뱅이 네이버",
            "USER@EXAMPLE.INFO",
            "git@example.com",
            "git@digit.example.com"
    })
    void maskEmail(String email) {
        assertThat(masker.mask("연락은 " + email + " 으로 주세요.")).isEqualTo("연락은 [가림] 으로 주세요.");
    }

    @ParameterizedTest
    @DisplayName("휴대폰 번호는 조금 바꿔 적어도 가린다")
    @ValueSource(strings = {
            "010-1234-5678",
            "01012345678",
            "010 1234 5678",
            "010 - 1234 - 5678",
            "010.1234.5678",
            "010/1234/5678",
            "010-12-34-56-78",
            "+82 10-1234-5678",
            "+82)10-1234-5678",
            "０１０－１２３４－５６７８",
            "011-123-4567",
            "010–1234–5678",
            "010—1234—5678",
            "010ㅡ1234ㅡ5678",
            "010&nbsp;1234&nbsp;5678",
            "+82 (0)10-1234-5678",
            "0082-10-1234-5678",
            "010,1234,5678",
            "010:1234:5678"
    })
    void maskPhone(String phone) {
        assertThat(masker.mask("번호는 " + phone + " 입니다.")).isEqualTo("번호는 [가림] 입니다.");
    }

    @ParameterizedTest
    @DisplayName("유선 전화와 인터넷 전화도 가린다")
    @ValueSource(strings = {
            "02-123-4567",
            "02-1234-5678",
            "02)123-4567",
            "02 1234 5678",
            "02.1234.5678",
            "031-123-4567",
            "031 - 123 - 4567",
            "064–123–4567",
            "070-1234-5678",
            "0507-1234-5678",
            "+82-2-123-4567",
            "+82 (0)31-123-4567"
    })
    void maskLandline(String phone) {
        assertThat(masker.mask("번호는 " + phone + " 입니다.")).isEqualTo("번호는 [가림] 입니다.");
    }

    @ParameterizedTest
    @DisplayName("메신저와 SNS 주소, 아이디를 가린다")
    @ValueSource(strings = {
            "https://open.kakao.com/o/sAbCd12",
            "open.kakao.com/me/dev",
            "https://pf.kakao.com/_abcd",
            "https://www.instagram.com/dev.user/",
            "instagram.com/dev_user?igsh=abc%3D",
            "Instagram.com/i.am.dev",
            "instagram 점 com/dev_user",
            "https://t.me/dev_user",
            "https://line.me/ti/p/~dev",
            "https://lin.ee/abcd",
            "https://discord.gg/abcd",
            "https://discord.com/invite/abcd",
            "https://m.facebook.com/dev.user",
            "https://twitter.com/dev_user",
            "https://x.com/dev_user",
            "x.com/dev_user?s=20",
            "https://x.com/dev_user/status/123456",
            "https://www.linkedin.com/in/dev-user-123/",
            "https://kr.linkedin.com/in/dev-user",
            "https://www.linkedin.com/in/홍길동-123",
            "https://fb.me/dev.user",
            "https://linktr.ee/dev_user",
            "https://litt.ly/dev_user",
            "https://www.youtube.com/@dev_user"
    })
    void maskLink(String link) {
        assertThat(masker.mask("연락은 " + link + " 으로 주세요.")).isEqualTo("연락은 [가림] 으로 주세요.");
        assertThat(masker.mask("[프로필](" + link + ")로")).isEqualTo("[프로필]([가림])로");
    }

    @ParameterizedTest
    @DisplayName("메신저 이름과 함께 적은 아이디를 가린다")
    @ValueSource(strings = {
            "카톡 아이디 user123",
            "카카오톡 ID: dev_user01",
            "카톡 아이디는 user123",
            "인스타 @dev_user",
            "인스타그램 계정 @dev.user",
            "텔레그램: @dev_user",
            "카톡: user123",
            "카톡 : user123",
            "카톡 user123",
            "카톡: dev_user",
            "카톡 아이디 dev_user",
            "카톡ID: dev.user",
            "카카오 아이디 user123",
            "kakao id: user123",
            "KakaoTalk ID user123",
            "라인 아이디 user123",
            "인스타: dev_user",
            "디스코드: user#1234",
            "Discord ID user123",
            "telegram @dev_user",
            "Instagram: @dev_user",
            "텔레그램 아이디 dev_user",
            "인스타그램 아이디: dev_user",
            "라인 아이디는 dev_user"
    })
    void maskMessengerId(String id) {
        assertThat(masker.mask("연락은 " + id + " 으로 주세요.")).isEqualTo("연락은 [가림] 으로 주세요.");
    }

    @Test
    @DisplayName("강조 표시나 괄호로 감싼 아이디도 가린다")
    void maskMessengerIdInMark() {
        assertThat(masker.mask("**카톡**: user123")).isEqualTo("**[가림]");
        assertThat(masker.mask("카톡(user123)으로 주세요.")).isEqualTo("[가림])으로 주세요.");
    }

    @ParameterizedTest
    @DisplayName("개발할 때 쓰는 주소와 문서, 숫자는 그대로 둔다")
    @ValueSource(strings = {
            "https://github.com/spring-projects/spring-boot/issues/123",
            "https://docs.spring.io/spring-boot/reference/web/index.html",
            "https://developers.kakao.com/docs/latest/ko/kakaologin/rest-api",
            "https://kauth.kakao.com/oauth/authorize?client_id=abc",
            "https://kapi.kakao.com/v2/user/me",
            "https://api.instagram.com/oauth/access_token",
            "https://www.instagram.com/oauth/authorize?client_id=123",
            "https://graph.facebook.com/v19.0/me",
            "https://www.facebook.com/v19.0/dialog/oauth",
            "https://www.facebook.com/sharer/sharer.php?u=https://example.com",
            "https://developers.facebook.com/docs/graph-api",
            "https://twitter.com/intent/tweet?text=hi",
            "https://x.com/i/oauth2/authorize, https://x.com/api/orders/1, https://x.com/images/a.png",
            "https://netflix.com/title, https://dropbox.com/home",
            "https://api.telegram.org/bot123/sendMessage",
            "https://discord.com/developers/docs/intro",
            "https://discord.com/api/webhooks/123/abc",
            "https://www.linkedin.com/oauth/v2/authorization",
            "https://api.line.me/oauth2/v2.1/token",
            "https://example.com/users/me/orders, https://about.me.example.com/a",
            "const format.me = 1; import.me/path",
            "카카오톡 ID token을 검증하고, 인스타그램 API로 게시물을 읽습니다.",
            "카카오톡 아이디 컬럼은 kakao_id로 둡니다.",
            "인스타그램처럼 @Transactional을 붙인 서비스",
            "2026-02-1234, 2026.02.123.4567, 02-28-2026",
            "주문 번호 A-02-1234-5678, 02-1234-5678-90",
            "| 02 | 100 | 2000 |\n02,1000,2000\n02\t1000\t2000",
            "02. 1000 2000 순서로 처리",
            "550e8400-e29b-41d4-a716-446655440000",
            "192.168.02.123.4567, 0212345678",
            "0.02 1234 5678"
    })
    void keepDevelopment(String text) {
        assertThat(masker.mask(text)).isEqualTo(text);
    }

    @ParameterizedTest
    @DisplayName("풀이에 흔한 숫자와 코드는 그대로 둔다")
    @ValueSource(strings = {
            "응답 시간은 1,240ms에서 640ms로 줄었습니다.",
            "2026-12-24 10:30:00 배포, 주문 번호 20261224000123",
            "public class A {\n    @Autowired\n    private B b;\n}",
            "app = Flask()\n@app.route('/orders')\ndef orders(): pass",
            "npm install @tanstack/react-query@5.90.2",
            "총점 100점 만점에 87점, 평균 92.5점",
            "https://example.com/docs/010",
            "[010, 1200, 3400] 순서로 정렬, 코드 10.10.1234.5678",
            "개발자 👨‍💻 입니다"
    })
    void keepOthers(String text) {
        assertThat(masker.mask(text)).isEqualTo(text);
    }

    @ParameterizedTest
    @DisplayName("@가 들어간 코드와 예시 주소를 이메일로 잘못 가리지 않는다")
    @ValueSource(strings = {
            "<button @click.prevent=\"save\">저장</button>",
            "<form @submit.prevent=\"onSubmit\"><input @keyup.enter=\"search\">",
            "FastAPI @app.get(\"/users\"), @app.post(\"/items\")",
            "예외 처리는 Flask `@app.errorhandler(404)`로 합니다.",
            "Celery @celery.app.task, Flask @bp.app_template_filter",
            "scores = q @ k.transpose(-2, -1)",
            "out = X @ self.net(x), z = Q@K.transpose(0, 1)",
            "Spring @Transactional. REQUIRES_NEW를 씁니다.",
            "this@MainActivity.startActivity(intent), this@MainActivity.binding.root",
            "git clone git@github.com:org/repo.git",
            "git@git.example.com:org/repo.git, git@code.example.com:org/repo.git",
            "npm install axios@1.0.0-beta.rc @socket.io/redis-adapter",
            "<img src=\"logo@2x.png\">, url(bg@3x.webp)",
            "systemctl restart app@worker.service",
            "보낸 주소가 user@partner.example입니다. USER@PARTNER.EXAMPLE",
            "Telegram @app.post(\"/webhook\")",
            "비율은 0.0166666667, 오차는 0.0191234567",
            "0.0152  0.0164  0.0160  0.0196, 0.01645-0.01702"
    })
    void keepCode(String text) {
        assertThat(masker.mask(text)).isEqualTo(text);
    }

    @ParameterizedTest
    @DisplayName("메신저 이름이 나와도 아이디가 아닌 개발 글은 그대로 둔다")
    @ValueSource(strings = {
            "카카오톡: OAuth2, 카카오 OAuth2 로그인",
            "카카오톡: webhook, 카카오톡 ID: string",
            "카카오톡 아이디(kakao_id) 컬럼, kakaoId: user123, kakao_id: int64",
            "카카오톡 100ms 이내 발송, 카카오톡 http2 연결",
            "카카오톡(kakaotalk) 알림과 디스코드 webhook",
            "카카오 계정 1000개로 부하 테스트",
            "디스코드: 25MB, 텔레그램: 4096자",
            "인스타그램: graph API v19.0",
            "온라인 아이디 user1234, 파이프라인 ID: build1234",
            "텔레그램 아이디 chat_id 컬럼, 라인 아이디 token 검증, 카톡 user2_id 필드",
            "알림 채널: 이메일, 카톡, 문자"
    })
    void keepMessengerWord(String text) {
        assertThat(masker.mask(text)).isEqualTo(text);
    }

    @Test
    @DisplayName("한 글에 여러 개가 있으면 모두 가린다")
    void maskAll() {
        assertThat(masker.mask("a@b.com, 010-1234-5678\nc@d.kr")).isEqualTo("[가림], [가림]\n[가림]");
        assertThat(masker.mask(null)).isNull();
        assertThat(masker.mask("")).isEmpty();
    }

    @Test
    @Timeout(5)
    @DisplayName("이메일이나 번호가 될 듯 말 듯한 긴 글도 금방 끝난다")
    void maskLongText() {
        masker.mask("a".repeat(100_000));
        masker.mask("a@".repeat(50_000));
        masker.mask("a@b.".repeat(25_000));
        masker.mask("010-".repeat(25_000));
        masker.mask("a" + " ".repeat(100_000) + "@");
        masker.mask("instagram.com/".repeat(10_000));
        masker.mask("https://t.me/" + ".".repeat(100_000));
        masker.mask("instagram" + " ".repeat(100_000));
        masker.mask("02-".repeat(30_000));
        masker.mask("카톡 아이디 " + "a".repeat(100_000));
        masker.mask("카톡: ".repeat(25_000));
        masker.mask("a 골뱅이 a 점 ".repeat(10_000));
    }
}
