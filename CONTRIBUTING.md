# Contributing

Thanks for helping improve Java Agent Memory.

## Development

Requirements:

- JDK 21 through 26
- Docker only for distributed integration work

Build everything:

```bash
./mvnw -B -ntp verify
```

Run the embedded server:

```bash
./mvnw -B -ntp -pl memory-server -am spring-boot:run
```

Before opening a pull request:

1. Add or update tests for behavior changes.
2. Keep `memory-core` free from Spring and vendor dependencies.
3. Document public configuration and API changes.
4. Do not commit credentials, personal data, private endpoints, or proprietary
   source material.
5. Run the full Maven build.

## Design principles

- Explainability is part of the API, not only a log message.
- Memory scope is explicit and never inferred from untrusted text.
- Embedded mode remains useful without network access.
- Provider integrations live behind core ports.
- Feature claims in documentation must match implemented behavior.

Small, focused pull requests are easiest to review. For a major API or storage
change, open an issue first and include the motivating use case and migration
impact.

By contributing, you agree that your contribution is licensed under the Apache
License 2.0.
