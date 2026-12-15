package org.icann.rdapconformance.validator.jsonschema;

import java.util.Collection;

/**
 * {@code allOf} / {@code anyOf} / {@code oneOf} keywords. A synthetic {@code allOf} is also used
 * when a schema object holds several independent validation groups (e.g. {@code type} and
 * {@code enum}), and an {@code anyOf} for {@code "type": [...]} arrays.
 */
public class CombinedSchema extends Schema {

  public enum Criterion {
    ALL_OF("allOf"), ANY_OF("anyOf"), ONE_OF("oneOf");

    private final String keyword;

    Criterion(String keyword) {
      this.keyword = keyword;
    }

    public String getKeyword() {
      return keyword;
    }
  }

  Criterion criterion;
  Collection<Schema> subschemas;
  boolean synthetic;

  public Criterion getCriterion() {
    return criterion;
  }

  public Collection<Schema> getSubschemas() {
    return subschemas;
  }

  public boolean isSynthetic() {
    return synthetic;
  }
}
