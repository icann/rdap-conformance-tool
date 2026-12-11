package org.icann.rdapconformance.validator.corpus;

import static org.mockito.Mockito.mockingDetails;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidationResult;
import org.icann.rdapconformance.validator.workflow.rdap.RDAPValidatorResults;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.mockito.invocation.Invocation;

/**
 * RCT-593 regression gate: records every RDAP validation result (code, value, message) and
 * validation group produced by each test, so the corpus can be diffed across JSON-stack
 * migrations. Auto-registered (see junit-platform.properties) and inert unless the system
 * property {@value CorpusWriter#CORPUS_DIR_PROPERTY} is set.
 */
public class CorpusRecorderExtension implements AfterEachCallback {

  @Override
  public void afterEach(ExtensionContext context) {
    if (!CorpusWriter.isEnabled() || context.getTestInstance().isEmpty()) {
      return;
    }
    List<String> lines = new ArrayList<>();
    for (Object holder : findResultHolders(context.getTestInstance().get())) {
      record(holder, lines);
    }
    if (!lines.isEmpty()) {
      CorpusWriter.write("tests", context.getRequiredTestClass().getName(),
          context.getUniqueId(), lines);
    }
  }

  private static Collection<Object> findResultHolders(Object testInstance) {
    Map<Object, Boolean> holders = new IdentityHashMap<>();
    for (Class<?> c = testInstance.getClass(); c != null && c != Object.class;
        c = c.getSuperclass()) {
      for (Field field : c.getDeclaredFields()) {
        if (!RDAPValidatorResults.class.isAssignableFrom(field.getType())) {
          continue;
        }
        try {
          field.setAccessible(true);
          Object value = field.get(testInstance);
          if (value != null) {
            holders.put(value, Boolean.TRUE);
          }
        } catch (ReflectiveOperationException | RuntimeException e) {
          // A silently skipped field would look like "no results" in the corpus.
          throw new IllegalStateException("Cannot read RDAP results field "
              + c.getName() + "." + field.getName() + " for the regression corpus", e);
        }
      }
    }
    return holders.keySet();
  }

  private static void record(Object holder, List<String> lines) {
    if (mockingDetails(holder).isMock()) {
      for (Invocation invocation : mockingDetails(holder).getInvocations()) {
        String method = invocation.getMethod().getName();
        Object[] args = invocation.getArguments();
        if (method.equals("add") && args.length == 1
            && args[0] instanceof RDAPValidationResult result) {
          lines.add(CorpusWriter.format(result));
        } else if (method.equals("addAll") && args.length == 1 && args[0] instanceof Set<?> set) {
          set.stream().filter(RDAPValidationResult.class::isInstance)
              .map(r -> CorpusWriter.format((RDAPValidationResult) r))
              .forEach(lines::add);
        } else if (method.equals("addGroup") && args.length == 1) {
          lines.add("groupOk\t" + args[0]);
        } else if (method.equals("addGroupErrorWarning") && args.length == 1) {
          lines.add("groupErrorWarning\t" + args[0]);
        }
      }
      return;
    }
    RDAPValidatorResults results = (RDAPValidatorResults) holder;
    results.getAll().stream().map(CorpusWriter::format).forEach(lines::add);
    results.getGroupOk().forEach(g -> lines.add("groupOk\t" + g));
    results.getGroupErrorWarning().forEach(g -> lines.add("groupErrorWarning\t" + g));
  }
}
