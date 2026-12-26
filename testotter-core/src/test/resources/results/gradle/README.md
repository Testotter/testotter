# Open Test Reporting fixtures

Real output of Gradle 9.9.4 with JUnit 6.1.3 (`junit-platform-reporting` on the test runtime
classpath), with `maxParallelForks = 2`, so each fork wrote its own report. Only `hostName` and
`userName` were replaced. Generated with these settings and test classes:

```kotlin
tasks.test {
    useJUnitPlatform()
    maxParallelForks = 2
    systemProperty("junit.platform.reporting.open.xml.enabled", "true")
    systemProperty("junit.platform.reporting.output.dir", "<build>/otr/{uniqueNumber}")
}
```

```java
package com.acme;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RefundSpecTest {

    @Test
    @DisplayName("REFUND-001 Full refund")
    void fullRefund() {}

    @Test
    void failingRefund() {
        assertEquals(1, 2, "refund amount");
    }

    @Test
    @Disabled("not yet")
    void skippedRefund() {}

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void partialRefund(int amount) {
        assertEquals(true, amount != 2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "b"})
    void allPass(String value) {}

    @RepeatedTest(2)
    void repeated() {}

    @Nested
    class Window {
        @Test
        void insideWindow() {}
    }
}
```

```java
package com.acme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.stream.Stream;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class WindowSpecTest {

    @Test
    void assumptionAborts() {
        assumeTrue(false, "not on this platform");
    }

    @TestFactory
    Stream<DynamicTest> dynamicWindows() {
        return Stream.of(
            DynamicTest.dynamicTest("day 1", () -> {}),
            DynamicTest.dynamicTest("day 31", () -> assertEquals(30, 31)));
    }

    @Disabled("whole class later")
    static class Unused {}
}
```

```java
package com.acme;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

@Disabled("not yet")
class DisabledSpecTest {
    @Test
    void never() {}
}
```
