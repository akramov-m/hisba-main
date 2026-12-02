package main.example.hisba_main.product.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@ToString
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductCreateRequest {

    private String externalId;

    private String name;

    private String model;

    private String brand;

    private String brandImageUrl;

    private String category;

    private String url;

    private String imageUrl;

    private Map<String, String> attributes = new HashMap<>();
}
