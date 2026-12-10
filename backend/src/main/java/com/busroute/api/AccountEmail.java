package com.busroute.api;

import java.util.Locale;

final class AccountEmail {
    private AccountEmail() {}

    static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
