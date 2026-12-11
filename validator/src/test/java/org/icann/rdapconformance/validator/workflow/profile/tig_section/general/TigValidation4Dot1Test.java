package org.icann.rdapconformance.validator.workflow.profile.tig_section.general;

import org.icann.rdapconformance.validator.util.TestJson;

import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.ArrayNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import static org.icann.rdapconformance.validator.util.TestJson.array;

import java.util.List;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.junit.jupiter.api.Test;

public class TigValidation4Dot1Test extends ProfileJsonValidationTestBase {

  public TigValidation4Dot1Test() {
    super(
        "/validators/domain/valid.json",
        "tigSection_4_1_Validation");
  }

  public ProfileJsonValidation getProfileValidation() {
    return new TigValidation4Dot1(queryContext);
  }

  /**
   * 8.1.8
   */
  @Test
  public void tigSection_4_1_Validation() {
    List<Object> addressArray = List.of(
        "adr",
        RdapJson.createObject(),
        "text",
        List.of(0));
    ArrayNode vcardArray =
        array(jsonObject, "entities", 0, "vcardArray", 1);
    TestJson.put(vcardArray, 2, addressArray);
    validate(-20800, "#/entities/0/vcardArray/1/2:[\"adr\",{},\"text\",[0]]",
        "An entity with a non-structured address was found. See section 4.1 of the TIG.");
  }
}
