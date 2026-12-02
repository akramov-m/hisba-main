package main.example.hisba_main.site.mapper;

import main.example.hisba_main.site.dto.SiteCreateRequest;
import main.example.hisba_main.site.entity.Site;
import org.springframework.stereotype.Component;

@Component
public class SiteMapper {

    public Site toEntity(SiteCreateRequest dto) {
        Site site = new Site();
        site.setCode(dto.getCode().trim());
        site.setName(dto.getName() == null || dto.getName().isBlank() ? site.getCode() : dto.getName().trim());
        site.setUrl(dto.getUrl());
        site.setLogoUrl(dto.getLogoUrl() == null || dto.getLogoUrl().isBlank() ? null : dto.getLogoUrl().trim());
        return site;
    }
}
