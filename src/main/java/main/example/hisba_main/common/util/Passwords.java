package main.example.hisba_main.common.util;

import java.nio.charset.StandardCharsets;

public final class Passwords {

    public static final int MAX_BYTES = 72;

    private Passwords() {
    }

    public static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
