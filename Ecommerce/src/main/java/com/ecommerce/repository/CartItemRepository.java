package com.ecommerce.repository;

import com.ecommerce.model.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CartItemRepository extends JpaRepository<CartItem, Long>
{
    @Query("SELECT ci FROM CartItem ci WHERE ci.product.productId = :productId AND ci.cart.cartId = :cartId")
    CartItem findCartItemByProductIdAndCartId(@Param("productId") Long productId,
                                              @Param("cartId") Long cartId);

    @Modifying
    @Query("DELETE FROM CartItem ci WHERE ci.cart.cartId = :cartId AND ci.product.productId = :productId")
    void deleteCartItemByCartIdAndProductId(@Param("cartId") Long cartId, @Param("productId") Long productId);
}
