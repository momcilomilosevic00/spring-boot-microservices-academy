package com.academy.order;

import com.academy.order.controller.OrderController;
import com.academy.order.dto.*;
import com.academy.order.exception.*;
import com.academy.order.service.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
class OrderControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean OrderService service;
    @MockitoBean ServiceStatusService statusService;
    static final String BODY = """
        {"items":[{"product":"Laptop","quantity":2}]}
        """;
    static final OrderResponse ORDER = new OrderResponse(42L,
        List.of(new OrderItemResponse(99L, "Laptop", 2)), "CREATED");

    @Test void createReturnsLocationAndBody() throws Exception {
        when(service.createOrder(eq("key"), any())).thenReturn(ORDER);
        mvc.perform(post("/api/orders").header("Idempotency-Key", "key")
                .contentType("application/json").content(BODY))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/orders/42"))
            .andExpect(jsonPath("$.id").value(42))
            .andExpect(jsonPath("$.items[0].quantity").value(2));
        verify(service).createOrder("key", new CreateOrderRequest(
            List.of(new CreateOrderItemRequest("Laptop", 2))));
    }
    @Test void getOne() throws Exception {
        when(service.getOrderById(42L)).thenReturn(ORDER);
        mvc.perform(get("/api/orders/42"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].product").value("Laptop"));
    }
    @Test void emptyList() throws Exception {
        when(service.getAllOrders()).thenReturn(List.of());
        mvc.perform(get("/api/orders")).andExpect(status().isOk())
            .andExpect(content().json("[]"));
    }
    @Test void invalidQuantityRejectedBeforeService() throws Exception {
        mvc.perform(post("/api/orders").header("Idempotency-Key", "key")
                .contentType("application/json")
                .content(BODY.replace(":2", ":0")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors['items[0].quantity']").exists());
        verifyNoInteractions(service);
    }
    @Test void missingKeyRejected() throws Exception {
        mvc.perform(post("/api/orders").contentType("application/json").content(BODY))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.idempotencyKey").exists());
        verifyNoInteractions(service);
    }
    @Test void blankKeyRejected() throws Exception {
        mvc.perform(post("/api/orders").header("Idempotency-Key", " ")
                .contentType("application/json").content(BODY))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
    @Test void malformedJsonRejected() throws Exception {
        mvc.perform(post("/api/orders").header("Idempotency-Key", "key")
                .contentType("application/json").content("{"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
    @Test void notFoundMapsToProblemDetail() throws Exception {
        when(service.getOrderById(42L)).thenThrow(new OrderNotFoundException(42L));
        mvc.perform(get("/api/orders/42"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404));
    }
    @Test void conflictMapsToProblemDetail() throws Exception {
        when(service.createOrder(eq("key"), any()))
            .thenThrow(new IdempotencyConflictException("conflict"));
        mvc.perform(post("/api/orders").header("Idempotency-Key", "key")
                .contentType("application/json").content(BODY))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409));
    }
}
