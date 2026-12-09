# Agent Contribution Guidance

## Branch Selection

- Use `development/android` for work primarily under `android/`.
- Use `development/ml` for work primarily under `ml/`.
- Use `main` for changes spanning both subprojects or primarily affecting `shared/`, documentation, CI, or repository configuration.
- Do not create a short-lived branch for routine work. Keep the two subproject lanes long-lived.

## Integration

- Merge completed work from either subproject lane into `main` through a pull request.
- To bring newer integration changes into a lane, merge `main` into that lane.
- Coordinate cross-subproject work on `main`, then merge it into the relevant lanes as needed.
- `main` is the integration and release branch. Do not commit directly to it; use pull requests.
- Follow the build, lint, and contribution guidance in [CONTRIBUTING.md](CONTRIBUTING.md) for changed paths.
