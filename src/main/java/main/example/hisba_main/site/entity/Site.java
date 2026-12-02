package main.example.hisba_main.site.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import main.example.hisba_main.common.entity.BaseEntity;

@Entity
@Table(name = "sites", uniqueConstraints = @UniqueConstraint(name = "uk_sites_code", columnNames = "code"))
@Getter
@Setter
@NoArgsConstructor
public class Site extends BaseEntity {

    @Column(name = "code", nullable = false, length = 64)
    private String code;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "url", length = 2048)
    private String url;

    @Column(name = "logo_url", length = 2048)
    private String logoUrl;
}
