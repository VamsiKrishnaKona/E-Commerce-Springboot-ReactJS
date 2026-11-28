package com.ecommerce.config;

import com.ecommerce.model.Cart;
import com.ecommerce.model.CartItem;
import com.ecommerce.model.Category;
import com.ecommerce.model.Product;
import com.ecommerce.model.User;
import com.ecommerce.repository.CartRepository;
import com.ecommerce.repository.CategoryRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Seeds an empty H2 catalog and missing user carts after users have been created. */
@Component
@Order(1)
@ConditionalOnProperty(name = "app.seed-data.enabled", havingValue = "true")
public class CatalogDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(CatalogDataInitializer.class);

    // Category name followed by its two sample products.
    private static final String[][] CATALOG = {
            {"Electronics", "Bluetooth Speaker", "Wireless Headphones"},
            {"Computers", "Laptop Computer", "Desktop Monitor"},
            {"Mobile Phones", "Android Smartphone", "Flip Phone"},
            {"Accessories", "USB Charging Cable", "Laptop Sleeve"},
            {"Clothing", "Cotton T-Shirt", "Denim Jeans"},
            {"Footwear", "Running Shoes", "Leather Sandals"},
            {"Home Decor", "Decorative Vase", "Wall Clock"},
            {"Kitchen", "Nonstick Frying Pan", "Electric Kettle"},
            {"Furniture", "Office Chair", "Coffee Table"},
            {"Bedding", "Cotton Bedsheet", "Memory Foam Pillow"},
            {"Beauty", "Face Moisturizer", "Lip Balm"},
            {"Personal Care", "Electric Toothbrush", "Hair Trimmer"},
            {"Sports", "Football", "Tennis Racket"},
            {"Fitness", "Yoga Mat", "Adjustable Dumbbell"},
            {"Books", "Adventure Novel", "Programming Handbook"},
            {"Stationery", "Spiral Notebook", "Ballpoint Pen Set"},
            {"Groceries", "Organic Rice", "Ground Coffee"},
            {"Gardening", "Garden Trowel", "Plant Pot"},
            {"Pet Supplies", "Pet Food Bowl", "Dog Leash"},
            {"Automotive", "Car Phone Holder", "Car Cleaning Kit"}
    };

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final DataSource dataSource;

    public CatalogDataInitializer(CategoryRepository categoryRepository,
                                  ProductRepository productRepository,
                                  UserRepository userRepository,
                                  CartRepository cartRepository,
                                  DataSource dataSource) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.cartRepository = cartRepository;
        this.dataSource = dataSource;
    }

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            if (!"H2".equalsIgnoreCase(connection.getMetaData().getDatabaseProductName())) {
                return;
            }
        }

        // Preserve catalog edits if an H2 database is reused across restarts.
        if (categoryRepository.count() > 0 || productRepository.count() > 0) {
            log.info("Skipping sample catalog: categories or products already exist.");
        } else {
            seedCatalog();
        }

        seedCarts();
    }

    private void seedCatalog() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (String[] entry : CATALOG) {
            Category category = new Category();
            category.setCategoryName(entry[0]);
            categoryRepository.save(category);

            for (int i = 1; i < entry.length; i++) {
                double price = random.nextInt(10000, 500001) / 100.0;
                double discount = random.nextInt(0, 31);

                Product product = new Product();
                product.setProductName(entry[i]);
                product.setDescription("Sample " + entry[i] + " for testing the " + entry[0] + " category.");
                product.setImage("default.jpg");
                product.setQuantity(random.nextInt(1, 101));
                product.setPrice(price);
                product.setDiscount(discount);
                product.setSpecialPrice(Math.round(price * (1 - discount / 100.0) * 100.0) / 100.0);
                product.setCategory(category);
                productRepository.save(product);
            }
        }

        log.info("Seeded H2 catalog with 20 categories and 40 products.");
    }

    private void seedCarts() {
        List<Product> products = new ArrayList<>(productRepository.findAll().stream()
                .filter(product -> product.getQuantity() != null && product.getQuantity() > 0)
                .toList());
        if (products.size() < 3) {
            log.warn("Skipping sample carts: at least 3 in-stock products are required.");
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int seededCarts = 0;
        for (User user : userRepository.findAll()) {
            if (cartRepository.findCartByEmail(user.getEmail()) != null) {
                continue;
            }

            Cart cart = new Cart();
            cart.setUser(user);
            double totalPrice = 0.0;
            Collections.shuffle(products, random);
            for (Product product : products.subList(0, 3)) {
                int quantity = random.nextInt(1, Math.min(5, product.getQuantity()) + 1);
                CartItem item = new CartItem();
                item.setCart(cart);
                item.setProduct(product);
                item.setQuantity(quantity);
                item.setDiscount(product.getDiscount());
                item.setProductPrice(product.getSpecialPrice());
                cart.getCartItems().add(item);
                totalPrice += product.getSpecialPrice() * quantity;
            }

            cart.setTotalPrice(Math.round(totalPrice * 100.0) / 100.0);
            cartRepository.save(cart);
            user.setCart(cart);
            seededCarts++;
        }

        log.info("Seeded {} H2 user carts with 3 distinct products each.", seededCarts);
    }
}
