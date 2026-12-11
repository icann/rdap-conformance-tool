package org.icann.rdapconformance.validator.corpus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.icann.rdapconformance.validator.QueryContext;
import org.icann.rdapconformance.validator.SchemaValidator;
import org.icann.rdapconformance.validator.configuration.RDAPValidatorConfiguration;
import org.icann.rdapconformance.validator.schemavalidator.RDAPDatasetServiceMock;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.junit.jupiter.api.Test;

/**
 * RCT-593 regression gate. Replays the frozen RDAP fixture corpus (corpus/fixtures.zip, 1,290
 * JSON responses produced by the schema test-suite) through every top-level RDAP schema and
 * compares each validation result (code, value, message) and validation group against the
 * committed baseline, captured on 4.1.0-release before any JSON-stack change. Any divergence
 * fails the build.
 *
 * <p>Regenerate the baseline only intentionally with {@code -Drct.corpus.update=true}; that run
 * writes the baseline and then fails, so a regeneration can never pass as a parity check.
 */
class RdapCorpusParityTest {

  private static final String FIXTURES = "corpus/fixtures.zip";
  private static final String BASELINE = "corpus/baseline/schema-fixtures.txt.gz";
  private static final List<String> TOP_LEVEL_SCHEMAS = List.of(
      "rdap_domain.json", "rdap_entity_without_asEventActor.json", "rdap_nameserver.json",
      "rdap_nameservers.json", "rdap_autnum.json", "rdap_ip_network.json", "rdap_error.json",
      "rdap_help.json", "rdap_entities_search.json");

  @Test
  void schemaValidationResultsMatchBaseline() throws IOException {
    String actual = runCorpus();
    if (Boolean.getBoolean("rct.corpus.update")) {
      Path out = Paths.get("src/test/resources", BASELINE);
      Files.createDirectories(out.getParent());
      try (OutputStream os = new GZIPOutputStream(Files.newOutputStream(out))) {
        os.write(actual.getBytes(StandardCharsets.UTF_8));
      }
      fail("Baseline regenerated at %s - review and commit it, then rerun without "
          + "-Drct.corpus.update", out.toAbsolutePath());
    }
    String expected;
    try (InputStream is = getClass().getClassLoader().getResourceAsStream(BASELINE)) {
      assertThat(is).as("baseline %s", BASELINE).isNotNull();
      expected = new String(new GZIPInputStream(is).readAllBytes(), StandardCharsets.UTF_8);
    }
    assertThat(actual.lines()).containsExactlyElementsOf(expected.lines().toList());
  }

  private String runCorpus() throws IOException {
    TreeMap<String, String> fixtures = new TreeMap<>();
    InputStream fixturesZip = getClass().getClassLoader().getResourceAsStream(FIXTURES);
    assertThat(fixturesZip).as("fixture corpus %s", FIXTURES).isNotNull();
    try (ZipInputStream zip = new ZipInputStream(fixturesZip)) {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        if (!entry.isDirectory() && entry.getName().endsWith(".json")) {
          fixtures.put(entry.getName().replaceFirst("^\\./", ""),
              new String(zip.readAllBytes(), StandardCharsets.UTF_8));
        }
      }
    }
    assertThat(fixtures).hasSizeGreaterThan(1000);

    RDAPValidatorConfiguration config = mock(RDAPValidatorConfiguration.class);
    when(config.isGtldRegistrar()).thenReturn(true);
    when(config.getUri()).thenReturn(URI.create("https://example.com/domain/test.example"));
    RDAPDatasetServiceMock datasets = new RDAPDatasetServiceMock();
    datasets.download(true);

    StringBuilder sb = new StringBuilder();
    for (String schemaName : TOP_LEVEL_SCHEMAS) {
      QueryContext queryContext = QueryContext.forTesting(config, datasets);
      RDAPValidatorResults results = queryContext.getResults();
      SchemaValidator validator = new SchemaValidator(schemaName, results, datasets, queryContext);
      for (var fixture : fixtures.entrySet()) {
        results.clear();
        boolean valid = validator.validate(fixture.getValue());
        List<String> lines = new ArrayList<>();
        results.getAll().stream().map(CorpusWriter::format).forEach(lines::add);
        results.getGroupOk().forEach(g -> lines.add("groupOk\t" + g));
        results.getGroupErrorWarning().forEach(g -> lines.add("groupErrorWarning\t" + g));
        lines.sort(null);
        sb.append("## ").append(schemaName).append(" | ").append(fixture.getKey())
            .append(" | valid=").append(valid).append('\n');
        lines.forEach(l -> sb.append(l).append('\n'));
      }
    }
    return sb.toString();
  }
}
