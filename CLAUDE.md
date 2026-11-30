# Agent instructions

- UI and visual design (DashCinema): follow [docs/design.md](docs/design.md). Read it before
  changing any screen, color, font or the home/navigation structure, and keep it up to date
  when the design changes.

## Software factory

An automated factory (`~/Projects/factory`, design in its `docs/design.md`) works on this repository as the GitHub
account `mczernek-factory`, driven by `.factory.yml`. When the environment variable `FACTORY_ROLE` is set, you are one
of its agents:

- The factory prompt's rules apply on top of this file.
- You never push, merge, tag, release, deploy or apply migrations: the orchestrator does that, under the owner's
  standing authorization (auto-merge after review and green checks; releases on the cadence in `.factory.yml`).
- The "never … without the human asking" rules in this file still bind you and every interactive session.
