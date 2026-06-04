package com.donorconnect.inventoryservice.exception;

public class DuplicateInventoryException extends RuntimeException {
    public DuplicateInventoryException() { super(); }
    public DuplicateInventoryException(String message) { super(message); }
    public DuplicateInventoryException(String message, Throwable cause) { super(message, cause); }
}
