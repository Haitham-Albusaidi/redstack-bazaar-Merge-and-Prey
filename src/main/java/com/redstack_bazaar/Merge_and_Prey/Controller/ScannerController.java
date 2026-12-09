package com.redstack_bazaar.Merge_and_Prey.Controller;

import com.redstack_bazaar.Merge_and_Prey.scanner.SequenceDecoder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/scanner")
public class ScannerController {

    private final SequenceDecoder sequenceDecoder;

    public ScannerController(SequenceDecoder sequenceDecoder) {
        this.sequenceDecoder = sequenceDecoder;
    }
    @GetMapping("/decode")
    public ResponseEntity<List<Integer>> decodee(
            @RequestParam(name = "input", defaultValue = "") String input) {
        try {
            return ResponseEntity.ok(sequenceDecoder.decode(input));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage(), exception);
        }
    }
}
