package org.icann.rdapconformance.validator.workflow.profile.tig_section.general;

import org.icann.rdapconformance.validator.json.RdapJson;

import static org.icann.rdapconformance.validator.util.TestJson.array;
import static org.icann.rdapconformance.validator.util.TestJson.object;

import org.icann.rdapconformance.validator.SchemaValidator;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.junit.jupiter.api.Test;

public class TigValidation3Dot3And3Dot4Test extends ProfileJsonValidationTestBase {

  public TigValidation3Dot3And3Dot4Test() {
    super(
        "/validators/profile/tig_section/notices/valid.json",
        "tigSection_3_3_and_3_4_Validation");
  }

  public ProfileJsonValidation getProfileValidation() {
    return new TigValidation3Dot3And3Dot4(queryContext);
  }

  /**
   * 8.1.7.
   */
  @Test
  public void tigSection_3_3_and_3_4_Validation() {
    object(jsonObject, "notices", 0).remove("links");
    validate(-20700, "#/notices:" + RdapJson.toLegacyString(array(jsonObject, "notices")),
        "A links object was not found in the "
            + "notices object in the "
            + "topmost object. See section 3.3 and 3.4 of the "
            + "RDAP_Technical_Implementation_Guide_2_1.");
  }
}
