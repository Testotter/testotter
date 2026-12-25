package io.github.testotter.core.spec;

import static io.github.testotter.core.spec.Results.errors;
import static io.github.testotter.core.spec.Results.parsed;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.tuple;

import io.github.testotter.core.spec.FrontMatterError.Kind;
import io.github.testotter.model.Pending;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Unknown, duplicate, null and nested ({@code pending}) front matter keys. */
class FrontMatterKeysTest {

  @Test
  void unknownKeysAreKeptWithTheirLines() {
    final FrontMatter frontMatter =
        parsed(
            """
            ---
            testotter: 1
            owner: payments-team
            level: unit
            subject: A
            pending:
              ticket: ""
              until: 2027-01-31
              reviewer: ana
            ---
            """);

    assertThat(frontMatter.unknownKeys())
        .containsExactly(new UnknownKey("owner", 3), new UnknownKey("pending.reviewer", 9));
    assertThat(frontMatter.pending()).contains(new Pending("", LocalDate.of(2027, 1, 31)));
  }

  @Test
  void duplicateKeysAreErrors() {
    assertThat(errors("---\ntestotter: 1\nlevel: unit\nsubject: A\nlevel: unit\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key, FrontMatterError::line)
        .containsExactly(tuple(Kind.DUPLICATE_KEY, "level", 5));
  }

  @Test
  void nullOptionalValuesAreAbsent() {
    final FrontMatter frontMatter =
        parsed("---\ntestotter: 1\nlevel: unit\nsubject: A\ntags:\nenvironment: ~\n---\n");

    assertThat(frontMatter.tags()).isEmpty();
    assertThat(frontMatter.environment()).isEmpty();
  }

  @Test
  void pendingNeedsTicketAndIsoDate() {
    assertThat(
            errors(
                "---\ntestotter: 1\nlevel: unit\nsubject: A\npending:\n  until: 31.01.2027\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key, FrontMatterError::line)
        .containsExactly(
            tuple(Kind.MISSING_KEY, "pending.ticket", 5),
            tuple(Kind.INVALID_VALUE, "pending.until", 6));
    assertThat(errors("---\ntestotter: 1\nlevel: unit\nsubject: A\npending: {ticket: [x]}\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key)
        .containsExactly(
            tuple(Kind.WRONG_TYPE, "pending.ticket"), tuple(Kind.MISSING_KEY, "pending.until"));
  }

  @Test
  void contextBodiesMustBeAScalarBoolean() {
    assertThat(errors("---\ntestotter: 1\nlevel: unit\nsubject: A\ncontextBodies: [true]\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key)
        .containsExactly(tuple(Kind.WRONG_TYPE, "contextBodies"));
  }

  @Test
  void anInvalidResultNeedsAnError() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new FrontMatterResult.Invalid(java.util.List.of(), 1))
        .withMessageContaining("at least one error");
  }
}
