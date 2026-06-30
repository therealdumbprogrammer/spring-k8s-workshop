package com.thecodealchemist;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@SpringBootApplication
public class NotificationServiceMain {
    public static void main(String[] args) {
        SpringApplication.run(NotificationServiceMain.class, args);
    }

    @Service
    class OrderEventConsumer {

        @KafkaListener(topics = "order-topic", groupId = "notification-group")
        public void handleEvent(String event) {
            System.out.println(event);
        }
    }
}
