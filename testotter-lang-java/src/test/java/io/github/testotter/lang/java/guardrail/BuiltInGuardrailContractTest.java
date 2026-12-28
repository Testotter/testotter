package io.github.testotter.lang.java.guardrail;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.tck.GuardrailRuleContract;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Every built-in guardrail rule passes {@link GuardrailRuleContract} (LLD §29). */
class BuiltInGuardrailContractTest {

  @Test
  void theBuiltInsAreG001ToG012WithJavaIds() {
    final List<GuardrailRule> rules = JavaGuardrails.rules();

    assertThat(rules)
        .extracting(GuardrailRule::ruleId)
        .containsExactly(
            "G001", "G002", "G003", "G004", "G005", "G006", "G007", "G008", "G009", "G010", "G011",
            "G012");
    assertThat(rules)
        .extracting(GuardrailRule::id)
        .containsExactly(
            "java-g001",
            "java-g002",
            "java-g003",
            "java-g004",
            "java-g005",
            "java-g006",
            "java-g007",
            "java-g008",
            "java-g009",
            "java-g010",
            "java-g011",
            "java-g012");
  }

  @Nested
  class G001 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G001");
    }
  }

  @Nested
  class G002 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G002");
    }
  }

  @Nested
  class G003 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G003");
    }
  }

  @Nested
  class G004 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G004");
    }
  }

  @Nested
  class G005 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G005");
    }
  }

  @Nested
  class G006 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G006");
    }
  }

  @Nested
  class G007 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G007");
    }
  }

  @Nested
  class G008 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G008");
    }
  }

  @Nested
  class G009 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G009");
    }
  }

  @Nested
  class G010 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G010");
    }
  }

  @Nested
  class G011 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G011");
    }
  }

  @Nested
  class G012 extends GuardrailRuleContract {
    @Override
    protected GuardrailRule extension() {
      return Fixtures.rule("G012");
    }
  }
}
