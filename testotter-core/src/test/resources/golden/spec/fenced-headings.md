---
testotter: 1
level: unit
subject: com.acme.docs.Renderer
---
# Rendering

## DOC-001 Code blocks are rendered verbatim
Given a spec containing this code block:

```markdown
## NOT-001 This is not a clause
Then this is not a step
```

When it is rendered
Then the block appears unchanged

## Background
Prose under a heading without an ID.

## DOC-002 Indented code is verbatim too
Given the text

    ## NOT-002 Still not a clause

Then nothing is parsed from it
