package org.icann.rdapconformance.validator.workflow.profile.tig_section.general;

import tools.jackson.databind.node.ObjectNode;
import org.icann.rdapconformance.validator.json.RdapJson;
import static org.icann.rdapconformance.validator.util.TestJson.object;

import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.net.URI;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TigValidation3Dot3And3Dot4_2024Test extends ProfileJsonValidationTestBase {

    public TigValidation3Dot3And3Dot4_2024Test() {
        super(
            "/validators/profile/tig_section/notices/valid.json",
            "tigSection_3_3_and_3_4_Validation");
    }

    @BeforeEach
    public void setUp() throws IOException {
        super.setUp();

        URI uri = URI.create("https://www.example.com/domain-names/registration-data-access-protocol/terms-service/index.xhtml");
        doReturn(uri).when(config).getUri();

        config = mock(RDAPValidatorConfiguration.class);
        doReturn(uri).when(config).getUri();
    }

    public ProfileJsonValidation getProfileValidation() {
        return new TigValidation3Dot3And3Dot4_2024(queryContext);
    }

    @Test
    public void tigSection_3_3_and_3_4_Validation_2024_61200() {
        ObjectNode link = object(jsonObject, "notices", 0, "links", 0);

        link.put("rel", "dummy");
        validate(-61200, RdapJson.toLegacyString(jsonObject), "The response must have one notice to the terms of service.");
    }

    @Test
    public void tigSection_3_3_and_3_4_Validation_2024_61201() {
        ObjectNode link = object(jsonObject, "notices", 0, "links", 0);

        link.put("href", "dummy");
        validate(-61201, RdapJson.toLegacyString(link), "This link must have an href.");
    }

    @Test
    public void tigSection_3_3_and_3_4_Validation_2024_61202() {
        ObjectNode link = object(jsonObject, "notices", 0, "links", 0);

        link.put("value", "dummy");
        validate(-61202, RdapJson.toLegacyString(link), "This link must have a value that is the same as the queried URI.");
    }

    @Test
    public void tigSection_3_3_and_3_4_Validation_2024_61202_CaseSensitive() {
        ObjectNode link = object(jsonObject, "notices", 0, "links", 0);

        // Same URI but different case — must trigger -61202 (case-sensitive)
        link.put("value", "HTTPS://WWW.EXAMPLE.COM/DOMAIN-NAMES/REGISTRATION-DATA-ACCESS-PROTOCOL/TERMS-SERVICE/INDEX.XHTML");
        validate(-61202, RdapJson.toLegacyString(link), "This link must have a value that is the same as the queried URI.");
    }
}
