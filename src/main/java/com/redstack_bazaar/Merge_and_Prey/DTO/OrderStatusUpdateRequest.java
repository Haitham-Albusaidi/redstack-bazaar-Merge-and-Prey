package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.OrderStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Body for PATCH /api/orders/{id}/status.
 */
public record OrderStatusUpdateRequest(@NotNull OrderStatus status) {
}
