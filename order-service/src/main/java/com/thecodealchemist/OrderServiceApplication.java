package com.thecodealchemist;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

@SpringBootApplication
@EnableCaching
@Slf4j
public class OrderServiceApplication {
    static void main() {
        SpringApplication.run(OrderServiceApplication.class);
    }

    @Bean
    public RestClient restClient(RestClient.Builder builder,
                                 @Value("${inventory.service.url}") String url) {
        return builder.baseUrl(url).build();
    }

    @RestController
    @RequestMapping("/api/orders")
    static class OrderController {
        private static final Logger log = LoggerFactory.getLogger(OrderController.class);

        private final InventoryClient inventoryClient;
        private final OrderRepository orderRepository;

        private final KafkaTemplate<String, String> kafkaTemplate;

        @Value("${app.message}")
        private String message;

        @Value("${app.apiToken}")
        private String apiToken;

        @Value("${POD_NAME:local}")
        private String podName;

        OrderController(InventoryClient inventoryClient, OrderRepository orderRepository, KafkaTemplate<String, String> kafkaTemplate) {
            this.inventoryClient = inventoryClient;
            this.orderRepository = orderRepository;
            this.kafkaTemplate = kafkaTemplate;
        }

        @GetMapping
        public List<Order> orders() {
            log.info("Getting orders from DB");
            return orderRepository.findAll();
        }

        @GetMapping("/{orderId}")
        public Order orderById(@PathVariable String orderId) {
            log.info("Getting order {}", orderId);
            Order order = orderRepository.findByOrderId(orderId);
            if (order == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found: " + orderId);
            }
            return order;
        }

        @GetMapping("/config")
        public  Map<String, String> config() {
            return Map.of("message", message,  "apiToken", apiToken);
        }

        @GetMapping("/stock/{sku}")
        public String isInStock(@PathVariable String sku) {
            return "Order handled by " + podName + " | " + inventoryClient.isInStock(sku);
        }

        @PostMapping
        public Order createOrder(@RequestBody OrderRequest orderRequest) {
            log.info("Creating order {}", orderRequest);

            kafkaTemplate.send("order-topic", "New order placed: " + orderRequest.orderId);

            return orderRepository.save(orderRequest);
        }
    }

    record OrderRequest(String orderId, Integer quantity) {}

    record Order(String orderId, Integer quantity) implements Serializable {}

    private static Order map(OrderRequest orderRequest) {
        return new Order(orderRequest.orderId(), orderRequest.quantity());
    }

    @Repository
    static
    class OrderRepository {

        private final JdbcClient jdbcClient;

        OrderRepository(JdbcClient jdbcClient) {
            this.jdbcClient = jdbcClient;
        }

        List<Order> findAll() {
            return jdbcClient.sql("""
                SELECT order_id, quantity
                FROM orders
                ORDER BY created_at DESC
                """)
                    .query((rs, rowNum) -> new OrderServiceApplication.Order(
                            rs.getString("order_id"),
                            rs.getInt("quantity")
                    ))
                    .list();
        }

        @Cacheable(cacheNames = "orders", key = "#orderId", unless = "#result == null")
        public OrderServiceApplication.Order findByOrderId(String orderId) {
            log.info("CACHE-MISS: Reading from DB..");
            return jdbcClient.sql("""
                SELECT order_id, quantity
                FROM orders
                WHERE order_id = :orderId
                """)
                    .param("orderId", orderId)
                    .query((rs, rowNum) -> new OrderServiceApplication.Order(
                            rs.getString("order_id"),
                            rs.getInt("quantity")
                    ))
                    .optional()
                    .orElse(null);
        }

        @CachePut(cacheNames = "orders", key = "#request.orderId()")
        public OrderServiceApplication.Order save(OrderServiceApplication.OrderRequest request) {
            return jdbcClient.sql("""
                INSERT INTO orders(order_id, quantity)
                VALUES (:orderId, :quantity)
                ON CONFLICT (order_id)
                DO UPDATE SET quantity = EXCLUDED.quantity
                RETURNING order_id, quantity
                """)
                    .param("orderId", request.orderId())
                    .param("quantity", request.quantity())
                    .query((rs, rowNum) -> new OrderServiceApplication.Order(
                            rs.getString("order_id"),
                            rs.getInt("quantity")
                    ))
                    .single();
        }
    }
}
