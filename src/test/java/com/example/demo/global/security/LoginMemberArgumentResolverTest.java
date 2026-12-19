package com.example.demo.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.exception.auth.AuthErrorCode;
import com.example.demo.global.exception.BusinessException;
import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

class LoginMemberArgumentResolverTest {

    private final LoginMemberArgumentResolver resolver = new LoginMemberArgumentResolver();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void LoginMember가_붙은_Long_파라미터만_지원한다() throws Exception {
        assertThat(resolver.supportsParameter(parameter("handle", 0))).isTrue();
        assertThat(resolver.supportsParameter(parameter("handle", 1))).isFalse();
        assertThat(resolver.supportsParameter(parameter("wrongType", 0))).isFalse();
    }

    @Test
    void SecurityContext의_memberId를_꺼낸다() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(42L, null, List.of()));

        assertThat(resolver.resolveArgument(parameter("handle", 0), null, null, null)).isEqualTo(42L);
    }

    @Test
    void 인증_정보가_없으면_A004() {
        assertUnauthorized();
    }

    @Test
    void 익명_인증이면_A004() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertUnauthorized();
    }

    private void assertUnauthorized() {
        assertThatThrownBy(() -> resolver.resolveArgument(parameter("handle", 0), null, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(AuthErrorCode.UNAUTHORIZED);
    }

    private MethodParameter parameter(String methodName, int index) throws NoSuchMethodException {
        Method method = methodName.equals("handle")
                ? Handlers.class.getDeclaredMethod("handle", Long.class, Long.class)
                : Handlers.class.getDeclaredMethod("wrongType", String.class);
        return new MethodParameter(method, index);
    }

    @SuppressWarnings("unused")
    private static class Handlers {

        void handle(@LoginMember Long memberId, Long other) {
        }

        void wrongType(@LoginMember String memberId) {
        }
    }
}
