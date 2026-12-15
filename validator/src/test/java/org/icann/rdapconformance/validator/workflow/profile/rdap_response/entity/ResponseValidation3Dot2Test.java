package org.icann.rdapconformance.validator.workflow.profile.rdap_response.entity;

import org.icann.rdapconformance.validator.util.TestJson;

import tools.jackson.databind.node.ObjectNode;
import org.icann.rdapconformance.validator.json.RdapJson;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.util.Map;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.icann.rdapconformance.validator.workflow.profile.ProfileValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

public class ResponseValidation3Dot2Test extends ProfileJsonValidationTestBase {

  private RDAPValidatorConfiguration config;


  public ResponseValidation3Dot2Test() {
    super("/validators/entity/valid.json", "rdapResponseProfile_3_2_Validation");
  }

  public static Object[][] roleVcardIndex() {
    return new Object[][]{{"administrative", 1}, {"administrative", 2}, {"administrative", 3},
        {"technical", 1}, {"technical", 2}, {"technical", 3}};
  }

  @BeforeEach
  public void setUp() throws IOException {
    super.setUp();

    // Create mock config
    config = mock(RDAPValidatorConfiguration.class);
    doReturn(true).when(config).isGtldRegistry();

    // Recreate QueryContext with our mocked config
    queryContext = org.icann.rdapconformance.validator.QueryContext.forTesting(rdapContent, results, config);
    queryContext.setQueryType(RDAPQueryType.ENTITY);
  }

  public ProfileValidation getProfileValidation() {
    return new ResponseValidation3Dot2(queryContext);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("roleVcardIndex")
  public void testValidate_vcardDoesNotContainMemberButNotARelevantRole_isOk(String role,
      int index) {
    removeKey(String.format("$['entities'][0]['vcardArray'][1][%d]", index));
    validate();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("roleVcardIndex")
  public void testValidate_vcardDoesNotContainMember_AddResults60101(String role, int index) {
    ObjectNode entity = RdapJson.parseObject(JsonPath
        .parse(RdapJson.toLegacyString(TestJson.objectFromMap((Map) getValue("$['entities'][0]"))))
        .delete(String.format("$['vcardArray'][1][%d]", index))
        .set("$['roles'][0]", role)
        .jsonString());  // json object to get the same order as the validation
    replaceValue("$['entities'][0]['roles'][0]", role);
    removeKey(String.format("$['entities'][0]['vcardArray'][1][%d]", index));
    validate(-60200, "#/entities/0:" + RdapJson.toLegacyString(entity),
        "The required members for entities with the administrative and technical roles "
            + "were not found. See section 3.2 of the RDAP_Response_Profile_2_1.");
  }

  @Test
  public void testDoLaunch() {
    queryContext.setQueryType(RDAPQueryType.HELP);
    assertThat(getProfileValidation().doLaunch()).isFalse();
    queryContext.setQueryType(RDAPQueryType.NAMESERVERS);
    assertThat(getProfileValidation().doLaunch()).isFalse();
    queryContext.setQueryType(RDAPQueryType.NAMESERVER);
    assertThat(getProfileValidation().doLaunch()).isFalse();
    queryContext.setQueryType(RDAPQueryType.DOMAIN);
    assertThat(getProfileValidation().doLaunch()).isFalse();
    queryContext.setQueryType(RDAPQueryType.ENTITY);
    assertThat(getProfileValidation().doLaunch()).isTrue();
    doReturn(false).when(config).isGtldRegistry();
    assertThat(getProfileValidation().doLaunch()).isFalse();
  }

}