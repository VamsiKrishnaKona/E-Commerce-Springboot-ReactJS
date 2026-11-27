package com.ecommerce.repository;

import com.ecommerce.model.Cart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.web.bind.annotation.RequestParam;

public interface CartRepository extends JpaRepository<Cart, Long>
{
    /*
    We are using customized query because Cart doesnot contain User Email,
    but User. Email property lies inside User Object. hence Spring can't provide
    autoconfigured query for this method.
     */
    @Query("SELECT c FROM Cart c WHERE c.user.email = :email")
    Cart findCartByEmail(@Param("email") String email);
}
