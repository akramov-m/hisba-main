package main.example.hisba_main.product.mapper;

import main.example.hisba_main.brand.entity.Brand;
import main.example.hisba_main.product.dto.ProductCreateRequest;
import main.example.hisba_main.product.entity.Product;
import main.example.hisba_main.site.entity.Site;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class ProductMapper {

    private static final Pattern SCHEME = Pattern.compile("^([a-zA-Z][a-zA-Z0-9+.-]*:)?//");
    private static final Pattern MODEL_SEPARATORS = Pattern.compile("[\\s./-]");
    private static final String WWW = "www.";

    public Product toEntity(ProductCreateRequest dto, Site site, Brand brand, Instant scrapedAt) {
        Product product = new Product();
        product.setSite(site);
        product.setExternalId(dto.getExternalId().trim());
        product.setName(dto.getName().trim());
        product.setModel(dto.getModel());
        product.setBrand(brand);
        product.setCategory(dto.getCategory());
        product.setUrl(dto.getUrl());
        product.setNormalizedUrl(normalizeUrl(dto.getUrl()));
        product.setImageUrl(dto.getImageUrl());
        product.setAttributes(dto.getAttributes() != null ? new HashMap<>(dto.getAttributes()) : new HashMap<>());
        product.setFirstScrapedAt(scrapedAt);
        product.setLastScrapedAt(scrapedAt);
        return product;
    }

    public boolean applyUpdate(Product product, ProductCreateRequest dto, Brand brand, Instant scrapedAt) {
        boolean changed = false;
        changed |= setIfChanged(product.getName(), dto.getName() == null ? null : dto.getName().trim(),
                product::setName);
        changed |= setIfChanged(product.getModel(), dto.getModel(), product::setModel);
        changed |= setIfChanged(product.getCategory(), dto.getCategory(), product::setCategory);
        changed |= setIfChanged(product.getImageUrl(), dto.getImageUrl(), product::setImageUrl);
        if (!isBlank(dto.getUrl()) && !dto.getUrl().equals(product.getUrl())) {
            product.setUrl(dto.getUrl());
            product.setNormalizedUrl(normalizeUrl(dto.getUrl()));
            changed = true;
        }
        if (brand != null && (product.getBrand() == null || !brand.getId().equals(product.getBrand().getId()))) {
            product.setBrand(brand);
            changed = true;
        }
        if (dto.getAttributes() != null && !dto.getAttributes().isEmpty()
                && !dto.getAttributes().equals(product.getAttributes())) {
            product.setAttributes(new HashMap<>(dto.getAttributes()));
            changed = true;
        }
        if (product.getLastScrapedAt() == null || scrapedAt.isAfter(product.getLastScrapedAt())) {
            product.setLastScrapedAt(scrapedAt);
            changed = true;
        }
        return changed;
    }

    private boolean setIfChanged(String current, String incoming, java.util.function.Consumer<String> setter) {
        if (isBlank(incoming) || incoming.equals(current)) {
            return false;
        }
        setter.accept(incoming);
        return true;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public String normalizeUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String value = url.trim();
        int fragment = value.indexOf('#');
        if (fragment >= 0) {
            value = value.substring(0, fragment);
        }
        value = SCHEME.matcher(value).replaceFirst("");

        int authorityEnd = indexOfAny(value, '/', '?');
        String host = normalizeHost(authorityEnd < 0 ? value : value.substring(0, authorityEnd));
        String rest = authorityEnd < 0 ? "" : value.substring(authorityEnd);

        int queryStart = rest.indexOf('?');
        String path = stripTrailingSlashes(queryStart < 0 ? rest : rest.substring(0, queryStart));
        String query = queryStart < 0 || queryStart == rest.length() - 1 ? "" : rest.substring(queryStart);

        String normalized = host + path + query;
        return normalized.isEmpty() ? null : normalized;
    }

    public String normalizeModel(String model) {
        if (model == null) {
            return "";
        }
        return MODEL_SEPARATORS.matcher(model).replaceAll("").toUpperCase(Locale.ROOT);
    }

    private String normalizeHost(String authority) {
        String host = authority.substring(authority.lastIndexOf('@') + 1).toLowerCase(Locale.ROOT);
        if (host.startsWith(WWW)) {
            host = host.substring(WWW.length());
        }
        if (host.endsWith(":80")) {
            return host.substring(0, host.length() - 3);
        }
        if (host.endsWith(":443")) {
            return host.substring(0, host.length() - 4);
        }
        return host;
    }

    private String stripTrailingSlashes(String path) {
        int end = path.length();
        while (end > 0 && path.charAt(end - 1) == '/') {
            end--;
        }
        return path.substring(0, end);
    }

    private int indexOfAny(String value, char first, char second) {
        int a = value.indexOf(first);
        int b = value.indexOf(second);
        if (a < 0) {
            return b;
        }
        return b < 0 ? a : Math.min(a, b);
    }
}
