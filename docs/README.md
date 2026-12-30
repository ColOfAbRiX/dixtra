# Architecture documentation

Start here. The architecture is split into three layers, each answering a different question:

| Layer | Question it answers | Home |
|-------|---------------------|------|
| Design reasoning | Why is it built this way? | [design/README.md](design/README.md) |
| Decision status | Which decisions are current, reversed or superseded? | [adr/README.md](adr/README.md) |
| C4 model | What does the system look like from outside and inside? | [architecture/README.md](architecture/README.md) |

## How they connect

- Design pages own the full reasoning; ADRs are thin status records that link them.
- The C4 DSL in `architecture/workspace.dsl` carries the model and view structure: context with
  external systems, all four containers with their data stores, component views for every container,
  dynamic views of the runtime flows and deployment views. The view list and commands live in
  [architecture/README.md](architecture/README.md).

## Keeping it current

- Cross-module contract or design question → bullet on the matching design page, plus an ADR when the
  decision's status must outlive the page.
- Code change touching a module, external system, data store, flow or deployment → update
  `architecture/workspace.dsl`, run `structurizr validate` and regenerate the exports (commands in
  [architecture/README.md](architecture/README.md)).
