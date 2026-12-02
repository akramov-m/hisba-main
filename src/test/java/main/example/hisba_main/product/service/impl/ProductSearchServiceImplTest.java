package main.example.hisba_main.product.service.impl;

import main.example.hisba_main.brand.service.BrandService;
import main.example.hisba_main.common.exception.BadRequestException;
import main.example.hisba_main.product.dto.ProductSearchRequest;
import main.example.hisba_main.product.mapper.ProductMapper;
import main.example.hisba_main.product.repository.ProductRepository;
import main.example.hisba_main.product.service.impl.ProductSearchServiceImpl.BrandMatch;
import main.example.hisba_main.site.service.SiteService;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProductSearchServiceImplTest {

    private final ProductRepository repository = mock(ProductRepository.class);
    private final SiteService siteService = mock(SiteService.class);
    private final BrandService brandService = mock(BrandService.class);
    private final ProductSearchServiceImpl service =
            new ProductSearchServiceImpl(repository, new ProductMapper(), siteService, brandService);

    @Test
    void score_followsTheMatchTable() {
        assertThat(ProductSearchServiceImpl.score(3, BrandMatch.SAME, 1.0)).isEqualTo(1.0);
        assertThat(ProductSearchServiceImpl.score(3, BrandMatch.SAME, 0.0)).isEqualTo(0.98);
        assertThat(ProductSearchServiceImpl.score(3, BrandMatch.UNKNOWN, 0.0)).isEqualTo(0.9);
        assertThat(ProductSearchServiceImpl.score(2, BrandMatch.UNKNOWN, 0.0)).isEqualTo(0.85);
        assertThat(ProductSearchServiceImpl.score(1, BrandMatch.UNKNOWN, 0.0)).isEqualTo(0.7);
        assertThat(ProductSearchServiceImpl.score(0, BrandMatch.SAME, 0.5)).isEqualTo(0.3);
        assertThat(ProductSearchServiceImpl.score(0, BrandMatch.UNKNOWN, 1.0)).isEqualTo(0.6);
    }

    @Test
    void score_differentBrandIsBelowAutoSelect() {
        assertThat(ProductSearchServiceImpl.score(3, BrandMatch.DIFFERENT, 0.0)).isEqualTo(0.6);
        assertThat(ProductSearchServiceImpl.score(0, BrandMatch.DIFFERENT, 0.4)).isEqualTo(0.0);
    }

    @Test
    void brandMatch_comparesBrandIds() {
        UUID samsung = UUID.randomUUID();
        assertThat(ProductSearchServiceImpl.brandMatch(true, samsung, samsung)).isEqualTo(BrandMatch.SAME);
        assertThat(ProductSearchServiceImpl.brandMatch(true, samsung, UUID.randomUUID())).isEqualTo(BrandMatch.DIFFERENT);
        assertThat(ProductSearchServiceImpl.brandMatch(true, null, UUID.randomUUID())).isEqualTo(BrandMatch.DIFFERENT);
        assertThat(ProductSearchServiceImpl.brandMatch(true, samsung, null)).isEqualTo(BrandMatch.UNKNOWN);
        assertThat(ProductSearchServiceImpl.brandMatch(false, null, samsung)).isEqualTo(BrandMatch.UNKNOWN);
    }

    @Test
    void limit_defaultsAndBounds() {
        assertThat(ProductSearchServiceImpl.resolveLimit(null)).isEqualTo(5);
        assertThatThrownBy(() -> ProductSearchServiceImpl.resolveLimit(0)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ProductSearchServiceImpl.resolveLimit(51)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void withoutModelAndName_returnsEmptyWithoutQuery() {
        assertThat(service.search(new ProductSearchRequest("idea", "Samsung", " - ", null, 5))).isEmpty();
        verifyNoInteractions(repository);
    }

    @Test
    void unknownSite_returnsEmpty() {
        when(siteService.findIdByCode("nope")).thenReturn(Optional.empty());

        assertThat(service.search(new ProductSearchRequest("nope", null, "WW70T4020EE", null, 5))).isEmpty();
        verifyNoInteractions(repository);
    }
}
