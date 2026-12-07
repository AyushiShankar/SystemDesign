package com.systemDesign.service;

import org.springframework.stereotype.Service;

@Service
public class Base62Encoder {

    private static final String CHARS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    public String encode(Long id) {
        if (id == 0)
            return "0";

        StringBuilder code = new StringBuilder();

        while (id > 0) {
            code.append(CHARS.charAt((int) (id % 62)));

            id /= 62;
        }

        return code.reverse().toString();

    }

}
