package main.example.hisba_main.common.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class ApiKeyFilterTest {

    private static final String KEY = "test-key-123";

    private MockHttpServletResponse call(ApiKeyFilter filter, String method, String uri, String header) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        if (header != null) {
            request.addHeader(ApiKeyFilter.HEADER, header);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        return response;
    }

    @Test
    void noConfiguredKey_staysOpen() throws Exception {
        assertThat(call(new ApiKeyFilter(""), "GET", "/api/products/1", null).getStatus()).isEqualTo(200);
        assertThat(call(new ApiKeyFilter(null), "POST", "/api/check-results", null).getStatus()).isEqualTo(200);
    }

    @Test
    void configuredKey_rejectsMissingOrWrongKey() throws Exception {
        ApiKeyFilter filter = new ApiKeyFilter(KEY);

        MockHttpServletResponse missing = call(filter, "GET", "/api/products/1", null);
        MockHttpServletResponse wrong = call(filter, "GET", "/api/products/1", "nope");

        assertThat(missing.getStatus()).isEqualTo(401);
        assertThat(wrong.getStatus()).isEqualTo(401);
        assertThat(missing.getContentAsString()).contains("Unauthorized").doesNotContain(KEY);
    }

    @Test
    void configuredKey_acceptsTheRightKey() throws Exception {
        assertThat(call(new ApiKeyFilter(KEY), "GET", "/api/products/1", KEY).getStatus()).isEqualTo(200);
    }

    @Test
    void swaggerDocsAndPreflightStayReachable() throws Exception {
        ApiKeyFilter filter = new ApiKeyFilter(KEY);

        assertThat(call(filter, "GET", "/swagger-ui.html", null).getStatus()).isEqualTo(200);
        assertThat(call(filter, "GET", "/v3/api-docs", null).getStatus()).isEqualTo(200);
        assertThat(call(filter, "OPTIONS", "/api/products/1", null).getStatus()).isEqualTo(200);
    }
}
