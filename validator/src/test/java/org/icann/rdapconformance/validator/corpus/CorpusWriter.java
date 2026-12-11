package org.icann.rdapconformance.validator.corpus;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;

/** Writes normalized, sorted corpus records (one file per test class / corpus section). */
public final class CorpusWriter {

  public static final String CORPUS_DIR_PROPERTY = "rct.corpus.dir";

  private CorpusWriter() {
  }

  public static boolean isEnabled() {
    return System.getProperty(CORPUS_DIR_PROPERTY) != null;
  }

  public static String format(RDAPValidationResult r) {
    return "result\t" + r.getCode() + "\t" + escape(r.getValue()) + "\t" + escape(r.getMessage())
        + "\t" + r.getHttpStatusCode();
  }

  private static String escape(String s) {
    return s == null ? "null" : s.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r")
        .replace("\t", "\\t");
  }

  public static synchronized void write(String section, String fileName, String entryId,
      List<String> lines) {
    List<String> sorted = new ArrayList<>(lines);
    Collections.sort(sorted);
    StringBuilder sb = new StringBuilder("## ").append(entryId).append('\n');
    sorted.forEach(l -> sb.append(l).append('\n'));
    Path file = Paths.get(System.getProperty(CORPUS_DIR_PROPERTY), section, fileName + ".txt");
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(file, sb.toString(), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
          StandardOpenOption.APPEND);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
