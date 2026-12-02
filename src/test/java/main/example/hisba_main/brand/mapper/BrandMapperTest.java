package main.example.hisba_main.brand.mapper;

import main.example.hisba_main.brand.entity.Brand;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BrandMapperTest {

    private final BrandMapper mapper = new BrandMapper();

    @Test
    void keepsDisplayNameAndNormalizes() {
        Brand brand = mapper.toEntity("  Zalman   Tech ", " https://openshop.uz/brands/zalman.png ");

        assertThat(brand.getId()).isNull();
        assertThat(brand.getName()).isEqualTo("Zalman Tech");
        assertThat(brand.getNormalizedName()).isEqualTo("zalman tech");
        assertThat(brand.getImageUrl()).isEqualTo("https://openshop.uz/brands/zalman.png");
    }

    @Test
    void blankImageUrlBecomesNull() {
        assertThat(mapper.toEntity("Zalman", "  ").getImageUrl()).isNull();
        assertThat(mapper.toEntity("Zalman", null).getImageUrl()).isNull();
    }

    @Test
    void differentSpellingsGiveSameNormalizedName() {
        assertThat(mapper.normalize("ZALMAN")).isEqualTo("zalman");
        assertThat(mapper.normalize(" zalman ")).isEqualTo("zalman");
        assertThat(mapper.normalize("Zalman")).isEqualTo("zalman");
    }
}
