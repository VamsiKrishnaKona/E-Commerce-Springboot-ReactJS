package com.ecommerce;

import com.ecommerce.config.CatalogDataInitializer;
import com.ecommerce.model.Cart;
import com.ecommerce.model.CartItem;
import com.ecommerce.model.Product;
import com.ecommerce.model.User;
import com.ecommerce.repository.CartRepository;
import com.ecommerce.repository.CategoryRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.UserRepository;
import jakarta.persistence.EntityManager;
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

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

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

    @Test
    @Transactional
    void startupSeedsEveryUserCartAndRerunsPreserveItems() throws Exception {
        var users = userRepository.findAll();
        assertThat(users).extracting(User::getUserName).contains("user1", "seller1", "admin");
        assertThat(cartRepository.count()).isEqualTo(users.size());
        for (User user : users) {
            assertSeededCart(cartRepository.findCartByEmail(user.getEmail()), user.getUserId());
        }

        var quantities = cartRepository.findAll().stream()
                .flatMap(cart -> cart.getCartItems().stream())
                .collect(Collectors.toMap(CartItem::getCartItemId, CartItem::getQuantity));

        initializer.run();
        entityManager.flush();
        entityManager.clear();

        assertThat(cartRepository.count()).isEqualTo(users.size());
        var savedQuantities = cartRepository.findAll().stream()
                .flatMap(cart -> cart.getCartItems().stream())
                .collect(Collectors.toMap(CartItem::getCartItemId, CartItem::getQuantity));
        assertThat(savedQuantities).isEqualTo(quantities);
    }

    @Test
    @Transactional
    void existingCatalogStillSeedsCartForAUserWithoutOne() throws Exception {
        User user = userRepository.save(new User("cart-test", "cart-test@example.com", "test-password"));
        long cartCount = cartRepository.count();

        initializer.run();
        entityManager.flush();
        entityManager.clear();

        assertThat(cartRepository.count()).isEqualTo(cartCount + 1);
        assertSeededCart(cartRepository.findCartByEmail(user.getEmail()), user.getUserId());
    }

    private void assertSeededCart(Cart cart, Long userId) {
        assertThat(cart).isNotNull();
        assertThat(cart.getUser().getUserId()).isEqualTo(userId);
        assertThat(cart.getCartItems()).hasSize(3);
        assertThat(cart.getCartItems()).extracting(item -> item.getProduct().getProductId())
                .doesNotHaveDuplicates();
        assertThat(cart.getCartItems()).allSatisfy(item -> {
            assertThat(item.getCart().getCartId()).isEqualTo(cart.getCartId());
            assertThat(item.getQuantity()).isBetween(1, Math.min(5, item.getProduct().getQuantity()));
            assertThat(item.getProductPrice()).isEqualTo(item.getProduct().getSpecialPrice());
            assertThat(item.getDiscount()).isEqualTo(item.getProduct().getDiscount());
        });
        double expectedTotal = cart.getCartItems().stream()
                .mapToDouble(item -> item.getProductPrice() * item.getQuantity()).sum();
        assertThat(cart.getTotalPrice()).isCloseTo(expectedTotal, within(0.005));
    }
}
