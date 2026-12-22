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

    public record AccountSummary(
        String id,
        String username,
        String role,
        boolean enabled,
        boolean passwordChangeRequired,
        String createdAt
    ) {
    }

    public record CreateRequest(
        String username,
        String password,
        String confirmation,
        String role
    ) {
    }
}
