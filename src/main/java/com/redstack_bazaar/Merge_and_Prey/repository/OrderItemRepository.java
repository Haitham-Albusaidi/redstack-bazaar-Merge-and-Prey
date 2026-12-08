package com.redstack_bazaar.Merge_and_Prey.repository;

import com.redstack_bazaar.Merge_and_Prey.Entities.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {
}
