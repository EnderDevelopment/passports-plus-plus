package com.example.passports;

import java.security.SecureRandom;

/** Generates a random 11-digit PESEL number with a valid checksum digit. */
public final class PeselGenerator {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int[] WEIGHTS = {1, 3, 7, 9, 1, 3, 7, 9, 1, 3};

    private PeselGenerator() {
    }

    public static String generate() {
        StringBuilder digits = new StringBuilder(11);
        for (int i = 0; i < 10; i++) {
            digits.append(RANDOM.nextInt(10));
        }
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            sum += WEIGHTS[i] * (digits.charAt(i) - '0');
        }
        int checksum = (10 - (sum % 10)) % 10;
        digits.append(checksum);
        return digits.toString();
    }

    public static boolean isValid(String pesel) {
        if (pesel == null || pesel.length() != 11) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            char c = pesel.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
            sum += WEIGHTS[i] * (c - '0');
        }
        char last = pesel.charAt(10);
        if (last < '0' || last > '9') {
            return false;
        }
        return (10 - (sum % 10)) % 10 == last - '0';
    }
}
