package com.redstack_bazaar.Merge_and_Prey.scanner;

import java.util.ArrayList;
import java.util.List;

public class BarcodeSequenceDecoder implements SequenceDecoder{
    private record NumberRead(int value, int nextIndex, boolean complete) {}
    @Override
    public List<Integer> decode(String input) {
        if (input.isEmpty()) {
            return List.of();
        }
        if (!input.matches("[a-z_]+")) {
            throw new IllegalArgumentException("Barcode can only contain lowercase letters and underscores.");
        }
        List<Integer> boxTotals = new ArrayList<>();
        int index = 0;
        while (index < input.length()) {
            // Each box starts with the number of readings that follow.
            NumberRead boxCount = readNumber(input, index);
            if (!boxCount.complete()) {
                break;
            }
            index = boxCount.nextIndex();
            int boxTotal = 0;
            for (int count = 0; count < boxCount.value() && index < input.length(); count++) {
                NumberRead reading = readNumber(input, index);
                index = reading.nextIndex();
                if (!reading.complete()) {
                    break;
                }
                boxTotal += reading.value();
            }
            // A partial box keeps the sum of its completed readings.
            boxTotals.add(boxTotal);
        }
        return boxTotals;
    }

    private NumberRead readNumber(String input, int index) {
        int value = 0;

        // Each 'z' adds 26 and continues the same encoded number.
        while (index < input.length() && input.charAt(index) == 'z') {
            value += 26;
            index++;
        }

        if (index == input.length()) {
            return new NumberRead(value, index, false);
        }

        char character = input.charAt(index);
        if (character != '_') {
            value += character - 'a' + 1;
        }

        return new NumberRead(value, index + 1, true);
    }

}
