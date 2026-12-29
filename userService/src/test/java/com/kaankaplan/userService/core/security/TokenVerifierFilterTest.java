package com.kaankaplan.userService.core.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Checks that only login tokens signed with our own key are accepted. */
class TokenVerifierFilterTest {

    private static final String OUR_KEY = "our-key-our-key-our-key-our-key-our-key-our-key-our-key-our-key";
    private static final String OTHER_KEY = "other-key-other-key-other-key-other-key-other-key-other-key-other";

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void acceptsATokenSignedWithOurKey() throws Exception {
        sendRequestWithToken(adminTokenSignedWith(OUR_KEY));

        Authentication login = SecurityContextHolder.getContext().getAuthentication();
        assertThat(login.getName()).isEqualTo("anna@example.com");
        assertThat(login.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
    }

    @Test
    void rejectsATokenSignedWithAnotherKey() {
        assertThatThrownBy(() -> sendRequestWithToken(adminTokenSignedWith(OTHER_KEY)))
                .isInstanceOf(RuntimeException.class);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private String adminTokenSignedWith(String key) {
        JwtProviderServiceImpl provider = new JwtProviderServiceImpl();
        ReflectionTestUtils.setField(provider, "key", key);
        return provider.generateToken(new UsernamePasswordAuthenticationToken(
                "anna@example.com", null, AuthorityUtils.createAuthorityList("ADMIN")));
    }

    private void sendRequestWithToken(String token) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        new TokenVerifierFilter(OUR_KEY).doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
    }
}
