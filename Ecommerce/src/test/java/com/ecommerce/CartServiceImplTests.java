package com.ecommerce;

import com.ecommerce.exceptions.APIException;
import com.ecommerce.model.Cart;
import com.ecommerce.model.CartItem;
import com.ecommerce.model.Product;
import com.ecommerce.model.User;
import com.ecommerce.payload.CartDTO;
import com.ecommerce.repository.CartItemRepository;
import com.ecommerce.repository.CartRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.UserRepository;
import com.ecommerce.service.CartService;
import com.ecommerce.util.AuthUtil;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:cart-quantity-tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class CartServiceImplTests {

    @Autowired private CartService cartService;
    @Autowired private CartRepository cartRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private EntityManager entityManager;
    @MockitoBean private AuthUtil authUtil;

    private Cart cart;
    private Product product;
    private CartItem item;

    @BeforeEach
    void setUp() {
        User user = userRepository.save(new User("quantity-test", "quantity-test@example.com", "test-password"));
        when(authUtil.loggedInEmail()).thenReturn(user.getEmail());

        product = new Product();
        product.setProductName("Test product");
        product.setDescription("Test product description");
        product.setQuantity(5);
        product.setPrice(10.0);
        product.setSpecialPrice(10.0);
        product.setDiscount(0.0);
        productRepository.save(product);

        cart = new Cart();
        cart.setUser(user);
        cart.setTotalPrice(10.0);
        cartRepository.save(cart);

        item = new CartItem();
        item.setCart(cart);
        item.setProduct(product);
        item.setQuantity(1);
        item.setProductPrice(10.0);
        item.setDiscount(0.0);
        cartItemRepository.save(item);
        cart.getCartItems().add(item);
        entityManager.flush();
    }

    @Test
    void decrementToZeroRemovesItemFromResponseAndDatabase() {
        Long itemId = item.getCartItemId();
        CartDTO result = cartService.updateProductQuantityInCart(product.getProductId(), -1);

        assertThat(result.getProducts()).isEmpty();
        assertThat(result.getTotalPrice()).isZero();
        assertThat(cart.getCartItems()).isEmpty();

        entityManager.flush();
        entityManager.clear();

        assertThat(cartItemRepository.findById(itemId)).isEmpty();
        Cart reloadedCart = cartRepository.findById(cart.getCartId()).orElseThrow();
        assertThat(reloadedCart.getCartItems()).isEmpty();
        assertThat(reloadedCart.getTotalPrice()).isZero();
        assertThatThrownBy(() -> cartService.updateProductQuantityInCart(product.getProductId(), -1))
                .isInstanceOf(APIException.class).hasMessageContaining("Cart is Empty");
    }

    @Test
    void decrementBelowZeroIsRejectedWithoutChangingItemOrTotal() {
        assertThatThrownBy(() -> cartService.updateProductQuantityInCart(product.getProductId(), -2))
                .isInstanceOf(APIException.class).hasMessageContaining("cannot be negative");

        assertThat(item.getQuantity()).isEqualTo(1);
        assertThat(cart.getTotalPrice()).isEqualTo(10.0);
        assertThat(cart.getCartItems()).hasSize(1);
    }

    @Test
    void incrementChecksResultingQuantityAgainstStock() {
        product.setQuantity(1);

        assertThatThrownBy(() -> cartService.updateProductQuantityInCart(product.getProductId(), 1))
                .isInstanceOf(APIException.class).hasMessageContaining("less than or equal");

        assertThat(item.getQuantity()).isEqualTo(1);
        assertThat(cart.getTotalPrice()).isEqualTo(10.0);
    }

    @Test
    void outOfStockProductCanStillBeRemoved() {
        product.setQuantity(0);

        CartDTO result = cartService.updateProductQuantityInCart(product.getProductId(), -1);

        assertThat(result.getProducts()).isEmpty();
        assertThat(result.getTotalPrice()).isZero();
        entityManager.flush();
        entityManager.clear();
        assertThat(cartItemRepository.existsById(item.getCartItemId())).isFalse();
    }

    @Test
    void incrementUpdatesQuantityAndTotalWhenProductPriceChanges() {
        product.setSpecialPrice(8.0);

        CartDTO result = cartService.updateProductQuantityInCart(product.getProductId(), 1);

        assertThat(result.getProducts()).singleElement().satisfies(dto ->
                assertThat(dto.getQuantity()).isEqualTo(2));
        assertThat(result.getTotalPrice()).isEqualTo(16.0);
        entityManager.flush();
        entityManager.clear();
        assertThat(cartItemRepository.findById(item.getCartItemId()).orElseThrow().getQuantity()).isEqualTo(2);
        assertThat(cartRepository.findById(cart.getCartId()).orElseThrow().getTotalPrice()).isEqualTo(16.0);
    }

    @Test
    void removalPreservesOtherItemsAndTheirTotal() {
        Product otherProduct = new Product();
        otherProduct.setProductName("Other product");
        otherProduct.setDescription("Other product description");
        otherProduct.setQuantity(5);
        productRepository.save(otherProduct);
        CartItem otherItem = new CartItem();
        otherItem.setCart(cart);
        otherItem.setProduct(otherProduct);
        otherItem.setQuantity(2);
        otherItem.setProductPrice(7.0);
        cartItemRepository.save(otherItem);
        cart.getCartItems().add(otherItem);
        cart.setTotalPrice(24.0);

        CartDTO result = cartService.updateProductQuantityInCart(product.getProductId(), -1);

        assertThat(result.getProducts()).singleElement().satisfies(dto -> {
            assertThat(dto.getProductId()).isEqualTo(otherProduct.getProductId());
            assertThat(dto.getQuantity()).isEqualTo(2);
        });
        assertThat(result.getTotalPrice()).isEqualTo(14.0);
        entityManager.flush();
        entityManager.clear();
        assertThat(cartRepository.findById(cart.getCartId()).orElseThrow().getCartItems()).hasSize(1);
    }
}
