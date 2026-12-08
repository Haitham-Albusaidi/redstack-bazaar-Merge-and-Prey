package com.redstack_bazaar.Merge_and_Prey.DTO;

import com.redstack_bazaar.Merge_and_Prey.enums.Role;
import jakarta.validation.constraints.NotNull;

/**
 * Body for PATCH /api/admin/users/{id}/role.
 */
public record RoleUpdateRequest(@NotNull Role role) {
}
