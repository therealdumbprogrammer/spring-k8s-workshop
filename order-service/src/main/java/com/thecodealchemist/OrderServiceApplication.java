package com.thecodealchemist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@SpringBootApplication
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

        @Value("${app.message}")
        private String message;

        @Value("${app.apiToken}")
        private String apiToken;

        @Value("${POD_NAME:local}")
        private String podName;

        OrderController(InventoryClient inventoryClient, OrderRepository orderRepository) {
            this.inventoryClient = inventoryClient;
            this.orderRepository = orderRepository;
        }

        @GetMapping
        public List<Order> orders() {
            log.info("Getting orders from DB");
            return orderRepository.findAll();
        }

        @GetMapping("/config")
        public  Map<String, String> config() {
            return Map.of("message", message,  "apiToken", apiToken);
        }

        @GetMapping("/{sku}")
        public String isInStock(@PathVariable String sku) {
            return "Order handled by " + podName + " | " + inventoryClient.isInStock(sku);
        }

        @PostMapping
        public Order createOrder(@RequestBody OrderRequest orderRequest) {
            log.info("Creating order {}", orderRequest);

            return orderRepository.save(orderRequest);
        }
    }

    record OrderRequest(String orderId, Integer quantity) {}

    record Order(String orderId, Integer quantity) {}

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

        OrderServiceApplication.Order save(OrderServiceApplication.OrderRequest request) {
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
