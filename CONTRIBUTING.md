# Contributing

## Local development

Use JDK 25 and Maven.

```sh
./run-dev.sh
mvn clean verify
mvn spotless:apply
```

## Conventions

- English for code, package names and technical documentation
- French and English resource bundles for UI strings
- Prepared statements for every SQL operation
- Records for immutable entities
- Tests for services and regressions
- No secrets or credentials in source control
