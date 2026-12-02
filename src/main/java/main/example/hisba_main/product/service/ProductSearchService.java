package main.example.hisba_main.product.service;

import main.example.hisba_main.product.dto.ProductSearchRequest;
import main.example.hisba_main.product.dto.ProductSearchResult;

import java.util.List;

public interface ProductSearchService {

    List<ProductSearchResult> search(ProductSearchRequest request);
}
