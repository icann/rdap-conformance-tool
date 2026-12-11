package org.icann.rdapconformance.validator.jsonschema;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Tree of schema violations. Pointers, messages, keywords and schema locations follow the format
 * historically produced by the Everit validator, on which the RDAP error code mapping relies.
 */
public class ValidationException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final StringBuilder pointerToViolation;
  private final String schemaLocation;
  private final transient Schema violatedSchema;
  private final List<ValidationException> causingExceptions;
  private final String keyword;

  public ValidationException(Schema violatedSchema, String message, String keyword,
      String schemaLocation) {
    this(violatedSchema, new StringBuilder("#"), message, Collections.emptyList(), keyword,
        schemaLocation);
  }

  ValidationException(Schema violatedSchema, StringBuilder pointerToViolation, String message,
      List<ValidationException> causingExceptions, String keyword, String schemaLocation) {
    super(message, null, false, false);
    this.violatedSchema = violatedSchema;
    this.pointerToViolation = pointerToViolation;
    this.causingExceptions = Collections.unmodifiableList(causingExceptions);
    this.keyword = keyword;
    this.schemaLocation = schemaLocation;
  }

  static ValidationException createWrappingException(Schema rootFailingSchema,
      List<ValidationException> failures) {
    int count = Math.max(1, failures.stream().mapToInt(ValidationException::getViolationCount).sum());
    return new ValidationException(rootFailingSchema, new StringBuilder("#"),
        count + " schema violations found", List.copyOf(failures), null,
        rootFailingSchema.getSchemaLocation());
  }

  public List<ValidationException> getCausingExceptions() {
    return causingExceptions;
  }

  @Override
  public String getMessage() {
    return getPointerToViolation() + ": " + super.getMessage();
  }

  public String getErrorMessage() {
    return super.getMessage();
  }

  public String getPointerToViolation() {
    return pointerToViolation == null ? null : pointerToViolation.toString();
  }

  public Schema getViolatedSchema() {
    return violatedSchema;
  }

  public String getKeyword() {
    return keyword;
  }

  public String getSchemaLocation() {
    return schemaLocation;
  }

  public int getViolationCount() {
    return Math.max(1, causingExceptions.stream().mapToInt(ValidationException::getViolationCount).sum());
  }

  ValidationException prepend(String fragment) {
    return prepend(fragment, this.violatedSchema);
  }

  /**
   * Prefixes the pointer of this violation (and, recursively, of its causes) with a fragment.
   * The escaped fragment is passed down to the causes, which escapes it a second time: this
   * mirrors the legacy behaviour byte for byte.
   */
  ValidationException prepend(String fragment, Schema violatedSchema) {
    String escaped = escape(fragment);
    StringBuilder newPointer = this.pointerToViolation.insert(1, '/').insert(2, escaped);
    List<ValidationException> prependedCauses = causingExceptions.stream()
        .map(exc -> exc.prepend(escaped))
        .collect(Collectors.toList());
    return new ValidationException(violatedSchema, newPointer, super.getMessage(), prependedCauses,
        this.keyword, this.schemaLocation);
  }

  static String escape(String token) {
    return token.replace("~", "~0")
        .replace("/", "~1")
        .replace("\\", "\\\\")
        .replace("\"", "\\\"");
  }
}
