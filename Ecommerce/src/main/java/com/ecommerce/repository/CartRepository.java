package com.ecommerce.repository;

import com.ecommerce.model.Cart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

public interface CartRepository extends JpaRepository<Cart, Long>
{
    /*
    We are using customized query because Cart does not contain User Email as property,
    but email property lies inside User Object. hence Spring can't provide
    autoconfigured query for this method.
     */
    @Query("SELECT c FROM Cart c WHERE c.user.email = :email")
    Cart findCartByEmail(@Param("email") String email);

    @Query("SELECT c FROM Cart c WHERE c.user.email = :email AND c.cartId = :cartId")
    Cart findCartByEmailAndCartId(@Param("email") String email,@Param("cartId") Long cartId);

//    @Query("SELECT c FROM Cart c JOIN FETCH c.cartItems ci JOIN FETCH ci.product p WHERE p.productId = :productId")
//    List<Cart> findCartsByProductId(@Param("productId") Long productId);

    @Query("""
    SELECT c FROM Cart c
    WHERE EXISTS (
        SELECT ci.cartItemId FROM CartItem ci
        WHERE ci.cart = c AND ci.product.productId = :productId
    )
    """)
    List<Cart> findCartsByProductId(@Param("productId") Long productId);
}
