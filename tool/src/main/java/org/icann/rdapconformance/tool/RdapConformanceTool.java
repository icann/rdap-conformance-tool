package org.icann.rdapconformance.tool;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.security.Security;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import tools.jackson.databind.node.ObjectNode;

import org.apache.commons.lang3.SystemUtils;
import org.icann.rdapconformance.validator.jsonschema.format.IPV4Validator;
import org.icann.rdapconformance.validator.jsonschema.format.IPV6Validator;
import org.icann.rdapconformance.validator.CommonUtils;
import org.icann.rdapconformance.validator.DNSCacheResolver;
import org.icann.rdapconformance.validator.DomainLabelUtils;
import org.icann.rdapconformance.validator.ProgressCallback;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.SsrfBlocklist;
import org.icann.rdapconformance.validator.SsrfHostBlocklist;
import org.icann.rdapconformance.validator.ToolResult;
import org.icann.rdapconformance.validator.json.RdapJson;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetService;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPQueryType;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResultFile;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidator;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.slf4j.LoggerFactory;
import org.icann.rdapconformance.tool.progress.ProgressTracker;
import org.icann.rdapconformance.tool.progress.ProgressPhase;
import picocli.CommandLine;
import picocli.CommandLine.ArgGroup;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import org.icann.rdapconformance.validator.configuration.ConfigurationFile;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.workflow.FileSystem;
import org.icann.rdapconformance.validator.workflow.LocalFileSystem;
import org.icann.rdapconformance.validator.workflow.ValidatorWorkflow;
import org.icann.rdapconformance.validator.workflow.rdap.file.RDAPFileValidator;
import org.icann.rdapconformance.validator.workflow.rdap.http.RDAPHttpQueryTypeProcessor;
import org.icann.rdapconformance.validator.workflow.rdap.http.RDAPHttpValidator;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPDatasetServiceImpl;

import static java.net.IDN.toASCII;
import static java.net.URLDecoder.decode;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.icann.rdapconformance.validator.CommonUtils.*;


/**
 * Main entry point and orchestrator for the RDAP Conformance Tool.
 *
 * <p>This class serves as the primary command-line interface and coordination hub for RDAP
 * (Registration Data Access Protocol) validation. It handles:</p>
 *
 * <ul>
 *   <li>Command-line argument parsing using picocli</li>
 *   <li>Configuration of logging levels and verbose mode</li>
 *   <li>Initialization of IANA datasets required for validation</li>
 *   <li>Coordination of IPv4 and IPv6 validation rounds</li>
 *   <li>Progress tracking and user feedback</li>
 *   <li>Results file generation and output</li>
 * </ul>
 *
 * <p>The tool can validate RDAP responses from live servers via HTTP or from local JSON files.
 * It supports both gTLD registry and registrar profiles, with options for different RDAP
 * profile versions (February 2024).</p>
 *
 * <p><strong>For Web Applications: Use {@link RdapWebValidator} instead</strong></p>
 * <pre>{@code
 * // Safe for web applications:
 * RdapWebValidator validator = new RdapWebValidator("https://rdap.example.com/domain/test.example");
 * RDAPValidatorResults results = validator.validate();
 * }</pre>
 *
 * <p>CLI Usage example:</p>
 * <pre>
 * java -jar rdapct.jar -v -c config.json --gtld-registrar
 *      --use-rdap-profile-february-2024 https://rdap.example.com/domain/example.com
 * </pre>
 *
 * @see RDAPValidatorConfiguration
 * @see RDAPHttpValidator
 * @see RDAPFileValidator
 * @see RdapWebValidator
 * @since 1.0.0
 */
@Command(name = "rdap-conformance-tool", versionProvider = org.icann.rdapconformance.tool.VersionProvider.class, mixinStandardHelpOptions = true)
public class RdapConformanceTool implements RDAPValidatorConfiguration, Callable<Integer> {

  private static final String DEFAULT_LOG_LEVEL_PROPERTY = "defaultLogLevel";
  private static final String RDAP_PACKAGE = "org.icann.rdapconformance";
  private static final String PACKAGE_LOG_LEVEL_PROPERTY = "logging.level." + RDAP_PACKAGE;
  private static final String LEVEL_ERROR = "ERROR";
  private static final String LEVEL_INFO = "INFO";
  private static final String LEVEL_WARN = "WARN";
  private static final String LEVEL_DEBUG = "DEBUG";

  // Static initializer to set default log level before any logger initialization
  static {
    // Set a fallback default that will be overridden by the call() method if needed
    if (System.getProperty(DEFAULT_LOG_LEVEL_PROPERTY) == null) {
      System.setProperty(DEFAULT_LOG_LEVEL_PROPERTY, LEVEL_ERROR);
    }
  }

  // Create a logger
  private static final org.slf4j.Logger logger = LoggerFactory.getLogger(RdapConformanceTool.class);
  public static final int PRETTY_PRINT_INDENT = 2;
  private static final String EMPTY_JSON_ARRAY = "[]";
  
  // Progress tracking constants
  private static final int DATASETS_COUNT = 13;
  private static final int OPERATIONS_PER_DATASET = 2;  // download + parse
  private static final int DATASET_TOTAL_STEPS = DATASETS_COUNT * OPERATIONS_PER_DATASET;
  private static final int ESTIMATED_VALIDATIONS_PER_ROUND = 75;

  @Parameters(paramLabel = "RDAP_URI", description = "The URI to be tested", index = "0")
  URI uri;

  private FileSystem fileSystem = new LocalFileSystem();

  // QueryContext for managing all validation components in a thread-safe manner
  QueryContext queryContext;

  @Option(names = {"-c", "--config"}, description = "Definition file", required = true)
  String configurationFile;

  @Option(names = {"--timeout"},
      description = "Timeout for connecting to the server", defaultValue = "20")
  private int timeout = 20;

  @Option(names = {"--maximum-redirects"},
      description = "Maximum number of redirects to follow", defaultValue = "3")
  private int maxRedirects = 3;

  @Option(names = {"--use-local-datasets"},
      description = "Use locally-persisted datasets", defaultValue = "false")
  private boolean useLocalDatasets = false;

  @Option(names = {"--results-file"}, description = "File to store the validation results",  hidden = true)
  private String resultsFile;

  // IP version queries group
  @ArgGroup(exclusive = true)
  private IpVersionQueriesOptions ipVersionOptions;

  // Default values when neither option is specified
  private boolean executeIPv4Queries = true;
  private boolean executeIPv6Queries = true;

  @Option(names = {"--additional-conformance-queries"}, description = "Additional queries '/help' and 'not-a-domain.invalid' to be issued")
  private boolean additionalConformanceQueries = false;

  @ArgGroup(exclusive = false)
  private DependantRdapProfileGtld dependantRdapProfileGtld = new DependantRdapProfileGtld();

  @Option(names = {"--query-type"}, hidden = true)
  RDAPQueryType queryType;

  @Option(names = {"-v", "--verbose"}, description = "display all logs")
  private boolean isVerbose = false;

  @Option(names = {"--logging"}, description = "Set logging level (CLI, INFO, DEBUG, ERROR, VERBOSE)", defaultValue = "CLI")
  private LoggingLevel loggingLevel = LoggingLevel.CLI;

  @Option(names = {"--dns-resolver"},
          description = "Custom DNS resolver IP address (e.g., 8.8.8.8 or 2001:4860:4860::8888)")
  private String customDnsResolver;

  @Option(names = {"--ssrf-allowed-hosts"},
          description = "Hosts/IPs to allow through SSRF protection (for QA/testing environments). " +
                  "Can be specified multiple times.",
          paramLabel = "HOST",
          hidden = true)
  private List<String> ssrfAllowedHosts = new java.util.ArrayList<>();

  @Option(names = {"--ssrf-blocked-cidrs-file"},
          description = "File with CIDR ranges (one per line, '#' comments) that SSRF protection must treat " +
                  "as internal even though they are publicly routable (e.g. the organisation's own address space).",
          paramLabel = "FILE",
          hidden = true)
  private File ssrfBlockedCidrsFile;

  @Option(names = {"--ssrf-blocked-hosts-file"},
          description = "File with hostnames (one per line, '#' comments) that SSRF protection must refuse to " +
                  "connect to. Exact names (icann.org) or prefix wildcards (*.icann.org, subdomains only).",
          paramLabel = "FILE",
          hidden = true)
  private File ssrfBlockedHostsFile;

  // Progress tracking
  private ProgressTracker progressTracker;
  private boolean showProgress = true; // Default to true for CLI usage

  private boolean networkEnabled  = true;

  // IP version query options as mutually exclusive group
  private static class IpVersionQueriesOptions {
    @Option(names = {"--no-ipv4-queries"}, description = "No queries over IPv4 are to be issued")
    private boolean noIPv4Queries;

    @Option(names = {"--no-ipv6-queries"}, description = "No queries over IPv6 are to be issued")
    private boolean noIPv6Queries;
  }

/**
 * Sets the configuration file path for validation rules and settings.
 *
 * @param configurationFile the path to the configuration file
 */
public void setConfigurationFile(String configurationFile) {
    this.configurationFile = configurationFile;
}

/**
 * Sets the timeout for HTTP connections in seconds.
 *
 * @param timeout the connection timeout in seconds
 */
public void setTimeout(int timeout) {
    this.timeout = timeout;
}

/**
 * Sets the maximum number of HTTP redirects to follow.
 *
 * @param maxRedirects the maximum number of redirects (default: 3)
 */
public void setMaxRedirects(int maxRedirects) {
    this.maxRedirects = maxRedirects;
}

/**
 * Configures whether to use locally cached datasets instead of downloading from IANA.
 *
 * @param useLocalDatasets true to use local datasets, false to download fresh data
 */
public void setUseLocalDatasets(boolean useLocalDatasets) {
    this.useLocalDatasets = useLocalDatasets;
}

/**
 * Sets the path for the validation results file.
 *
 * @param resultsFile the file path where results will be written
 */
public void setResultsFile(String resultsFile) {
    this.resultsFile = resultsFile;
}

/**
 * Configures whether to execute validation queries over IPv4.
 * Automatically enables IPv6 if both protocols would be disabled.
 *
 * @param executeIPv4Queries true to enable IPv4 queries, false to disable
 */
public void setExecuteIPv4Queries(boolean executeIPv4Queries) {
    this.executeIPv4Queries = executeIPv4Queries;
    // Ensure at least one protocol is enabled - if disabling IPv4, enable IPv6
    if (!executeIPv4Queries && !this.executeIPv6Queries) {
        this.executeIPv6Queries = true;
    }
}

/**
 * Configures whether to execute validation queries over IPv6.
 * Automatically enables IPv4 if both protocols would be disabled.
 *
 * @param executeIPv6Queries true to enable IPv6 queries, false to disable
 */
public void setExecuteIPv6Queries(boolean executeIPv6Queries) {
    this.executeIPv6Queries = executeIPv6Queries;
    // Ensure at least one protocol is enabled - if disabling IPv6, enable IPv4
    if (!executeIPv6Queries && !this.executeIPv4Queries) {
        this.executeIPv4Queries = true;
    }
}

/**
 * Configures whether to execute additional conformance queries (/help and invalid domain).
 *
 * @param additionalConformanceQueries true to enable additional queries
 */
public void setAdditionalConformanceQueries(boolean additionalConformanceQueries) {
    this.additionalConformanceQueries = additionalConformanceQueries;
}

/**
 * Sets whether to use the RDAP Profile February 2024 specification.
 *
 * @param value true to use February 2024 profile
 */
public void setUseRdapProfileFeb2024(boolean value) {
    this.dependantRdapProfileGtld.exclusiveRdapProfile.dependantRdapProfile.useRdapProfileFeb2024 = value;
}

/**
 * Enables the gTLD Profile v3 scope (2024 profile minus -61000/-62000).
 */
public void setUseGtldProfileV3(boolean value) {
  this.dependantRdapProfileGtld.exclusiveRdapProfile.dependantRdapProfile.useGtldProfileV3 = value;
}

/**
 * Configures validation for gTLD registry responses.
 *
 * @param value true to validate as gTLD registry
 */
public void setGtldRegistry(boolean value) {
    this.dependantRdapProfileGtld.exclusiveRdapProfile.exclusiveGtldType.dependantRegistryThin.gtldRegistry = value;
}

/**
 * Configures validation for gTLD registrar responses.
 *
 * @param value true to validate as gTLD registrar
 */
public void setGtldRegistrar(boolean value) {
    this.dependantRdapProfileGtld.exclusiveRdapProfile.exclusiveGtldType.gtldRegistrar = value;
}

/**
 * Sets whether the TLD uses the thin registry model.
 *
 * @param value true if using thin model, false for thick model
 */
public void setThin(boolean value) {
    this.dependantRdapProfileGtld.exclusiveRdapProfile.exclusiveGtldType.dependantRegistryThin.thin = value;
}

/**
 * Configures verbose output mode. When enabled, shows DEBUG level logs and disables progress bar.
 *
 * @param isVerbose true to enable verbose output
 */
public void setVerbose(boolean isVerbose) {
    this.isVerbose = isVerbose;
}

/**
 * Sets the logging level for the RDAP conformance validation.
 *
 * @param loggingLevel the logging level to set (CLI, INFO, DEBUG, ERROR, VERBOSE)
 */
public void setLogging(LoggingLevel loggingLevel) {
    this.loggingLevel = loggingLevel;
}

/**
 * Sets whether to display progress information during validation.
 *
 * @param showProgress true to show progress bar/updates
 */
public void setShowProgress(boolean showProgress) {
    this.showProgress = showProgress;
}


  /**
   * Main execution method for the RDAP Conformance Tool.
   *
   * <p>This method orchestrates the complete validation workflow:</p>
   * <ol>
   *   <li>Configures logging based on verbose flag and system properties</li>
   *   <li>Initializes IANA datasets required for validation</li>
   *   <li>Performs DNS resolution for target hostnames</li>
   *   <li>Executes validation queries over IPv4 and/or IPv6</li>
   *   <li>Generates and writes validation results</li>
   * </ol>
   *
   * <p>The tool validates RDAP responses against the appropriate specification profile
   * (February 2024) and generates a comprehensive results file containing
   * errors, warnings, and validation details.</p>
   *
   * @return exit code: 0 for success, non-zero for various error conditions
   * @throws Exception if validation cannot be completed due to configuration or system errors
   * @see ToolResult for possible exit codes
   */

  public void setCustomDnsResolver(String customDnsResolver) {
      this.customDnsResolver = customDnsResolver;
  }

  public String getCustomDnsResolver() {
      return this.customDnsResolver;
  }

  @Override
  public List<String> getSsrfAllowedHosts() {
    return ssrfAllowedHosts;
  }

  /**
   * Returns the CIDR ranges listed in {@code --ssrf-blocked-cidrs-file} (empty when not given).
   * The file is validated up front in {@link #call()} so an unreadable or malformed file fails fast
   * with {@link ToolResult#BAD_USER_INPUT} instead of silently running without the blocklist.
   */
  @Override
  public List<String> getSsrfBlockedCidrs() {
    if (ssrfBlockedCidrsFile == null) {
      return List.of();
    }
    try {
      return SsrfBlocklist.readCidrFile(ssrfBlockedCidrsFile.toPath());
    } catch (IOException e) {
      throw new IllegalStateException("Cannot read --ssrf-blocked-cidrs-file " + ssrfBlockedCidrsFile, e);
    }
  }

  public void setSsrfBlockedCidrsFile(File file) {
    this.ssrfBlockedCidrsFile = file;
  }

  /** @return an error message if the SSRF blocklist inputs are unusable, otherwise {@code null}. */
  private String validateSsrfBlockedCidrs() {
    try {
      SsrfBlocklist.of(getSsrfBlockedCidrs());
      return null;
    } catch (IllegalStateException e) {
      return e.getMessage() + (e.getCause() != null ? " (" + e.getCause().getMessage() + ")" : "");
    } catch (IllegalArgumentException e) {
      return "Invalid SSRF blocked CIDR: " + e.getMessage();
    }
  }

  /**
   * Returns the hostnames / wildcards listed in {@code --ssrf-blocked-hosts-file} (empty when not
   * given). Validated up front in {@link #call()} like the CIDR file.
   */
  @Override
  public List<String> getSsrfBlockedHosts() {
    if (ssrfBlockedHostsFile == null) {
      return List.of();
    }
    try {
      return SsrfHostBlocklist.readHostFile(ssrfBlockedHostsFile.toPath());
    } catch (IOException e) {
      throw new IllegalStateException("Cannot read --ssrf-blocked-hosts-file " + ssrfBlockedHostsFile, e);
    }
  }

  public void setSsrfBlockedHostsFile(File file) {
    this.ssrfBlockedHostsFile = file;
  }

  /** @return an error message if the SSRF hostname blocklist inputs are unusable, otherwise {@code null}. */
  private String validateSsrfBlockedHosts() {
    try {
      SsrfHostBlocklist.of(getSsrfBlockedHosts());
      return null;
    } catch (IllegalStateException e) {
      return e.getMessage() + (e.getCause() != null ? " (" + e.getCause().getMessage() + ")" : "");
    } catch (IllegalArgumentException e) {
      return "Invalid SSRF blocked host: " + e.getMessage();
    }
  }

  @Override
  public Integer call() throws Exception {
    // Configure logging based on the new logging level system
    // Legacy -v flag overrides --logging setting and enables VERBOSE mode
    LoggingLevel effectiveLevel = isVerbose ? LoggingLevel.VERBOSE : loggingLevel;

    // Configure logging and progress bar based on effective logging level
    switch (effectiveLevel) {
      case CLI:
        // CLI mode: Keep progress bar, minimal logging (ERROR level for both root and rdapconformance)
        showProgress = true;
        System.setProperty(DEFAULT_LOG_LEVEL_PROPERTY, LEVEL_ERROR);
        System.setProperty(PACKAGE_LOG_LEVEL_PROPERTY, LEVEL_ERROR);
        break;
      case INFO:
        // INFO mode: No progress bar, INFO level for rdapconformance, ERROR for root
        showProgress = false;
        System.setProperty(DEFAULT_LOG_LEVEL_PROPERTY, LEVEL_ERROR);
        System.setProperty(PACKAGE_LOG_LEVEL_PROPERTY, LEVEL_INFO);
        break;
      case DEBUG:
        // DEBUG mode: No progress bar, DEBUG level for rdapconformance, ERROR for root
        showProgress = false;
        System.setProperty(DEFAULT_LOG_LEVEL_PROPERTY, LEVEL_ERROR);
        System.setProperty(PACKAGE_LOG_LEVEL_PROPERTY, LEVEL_DEBUG);
        break;
      case ERROR:
        // ERROR mode: No progress bar, ERROR level for both root and rdapconformance
        showProgress = false;
        System.setProperty(DEFAULT_LOG_LEVEL_PROPERTY, LEVEL_ERROR);
        System.setProperty(PACKAGE_LOG_LEVEL_PROPERTY, LEVEL_ERROR);
        break;
      case VERBOSE:
        // VERBOSE mode: No progress bar, DEBUG level for everything (legacy -v behavior)
        showProgress = false;
        System.setProperty(DEFAULT_LOG_LEVEL_PROPERTY, LEVEL_DEBUG);
        // Clear package-specific setting to use root level
        System.clearProperty(PACKAGE_LOG_LEVEL_PROPERTY);
        break;
    }

    // Force logback reconfiguration to pick up the new properties
    try {
      LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
      JoranConfigurator configurator = new JoranConfigurator();
      configurator.setContext(context);
      context.reset();
      // Use the default logback.xml from classpath
      configurator.doConfigure(getClass().getClassLoader().getResourceAsStream("logback.xml"));
      applyLogLevelsFromProperties();
    } catch (Exception e) {
      // Fall back to programmatic setting if reconfiguration fails
      applyLogLevelsFromProperties();
    }

    // these must be set before we do anything else
    System.setProperty("com.sun.net.ssl.checkRevocation", "true");
    System.setProperty("com.sun.security.enableCRLDP", "true");
    Security.setProperty("ocsp.enable", "true");
    System.setProperty("jdk.tls.client.enableSessionTicketExtension", "false");
    System.setProperty("jdk.tls.disableCompression", "true");

    // All these have proved useful at one time or another in the past - Turn on whatever level you need for debugging
    //  System.setProperty("javax.net.debug", "all");
    //  System.setProperty("javax.net.debug", "ssl");
    //  System.setProperty("javax.net.debug", "ssl:handshake:verbose");
    //  System.setProperty("java.net.debug", "all");

    // Update executeIP*Queries based on command line options if provided
    if (ipVersionOptions != null) {
      if (ipVersionOptions.noIPv4Queries) {
        executeIPv4Queries = false;
        executeIPv6Queries = true;
      }
      if (ipVersionOptions.noIPv6Queries) {
        executeIPv6Queries = false;
        executeIPv4Queries = true;
      }
    }

    // we should never reach this point ... paranoid check
    if (!executeIPv4Queries && !executeIPv6Queries) {
      logger.error(ToolResult.BAD_USER_INPUT.getDescription());
      return ToolResult.BAD_USER_INPUT.getCode();
    }

    // Validate custom DNS resolver if provided
    if (customDnsResolver != null && !customDnsResolver.isEmpty() && !isValidIpAddress(customDnsResolver)) {
      logger.error(ToolResult.BAD_USER_INPUT.getDescription() + ": Invalid DNS resolver IP address format: " + customDnsResolver);
      return ToolResult.BAD_USER_INPUT.getCode();
    }

    // Validate SSRF blocked CIDR inputs (fail fast rather than run without the blocklist)
    String ssrfCidrError = validateSsrfBlockedCidrs();
    if (ssrfCidrError != null) {
      logger.error(ToolResult.BAD_USER_INPUT.getDescription() + ": " + ssrfCidrError);
      return ToolResult.BAD_USER_INPUT.getCode();
    }

    String ssrfHostError = validateSsrfBlockedHosts();
    if (ssrfHostError != null) {
      logger.error(ToolResult.BAD_USER_INPUT.getDescription() + ": " + ssrfHostError);
      return ToolResult.BAD_USER_INPUT.getCode();
    }

    // Initialize progress tracking if not in verbose mode (before DNS check so progress is visible)
    initializeProgressTracking();

    // DNS resolver initialization will be handled by QueryContext when it's created

    // No matter which validator, we need to initialize the dataset service
    RDAPDatasetService datasetService = initializeDataSetWithProgress();
    // if we couldn't do it - exit
    if(datasetService == null) {
      logger.error(ToolResult.DATASET_UNAVAILABLE.getDescription());
      return ToolResult.DATASET_UNAVAILABLE.getCode();
    }

    // First check if the configuration file exists
    if (!CommonUtils.configFileExists(this, fileSystem)) {
      logger.error(ToolResult.CONFIG_DOES_NOT_EXIST.getDescription());
      return ToolResult.CONFIG_DOES_NOT_EXIST.getCode();
    }

    // Setup the configuration file
    ConfigurationFile configFile = CommonUtils.verifyConfigFile(this, fileSystem);

    // Ensure the config file is valid, exit if invalid
    if( configFile == null) {
      logger.error(ToolResult.CONFIG_INVALID.getDescription());
      return ToolResult.CONFIG_INVALID.getCode();
    }

    // get the results file ready
    clean();

    // Create QueryContext as the central "world object" with all components
    // This includes DNS resolver initialization with any custom DNS server
    try {
      updateProgressPhase(ProgressPhase.DNS_RESOLUTION);
      queryContext = QueryContext.create(this, datasetService, new org.icann.rdapconformance.validator.workflow.rdap.http.RDAPHttpQuery(this), customDnsResolver);
      logger.debug("QueryContext created successfully with custom DNS server: {}", customDnsResolver);
    } catch (RuntimeException e) {
      logger.error("Failed to initialize QueryContext with DNS resolver: {}", e.getMessage());
      if (e.getMessage().contains("not responding")) {
          logger.error(ToolResult.BAD_USER_INPUT.getDescription() +
                       ": DNS server is not reachable: " + customDnsResolver);
      } else {
          logger.error(ToolResult.BAD_USER_INPUT.getDescription() +
                       ": Invalid DNS resolver IP address: " + customDnsResolver);
      }
      return ToolResult.BAD_USER_INPUT.getCode();
    }

    // Get the queryType - bail out if it is not correct
    RDAPHttpQueryTypeProcessor queryTypeProcessor = null;
    if (uri.getScheme() != null && uri.getScheme().toLowerCase().startsWith(HTTP)) {
      queryTypeProcessor = queryContext.getHttpQueryTypeProcessor();
      if (!queryTypeProcessor.check(datasetService, queryContext)) {
        logger.error(ToolResult.UNSUPPORTED_QUERY.getDescription());
        return queryTypeProcessor.getErrorStatus().getCode();
      }
    } else {
      // we are not using HTTP, we should be using a file
      // apparently all types are allowed atm.
      if (this.queryType == null) {
        logger.error(ToolResult.UNSUPPORTED_QUERY.getDescription());
        return ToolResult.UNSUPPORTED_QUERY.getCode();
      }
    }

    // Determine which validator we are using
    ValidatorWorkflow validator;
    if (uri.getScheme() != null && uri.getScheme().toLowerCase().startsWith(HTTP)) {
      validator = new RDAPHttpValidator(queryContext);
    } else {
      networkEnabled = false;
      validator = new RDAPFileValidator(this, datasetService);
    }

    // Initialize the result file from the tool's QueryContext
    RDAPValidationResultFile resultFile;
    if (validator instanceof RDAPValidator) {
        // Use the tool's QueryContext for RDAP validators
        resultFile = queryContext.getResultFile();
        resultFile.initialize(queryContext.getResults(), this, configFile, fileSystem, queryContext);
    } else {
        // For non-RDAP validators, create a basic QueryContext and use instance-based approach
        if (queryContext == null) {
            queryContext = QueryContext.create(this, datasetService, null, customDnsResolver);
        }
        resultFile = queryContext.getResultFile();
        resultFile.initialize(queryContext.getResults(), this, configFile, fileSystem, queryContext);
    }

    // Are we querying over the network or is this a file on our system?
    if (networkEnabled) {
      // DNS resolver was already initialized when QueryContext was created
      // Now perform the actual DNS lookups for the target host using QueryContext
      updateProgressPhase("DNS-Resolving");
      queryContext.getDnsResolver().initFromUrl(uri.toString());
      incrementProgress(); // DNS initialization step
      updateProgressPhase("DNS-Validation");
      queryContext.getDnsResolver().doZeroIPAddressesValidation(queryContext, uri.toString(), executeIPv6Queries, executeIPv4Queries);
      incrementProgress(); // DNS validation step
      
      // Start network validation phase
      updateProgressPhase(ProgressPhase.NETWORK_VALIDATION);
        
        // do v6
        logger.debug("IPv6 check: executeIPv6Queries={}, hasV6Addresses={}", executeIPv6Queries, queryContext.getDnsResolver().hasV6Addresses(uri.toString()));
        if(executeIPv6Queries && queryContext.getDnsResolver().hasV6Addresses(uri.toString())) {
          logger.debug("Starting IPv6 validations...");
          updateProgressPhase("IPv6-JSON");

          if (validator instanceof RDAPValidator) {
              RDAPValidator rdapValidator = (RDAPValidator) validator;
              rdapValidator.getQueryContext().setStackToV6();
              rdapValidator.getQueryContext().setAcceptHeaderToApplicationJson();
          }

          logger.debug("About to run IPv6-JSON validation");
          int v6ret = validator.validate();
          logger.debug("IPv6-JSON validation completed with result: {}", v6ret);
          incrementProgress(ESTIMATED_VALIDATIONS_PER_ROUND); // Estimated validations per round

          // set the header to RDAP+JSON and redo the validations
          updateProgressPhase("IPv6-RDAP+JSON");

          if (validator instanceof RDAPValidator) {
              RDAPValidator rdapValidator = (RDAPValidator) validator;
              rdapValidator.getQueryContext().setAcceptHeaderToApplicationRdapJson();
          }

          logger.debug("About to run IPv6-RDAP+JSON validation");
          int v6ret2 = validator.validate();
          logger.debug("IPv6-RDAP+JSON validation completed with result: {}", v6ret2);
          incrementProgress(ESTIMATED_VALIDATIONS_PER_ROUND); // Estimated validations per round
          logger.debug("IPv6 validations completed");
        } else {
          logger.debug("Skipping IPv6 validations - executeIPv6Queries={}, hasV6Addresses={}", executeIPv6Queries, queryContext.getDnsResolver().hasV6Addresses(uri.toString()));
        }

        // do v4
        if(executeIPv4Queries && queryContext.getDnsResolver().hasV4Addresses(uri.toString())) {
          updateProgressPhase("IPv4-JSON");

          if (validator instanceof RDAPValidator) {
              RDAPValidator rdapValidator = (RDAPValidator) validator;
              rdapValidator.getQueryContext().setStackToV4();
              rdapValidator.getQueryContext().setAcceptHeaderToApplicationJson();
          }

          int v4ret = validator.validate();
          incrementProgress(ESTIMATED_VALIDATIONS_PER_ROUND); // Estimated validations per round

          // set the header to RDAP+JSON and redo the validations
          updateProgressPhase("IPv4-RDAP+JSON");

          if (validator instanceof RDAPValidator) {
              RDAPValidator rdapValidator = (RDAPValidator) validator;
              rdapValidator.getQueryContext().setAcceptHeaderToApplicationRdapJson();
          }

          int v4ret2 = validator.validate();
          incrementProgress(ESTIMATED_VALIDATIONS_PER_ROUND); // Estimated validations per round
        }

      if(queryContext.getDnsResolver().hasNoAddresses(DNSCacheResolver.getHostnameFromUrl(uri.toString()))) {
        logger.info("Unable to resolve an IP address endpoint using DNS for uri:  "  + DNSCacheResolver.getHostnameFromUrl(uri.toString()));
      }


      // Removing extra errors to avoid discrepancies between profiles when 404 status code is returned
      QueryContext effectiveQueryContext = (validator instanceof RDAPValidator)
          ? ((RDAPValidator) validator).getQueryContext()
          : queryContext;
      boolean isResourceNotFound = CommonUtils.handleResourceNotFoundWarning(effectiveQueryContext, this);

      if(isResourceNotFound) {
        resultFile.removeErrors();
        resultFile.removeResultGroups();
      }

      // Build the result file
      updateProgressPhase(ProgressPhase.RESULTS_GENERATION);
       if(!resultFile.build()) {
          logger.error("Unable to write to results file: " + validator.getResultsPath());
          return ToolResult.FILE_WRITE_ERROR.getCode();
        }
      incrementProgress(); // Results generation step

      // now the results file is set, print the path
      logger.info("Results file: {}",  validator.getResultsPath());
      setResultsFile(validator.getResultsPath());
      
      // Show results file location for CLI and VERBOSE modes
      if (effectiveLevel == LoggingLevel.CLI || effectiveLevel == LoggingLevel.VERBOSE) {
        System.out.println("\nResults saved to: " + validator.getResultsPath());
      }


      // Having network issues? You WILL need this.
      if (validator instanceof RDAPValidator) {
          RDAPValidator rdapValidator = (RDAPValidator) validator;
          logger.debug("ConnectionTracking: " + rdapValidator.getQueryContext().getConnectionTracker().toString());
      } else {
          logger.debug("ConnectionTracking: " + queryContext.getConnectionTracker().toString());
      }

      // Complete progress tracking
      completeProgress();

      // Check if domain validation found errors (even though we continued execution)
      if (queryTypeProcessor != null && queryTypeProcessor.getErrorStatus() != null && queryTypeProcessor.getErrorStatus() != ToolResult.SUCCESS) {
        logger.info("Domain validation errors detected - returning error status: {}", queryTypeProcessor.getErrorStatus().getCode());
        return queryTypeProcessor.getErrorStatus().getCode();
      }

      // if we made it to here, exit 0
      return ZERO;
    } else {
      // else we are validating a file
      return validateWithoutNetwork(resultFile, validator);
    }
  }

  /**
   * Applies root and rdapconformance package log levels from the system properties
   * set in {@link #call()}.
   */
  private static void applyLogLevelsFromProperties() {
    Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    root.setLevel(toLogbackLevel(System.getProperty(DEFAULT_LOG_LEVEL_PROPERTY, LEVEL_ERROR)));

    String packageLevel = System.getProperty(PACKAGE_LOG_LEVEL_PROPERTY);
    if (packageLevel != null) {
      Logger packageLogger = (Logger) LoggerFactory.getLogger(RDAP_PACKAGE);
      packageLogger.setLevel(toLogbackLevel(packageLevel));
    }
  }

  /** Maps DEBUG/INFO/WARN to the logback level; anything else falls back to ERROR. */
  static Level toLogbackLevel(String level) {
    if (LEVEL_DEBUG.equals(level)) {
      return Level.DEBUG;
    }
    if (LEVEL_INFO.equals(level)) {
      return Level.INFO;
    }
    if (LEVEL_WARN.equals(level)) {
      return Level.WARN;
    }
    return Level.ERROR;
  }

  /**
   * Validates a local RDAP JSON file without network access.
   *
   * <p>This method is used when the input URI points to a local file rather than
   * an HTTP URL. It performs the same validation logic as network-based validation
   * but skips DNS resolution and HTTP requests.</p>
   *
   * @param resultFile the results file handler for collecting validation outcomes
   * @param validator the file validator workflow to execute
   * @return exit code indicating validation result
   */
  int validateWithoutNetwork(RDAPValidationResultFile resultFile, ValidatorWorkflow validator) {
    // If network is not enabled or ipv4 AND ipv6 flags are off, validate and return
    updateProgressPhase(ProgressPhase.NETWORK_VALIDATION);
    updateProgressPhase("FileValidation");
    int file_exit_code =  validator.validate();
    incrementProgress(ESTIMATED_VALIDATIONS_PER_ROUND); // File validation step

    // No creating results file if  "USES_THIN_MODEL" exit code is triggered
    if(ToolResult.USES_THIN_MODEL.getCode() == file_exit_code) {
      return ToolResult.USES_THIN_MODEL.getCode();
    }

    updateProgressPhase(ProgressPhase.RESULTS_GENERATION);
    if (validator instanceof RDAPValidator rdapValidator) {
      queryContext = rdapValidator.getQueryContext();
      if (queryContext != null) {
        resultFile.addResultsFromQueryContext(queryContext);
      }
    }

    if(!resultFile.build()) {
      logger.error("Unable to write to results file: {}",
              resultFile.getResultsPath() != null ? resultFile.getResultsPath() : getResultsFile());
      return ToolResult.FILE_WRITE_ERROR.getCode();
    }

    incrementProgress(); // Results generation step
    logger.info("Results file: {}",  resultFile.getResultsPath());
    setResultsFile(resultFile.getResultsPath());
    
    // Show results file location for CLI and VERBOSE modes
    LoggingLevel currentEffectiveLevel = isVerbose ? LoggingLevel.VERBOSE : loggingLevel;
    if (currentEffectiveLevel == LoggingLevel.CLI || currentEffectiveLevel == LoggingLevel.VERBOSE) {
      System.out.println("Results saved to: " + resultFile.getResultsPath());
    }
    
    // Complete progress tracking
    completeProgress();
    
    return file_exit_code;
  }

  @Override
  public URI getConfigurationFile() {
    try {
      return URI.create(this.configurationFile);
    } catch (IllegalArgumentException ex) {
      // handle Windows uri without compromising remote file:
      if (SystemUtils.IS_OS_WINDOWS) {
        return new File(this.configurationFile).toURI();
      }

      throw ex;
    }
  }

  @Override
  public String getResultsFile() {
    return this.resultsFile;
  }

  @Override
  public int getTimeout() {
    return this.timeout;
  }

  @Override
  public int getMaxRedirects() {
    return this.maxRedirects;
  }

  @Override
  public boolean useLocalDatasets() {
    return this.useLocalDatasets;
  }

  @Override
  public boolean useRdapProfileFeb2024() { return this.dependantRdapProfileGtld.exclusiveRdapProfile.dependantRdapProfile.useRdapProfileFeb2024; }

  @Override
  public boolean useGtldProfileV3() {
    return this.dependantRdapProfileGtld.exclusiveRdapProfile.dependantRdapProfile.useGtldProfileV3;
  }

  @Override
  public boolean isGtldRegistrar() {
    return this.dependantRdapProfileGtld.exclusiveRdapProfile.exclusiveGtldType.gtldRegistrar;
  }

  @Override
  public boolean isGtldRegistry() {
    return this.dependantRdapProfileGtld.exclusiveRdapProfile.exclusiveGtldType.dependantRegistryThin.gtldRegistry;
  }

  @Override
  public boolean isThin() {
    return this.dependantRdapProfileGtld.exclusiveRdapProfile.exclusiveGtldType.dependantRegistryThin.thin;
  }

  @Override
  public RDAPQueryType getQueryType() {
    return queryType;
  }

  @Override
  public URI getUri() {
    return this.uri;
  }

  @Override
  public void setUri(URI uri) {
    this.uri = uri;
  }

  @Override
  public boolean isNetworkEnabled() {
    return networkEnabled;
  }

  @Override
  public boolean isNoIpv4Queries() {
    return !executeIPv4Queries;
  }

  @Override
  public boolean isNoIpv6Queries() {
    return !executeIPv6Queries;
  }
  @Override
  public boolean isAdditionalConformanceQueries() {
    return additionalConformanceQueries;
  }

  @Override
  public void clean() {
    // Use QueryContext components if available, otherwise this is called before QueryContext creation
    if (queryContext != null) {
      queryContext.getResults().clear();
      queryContext.getConnectionTracker().reset();
      // ResultFile doesn't need reset as it will be reinitialized
    }
    // Note: In the new architecture, clean() is called before QueryContext creation,
    // so this method has minimal effect during startup
  }

  /**
   * Get validation errors from the last run.
   * @return List of validation errors, or empty list if no validation has been run
   */
  public List<RDAPValidationResult> getErrors() {
    try {
      if (queryContext != null) {
        return queryContext.getResultFile().getErrors();
      }
      // Return empty list if QueryContext hasn't been created yet
      return new java.util.ArrayList<>();
    } catch (Exception e) {
      // TODO: Remove this debug logging after fixing tests
      System.err.println("Exception in getErrors(): " + e.getMessage());
      e.printStackTrace();
      // Return empty list if validation hasn't run yet or failed
      return new java.util.ArrayList<>();
    }
  }

  /**
   * Get all validation results from the last run.
   * @return List of all validation results, or empty list if no validation has been run
   */
  public List<RDAPValidationResult> getAllResults() {
    try {
      if (queryContext != null) {
        return queryContext.getResultFile().getAllResults();
      }
      // Return empty list if QueryContext hasn't been created yet
      return new java.util.ArrayList<>();
    } catch (Exception e) {
      // Return empty list if validation hasn't run yet or failed
      return new java.util.ArrayList<>();
    }
  }

  /**
   * Get the count of validation errors from the last run.
   * @return Number of validation errors
   */
  public int getErrorCount() {
    try {
      if (queryContext != null) {
        return queryContext.getResultFile().getErrorCount();
      }
      // Return 0 if QueryContext hasn't been created yet
      return 0;
    } catch (Exception e) {
      // Return 0 if validation hasn't run yet or failed
      return 0;
    }
  }

  /**
   * Get validation errors from the last run as a JSON array string.
   * @return JSON array string of validation errors, or empty array if no validation has been run
   */
  public String getErrorsAsJson() {
    try {
      if (queryContext != null) {
        Map<String, Object> resultsMap = queryContext.getResultFile().createResultsMap();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> errors = (List<Map<String, Object>>) resultsMap.get("error");
        return RdapJson.toLegacyString(errors == null ? List.of() : errors, PRETTY_PRINT_INDENT);
      }
      // Return empty JSON array if QueryContext hasn't been created yet
      return EMPTY_JSON_ARRAY;
    } catch (Exception e) {
      // Return empty JSON array if validation hasn't run yet or failed
      return EMPTY_JSON_ARRAY;
    }
  }

  /**
   * Get all validation results from the last run as a JSON object string.
   * @return JSON object string containing all validation results, or empty results if no validation has been run
   */
  public String getAllResultsAsJson() {
    try {
      // Use the QueryContext to get the resultFile if available, otherwise return fallback
      if (queryContext == null) {
        throw new IllegalStateException("No validation has been run yet");
      }
      RDAPValidationResultFile resultFile = queryContext.getResultFile();
      Map<String, Object> resultsMap = resultFile.createResultsMap();
      return RdapJson.toLegacyString(resultsMap, PRETTY_PRINT_INDENT);
    } catch (Exception e) {
      // Return empty results structure if validation hasn't run yet or failed
      ObjectNode fallbackObject = RdapJson.createObject();
      fallbackObject.set("error", RdapJson.createArray());
      fallbackObject.set("warning", RdapJson.createArray());
      fallbackObject.set("ignore", RdapJson.createArray());
      fallbackObject.set("notes", RdapJson.createArray());
      return RdapJson.toLegacyString(fallbackObject, PRETTY_PRINT_INDENT);
    }
  }

  /**
   * Get validation warnings from the last run as a JSON array string.
   * @return JSON array string of validation warnings, or empty array if no validation has been run
   */
  public String getWarningsAsJson() {
    try {
      // Use the QueryContext to get the resultFile if available, otherwise return fallback
      if (queryContext == null) {
        throw new IllegalStateException("No validation has been run yet");
      }
      RDAPValidationResultFile resultFile = queryContext.getResultFile();
      Map<String, Object> resultsMap = resultFile.createResultsMap();
      @SuppressWarnings("unchecked")
      List<Map<String, Object>> warnings = (List<Map<String, Object>>) resultsMap.get("warning");
      return RdapJson.toLegacyString(warnings == null ? List.of() : warnings, PRETTY_PRINT_INDENT);
    } catch (Exception e) {
      // Return empty JSON array if validation hasn't run yet or failed
      return EMPTY_JSON_ARRAY;
    }
  }

  private static class DependantRdapProfileGtld {
    @ArgGroup(multiplicity = "1", exclusive = false)
    ExclusiveRdapProfile exclusiveRdapProfile = new ExclusiveRdapProfile();
  }

  private static class ExclusiveRdapProfile {

    @ArgGroup()
    private DependantRdapProfile dependantRdapProfile = new DependantRdapProfile();

    @ArgGroup(multiplicity = "1")
    ExclusiveGtldType exclusiveGtldType = new ExclusiveGtldType();

  }

  private static class DependantRdapProfile {
    @Option(names = {"--use-rdap-profile-february-2024"},
            description = "Use RDAP Profile February 2024",
            defaultValue = "false", required = true)
    private boolean useRdapProfileFeb2024 = false;

    @Option(names = {"--gtldProfile3"},
            description = "Use gTLD Profile v3 (2024 gTLD RDAP Profile excluding -61000 and -62000). "
                    + "Mutually exclusive with --use-rdap-profile-february-2024",
            defaultValue = "false", required = true)
    private boolean useGtldProfileV3 = false;
  }

  private static class ExclusiveGtldType {

    @Option(names = {"--gtld-registrar"},
        description = "Validate the response as coming from a gTLD registrar",
        defaultValue = "false")
    private boolean gtldRegistrar = false;
    @ArgGroup(exclusive = false)
    private DependantRegistryThin dependantRegistryThin = new DependantRegistryThin();
  }

  private static class DependantRegistryThin {

    @Option(names = {"--gtld-registry"},
        description = "Validate the response as coming from a gTLD registry",
        required = true)
    private boolean gtldRegistry;
    @Option(names = {"--thin"},
        description = "The TLD uses the thin model", defaultValue = "false")
    private boolean thin = false;
  }

  /**
   * Initialize progress tracking if not in verbose mode and progress is enabled.
   */
  private void initializeProgressTracking() {
    if (!isVerbose && showProgress) {
      int totalSteps = calculateTotalSteps();
      progressTracker = new ProgressTracker(totalSteps, isVerbose);
      progressTracker.start();
    }
  }

  /**
   * Calculate the total number of steps for progress tracking.
   */
  private int calculateTotalSteps() {
    int steps = 0;
    
    // Dataset operations: datasets * operations (download + parse)
    steps += DATASET_TOTAL_STEPS;
    
    // DNS operations: typically 2 queries (A and AAAA records)
    steps += 2;
    
    // Network validation steps based on IP version flags
    steps += getNetworkValidationSteps();
    
    // Results generation: 1 step
    steps += 1;
    
    return steps;
  }

  /**
   * Calculate network validation steps based on IP version configuration.
   */
  private int getNetworkValidationSteps() {
    int rounds = 0;
    
    if (executeIPv6Queries) {
      rounds += 2; // application/json + application/rdap+json
    }
    
    if (executeIPv4Queries) {
      rounds += 2; // application/json + application/rdap+json
    }
    
    // Estimate validations per round (conservative estimate)
    return rounds * ESTIMATED_VALIDATIONS_PER_ROUND;
  }

  /**
   * Update progress tracking phase.
   */
  public void updateProgressPhase(ProgressPhase phase) {
    if (progressTracker != null) {
      progressTracker.updatePhase(phase);
    }
  }

  /**
   * Update progress tracking phase with custom name.
   */
  public void updateProgressPhase(String phaseName) {
    if (progressTracker != null) {
      progressTracker.updatePhase(phaseName);
    }
  }

  /**
   * Increment progress by one step.
   */
  public void incrementProgress() {
    if (progressTracker != null) {
      progressTracker.incrementStep();
    }
  }

  /**
   * Increment progress by multiple steps.
   */
  public void incrementProgress(int steps) {
    if (progressTracker != null) {
      progressTracker.incrementSteps(steps);
    }
  }

  /**
   * Complete progress tracking.
   */
  public void completeProgress() {
    if (progressTracker != null) {
      progressTracker.complete();
    }
  }

  /**
   * Get the progress tracker (for access by other classes).
   */
  public ProgressTracker getProgressTracker() {
    return progressTracker;
  }

  /**
   * Initialize dataset service with progress tracking using actual completion events.
   */
  private RDAPDatasetService initializeDataSetWithProgress() {
    // Show appropriate phase name based on whether we're downloading or using local datasets
    if (useLocalDatasets) {
      updateProgressPhase("DatasetLoad");
    } else {
      updateProgressPhase(ProgressPhase.DATASET_DOWNLOAD);
    }
    
    // Create a progress callback that updates the real progress tracker
    ProgressCallback progressCallback = null;
    if (progressTracker != null && showProgress) {
      progressCallback = new DatasetProgressCallback();
    }
    
    // Create dataset service directly instead of using non-existent CommonUtils method
    FileSystem fileSystem = new LocalFileSystem();
    RDAPDatasetService datasetService = new RDAPDatasetServiceImpl(fileSystem);
    datasetService.download(useLocalDatasets, progressCallback);
    
    // Ensure we're at the right progress point (after dataset phase)
    if (progressTracker != null && datasetService != null) {
      // Set progress to after dataset operations
      progressTracker.setCurrentStep(DATASET_TOTAL_STEPS);
      updateProgressPhase(ProgressPhase.DNS_RESOLUTION);
    }
    
    return datasetService;
  }

  /**
   * Progress callback implementation that updates the progress tracker with real events.
   */
  private class DatasetProgressCallback implements ProgressCallback {
    private int completedOperations = 0;
    
    @Override
    public void onDatasetDownloadStarted(String datasetName) {
      // Show appropriate phase name based on whether we're downloading or using local datasets
      if (useLocalDatasets) {
        updateProgressPhase("DatasetLoad");
      } else {
        updateProgressPhase("DatasetDownload");
      }
    }
    
    @Override
    public void onDatasetDownloadCompleted(String datasetName) {
      if (progressTracker != null) {
        completedOperations++;
        progressTracker.setCurrentStep(completedOperations);
      }
    }
    
    @Override
    public void onDatasetParseStarted(String datasetName) {
      updateProgressPhase("DatasetParse");
    }
    
    @Override
    public void onDatasetParseCompleted(String datasetName) {
      if (progressTracker != null) {
        completedOperations++;
        progressTracker.setCurrentStep(completedOperations);
      }
    }
    
    @Override
    public void onDatasetError(String datasetName, String operation, Throwable error) {
      // Progress continues even on error - the overall operation will handle failures
      if (progressTracker != null) {
        completedOperations++;
        progressTracker.setCurrentStep(completedOperations);
      }
    }
  }

  /**
   * Validate if the given string is a valid IP address (IPv4 or IPv6).
   * Uses existing IP validators from the Everit JSON Schema library.
   * This method ensures the input is a literal IP address, not a hostname.
   */
  private boolean isValidIpAddress(String ip) {
    if (ip == null || ip.trim().isEmpty()) {
      return false;
    }

    // Try IPv4 validation using Everit validator
    if (new IPV4Validator().validate(ip).isEmpty()) {
      return true;
    }

    // Try IPv6 validation using Everit validator
    if (new IPV6Validator().validate(ip).isEmpty()) {
      return true;
    }

    return false;
  }

  /**
   * Package-private setter for QueryContext to support testing.
   * This method allows tests to inject a mock QueryContext for testing purposes.
   *
   * @param queryContext the QueryContext to set
   */
  void setQueryContext(QueryContext queryContext) {
    this.queryContext = queryContext;
  }

  /**
   * Gets the QueryContext for this tool instance.
   * This method is package-private for testing purposes.
   *
   * @return the QueryContext instance
   */
  QueryContext getQueryContext() {
    return this.queryContext;
  }

  /**
   * Picocli type converter that handles IDN/Unicode URIs by normalizing them
   * before creating a java.net.URI.
   * Supports both raw Unicode (nic.дети)
   * and percent-encoded forms.
  */
  static class IdnAwareUriConverter implements CommandLine.ITypeConverter<URI> {

    /** Format used to percent-encode a single byte (e.g. 0x20 -> "%20"). */
    private static final String PERCENT_ENCODE_FORMAT = "%%%02X";

    /**
     * ASCII characters rejected by java.net.URI in a path/query. '%' is excluded
     * so already percent-encoded input is preserved instead of double-encoded.
     */
    private static final String ILLEGAL_URI_ASCII_CHARS = " \"<>\\^`{|}";

    @Override
    public URI convert(String value) throws Exception {
      return normalizeIdnUri(value);
    }


    private URI normalizeIdnUri(String input) throws java.net.URISyntaxException {
      // Pre-encode non-ASCII characters so java.net.URI can parse the structure
      // BUT convert the host part to punycode first (URI doesn't accept percent-encoded hosts)

      int schemeEnd = input.indexOf("://");
      if (schemeEnd < 0) {
        throw new java.net.URISyntaxException(input, "Missing scheme");
      }

      String scheme = input.substring(0, schemeEnd);
      String rest = input.substring(schemeEnd + 3);

      // Find where host ends (first / or end of string)
      int hostEnd = rest.indexOf('/');
      String hostPort = hostEnd >= 0 ? rest.substring(0, hostEnd) : rest;
      String afterHost = hostEnd >= 0 ? rest.substring(hostEnd) : "";

      String normalizedHostPort = normalizeHostPort(hostPort);

      // Now percent-encode characters that java.net.URI cannot parse in the
      // remaining part (path/query/fragment): non-ASCII plus illegal ASCII such
      // as the spaces found in RDAP entity handles (e.g. "CSC Corporate Domains, Inc").
      StringBuilder encoded = new StringBuilder();
      encoded.append(scheme).append("://").append(normalizedHostPort);
      for (char c : afterHost.toCharArray()) {
        if (c > 0x7F) {
          appendPercentEncoded(encoded, c);
        } else if (isIllegalUriAsciiChar(c)) {
          encoded.append(String.format(PERCENT_ENCODE_FORMAT, (int) c));
        } else {
          encoded.append(c);
        }
      }

      // Parse the now-valid URI
      URI parsed = new URI(encoded.toString());

      // Convert IDN domain names in the RDAP path to A-label (punycode)
      String path = parsed.getRawPath();
      if (path != null) {
        path = convertIdnInPath(path);
      }

      return new URI(parsed.getScheme(), null, parsed.getHost(), parsed.getPort(),
              path, parsed.getRawQuery(), parsed.getRawFragment());
    }

    /**
     * Converts IDN domain names found in RDAP path segments to their A-label form.
     * Handles paths like /rdap/domain/{domainName} and /rdap/nameserver/{nsName}
     * where the domain/nameserver name may contain Unicode characters.
     * Also handles percent-encoded Unicode by decoding first, then converting.
     */
    static String convertIdnInPath(String path) {
      String decodedPath;
      try {
        decodedPath = decode(path, UTF_8);
      } catch (Exception e) {
        decodedPath = path;
      }

      String[] rdapPrefixes = {"/domain/", "/nameserver/"};
      for (String prefix : rdapPrefixes) {
        int idx = decodedPath.toLowerCase().lastIndexOf(prefix);
        if (idx >= 0) {
          String before = decodedPath.substring(0, idx + prefix.length());
          String domainName = decodedPath.substring(idx + prefix.length());

          // If mixed labels: percent-encode as-is (don't convert to punycode)
          // so RDAPHttpQueryTypeProcessor.hasMixedLabels() can detect it after URLDecoding
          if (hasMixedLabelsInDomain(domainName)) {
            // percent-encode non-ASCII chars without punycode conversion
            StringBuilder encoded = new StringBuilder();
            for (char c : domainName.toCharArray()) {
              if (c > 0x7F) {
                appendPercentEncoded(encoded, c);
              } else {
                encoded.append(c);
              }
            }
            return before + encoded;
          }

          try {
            domainName = toASCII(domainName);
          } catch (IllegalArgumentException e) {
            // Label too long or otherwise invalid for IDN conversion — leave as-is
            // so downstream schema validation can detect and report it (e.g. -10300)
            logger.debug("IDN toASCII skipped for '{}': {}", domainName, e.getMessage());
          }
          return before + domainName;
        }
      }

      return decodedPath;
    }

    /**
     * Converts the host (and optional port) part of a URI to punycode.
     * IPv6 literals are returned unchanged.
     */
    private String normalizeHostPort(String hostPort) {
      if (hostPort.startsWith("[")) {
        return hostPort; // IPv6 — leave as-is
      }

      // Separate host from port
      int lastColon = hostPort.lastIndexOf(':');
      String portSuffix = "";
      String hostOnly = hostPort;
      if (lastColon >= 0) {
        String maybPort = hostPort.substring(lastColon + 1);
        try {
          Integer.parseInt(maybPort);
          portSuffix = hostPort.substring(lastColon);
          hostOnly = hostPort.substring(0, lastColon);
        } catch (NumberFormatException e) {
          // Not a port
        }
      }

      String convertedHost;
      try {
        convertedHost = toASCII(hostOnly);
      } catch (IllegalArgumentException e) {
        // Host label too long or invalid — leave as-is
        logger.debug("IDN toASCII skipped for host '{}': {}", hostOnly, e.getMessage());
        convertedHost = hostOnly;
      }
      return convertedHost + portSuffix;
    }

    /** Percent-encodes the UTF-8 bytes of a single character. */
    private static void appendPercentEncoded(StringBuilder sb, char c) {
      for (byte b : String.valueOf(c).getBytes(UTF_8)) {
        sb.append(String.format(PERCENT_ENCODE_FORMAT, b & 0xFF));
      }
    }

    private static boolean isIllegalUriAsciiChar(char c) {
      return c < 0x20 || c == 0x7F || ILLEGAL_URI_ASCII_CHARS.indexOf(c) >= 0;
    }

    private static boolean hasMixedLabelsInDomain(String domainName) {
      return DomainLabelUtils.hasMixedLabels(domainName);
    }
  }
}