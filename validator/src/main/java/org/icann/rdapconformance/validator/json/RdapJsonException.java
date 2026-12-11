package org.icann.rdapconformance.validator.json;

/**
 * Raised for invalid JSON input or unresolvable JSON pointers.
 */
public class RdapJsonException extends RuntimeException {

  public RdapJsonException(String message) {
    super(message);
  }

  public RdapJsonException(String message, Throwable cause) {
    super(message, cause);
  }
}
