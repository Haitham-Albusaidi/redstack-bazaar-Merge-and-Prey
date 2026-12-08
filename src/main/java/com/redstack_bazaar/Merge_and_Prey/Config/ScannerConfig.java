package com.redstack_bazaar.Merge_and_Prey.Config;

import com.redstack_bazaar.Merge_and_Prey.scanner.BarcodeSequenceDecoder;
import com.redstack_bazaar.Merge_and_Prey.scanner.SequenceDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ScannerConfig {

    @Bean
    public SequenceDecoder sequenceDecoder() {
        return new BarcodeSequenceDecoder();
    }
}