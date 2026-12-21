package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.ProvisionedThroughputExceededException;
import software.amazon.awssdk.services.dynamodb.model.RequestLimitExceededException;
import software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException;

final class DynamoDbErrors {
    private DynamoDbErrors() {}

    static ConnectorException translate(Throwable error, String context) {
        if (error instanceof ConnectorException connectorError) {
            return connectorError;
        }
        if (error instanceof ApiCallTimeoutException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.TIMEOUT,
                "DYNAMODB_TIMEOUT", true,
                "DynamoDB request timed out during " + context, error);
        }
        if (error instanceof ProvisionedThroughputExceededException
            || error instanceof RequestLimitExceededException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "DYNAMODB_THROTTLED", true,
                "DynamoDB throttled request during " + context, error);
        }
        if (error instanceof ResourceNotFoundException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                "DYNAMODB_RESOURCE_NOT_FOUND", false,
                "DynamoDB table or resource not found during " + context, error);
        }
        if (error instanceof DynamoDbException ddbError) {
            String code = ddbError.awsErrorDetails() == null
                ? "" : ddbError.awsErrorDetails().errorCode();
            if ("AccessDeniedException".equals(code) || "UnauthorizedException".equals(code)) {
                return new ConnectorException(
                    ConnectorException.ErrorCategory.AUTHORIZATION,
                    "DYNAMODB_IAM_DENIED", false,
                    "IAM denied DynamoDB permission during " + context, error);
            }
            if ("UnrecognizedClientException".equals(code)
                || "InvalidSignatureException".equals(code)
                || "ExpiredTokenException".equals(code)) {
                return new ConnectorException(
                    ConnectorException.ErrorCategory.AUTHENTICATION,
                    "DYNAMODB_AUTH", false,
                    "AWS credentials rejected during " + context, error);
            }
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA,
                code.isBlank() ? "DYNAMODB_ERROR" : code,
                ddbError.retryable(),
                "DynamoDB request failed during " + context, error);
        }
        if (error instanceof SdkClientException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                "DYNAMODB_CLIENT_ERROR", true,
                "DynamoDB client error during " + context, error);
        }
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONNECTION,
            "DYNAMODB_ERROR", true,
            "DynamoDB operation failed during " + context, error);
    }

    static ConnectorException dataError(String code, String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false, detail);
    }
}
