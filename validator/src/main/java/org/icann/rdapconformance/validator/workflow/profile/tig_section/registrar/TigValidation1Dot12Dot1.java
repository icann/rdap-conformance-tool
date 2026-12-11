package org.icann.rdapconformance.validator.workflow.profile.tig_section.registrar;

import java.util.Set;

import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.customvalidator.IdnHostNameFormatValidator;
import org.icann.rdapconformance.validator.workflow.profile.ProfileJsonValidation;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.dataset.model.RegistrarId;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.json.RdapJsonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

public final class TigValidation1Dot12Dot1 extends ProfileJsonValidation {

  private final RDAPDatasetService datasetService;
  private final RDAPQueryType queryType;
  private final QueryContext queryContext;
  private static final Set<RDAPQueryType> AUTHORIZED_QUERY_TYPES = Set.of(
      RDAPQueryType.DOMAIN,
      RDAPQueryType.NAMESERVER,
      RDAPQueryType.ENTITY
  );
  private static final IdnHostNameFormatValidator DOMAIN_VALIDATOR = new IdnHostNameFormatValidator();

  public TigValidation1Dot12Dot1(QueryContext queryContext) {
    super(queryContext.getRdapResponseData(), queryContext.getResults());
    this.datasetService = queryContext.getDatasetService();
    this.queryType = queryContext.getQueryType();
    this.queryContext = queryContext;
  }

  @Override
  public String getGroupName() {
    return "tigSection_1_12_1_Validation";
  }

  @Override
  protected boolean doValidate() {
    Set<String> publicIdsPaths = getPointerFromJPath(
            "$.entities[?(@.roles contains 'registrar')]..publicIds.*");
    for (String jsonPointer : publicIdsPaths) {
      if (!checkPublicId(jsonPointer, (ObjectNode) RdapJson.query(json, jsonPointer))) {
        return false;
      }
    }
    return true;
  }

  private boolean checkPublicId(String jsonPointer, ObjectNode publicId) {
      if (!publicId.has("identifier")) {
        RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
            .code(-26100)
            .value(getResultValue(jsonPointer))
            .message("An identifier in the publicIds within the entity data "
                + "structure with the registrar role was not found. See section 1.12.1 of the "
                + "RDAP_Technical_Implementation_Guide_2_1.");

        results.add(builder.build(queryContext));
        return false;
      } else {
        int identifier = getInt(publicId, "identifier");
        RegistrarId registrarId = datasetService.get(RegistrarId.class);
        if (!registrarId.containsId(identifier)) {
          RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
              .code(-26101)
              .value(getResultValue(jsonPointer + "/identifier"))
              .message("The registrar identifier is not included in the registrarId. "
                  + "See section 1.12.1 of the RDAP_Technical_Implementation_Guide_2_1.");

          results.add(builder.build(queryContext));
          return false;
        }

        RegistrarId.Record record = registrarId.getById(identifier);
        if (!record.getRdapUrl().isBlank() && !record.getRdapUrl().startsWith("https")) {
          RDAPValidationResult.Builder builder = RDAPValidationResult.builder()
              .code(-26102)
              .value(jsonPointer + "/identifier" + ":" + record)
              .message("One or more of the base URLs for the registrar contain a "
                      + "schema different from https. See section 1.2 of the RDAP_Technical_Implementation_Guide_2_1.");

          results.add(builder.build(queryContext));
          return false;
        }

        // -26103 check — only for gTLD registry domain queries
        if (queryType.equals(RDAPQueryType.DOMAIN)
                && queryContext.getConfig().isGtldRegistry()
                && record.isAccredited()
                && !record.getRdapUrl().isBlank()) {
          return checkRegistrarReferralLink(record.getRdapUrl());
        }
      }
    return true;
  }

  /**
   * Validates that the RDAP response contains a valid registrar referral link for gTLD registry
   * domain queries. Specifically, checks that at least one link with {@code rel} containing
   * {@code "related"} has an {@code href} that starts with the registrar's RDAP base URL
   * (as registered in the IANA registrar-ids dataset) followed by a valid domain name.
   * <p>If no valid referral link is found, a validation result with code {@code -26103} is added.
   * @param registrarBaseUrl the registrar's RDAP base URL from the IANA dataset
   *       (e.g. {@code https://www.example-registrar.com/rdap/domain/}).
   *       This value is used directly as the expected href prefix.
   * @return {@code true} if a valid referral link is found; {@code false} otherwise
   * */
  private boolean checkRegistrarReferralLink(String registrarBaseUrl) {
    String expectedPrefix = registrarBaseUrl.endsWith("/")
            ? registrarBaseUrl
            : registrarBaseUrl + "/";

    // Only strip a leading RDAP path segment from the href remainder when the
    // registrar's IANA base URL did NOT already include that segment. Otherwise
    // a malformed href with a duplicated segment (e.g. .../rdap/domain/domain/x)
    // would be silently accepted.
    boolean baseAlreadyHasRdapSegment = endsWithRdapPathSegment(expectedPrefix);

    Set<String> relatedLinkPointers = getPointerFromJPath(
            "$.links[?(@.rel contains 'related')]");

    for (String linkPointer : relatedLinkPointers) {
      JsonNode hrefObj = RdapJson.query(json, linkPointer + "/href");
      if (hrefObj != null
              && isValidReferralHref(RdapJson.valueToString(hrefObj), expectedPrefix, baseAlreadyHasRdapSegment)) {
        return true;
      }
    }

    // No valid referral link found
    String foundHref = relatedLinkPointers.stream()
            .map(p -> {
              JsonNode o = RdapJson.query(json, p + "/href");
              return o != null ? RdapJson.valueToString(o) : "";
            })
            .findFirst()
            .orElse("");

    results.add(RDAPValidationResult.builder()
            .code(-26103)
            .value(foundHref)
            .message("Referral to registrar is either unregistered with IANA or invalid.")
            .build(queryContext));

    return false;
  }

  /**
   * Checks whether a single link href is a valid registrar referral: it must start
   * with the expected IANA base URL prefix and be followed by a valid domain name.
   */
  private static boolean isValidReferralHref(String href, String expectedPrefix,
      boolean baseAlreadyHasRdapSegment) {
    if (!href.startsWith(expectedPrefix)) {
      return false;
    }

    String afterPrefix = href.substring(expectedPrefix.length());
    String domainPart = baseAlreadyHasRdapSegment
            ? afterPrefix                       // do not strip again
            : stripRdapPathPrefix(afterPrefix); // strip domain/, nameserver/, etc.

    if (domainPart.endsWith("/")) {
      domainPart = domainPart.substring(0, domainPart.length() - 1);
    }

    return !domainPart.isBlank() && DOMAIN_VALIDATOR.validate(domainPart).isEmpty();
  }

  private static final Set<String> RDAP_PATH_SEGMENTS = Set.of(
          "domain/", "nameserver/", "entity/", "help/", "ip/", "autnum/");

  private static boolean endsWithRdapPathSegment(String url) {
    for (String seg : RDAP_PATH_SEGMENTS) {
      if (url.endsWith(seg)) {
        return true;
      }
    }
    return false;
  }

  private static String stripRdapPathPrefix(String s) {
    for (String seg : RDAP_PATH_SEGMENTS) {
      if (s.startsWith(seg)) {
        return s.substring(seg.length());
      }
    }
    return s;
  }

  /**
   * {@code JSONObject#getInt(key)}: numbers are truncated to int, strings are parsed, anything
   * else fails.
   */
  private static int getInt(JsonNode object, String key) {
    JsonNode value = RdapJson.get(object, key);
    if (value.isNumber()) {
      return value.numberValue().intValue();
    }
    try {
      return Integer.parseInt(RdapJson.valueToString(value));
    } catch (NumberFormatException e) {
      throw new RdapJsonException("JSONObject[" + RdapJson.quote(key) + "] is not a int.", e);
    }
  }

  @Override
  public boolean doLaunch() {
    return AUTHORIZED_QUERY_TYPES.contains(queryType);
  }
}
