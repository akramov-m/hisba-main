package main.example.hisba_main.product.mapper;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProductNormalizationTest {

    private final ProductMapper mapper = new ProductMapper();

    @Test
    void url_ignoresSchemeWwwHostCaseFragmentAndTrailingSlash() {
        assertThat(mapper.normalizeUrl("http://WWW.idea.uz/product/123/"))
                .isEqualTo(mapper.normalizeUrl("https://idea.uz/product/123"))
                .isEqualTo("idea.uz/product/123");
        assertThat(mapper.normalizeUrl(" https://Idea.UZ/product/123#reviews ")).isEqualTo("idea.uz/product/123");
    }

    @Test
    void url_keepsPathCaseAndQuery() {
        assertThat(mapper.normalizeUrl("https://idea.uz/Product/A1/?color=red#x")).isEqualTo("idea.uz/Product/A1?color=red");
        assertThat(mapper.normalizeUrl("https://idea.uz:443/")).isEqualTo("idea.uz");
        assertThat(mapper.normalizeUrl("https://idea.uz?")).isEqualTo("idea.uz");
    }

    @Test
    void url_blankIsNull() {
        assertThat(mapper.normalizeUrl(null)).isNull();
        assertThat(mapper.normalizeUrl("  ")).isNull();
    }

    @Test
    void model_upperCaseWithoutSeparators() {
        assertThat(mapper.normalizeModel("ww70t-4020ee")).isEqualTo("WW70T4020EE");
        assertThat(mapper.normalizeModel("LUX-7001IN/LX9625")).isEqualTo("LUX7001INLX9625");
        assertThat(mapper.normalizeModel("Z10 D.S")).isEqualTo("Z10DS");
        assertThat(mapper.normalizeModel(null)).isEmpty();
    }
}
