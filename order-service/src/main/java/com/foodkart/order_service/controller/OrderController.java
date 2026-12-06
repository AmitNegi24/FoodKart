package com.foodkart.order_service.controller;

import com.foodkart.order_service.dto.OrderRequestDTO;
import com.foodkart.order_service.dto.OrderResponseDTO;
import com.foodkart.order_service.entity.OrderStatus;
import com.foodkart.order_service.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
@Slf4j
public class OrderController {

    private final OrderService orderService;

    @PostMapping("/createOrder")
    public ResponseEntity<OrderResponseDTO> createOrder(
            @RequestBody OrderRequestDTO orderRequestDTO,
            @RequestHeader(
                    value = "X-Correlation-ID",
                    required = false
            ) String correlationId) {

        log.info(
                "Creating order: {}, correlationId: {}",
                orderRequestDTO,
                correlationId
        );

        OrderResponseDTO savedOrder =
                orderService.createOrder(
                        orderRequestDTO,
                        correlationId
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(savedOrder);
    }

    @GetMapping("/getOrder/{id}")
    public ResponseEntity<OrderResponseDTO> getOrderById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                orderService.getOrderById(id)
        );
    }

    @GetMapping("/myOrders")
    public ResponseEntity<List<OrderResponseDTO>> getMyOrders() {
        log.info("My order API clicked");
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        assert authentication != null;
        String userEmail = authentication.getName();

        return ResponseEntity.ok(
                orderService.getMyOrders(userEmail)
        );
    }


    @PatchMapping("/{id}/start-preparing")
    public ResponseEntity<OrderResponseDTO> startPreparing(
            @PathVariable Long id) {
        log.info("Starting preparing for order: {}", id);
        OrderResponseDTO response =
                orderService.updateOrderStatus(
                        id,
                        OrderStatus.PREPARING
                );

        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/ready-for-pickup")
    public ResponseEntity<OrderResponseDTO> markReadyForPickup(
            @PathVariable Long id) {

        OrderResponseDTO response =
                orderService.updateOrderStatus(
                        id,
                        OrderStatus.READY_FOR_PICKUP
                );

        return ResponseEntity.ok(response);
    }

}