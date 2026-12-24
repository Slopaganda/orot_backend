package com.slop.orot.domain.headhunt.support;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

// 구직자가 수락하기 전에 기업이 연락처를 알 수 없도록 글 속의 이메일, 전화번호, 메신저와 SNS 주소를 가린다.
// 제출 전 검사(PrivacyChecker)는 본인에게 알려 주는 용도라 보통의 표기만 찾는다. 여기서는 'abc (at) gmail.com',
// '010 - 1234 - 5678', 전각 문자처럼 조금 바꿔 적은 것까지 찾는다.
@Component
public class ContactMasker {

    private static final String MASK = "[가림]";

    // 화면에 보이지 않는 글자. 이메일 사이에 넣으면 검사를 피할 수 있어 지운다. 이모지를 잇는 글자(U+200D)는 영문이나 숫자 뒤에서만 지운다
    private static final Pattern INVISIBLE =
            Pattern.compile("[\\u200B\\u200C\\u2060\\uFEFF\\u00AD]|(?<=[!-~])\\u200D");

    // Markdown의 역슬래시와 강조 표시, 빈칸. 줄은 넘지 않는다
    private static final String GAP = "[ \\t\\\\*_`~]{0,4}";
    private static final String AT =
            "(?:[@\uFE6B]|&#0{0,4}64;|&#[xX]0{0,4}40;|&commat;|[(\\[{] ?(?:@|at|AT|골뱅이) ?[)\\]}]|골뱅이)";
    private static final String DOT =
            "(?:[.\u3002]|&#0{0,4}46;|&#[xX]0{0,4}2[eE];|&period;|[(\\[{] ?(?:\\.|dot|DOT|점|닷) ?[)\\]}]|점|닷)";
    // 이메일에 흔한 주소의 끝부분
    private static final String TLD = "(?i:com|net|org|edu|kr|io|dev|me|app|ai|co)";

    // 앞부분은 시작 위치마다 다시 읽지 않도록 이어진 글자의 처음에서만 찾고, 되돌아가지 않게(++) 읽는다
    private static final String LOCAL = "(?<![A-Za-z0-9._%+-])[A-Za-z0-9._%+-]++";

    // git@github.com, git@내주소:org/repo 같은 저장소 주소
    private static final String GIT = "git@(?:(?:[\\w./-]*[./])?(?:git|bitbucket)|[\\w.-]*:\\w)";

    // 붙여 쓴 이메일. icon@2x.png, q@k.transpose() 같은 코드와 예시용 주소(.example)는 그대로 둔다
    private static final Pattern EMAIL = Pattern.compile(
            "(?!this@|" + GIT + ")" + LOCAL + "@(?!\\dx\\.|\\d+\\.\\d)"
                    + "[A-Za-z0-9-]++(?:\\.[A-Za-z0-9-]++){0,4}\\.(?:" + TLD + "(?![A-Za-z])"
                    + "|(?!(?i:example|test|invalid|local|internal|service)(?![A-Za-z]))(?:[a-z]{2,}+|[A-Z]{2,}+)(?![\\w(-]|\\.\\w))");

    // 빈칸을 넣거나 @를 글자로 바꾼 이메일. @click.prevent, @app.get() 같은 코드를 가리지 않도록 흔한 주소로 끝날 때만 찾는다
    private static final Pattern CHANGED_EMAIL = Pattern.compile(
            "(?!" + GIT + ")" + LOCAL + "(?:" + GAP + AT + GAP + "[A-Za-z0-9-]++"
                    + "(?:" + GAP + DOT + GAP + "[A-Za-z0-9-]++){0,4}" + GAP + DOT + GAP + TLD + "(?![./]?\\w|\\([^가-힣])"
                    // 'abc at gmail dot com'
                    + "| (?i:at) [A-Za-z0-9-]++ (?i:dot) " + TLD + "(?!\\w)"
                    // 'abc123@네이버'
                    + "|(?:@| ?골뱅이 ?)(?:네이버|지메일|한메일|네이트|카카오"
                    + "|(?i:naver|gmail|hanmail|daum|nate|kakao|icloud|outlook)(?![-./]?\\w)))");

    // 숫자 사이의 기호. 자동으로 바뀌는 긴 줄표(–, —)와 줄표 대신 쓰는 'ㅡ', HTML 빈칸과 줄표도 찾는다
    private static final String PHONE_GAP =
            "(?:[-./· \\t()~_*\\\\\u2010-\u2015\u2212\u3161]|&nbsp;|&#0{0,4}45;){0,3}";

    // 010, +82 10으로 시작하고 숫자가 7~8개 더 이어지는 번호. 0.0166666667 같은 소수와 소수를 적은 표는 그대로 둔다
    private static final Pattern PHONE = Pattern.compile(
            "(?<!\\d|0\\.)(?:(?:\\+|00)?82" + PHONE_GAP + "(?:0\\)?)?|0)1[016789](?:"
                    + "(?:" + PHONE_GAP + "\\d){7,8}(?!\\d)"
                    // 쉼표와 쌍점은 숫자 목록에도 흔해서 '010,1234,5678'처럼 붙여 적은 것만 찾는다
                    + "|[,:]\\d{4}[,:]\\d{4}(?![,:]?\\d))");

    // 유선 전화와 070, 050 번호. 날짜나 표의 숫자를 가리지 않도록 지역번호로 시작하고 자리마다 끊어 적은 것만 찾는다
    private static final String AREA = "(?:2|3[1-3]|4[1-4]|5[1-5]|6[1-4]|70|50\\d?)";
    private static final String DASH = " ?[-~\u2010-\u2015\u2212\u3161] ?";
    private static final Pattern LANDLINE = Pattern.compile(
            "(?<![A-Za-z0-9])(?<![A-Za-z0-9]-)(?<!\\d[./])"
                    + "(?:(?:\\+|00)82[-. ()]{0,3}(?:0\\)?)?|0)" + AREA
                    + "(?:" + DASH + "|\\) ?|[. ])\\d{3,4}(?:" + DASH + "|[. ])\\d{4}(?![-.]?\\d)");

    // 사람에게 바로 이어지는 메신저와 SNS 주소. api.instagram.com처럼 앞에 다른 이름이 붙은 개발용 주소는 찾지 않는다
    private static final String LINK_DOT = "(?:" + GAP + DOT + GAP + ")";
    private static final Pattern LINK = Pattern.compile(
            "(?i)(?<![A-Za-z0-9._-])(?:https?://)?(?:(?:www|m)\\.)?(?:"
                    + "(?:open|pf|qr)" + LINK_DOT + "kakao" + LINK_DOT + "com/"
                    + "|(?:t|telegram|wa|line|m|fb)" + LINK_DOT + "me/|(?:lin|linktr)" + LINK_DOT + "ee/|litt" + LINK_DOT + "ly/"
                    + "|discord" + LINK_DOT + "gg/"
                    + "|discord(?:app)?" + LINK_DOT + "com/(?:invite|users)/"
                    + "|(?:tiktok|youtube)" + LINK_DOT + "com/@"
                    // 로그인, 공유, 문서처럼 개발할 때 쓰는 경로는 그대로 둔다
                    + "|(?:instagram|facebook|fb|twitter|threads)" + LINK_DOT + "(?:com|net)/"
                    + "(?!(?:oauth2?|v\\d[\\d.]*|dialog|login|sharer?|share|intent|i|tr|plugins|docs|help|developers?"
                    + "|business|explore|accounts|api|graphql|search|hashtag|legal|privacy|policies)(?![A-Za-z0-9_.-]))"
                    + ")[A-Za-z0-9_.~%/?&=#@:+-]*[A-Za-z0-9_/]"
                    // x.com은 예시 주소로도 많이 써서, 'x.com/아이디' 모양과 그 사람의 글 주소만 찾는다
                    + "|(?i)(?<![A-Za-z0-9._-])(?:https?://)?(?:(?:www|m)\\.)?x\\.com/(?!(?:i|api|docs|home|search|intent|login)\\b)"
                    + "[A-Za-z0-9_]{2,15}+(?:/status/\\d++)?(?:\\?[A-Za-z0-9_=&%-]*+)?/?(?![A-Za-z0-9_/-]|\\.[A-Za-z0-9])");

    // 링크드인 주소에는 나라 이름(kr.)이 붙거나 한글 이름이 들어가기도 한다
    private static final Pattern LINKEDIN = Pattern.compile(
            "(?i)(?<![A-Za-z0-9._-])(?:https?://)?(?:[a-z]{1,3}\\.)?linkedin" + LINK_DOT + "com/in/"
                    + "[가-힣A-Za-z0-9_.~%/?&=#-]*[가-힣A-Za-z0-9_/]");

    // 영어 이름은 코드에서 변수 이름으로도 써서 따로 둔다
    private static final String MESSENGER = "(?:카카오톡|카톡|인스타그램|인스타|텔레그램|디스코드|(?<![a-z])insta)";
    private static final String MESSENGER_EN = "(?<![a-z])(?:kakao ?talk|instagram|telegram|discord)";
    private static final String ID_WORD = GAP + "(?:아이디|계정|id)(?:은|는|가)?";
    private static final String COLON = GAP + "[:=(]" + GAP;
    private static final String COLON_OR_GAP = GAP + "[:=(]?" + GAP;

    // '인스타 @abc', 'telegram: @abc'처럼 @로 시작하는 아이디
    private static final Pattern MESSENGER_AT = Pattern.compile(
            "(?i)(?:" + MESSENGER + "|" + MESSENGER_EN + ")(?:" + ID_WORD + ")?" + COLON_OR_GAP + "@[a-z0-9_.]{3,}+(?!\\()");

    // '카톡: abc123', '카카오 아이디 abc123'처럼 숫자가 있는 아이디. OAuth2, v2 같은 개발 낱말과 짧은 숫자는 그대로 둔다
    private static final Pattern MESSENGER_ID = Pattern.compile(
            "(?i)(?:" + MESSENGER + COLON + "(?=[a-z])"
                    + "|(?:(?:" + MESSENGER + "|카카오)" + ID_WORD + "|(?<![가-힣])라인 ?아이디(?:은|는|가)?"
                    + "|(?:" + MESSENGER_EN + "|(?<![a-z])kakao) id)" + COLON_OR_GAP + ")"
                    + "(?!oauth|http|v\\d|\\d{1,5}(?![\\w.#-]))(?=[a-z_.#-]{0,30}\\d)[a-z0-9_.#-]{4,}+");

    // '텔레그램 아이디 abcd'처럼 숫자가 없는 아이디. 카톡과 인스타는 많이 적어서 '카톡: abcd', '카톡 abc123'도 찾는다
    private static final Pattern LOWERCASE_ID = Pattern.compile(
            "(?:(?:카카오톡|카톡|인스타)(?:(?:은|는|으로)? (?=[a-z_.-]{0,30}\\d)"
                    + "|(?i:" + ID_WORD + ")" + COLON_OR_GAP + "|" + GAP + "[:=]" + GAP + ")"
                    + "|(?:카카오|인스타그램|텔레그램|디스코드|(?<![가-힣])라인) ?아이디(?:은|는|가)?" + COLON_OR_GAP + ")"
                    // chat_id, token 같은 개발 낱말은 그대로 둔다
                    + "(?!(?:api|sdk|https?|oauth|token|push|webhook|string|long|number|bigint|varchar|kakao)(?![a-z]))"
                    + "(?![a-z0-9_]*_id(?![a-z0-9]))[a-z][a-z0-9_.-]{3,}+(?![A-Za-z0-9])");

    // 주소 안의 글자를 이메일이나 아이디로 먼저 가리지 않도록 주소부터 찾는다
    private static final List<Pattern> CONTACTS = List.of(LINK, LINKEDIN, EMAIL, CHANGED_EMAIL, PHONE, LANDLINE,
            MESSENGER_AT, MESSENGER_ID, LOWERCASE_ID);

    /**
     * 이메일, 전화번호, 메신저와 SNS 주소를 [가림]으로 바꾼다. 나머지 글은 그대로 둔다.
     *
     * @param text 기업에 보여 줄 글, null이면 null
     * @return 연락처를 가린 글
     */
    public String mask(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }

        String visible = INVISIBLE.matcher(text).replaceAll("");

        // 찾을 때만 전각 문자를 반각으로 바꾼다. 글자 수가 같아서 찾은 위치를 원문에 그대로 쓸 수 있다
        String masked = visible;
        for (Pattern pattern : CONTACTS) {
            masked = replace(masked, pattern);
        }
        return masked;
    }

    private String replace(String text, Pattern pattern) {
        var matcher = pattern.matcher(toHalfWidth(text));
        StringBuilder result = new StringBuilder();
        int written = 0;

        while (matcher.find()) {
            result.append(text, written, matcher.start()).append(MASK);
            written = matcher.end();
        }

        return result.append(text, written, text.length()).toString();
    }

    // 전각 영문, 숫자, 기호(０１０, ＠)와 전각 빈칸을 반각으로 바꾼다.
    private String toHalfWidth(String text) {
        StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\uFF01' && c <= '\uFF5E') {
                result.append((char) (c - 0xFEE0));
            } else if (c == '\u3000' || c == '\u00A0') {
                result.append(' ');
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }
}
