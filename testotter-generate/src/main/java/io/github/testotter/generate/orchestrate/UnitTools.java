package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.context.ContextBuilder;
import io.github.testotter.spi.lang.LanguageAdapter;

/**
 * The collaborators that run the steps of a unit outside the validation loop.
 *
 * @param language the language adapter
 * @param builder builds the generation context
 * @param frames builds the unit frames
 * @param preparation applies the deterministic edits
 * @param prompts renders prompts
 * @param dump writes prompts with {@code --debug-prompts}
 */
record UnitTools(
    LanguageAdapter language,
    ContextBuilder builder,
    UnitFrames frames,
    Preparation preparation,
    Prompts prompts,
    PromptDump dump) {}
