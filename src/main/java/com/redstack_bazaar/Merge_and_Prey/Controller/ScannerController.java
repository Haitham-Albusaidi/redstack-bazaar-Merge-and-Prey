package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.scanner.SequenceDecoder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/scanner")
public class ScannerController {

    private final SequenceDecoder sequenceDecoder;

    public ScannerController(SequenceDecoder sequenceDecoder) {
        this.sequenceDecoder = sequenceDecoder;
    }
    @GetMapping("/decode")
    public ResponseEntity<List<Integer>> decodee (@RequestParam(name = "input", defaultValue = "") String input){
        return ResponseEntity.status(HttpStatus.OK).body(sequenceDecoder.decode(input));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleInvalidBarcode(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
    }
}
