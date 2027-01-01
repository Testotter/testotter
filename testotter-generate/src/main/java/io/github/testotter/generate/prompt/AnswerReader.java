package io.github.testotter.generate.prompt;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/** Checks a parsed answer against the output contract and collects its problems (LLD §10.3). */
final class AnswerReader {

  private static final Set<String> KEYS =
      Set.of("status", "testClass", "source", "clauses", "questions", "notes");
  private static final Set<String> CLAUSE_KEYS = Set.of("id", "method", "assertedThenSteps");
  private static final Set<String> QUESTION_KEYS = Set.of("clause", "question");

  private final ResponseExpectation expected;
  private final Map<ClauseId, Clause> targets = new LinkedHashMap<>();
  private final JsonFields fields = new JsonFields();

  AnswerReader(final ResponseExpectation expected) {
    this.expected = expected;
    expected.targets().forEach(clause -> targets.put(clause.id(), clause));
  }

  ParsedResponse read(final JsonNode root) {
    fields.unknownKeys(root, "", KEYS);
    final Optional<AnswerStatus> status = status(root);
    final Optional<String> notes = fields.optionalText(root, "notes");
    final List<Question> questions = questions(root.get("questions"));
    Optional<String> testClass = Optional.empty();
    Optional<String> source = Optional.empty();
    List<ClauseAnswer> clauses = List.of();
    if (status.equals(Optional.of(AnswerStatus.OK))) {
      testClass = fields.requiredText(root.get("testClass"), "testClass");
      testClass
          .filter(name -> !name.equals(expected.testClass()))
          .ifPresent(name ->
              fields.problem("testClass", "must be " + expected.testClass() + ", not " + name));
      source = fields.requiredText(root.get("source"), "source");
      clauses = clauses(root.get("clauses"));
    } else if (status.equals(Optional.of(AnswerStatus.AMBIGUOUS)) && questions.isEmpty()) {
      fields.problem("questions", "an ambiguous answer needs at least one question");
    } else if (status.equals(Optional.of(AnswerStatus.CANNOT_IMPLEMENT)) && notes.isEmpty()) {
      fields.problem("notes", "a cannot_implement answer needs notes that explain why");
    }
    final List<String> problems = fields.problems();
    if (!problems.isEmpty()) {
      return new ParsedResponse.Invalid(problems);
    }
    return new ParsedResponse.Valid(
        new AgentAnswer(status.orElseThrow(), testClass, source, clauses, questions, notes));
  }

  private Optional<AnswerStatus> status(final JsonNode root) {
    final Optional<String> text = fields.requiredText(root.get("status"), "status");
    final Optional<AnswerStatus> status = text.flatMap(AnswerStatus::of);
    if (text.isPresent() && status.isEmpty()) {
      fields.problem("status", "must be ok, ambiguous or cannot_implement, not " + text.get());
    }
    return status;
  }

  /** A clause ID that must be a target. */
  private Optional<Clause> target(final JsonNode node, final String path) {
    final Optional<String> text = fields.requiredText(node, path);
    if (text.isEmpty()) {
      return Optional.empty();
    }
    if (!ClauseId.isValid(text.get())) {
      fields.problem(path, text.get() + " is not a clause ID");
      return Optional.empty();
    }
    final Optional<Clause> clause = Optional.ofNullable(targets.get(new ClauseId(text.get())));
    if (clause.isEmpty()) {
      fields.problem(path, text.get() + " is not a clause to implement");
    }
    return clause;
  }

  private List<Question> questions(final JsonNode node) {
    final List<Question> questions = new ArrayList<>();
    final Optional<JsonNode> array = fields.array(node, "questions", false);
    for (int i = 0; array.isPresent() && i < array.get().size(); i++) {
      final String path = "questions[" + i + "]";
      final Optional<JsonNode> item = fields.object(array.get().get(i), path);
      if (item.isPresent()) {
        fields.unknownKeys(item.get(), path + ".", QUESTION_KEYS);
        final Optional<Clause> clause = target(item.get().get("clause"), path + ".clause");
        final Optional<String> question =
            fields.requiredText(item.get().get("question"), path + ".question");
        if (clause.isPresent() && question.isPresent()) {
          questions.add(new Question(clause.get().id(), question.get()));
        }
      }
    }
    return questions;
  }

  private List<ClauseAnswer> clauses(final JsonNode node) {
    final Map<ClauseId, ClauseAnswer> answers = new LinkedHashMap<>();
    final Optional<JsonNode> array = fields.array(node, "clauses", true);
    for (int i = 0; array.isPresent() && i < array.get().size(); i++) {
      clause(array.get().get(i), "clauses[" + i + "]", answers);
    }
    if (array.isPresent()) {
      targets.keySet().stream()
          .filter(id -> !answers.containsKey(id))
          .forEach(id -> fields.problem("clauses", "missing " + id.value()));
    }
    return List.copyOf(answers.values());
  }

  private void clause(
      final JsonNode node, final String path, final Map<ClauseId, ClauseAnswer> answers) {
    final Optional<JsonNode> item = fields.object(node, path);
    if (item.isEmpty()) {
      return;
    }
    fields.unknownKeys(item.get(), path + ".", CLAUSE_KEYS);
    final Optional<Clause> clause = target(item.get().get("id"), path + ".id");
    final Optional<String> method = fields.requiredText(item.get().get("method"), path + ".method");
    final List<Integer> steps = clause.map(c -> steps(item.get(), path, c)).orElse(List.of());
    if (clause.isPresent() && answers.containsKey(clause.get().id())) {
      fields.problem(path + ".id", clause.get().id().value() + " is listed twice");
    } else if (clause.isPresent() && method.isPresent()) {
      final String named = expected.methodNames().get(clause.get().id());
      if (named != null && !named.equals(method.get())) {
        fields.problem(path + ".method", "must be " + named + ", not " + method.get());
      }
      answers.put(clause.get().id(), new ClauseAnswer(clause.get().id(), method.get(), steps));
    }
  }

  private List<Integer> steps(final JsonNode item, final String path, final Clause clause) {
    final String stepsPath = path + ".assertedThenSteps";
    final Optional<JsonNode> array = fields.array(item.get("assertedThenSteps"), stepsPath, true);
    final List<Integer> then = ClauseText.thenSteps(clause);
    final List<Integer> steps = new ArrayList<>();
    for (int i = 0; array.isPresent() && i < array.get().size(); i++) {
      final JsonNode step = array.get().get(i);
      final String stepPath = stepsPath + "[" + i + "]";
      if (!step.isIntegralNumber() || !step.canConvertToInt()) {
        fields.problem(stepPath, "must be a step index");
      } else if (then.contains(step.intValue())) {
        steps.add(step.intValue());
      } else {
        fields.problem(
            stepPath,
            step.intValue()
                + " is not a Then step of "
                + clause.id().value()
                + " (Then steps: "
                + String.join(", ", then.stream().map(String::valueOf).toList())
                + ")");
      }
    }
    return steps;
  }
}
