package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record OrderLookupResponse(UUID id, OrderStatus status, LocalDateTime placedAt, String customerName) {
}
