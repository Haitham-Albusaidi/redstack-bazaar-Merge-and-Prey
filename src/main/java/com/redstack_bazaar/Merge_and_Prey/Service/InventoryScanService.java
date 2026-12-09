package com.redstack_bazaar.Merge_and_Prey.Service;

import com.redstack_bazaar.Merge_and_Prey.DTO.ScanCreateRequest;
import com.redstack_bazaar.Merge_and_Prey.DTO.ScanCreateResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.ScanHistoryResponse;
import com.redstack_bazaar.Merge_and_Prey.DTO.ScanUpdateRequest;
import com.redstack_bazaar.Merge_and_Prey.Entities.AppUser;
import com.redstack_bazaar.Merge_and_Prey.Entities.Product;
import com.redstack_bazaar.Merge_and_Prey.Entities.ScanRecord;
import com.redstack_bazaar.Merge_and_Prey.repository.AppUserRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ProductRepository;
import com.redstack_bazaar.Merge_and_Prey.repository.ScanRecordRepository;
import com.redstack_bazaar.Merge_and_Prey.scanner.SequenceDecoder;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class InventoryScanService {
    private final SequenceDecoder sequenceDecoder;
    private final ProductRepository productRepository;
    private final ScanRecordRepository scanRecordRepository;
    private final AppUserRepository appUserRepository;

    public InventoryScanService(
            SequenceDecoder sequenceDecoder,
            ProductRepository productRepository,
            ScanRecordRepository scanRecordRepository,
            AppUserRepository appUserRepository) {
        this.sequenceDecoder = sequenceDecoder;
        this.productRepository = productRepository;
        this.scanRecordRepository = scanRecordRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public ScanCreateResponse createScan(ScanCreateRequest request, UUID scannedById, String sourceIp) {
        String sequence = request.sequence();
        List<Integer> boxes = sequenceDecoder.decode(sequence);
        long unitsAdded = sumBoxes(boxes);

        AppUser scannedBy = appUserRepository.findById(scannedById)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Scanner account not found"));
        Product product = findProductForUpdate(request.productId());
        int stockNow = adjustStock(product, unitsAdded);

        ScanRecord scan = new ScanRecord();
        scan.setProduct(product);
        scan.setScannedBy(scannedBy);
        scan.setSourceIp(sourceIp);
        scan.setInput(sequence);
        scan.setOutput(boxes.toString());

        ScanRecord savedScan = scanRecordRepository.save(scan);

        return new ScanCreateResponse(
                savedScan.getId(), boxes, Math.toIntExact(unitsAdded), stockNow, scannedBy.getEmail());
    }

    @Transactional(readOnly = true)
    public List<ScanHistoryResponse> getScans() {
        List<ScanHistoryResponse> history = new ArrayList<>();
        for (ScanRecord scan : scanRecordRepository.findAll(Sort.by(Sort.Direction.DESC, "timestamp"))) {
            history.add(toHistoryResponse(scan));
        }
        return history;
    }

    @Transactional(readOnly = true)
    public ScanHistoryResponse getScan(UUID scanId) {
        ScanRecord scan = scanRecordRepository.findById(scanId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Scan not found"));

        return toHistoryResponse(scan);
    }

    private ScanHistoryResponse toHistoryResponse(ScanRecord scan) {
        List<Integer> boxes = readBoxes(scan.getOutput());

        int unitsAdded = Math.toIntExact(sumBoxes(boxes));

        UUID productId = null;
        if (scan.getProduct() != null) {
            productId = scan.getProduct().getId();
        }

        String scannedBy = null;
        if (scan.getScannedBy() != null) {
            scannedBy = scan.getScannedBy().getEmail();
        }

        return new ScanHistoryResponse(scan.getId(), productId, scan.getInput(), boxes,
                unitsAdded, scannedBy, scan.gettimestamp(), scan.getSourceIp()
        );
    }

    private List<Integer> readBoxes(String output) {
        List<Integer> boxes = new ArrayList<>();
        String array = output.trim();
        String insideBrackets = array.substring(1, array.length() - 1);

        if (insideBrackets.isBlank()) {
            return boxes;
        }

        for (String number : insideBrackets.split(",")) {
            boxes.add(Integer.parseInt(number.trim()));
        }

        return boxes;
    }

    @Transactional
    public ScanHistoryResponse updateScan(UUID scanId, ScanUpdateRequest request) {
        ScanRecord scan = scanRecordRepository.findByIdForUpdate(scanId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Scan not found"
                ));

        Product linkedProduct = scan.getProduct();
        if (linkedProduct == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This scan has no linked product"
            );
        }

        long oldTotal = sumBoxes(readBoxes(scan.getOutput()));
        String newSequence = request.sequence();
        List<Integer> newBoxes = sequenceDecoder.decode(newSequence);
        long newTotal = sumBoxes(newBoxes);

        Product product = findProductForUpdate(linkedProduct.getId());
        adjustStock(product, newTotal - oldTotal);
        scan.setInput(newSequence);
        scan.setOutput(newBoxes.toString());

        ScanRecord savedScan = scanRecordRepository.save(scan);
        return toHistoryResponse(savedScan);
    }

    @Transactional
    public void deleteAllScans() {
        scanRecordRepository.deleteAll();
    }

    private Product findProductForUpdate(UUID productId) {
        return productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private int adjustStock(Product product, long adjustment) {
        long stock = product.getStock() + adjustment;
        if (stock < 0 || stock > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Stock would be outside the valid range");
        }

        product.setStock((int) stock);
        return product.getStock();
    }

    private long sumBoxes(List<Integer> boxes) {
        long total = 0;
        for (int box : boxes) {
            total += box;
        }
        return total;
    }
}
