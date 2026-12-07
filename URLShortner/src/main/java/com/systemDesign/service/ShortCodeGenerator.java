package com.systemDesign.service;

import java.security.SecureRandom;

import org.springframework.stereotype.Component;

@Component
public class ShortCodeGenerator {

    private static final String LETTERS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String DIGITS = "0123456789";
    private static final String CHARACTERS = LETTERS + DIGITS;

    private static final SecureRandom RANDOM = new SecureRandom();

    public String generate() {
        char[] code = new char[8];
        code[0] = LETTERS.charAt(RANDOM.nextInt(LETTERS.length()));
        code[1] = DIGITS.charAt(RANDOM.nextInt(DIGITS.length()));

        for (int i = 2; i < code.length; i++) {
            code[i] = CHARACTERS.charAt(
                    RANDOM.nextInt(CHARACTERS.length()));
        }

        for (int i = code.length - 1; i > 0; i--) {

            int j = RANDOM.nextInt(i + 1);
            char temp = code[i];
            code[i] = code[j];
            code[j] = temp;
        }

        return new String(code);
    }

}
