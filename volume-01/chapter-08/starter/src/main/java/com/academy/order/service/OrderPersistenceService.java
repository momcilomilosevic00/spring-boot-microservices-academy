package com.academy.order.service;

import com.academy.order.dto.*;
import com.academy.order.entity.*;
import com.academy.order.exception.OrderNotFoundException;
import com.academy.order.mapper.OrderMapper;
import com.academy.order.repository.OrderRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderPersistenceService {
    private final OrderRepository repository;
    public OrderPersistenceService(OrderRepository repository) {
        this.repository = repository;
    }

    private OrderEntity load(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new OrderNotFoundException(id));
    }

    private OrderEntity lock(Long id) {
        return repository.lockById(id)
            .orElseThrow(() -> new OrderNotFoundException(id));
    }

    private List<OrderItemEntity> items(List<CreateOrderItemRequest> items) {
        return items.stream().map(i ->
            new OrderItemEntity(i.product(), i.quantity())).toList();
    }

    @Transactional
    public OrderResponse create(CreateOrderRequest request) {
        var order = new OrderEntity(items(request.items()));
        return OrderMapper.toResponse(repository.saveAndFlush(order));
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long id) {
        return OrderMapper.toResponse(load(id));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> all() {
        return repository.findAllWithItems().stream()
            .map(OrderMapper::toResponse).toList();
    }

    @Transactional
    public OrderResponse replace(Long id, UpdateOrderRequest request) {
        var order = lock(id);
        order.replaceItems(items(request.items()));
        repository.flush();
        return OrderMapper.toResponse(order);
    }

    @Transactional
    public OrderResponse add(Long id, CreateOrderItemRequest request) {
        var order = lock(id);
        order.addItem(new OrderItemEntity(request.product(), request.quantity()));
        repository.flush();
        return OrderMapper.toResponse(order);
    }

    @Transactional
    public OrderResponse patch(Long id, Long itemId, PatchOrderItemRequest request) {
        var order = lock(id);
        order.patchItem(itemId, request.product(), request.quantity());
        return OrderMapper.toResponse(order);
    }

    @Transactional
    public void remove(Long id, Long itemId) {
        lock(id).removeItem(itemId);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(lock(id));
    }
}
