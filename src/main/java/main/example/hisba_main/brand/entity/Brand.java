package main.example.hisba_main.brand.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import main.example.hisba_main.common.entity.BaseEntity;

@Entity
@Table(name = "brands",
        uniqueConstraints = @UniqueConstraint(name = "uk_brands_normalized_name", columnNames = "normalized_name"))
@Getter
@Setter
@NoArgsConstructor
public class Brand extends BaseEntity {

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "normalized_name", nullable = false)
    private String normalizedName;

    @Column(name = "image_url", length = 2048)
    private String imageUrl;
}
