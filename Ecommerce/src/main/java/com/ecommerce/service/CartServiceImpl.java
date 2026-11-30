package com.ecommerce.service;

import com.ecommerce.exceptions.APIException;
import com.ecommerce.exceptions.ResourceNotFoundException;
import com.ecommerce.model.Cart;
import com.ecommerce.model.CartItem;
import com.ecommerce.model.Product;
import com.ecommerce.payload.CartDTO;
import com.ecommerce.payload.ProductDTO;
import com.ecommerce.repository.CartItemRepository;
import com.ecommerce.repository.CartRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.util.AuthUtil;
import org.springframework.transaction.annotation.Transactional;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Stream;

@Service
public class CartServiceImpl implements CartService
{
    @Autowired
    ModelMapper modelMapper;

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final CartItemRepository cartItemRepository;

    @Autowired
    private AuthUtil authUtils;

    @Autowired
    public CartServiceImpl(CartRepository cartRepository,
                           ProductRepository productRepository,
                           CartItemRepository cartItemRepository)
    {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.cartItemRepository = cartItemRepository;
    }

    @Override
    @Transactional
    public CartDTO addProductToCart(Long productId, Integer quantity)
    {
        //find existing cart or create one
        Cart cart = findOrCreateCart();

        //Retrieve Product details
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "product-id",  productId));

        //perform validation on product - check if inventory has stock
        CartItem cartItem = cartItemRepository.findCartItemByProductIdAndCartId(productId, cart.getCartId());

        if(cartItem != null) {
            throw new APIException("Product " + product.getProductName() + " already exists.");
        }

        if (product.getQuantity() == 0) {
            throw new APIException(product.getProductName() + " is not available");
        }

        if(product.getQuantity() < quantity)
        {
            throw new APIException("Please, make an order of the "
                    + product.getProductName() + " less than or equal to the quantity " + product.getQuantity() + ".");
        }

        CartItem newCartItem = new CartItem();

        newCartItem.setProduct(product);
        newCartItem.setCart(cart);
        newCartItem.setQuantity(quantity);
        newCartItem.setDiscount(product.getDiscount());
        newCartItem.setProductPrice(product.getSpecialPrice());

        cartItemRepository.save(newCartItem);

        cart.setTotalPrice(cart.getTotalPrice() + (product.getSpecialPrice() * quantity));
        cart.getCartItems().add(newCartItem);

        //save cart item
        cartRepository.save(cart);

        //return updated cart
        CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);

        //List of cart items
        List<CartItem> cartItems = cart.getCartItems();

        //Convert cartItem to ProductDTO
        Stream<ProductDTO> productDTOStream = cartItems.stream().map(item -> {
            ProductDTO map = modelMapper.map(item.getProduct(), ProductDTO.class);
            map.setQuantity(item.getQuantity());
            return map;
        });

        cartDTO.setProducts(productDTOStream.toList());

        return cartDTO;
    }

    @Override
    public List<CartDTO> getAllCarts()
    {
        List<Cart> carts = cartRepository.findAll();

        if(carts.isEmpty())
        {
            throw new APIException("No carts found.");
        }

        /*
        1) List<Cart> -> List<CartDTO>
        Cart has List<CartItem> - CartDTO has List<ProductDTO>
        convert CartItem.Product -> ProductDTO
        map CartItem.Quantity - ProductDTO.quantity
        add List<ProductDTO> to CartDTO
        */
        List<CartDTO> cartDTOs = carts.stream().map(cart ->
        {
            List<CartItem> cartItems = cart.getCartItems();
            List<ProductDTO> productDTOs = cartItems.stream().map(cartItem -> {
                ProductDTO productDTO = modelMapper.map(cartItem.getProduct(), ProductDTO.class);
                productDTO.setQuantity(cartItem.getQuantity());
                return productDTO;
            }).toList();
            CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);
            cartDTO.setProducts(productDTOs);
            return cartDTO;
        }).toList();
        return cartDTOs;
    }

    @Override
    public CartDTO getCartById(String email, Long cartId)
    {
        Cart cart = cartRepository.findCartByEmailAndCartId(email, cartId);
        if(cart == null) throw new ResourceNotFoundException("Cart", "cart-id",  cartId);

        CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);
        List<CartItem> cartItems = cart.getCartItems();
        Stream<ProductDTO> productDTOStream = cartItems.stream().map(item ->
        {
            ProductDTO map = modelMapper.map(item.getProduct(), ProductDTO.class);
            map.setQuantity(item.getQuantity());
            return map;
        });

        cartDTO.setProducts(productDTOStream.toList());
        return cartDTO;
    }

    @Override
    @Transactional
    public CartDTO updateProductQuantityInCart(Long productId, int quantity)
    {
        //check if Cart is available or not.
        String email = authUtils.loggedInEmail();
        Cart userCart = cartRepository.findCartByEmail(email);

        if(userCart == null)
            throw new APIException("No cart found for the current user.");

        long cartId = userCart.getCartId();
        Cart cart = cartRepository.findById(cartId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart", "cart-id",  cartId));

        if(cart.getCartItems().isEmpty())
            throw new APIException("Cart is Empty.");

        //Find the product using ProductId and check stock availability.
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "product-id",  productId));

        //Check if specific product exists in Cart as CartItem
        CartItem cartItem = cartItemRepository.findCartItemByProductIdAndCartId(productId, cartId);

        if(cartItem == null)
            throw new APIException("Product " + product.getProductName() + " is not available in the cart.");

        long updatedQuantity = (long) cartItem.getQuantity() + quantity;

        if(updatedQuantity < 0)
            throw new APIException("Cart item quantity cannot be negative.");

        if(quantity > 0 && updatedQuantity > product.getQuantity())
        {
            throw new APIException("Please, make an order of the "
                    + product.getProductName() + " less than or equal to the quantity " + product.getQuantity() + ".");
        }

        double previousItemTotal = cartItem.getProductPrice() * cartItem.getQuantity();
        double updatedItemTotal = 0.0;

        if(updatedQuantity == 0)
        {
            // Remove from both loaded parent collections so the response and total
            // reflect the removal, then delete through Hibernate's entity lifecycle.
            Long cartItemId = cartItem.getCartItemId();
            cart.getCartItems().removeIf(item -> cartItemId.equals(item.getCartItemId()));
            product.getProducts().removeIf(item -> cartItemId.equals(item.getCartItemId()));
            cartItemRepository.delete(cartItem);
        }
        else
        {
            cartItem.setProductPrice(product.getSpecialPrice());
            cartItem.setQuantity((int) updatedQuantity);
            cartItem.setDiscount(product.getDiscount());
            updatedItemTotal = cartItem.getProductPrice() * cartItem.getQuantity();
            cartItemRepository.save(cartItem);
        }
        List<CartItem> cartItems = cart.getCartItems();
        if(cartItems.isEmpty())
        {
            cart.setTotalPrice(0.0);
        }
        else {
            cart.setTotalPrice(cart.getTotalPrice() - previousItemTotal + updatedItemTotal);
        }
        cartRepository.save(cart);

        //cart Items after cart updates.
        cartItems = cart.getCartItems();

        CartDTO cartDTO = modelMapper.map(cart, CartDTO.class);

        Stream<ProductDTO> productDTOStream = cartItems.stream().map(item -> {
            ProductDTO map = modelMapper.map(item.getProduct(), ProductDTO.class);
            map.setQuantity(item.getQuantity());
            return map;
        });

        cartDTO.setProducts(productDTOStream.toList());
        return cartDTO;
    }

    @Override
    @Transactional
    public String deleteProductFromCart(Long cartId, Long productId)
    {
        Cart cart = cartRepository.findById(cartId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart", "cart-id",  cartId));

        //find Product
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "product-id",  productId));

        CartItem cartItem = cartItemRepository.findCartItemByProductIdAndCartId(productId, cartId);
        if(cartItem == null)
            throw new APIException("Product " + product.getProductName() + " is not available in the cart.");

        //calculated item total
        Double cartItemTotal = cartItem.getProductPrice() * cartItem.getQuantity();
        cartItem.setProduct(null);

        //subtracting the removing item amount from total cart amount
        cart.setTotalPrice(cart.getTotalPrice() - cartItemTotal);

        //delete cartItem
        //cartItemRepository.deleteCartItemByCartIdAndProductId(cartId, productId);
        Long cartItemId = cartItem.getCartItemId();

        // Remove the item from both loaded parent collections.
        cart.getCartItems().removeIf(item ->
                cartItemId.equals(item.getCartItemId()));

        product.getProducts().removeIf(item ->
                cartItemId.equals(item.getCartItemId()));

        // Delete through Hibernate's entity lifecycle.
        cartItemRepository.delete(cartItem);
        return "Product Deleted Successfully.";
    }

    @Override
    @Transactional
    public void updateProductInCarts(Long cartId, Long productId)
    {
        Cart cart = cartRepository.findById(cartId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart", "cart-id",  cartId));

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "product-id",  productId));

        CartItem cartItem = cartItemRepository.findCartItemByProductIdAndCartId(productId, cartId);
        if(cartItem == null)
            throw new APIException("Product " + product.getProductName() + " is not available in the cart.");

        double cartTotal = cart.getTotalPrice() - (cartItem.getProductPrice() * cartItem.getQuantity());

        cartItem.setProductPrice(product.getSpecialPrice());

        cart.setTotalPrice(cartTotal + (cartItem.getProductPrice() * cartItem.getQuantity()));

        cartItem = cartItemRepository.save(cartItem);
    }

    private Cart findOrCreateCart()
    {
        Cart userCart = cartRepository.findCartByEmail(authUtils.loggedInEmail());
        if(userCart != null)
        {
            return userCart;
        }
        Cart cart = new Cart();
        cart.setTotalPrice(0.0);
        cart.setUser(authUtils.loggedInUser());

        Cart newCart = cartRepository.save(cart);
        return newCart;
    }
}
