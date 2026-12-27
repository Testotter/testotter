plugins {
    id("io.github.testotter")
}

testotter {
    specs.from("docs/specs")
    steering {
        packs.add("io.github.testotter.steering:junit-core:1.0.0")
        dirs.from("testotter/steering")
    }
    agent {
        generate { adapter = "scripted"; settings.put("model", "m1") }
        budget { maxCostUsd = 2.5; maxClauses = 20 }
        maxAttempts = 2
    }
    generate {
        contextAllowlist.add("src/main/java/**")
        runIntegration = true
    }
    verify {
        inputsChanged = "fail"
        orphans { baseline = file("testotter/baseline.json"); failOnNew = false }
        pending { enabled = true }
    }
    coverage { minPassing = 0.8 }
    extensions {
        enabled.add("my-org-policy")
        extension("my-org-policy") { settings.put("required", "true") }
    }
}
