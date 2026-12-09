package com.redstack_bazaar.Merge_and_Prey.DTO;

import java.util.List;
import java.util.UUID;

public record ScanCreateResponse (UUID scanId, List<Integer> boxes, int unitsAdded, int stockNow , String scannedBy) {
}
