package io.github.testotter.spi.context;

import io.github.testotter.spi.TestotterExtension;
import java.nio.file.Path;

/**
 * Controls what may leave the process in an agent call (LLD §10.2, §23.3). Files must be admitted
 * by all policies; transforms run in order; any block stops the generation unit.
 */
public interface ContextPolicy extends TestotterExtension {

  /**
   * Decides whether a file may be read into the context.
   *
   * @param repoRelativePath the file, relative to the repository root
   * @param purpose why the file is read
   * @return allow, or deny with a reason
   */
  FileDecision admitFile(Path repoRelativePath, ContextPurpose purpose);

  /**
   * Redacts content before it leaves the process. Must be idempotent.
   *
   * @param content the content
   * @param origin where the content comes from
   * @return the redacted content
   */
  String transform(String content, ContentOrigin origin);

  /**
   * Reviews the assembled context.
   *
   * @param context a read-only view of the context
   * @return allow, or block with a reason
   */
  ContextDecision review(GenerationContextView context);
}
