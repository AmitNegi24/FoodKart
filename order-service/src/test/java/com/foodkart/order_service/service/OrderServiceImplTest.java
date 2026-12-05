
package com.foodkart.order_service.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import tools.jackson.databind.ObjectMapper;

import com.foodkart.order_service.client.MenuClient;
import com.foodkart.order_service.dto.*;
import com.foodkart.order_service.entity.*;
import com.foodkart.order_service.exception.OrderNotFoundException;
import com.foodkart.order_service.repository.OrderRepository;
import com.foodkart.order_service.repository.OutboxEventRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import tools.jackson.core.JacksonException;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private MenuClient menuClient;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private OrderServiceImpl orderService;

    private OrderRequestDTO orderRequestDTO;
    private Order savedOrder;
    private MenuItemDTO menuItemDTO;

    @BeforeEach
    void setUp() {

        OrderItemRequestDTO item = new OrderItemRequestDTO();
        item.setMenuItemId(1L);
        item.setQuantity(2);

        orderRequestDTO = new OrderRequestDTO();
        orderRequestDTO.setRestaurantId(100L);
        orderRequestDTO.setItems(List.of(item));

        FoodItemDTO foodItem = new FoodItemDTO();
        foodItem.setName("Burger");
        foodItem.setPrice(new BigDecimal("10.00"));
        foodItem.setAvailable(true);

        menuItemDTO = new MenuItemDTO();
        menuItemDTO.setRestaurantId(100L);
        menuItemDTO.setFoodItemId(1L);
        menuItemDTO.setFoodItem(foodItem);

        savedOrder = Order.builder()
                .id(1L)
                .userId("test@example.com")
                .userEmail("test@example.com")
                .restaurantId(100L)
                .totalAmount(new BigDecimal("20.00"))
                .status(OrderStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .items(new ArrayList<>())
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        "test@example.com",
                        null,
                        List.of()
                );

        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // Helper method for successful status update tests

    private void mockSuccessfulStatusUpdate() {

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(savedOrder));

        when(orderRepository.findByIdAndUserEmail(
                1L, "test@example.com"))
                .thenReturn(Optional.of(savedOrder));

        when(orderRepository.saveAndFlush(any(Order.class)))
                .thenReturn(savedOrder);
    }

    // CREATE ORDER TESTS

    @Test
    void createOrder_success() throws JsonProcessingException {

        when(menuClient.getMenuItemById(1L)).thenReturn(menuItemDTO);
        when(orderRepository.save(any(Order.class))).thenReturn(savedOrder);

        when(objectMapper.writeValueAsString(any(OrderCreatedEvent.class)))
                .thenReturn("{\"test\":\"data\"}");

        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenReturn(OutboxEvent.builder().build());

        OrderResponseDTO result =
                orderService.createOrder(orderRequestDTO, "correlation-123");

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("test@example.com", result.getUserEmailId());
        assertEquals(100L, result.getRestaurantId());

        verify(menuClient, times(1)).getMenuItemById(1L);
        verify(orderRepository, times(1)).save(any(Order.class));
        verify(outboxEventRepository, times(1)).save(any(OutboxEvent.class));
    }

    @Test
    void createOrder_noAuthentication_throwsException() {

        SecurityContextHolder.clearContext();

        assertThrows(
                IllegalStateException.class,
                () -> orderService.createOrder(orderRequestDTO, "correlation-123")
        );

        verify(menuClient, never()).getMenuItemById(any());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void createOrder_itemNotAvailable_throwsException() {

        menuItemDTO.getFoodItem().setAvailable(false);

        when(menuClient.getMenuItemById(1L)).thenReturn(menuItemDTO);

        assertThrows(
                RuntimeException.class,
                () -> orderService.createOrder(orderRequestDTO, "correlation-123")
        );

        verify(menuClient, times(1)).getMenuItemById(1L);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void createOrder_wrongRestaurant_throwsException() {

        menuItemDTO.setRestaurantId(200L);

        when(menuClient.getMenuItemById(1L)).thenReturn(menuItemDTO);

        assertThrows(
                RuntimeException.class,
                () -> orderService.createOrder(orderRequestDTO, "correlation-123")
        );

        verify(menuClient, times(1)).getMenuItemById(1L);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void createOrder_multipleItems_success() throws JsonProcessingException {

        OrderItemRequestDTO item1 = new OrderItemRequestDTO();
        item1.setMenuItemId(1L);
        item1.setQuantity(2);

        OrderItemRequestDTO item2 = new OrderItemRequestDTO();
        item2.setMenuItemId(2L);
        item2.setQuantity(1);

        orderRequestDTO.setItems(List.of(item1, item2));

        MenuItemDTO menuItemDTO2 = new MenuItemDTO();
        menuItemDTO2.setRestaurantId(100L);
        menuItemDTO2.setFoodItemId(2L);

        FoodItemDTO foodItem2 = new FoodItemDTO();
        foodItem2.setName("Pizza");
        foodItem2.setPrice(new BigDecimal("15.00"));
        foodItem2.setAvailable(true);

        menuItemDTO2.setFoodItem(foodItem2);

        when(menuClient.getMenuItemById(1L)).thenReturn(menuItemDTO);
        when(menuClient.getMenuItemById(2L)).thenReturn(menuItemDTO2);

        when(orderRepository.save(any(Order.class))).thenReturn(savedOrder);

        when(objectMapper.writeValueAsString(any(OrderCreatedEvent.class)))
                .thenReturn("{\"test\":\"data\"}");

        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenReturn(OutboxEvent.builder().build());

        OrderResponseDTO result =
                orderService.createOrder(orderRequestDTO, "correlation-123");

        assertNotNull(result);

        verify(menuClient, times(1)).getMenuItemById(1L);
        verify(menuClient, times(1)).getMenuItemById(2L);
        verify(orderRepository, times(1)).save(any(Order.class));
        verify(outboxEventRepository, times(1)).save(any(OutboxEvent.class));
    }

    @Test
    void createOrder_withNullCorrelationId_success() throws JsonProcessingException {

        when(menuClient.getMenuItemById(1L)).thenReturn(menuItemDTO);
        when(orderRepository.save(any(Order.class))).thenReturn(savedOrder);

        when(objectMapper.writeValueAsString(any(OrderCreatedEvent.class)))
                .thenReturn("{\"test\":\"data\"}");

        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenReturn(OutboxEvent.builder().build());

        OrderResponseDTO result = orderService.createOrder(orderRequestDTO, null);

        assertNotNull(result);

        verify(orderRepository, times(1)).save(any(Order.class));
    }

    // GET ORDER BY ID TESTS

    @Test
    void getOrderById_success() {

        Long orderId = 1L;
        String email = "amit@gmail.com";

        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn(email);

        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);

        SecurityContextHolder.setContext(securityContext);

        Order order = new Order();
        order.setId(orderId);
        order.setUserEmail(email);
        order.setRestaurantId(101L);
        order.setTotalAmount(BigDecimal.valueOf(500.0));
        order.setItems(new ArrayList<>());

        when(orderRepository.findByIdAndUserEmail(orderId, email))
                .thenReturn(Optional.of(order));

        OrderResponseDTO result = orderService.getOrderById(orderId);

        assertNotNull(result);
        assertEquals(orderId, result.getId());
        assertEquals(email, result.getUserEmailId());
        assertEquals(101L, result.getRestaurantId());
        assertEquals(BigDecimal.valueOf(500.0), result.getTotalAmount());

        verify(orderRepository).findByIdAndUserEmail(orderId, email);
    }

    @Test
    void getOrderById_notFound_throwsException() {

        Long orderId = 999L;
        String email = "test@example.com";

        when(orderRepository.findByIdAndUserEmail(orderId, email))
                .thenReturn(Optional.empty());

        assertThrows(
                OrderNotFoundException.class,
                () -> orderService.getOrderById(orderId)
        );

        verify(orderRepository).findByIdAndUserEmail(orderId, email);
        verify(orderRepository, never()).findById(orderId);
    }

    // GET MY ORDERS TESTS

    @Test
    void getMyOrders_shouldReturnAllOrdersForCustomer() {

        String email = "user@gmail.com";

        OrderItem item1 = new OrderItem();
        item1.setMenuItemId(11L);
        item1.setQuantity(2);
        item1.setPrice(BigDecimal.valueOf(250.0));

        Order order1 = new Order();
        order1.setId(1L);
        order1.setUserEmail(email);
        order1.setRestaurantId(101L);
        order1.setItems(List.of(item1));
        order1.setTotalAmount(BigDecimal.valueOf(500.0));

        Order order2 = new Order();
        order2.setId(2L);
        order2.setUserEmail(email);
        order2.setRestaurantId(102L);
        order2.setItems(List.of(item1));
        order2.setTotalAmount(BigDecimal.valueOf(700.0));

        when(orderRepository.findByUserEmail(email))
                .thenReturn(List.of(order1, order2));

        List<OrderResponseDTO> result = orderService.getMyOrders(email);

        assertEquals(2, result.size());
        assertEquals(1L, result.get(0).getId());
        assertEquals(2L, result.get(1).getId());

        verify(orderRepository).findByUserEmail(email);
    }

    @Test
    void getMyOrders_shouldReturnOnlyOneOrderForCustomer() {

        String email = "user@gmail.com";

        OrderItem item1 = new OrderItem();
        item1.setMenuItemId(11L);
        item1.setQuantity(2);
        item1.setPrice(BigDecimal.valueOf(250.0));

        Order order1 = new Order();
        order1.setId(1L);
        order1.setUserEmail(email);
        order1.setRestaurantId(101L);
        order1.setItems(List.of(item1));
        order1.setTotalAmount(BigDecimal.valueOf(500.0));

        when(orderRepository.findByUserEmail(email))
                .thenReturn(List.of(order1));

        List<OrderResponseDTO> result = orderService.getMyOrders(email);

        assertEquals(1, result.size());
        assertEquals(1L, result.getFirst().getId());
        assertEquals(101L, result.getFirst().getRestaurantId());

        verify(orderRepository).findByUserEmail(email);
    }

    @Test
    void getMyOrders_shouldReturnEmptyListWhenCustomerHasNoOrders() {

        String email = "amit@gmail.com";

        when(orderRepository.findByUserEmail(email))
                .thenReturn(Collections.emptyList());

        List<OrderResponseDTO> result = orderService.getMyOrders(email);

        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(orderRepository).findByUserEmail(email);
    }

    @Test
    void getMyOrders_shouldMapMultipleItemsCorrectly() {

        String email = "amit@gmail.com";

        OrderItem item1 = new OrderItem();
        item1.setMenuItemId(11L);
        item1.setQuantity(2);
        item1.setPrice(BigDecimal.valueOf(250.0));

        OrderItem item2 = new OrderItem();
        item2.setMenuItemId(12L);
        item2.setQuantity(1);
        item2.setPrice(BigDecimal.valueOf(150.0));

        Order order = new Order();
        order.setId(1L);
        order.setUserEmail(email);
        order.setRestaurantId(101L);
        order.setTotalAmount(BigDecimal.valueOf(650.0));
        order.setItems(List.of(item1, item2));

        when(orderRepository.findByUserEmail(email))
                .thenReturn(List.of(order));

        List<OrderResponseDTO> result = orderService.getMyOrders(email);

        assertEquals(1, result.size());

        OrderResponseDTO response = result.get(0);

        assertEquals(1L, response.getId());
        assertEquals(2, response.getItems().size());

        assertEquals(11L, response.getItems().get(0).getMenuItemId());
        assertEquals(2, response.getItems().get(0).getQuantity());
        assertEquals(BigDecimal.valueOf(250.0), response.getItems().get(0).getPrice());

        assertEquals(12L, response.getItems().get(1).getMenuItemId());
        assertEquals(1, response.getItems().get(1).getQuantity());
        assertEquals(BigDecimal.valueOf(150.0), response.getItems().get(1).getPrice());

        verify(orderRepository).findByUserEmail(email);
    }

    @Test
    void getMyOrders_shouldThrowExceptionWhenRepositoryFails() {

        String email = "amit@gmail.com";

        when(orderRepository.findByUserEmail(email))
                .thenThrow(new RuntimeException("Database connection failed"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> orderService.getMyOrders(email)
        );

        assertEquals("Database connection failed", exception.getMessage());

        verify(orderRepository).findByUserEmail(email);
    }

    // UPDATE ORDER STATUS TESTS

    @Test
    void updateOrderStatus_pendingToConfirmed_success() {

        mockSuccessfulStatusUpdate();

        OrderResponseDTO result =
                orderService.updateOrderStatus(1L, OrderStatus.CONFIRMED);

        assertNotNull(result);
        assertEquals(OrderStatus.CONFIRMED, savedOrder.getStatus());

        verify(orderRepository).saveAndFlush(any(Order.class));
        verify(outboxEventRepository, never()).save(any(OutboxEvent.class));
    }

    @Test
    void updateOrderStatus_confirmedToPreparing_success() {

        savedOrder.setStatus(OrderStatus.CONFIRMED);
        mockSuccessfulStatusUpdate();

        OrderResponseDTO result =
                orderService.updateOrderStatus(1L, OrderStatus.PREPARING);

        assertNotNull(result);
        assertEquals(OrderStatus.PREPARING, savedOrder.getStatus());

        verify(orderRepository).saveAndFlush(any(Order.class));
    }

    @Test
    void updateOrderStatus_preparingToReadyForPickup_success()
            throws JsonProcessingException {

        savedOrder.setStatus(OrderStatus.PREPARING);
        mockSuccessfulStatusUpdate();

        when(objectMapper.writeValueAsString(any()))
                .thenReturn("{\"orderId\":1,\"status\":\"READY_FOR_PICKUP\"}");

        orderService.updateOrderStatus(1L, OrderStatus.READY_FOR_PICKUP);

        assertEquals(OrderStatus.READY_FOR_PICKUP, savedOrder.getStatus());

        ArgumentCaptor<OutboxEvent> captor =
                ArgumentCaptor.forClass(OutboxEvent.class);

        verify(outboxEventRepository).save(captor.capture());

        OutboxEvent event = captor.getValue();

        assertEquals("ORDER", event.getAggregateType());
        assertEquals("1", event.getAggregateId());
        assertEquals("ORDER_READY_FOR_PICKUP", event.getEventType());
        assertEquals(OutboxStatus.PENDING, event.getStatus());

        assertEquals(
                "{\"orderId\":1,\"status\":\"READY_FOR_PICKUP\"}",
                event.getPayload()
        );
    }

    @Test
    void updateOrderStatus_readyForPickupToOutForDelivery_success() {

        savedOrder.setStatus(OrderStatus.READY_FOR_PICKUP);
        mockSuccessfulStatusUpdate();

        OrderResponseDTO result =
                orderService.updateOrderStatus(1L, OrderStatus.OUT_FOR_DELIVERY);

        assertNotNull(result);
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, savedOrder.getStatus());

        verify(orderRepository).saveAndFlush(any(Order.class));
        verify(outboxEventRepository, never()).save(any(OutboxEvent.class));
    }

    @Test
    void updateOrderStatus_outForDeliveryToDelivered_success() {

        savedOrder.setStatus(OrderStatus.OUT_FOR_DELIVERY);
        mockSuccessfulStatusUpdate();

        OrderResponseDTO result =
                orderService.updateOrderStatus(1L, OrderStatus.DELIVERED);

        assertNotNull(result);
        assertEquals(OrderStatus.DELIVERED, savedOrder.getStatus());
        assertNotNull(savedOrder.getDeliveredAt());

        verify(orderRepository).saveAndFlush(any(Order.class));
    }

    @Test
    void updateOrderStatus_pendingToCancelled_success() {

        mockSuccessfulStatusUpdate();

        OrderResponseDTO result =
                orderService.updateOrderStatus(1L, OrderStatus.CANCELLED);

        assertNotNull(result);
        assertEquals(OrderStatus.CANCELLED, savedOrder.getStatus());

        verify(orderRepository).saveAndFlush(any(Order.class));
    }

    // ADDITIONAL CANCELLATION TESTS

    @Test
    void updateOrderStatus_confirmedToCancelled_success() {

        savedOrder.setStatus(OrderStatus.CONFIRMED);
        mockSuccessfulStatusUpdate();

        OrderResponseDTO result =
                orderService.updateOrderStatus(1L, OrderStatus.CANCELLED);

        assertNotNull(result);
        assertEquals(OrderStatus.CANCELLED, savedOrder.getStatus());
    }

    @Test
    void updateOrderStatus_preparingToCancelled_success() {

        savedOrder.setStatus(OrderStatus.PREPARING);
        mockSuccessfulStatusUpdate();

        OrderResponseDTO result =
                orderService.updateOrderStatus(1L, OrderStatus.CANCELLED);

        assertNotNull(result);
        assertEquals(OrderStatus.CANCELLED, savedOrder.getStatus());
    }

    @Test
    void updateOrderStatus_readyForPickupToCancelled_success() {

        savedOrder.setStatus(OrderStatus.READY_FOR_PICKUP);
        mockSuccessfulStatusUpdate();

        OrderResponseDTO result =
                orderService.updateOrderStatus(1L, OrderStatus.CANCELLED);

        assertNotNull(result);
        assertEquals(OrderStatus.CANCELLED, savedOrder.getStatus());
    }

    // INVALID TRANSITION TESTS

    @Test
    void updateOrderStatus_invalidTransition_throwsException() {

        savedOrder.setStatus(OrderStatus.DELIVERED);

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(savedOrder));

        assertThrows(
                IllegalStateException.class,
                () -> orderService.updateOrderStatus(1L, OrderStatus.PREPARING)
        );

        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateOrderStatus_deliveredToCancelled_throwsException() {

        savedOrder.setStatus(OrderStatus.DELIVERED);

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(savedOrder));

        assertThrows(
                IllegalStateException.class,
                () -> orderService.updateOrderStatus(1L, OrderStatus.CANCELLED)
        );

        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateOrderStatus_cancelledToPreparing_throwsException() {

        savedOrder.setStatus(OrderStatus.CANCELLED);

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(savedOrder));

        assertThrows(
                IllegalStateException.class,
                () -> orderService.updateOrderStatus(1L, OrderStatus.PREPARING)
        );

        verify(orderRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateOrderStatus_orderNotFound_throwsException() {

        when(orderRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                OrderNotFoundException.class,
                () -> orderService.updateOrderStatus(999L, OrderStatus.PREPARING)
        );

        verify(orderRepository).findById(999L);
        verify(orderRepository, never()).saveAndFlush(any());
    }

    // FAILURE SCENARIOS


    @Test
    void updateOrderStatus_outboxSerializationFails_throwsException() {

        savedOrder.setStatus(OrderStatus.PREPARING);

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(savedOrder));

        when(orderRepository.saveAndFlush(any(Order.class)))
                .thenReturn(savedOrder);

        when(objectMapper.writeValueAsString(any()))
                .thenThrow(new RuntimeException("Serialization failed"));

        assertThrows(
                RuntimeException.class,
                () -> orderService.updateOrderStatus(
                        1L, OrderStatus.READY_FOR_PICKUP)
        );

        verify(orderRepository).saveAndFlush(any(Order.class));

        verify(outboxEventRepository, never())
                .save(any(OutboxEvent.class));
    }


    @Test
    void updateOrderStatus_repositorySaveFails_throwsException() {

        savedOrder.setStatus(OrderStatus.PENDING);

        when(orderRepository.findById(1L))
                .thenReturn(Optional.of(savedOrder));

        when(orderRepository.saveAndFlush(any(Order.class)))
                .thenThrow(new RuntimeException("Database failure"));

        assertThrows(
                RuntimeException.class,
                () -> orderService.updateOrderStatus(1L, OrderStatus.CONFIRMED)
        );

        verify(outboxEventRepository, never()).save(any(OutboxEvent.class));
    }
}
