package com.ecommerce.config;

import com.ecommerce.model.Category;
import com.ecommerce.model.Product;
import com.ecommerce.repository.CategoryRepository;
import com.ecommerce.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.concurrent.ThreadLocalRandom;

/** Seeds an empty H2 catalog after Hibernate has created the tables. */
@Component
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
    private final DataSource dataSource;

    public CatalogDataInitializer(CategoryRepository categoryRepository,
                                  ProductRepository productRepository,
                                  DataSource dataSource) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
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
            return;
        }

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
}
