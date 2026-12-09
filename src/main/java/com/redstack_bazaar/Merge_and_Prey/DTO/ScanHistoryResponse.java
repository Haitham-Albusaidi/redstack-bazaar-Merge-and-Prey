package com.redstack_bazaar.Merge_and_Prey.DTO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ScanHistoryResponse (UUID scanId, UUID productId, String sequence, List<Integer> boxes, int unitsAdded,
                                   String scannedBy, LocalDateTime timestamp, String sourceIp,
                                   String productName, String scannedByName) {}
