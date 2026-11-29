# Helios

Helios is an MCP server that lets LLM tools explore the structure of large, poorly documented databases. It answers
questions like "where do I find the customer data?" from the real schema instead of guesswork.

Helios exposes structure only: schemas, tables, views, columns and their primary, foreign and unique keys. It never
returns table data and never runs SQL written by an LLM.

## Status

Early development. Nothing is released yet.

## How it works

Helios consists of two applications:

- **Domain server**: reads the metadata of the source databases through JDBC, stores it in Postgres and keeps it up to
  date.
- **MCP server**: offers read-only MCP tools to LLM clients and gets everything from the domain server.

## Tech stack

Java 25, Spring Boot 4, Spring AI, Postgres, Flyway, jOOQ, Gradle.

## Links

- [Documentation in Confluence](https://pgatzka.atlassian.net/wiki/spaces/Helios/pages/14188719): decisions,
  requirements and technical design
- [Work items in Jira](https://pgatzka.atlassian.net/browse/HLS): milestones and tasks
- [Analysis on SonarQube cloud](https://sonarcloud.io/summary/new_code?id=io.github.pgatzka%3Ahelios): Quality and
  coverage