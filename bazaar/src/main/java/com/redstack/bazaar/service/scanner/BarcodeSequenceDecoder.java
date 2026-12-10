package com.redstack.bazaar.service.scanner;

import java.util.ArrayList;
import java.util.List;

public class BarcodeSequenceDecoder implements SequenceDecoder {

    @Override
    public List<Integer> decode(String barcode) {

        if (barcode == null) {
            throw new IllegalArgumentException("Input must not be null");
        }

        List<Integer> boxes = new ArrayList<>();
        int index = 0;

        while (index < barcode.length()) {

            DecodedNumber decodedCount = decodeNumber(barcode, index);

            int readingsCount = decodedCount.number;
            index = decodedCount.nextIndex;

            int sum = 0;

            for (int i = 0; i < readingsCount && index < barcode.length(); i++) {
                DecodedNumber decodedReading = decodeNumber(barcode, index);
                sum += decodedReading.number;
                index = decodedReading.nextIndex;
            }

            boxes.add(sum);
        }

        return boxes;
    }

    private int decodeCharacter(char c) {

        if (c == '_') {
            return 0;
        }

        if (c >= 'a' && c <= 'z') {
            return c - 'a' + 1;
        }

        throw new IllegalArgumentException("Invalid character: " + c);
    }

    private DecodedNumber decodeNumber(String barcode, int index) {

        int number = 0;
        boolean foundZ = false;

        while (index < barcode.length() && barcode.charAt(index) == 'z') {
            number += decodeCharacter(barcode.charAt(index));
            index++;
            foundZ = true;
        }

        if (foundZ && index >= barcode.length()) {
            throw new IllegalArgumentException("Incomplete encoded number");
        }

        if (index < barcode.length()) {
            number += decodeCharacter(barcode.charAt(index));
            index++;
        }

        return new DecodedNumber(number, index);
    }

    private static class DecodedNumber {
        int number;
        int nextIndex;

        DecodedNumber(int number, int nextIndex) {
            this.number = number;
            this.nextIndex = nextIndex;
        }
    }
}