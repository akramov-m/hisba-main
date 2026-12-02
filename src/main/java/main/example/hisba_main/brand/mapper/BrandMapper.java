package main.example.hisba_main.brand.mapper;

import main.example.hisba_main.brand.entity.Brand;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class BrandMapper {

    public Brand toEntity(String name, String imageUrl) {
        Brand brand = new Brand();
        brand.setName(cleanName(name));
        brand.setNormalizedName(normalize(name));
        brand.setImageUrl(imageUrl == null || imageUrl.isBlank() ? null : imageUrl.trim());
        return brand;
    }

    public String normalize(String name) {
        return cleanName(name).toLowerCase(Locale.ROOT);
    }

    private String cleanName(String name) {
        return name.trim().replaceAll("\s+", " ");
    }
}
