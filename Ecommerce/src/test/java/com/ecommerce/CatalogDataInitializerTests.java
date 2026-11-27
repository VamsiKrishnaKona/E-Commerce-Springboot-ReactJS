package com.ecommerce;

import com.ecommerce.config.CatalogDataInitializer;
import com.ecommerce.model.Product;
import com.ecommerce.repository.CategoryRepository;
import com.ecommerce.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@SpringBootTest
class CatalogDataInitializerTests {

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CatalogDataInitializer initializer;

    @Test
    @Transactional
    void startupSeedsLinkedProductsAndRepeatedRunsPreserveCatalog() throws Exception {
        assertThat(categoryRepository.count()).isEqualTo(20);
        var products = productRepository.findAll();
        assertThat(products).hasSize(40);

        Map<Long, Long> productsPerCategory = products.stream().collect(Collectors.groupingBy(
                product -> product.getCategory().getCategoryId(), Collectors.counting()));
        assertThat(productsPerCategory).hasSize(20);
        assertThat(productsPerCategory.values()).allMatch(count -> count == 2L);
        assertThat(products).allSatisfy(product -> {
            assertThat(categoryRepository.existsById(product.getCategory().getCategoryId())).isTrue();
            assertThat(product.getQuantity()).isBetween(1, 100);
            assertThat(product.getPrice()).isBetween(100.0, 5000.0);
            assertThat(product.getDiscount()).isBetween(0.0, 30.0);
            assertThat(product.getSpecialPrice()).isCloseTo(
                    product.getPrice() * (1 - product.getDiscount() / 100.0), within(0.0051));
        });

        initializer.run();

        assertThat(categoryRepository.count()).isEqualTo(20);
        assertThat(productRepository.findAll()).extracting(Product::getProductId)
                .containsExactlyInAnyOrderElementsOf(products.stream().map(Product::getProductId).toList());
    }
}
