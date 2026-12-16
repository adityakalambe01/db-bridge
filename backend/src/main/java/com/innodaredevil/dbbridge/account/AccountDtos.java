package com.innodaredevil.dbbridge.account;

public final class AccountDtos {
    private AccountDtos() {
    }

    public record Status(
        String username,
        boolean passwordChangeRequired,
        boolean enabled
    ) {
    }

    public record ChangeRequest(
        String currentPassword,
        String username,
        String newPassword,
        String confirmation
    ) {
    }
}
