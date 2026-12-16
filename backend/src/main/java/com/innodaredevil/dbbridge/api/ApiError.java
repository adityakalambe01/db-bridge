package com.innodaredevil.dbbridge.api;

import java.time.Instant;

public record ApiError(
    String code,
    String message,
    Instant timestamp,
    String path
) {
}
