# Security policy

## Supported versions

The project is currently pre-1.0. Security fixes are applied to the latest
development branch.

## Reporting a vulnerability

Do not open a public issue for a vulnerability. Use GitHub's private
vulnerability reporting feature on the repository's **Security** tab. Include:

- affected version or commit;
- reproduction steps;
- potential impact;
- any suggested mitigation.

If private reporting is not enabled yet, open a minimal issue asking the
maintainer to enable it without publishing vulnerability details.

## Deployment warning

The sample REST server has no built-in user authentication. It is a development
and integration example, not an internet-facing service. Production deployments
must add authentication and authorization, derive memory scopes from trusted
identity data, use TLS, protect Redis and Milvus, and define retention/deletion
policies for personal data.
