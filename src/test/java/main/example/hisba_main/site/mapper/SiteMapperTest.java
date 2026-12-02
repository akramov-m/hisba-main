package main.example.hisba_main.site.mapper;

import main.example.hisba_main.site.dto.SiteCreateRequest;
import main.example.hisba_main.site.entity.Site;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SiteMapperTest {

    private final SiteMapper mapper = new SiteMapper();

    private static SiteCreateRequest dto(String code, String name, String url, String logoUrl) {
        SiteCreateRequest dto = new SiteCreateRequest();
        dto.setCode(code);
        dto.setName(name);
        dto.setUrl(url);
        dto.setLogoUrl(logoUrl);
        return dto;
    }

    @Test
    void mapsAllFields() {
        Site site = mapper.toEntity(dto(" openshop ", " OpenShop ", "https://openshop.uz/", " https://openshop.uz/logo.svg "));

        assertThat(site.getId()).isNull();
        assertThat(site.getCode()).isEqualTo("openshop");
        assertThat(site.getName()).isEqualTo("OpenShop");
        assertThat(site.getUrl()).isEqualTo("https://openshop.uz/");
        assertThat(site.getLogoUrl()).isEqualTo("https://openshop.uz/logo.svg");
    }

    @Test
    void nameFallsBackToCode() {
        assertThat(mapper.toEntity(dto("openshop", null, null, null)).getName()).isEqualTo("openshop");
        assertThat(mapper.toEntity(dto("openshop", "  ", null, "  ")).getName()).isEqualTo("openshop");
        assertThat(mapper.toEntity(dto("openshop", "  ", null, "  ")).getLogoUrl()).isNull();
    }
}
