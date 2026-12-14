package org.icann.rdapconformance.validator.schema;

import java.util.List;
import org.icann.rdapconformance.validator.jsonschema.ReferenceSchema;
import org.icann.rdapconformance.validator.jsonschema.Schema;

public class ReferenceSchemaNode extends SchemaNode {

  private final ReferenceSchema referenceSchema;

  protected ReferenceSchemaNode(SchemaNode parentNode, Schema schema) {
    super(parentNode, schema);
    this.referenceSchema = (ReferenceSchema)schema;
  }

  @Override
  public List<SchemaNode> getChildren() {
    return List.of(getChild());
  }

  public SchemaNode getChild() {
    return create(this, referenceSchema.getReferredSchema());
  }
}
